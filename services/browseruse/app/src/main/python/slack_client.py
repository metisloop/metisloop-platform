import json
import logging
import os
import uuid
from typing import Optional

import requests

logger = logging.getLogger(__name__)


class SlackClient:
    def __init__(self):
        """Initialize SlackClient with environment variables for webhook URLs and app name."""
        self.notifications_webhook = os.getenv('SLACK_WEBHOOK_NOTIFICATIONS')
        self.alerts_webhook = os.getenv('SLACK_WEBHOOK_ALERTS')
        self.app_name = os.getenv('APP_NAME', 'services/browser-use/app')

        if not self.notifications_webhook:
            logger.warning("SLACK_WEBHOOK_NOTIFICATIONS not configured - notifications will be skipped")
        if not self.alerts_webhook:
            logger.warning("SLACK_WEBHOOK_ALERTS not configured - alerts will be skipped")

    def send_notification(self, message: str, icon: str = '') -> bool:
        """Send a notification message to the notifications webhook."""
        if not self.notifications_webhook:
            logger.debug(f"Skipping notification (no webhook): {message}")
            return False

        formatted_message = self._format_message(message, icon)
        message_id = str(uuid.uuid4())
        logger.info(f"Sending Notification message {message_id} to slack: {formatted_message}")

        return self._send_message(formatted_message, self.notifications_webhook)

    def send_alert(self, message: str, icon: str = '') -> bool:
        """Send an alert message to the alerts webhook."""
        if not self.alerts_webhook:
            logger.debug(f"Skipping alert (no webhook): {message}")
            return False

        formatted_message = self._format_message(message, icon)
        message_id = str(uuid.uuid4())
        logger.info(f"Sending Alert message {message_id} to slack: {formatted_message}")

        return self._send_message(formatted_message, self.alerts_webhook)

    def _format_message(self, message: str, icon: str = '') -> str:
        """Format message with app name and optional icon."""
        formatted = f"[{self.app_name}] {message}"
        if icon:
            formatted = f"{icon} {formatted}"
        return formatted

    def _send_message(self, message: str, webhook_url: str) -> bool:
        """Send message to Slack webhook URL."""
        try:
            payload = {"text": message}
            response = requests.post(
                webhook_url,
                json=payload,
                headers={'Content-Type': 'application/json'},
                timeout=10
            )

            if response.status_code == 200:
                logger.info("Message sent successfully")
                return True
            else:
                logger.error(f"Failed to send message: {response.status_code} {response.reason}")
                return False

        except requests.exceptions.RequestException as e:
            logger.error(f"Failed to send message: {e}")
            return False
        except Exception as e:
            logger.error(f"Unexpected error sending message: {e}")
            return False