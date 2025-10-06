"""
Database client for browseragent service.
Handles async database connections and operations using SQLAlchemy.
"""

import logging
import os
from typing import Optional

from sqlalchemy.ext.asyncio import create_async_engine, AsyncSession, async_sessionmaker
from sqlalchemy import select

from database.models import Base, BrowseragentCall, BrowseragentCallStatus

logger = logging.getLogger(__name__)


def get_database_url() -> str:
    """Get async database URL from environment variables"""
    host = os.getenv("DB_HOST")
    if not host:
        raise ValueError("DB_HOST environment variable is required")

    port = os.getenv("DB_PORT")
    if not port:
        raise ValueError("DB_PORT environment variable is required")

    name = os.getenv("DB_NAME")
    if not name:
        raise ValueError("DB_NAME environment variable is required")

    user = os.getenv("DB_USER")
    if not user:
        raise ValueError("DB_USER environment variable is required")

    password = os.getenv("DB_PASSWORD")
    if not password:
        raise ValueError("DB_PASSWORD environment variable is required")

    return f"postgresql+asyncpg://{user}:{password}@{host}:{port}/{name}"


class DatabaseClient:
    """Async database client for browseragent operations"""

    def __init__(self):
        self.database_url = get_database_url()
        self.engine = create_async_engine(
            self.database_url,
            echo=False,  # Set to True for SQL query logging
            pool_pre_ping=True,
            pool_recycle=3600,
        )
        self.async_session = async_sessionmaker(
            self.engine,
            class_=AsyncSession,
            expire_on_commit=False
        )
        logger.info(f"DatabaseClient initialized")

    async def create_browseragent_call(self, call: BrowseragentCall) -> BrowseragentCall:
        """
        Insert a new browseragent call record into the database.

        Args:
            call: BrowseragentCall instance with all required fields set

        Returns:
            The created BrowseragentCall with id populated
        """
        async with self.async_session() as session:
            session.add(call)
            await session.commit()
            await session.refresh(call)
            logger.info(f"Created browseragent_llm_call with id={call.id}")
            return call

    async def get_browseragent_call(self, call_id: int) -> Optional[BrowseragentCall]:
        """
        Get a browseragent call by ID.

        Args:
            call_id: The ID of the call to retrieve

        Returns:
            BrowseragentCall if found, None otherwise
        """
        async with self.async_session() as session:
            result = await session.execute(
                select(BrowseragentCall).where(BrowseragentCall.id == call_id)
            )
            return result.scalar_one_or_none()

    async def update_browseragent_call(self, call: BrowseragentCall) -> BrowseragentCall:
        """
        Update an existing browseragent call record.

        Args:
            call: BrowseragentCall instance with updated fields

        Returns:
            The updated BrowseragentCall
        """
        async with self.async_session() as session:
            merged = await session.merge(call)
            await session.commit()
            await session.refresh(merged)
            logger.info(f"Updated browseragent_llm_call with id={merged.id}")
            return merged

    async def close(self):
        """Close database connections and dispose of the engine"""
        await self.engine.dispose()
        logger.info("Database engine disposed")
