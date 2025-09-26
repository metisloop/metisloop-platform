"""
Chat Model Wrapper
This module provides a simple chat model wrapper that optionally appends
an extended user prompt to messages before passing them to the base LLM.
It maintains compatibility with the browser-use framework.
"""

import logging
from typing import List, Optional

from browser_use.llm.base import BaseChatModel
from browser_use.llm.messages import BaseMessage, UserMessage

logger = logging.getLogger(__name__)


class ChatModelWrapper(BaseChatModel):
    """Simple LLM wrapper that optionally appends an extended user prompt to messages"""

    def __init__(
            self,
            base_llm: BaseChatModel,
            extended_user_prompt: Optional[str] = None
    ):
        self.base_llm = base_llm
        self.extended_user_prompt = extended_user_prompt

        logger.info(f"🔍 ChatModelWrapper initialized for {base_llm.model} with extended_user_prompt: {bool(extended_user_prompt)}")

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
        # Only append extended user prompt if it's provided
        if self.extended_user_prompt:
            messages.append(UserMessage(content=self.extended_user_prompt))
            logger.info(f"🔍 Appended extended_user_prompt to messages")

        logger.info(f"🔍 Processing {len(messages)} messages")

        model_output = await self.base_llm.ainvoke(messages, output_format=output_format)

        return model_output

    # Delegate any other attributes/methods to the base LLM
    def __getattr__(self, name):
        return getattr(self.base_llm, name)
