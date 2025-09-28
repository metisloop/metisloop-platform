"""
Database client for browseragent service.
Handles database connections and operations for agent interactions.
"""

import logging
import os
from datetime import datetime, timezone
from typing import Optional

import asyncpg
from sqlalchemy.ext.asyncio import create_async_engine, AsyncSession
from sqlalchemy.orm import sessionmaker

from database.models import AgentInteraction, AgentInteractionStatus

logger = logging.getLogger(__name__)


class DatabaseClient:
    """Async database client for browseragent operations"""

    def __init__(self):
        self.database_url = self._get_database_url()
        self.engine = None
        self.session_factory = None
        self._initialize_engine()

    def _get_database_url(self) -> str:
        """Get database URL from environment variables"""
        host = os.getenv("DB_HOST", "localhost")
        port = os.getenv("DB_PORT", "5432")
        user = os.getenv("DB_USER", "metisloop")
        password = os.getenv("DB_PASSWORD", "metisloop")
        database = os.getenv("DB_NAME", "metisloop")

        return f"postgresql+asyncpg://{user}:{password}@{host}:{port}/{database}"

    def _initialize_engine(self):
        """Initialize SQLAlchemy async engine and session factory"""
        self.engine = create_async_engine(
            self.database_url,
            echo=False,  # Set to True for SQL query logging
            pool_pre_ping=True,
            pool_recycle=3600,
        )

        self.session_factory = sessionmaker(
            bind=self.engine,
            class_=AsyncSession,
            expire_on_commit=False
        )

    async def create_interaction(
        self,
        session_id: str,
        request_prompt: str,
        extend_step_prompt: Optional[str] = None
    ) -> int:
        """Create a new agent interaction record and return its ID"""
        async with self.session_factory() as session:
            interaction = AgentInteraction(
                session_id=session_id,
                start_time=datetime.now(timezone.utc),
                request_prompt=request_prompt,
                extend_step_prompt=extend_step_prompt,
                status=AgentInteractionStatus.SUCCESS
            )

            session.add(interaction)
            await session.commit()
            await session.refresh(interaction)

            logger.info(f"Created agent interaction {interaction.id} for session {session_id}")
            return interaction.id

    async def update_interaction_response(
        self,
        interaction_id: int,
        response_output: str,
        latency_ms: int,
        model_vendor: Optional[str] = None,
        model_name: Optional[str] = None,
        prompt_tokens: Optional[int] = None,
        completion_tokens: Optional[int] = None,
        total_tokens: Optional[int] = None
    ):
        """Update interaction with response data"""
        async with self.session_factory() as session:
            interaction = await session.get(AgentInteraction, interaction_id)
            if not interaction:
                logger.error(f"Interaction {interaction_id} not found")
                return

            interaction.end_time = datetime.now(timezone.utc)
            interaction.response_output = response_output
            interaction.latency_ms = latency_ms
            interaction.model_vendor = model_vendor
            interaction.model_name = model_name
            interaction.prompt_tokens = prompt_tokens
            interaction.completion_tokens = completion_tokens
            interaction.total_tokens = total_tokens
            interaction.status = AgentInteractionStatus.SUCCESS

            await session.commit()
            logger.info(f"Updated interaction {interaction_id} with response")

    async def update_interaction_error(
        self,
        interaction_id: int,
        error_message: str,
        latency_ms: Optional[int] = None
    ):
        """Update interaction with error information"""
        async with self.session_factory() as session:
            interaction = await session.get(AgentInteraction, interaction_id)
            if not interaction:
                logger.error(f"Interaction {interaction_id} not found")
                return

            interaction.end_time = datetime.now(timezone.utc)
            interaction.error_message = error_message
            interaction.status = AgentInteractionStatus.FAILURE
            if latency_ms is not None:
                interaction.latency_ms = latency_ms

            await session.commit()
            logger.info(f"Updated interaction {interaction_id} with error: {error_message}")

    async def get_interactions_by_session(self, session_id: str) -> list[AgentInteraction]:
        """Get all interactions for a session"""
        async with self.session_factory() as session:
            result = await session.execute(
                f"SELECT * FROM browseragent.agent_interactions WHERE session_id = '{session_id}' ORDER BY created_at"
            )
            return result.fetchall()

    async def close(self):
        """Close database connections"""
        if self.engine:
            await self.engine.dispose()
            logger.info("Database engine disposed")