"""
SQLAlchemy models for browseragent database schema.
These models must match the migration schema exactly.
"""

import enum
from datetime import datetime, timezone
from typing import Optional

from sqlalchemy import Column, Integer, String, Text, Enum as SQLAlchemyEnum
from sqlalchemy.dialects.postgresql import TIMESTAMP
from sqlalchemy.ext.declarative import declarative_base

Base = declarative_base()


class BrowseragentCallStatus(str, enum.Enum):
    """Status enum for browseragent calls"""
    SUCCESS = "success"
    FAILURE = "failure"


class BrowseragentCall(Base):
    """Model for browseragent_llm_calls table"""
    __tablename__ = "browseragent_llm_calls"
    __table_args__ = {"schema": "browseragent"}

    id = Column(Integer, primary_key=True, autoincrement=True)
    started_at = Column(TIMESTAMP(timezone=True), nullable=False)
    ended_at = Column(TIMESTAMP(timezone=True), nullable=True)
    latency_ms = Column(Integer, nullable=True)
    model_vendor = Column(String(100), nullable=True)
    model_name = Column(String(100), nullable=True)
    request_prompt = Column(Text, nullable=False)
    response_output = Column(Text, nullable=True)
    prompt_tokens = Column(Integer, nullable=True)
    completion_tokens = Column(Integer, nullable=True)
    total_tokens = Column(Integer, nullable=True)
    status = Column(
        SQLAlchemyEnum(
            BrowseragentCallStatus,
            name="browseragent_call_status",
            schema="browseragent",
            values_callable=lambda x: [e.value for e in x]
        ),
        nullable=False,
        default=BrowseragentCallStatus.SUCCESS,
        server_default="success"
    )
    error_message = Column(Text, nullable=True)
    created_at = Column(TIMESTAMP(timezone=True), nullable=False, server_default="NOW()")
    updated_at = Column(TIMESTAMP(timezone=True), nullable=False, server_default="NOW()")

    def __repr__(self):
        return f"<BrowseragentCall(id={self.id}, status='{self.status}', started_at='{self.started_at}')>"
