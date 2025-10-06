import logging
import uuid
from typing import Optional

import grpc

from browser_use import Agent
from .agent_state import AgentState
from .agent_browser import AgentBrowser
from .agent_model import ChatModelWrapper
from .llm_factory import LLMFactory
from database.client import DatabaseClient
from util.slack_client import SlackClient
from metisloop.services.browseragent.api import agent_service_pb2 as pb2
from metisloop.shared.api import types_pb2 as common_pb

logger = logging.getLogger(__name__)


async def start_agent(request: pb2.StartAgentRequest, context, agent_states: dict[str, tuple[AgentState, AgentBrowser, Agent | None]]) -> pb2.StartAgentResponse:
    logger.info("StartAgent method called")
    try:
        context.set_compression(grpc.Compression.Gzip)

        session_id = str(uuid.uuid4())
        logger.info(f"Creating agent state: session_id={session_id}")
        if session_id in agent_states:
            raise RuntimeError("UUID collision. Try again.")

        # Extract parameters from request
        extend_system_prompt = request.extend_system_prompt if request.HasField('extend_system_prompt') else None
        override_system_prompt = request.override_system_prompt if request.HasField('override_system_prompt') else None
        extend_step_prompt = request.extend_step_prompt if request.HasField('extend_step_prompt') else None
        initial_url = request.initial_url if request.HasField('initial_url') else None
        include_assets = request.include_assets if request.HasField('include_assets') else True
        headless_mode = request.headless_mode if request.HasField('headless_mode') else True
        record_session = request.record_session if request.HasField('record_session') else False
        max_run_steps = request.max_run_steps if request.HasField('max_run_steps') else 3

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

        # Create agent state (pure data container)
        agent_state = AgentState(session_id)
        agent_state.include_assets = include_assets
        agent_state.extend_system_prompt = extend_system_prompt
        agent_state.override_system_prompt = override_system_prompt
        agent_state.extend_step_prompt = extend_step_prompt
        agent_state.sensitive_data = sensitive_data
        agent_state.initial_url = initial_url
        agent_state.record_session = record_session
        agent_state.max_run_steps = max_run_steps

        # Create LLM using factory
        base_llm = LLMFactory.create_llm(model_vendor, model_name)

        # Create database client for LLM call tracking
        db_client = DatabaseClient()

        # Always wrap with ChatModelWrapper for DB persistence and optional extend_step_prompt
        logger.info(f"Wrapping LLM with ChatModelWrapper")
        agent_state.llm = ChatModelWrapper(
            base_llm=base_llm,
            db_client=db_client,
            extend_step_prompt=extend_step_prompt
        )

        # Create and launch browser separately (with optional video recording)
        record_video_dir = str(agent_state.file_session_dir()) if record_session else None
        agent_browser = AgentBrowser(session_id, record_video_dir=record_video_dir)
        await agent_browser.launch_browser(headless=headless_mode)

        # Navigate to initial URL if provided
        if initial_url:
            await agent_browser.navigate_to_url(initial_url)

        # Store state, browser, and None for agent (will be created on first run)
        agent_states[session_id] = (agent_state, agent_browser, None)

        # Send success notification to Slack
        slack = SlackClient()
        slack.send_notification("Agent Created", ":robot_face:")

        logger.info(f"Agent session created successfully: session_id={session_id}")
        return pb2.StartAgentResponse(
            status=common_pb.ResponseStatus(
                code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_SUCCESS
            ),
            session_id=session_id,
        )
    except Exception as e:
        logger.error(f"StartAgent failed: {e}", exc_info=True)
        # Send alert for StartAgent failures
        slack = SlackClient()
        slack.send_alert(f"StartAgent failed: {str(e)}", "❌")
        return pb2.StartAgentResponse(
            status=common_pb.ResponseStatus(
                code=common_pb.ResponseStatus.StatusCode.STATUS_CODE_INTERNAL_ERROR,
                error_message=str(e),
            )
        )