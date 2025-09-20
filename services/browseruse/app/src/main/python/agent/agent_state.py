import logging
from typing import Optional

logger = logging.getLogger(__name__)


class AgentState:
    """Pure data container for agent session state"""

    def __init__(self, session_id: str):
        self.session_id = session_id
        self.llm = None

        # Configuration for step execution
        self.extend_system_prompt: Optional[str] = None
        self.sensitive_data: Optional[dict] = None
        self.initial_url: Optional[str] = None

        # Tracking state
        self.step_counter: int = 0
        self.include_assets: bool = True  # Default to True (includes screenshots and GIF)

        logger.info(f"AgentState created: session_id={session_id}")