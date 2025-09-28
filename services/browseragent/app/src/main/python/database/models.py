"""
SQLAlchemy models for browseragent database schema.
These models must match the migration schema exactly.
"""

import enum
from datetime import datetime
from typing import Optional

from sqlalchemy import Column, Integer, String, Text, DateTime, Enum
from sqlalchemy.ext.declarative import declarative_base

Base = declarative_base()


class AgentInteractionStatus(enum.Enum):
    SUCCESS = "success"
    FAILURE = "failure"


class AgentInteraction(Base):
    """Model for agent_interactions table"""
    __tablename__ = "agent_interactions"
    __table_args__ = {"schema": "browseragent"}

    id = Column(Integer, primary_key=True, autoincrement=True)
    session_id = Column(String(255), nullable=False)
    start_time = Column(DateTime(timezone=True), nullable=False)
    end_time = Column(DateTime(timezone=True), nullable=True)
    latency_ms = Column(Integer, nullable=True)
    model_vendor = Column(String(100), nullable=True)
    model_name = Column(String(100), nullable=True)
    request_prompt = Column(Text, nullable=False)
    response_output = Column(Text, nullable=True)
    prompt_tokens = Column(Integer, nullable=True)
    completion_tokens = Column(Integer, nullable=True)
    total_tokens = Column(Integer, nullable=True)
    status = Column(Enum(AgentInteractionStatus), nullable=False, default=AgentInteractionStatus.SUCCESS)
    error_message = Column(Text, nullable=True)
    extend_step_prompt = Column(Text, nullable=True)
    created_at = Column(DateTime(timezone=True), nullable=False, default=datetime.utcnow)

    def __repr__(self):
        return f"<AgentInteraction(id={self.id}, session_id='{self.session_id}', status='{self.status}')>"