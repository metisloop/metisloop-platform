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


async def run_agent(request: pb2.RunAgentRequest, context, agent_states: dict[str, tuple[AgentState, AgentBrowser]]) -> pb2.RunAgentResponse:
    logger.info(
        f"RunAgent method called for session_id={request.session_id} with run_prompt='{request.run_prompt}'")
    try:
        context.set_compression(grpc.Compression.Gzip)

        session_id = request.session_id
        agent_tuple = agent_states.get(session_id)

        if not agent_tuple:
            raise ValueError("No agent state found for session_id")

        agent_state, agent_browser = agent_tuple
        browser = agent_browser.get_browser()

        if not browser:
            raise ValueError("No agent state or browser session found for session_id")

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

        # Create agent for this specific step
        agent_kwargs = {
            "task": request.run_prompt,
            "exclude_actions": ['search_google'],
            "llm": agent_state.llm,
            "browser": browser,
            # "tools": Tools(),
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

        # Send notification to Slack that agent is running
        slack = SlackClient()
        slack.send_notification("Agent Running", ":robot_face:")

        # Add step callback hook for real-time thought monitoring
        agent_kwargs["register_new_step_callback"] = on_step_callback

        # Create and run agent for this step
        agent = Agent(**agent_kwargs)
        logger.info(f"Running agent for step {agent_state.step_counter}: '{request.run_prompt}' with max_steps={agent_state.max_run_steps}")

        # Print start of execution marker
        print(f"\n🚀 [AGENT EXECUTION START] Session: {session_id}")
        print(f"   Task: {request.run_prompt}")
        print(f"   Step: {agent_state.step_counter}")
        print(f"   Max Steps: {agent_state.max_run_steps}")
        print("   " + "="*60)

        history = await agent.run(max_steps=agent_state.max_run_steps)

        # Print end of execution marker
        print(f"\n🏁 [AGENT EXECUTION COMPLETE] Session: {session_id}")
        print(f"   Completed: {history.is_done() if history else False}")
        print(f"   Total Steps: {len(history.model_thoughts()) if history and history.model_thoughts() else 0}")
        print("   " + "="*60)

        # Extract all history data from this step
        is_done = history.is_done()
        errors = history.errors()

        # Get all history data as individual steps
        urls_visited = history.urls() or []

        # Extract complete thoughts data
        thoughts_data = []
        if history.model_thoughts():
            for thought in history.model_thoughts():
                if thought:
                    thoughts_data.append(thought)
                else:
                    # Create empty AgentBrain for missing data
                    from browser_use.agent.views import AgentBrain
                    thoughts_data.append(AgentBrain(thinking=None, evaluation_previous_goal="", memory="", next_goal=""))

        # Extract complete outputs data
        outputs_data = []
        if history.model_outputs():
            for output in history.model_outputs():
                if output:
                    outputs_data.append(output)
                else:
                    outputs_data.append(None)

        # Extract action names for backward compatibility
        action_names = []
        if history.action_names():
            for action_name in history.action_names():
                if action_name:
                    action_names.append(action_name)
                else:
                    action_names.append("")

        # Process screenshots using asset processor
        asset_processor = AssetProcessor(agent_state, gcs_client)
        screenshot_urls = asset_processor.process_screenshots(history.screenshots(), run_id)

        # Ensure screenshot_urls list matches the length of other history data
        if not screenshot_urls:
            screenshot_count = len(history.screenshots()) if history.screenshots() else max(len(urls_visited), len(thoughts_data), len(outputs_data), len(action_names))
            screenshot_urls = [""] * screenshot_count

        # Create individual Step objects for each history entry
        steps = []
        max_length = max(len(urls_visited), len(thoughts_data), len(outputs_data), len(action_names), len(screenshot_urls))

        for i in range(max_length):
            # Build basic step data
            step_builder = {
                "url_visited": urls_visited[i] if i < len(urls_visited) else "",
                "action": action_names[i] if i < len(action_names) else ""
            }

            # Only add screenshot_url if it's not empty
            screenshot_url = screenshot_urls[i] if i < len(screenshot_urls) else ""
            if screenshot_url:
                step_builder["screenshot_url"] = screenshot_url

            # Build Thoughts message
            if i < len(thoughts_data) and thoughts_data[i]:
                thought = thoughts_data[i]
                thoughts_msg = pb2.RunAgentResponse.StepHistory.Step.Thoughts(
                    thinking=thought.thinking,
                    evaluation_previous_goal=thought.evaluation_previous_goal or "",
                    memory=thought.memory or "",
                    next_goal=thought.next_goal or ""
                )
                step_builder["thoughts"] = thoughts_msg
            else:
                # Create empty thoughts
                step_builder["thoughts"] = pb2.RunAgentResponse.StepHistory.Step.Thoughts(
                    evaluation_previous_goal="",
                    memory="",
                    next_goal=""
                )

            # Build Outputs message
            if i < len(outputs_data) and outputs_data[i]:
                output = outputs_data[i]

                # Convert actions to protobuf Action messages
                action_messages = []
                for action in output.action:
                    action_dict = action.model_dump(exclude_none=True)
                    action_name = list(action_dict.keys())[0] if action_dict else "unknown"
                    action_params = action_dict.get(action_name, {})

                    # Convert action parameters to Struct
                    from google.protobuf.struct_pb2 import Struct
                    params_struct = Struct()
                    if action_params:
                        params_struct.update(action_params)

                    action_msg = pb2.RunAgentResponse.StepHistory.Step.Action(
                        name=action_name,
                        parameters=params_struct
                    )
                    action_messages.append(action_msg)

                outputs_msg = pb2.RunAgentResponse.StepHistory.Step.Outputs(
                    thinking=output.thinking,
                    evaluation_previous_goal=output.evaluation_previous_goal,
                    memory=output.memory,
                    next_goal=output.next_goal,
                    actions=action_messages
                )
                step_builder["outputs"] = outputs_msg
            else:
                # Create empty outputs
                step_builder["outputs"] = pb2.RunAgentResponse.StepHistory.Step.Outputs()

            step = pb2.RunAgentResponse.StepHistory.Step(**step_builder)
            steps.append(step)

        # Create StepHistory with individual steps and GIF URL
        step_history_builder = {"steps": steps}
        
        # Add GIF URL if assets are enabled and GIF was generated
        if agent_state.include_assets:
            gif_path = agent_state.file_gif_path(run_id, "agent_run.gif")
            gif_url = asset_processor.process_gif(gif_path, run_id)
            if gif_url:
                step_history_builder["gif_url"] = gif_url
        
        step_history = pb2.RunAgentResponse.StepHistory(**step_history_builder)

        # Get result if task is completed
        result = history.final_result()
        run_result_kwargs = {"task_completed": is_done}
        
        if is_done and result:
            # Check if JSON schema was provided to determine response type
            if request.HasField('result_json_schema'):
                # JSON response - try to parse as JSON
                result_struct = Struct()
                try:
                    logger.info(f"Parsing result as JSON: {result}")
                    result_struct.update(json.loads(result))
                    run_result_kwargs["json_response"] = result_struct
                    logger.info(f"Successfully parsed JSON response: {dict(result_struct)}")
                except json.JSONDecodeError as e:
                    logger.warning(f"Failed to parse result as JSON: {e}, wrapping as text in JSON structure")
                    # If not valid JSON, wrap in a simple structure with the expected field name
                    # For ResultSummary, we expect a "description" field
                    result_struct.update({"description": result})
                    run_result_kwargs["json_response"] = result_struct
            else:
                # Text response - use raw result
                run_result_kwargs["text_response"] = result

        # Create RunResult
        run_result = pb2.RunAgentResponse.RunResult(**run_result_kwargs)

        current_url = urls_visited[-1] if urls_visited else "about:blank"
        logger.info(
            f"Step {agent_state.step_counter} completed - URL: {current_url}, Done: {is_done}, Errors: {len(errors)}")
        logger.info(
            f"History: {len(urls_visited)} URLs, {len(thoughts_data)} thoughts, {len(outputs_data)} outputs, {len(action_names)} actions, {len(screenshot_urls)} screenshot URLs")
        if errors:
            logger.warning(f"Step had {len(errors)} errors: {errors}")

        response_builder = {
            "status": common_pb.ResponseStatus(
                code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_SUCCESS
            ),
            "run_id": run_id,
            "result": run_result,
            "step_history": step_history
        }
        
        return pb2.RunAgentResponse(**response_builder)
    except Exception as e:
        logger.error(f"RunAgent failed for session_id={request.session_id}: {e}", exc_info=True)
        # Send alert for RunAgent failures
        slack = SlackClient()
        slack.send_alert(f"RunAgent failed for session_id={request.session_id}: {str(e)}", "❌")
        return pb2.RunAgentResponse(
            status=common_pb.ResponseStatus(
                code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_INTERNAL_ERROR,
                error_message=str(e),
            ),
            result=pb2.RunAgentResponse.RunResult(task_completed=False),
            step_history=pb2.RunAgentResponse.StepHistory()  # Empty step history on error
        )