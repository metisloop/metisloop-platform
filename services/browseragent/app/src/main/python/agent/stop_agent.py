import logging
from pathlib import Path

import grpc

from browser_use import Agent
from .agent_state import AgentState
from .agent_browser import AgentBrowser
from util.slack_client import SlackClient
from util.gcs_client import GCSClient
from util.asset_processor import AssetProcessor
from metisloop.services.browseragent.api import agent_service_pb2 as pb2
from metisloop.shared.api import types_pb2 as common_pb

logger = logging.getLogger(__name__)



async def stop_agent(request: pb2.StopAgentRequest, context, agent_states: dict[str, tuple[AgentState, AgentBrowser, Agent | None]]) -> pb2.StopAgentResponse:
    logger.info(f"StopAgent method called for session_id={request.session_id}")
    try:
        context.set_compression(grpc.Compression.Gzip)

        session_id = request.session_id
        logger.info(f"Stopping agent state: session_id={session_id}")

        agent_tuple = agent_states.pop(session_id, None)

        if not agent_tuple:
            raise ValueError("No agent state found for session_id")

        agent_state, agent_browser, agent = agent_tuple

        # Use try-finally pattern to ensure all cleanup happens
        cleanup_errors = []
        recording_url = None

        # Initialize GCS client
        gcs_client = GCSClient()
        use_gcs = gcs_client.is_available()

        try:
            # Stop the browser session with error handling
            try:
                await agent_browser.stop_browser()
                logger.info(f"Browser stopped successfully: session_id={session_id}")
            except Exception as e:
                logger.error(f"Error stopping browser for session {session_id}: {e}")
                cleanup_errors.append(f"Browser cleanup failed: {str(e)}")

            # Upload video recordings to GCS after browser is stopped and capture recording URL
            if agent_state.record_session and agent_browser.record_video_dir:
                recording_dir = Path(agent_browser.record_video_dir)
                try:
                    if use_gcs:
                        # Try GCS upload first
                        asset_processor = AssetProcessor(agent_state, gcs_client)
                        uploaded_urls = asset_processor.process_recordings(recording_dir)
                        if uploaded_urls:
                            recording_url = uploaded_urls[0]  # Use first uploaded URL
                            logger.info(f"Successfully uploaded {len(uploaded_urls)} video files to GCS, recording URL: {recording_url}")
                        else:
                            logger.info("No video files were uploaded to GCS")

                    # Fallback to local path if GCS failed or not available
                    if not recording_url:
                        video_files = list(recording_dir.glob("*.mp4"))
                        if video_files:
                            # Return the first video file path
                            recording_url = str(agent_state.file_recording_path(video_files[0].name))
                            logger.info(f"Recording available locally: {recording_url}")
                        else:
                            logger.info("No video files found in recording directory")

                except Exception as e:
                    logger.error(f"Error processing video recordings: {e}")
                    cleanup_errors.append(f"Video upload failed: {str(e)}")

            # Clear sensitive data from agent state
            try:
                if agent_state.sensitive_data:
                    agent_state.sensitive_data.clear()
                    agent_state.sensitive_data = None
                    logger.info(f"Sensitive data cleared: session_id={session_id}")
            except Exception as e:
                logger.error(f"Error clearing sensitive data for session {session_id}: {e}")
                cleanup_errors.append(f"Sensitive data cleanup failed: {str(e)}")

            # Clear LLM reference
            try:
                agent_state.llm = None
                logger.info(f"LLM reference cleared: session_id={session_id}")
            except Exception as e:
                logger.error(f"Error clearing LLM for session {session_id}: {e}")
                cleanup_errors.append(f"LLM cleanup failed: {str(e)}")

            # Clear Agent reference
            try:
                if agent:
                    # Agent cleanup is automatic when reference is removed
                    logger.info(f"Agent reference cleared: session_id={session_id}")
            except Exception as e:
                logger.error(f"Error clearing Agent for session {session_id}: {e}")
                cleanup_errors.append(f"Agent cleanup failed: {str(e)}")

        finally:
            # Always send notifications regardless of cleanup success
            try:
                slack = SlackClient()
                if cleanup_errors:
                    error_summary = "; ".join(cleanup_errors)
                    slack.send_alert(f"Agent stopped with cleanup issues for session {session_id}: {error_summary}", "⚠️")
                    logger.warning(f"Agent stopped with cleanup issues: session_id={session_id}, errors: {error_summary}")
                else:
                    slack.send_notification("Agent Stopped", ":robot_face:")
                    logger.info(f"Agent session stopped successfully: session_id={session_id}")
            except Exception as e:
                logger.error(f"Error sending notification for session {session_id}: {e}")

        # Return success even if some cleanup failed (browser is the critical part)
        response_kwargs = {
            "status": common_pb.ResponseStatus(
                code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_SUCCESS
            )
        }

        # Add recording URL if available
        if recording_url:
            response_kwargs["recording_url"] = recording_url

        return pb2.StopAgentResponse(**response_kwargs)

    except Exception as e:
        logger.error(f"StopAgent failed for session_id={request.session_id}: {e}", exc_info=True)
        # Send alert for StopAgent failures
        slack = SlackClient()
        slack.send_alert(f"StopAgent failed for session_id={request.session_id}: {str(e)}", "❌")
        return pb2.StopAgentResponse(
            status=common_pb.ResponseStatus(
                code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_INTERNAL_ERROR,
                error_message=str(e),
            )
        )