import os
from logging.config import fileConfig

from sqlalchemy import engine_from_config
from sqlalchemy import pool
from sqlalchemy import text

from alembic import context

# this is the Alembic Config object, which provides
# access to the values within the .ini file in use.
config = context.config

# Interpret the config file for Python logging.
# This line sets up loggers basically.
# DISABLED: We use the application's logging configuration instead
# if config.config_file_name is not None:
#     fileConfig(config.config_file_name)

# add your model's MetaData object here
# for 'autogenerate' support
# from myapp import mymodel
# target_metadata = mymodel.Base.metadata
target_metadata = None

# other values from the config, defined by the needs of env.py,
# can be acquired:
# my_important_option = config.get_main_option("my_important_option")
# ... etc.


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


def run_migrations_offline() -> None:
    """Run migrations in 'offline' mode.

    This configures the context with just a URL
    and not an Engine, though an Engine is acceptable
    here as well.  By skipping the Engine creation
    we don't even need a DBAPI to be available.

    Calls to context.execute() here emit the given string to the
    script output.

    """
    url = get_database_url()
    context.configure(
        url=url,
        target_metadata=target_metadata,
        literal_binds=True,
        dialect_opts={"paramstyle": "named"},
        version_table="alembic_version",
        version_table_schema="browseragent",
        include_schemas=True,
    )

    with context.begin_transaction():
        context.execute("CREATE SCHEMA IF NOT EXISTS browseragent")
        context.execute("SET search_path TO browseragent")
        context.run_migrations()


def run_migrations_online() -> None:
    """Run migrations in 'online' mode.

    In this scenario we need to create an Engine
    and associate a connection with the context.

    """
    # Override the sqlalchemy.url in the alembic config
    configuration = config.get_section(config.config_ini_section, {})
    configuration["sqlalchemy.url"] = get_database_url()

    connectable = engine_from_config(
        configuration,
        prefix="sqlalchemy.",
        poolclass=pool.NullPool,
    )

    with connectable.connect() as connection:
        # Ensure schema exists before running migrations
        connection.execute(text("CREATE SCHEMA IF NOT EXISTS browseragent"))
        connection.commit()

        context.configure(
            connection=connection,
            target_metadata=target_metadata,
            version_table="alembic_version",
            version_table_schema="browseragent",
            include_schemas=True,
        )

        with context.begin_transaction():
            # Set search_path for unqualified table names in migrations
            context.execute("SET search_path TO browseragent")
            context.run_migrations()


if context.is_offline_mode():
    run_migrations_offline()
else:
    run_migrations_online()
