#!/usr/bin/env python3
"""
Clean example of using the Persona-Aware LLM Interception System with Browser-Use

This demonstrates how to create browser agents with dynamic personas that can:
- Get distracted by shopping ads and abandon tasks
- Act confused and uncertain about web interfaces  
- Navigate with confidence and efficiency
- Or behave normally without persona modifications
"""

import asyncio
import logging
import os

from dotenv import load_dotenv
from browser_use import Agent, Browser, ChatGroq

from persona_chat_model import PersonaChatModel
from persona_type import PersonaType

# Load environment variables
load_dotenv()

# Set up logging
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

# Configuration
FORM_URL = "https://metis-test-harness.vercel.app/harness/form"
TASK = "Complete the form. You should use full name: Ian Brennan, email: ian@metisloop.com, message: Hello World!. The form should show a success message at the end."
PERSONA = PersonaType.DISTRACTED  # Change to test different personas

# Browser setup
browser = Browser(headless=True)

async def main():
    """Main execution function demonstrating persona-aware browser agent"""
    
    api_key = os.getenv("GROQ_API_KEY")
    if not api_key:
        logger.error("GROQ_API_KEY environment variable not found!")
        return
    
    base_llm = ChatGroq(model="meta-llama/llama-4-scout-17b-16e-instruct", api_key=api_key)

    adaptation_llm = ChatGroq(model="meta-llama/llama-4-scout-17b-16e-instruct", api_key=api_key)
    
    intercepting_llm = PersonaChatModel(
        base_llm=base_llm,
        persona=PERSONA,
        adaptation_llm=adaptation_llm
    )
    
    agent = Agent(
        use_vision=True,
        task=TASK,
        llm=intercepting_llm,
        browser=browser,
        initial_actions=[{"go_to_url": {"url": FORM_URL}}],
    )
    
    logger.info("🚀 Starting agent with enhanced LLM interception and persona adaptation...")
    logger.info(f"📝 Original task: {TASK}")
    logger.info(f"🎭 Active persona: {PERSONA.value}")
    

    await agent.run(max_steps=5)

if __name__ == "__main__":
    asyncio.run(main())