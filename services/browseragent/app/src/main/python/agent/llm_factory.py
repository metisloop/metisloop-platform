import logging
from typing import Optional

from browser_use.llm import ChatOpenAI, ChatAnthropic, ChatOpenRouter, ChatGroq

logger = logging.getLogger(__name__)


class LLMFactory:
    """Factory for creating LLM instances based on vendor and model specifications."""
    
    @staticmethod
    def create_llm(model_provider: Optional[int], model_name: Optional[str]):
        """Create the appropriate LLM instance based on provider and model name.

        Args:
            model_provider: Protobuf enum value for model provider
                         0=MODEL_PROVIDER_UNSPECIFIED, 1=MODEL_PROVIDER_OPENAI,
                         2=MODEL_PROVIDER_ANTHROPIC, 3=MODEL_PROVIDER_GROQ
            model_name: Specific model name to use
            
        Returns:
            Configured LLM instance
            
        Raises:
            ValueError: If model_provider or model_name is None or unspecified
        """
        # Validate required parameters
        if model_provider is None or model_provider == 0:
            raise ValueError("model_provider is required and cannot be MODEL_PROVIDER_UNSPECIFIED")
        
        if model_name is None or model_name.strip() == "":
            raise ValueError("model_name is required and cannot be empty")
        
        # Map protobuf enum values to provider names
        if model_provider == 1:  # MODEL_PROVIDER_OPENAI
            logger.info(f"Using OpenAI with model: {model_name}")
            return ChatOpenAI(model=model_name)
        
        elif model_provider == 2:  # MODEL_PROVIDER_ANTHROPIC
            logger.info(f"Using Anthropic with model: {model_name}")
            return ChatAnthropic(model=model_name)
        
        elif model_provider == 3:  # MODEL_PROVIDER_GROQ
            logger.info(f"Using Groq with model: {model_name}")
            return ChatGroq(model=model_name, temperature=0.0)
        
        else:
            raise ValueError(f"Unsupported model provider: {model_provider}. Supported providers: 1 (OpenAI), 2 (Anthropic), 3 (Groq)")