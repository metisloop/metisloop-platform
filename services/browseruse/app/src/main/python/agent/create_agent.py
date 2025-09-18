import logging
import uuid
from typing import Optional

import grpc
from browser_use import Agent, Tools

from .agent_state import AgentState
from util.slack_client import SlackClient
from metisloop.services.browseruse.api import agent_service_pb2 as pb2
from metisloop.shared.api import types_pb2 as common_pb

logger = logging.getLogger(__name__)


async def create_agent(request: pb2.CreateAgentRequest, context, agent_states: dict[str, AgentState]) -> pb2.CreateAgentResponse:
    logger.info("CreateAgent method called")
    try:
        context.set_compression(grpc.Compression.Gzip)

        session_id = str(uuid.uuid4())
        logger.info(f"Creating agent state: session_id={session_id}")
        if session_id in agent_states:
            raise RuntimeError("UUID collision. Try again.")

        # Extract parameters from request
        extend_system_prompt = request.extend_system_prompt if request.HasField('extend_system_prompt') else None
        initial_url = request.initial_url if request.HasField('initial_url') else None
        include_assets = request.include_assets if request.HasField('include_assets') else True

        model_vendor = request.model_vendor if request.HasField('model_vendor') else None
        model_name = request.model_name if request.HasField('model_name') else None

        # Convert sensitive data from protobuf list to browser-use format
        sensitive_data = None
        if request.sensitive_credentials:
            sensitive_data = {}
            for sensitive_creds in request.sensitive_credentials:
                domain_credentials = {}
                for credential in sensitive_creds.credentials:
                    domain_credentials[credential.key] = credential.value
                sensitive_data[sensitive_creds.url] = domain_credentials
            logger.info(f"Received sensitive data for {len(sensitive_data)} domains")

        # Create agent state and initialize persistent browser session
        agent_state = AgentState(session_id)
        agent_state.include_assets = include_assets
        await agent_state.initialize_persistent_session(
            extend_system_prompt=extend_system_prompt,
            model_vendor=model_vendor,
            model_name=model_name,
            initial_url=initial_url,
            sensitive_data=sensitive_data
        )

        # If initial_url is provided, run a single agent just for navigation
        if initial_url:
            logger.info(f"Running initial navigation to: {initial_url}")
            navigation_agent = Agent(
                task=f"Navigate to {initial_url}",
                llm=agent_state.llm,
                browser=agent_state.browser,
                tools=Tools(),
                initial_actions=[
                    {'go_to_url': {'url': initial_url}}
                ]
            )
            await navigation_agent.run(max_steps=1)
            logger.info(f"Initial navigation completed to: {initial_url}")

        agent_states[session_id] = agent_state

        # Send success notification to Slack
        slack = SlackClient()
        slack.send_notification("Agent Created", ":robot_face:")

        logger.info(f"Agent session created successfully: session_id={session_id}")
        return pb2.CreateAgentResponse(
            status=common_pb.ResponseStatus(
                code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_SUCCESS
            ),
            session_id=session_id,
        )
    except Exception as e:
        logger.error(f"CreateAgent failed: {e}", exc_info=True)
        # Send alert for CreateAgent failures
        slack = SlackClient()
        slack.send_alert(f"CreateAgent failed: {str(e)}", "❌")
        return pb2.CreateAgentResponse(
            status=common_pb.ResponseStatus(
                code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_INTERNAL_ERROR,
                error_message=str(e),
            )
        )