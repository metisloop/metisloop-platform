"""
Database schema validator for browseragent service.
Validates that the database schema is ready for use.
"""

import logging
import os
from database.client import DatabaseClient

logger = logging.getLogger(__name__)


class DatabaseValidator:
    """Validates database schema readiness without executing migrations"""

    def __init__(self):
        self.db_client = DatabaseClient()

    async def validate_schema(self) -> bool:
        """
        Validate that the database schema is ready for use.
        Returns True if schema is valid, False otherwise.

        Note: Migrations should be executed during the build process,
        not at runtime. This just validates the schema is accessible.
        """
        try:
            logger.info("Validating database schema...")

            # Simple validation - check if we can connect and the schema exists
            async with self.db_client.engine.connect() as conn:
                # Check if the browseragent schema exists
                result = await conn.execute(
                    "SELECT schema_name FROM information_schema.schemata WHERE schema_name = 'browseragent'"
                )
                schemas = result.fetchall()

                if not schemas:
                    logger.error("Database schema 'browseragent' not found")
                    return False

                # Check if the agent_interactions table exists
                result = await conn.execute(
                    "SELECT table_name FROM information_schema.tables WHERE table_schema = 'browseragent' AND table_name = 'agent_interactions'"
                )
                tables = result.fetchall()

                if not tables:
                    logger.error("Table 'agent_interactions' not found in browseragent schema")
                    return False

                logger.info("Database schema validation successful")
                return True

        except Exception as e:
            logger.error(f"Database schema validation failed: {e}")
            return False

    async def close(self):
        """Close database connections"""
        await self.db_client.close()