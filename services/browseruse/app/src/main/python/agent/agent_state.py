import logging
from typing import Optional
from browser_use import Browser
from .llm_factory import LLMFactory

logger = logging.getLogger(__name__)


class AgentState:
    """Stores all state needed to create agents for step-by-step execution"""
    
    def __init__(self, session_id: str):
        self.session_id = session_id
        
        # Persistent browser session for step-by-step execution
        self.browser: Optional[Browser] = None
        self.llm = None
        
        # Configuration for step execution
        self.extend_system_prompt: Optional[str] = None
        self.sensitive_data: Optional[dict] = None
        self.initial_url: Optional[str] = None
        
        # Tracking state
        self.step_counter: int = 0
        self.include_assets: bool = True  # Default to True (includes screenshots and GIF)
        
        logger.info(f"AgentState created: session_id={session_id}")

    async def initialize_persistent_session(self, 
                                           extend_system_prompt: Optional[str] = None,
                                           model_vendor: Optional[int] = None,
                                           model_name: Optional[str] = None,
                                           initial_url: Optional[str] = None,
                                           sensitive_data: Optional[dict] = None) -> None:
        """Initialize persistent browser session for step-by-step execution"""
        logger.info(f"Initializing persistent browser session: session_id={self.session_id}")

        # Create LLM using factory and store for reuse
        self.llm = LLMFactory.create_llm(model_vendor, model_name)
        
        # Store configuration for step execution
        self.extend_system_prompt = extend_system_prompt
        self.sensitive_data = sensitive_data
        self.initial_url = initial_url

        # Create persistent browser with keep_alive=True and Cloud Run optimizations
        self.browser = Browser(
            headless=True,
            keep_alive=True,
            highlight_elements=True,
            user_data_dir=None,
            chromium_sandbox=False,  # Enables CHROME_DOCKER_ARGS for Cloud Run compatibility
        )
        await self.browser.start()

        logger.info(f"Persistent browser session initialized successfully: session_id={self.session_id}")

    async def cleanup(self) -> None:
        """Clean up the persistent browser session"""
        if self.browser:
            await self.browser.kill()  # Use kill() to force close when keep_alive=True
            self.browser = None
        
        logger.info(f"AgentState cleaned up: session_id={self.session_id}")