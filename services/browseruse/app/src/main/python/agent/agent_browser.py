import logging
from typing import Optional
from browser_use import Browser

logger = logging.getLogger(__name__)


class AgentBrowser:
    """Manages browser lifecycle and navigation for agent sessions"""

    def __init__(self, session_id: str):
        self.session_id = session_id
        self.browser: Optional[Browser] = None

        logger.info(f"AgentBrowser created: session_id={session_id}")

    async def launch_browser(self) -> Browser:
        """Launch persistent browser session with Cloud Run optimizations"""
        logger.info(f"Launching browser session: session_id={self.session_id}")

        # Create persistent browser with keep_alive=True and Cloud Run optimizations
        self.browser = Browser(
            headless=True,
            keep_alive=True,
            highlight_elements=True,
            user_data_dir=None,
            chromium_sandbox=False,  # Enables CHROME_DOCKER_ARGS for Cloud Run compatibility
        )
        await self.browser.start()

        logger.info(f"Browser session launched successfully: session_id={self.session_id}")
        return self.browser

    async def navigate_to_url(self, url: str) -> None:
        """Navigate to initial URL using direct browser navigation"""
        if not self.browser:
            raise RuntimeError("Browser not launched. Call launch_browser() first.")

        logger.info(f"Navigating to initial URL: {url} for session_id={self.session_id}")
        page = await self.browser.new_page(url)
        logger.info(f"Successfully navigated to: {url} for session_id={self.session_id}")

    async def stop_browser(self) -> None:
        """Stop the browser session and cleanup resources"""
        if self.browser:
            logger.info(f"Stopping browser session: session_id={self.session_id}")
            await self.browser.kill()  # Use kill() to force close when keep_alive=True
            self.browser = None
            logger.info(f"Browser session stopped: session_id={self.session_id}")

    def get_browser(self) -> Optional[Browser]:
        """Get the browser instance if available"""
        return self.browser