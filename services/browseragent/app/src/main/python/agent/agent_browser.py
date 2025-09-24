import asyncio
import logging
from pathlib import Path
from typing import Optional
from browser_use import Browser

logger = logging.getLogger(__name__)


class AgentBrowser:
    """Manages browser lifecycle and navigation for agent sessions"""

    def __init__(self, session_id: str, record_video_dir: Optional[str] = None):
        self.session_id = session_id
        self.record_video_dir = Path(record_video_dir) if record_video_dir else None
        self.browser: Optional[Browser] = None

        logger.info(f"AgentBrowser created: session_id={session_id}, record_video_dir={record_video_dir}")

    async def launch_browser(self, headless: bool = True) -> Browser:
        """Launch persistent browser session with Cloud Run optimizations and optional video recording"""
        logger.info(f"Launching browser session: session_id={self.session_id}, headless={headless}, record_video={self.record_video_dir is not None}")

        # Create persistent browser with keep_alive=True and Cloud Run optimizations
        self.browser = Browser(
            headless=headless,
            keep_alive=True,
            highlight_elements=True,
            user_data_dir=None,
            chromium_sandbox=False,  # Enables CHROME_DOCKER_ARGS for Cloud Run compatibility
            record_video_dir=self.record_video_dir
        )
        await self.browser.start()

        if self.record_video_dir:
            logger.info(f"Video recording enabled: videos will be saved to {self.record_video_dir}")

        logger.info(f"Browser session launched successfully: session_id={self.session_id}")
        return self.browser

    async def navigate_to_url(self, url: str) -> None:
        """Navigate to initial URL using direct browser navigation"""
        if not self.browser:
            raise RuntimeError("Browser not launched. Call launch_browser() first.")

        logger.info(f"Navigating to initial URL: {url} for session_id={self.session_id}")
        page = await self.browser.navigate_to(url, False)
        logger.info(f"Successfully navigated to: {url} for session_id={self.session_id}")

    async def stop_browser(self) -> None:
        """Stop the browser session and cleanup resources with robust error handling"""
        if not self.browser:
            logger.info(f"Browser already stopped or not initialized: session_id={self.session_id}")
            return

        logger.info(f"Stopping browser session: session_id={self.session_id}")

        try:
            # Try graceful stop first (with timeout)
            try:
                await asyncio.wait_for(self.browser.stop(), timeout=10.0)
                logger.info(f"Browser stopped gracefully: session_id={self.session_id}")
            except asyncio.TimeoutError:
                logger.warning(f"Graceful stop timed out, trying kill: session_id={self.session_id}")
                # Fall through to kill method
            except Exception as e:
                logger.warning(f"Graceful stop failed, trying kill: session_id={self.session_id}, error: {e}")
                # Fall through to kill method

            # Use kill() for forceful termination (needed for keep_alive=True, with timeout)
            try:
                await asyncio.wait_for(self.browser.kill(), timeout=15.0)
                logger.info(f"Browser killed successfully: session_id={self.session_id}")
                if self.record_video_dir:
                    logger.info(f"Video recording completed and saved to: {self.record_video_dir}")
            except asyncio.TimeoutError:
                logger.error(f"Browser kill timed out: session_id={self.session_id}")
                # Continue with cleanup even if kill times out
            except Exception as e:
                logger.error(f"Browser kill failed: session_id={self.session_id}, error: {e}")
                # Continue with cleanup even if kill fails

        except Exception as e:
            logger.error(f"Unexpected error during browser cleanup: session_id={self.session_id}, error: {e}")

        finally:
            # Always clear the browser reference to prevent memory leaks
            self.browser = None
            logger.info(f"Browser reference cleared: session_id={self.session_id}")

    def get_browser(self) -> Optional[Browser]:
        """Get the browser instance if available"""
        return self.browser

    def get_recording_files(self) -> list[Path]:
        """Get list of video recording files for this session"""
        if not self.record_video_dir:
            return []

        recording_path = Path(self.record_video_dir)
        if not recording_path.exists():
            return []

        # Find all video files (mp4, webm, avi)
        video_files = []
        for pattern in ['*.mp4', '*.webm', '*.avi']:
            video_files.extend(recording_path.glob(pattern))

        return sorted(video_files)  # Sort for consistent ordering