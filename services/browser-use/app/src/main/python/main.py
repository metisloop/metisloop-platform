import asyncio
import logging
from pathlib import Path

import grpc
from dotenv import load_dotenv
from grpc_reflection.v1alpha import reflection

from agent_state import AgentState
from create_agent import create_agent
from run_agent import run_agent
from stop_agent import stop_agent
from metisloop.services.browseruse.api import agent_service_pb2 as pb2
from metisloop.services.browseruse.api import agent_service_pb2_grpc as pb2_grpc

# Configure logging
logging.basicConfig(level=logging.INFO, format='%(asctime)s [%(levelname)s] %(message)s')
logger = logging.getLogger(__name__)

load_dotenv()


class AgentService(pb2_grpc.AgentServiceServicer):
    def __init__(self):
        # Map of session ID to AgentState (manages all state)
        self._agent_states: dict[str, AgentState] = {}
        # Directory for storing assets in project root
        # Get the project root by going up from src/main/python to the project root
        project_root = Path(__file__).parent.parent.parent.parent.parent.parent.parent
        self._assets_base_dir = project_root / "assets"
        self._assets_base_dir.mkdir(exist_ok=True)
        logger.info("AgentService initialized")

    async def CreateAgent(self, request: pb2.CreateAgentRequest, context) -> pb2.CreateAgentResponse:
        return await create_agent(request, context, self._agent_states)

    async def RunAgent(self, request: pb2.RunAgentRequest, context) -> pb2.RunAgentResponse:
        return await run_agent(request, context, self._agent_states, self._assets_base_dir)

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
            raise


async def serve():
    interceptors = [LoggingInterceptor()]
    server = grpc.aio.server(interceptors=interceptors, compression=grpc.Compression.Gzip)
    agent_service = AgentService()
    pb2_grpc.add_AgentServiceServicer_to_server(agent_service, server)

    SERVICE_NAMES = (
        pb2.DESCRIPTOR.services_by_name["AgentService"].full_name,
        reflection.SERVICE_NAME,
    )
    reflection.enable_server_reflection(SERVICE_NAMES, server)

    server.add_insecure_port("[::]:8090")
    await server.start()
    logger.info("gRPC server with gzip compression running on port 8090")
    logger.info("Waiting for client connections...")

    try:
        await server.wait_for_termination()
    finally:
        # Clean up any remaining agent states on shutdown
        logger.info("Server shutting down, cleaning up agent states...")
        for session_id, agent_state in agent_service._agent_states.items():
            try:
                await agent_state.cleanup()
                logger.info(f"Cleaned up agent state: {session_id}")
            except Exception as e:
                logger.error(f"Error cleaning up session {session_id}: {e}")


async def main():
    await serve()


if __name__ == "__main__":
    asyncio.run(main())
