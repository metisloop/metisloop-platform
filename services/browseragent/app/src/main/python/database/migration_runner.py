"""
Database migration runner for browseragent service using Yoyo migrations.
"""

import logging
import os
from pathlib import Path

import psycopg2
from yoyo import get_backend, read_migrations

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

    # Add SSL mode and search_path for remote connections
    # search_path ensures all Yoyo tables (including yoyo_lock) are created in browseragent schema
    if is_localhost(host):
        return f"{base_url}?options=-csearch_path%3Dbrowseragent"
    else:
        return f"{base_url}?sslmode=require&options=-csearch_path%3Dbrowseragent"


def run_migrations():
    """
    Run database migrations using Yoyo.
    This should be called at application startup.
    """
    try:
        database_url = get_database_url()
        logger.info(f"Running database migrations for browseragent service")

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

        # Create browseragent schema BEFORE instantiating Yoyo backend
        # This ensures _yoyo_migration table is created in the correct schema
        conn = psycopg2.connect(database_url)
        with conn:
            with conn.cursor() as cur:
                cur.execute("CREATE SCHEMA IF NOT EXISTS browseragent;")
                logger.info("Ensured browseragent schema exists")
        conn.close()

        # Get database backend with schema-qualified migration table
        backend = get_backend(database_url, migration_table='browseragent._yoyo_migration')

        # Set search_path for unqualified table names in migrations
        with backend.transaction():
            backend.execute("SET search_path TO browseragent")
            logger.info("Set search_path to browseragent for migrations")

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
