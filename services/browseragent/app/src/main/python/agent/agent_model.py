"""
Chat Model Wrapper
This module provides a simple chat model wrapper that optionally appends
an extend step prompt to messages before passing them to the base LLM.
It maintains compatibility with the browser-use framework.
"""

import logging
from typing import List, Optional

from browser_use.llm.base import BaseChatModel
from browser_use.llm.messages import BaseMessage, UserMessage

from agent.llm_call_tracker import LLMCallTracker
from database.client import DatabaseClient

logger = logging.getLogger(__name__)


class ChatModelWrapper(BaseChatModel):
    """Simple LLM wrapper that optionally appends an extended user prompt to messages"""

    def __init__(
            self,
            base_llm: BaseChatModel,
            extend_step_prompt: Optional[str] = None,
            db_client: Optional[DatabaseClient] = None
    ):
        self.base_llm = base_llm
        self.extend_step_prompt = extend_step_prompt
        self.db_client = db_client

        logger.info(f"🔍 ChatModelWrapper initialized for {base_llm.model} with extend_step_prompt: {bool(extend_step_prompt)}, db_tracking: {bool(db_client)}")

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
        # Only append extend step prompt if it's provided
        if self.extend_step_prompt:
            messages.append(UserMessage(content=self.extend_step_prompt))
            logger.info(f"🔍 Appended extend_step_prompt to messages")

        logger.info(f"🔍 Processing {len(messages)} messages")

        # Track LLM call if database client is available
        tracker = None
        if self.db_client:
            tracker = LLMCallTracker(
                db_client=self.db_client,
                model_provider=self.provider,
                model_name=self.model
            )
            await tracker.start_tracking(messages)

        try:
            model_output = await self.base_llm.ainvoke(messages, output_format=output_format)

            # Record success in database
            if tracker:
                await tracker.record_success(model_output)

            return model_output

        except Exception as e:
            # Record failure in database
            if tracker:
                await tracker.record_failure(str(e))
            # Re-raise the exception
            raise

    # Delegate any other attributes/methods to the base LLM
    def __getattr__(self, name):
        return getattr(self.base_llm, name)
