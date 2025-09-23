import logging
import uuid
from util.asset_processor import AssetProcessor
from metisloop.services.browseruse.api import agent_service_pb2 as pb2

logger = logging.getLogger(__name__)


async def print_agent_state(agent, step_type: str) -> dict:
    """
    Print the current agent state with clear step type indicators.

    Args:
        agent: The agent instance
        step_type: Either "STARTED" or "ENDED" for clear identification

    Returns:
        Dictionary of extracted agent state data
    """
    try:
        # Get current step number
        step = agent.history.number_of_steps()

        # Get browser state summary
        browser_state = await agent.browser_session.get_browser_state_summary()

        # Extract data from agent history
        current_url = ""
        thinking = ""
        previous_goal_evaluation = ""
        memory_update = ""
        next_goal = ""

        # Get current URL from history or browser state
        urls = agent.history.urls()
        if urls:
            current_url = urls[-1]
        elif browser_state.url:
            current_url = browser_state.url

        # Get latest model thoughts for agent reasoning
        model_thoughts = agent.history.model_thoughts()
        if model_thoughts:
            latest_thought = model_thoughts[-1]
            thinking = getattr(latest_thought, 'thinking', '') or ""
            previous_goal_evaluation = getattr(latest_thought, 'evaluation_previous_goal', '') or ""
            memory_update = getattr(latest_thought, 'memory', '') or ""
            next_goal = getattr(latest_thought, 'next_goal', '') or ""

        # Print agent state with step type indicator
        step_icon = "🚀" if step_type == "STARTED" else "🏁"
        print(f"\n{step_icon} [AGENT STEP {step} - {step_type}] Agent State:")
        print(f"   📋 Task: {agent.task}")

        if current_url:
            print(f"   🔗 Current URL: {current_url}")
        if thinking:
            print(f"   💭 Thinking: {thinking}")
        if previous_goal_evaluation:
            print(f"   📊 Evaluation: {previous_goal_evaluation}")
        if next_goal:
            print(f"   🎯 Next Goal: {next_goal}")
        if memory_update:
            print(f"   📝 Memory: {memory_update}")

        print("   " + "="*60)

        # Return extracted data for potential reuse
        return {
            "step": step,
            "task": agent.task,
            "current_url": current_url,
            "thinking": thinking,
            "previous_goal_evaluation": previous_goal_evaluation,
            "memory_update": memory_update,
            "next_goal": next_goal
        }

    except Exception as e:
        logger.warning(f"Failed to print agent state for step {step_type}: {e}")
        return {}


def create_step_ended_hook(run_id: str, agent_state, gcs_client, event_queue):
    """Create a step end hook that emits streaming events"""
    async def step_ended_hook(agent) -> None:
        try:
            # Print agent state using the common function
            agent_data = await print_agent_state(agent, "ENDED")

            # Extract data for event creation
            current_url = agent_data.get("current_url", "")
            thinking = agent_data.get("thinking", "")
            previous_goal_evaluation = agent_data.get("previous_goal_evaluation", "")
            memory_update = agent_data.get("memory_update", "")
            next_goal = agent_data.get("next_goal", "")
            step = agent_data.get("step", 0)

            # Process screenshot for this step
            asset_processor = AssetProcessor(agent_state, gcs_client)
            screenshot_url = ""

            # Get latest screenshot from history
            screenshots = agent.history.screenshots()
            if screenshots:
                latest_screenshot = screenshots[-1]
                if latest_screenshot:
                    # Generate UUID-based filename
                    screenshot_filename = f"{uuid.uuid4()}.png"
                    assets_dir = agent_state.file_session_run_dir(run_id)
                    screenshot_url = asset_processor.process_screenshot(
                        latest_screenshot, screenshot_filename, run_id, assets_dir
                    )

            # Create step completed event
            step_completed_event = pb2.AgentEvent(
                run_step_completed=pb2.AgentEvent.AgentRunStepCompleted(
                    url_visited=current_url,
                    screenshot_url=screenshot_url,
                    thinking=thinking,
                    previous_goal_evaluation=previous_goal_evaluation,
                    memory_update=memory_update,
                    next_goal=next_goal
                )
            )

            # Queue the event for streaming
            event_queue.put_nowait(step_completed_event)

        except Exception as e:
            logger.warning(f"Failed to create step completed event for step {step}: {e}")

    return step_ended_hook


def create_step_started_hook(event_queue):
    """Create a step start hook that emits AgentRunStepStarted events"""
    async def step_started_hook(agent):
        try:
            # Print agent state using the common function
            await print_agent_state(agent, "STARTED")

            # Create step started event with task description
            step_started_event = pb2.AgentEvent(
                run_step_started=pb2.AgentEvent.AgentRunStepStarted(
                    task_description=agent.task
                )
            )

            # Queue the event for streaming
            event_queue.put_nowait(step_started_event)

        except Exception as e:
            logger.warning(f"Failed to create step started event: {e}")

    return step_started_hook