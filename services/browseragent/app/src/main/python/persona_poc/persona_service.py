"""
Persona Adaptation Service

This module provides the core service for adapting agent behavior based on personas.
It uses an LLM to generate adaptation instructions and applies them to agent messages.
"""

import logging
from typing import List

from browser_use.llm.base import BaseChatModel
from browser_use.llm.messages import BaseMessage

from persona_type import PersonaType
from persona_context import AgentContext
from persona_prompt import PersonaPromptGenerator

logger = logging.getLogger(__name__)


class PersonaService:
    """Service that uses an LLM to adapt agent behavior based on persona and context"""

    def __init__(self, adaptation_llm: BaseChatModel):
        self.adaptation_llm = adaptation_llm

    async def adapt_messages_for_persona(
        self,
        original_messages: List[BaseMessage],
        context: AgentContext,
        persona: PersonaType
    ) -> List[BaseMessage]:
        """Use LLM to adapt messages according to persona and context"""

        if persona == PersonaType.NONE:
            return original_messages

        logger.info(f"🎭 ADAPTING for {persona.value} persona...")

        # Create adaptation prompt
        adaptation_prompt = PersonaPromptGenerator.create_adaptation_prompt(
            original_messages, context, persona
        )

        try:
            # Call adaptation LLM
            response = await self.adaptation_llm.ainvoke([adaptation_prompt])
            adaptation_instructions = response.completion

            logger.info(f"🎭 ADAPTATION INSTRUCTIONS: {adaptation_instructions}")

            # Apply adaptations
            adapted_messages = self._apply_adaptations(
                original_messages, adaptation_instructions, context, persona
            )

            return adapted_messages

        except Exception as e:
            logger.error(f"❌ Persona adaptation failed: {e}")
            return original_messages

    def _apply_adaptations(
        self,
        original_messages: List[BaseMessage],
        adaptation_instructions: str,
        context: AgentContext,
        persona: PersonaType
    ) -> List[BaseMessage]:
        """Apply the adaptation instructions to the original messages"""

        adapted_messages = []

        for msg in original_messages:
            if hasattr(msg, 'content'):
                # Handle different content types
                if isinstance(msg.content, str):
                    # Simple string content - inject persona
                    persona_injection = PersonaPromptGenerator.create_persona_injection(
                        adaptation_instructions, persona
                    )

                    adapted_content = msg.content + persona_injection
                    adapted_msg = type(msg)(content=adapted_content)
                    adapted_messages.append(adapted_msg)

                elif hasattr(msg.content, '__iter__'):
                    # Multi-part content (text + images) - only modify text parts
                    adapted_parts = []

                    persona_injection = PersonaPromptGenerator.create_persona_injection(
                        adaptation_instructions, persona
                    )

                    persona_added = False
                    for part in msg.content:
                        if hasattr(part, 'text') and not persona_added:
                            # Add persona to the first text part
                            adapted_text = str(part.text) + persona_injection
                            # Create new text part with adapted content
                            adapted_part = type(part)(text=adapted_text)
                            adapted_parts.append(adapted_part)
                            persona_added = True
                        else:
                            # Keep other parts (images, etc.) unchanged
                            adapted_parts.append(part)

                    adapted_msg = type(msg)(content=adapted_parts)
                    adapted_messages.append(adapted_msg)
                else:
                    # Unknown content type - keep unchanged
                    adapted_messages.append(msg)
            else:
                adapted_messages.append(msg)

        return adapted_messages