"""
Persona Chat Model

This module provides the main chat model wrapper that integrates persona-based
behavior modification into the browser agent system. It intercepts LLM calls,
applies persona adaptations, and maintains compatibility with the browser-use framework.
"""

import logging
from typing import List, Optional

from browser_use.llm.base import BaseChatModel
from browser_use.llm.messages import BaseMessage

from persona_type import PersonaType
from persona_context import PersonaContext
from persona_service import PersonaService

logger = logging.getLogger(__name__)


class PersonaChatModel(BaseChatModel):
    """Enhanced LLM wrapper with intelligent context-aware interception and persona adaptation"""

    def __init__(
        self,
        base_llm: BaseChatModel,
        persona: PersonaType = PersonaType.NONE,
        adaptation_llm: Optional[BaseChatModel] = None
    ):
        self.base_llm = base_llm
        self.context_parser = PersonaContext()
        self.persona = persona

        # Initialize persona adaptation service if needed
        if persona != PersonaType.NONE and adaptation_llm:
            self.persona_service = PersonaService(adaptation_llm)
        else:
            self.persona_service = None

        logger.info(f"🔍 Enhanced PersonaChatModel initialized for {base_llm.model} with {persona.value} persona")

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
        """Intercept the LLM call, modify messages, then pass to real LLM"""

        logger.info(f"🔍{messages}")

        # Intercept and modify messages (now async for persona adaptation)
        modified_messages = await self._intercept_and_modify_messages(messages)

        model_output = await self.base_llm.ainvoke(modified_messages, output_format=output_format)

        # Pass modified messages to the real LLM
        return model_output

    # Delegate any other attributes/methods to the base LLM
    def __getattr__(self, name):
        return getattr(self.base_llm, name)


    async def _intercept_and_modify_messages(self, messages: List[BaseMessage]) -> List[BaseMessage]:
        """Enhanced interception with intelligent context-aware modifications and persona adaptation"""

        logger.info(f"🔍 INTERCEPTING {len(messages)} messages to LLM")

        # Parse structured context from messages
        context = self.context_parser.parse_context(messages)

        # Log structured context
        self._log_structured_context(context)

        # Apply persona adaptation if configured
        if self.persona_service and self.persona != PersonaType.NONE:
            logger.info(f"🎭 APPLYING {self.persona.value} PERSONA...")
            messages = await self.persona_service.adapt_messages_for_persona(messages, context, self.persona)
        else:
            logger.info(f"🎭 NO PERSONA ADAPTATION (persona: {self.persona.value})")

        return messages

    def _log_structured_context(self, context):
        """Log the parsed structured context"""
        logger.info(f"🧠 STRUCTURED CONTEXT:")
        logger.info(f"  📊 Step: {context.current_step} | Total Steps: {context.step_count}")
        logger.info(f"  🎯 Task: {context.task}")
        logger.info(f"  🌐 URL: {context.current_url}")
        logger.info(f"  📸 Has Screenshot: {context.has_screenshot}")
        logger.info(f"  🏁 Final Step: {context.is_final_step}")

        if context.previous_steps:
            logger.info(f"  📈 Previous Steps:")
            for step in context.previous_steps:  # Show all steps
                logger.info(f"    Step {step.step_number}: {step.next_goal}")

        if context.last_evaluation:
            logger.info(f"  📊 Last Eval: {context.last_evaluation}")