import base64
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
from util.slack_client import SlackClient
from util.gcs_client import GCSClient
from metisloop.services.browseruse.api import agent_service_pb2 as pb2
from metisloop.shared.api import types_pb2 as common_pb

logger = logging.getLogger(__name__)


async def run_agent(request: pb2.RunAgentRequest, context, agent_states: dict[str, tuple[AgentState, AgentBrowser]], assets_base_dir: Path) -> pb2.RunAgentResponse:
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

        # Create directory for this run's screenshots and GIF
        assets_dir = assets_base_dir / session_id / run_id
        assets_dir.mkdir(parents=True, exist_ok=True)
        logger.info(f"Created assets directory: {assets_dir}")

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
            "generate_gif": str(assets_dir / "agent_run.gif") if agent_state.include_assets else False,
            "flash_mode": False
        }

        # Add structured output schema if provided
        if request.HasField('result_json_schema'):
            from google.protobuf.json_format import MessageToDict
            schema_dict = MessageToDict(request.result_json_schema)
            logger.info(f"Received JSON schema: {schema_dict}")
            try:
                output_model = create_model(schema_dict)
                agent_kwargs["structured_output_schema"] = output_model
                logger.info(f"Created Pydantic model for structured output: {output_model}")
            except Exception as e:
                logger.warning(f"Failed to create structured output model: {e}, using schema_dict directly")
                agent_kwargs["structured_output_schema"] = schema_dict

        # Add system prompt customization if available
        if agent_state.extend_system_prompt:
            agent_kwargs["extend_system_message"] = agent_state.extend_system_prompt

        # Add sensitive data if available
        if agent_state.sensitive_data:
            agent_kwargs["sensitive_data"] = agent_state.sensitive_data

        # Send notification to Slack that agent is running
        slack = SlackClient()
        slack.send_notification("Agent Running", ":robot_face:")

        # Create and run agent for this step
        agent = Agent(**agent_kwargs)
        logger.info(f"Running agent for step {agent_state.step_counter}: '{request.run_prompt}'")
        history = await agent.run(max_steps=3)

        # Extract all history data from this step
        is_done = history.is_done()
        errors = history.errors()

        # Get all history data as individual steps
        urls_visited = history.urls() or []
        thoughts = []
        if history.model_thoughts():
            for thought in history.model_thoughts():
                if thought:
                    thoughts.append(thought.thinking)
                else:
                    thoughts.append("")

        memories = []
        if history.model_outputs():
            for output in history.model_outputs():
                if output:
                    memories.append(output.memory)
                else:
                    memories.append("")

        actions = []
        if history.action_names():
            for action_name in history.action_names():
                if action_name:
                    actions.append(action_name)
                else:
                    actions.append("")

        screenshot_urls = []
        if agent_state.include_assets and history.screenshots():
            for i, screenshot in enumerate(history.screenshots()):
                if screenshot:
                    try:
                        screenshot_bytes = base64.b64decode(screenshot)
                        if screenshot_bytes:
                            screenshot_filename = f"screenshot_{i+1}.png"
                            screenshot_url = ""

                            if use_gcs:
                                # Upload directly to GCS without saving to disk
                                gcs_path = f"assets/{session_id}/{run_id}/{screenshot_filename}"
                                gcs_url = gcs_client.upload_bytes(screenshot_bytes, gcs_path, "image/png")
                                if gcs_url:
                                    screenshot_url = gcs_url
                                    logger.info(f"Uploaded screenshot to GCS: {gcs_url}")
                                else:
                                    logger.error(f"Failed to upload screenshot {i+1} to GCS")
                                    # No fallback - skip this screenshot
                            else:
                                # Save screenshot to local directory only
                                screenshot_path = assets_dir / screenshot_filename
                                with open(screenshot_path, "wb") as f:
                                    f.write(screenshot_bytes)
                                screenshot_url = f"assets/{session_id}/{run_id}/{screenshot_filename}"
                                logger.info(f"Saved screenshot to: {screenshot_path}")

                            if screenshot_url:  # Only add if we have a valid URL
                                screenshot_urls.append(screenshot_url)
                            else:
                                screenshot_urls.append("")
                        else:
                            screenshot_urls.append("")
                    except Exception as e:
                        logger.warning(f"Failed to process screenshot {i+1}: {e}")
                        screenshot_urls.append("")
                else:
                    screenshot_urls.append("")
        else:
            # Fill with empty strings if assets are disabled or not available
            screenshot_count = len(history.screenshots()) if history.screenshots() else max(len(urls_visited), len(thoughts), len(memories), len(actions))
            screenshot_urls = [""] * screenshot_count

        # Create individual Step objects for each history entry
        steps = []
        max_length = max(len(urls_visited), len(thoughts), len(memories), len(actions), len(screenshot_urls))

        for i in range(max_length):
            step_builder = {
                "url_visited": urls_visited[i] if i < len(urls_visited) else "",
                "thought": thoughts[i] if i < len(thoughts) else "",
                "memory": memories[i] if i < len(memories) else "",
                "action": actions[i] if i < len(actions) else ""
            }
            
            # Only add screenshot_url if it's not empty
            screenshot_url = screenshot_urls[i] if i < len(screenshot_urls) else ""
            if screenshot_url:
                step_builder["screenshot_url"] = screenshot_url
                
            step = pb2.RunAgentResponse.StepHistory.Step(**step_builder)
            steps.append(step)

        # Create StepHistory with individual steps and GIF URL
        step_history_builder = {"steps": steps}
        
        # Add GIF URL if assets are enabled and GIF was generated
        if agent_state.include_assets:
            gif_path = assets_dir / "agent_run.gif"
            if gif_path.exists():
                if use_gcs:
                    # Upload GIF to GCS and delete local file
                    gcs_path = f"assets/{session_id}/{run_id}/agent_run.gif"
                    gcs_url = gcs_client.upload_file(gif_path, gcs_path, "image/gif")
                    if gcs_url:
                        gif_url = gcs_url
                        logger.info(f"Uploaded GIF to GCS: {gcs_url}")
                        # Delete local GIF file after successful upload
                        try:
                            gif_path.unlink()
                            logger.info(f"Deleted local GIF file: {gif_path}")
                        except Exception as e:
                            logger.warning(f"Failed to delete local GIF file {gif_path}: {e}")
                    else:
                        # Keep local file as fallback if GCS upload fails
                        logger.error("GCS GIF upload failed, keeping local file")
                        gif_url = f"assets/{session_id}/{run_id}/agent_run.gif"
                        logger.info(f"Using local GIF path: {gif_path}")
                else:
                    # Use local path when GCS not configured
                    gif_url = f"assets/{session_id}/{run_id}/agent_run.gif"
                    logger.info(f"GIF generated at: {gif_path}")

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
            f"History: {len(urls_visited)} URLs, {len(thoughts)} thoughts, {len(memories)} outputs, {len(actions)} actions, {len(screenshot_urls)} screenshot URLs")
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