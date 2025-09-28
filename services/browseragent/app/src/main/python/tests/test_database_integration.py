"""
Test database integration for browseragent service.
"""

import pytest
import os
from unittest.mock import Mock, AsyncMock, patch

from database.migration_runner import DatabaseValidator
from database.client import DatabaseClient
from database.models import AgentInteraction, AgentInteractionStatus




class TestDatabaseClient:
    """Test the database client functionality"""

    def test_database_client_init(self):
        """Test database client initialization"""
        with patch.dict(os.environ, {
            'DB_HOST': 'test_host',
            'DB_PORT': '5432',
            'DB_USER': 'test_user',
            'DB_PASSWORD': 'test_pass',
            'DB_NAME': 'test_db'
        }):
            client = DatabaseClient()
            expected_url = "postgresql+asyncpg://test_user:test_pass@test_host:5432/test_db"
            assert client.database_url == expected_url

    def test_database_url_defaults(self):
        """Test database URL defaults when env vars not set"""
        with patch.dict(os.environ, {}, clear=True):
            client = DatabaseClient()
            expected_url = "postgresql+asyncpg://metisloop:metisloop@localhost:5432/metisloop"
            assert client.database_url == expected_url

    @pytest.mark.asyncio
    async def test_create_interaction_mock(self):
        """Test creating an interaction with mocked database"""
        client = DatabaseClient()

        # Mock the session and database operations
        mock_session = AsyncMock()
        mock_interaction = Mock()
        mock_interaction.id = 123

        with patch.object(client, 'session_factory') as mock_factory:
            mock_factory.return_value.__aenter__.return_value = mock_session
            mock_session.add = Mock()
            mock_session.commit = AsyncMock()
            mock_session.refresh = AsyncMock()

            # Set up the mock interaction
            with patch('database.client.AgentInteraction') as mock_model:
                mock_model.return_value = mock_interaction

                result = await client.create_interaction(
                    session_id="test_session",
                    request_prompt="test prompt"
                )

                assert result == 123
                mock_session.add.assert_called_once_with(mock_interaction)
                mock_session.commit.assert_called_once()
                mock_session.refresh.assert_called_once_with(mock_interaction)


class TestDatabaseModels:
    """Test the database models"""

    def test_agent_interaction_model(self):
        """Test AgentInteraction model creation"""
        interaction = AgentInteraction(
            session_id="test_session",
            request_prompt="test prompt",
            status=AgentInteractionStatus.SUCCESS
        )

        assert interaction.session_id == "test_session"
        assert interaction.request_prompt == "test prompt"
        assert interaction.status == AgentInteractionStatus.SUCCESS

    def test_agent_interaction_status_enum(self):
        """Test AgentInteractionStatus enum values"""
        assert AgentInteractionStatus.SUCCESS.value == "success"
        assert AgentInteractionStatus.FAILURE.value == "failure"


def test_build_integration():
    """Test that database stubs are properly integrated during build"""
    # Simple test to verify database modules can be imported
    # This validates that the build process correctly copied the stubs
    from database.client import DatabaseClient
    from database.models import AgentInteraction, AgentInteractionStatus
    from database.migration_runner import DatabaseValidator

    # Test that classes can be instantiated (basic functionality)
    client = DatabaseClient()
    assert client.database_url is not None

    validator = DatabaseValidator()
    assert validator.db_client is not None


if __name__ == "__main__":
    # Simple test runner for manual execution
    pytest.main([__file__, "-v"])