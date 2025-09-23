import logging
from util.asset_processor import AssetProcessor
from metisloop.services.browseruse.api import agent_service_pb2 as pb2

logger = logging.getLogger(__name__)


def create_streaming_step_callback(run_id: str, agent_state, gcs_client, event_queue):
    """Create a step callback that emits streaming events"""
    def streaming_step_callback(browser_state, agent_output, step: int) -> None:
        # Print thoughts as before (import on_step_callback from run_agent)
        from .run_agent import on_step_callback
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
                    thinking=agent_output.thinking,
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