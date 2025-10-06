"""Create browseragent_llm_calls table

Revision ID: 001
Revises:
Create Date: 2025-01-01 00:00:00.000000

"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql

# revision identifiers, used by Alembic.
revision: str = '001'
down_revision: Union[str, None] = None
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    # Create ENUM type for browseragent_call_status
    # Note: SQLAlchemy will automatically create this ENUM when the table is created
    browseragent_call_status = postgresql.ENUM(
        'success',
        'failure',
        name='browseragent_call_status',
        schema='browseragent',
        create_type=True
    )

    # Create browseragent_llm_calls table
    op.create_table(
        'browseragent_llm_calls',
        sa.Column('id', sa.Integer(), nullable=False, autoincrement=True),
        sa.Column('started_at', sa.TIMESTAMP(timezone=True), nullable=False),
        sa.Column('ended_at', sa.TIMESTAMP(timezone=True), nullable=True),
        sa.Column('latency_ms', sa.Integer(), nullable=True),
        sa.Column('model_vendor', sa.VARCHAR(100), nullable=True),
        sa.Column('model_name', sa.VARCHAR(100), nullable=True),
        sa.Column('request_prompt', sa.Text(), nullable=False),
        sa.Column('response_output', sa.Text(), nullable=True),
        sa.Column('prompt_tokens', sa.Integer(), nullable=True),
        sa.Column('completion_tokens', sa.Integer(), nullable=True),
        sa.Column('total_tokens', sa.Integer(), nullable=True),
        sa.Column('status', browseragent_call_status, nullable=False, server_default='success'),
        sa.Column('error_message', sa.Text(), nullable=True),
        sa.Column('created_at', sa.TIMESTAMP(timezone=True), nullable=False, server_default=sa.text('NOW()')),
        sa.Column('updated_at', sa.TIMESTAMP(timezone=True), nullable=False, server_default=sa.text('NOW()')),
        sa.PrimaryKeyConstraint('id'),
        schema='browseragent'
    )


def downgrade() -> None:
    # Drop table
    op.drop_table('browseragent_llm_calls', schema='browseragent')

    # Drop ENUM type
    browseragent_call_status = postgresql.ENUM(
        'success',
        'failure',
        name='browseragent_call_status',
        schema='browseragent'
    )
    browseragent_call_status.drop(op.get_bind(), checkfirst=True)
