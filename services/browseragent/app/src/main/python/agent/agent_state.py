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

        # Configuration for step execution
        self.extend_system_prompt: Optional[str] = None
        self.override_system_prompt: Optional[str] = None
        self.extended_user_prompt: Optional[str] = None
        self.sensitive_data: Optional[dict] = None
        self.initial_url: Optional[str] = None

        # Tracking state
        self.step_counter: int = 0
        self.include_assets: bool = True  # Default to True (includes screenshots and GIF)
        self.record_session: bool = False  # Track if recording was enabled
        self.max_run_steps: int = 3  # Will be set from StartAgentRequest

        logger.info(f"AgentState created: session_id={session_id}, assets_base_dir={self.assets_base_dir}")

    def _session_path(self) -> str:
        """Centralized session path structure: assets/[session_id]"""
        return f"assets/{self.session_id}"

    def _session_run_path(self, run_id: str) -> str:
        """Centralized session run path structure: assets/[session_id]/[run_id]"""
        return f"assets/{self.session_id}/{run_id}"

    def file_session_dir(self) -> Path:
        """Get session-level filesystem directory for recordings: assets/[session_id]"""
        session_path = self._session_path()
        # Convert to absolute path using project root (assets_base_dir.parent)
        absolute_session_dir = self.assets_base_dir.parent / session_path
        absolute_session_dir.mkdir(parents=True, exist_ok=True)
        return absolute_session_dir

    def file_session_run_dir(self, run_id: str) -> Path:
        """Get run-level filesystem directory for screenshots and gifs: assets/[session_id]/[run_id]"""
        run_path = self._session_run_path(run_id)
        # Convert to absolute path using project root (assets_base_dir.parent)
        absolute_run_dir = self.assets_base_dir.parent / run_path
        absolute_run_dir.mkdir(parents=True, exist_ok=True)
        return absolute_run_dir

    def gcs_recording_path(self, filename: str) -> str:
        """Get GCS path for recording file"""
        return f"{self._session_path()}/{filename}"

    def gcs_screenshot_path(self, run_id: str, filename: str) -> str:
        """Get GCS path for screenshot file"""
        return f"{self._session_run_path(run_id)}/{filename}"

    def gcs_gif_path(self, run_id: str, filename: str) -> str:
        """Get GCS path for gif file"""
        return f"{self._session_run_path(run_id)}/{filename}"

    def file_recording_path(self, filename: str) -> Path:
        """Get file path for recording file"""
        return self.file_session_dir() / filename

    def file_screenshot_path(self, run_id: str, filename: str) -> Path:
        """Get file path for screenshot file"""
        return self.file_session_run_dir(run_id) / filename

    def file_gif_path(self, run_id: str, filename: str) -> Path:
        """Get file path for gif file"""
        return self.file_session_run_dir(run_id) / filename