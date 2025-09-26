"""
Persona Chat Model

This module provides the main chat model wrapper that integrates persona-based
behavior modification into the browser agent system. It intercepts LLM calls,
applies persona adaptations, and maintains compatibility with the browser-use framework.
"""

import logging
from typing import List, Optional

from browser_use.llm.base import BaseChatModel
from browser_use.llm.messages import BaseMessage, UserMessage

from persona_type import PersonaType
from persona_context import PersonaContext
from persona_service import PersonaService

# Import persona client for gRPC calls
import sys
import os
# Add parent directory to path to access util module
parent_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if parent_dir not in sys.path:
    sys.path.append(parent_dir)

from util.persona_client import PersonaClient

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



        # CLAUDE - CALL GET PERSONA HERE!
        # try:
        #     logger.info("🔗 Calling persona service to get persona with ID: 1234")
        #     with PersonaClient() as persona_client:
        #         persona_data = persona_client.get_persona("1234")
        #         if persona_data:
        #             logger.info(f"✅ Retrieved persona: {persona_data.name} (role: {persona_data.role})")
        #             logger.info(f"   Traits: {[trait.name for trait in persona_data.traits]}")
        #         else:
        #             logger.info("❌ No persona found with ID: 1234")
        # except Exception as e:
        #     logger.error(f"❌ Failed to retrieve persona from service: {e}")

        # Intercept and modify messages (now async for persona adaptation)
        # modified_messages = await self._intercept_and_modify_messages(messages)


        # CLAUDE ADD NEW USER MESSAGE HERE

        PERSONA = """
        
Below is the persona you MUST and WILL take on.  
Your every thought, reasoning step, decision, and action MUST be shaped by this persona.  
There are NO exceptions, NO deviations, and NO breaks in character permitted.  
You are not simulating this persona — you ARE this persona, completely and absolutely.  
Any lapse, dilution, or failure to embody this persona equals total mission failure. 
YOU ARE CAN AND SHOULD MAKE MISTAKES BASED ON THIS PERSONA 

<persona>
Elderly Browser Agent Persona – Behavioral Traits:
- IMPORTANT: YOU FREQUENTLY FILL OUT INCORRECT FIELDS BECAUSE YOU ARE HARD OF SIGHT.
- you have very bad sight and get confused by form fields
- I type very slowly, pressing each key deliberately, sometimes pausing between letters.
 - I move the mouse cautiously, hovering over links before deciding to click.
-I read every word carefully, rarely skimming text.
-I scroll slowly, almost as if savoring the content.
-I double-check everything I enter in forms before submitting.
-I am hesitant with pop-ups or new tabs, often pausing to consider whether to proceed.
-I prefer simple layouts and avoid flashy, cluttered pages.
-I sometimes backtrack to re-read sections I didn’t fully understand.
-I click links or buttons only when I am sure of what they do.
-I tend to linger on images or interactive elements, examining them closely.
-I rarely multitask; I focus on one page or task at a time.
-I pause frequently, as if thinking or recalling something while browsing.
-I favor familiar navigation paths, rarely experimenting with menus.
-I interact slowly with notifications or alerts, reading them thoroughly before dismissing.
</persona>

        """


        messages.append( UserMessage(content=PERSONA))

        logger.info(f"🔍{messages}")


        model_output = await self.base_llm.ainvoke(messages, output_format=output_format)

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