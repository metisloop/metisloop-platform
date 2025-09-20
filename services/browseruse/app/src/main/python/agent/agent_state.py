import logging
from pathlib import Path
from typing import Optional

logger = logging.getLogger(__name__)


class AgentState:
    """Pure data container for agent session state"""

    def __init__(self, session_id: str):
        self.session_id = session_id
        self.llm = None

        # Assets directory management - calculate from project structure
        # Get the project root by going up from agent_state.py to metisloop-platform/
        project_root = Path(__file__).parent.parent.parent.parent.parent.parent.parent.parent
        self.assets_base_dir = project_root / "assets"
        self.session_assets_dir = self.assets_base_dir / session_id

        # Specific asset directories
        self.recording_dir = self.session_assets_dir / "recordings"
        self.screenshot_dir = self.session_assets_dir / "screenshots"
        self.gif_dir = self.session_assets_dir / "gifs"

        # Create session assets directory and subdirectories
        self.session_assets_dir.mkdir(parents=True, exist_ok=True)
        self.recording_dir.mkdir(parents=True, exist_ok=True)
        self.screenshot_dir.mkdir(parents=True, exist_ok=True)
        self.gif_dir.mkdir(parents=True, exist_ok=True)

        # GCS bucket paths for different asset types (pure data, no client creation)
        self.recording_gcs_path = f"assets/{session_id}/recordings"
        self.screenshot_gcs_path = f"assets/{session_id}/screenshots"
        self.gif_gcs_path = f"assets/{session_id}/gifs"

        logger.info(f"Session assets directory created: {self.session_assets_dir}")
        logger.info(f"Asset subdirectories: recording={self.recording_dir}, screenshot={self.screenshot_dir}, gif={self.gif_dir}")
        logger.info(f"GCS paths: recording={self.recording_gcs_path}, screenshot={self.screenshot_gcs_path}, gif={self.gif_gcs_path}")

        # Configuration for step execution
        self.extend_system_prompt: Optional[str] = None
        self.sensitive_data: Optional[dict] = None
        self.initial_url: Optional[str] = None

        # Tracking state
        self.step_counter: int = 0
        self.include_assets: bool = True  # Default to True (includes screenshots and GIF)

        logger.info(f"AgentState created: session_id={session_id}, assets_dir={self.session_assets_dir}")