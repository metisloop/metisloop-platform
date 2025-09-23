import asyncio
import json
import logging
import uuid
from pathlib import Path
from typing import Optional

import grpc
from browser_use import Agent, Tools
from google.protobuf.struct_pb2 import Struct
from json_schema_to_pydantic import create_model

from .agent_state import AgentState
from .agent_browser import AgentBrowser
from util.asset_processor import AssetProcessor
from util.slack_client import SlackClient
from util.gcs_client import GCSClient
from metisloop.services.browseruse.api import agent_service_pb2 as pb2
from metisloop.shared.api import types_pb2 as common_pb

logger = logging.getLogger(__name__)


def on_step_callback(browser_state, agent_output, step: int) -> None:
    """Hook function called at each step to print agent thoughts"""
    print(f"\n🧠 [AGENT STEP {step}] Thoughts:")

    # Print agent thoughts
    if agent_output.thinking:
        print(f"   💭 Thinking: {agent_output.thinking}")

    if agent_output.evaluation_previous_goal:
        print(f"   📊 Evaluation: {agent_output.evaluation_previous_goal}")

    if agent_output.next_goal:
        print(f"   🎯 Next Goal: {agent_output.next_goal}")

    if agent_output.memory:
        print(f"   📝 Memory: {agent_output.memory}")

    # Print actions if any
    if agent_output.action:
        print(f"   🎬 Actions:")
        for i, action in enumerate(agent_output.action, 1):
            action_dict = action.model_dump(exclude_none=True)
            action_name = list(action_dict.keys())[0] if action_dict else "unknown"
            action_params = action_dict.get(action_name, {})
            print(f"      {i}. {action_name}: {action_params}")

    # Print current URL from browser state
    if browser_state.url:
        print(f"   🔗 Current URL: {browser_state.url}")

    print("   " + "="*60)


def create_streaming_step_callback(run_id: str, agent_state, gcs_client, event_queue):
    """Create a step callback that emits streaming events"""
    def streaming_step_callback(browser_state, agent_output, step: int) -> None:
        # Print thoughts as before
        on_step_callback(browser_state, agent_output, step)

        # Create and queue AgentRunProgress event
        try:
            # Process screenshot for this step
            asset_processor = AssetProcessor(agent_state, gcs_client)
            screenshot_url = ""
            if browser_state.screenshot:
                screenshot_urls = asset_processor.process_screenshots([browser_state.screenshot], run_id)
                screenshot_url = screenshot_urls[0] if screenshot_urls else ""

            # Create progress event
            progress_event = pb2.AgentEvent(
                run_progress=pb2.AgentEvent.AgentRunProgress(
                    url_visited=browser_state.url or "",
                    screenshot_url=screenshot_url,
                    thinking=agent_output.thinking,
                    previous_goal_evaluation=agent_output.evaluation_previous_goal or "",
                    memory_update=agent_output.memory or "",
                    next_goal=agent_output.next_goal or ""
                )
            )

            # Queue the event for streaming
            event_queue.put_nowait(progress_event)

        except Exception as e:
            logger.warning(f"Failed to create progress event for step {step}: {e}")

    return streaming_step_callback


