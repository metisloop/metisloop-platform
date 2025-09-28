"""
Chat Model Wrapper
This module provides a simple chat model wrapper that optionally appends
an extend step prompt to messages before passing them to the base LLM.
It maintains compatibility with the browser-use framework and persists
all interactions to the database for auditing and monitoring.
"""

import logging
import time
from typing import List, Optional

from browser_use.llm.base import BaseChatModel
from browser_use.llm.messages import BaseMessage, UserMessage

from database.client import DatabaseClient

logger = logging.getLogger(__name__)


class ChatModelWrapper(BaseChatModel):
    """Simple LLM wrapper that optionally appends an extended user prompt to messages and persists interactions"""

    def __init__(
            self,
            base_llm: BaseChatModel,
            extend_step_prompt: Optional[str] = None,
            session_id: Optional[str] = None,
            db_client: Optional[DatabaseClient] = None
    ):
        self.base_llm = base_llm
        self.extend_step_prompt = extend_step_prompt
        self.session_id = session_id or "default"
        self.db_client = db_client or DatabaseClient()

        logger.info(f"🔍 ChatModelWrapper initialized for {base_llm.model} with extend_step_prompt: {bool(extend_step_prompt)}, session_id: {self.session_id}")

    @property
    def model(self) -> str:
        return self.base_llm.model

    @property
    def provider(self) -> str:
        return self.base_llm.provider

    @property
    def name(self) -> str:
        return f"Enhanced-{self.base_llm.name}"

    async def ainvoke(
            self,
            messages: List[BaseMessage],
            output_format=None
    ):
        start_time = time.time()
        interaction_id = None

        try:
            # Only append extend step prompt if it's provided
            if self.extend_step_prompt:
                messages.append(UserMessage(content=self.extend_step_prompt))
                logger.info(f"🔍 Appended extend_step_prompt to messages")

            logger.info(f"🔍 Processing {len(messages)} messages")

            # Prepare prompt for database storage
            prompt_text = self._messages_to_prompt_text(messages)

            # Create database record for this interaction
            try:
                interaction_id = await self.db_client.create_interaction(
                    session_id=self.session_id,
                    request_prompt=prompt_text,
                    extend_step_prompt=self.extend_step_prompt
                )
                logger.info(f"🔍 Created database interaction {interaction_id}")
            except Exception as db_error:
                logger.warning(f"Failed to create database interaction: {db_error}")

            # Call the base LLM
            model_output = await self.base_llm.ainvoke(messages, output_format=output_format)

            # Calculate latency
            end_time = time.time()
            latency_ms = int((end_time - start_time) * 1000)

            # Update database with successful response
            if interaction_id:
                try:
                    await self.db_client.update_interaction_response(
                        interaction_id=interaction_id,
                        response_output=str(model_output),
                        latency_ms=latency_ms,
                        model_vendor=self.base_llm.provider,
                        model_name=self.base_llm.model,
                        # Token information would need to be extracted from model_output if available
                    )
                    logger.info(f"🔍 Updated interaction {interaction_id} with response")
                except Exception as db_error:
                    logger.warning(f"Failed to update interaction response: {db_error}")

            return model_output

        except Exception as e:
            # Calculate latency even for errors
            end_time = time.time()
            latency_ms = int((end_time - start_time) * 1000)

            # Update database with error
            if interaction_id:
                try:
                    await self.db_client.update_interaction_error(
                        interaction_id=interaction_id,
                        error_message=str(e),
                        latency_ms=latency_ms
                    )
                    logger.info(f"🔍 Updated interaction {interaction_id} with error")
                except Exception as db_error:
                    logger.warning(f"Failed to update interaction error: {db_error}")

            # Re-raise the original exception
            raise

    def _messages_to_prompt_text(self, messages: List[BaseMessage]) -> str:
        """Convert list of messages to a single prompt text for database storage"""
        prompt_parts = []
        for message in messages:
            content = getattr(message, 'content', str(message))
            prompt_parts.append(f"{type(message).__name__}: {content}")
        return "\n".join(prompt_parts)

    # Delegate any other attributes/methods to the base LLM
    def __getattr__(self, name):
        return getattr(self.base_llm, name)
