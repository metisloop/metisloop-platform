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

        # Stop the browser session
        await agent_browser.stop_browser()

        # Send success notification to Slack
        slack = SlackClient()
        slack.send_notification("Agent Stopped", ":robot_face:")

        logger.info(f"Agent session stopped: session_id={session_id}")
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