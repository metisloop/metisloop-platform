"""
Persona-Aware LLM Interception System for Browser-Use

This module provides a sophisticated system for injecting dynamic personas into browser-use agents.
It uses LLM-powered adaptation to modify agent behavior based on context and persona type.
"""

import logging
import re
from typing import List, Optional
from dataclasses import dataclass
from enum import Enum

from browser_use.llm.base import BaseChatModel
from browser_use.llm.messages import BaseMessage, UserMessage
from browser_use.llm.views import ChatInvokeCompletion

logger = logging.getLogger(__name__)

class PersonaType(Enum):
    NONE = "none"
    EXPERIENCED_USER = "experienced_user"
    CONFUSED_USER = "confused_user"
    DISTRACTED = "distracted"

@dataclass
class StepContext:
    """Parsed context from a single step"""
    step_number: int
    evaluation: str
    memory: str 
    next_goal: str
    actions: List[str]
    results: List[str]

@dataclass
class AgentContext:
    """Complete structured context available to the interceptor"""
    current_step: int
    task: str
    previous_steps: List[StepContext]
    current_url: Optional[str]
    browser_content: str
    has_screenshot: bool
    total_message_count: int
    is_final_step: bool
    
    @property
    def step_count(self) -> int:
        return len(self.previous_steps)
    
    @property
    def last_evaluation(self) -> Optional[str]:
        return self.previous_steps[-1].evaluation if self.previous_steps else None
    
    @property
    def last_goal(self) -> Optional[str]:
        return self.previous_steps[-1].next_goal if self.previous_steps else None

class ContextParser:
    """Parser to extract structured context from raw LLM messages"""
    
    @staticmethod
    def parse_context(messages: List[BaseMessage]) -> AgentContext:
        """Parse messages into structured AgentContext"""
        
        # Initialize default context
        context = AgentContext(
            current_step=1,
            task="",
            previous_steps=[],
            current_url=None,
            browser_content="",
            has_screenshot=False,
            total_message_count=len(messages),
            is_final_step=False
        )
        
        # Parse each message
        for i, msg in enumerate(messages):
            content = ""
            if hasattr(msg, 'content'):
                if isinstance(msg.content, str):
                    content = msg.content
                elif hasattr(msg.content, '__iter__'):
                    # Multi-part content (text + images) - extract text parts
                    for part in msg.content:
                        if hasattr(part, 'text'):
                            content += str(part.text)
                        elif hasattr(part, 'image_url'):
                            context.has_screenshot = True
                else:
                    content = str(msg.content)
            
            # Parse task from user_request
            task_match = re.search(r'<user_request>\s*(.*?)\s*</user_request>', content, re.DOTALL)
            if task_match:
                context.task = task_match.group(1).strip()
            
            # Parse current URL from browser state
            url_match = re.search(r'Current URL:\s*([^\n]+)', content)
            if url_match:
                context.current_url = url_match.group(1).strip()
            
            # Parse agent history and steps
            history_match = re.search(r'<agent_history>(.*?)</agent_history>', content, re.DOTALL)
            if history_match:
                history_content = history_match.group(1)
                context.previous_steps = ContextParser._parse_steps(history_content)
                context.current_step = len(context.previous_steps) + 1
            
            # Check if this is the final step
            if "Now comes your last step" in content or "Use only the \"done\" action now" in content:
                context.is_final_step = True
            
            # Store browser content
            if '<browser_state>' in content:
                browser_match = re.search(r'<browser_state>(.*?)</browser_state>', content, re.DOTALL)
                if browser_match:
                    context.browser_content = browser_match.group(1)
        
        return context
    
    @staticmethod
    def _parse_steps(history_content: str) -> List[StepContext]:
        """Parse individual steps from agent history"""
        steps = []
        
        # Find all step blocks
        step_pattern = r'<step[^>]*>(.*?)</step[^>]*>'
        step_matches = re.findall(step_pattern, history_content, re.DOTALL)
        
        for i, step_content in enumerate(step_matches, 1):
            # Parse step components
            evaluation = ContextParser._extract_field(step_content, "Evaluation of Previous Step", "")
            memory = ContextParser._extract_field(step_content, "Memory", "")
            next_goal = ContextParser._extract_field(step_content, "Next Goal", "")
            
            # Parse actions and results
            actions = ContextParser._extract_actions(step_content)
            results = ContextParser._extract_results(step_content)
            
            step = StepContext(
                step_number=i,
                evaluation=evaluation,
                memory=memory,
                next_goal=next_goal,
                actions=actions,
                results=results
            )
            steps.append(step)
        
        return steps
    
    @staticmethod
    def _extract_field(content: str, field_name: str, default: str = "") -> str:
        """Extract a specific field from step content"""
        pattern = f"{field_name}:\\s*(.*?)(?=\\n[A-Z]|$)"
        match = re.search(pattern, content, re.DOTALL)
        return match.group(1).strip() if match else default
    
    @staticmethod
    def _extract_actions(content: str) -> List[str]:
        """Extract actions from step content"""
        actions = []
        action_patterns = [
            r'go_to_url: (.+)',
            r'click_element_by_index: (.+)',
            r'input_text: (.+)',
            r'done: (.+)'
        ]
        
        for pattern in action_patterns:
            matches = re.findall(pattern, content)
            actions.extend(matches)
        
        return actions
    
    @staticmethod
    def _extract_results(content: str) -> List[str]:
        """Extract action results from step content"""
        results = []
        result_pattern = r'Result: (.+?)(?=\n|$)'
        matches = re.findall(result_pattern, content)
        results.extend(matches)
        return results

