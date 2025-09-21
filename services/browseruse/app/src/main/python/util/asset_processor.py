import base64
import logging
from pathlib import Path
from typing import List, Optional

from agent.agent_state import AgentState
from util.gcs_client import GCSClient

logger = logging.getLogger(__name__)


class AssetProcessor:
    """Handles processing and storage of all assets from browser automation (screenshots, GIFs, recordings)"""

    def __init__(self, agent_state: AgentState, gcs_client: GCSClient):
        self.agent_state = agent_state
        self.gcs_client = gcs_client
        self.use_gcs = gcs_client.is_available()

    def process_screenshots(self, history_screenshots: Optional[List[str]], run_id: str) -> List[str]:
        """
        Process screenshots from browser history and return list of screenshot URLs.

        Args:
            history_screenshots: List of base64-encoded screenshots from browser history
            run_id: Unique run identifier

        Returns:
            List of screenshot URLs (GCS URLs or local paths)
        """
        if not self.agent_state.include_assets or not history_screenshots:
            return self._create_empty_list(history_screenshots)

        # Get the directory for screenshots (will create individual file paths as needed)
        assets_dir = self.agent_state.file_session_run_dir(run_id)
        screenshot_urls = []
        for i, screenshot in enumerate(history_screenshots):
            screenshot_url = self._process_single_screenshot(screenshot, i + 1, run_id, assets_dir)
            screenshot_urls.append(screenshot_url)

        return screenshot_urls

    def process_gif(self, gif_path: Path, run_id: str) -> Optional[str]:
        """
        Process a single GIF file and return its URL.

        Args:
            gif_path: Path to the generated GIF file
            run_id: Unique run identifier

        Returns:
            GIF URL (GCS URL or local path) or None if processing failed
        """
        if not gif_path.exists():
            return None

        try:
            if self.use_gcs:
                return self._upload_gif_to_gcs(gif_path, run_id)
            else:
                return self._get_local_gif_url(run_id)

        except Exception as e:
            logger.error(f"Failed to process GIF {gif_path}: {e}")
            return None

    def process_recordings(self, recording_dir: Path) -> List[str]:
        """
        Process video recording files and return list of uploaded URLs.

        Args:
            recording_dir: Directory containing video files

        Returns:
            List of successfully uploaded GCS URLs
        """
        if not recording_dir.exists():
            logger.warning(f"Recording directory does not exist: {recording_dir}")
            return []

        uploaded_urls = []
        video_files = list(recording_dir.glob("*.mp4"))

        if not video_files:
            logger.info(f"No video files found in {recording_dir}")
            return []

        for video_file in video_files:
            url = self._process_single_recording(video_file)
            if url:
                uploaded_urls.append(url)

        return uploaded_urls

    def _process_single_screenshot(self, screenshot: Optional[str], index: int, run_id: str, assets_dir: Path) -> str:
        """Process a single screenshot and return its URL"""
        if not screenshot:
            return ""

        try:
            screenshot_bytes = base64.b64decode(screenshot)
            if not screenshot_bytes:
                return ""

            screenshot_filename = f"screenshot_{index}.png"

            if self.use_gcs:
                return self._upload_screenshot_to_gcs(screenshot_bytes, screenshot_filename, run_id, index)
            else:
                return self._save_screenshot_locally(screenshot_bytes, screenshot_filename, run_id, assets_dir)

        except Exception as e:
            logger.warning(f"Failed to process screenshot {index}: {e}")
            return ""

    def _process_single_recording(self, video_file: Path) -> Optional[str]:
        """Process a single video recording file"""
        try:
            if not self.use_gcs:
                logger.info("GCS not available, keeping video file locally")
                return None

            gcs_path = self.agent_state.gcs_recording_path(video_file.name)
            gcs_url = self.gcs_client.upload_file(video_file, gcs_path, "video/mp4")

            if gcs_url:
                logger.info(f"Uploaded video to GCS: {gcs_url}")
                # Delete local video file after successful upload
                try:
                    video_file.unlink()
                    logger.info(f"Deleted local video file: {video_file}")
                except Exception as e:
                    logger.warning(f"Failed to delete local video file {video_file}: {e}")
                return gcs_url
            else:
                logger.error(f"Failed to upload video file {video_file} to GCS")
                return None

        except Exception as e:
            logger.error(f"Error uploading video file {video_file}: {e}")
            return None

    def _upload_screenshot_to_gcs(self, screenshot_bytes: bytes, filename: str, run_id: str, index: int) -> str:
        """Upload screenshot to GCS and return GCS URL"""
        gcs_path = self.agent_state.gcs_screenshot_path(run_id, filename)
        gcs_url = self.gcs_client.upload_bytes(screenshot_bytes, gcs_path, "image/png")

        if gcs_url:
            logger.info(f"Uploaded screenshot to GCS: {gcs_url}")
            return gcs_url
        else:
            logger.error(f"Failed to upload screenshot {index} to GCS")
            return ""

    def _save_screenshot_locally(self, screenshot_bytes: bytes, filename: str, run_id: str, assets_dir: Path) -> str:
        """Save screenshot locally and return local path URL"""
        screenshot_path = assets_dir / filename

        try:
            with open(screenshot_path, "wb") as f:
                f.write(screenshot_bytes)

            screenshot_url = self.agent_state.gcs_screenshot_path(run_id, filename)
            logger.info(f"Saved screenshot to: {screenshot_path}")
            return screenshot_url

        except Exception as e:
            logger.error(f"Failed to save screenshot locally: {e}")
            return ""

    def _upload_gif_to_gcs(self, gif_path: Path, run_id: str) -> str:
        """Upload GIF to GCS and return GCS URL"""
        gcs_path = self.agent_state.gcs_gif_path(run_id, "agent_run.gif")
        gcs_url = self.gcs_client.upload_file(gif_path, gcs_path, "image/gif")

        if gcs_url:
            logger.info(f"Uploaded GIF to GCS: {gcs_url}")
            # Delete local GIF file after successful upload
            try:
                gif_path.unlink()
                logger.info(f"Deleted local GIF file: {gif_path}")
            except Exception as e:
                logger.warning(f"Failed to delete local GIF file {gif_path}: {e}")
            return gcs_url
        else:
            # Keep local file as fallback if GCS upload fails
            logger.error("GCS GIF upload failed, keeping local file")
            return self._get_local_gif_url(run_id)

    def _get_local_gif_url(self, run_id: str) -> str:
        """Get local GIF URL when GCS is not configured or upload fails"""
        return self.agent_state.gcs_gif_path(run_id, "agent_run.gif")

    def _create_empty_list(self, source_list: Optional[List]) -> List[str]:
        """Create list of empty strings for when assets are disabled or unavailable"""
        if source_list:
            return [""] * len(source_list)
        else:
            # Return empty list - the caller will handle sizing
            return []