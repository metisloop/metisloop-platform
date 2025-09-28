import asyncio
import json
import logging
from pathlib import Path

import grpc
from dotenv import load_dotenv
from grpc_reflection.v1alpha import reflection

from browser_use import Agent
from agent.agent_state import AgentState
from agent.agent_browser import AgentBrowser
from agent.start_agent import start_agent
from agent.run_agent import stream_run_agent
from agent.stop_agent import stop_agent
from util.slack_client import SlackClient
from database.migration_runner import DatabaseValidator
from metisloop.services.browseragent.api import agent_service_pb2 as pb2
from metisloop.services.browseragent.api import agent_service_pb2_grpc as pb2_grpc

# Configure logging
logging.basicConfig(level=logging.INFO, format='%(asctime)s [%(levelname)s] %(message)s')
logger = logging.getLogger(__name__)

load_dotenv()


class AgentService(pb2_grpc.AgentServiceServicer):
    def __init__(self):
        # Map of session ID to (AgentState, AgentBrowser, Agent | None) tuple
        self._agent_states: dict[str, tuple[AgentState, AgentBrowser, Agent | None]] = {}
        logger.info("AgentService initialized")

    async def StartAgent(self, request: pb2.StartAgentRequest, context) -> pb2.StartAgentResponse:
        return await start_agent(request, context, self._agent_states)

    async def StreamRunAgent(self, request: pb2.RunAgentRequest, context):
        async for event in stream_run_agent(request, context, self._agent_states):
            yield event

    async def StopAgent(self, request: pb2.StopAgentRequest, context) -> pb2.StopAgentResponse:
        return await stop_agent(request, context, self._agent_states)


class LoggingInterceptor(grpc.aio.ServerInterceptor):
    async def intercept_service(self, continuation, handler_call_details):
        logger.info(f"gRPC method called: {handler_call_details.method}")
        try:
            response = await continuation(handler_call_details)
            logger.info(f"gRPC method completed: {handler_call_details.method}")
            return response
        except Exception as e:
            logger.error(f"gRPC method failed: {handler_call_details.method}, error: {e}")
            # Send alert for gRPC failures
            try:
                slack = SlackClient()
                slack.send_alert(f"gRPC method failed: {handler_call_details.method}, error: {e}", "❌")
            except:
                pass  # Don't let Slack failures break the service
            raise


def load_config():
    """Load configuration from browseragent_config.json."""
    try:
        # Get the directory of this script
        current_dir = Path(__file__).parent

        # Try multiple possible locations for the config file
        possible_paths = [
            # Docker environment: /app/browser-agent/resources/browseragent_config.json
            current_dir / "resources" / "browseragent_config.json",
            # Development environment: src/main/resources/browseragent_config.json
            current_dir.parent / "resources" / "browseragent_config.json",
        ]

        for config_path in possible_paths:
            if config_path.exists():
                with open(config_path, 'r') as f:
                    config = json.load(f)
                logger.info(f"Loaded configuration from {config_path}")
                return config

        # If no config file found, log all attempted paths
        logger.warning(f"Config file not found. Tried: {[str(p) for p in possible_paths]}")
        logger.info("Using default configuration")
        return {
            "grpc_server": {
                "port": 8110
            }
        }
    except Exception as e:
        logger.warning(f"Failed to load config from browseragent_config.json: {e}")
        logger.info("Using default configuration")
        return {
            "grpc_server": {
                "port": 8110
            }
        }


async def serve():
    # Load configuration
    config = load_config()
    port = config.get("grpc_server", {}).get("port", 8110)

    # Validate database schema before starting the server
    logger.info("Validating database schema...")
    db_validator = DatabaseValidator()
    schema_valid = await db_validator.validate_schema()

    if not schema_valid:
        logger.error("Database schema validation failed - cannot start server")
        logger.error("Ensure migrations have been run during the build process")
        await db_validator.close()
        raise RuntimeError("Database schema validation failed")

    logger.info("Database schema validation successful")
    await db_validator.close()

    interceptors = [LoggingInterceptor()]
    server = grpc.aio.server(interceptors=interceptors, compression=grpc.Compression.Gzip)
    agent_service = AgentService()
    pb2_grpc.add_AgentServiceServicer_to_server(agent_service, server)

    SERVICE_NAMES = (
        pb2.DESCRIPTOR.services_by_name["AgentService"].full_name,
        reflection.SERVICE_NAME,
    )
    reflection.enable_server_reflection(SERVICE_NAMES, server)

    server.add_insecure_port(f"[::]:{port}")
    await server.start()
    logger.info(f"gRPC server with gzip compression running on port {port}")
    logger.info("Waiting for client connections...")

    # Send startup notification to Slack
    slack = SlackClient()
    slack.send_notification(f"App started", "✅")

    try:
        await server.wait_for_termination()
    finally:
        # Clean up any remaining agent states on shutdown
        logger.info("Server shutting down, cleaning up agent states...")
        for session_id, (agent_state, agent_browser, agent) in agent_service._agent_states.items():
            try:
                await agent_browser.stop_browser()
                logger.info(f"Cleaned up agent state: {session_id}")
            except Exception as e:
                logger.error(f"Error cleaning up session {session_id}: {e}")
                # Send alert for cleanup failures
                try:
                    slack = SlackClient()
                    slack.send_alert(f"Error cleaning up session {session_id}: {e}", "⚠️")
                except:
                    pass  # Don't let Slack failures break the service


async def main():
    try:
        await serve()
    except Exception as e:
        logger.error(f"Failed to start service: {e}", exc_info=True)
        # Send alert for startup failures
        try:
            slack = SlackClient()
            slack.send_alert(f"Failed to start {slack.app_name}: {str(e)}", "❌")
        except:
            pass  # Don't let Slack failures prevent error logging
        raise


if __name__ == "__main__":
    asyncio.run(main())