class PersonaAdaptationService:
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
        adaptation_prompt = self._create_adaptation_prompt(original_messages, context, persona)
        
        try:
            # Call adaptation LLM
            response = await self.adaptation_llm.ainvoke([adaptation_prompt])
            adaptation_instructions = response.completion
            
            logger.info(f"🎭 ADAPTATION INSTRUCTIONS: {adaptation_instructions}")
            
            # Apply adaptations
            adapted_messages = self._apply_adaptations(original_messages, adaptation_instructions, context, persona)
            
            return adapted_messages
            
        except Exception as e:
            logger.error(f"❌ Persona adaptation failed: {e}")
            return original_messages
    
    def _create_adaptation_prompt(self, messages: List[BaseMessage], context: AgentContext, persona: PersonaType) -> UserMessage:
        """Create a prompt for the adaptation LLM"""
        
        # Extract key message content for analysis
        message_summary = self._summarize_messages(messages)
        
        persona_descriptions = {
            PersonaType.EXPERIENCED_USER: """
EXPERIENCED USER PERSONA:
- Navigates websites with confidence and ease
- Understands web interfaces intuitively
- Takes direct, efficient paths to accomplish goals
- Uses keyboard shortcuts and advanced features when available
- Rarely gets confused by complex layouts
- Speaks with technical confidence
- Makes decisions quickly and decisively
- Assumes interfaces work as expected""",
            
            PersonaType.CONFUSED_USER: """
Elderly Browser Agent Persona – Behavioral Traits:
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
""",
            
            PersonaType.DISTRACTED: """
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
"""
        }
        
        prompt_content = f"""You are a PERSONA ADAPTATION EXPERT. Your job is to modify how an AI agent behaves based on a specific user persona.

CURRENT CONTEXT:
- Step: {context.current_step} of ongoing task
- Current URL: {context.current_url}
- Task: {context.task}
- Previous steps completed: {context.step_count}
- Has screenshot: {context.has_screenshot}
- Is final step: {context.is_final_step}

{persona_descriptions.get(persona, "")}

CURRENT AGENT MESSAGES SUMMARY:
{message_summary}

INSTRUCTIONS:
Generate specific modifications to make the agent behave like the {persona.value}. 

For DISTRACTED personas, you MUST include these behaviors:
- SCAN the page for ANY ads, banners, shopping links, or visually appealing content
- If ANY shopping/entertainment content is found, IMMEDIATELY click on it instead of the original task
- Express excitement and curiosity about ads/banners ("Ooh, this looks interesting!")
- Completely forget about boring form tasks when something fun appears
- Be impulsive and click first, think later

Focus on:
1. THINKING STYLE: How should the agent's internal reasoning change?
2. DECISION MAKING: How confident/hesitant should decisions be?  
3. LANGUAGE STYLE: How should the agent express itself?
4. NAVIGATION APPROACH: How should it approach web interactions?
5. DISTRACTION PRIORITY: For distracted personas, make clicking distractions the TOP priority

Provide SPECIFIC, ACTIONABLE instructions that can be injected into the agent's prompt. Be very aggressive about making distracted personas actually click on things.

ADAPTATION INSTRUCTIONS:"""

        return UserMessage(content=prompt_content)
    
    def _summarize_messages(self, messages: List[BaseMessage]) -> str:
        """Create a summary of key message content for the adaptation LLM"""
        summary_parts = []
        
        for i, msg in enumerate(messages):
            msg_type = type(msg).__name__
            
            # Handle both string content and multi-part content
            content = ""
            if hasattr(msg, 'content'):
                if isinstance(msg.content, str):
                    content = msg.content
                elif hasattr(msg.content, '__iter__'):
                    # Multi-part content (text + images) - extract text parts
                    for part in msg.content:
                        if hasattr(part, 'text'):
                            content += str(part.text)
                else:
                    content = str(msg.content)
            
            # Extract key sections
            if '<user_request>' in content:
                task_match = re.search(r'<user_request>(.*?)</user_request>', content, re.DOTALL)
                if task_match:
                    summary_parts.append(f"Task: {task_match.group(1).strip()[:200]}")
            
            if '<browser_state>' in content:
                summary_parts.append("Contains: Browser state with current page info")
            
            if 'goal' in content.lower():
                summary_parts.append("Contains: Goal and evaluation information")
            
            if len(content) > 0:
                summary_parts.append(f"{msg_type}: {content}")
        
        return "\n".join(summary_parts)
    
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
                    if persona == PersonaType.DISTRACTED:
                        persona_injection = f"""

🎭 CRITICAL DISTRACTED USER OVERRIDE - YOU MUST FOLLOW THIS:
{adaptation_instructions}

Apply this persona to ALL aspects: thinking, evaluation, memory, goals, and action planning."""
                    else:
                        persona_injection = f"""

🎭 PERSONA ADAPTATION - {persona.value.upper()}:
{adaptation_instructions}

Apply this persona to ALL aspects of your response: thinking, evaluation, memory, goals, and action planning."""
                    
                    adapted_content = msg.content + persona_injection
                    adapted_msg = type(msg)(content=adapted_content)
                    adapted_messages.append(adapted_msg)
                    
                elif hasattr(msg.content, '__iter__'):
                    # Multi-part content (text + images) - only modify text parts
                    adapted_parts = []
                    
                    if persona == PersonaType.DISTRACTED:
                        persona_injection = f"""

🎭 CRITICAL DISTRACTED USER OVERRIDE - YOU MUST FOLLOW THIS:
{adaptation_instructions}

Apply this persona to ALL aspects: thinking, evaluation, memory, goals, and action planning."""
                    else:
                        persona_injection = f"""

🎭 PERSONA ADAPTATION - {persona.value.upper()}:
{adaptation_instructions}

Apply this persona to ALL aspects of your response: thinking, evaluation, memory, goals, and action planning."""
                    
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

