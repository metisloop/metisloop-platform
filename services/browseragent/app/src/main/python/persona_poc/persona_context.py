"""
Persona Context Parsing

This module handles parsing and structuring of agent context from LLM messages.
It extracts meaningful information about the current browser state, task progress,
and previous actions to provide structured context for persona adaptation.
"""

import logging
import re
from typing import List, Optional
from dataclasses import dataclass

from browser_use.llm.messages import BaseMessage

logger = logging.getLogger(__name__)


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


class PersonaContext:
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
                context.previous_steps = PersonaContext._parse_steps(history_content)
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
            evaluation = PersonaContext._extract_field(step_content, "Evaluation of Previous Step", "")
            memory = PersonaContext._extract_field(step_content, "Memory", "")
            next_goal = PersonaContext._extract_field(step_content, "Next Goal", "")

            # Parse actions and results
            actions = PersonaContext._extract_actions(step_content)
            results = PersonaContext._extract_results(step_content)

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