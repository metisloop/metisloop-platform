"""
Agent hooks module for browser-use step lifecycle events.

This module contains hook implementations for step start and completion events.
"""

import asyncio
import logging
from typing import Optional

from util.asset_processor import AssetProcessor
from metisloop.services.browseruse.api import agent_service_pb2 as pb2

logger = logging.getLogger(__name__)


def on_step_callback(browser_state, agent_output, step: int) -> None:
    """Hook function called at each step to print agent thoughts"""
    print(f"\n🧠 [AGENT STEP {step}] Thoughts:")

    # Print agent thoughts
    if agent_output.thinking:
        print(f"   💭 Thinking: {agent_output.thinking}")

    if agent_output.evaluation_previous_goal:
        print(f"   📊 Evaluation: {agent_output.evaluation_previous_goal}")

    if agent_output.next_goal:
        print(f"   🎯 Next Goal: {agent_output.next_goal}")

    if agent_output.memory:
        print(f"   📝 Memory: {agent_output.memory}")

    # Print actions if any
    if agent_output.action:
        print(f"   🎬 Actions:")
        for i, action in enumerate(agent_output.action, 1):
            action_dict = action.model_dump(exclude_none=True)
            action_name = list(action_dict.keys())[0] if action_dict else "unknown"
            action_params = action_dict.get(action_name, {})
            print(f"      {i}. {action_name}: {action_params}")

    # Print current URL from browser state
    if browser_state.url:
        print(f"   🔗 Current URL: {browser_state.url}")

    print("   " + "="*60)


def create_streaming_step_callback(run_id: str, agent_state, gcs_client, event_queue, run_prompt: str):
    """Create a step callback that emits streaming events for step completion"""
    def streaming_step_callback(browser_state, agent_output, step: int) -> None:
        # Print thoughts as before
        on_step_callback(browser_state, agent_output, step)

        # Create and queue AgentRunStepCompleted event
        try:
            # Process screenshot for this step
            asset_processor = AssetProcessor(agent_state, gcs_client)
            screenshot_url = ""
            if browser_state.screenshot:
                screenshot_urls = asset_processor.process_screenshots([browser_state.screenshot], run_id)
                screenshot_url = screenshot_urls[0] if screenshot_urls else ""

            # Create step completed event
            step_completed_event = pb2.AgentEvent(
                run_step_completed=pb2.AgentEvent.AgentRunStepCompleted(
                    url_visited=browser_state.url or "",
                    screenshot_url=screenshot_url,
                    thinking=agent_output.thinking or "",
                    previous_goal_evaluation=agent_output.evaluation_previous_goal or "",
                    memory_update=agent_output.memory or "",
                    next_goal=agent_output.next_goal or ""
                )
            )

            # Queue the event for streaming
            event_queue.put_nowait(step_completed_event)

        except Exception as e:
            logger.warning(f"Failed to create step completed event for step {step}: {e}")

    return streaming_step_callback


def create_step_start_hook(run_id: str, agent_state, gcs_client, event_queue, run_prompt: str):
    """Create a step start hook that emits AgentRunStepStarted events"""

    async def on_step_start(agent) -> None:
        try:
            logger.debug(f"Step start hook called for step {agent.state.n_steps + 1}")

            # Get current step number (next step)
            step_number = agent.state.n_steps + 1

            # Get current URL
            current_url = ""
            try:
                browser_state_summary = await agent.browser_session.get_browser_state_summary()
                if browser_state_summary and browser_state_summary.url:
                    current_url = browser_state_summary.url
            except Exception as e:
                logger.debug(f"Could not get browser state summary: {e}")

            # Create step started event
            step_started_event = pb2.AgentEvent(
                run_step_started=pb2.AgentEvent.AgentRunStepStarted(
                    step_number=step_number,
                    current_url=current_url,
                    task_description=run_prompt
                )
            )

            # Queue the event for streaming
            event_queue.put_nowait(step_started_event)

            logger.debug(f"Step {step_number} started at URL: {current_url}")

        except Exception as e:
            logger.warning(f"Failed to create step start event: {e}")

    return on_step_start