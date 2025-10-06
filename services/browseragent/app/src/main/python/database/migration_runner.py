"""
Database migration runner for browseragent service using Alembic migrations.
"""

import logging
import os
from pathlib import Path

from alembic import command
from alembic.config import Config

logger = logging.getLogger(__name__)


def is_localhost(host: str) -> bool:
    """Check if the host is localhost"""
    return host.lower() in ("localhost", "127.0.0.1", "::1")


def get_database_url() -> str:
    """Get database URL from environment variables with SSL support for remote connections"""
    host = os.getenv("DB_HOST")
    if not host:
        raise ValueError("DB_HOST environment variable is required")

    port = os.getenv("DB_PORT")
    if not port:
        raise ValueError("DB_PORT environment variable is required")

    name = os.getenv("DB_NAME")
    if not name:
        raise ValueError("DB_NAME environment variable is required")

    user = os.getenv("DB_USER")
    if not user:
        raise ValueError("DB_USER environment variable is required")

    password = os.getenv("DB_PASSWORD")
    if not password:
        raise ValueError("DB_PASSWORD environment variable is required")

    base_url = f"postgresql://{user}:{password}@{host}:{port}/{name}"

    # Add SSL mode for remote connections
    if is_localhost(host):
        return base_url
    else:
        return f"{base_url}?sslmode=require"


def run_migrations():
    """
    Run database migrations using Alembic.
    This should be called at application startup.
    """
    try:
        database_url = get_database_url()
        logger.info("Running database migrations for browseragent service")

        # Get migrations directory from env var or use default relative path
        migrations_dir_str = os.getenv(
            "MIGRATIONS_DIR",
            str(Path(__file__).parent.parent.parent.parent.parent.parent / "db/src/main/resources/db/migration/browseragent")
        )
        migrations_dir = Path(migrations_dir_str)
        logger.info(f"Using migrations directory: {migrations_dir}")

        if not migrations_dir.exists():
            logger.warning(f"Migrations directory not found: {migrations_dir}")
            logger.warning("Skipping migrations. Check MIGRATIONS_DIR or ensure db module exists.")
            return

        # Get the path to alembic.ini
        current_dir = Path(__file__).parent
        possible_alembic_ini_paths = [
            # Docker environment: /app/alembic.ini
            Path("/app/alembic.ini"),
            # Development environment: services/browseragent/app/alembic.ini
            current_dir.parent.parent.parent.parent / "alembic.ini",
        ]

        alembic_ini_path = None
        for path in possible_alembic_ini_paths:
            if path.exists():
                alembic_ini_path = path
                break

        if not alembic_ini_path:
            logger.warning(f"alembic.ini not found. Tried: {[str(p) for p in possible_alembic_ini_paths]}")
            logger.warning("Skipping migrations. Check alembic.ini location.")
            return

        logger.info(f"Using alembic.ini at: {alembic_ini_path}")

        # Create Alembic configuration
        alembic_cfg = Config(str(alembic_ini_path))

        # Set the database URL (this overrides the one in alembic.ini)
        alembic_cfg.set_main_option("sqlalchemy.url", database_url)

        # Set the script_location to use MIGRATIONS_DIR
        alembic_cfg.set_main_option("script_location", str(migrations_dir))

        # Run migrations to the latest version
        command.upgrade(alembic_cfg, "head")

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

        # Get the path to alembic.ini
        current_dir = Path(__file__).parent
        alembic_ini_path = current_dir.parent.parent.parent.parent / "alembic.ini"

        if not alembic_ini_path.exists():
            raise FileNotFoundError(f"alembic.ini not found at {alembic_ini_path}")

        # Create Alembic configuration
        alembic_cfg = Config(str(alembic_ini_path))
        alembic_cfg.set_main_option("sqlalchemy.url", database_url)

        # Rollback by N steps
        command.downgrade(alembic_cfg, f"-{steps}")

        logger.info(f"Rolled back {steps} migration(s)")

    except Exception as e:
        logger.error(f"Failed to rollback migrations: {e}")
        raise
