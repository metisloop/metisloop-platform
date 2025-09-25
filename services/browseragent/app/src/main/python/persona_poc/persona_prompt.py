"""
Persona Prompt Generation

This module handles the creation of prompts for persona adaptation.
It generates specialized prompts that instruct the adaptation LLM how to modify
agent behavior based on the current context and desired persona.
"""

import re
from typing import List

from browser_use.llm.messages import BaseMessage, UserMessage

from persona_type import PersonaType, get_persona_description


class PersonaPromptGenerator:
    """Generates prompts for LLM-based persona adaptation"""

    @staticmethod
    def create_adaptation_prompt(
        messages: List[BaseMessage],
        context: 'AgentContext',
        persona: PersonaType
    ) -> UserMessage:
        """Create a prompt for the adaptation LLM"""

        # Extract key message content for analysis
        message_summary = PersonaPromptGenerator._summarize_messages(messages)

        persona_description = get_persona_description(persona)

        prompt_content = f"""You are a PERSONA ADAPTATION EXPERT. Your job is to modify how an AI agent behaves based on a specific user persona.

CURRENT CONTEXT:
- Step: {context.current_step} of ongoing task
- Current URL: {context.current_url}
- Task: {context.task}
- Previous steps completed: {context.step_count}
- Has screenshot: {context.has_screenshot}
- Is final step: {context.is_final_step}

{persona_description}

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

    @staticmethod
    def create_persona_injection(adaptation_instructions: str, persona: PersonaType) -> str:
        """Create the persona injection text to be added to messages"""

        if persona == PersonaType.DISTRACTED:
            return f"""

🎭 CRITICAL DISTRACTED USER OVERRIDE - YOU MUST FOLLOW THIS:
{adaptation_instructions}

Apply this persona to ALL aspects: thinking, evaluation, memory, goals, and action planning."""
        else:
            return f"""

🎭 PERSONA ADAPTATION - {persona.value.upper()}:
{adaptation_instructions}

Apply this persona to ALL aspects of your response: thinking, evaluation, memory, goals, and action planning."""

    @staticmethod
    def _summarize_messages(messages: List[BaseMessage]) -> str:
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