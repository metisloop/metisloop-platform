"""
Database migration runner for browseragent service using Yoyo migrations.
"""

import logging
import os
from pathlib import Path

from yoyo import get_backend, read_migrations

logger = logging.getLogger(__name__)


def get_database_url() -> str:
    """Get database URL from environment variables"""
    host = os.getenv("DB_HOST", "localhost")
    port = os.getenv("DB_PORT", "5432")
    user = os.getenv("DB_USER", "metisloop")
    password = os.getenv("DB_PASSWORD", "metisloop")
    database = os.getenv("DB_NAME", "metisloop")

    return f"postgresql://{user}:{password}@{host}:{port}/{database}"


def run_migrations():
    """
    Run database migrations using Yoyo.
    This should be called at application startup.
    """
    try:
        database_url = get_database_url()
        logger.info(f"Running database migrations for browseragent service")

        # Get the migrations directory relative to this file
        migrations_dir = Path(__file__).parent.parent / "migrations"

        if not migrations_dir.exists():
            logger.warning(f"Migrations directory not found: {migrations_dir}")
            logger.warning("Skipping migrations. Run build to copy migration files.")
            return

        # Get database backend
        backend = get_backend(database_url)

        # Read migrations from directory
        migrations = read_migrations(str(migrations_dir))

        if not migrations:
            logger.info("No migrations found")
            return

        # Apply migrations
        with backend.lock():
            backend.apply_migrations(backend.to_apply(migrations))

        logger.info("Database migrations completed successfully")

    except Exception as e:
        logger.error(f"Failed to run database migrations: {e}")
        raise


def rollback_migrations(steps: int = 1):
    """
    Rollback the last N migrations.
    This is for manual use, not automatic.
    """
    try:
        database_url = get_database_url()
        migrations_dir = Path(__file__).parent.parent / "migrations"

        backend = get_backend(database_url)
        migrations = read_migrations(str(migrations_dir))

        with backend.lock():
            for _ in range(steps):
                backend.rollback_migrations(backend.to_rollback(migrations))

        logger.info(f"Rolled back {steps} migration(s)")

    except Exception as e:
        logger.error(f"Failed to rollback migrations: {e}")
        raise
