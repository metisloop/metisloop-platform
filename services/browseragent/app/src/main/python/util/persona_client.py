import grpc
import logging
import os
from typing import Optional

from metisloop.services.persona.api import persona_service_pb2
from metisloop.services.persona.api import persona_service_pb2_grpc

logger = logging.getLogger(__name__)


class PersonaClient:
    """gRPC client for the Persona Service."""

    def __init__(self, host: Optional[str] = None, port: Optional[str] = None):
        """Initialize PersonaClient with environment variables or provided host/port.

        Args:
            host: Persona service host (defaults to PERSONA_SERVICE_HOST env var or 'localhost')
            port: Persona service port (defaults to PERSONA_SERVICE_PORT env var or '8085')
        """
        self.host = host or os.getenv('PERSONA_SERVICE_HOST', 'localhost')
        self.port = port or os.getenv('PERSONA_SERVICE_PORT', '8080')
        self.channel = None
        self.stub = None

        logger.info(f"PersonaClient initialized for {self.host}:{self.port}")

    def get_persona(self, persona_id: str) -> Optional[persona_service_pb2.Persona]:
        """Retrieve a persona by ID from the persona service.

        Args:
            persona_id: The ID of the persona to retrieve

        Returns:
            Persona object if found, None if not found or on error
        """
        if not persona_id:
            logger.warning("get_persona called with empty persona_id")
            return None

        try:
            # Ensure we have a connection
            if not self.stub:
                self._create_channel()

            # Create the request
            request = persona_service_pb2.GetPersonaRequest(id=persona_id)

            logger.info(f"Requesting persona with ID: {persona_id}")

            # Make the gRPC call with user-id header
            metadata = [('user-id', 'browser_use')]
            response = self.stub.GetPersona(request, metadata=metadata)

            # Check response status
            if response.status.success:
                logger.info(f"Successfully retrieved persona: {response.persona.name}")
                return response.persona
            else:
                logger.warning(f"Persona service returned error: {response.status.message}")
                return None

        except grpc.RpcError as e:
            if e.code() == grpc.StatusCode.NOT_FOUND:
                logger.info(f"Persona not found: {persona_id}")
            elif e.code() == grpc.StatusCode.UNAVAILABLE:
                logger.error(f"Persona service unavailable at {self.host}:{self.port}")
            else:
                logger.error(f"gRPC error retrieving persona {persona_id}: {e.code()} - {e.details()}")
            return None
        except Exception as e:
            logger.error(f"Unexpected error retrieving persona {persona_id}: {e}")
            return None

    def _create_channel(self):
        """Create gRPC channel and stub."""
        try:
            # For now, using insecure channel (can be enhanced for TLS later)
            address = f"{self.host}:{self.port}"
            self.channel = grpc.insecure_channel(address)
            self.stub = persona_service_pb2_grpc.PersonaServiceStub(self.channel)

            logger.info(f"Created gRPC channel to {address}")

        except Exception as e:
            logger.error(f"Failed to create gRPC channel: {e}")
            raise

    def close(self):
        """Close the gRPC channel and clean up resources."""
        if self.channel:
            try:
                self.channel.close()
                logger.info("PersonaClient channel closed")
            except Exception as e:
                logger.error(f"Error closing PersonaClient channel: {e}")
            finally:
                self.channel = None
                self.stub = None

    def __enter__(self):
        """Support for context manager usage."""
        return self

    def __exit__(self, exc_type, exc_val, exc_tb):
        """Support for context manager usage."""
        self.close()


# Convenience function for quick persona retrieval
def get_persona(persona_id: str, host: Optional[str] = None, port: Optional[str] = None) -> Optional[persona_service_pb2.Persona]:
    """Convenience function to retrieve a persona without managing client lifecycle.

    Args:
        persona_id: The ID of the persona to retrieve
        host: Optional host override
        port: Optional port override

    Returns:
        Persona object if found, None if not found or on error
    """
    with PersonaClient(host=host, port=port) as client:
        return client.get_persona(persona_id)