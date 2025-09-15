import logging
from typing import Optional

from browser_use.llm import ChatOpenAI, ChatAnthropic, ChatOpenRouter, ChatGroq

logger = logging.getLogger(__name__)


class LLMFactory:
    """Factory for creating LLM instances based on vendor and model specifications."""
    
    @staticmethod
    def create_llm(model_vendor: Optional[int], model_name: Optional[str]):
        """Create the appropriate LLM instance based on vendor and model name.
        
        Args:
            model_vendor: Protobuf enum value for model vendor
                         0=MODEL_VENDOR_UNSPECIFIED, 1=MODEL_VENDOR_OPENAI, 
                         2=MODEL_VENDOR_ANTHROPIC, 3=MODEL_VENDOR_GROQ
            model_name: Specific model name to use
            
        Returns:
            Configured LLM instance
            
        Raises:
            ValueError: If model_vendor or model_name is None or unspecified
        """
        # Validate required parameters
        if model_vendor is None or model_vendor == 0:
            raise ValueError("model_vendor is required and cannot be MODEL_VENDOR_UNSPECIFIED")
        
        if model_name is None or model_name.strip() == "":
            raise ValueError("model_name is required and cannot be empty")
        
        # Map protobuf enum values to vendor names
        if model_vendor == 1:  # MODEL_VENDOR_OPENAI
            logger.info(f"Using OpenAI with model: {model_name}")
            return ChatOpenAI(model=model_name)
        
        elif model_vendor == 2:  # MODEL_VENDOR_ANTHROPIC
            logger.info(f"Using Anthropic with model: {model_name}")
            return ChatAnthropic(model=model_name)
        
        elif model_vendor == 3:  # MODEL_VENDOR_GROQ
            logger.info(f"Using Groq with model: {model_name}")
            return ChatGroq(model=model_name, temperature=0.0)
        
        else:
            raise ValueError(f"Unsupported model vendor: {model_vendor}. Supported vendors: 1 (OpenAI), 2 (Anthropic), 3 (Groq)")