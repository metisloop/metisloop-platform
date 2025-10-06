"""
LLM Call Tracker
Tracks LLM call lifecycle in the database, managing insert and update operations.
Similar to ModelCallTracker in the Kotlin model service.
"""

import json
import logging
from datetime import datetime, timezone
from typing import List, Optional

from browser_use.llm.messages import BaseMessage
from browser_use.llm.views import ChatInvokeCompletion

from database.client import DatabaseClient
from database.models import BrowseragentCall, BrowseragentCallStatus

logger = logging.getLogger(__name__)


class LLMCallTracker:
    """Tracks LLM call lifecycle in the database, managing insert and update operations."""

    def __init__(
        self,
        db_client: DatabaseClient,
        model_provider: str,
        model_name: str,
    ):
        self.db_client = db_client
        self.model_provider = model_provider
        self.model_name = model_name
        self.call_id: Optional[int] = None
        self.start_time: Optional[datetime] = None

    def _serialize_messages_to_json(self, messages: List[BaseMessage]) -> str:
        """
        Serialize messages list to JSON format.

        Args:
            messages: List of BaseMessage objects (Pydantic models)

        Returns:
            JSON string representation of messages
        """
        serialized_messages = []
        for msg in messages:
            # Use Pydantic's model_dump with mode='json' to handle complex types
            # This properly serializes ContentPartTextParam and other nested objects
            message_dict = msg.model_dump(mode='json')
            serialized_messages.append(message_dict)

        # Use default=str as fallback for any remaining non-serializable objects
        return json.dumps(serialized_messages, indent=2, default=str)

    def _serialize_response_to_json(self, model_output: ChatInvokeCompletion) -> str:
        """
        Serialize model output to JSON format.

        Args:
            model_output: ChatInvokeCompletion response from LLM (Pydantic model)

        Returns:
            JSON string representation of response
        """
        # Use Pydantic's model_dump with mode='json' to handle complex types
        response_dict = model_output.model_dump(mode='json')

        # Use default=str as fallback for any remaining non-serializable objects
        return json.dumps(response_dict, indent=2, default=str)

    async def start_tracking(self, request_messages: List[BaseMessage]) -> int:
        """
        Start tracking an LLM call by inserting initial record.

        Args:
            request_messages: List of messages being sent to the LLM

        Returns:
            The database ID of the created record
        """
        now = datetime.now(timezone.utc)
        self.start_time = now

        request_json = self._serialize_messages_to_json(request_messages)

        call = BrowseragentCall(
            started_at=now,
            model_vendor=self.model_provider,
            model_name=self.model_name,
            request_prompt=request_json,
            status=BrowseragentCallStatus.SUCCESS,
        )

        created_call = await self.db_client.create_browseragent_call(call)
        self.call_id = created_call.id

        logger.info(f"Started tracking LLM call with id={self.call_id}")
        return self.call_id

    async def record_success(self, model_output: ChatInvokeCompletion):
        """
        Record successful completion of an LLM call.

        Args:
            model_output: The completion response from the LLM
        """
        if self.call_id is None:
            raise RuntimeError("Cannot record success: tracking not started")

        end_time = datetime.now(timezone.utc)
        latency_ms = int((end_time - self.start_time).total_seconds() * 1000)

        response_json = self._serialize_response_to_json(model_output)

        # Get the existing call record
        call = await self.db_client.get_browseragent_call(self.call_id)
        if not call:
            logger.error(f"Call record with id={self.call_id} not found")
            return

        # Update fields
        call.ended_at = end_time
        call.latency_ms = latency_ms
        call.response_output = response_json
        call.status = BrowseragentCallStatus.SUCCESS

        if model_output.usage:
            call.prompt_tokens = model_output.usage.prompt_tokens
            call.completion_tokens = model_output.usage.completion_tokens
            call.total_tokens = model_output.usage.total_tokens

        call.updated_at = end_time

        await self.db_client.update_browseragent_call(call)
        logger.info(f"Recorded success for LLM call id={self.call_id}")

    async def record_failure(self, error_message: str):
        """
        Record failure of an LLM call.

        Args:
            error_message: Description of the error that occurred
        """
        if self.call_id is None:
            raise RuntimeError("Cannot record failure: tracking not started")

        end_time = datetime.now(timezone.utc)
        latency_ms = int((end_time - self.start_time).total_seconds() * 1000)

        # Get the existing call record
        call = await self.db_client.get_browseragent_call(self.call_id)
        if not call:
            logger.error(f"Call record with id={self.call_id} not found")
            return

        # Update fields
        call.ended_at = end_time
        call.latency_ms = latency_ms
        call.status = BrowseragentCallStatus.FAILURE
        call.error_message = error_message
        call.updated_at = end_time

        await self.db_client.update_browseragent_call(call)
        logger.info(f"Recorded failure for LLM call id={self.call_id}: {error_message}")
