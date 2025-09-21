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
        self.sensitive_data: Optional[dict] = None
        self.initial_url: Optional[str] = None

        # Tracking state
        self.step_counter: int = 0
        self.include_assets: bool = True  # Default to True (includes screenshots and GIF)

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

    def gcs_recording_path(self) -> str:
        """Get GCS path for recordings"""
        return self._session_path()

    def gcs_screenshot_path(self, run_id: str) -> str:
        """Get GCS path for screenshots"""
        return self._session_run_path(run_id)

    def gcs_gif_path(self, run_id: str) -> str:
        """Get GCS path for gifs"""
        return self._session_run_path(run_id)

    def file_recording_path(self) -> Path:
        """Get file path for recordings directory"""
        session_path = self._session_path()
        return self.assets_base_dir.parent / session_path

    def file_screenshot_path(self, run_id: str) -> Path:
        """Get file path for screenshots directory"""
        run_path = self._session_run_path(run_id)
        return self.assets_base_dir.parent / run_path

    def file_gif_path(self, run_id: str) -> Path:
        """Get file path for gifs directory"""
        run_path = self._session_run_path(run_id)
        return self.assets_base_dir.parent / run_path