async def stream_run_agent(request: pb2.RunAgentRequest, context, agent_states: dict[str, tuple[AgentState, AgentBrowser, Agent | None]]):
    """Streaming version of run_agent that yields AgentEvent messages"""
    logger.info(
        f"StreamRunAgent method called for session_id={request.session_id} with run_prompt='{request.run_prompt}'")

    try:
        context.set_compression(grpc.Compression.Gzip)

        session_id = request.session_id
        agent_tuple = agent_states.get(session_id)

        if not agent_tuple:
            yield pb2.AgentEvent(
                run_failed=pb2.AgentEvent.AgentRunFailed(
                    status=common_pb.ResponseStatus(
                        code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_NOT_FOUND,
                        error_message="No agent state found for session_id"
                    )
                )
            )
            return

        agent_state, agent_browser, existing_agent = agent_tuple
        browser = agent_browser.get_browser()

        if not browser:
            yield pb2.AgentEvent(
                run_failed=pb2.AgentEvent.AgentRunFailed(
                    status=common_pb.ResponseStatus(
                        code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_NOT_FOUND,
                        error_message="No agent state or browser session found for session_id"
                    )
                )
            )
            return

        # Generate unique run_id for this run
        run_id = str(uuid.uuid4())

        # Initialize GCS client
        gcs_client = GCSClient()
        use_gcs = gcs_client.is_available()

        # Assets will be handled by AssetProcessor using agent_state paths
        logger.info(f"Processing assets for run_id: {run_id}")

        if use_gcs:
            logger.info(f"GCS storage enabled for assets in bucket: {gcs_client.bucket_name}")
        else:
            logger.info("Using local filesystem storage for assets")

        # Increment step counter
        agent_state.step_counter += 1

        # Create event queue for streaming
        event_queue = asyncio.Queue()

        # Send notification to Slack that agent is running
        slack = SlackClient()
        slack.send_notification("Agent Running", ":robot_face:")

        # Add streaming step callback hook for real-time event emission
        streaming_callback = create_streaming_step_callback(run_id, agent_state, gcs_client, event_queue)

        # Check if agent already exists for this session
        if existing_agent is not None:
            # Reuse existing agent and add new task
            agent = existing_agent
            agent.add_new_task(request.run_prompt)

            # Update callback for this run
            agent.register_new_step_callback = streaming_callback

            logger.info(f"Reusing existing agent for session {session_id}, added new task: '{request.run_prompt}'")
        else:
            # Create agent for this specific step
            agent_kwargs = {
                "task": request.run_prompt,
                "exclude_actions": ['search_google'],
                "llm": agent_state.llm,
                "browser": browser,
                "injected_agent_state": None,
                "use_vision": True,
                "cloud_sync": None,
                "generate_gif": str(agent_state.file_gif_path(run_id, "agent_run.gif")) if agent_state.include_assets else False,
                "flash_mode": False
            }

            # Add structured output schema if provided
            if request.HasField('result_json_schema'):
                from google.protobuf.json_format import MessageToDict
                schema_dict = MessageToDict(request.result_json_schema)
                logger.info(f"Received JSON schema: {schema_dict}")
                try:
                    output_model = create_model(schema_dict)
                    agent_kwargs["output_model_schema"] = output_model
                    logger.info(f"Created Pydantic model for structured output: {output_model}")
                except Exception as e:
                    logger.warning(f"Failed to create structured output model: {e}, using schema_dict directly")
                    agent_kwargs["output_model_schema"] = schema_dict

            # Add system prompt customization if available
            if agent_state.extend_system_prompt:
                agent_kwargs["extend_system_message"] = agent_state.extend_system_prompt

            # Add sensitive data if available
            if agent_state.sensitive_data:
                agent_kwargs["sensitive_data"] = agent_state.sensitive_data

            # Add streaming step callback hook for real-time event emission
            agent_kwargs["register_new_step_callback"] = streaming_callback

            # Create and run agent for this step
            agent = Agent(**agent_kwargs)

            # Store the new agent in the session state
            agent_states[session_id] = (agent_state, agent_browser, agent)
        logger.info(f"Running agent for step {agent_state.step_counter}: '{request.run_prompt}' with max_steps={agent_state.max_run_steps}")

        # Print start of execution marker
        print(f"\n🚀 [AGENT EXECUTION START] Session: {session_id}")
        print(f"   Task: {request.run_prompt}")
        print(f"   Step: {agent_state.step_counter}")
        print(f"   Max Steps: {agent_state.max_run_steps}")
        print("   " + "="*60)

        # Create task for agent execution
        async def run_agent_task():
            return await agent.run(max_steps=agent_state.max_run_steps)

        # Start agent execution
        agent_task = asyncio.create_task(run_agent_task())

        # Stream progress events while agent is running
        while not agent_task.done():
            try:
                # Wait for events with timeout to allow checking if agent is done
                event = await asyncio.wait_for(event_queue.get(), timeout=0.5)
                yield event
            except asyncio.TimeoutError:
                # Continue checking if agent is done
                continue

        # Drain any remaining events from the queue
        while not event_queue.empty():
            try:
                event = event_queue.get_nowait()
                yield event
            except asyncio.QueueEmpty:
                break

        # Wait for agent completion
        try:
            history = await agent_task
        except Exception as e:
            logger.error(f"Agent execution failed: {e}", exc_info=True)
            yield pb2.AgentEvent(
                run_failed=pb2.AgentEvent.AgentRunFailed(
                    status=common_pb.ResponseStatus(
                        code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_INTERNAL_ERROR,
                        error_message=f"Agent execution failed: {str(e)}"
                    )
                )
            )
            return

        # Print end of execution marker
        print(f"\n🏁 [AGENT EXECUTION COMPLETE] Session: {session_id}")
        print(f"   Completed: {history.is_done() if history else False}")
        print(f"   Total Steps: {len(history.model_thoughts()) if history and history.model_thoughts() else 0}")
        print("   " + "="*60)

        # Process final results and create completion event
        is_done = history.is_done()
        errors = history.errors()

        # Get result if task is completed
        result = history.final_result()

        # Create completion event
        completion_kwargs = {"task_completed": is_done}

        if is_done and result:
            # Check if JSON schema was provided to determine response type
            if request.HasField('result_json_schema'):
                # JSON response - try to parse as JSON
                result_struct = Struct()
                try:
                    logger.info(f"Parsing result as JSON: {result}")
                    result_struct.update(json.loads(result))
                    completion_kwargs["response_json"] = result_struct
                    logger.info(f"Successfully parsed JSON response: {dict(result_struct)}")
                except json.JSONDecodeError as e:
                    logger.warning(f"Failed to parse result as JSON: {e}, wrapping as text in JSON structure")
                    # If not valid JSON, wrap in a simple structure with the expected field name
                    result_struct.update({"description": result})
                    completion_kwargs["response_json"] = result_struct
            else:
                # Text response - use raw result
                completion_kwargs["response_text"] = result

        # Add GIF URL if available
        if agent_state.include_assets:
            gif_path = agent_state.file_gif_path(run_id, "agent_run.gif")
            asset_processor = AssetProcessor(agent_state, gcs_client)
            gif_url = asset_processor.process_gif(gif_path, run_id)
            if gif_url:
                completion_kwargs["gif_url"] = gif_url

        completion_event = pb2.AgentEvent(
            run_completed=pb2.AgentEvent.AgentRunCompleted(**completion_kwargs)
        )

        # Yield final completion event
        yield completion_event

        current_url = history.urls()[-1] if history.urls() else "about:blank"
        logger.info(
            f"Step {agent_state.step_counter} completed - URL: {current_url}, Done: {is_done}, Errors: {len(errors)}")
        if errors:
            logger.warning(f"Step had {len(errors)} errors: {errors}")

    except Exception as e:
        logger.error(f"StreamRunAgent failed for session_id={request.session_id}: {e}", exc_info=True)
        # Send alert for StreamRunAgent failures
        slack = SlackClient()
        slack.send_alert(f"StreamRunAgent failed for session_id={request.session_id}: {str(e)}", "❌")
        yield pb2.AgentEvent(
            run_failed=pb2.AgentEvent.AgentRunFailed(
                status=common_pb.ResponseStatus(
                    code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_INTERNAL_ERROR,
                    error_message=str(e)
                )
            )
        )