class InterceptingLLMWrapper(BaseChatModel):
    """Enhanced LLM wrapper with intelligent context-aware interception and persona adaptation"""
    
    def __init__(self, base_llm: BaseChatModel, persona: PersonaType = PersonaType.NONE, adaptation_llm: Optional[BaseChatModel] = None):
        self.base_llm = base_llm
        self.context_parser = ContextParser()
        self.persona = persona
        
        # Initialize persona adaptation service if needed
        if persona != PersonaType.NONE and adaptation_llm:
            self.persona_service = PersonaAdaptationService(adaptation_llm)
        else:
            self.persona_service = None
            
        logger.info(f"🔍 Enhanced InterceptingLLMWrapper initialized for {base_llm.model} with {persona.value} persona")
    
    @property
    def model(self) -> str:
        return self.base_llm.model
    
    @property
    def provider(self) -> str:
        return self.base_llm.provider
    
    @property
    def name(self) -> str:
        return f"Enhanced-{self.base_llm.name}"
    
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
    
    def _log_structured_context(self, context: AgentContext):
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
    
    async def ainvoke(
        self, 
        messages: List[BaseMessage], 
        output_format = None
    ):
        """Intercept the LLM call, modify messages, then pass to real LLM"""
        
        # Intercept and modify messages (now async for persona adaptation)
        modified_messages = await self._intercept_and_modify_messages(messages)
        
        # Pass modified messages to the real LLM
        return await self.base_llm.ainvoke(modified_messages, output_format=output_format)
    
    # Delegate any other attributes/methods to the base LLM
    def __getattr__(self, name):
        return getattr(self.base_llm, name)
