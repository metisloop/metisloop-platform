import logging

import grpc

from .agent_state import AgentState
from .agent_browser import AgentBrowser
from util.slack_client import SlackClient
from metisloop.services.browseruse.api import agent_service_pb2 as pb2
from metisloop.shared.api import types_pb2 as common_pb

logger = logging.getLogger(__name__)


async def stop_agent(request: pb2.StopAgentRequest, context, agent_states: dict[str, tuple[AgentState, AgentBrowser]]) -> pb2.StopAgentResponse:
    logger.info(f"StopAgent method called for session_id={request.session_id}")
    try:
        context.set_compression(grpc.Compression.Gzip)

        session_id = request.session_id
        logger.info(f"Stopping agent state: session_id={session_id}")

        agent_tuple = agent_states.pop(session_id, None)

        if not agent_tuple:
            raise ValueError("No agent state found for session_id")

        agent_state, agent_browser = agent_tuple

        # Use try-finally pattern to ensure all cleanup happens
        cleanup_errors = []

        try:
            # Stop the browser session with error handling
            try:
                await agent_browser.stop_browser()
                logger.info(f"Browser stopped successfully: session_id={session_id}")
            except Exception as e:
                logger.error(f"Error stopping browser for session {session_id}: {e}")
                cleanup_errors.append(f"Browser cleanup failed: {str(e)}")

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
        return pb2.StopAgentResponse(
            status=common_pb.ResponseStatus(
                code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_SUCCESS
            )
        )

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