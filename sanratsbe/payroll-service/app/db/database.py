"""
SQLAlchemy async database setup with schema-per-tenant multi-tenancy.

Equivalent to Java's TenantConnectionProvider that sets search_path per request.
"""

from sqlalchemy.ext.asyncio import create_async_engine, AsyncSession, async_sessionmaker
from sqlalchemy.orm import DeclarativeBase
from sqlalchemy import text

from ..config import settings

engine = create_async_engine(
    settings.DATABASE_URL,
    pool_size=5,
    max_overflow=15,
    pool_timeout=30,
    echo=False,
)

async_session_factory = async_sessionmaker(
    engine,
    class_=AsyncSession,
    expire_on_commit=False,
)


class Base(DeclarativeBase):
    pass


async def get_tenant_session(tenant_id: str) -> AsyncSession:
    """
    Create an async session with the search_path set to the tenant's schema.

    Equivalent to Java's TenantConnectionProvider.getConnection() which runs:
        SET search_path TO tenant_001;
    """
    session = async_session_factory()
    # Set PostgreSQL search_path to tenant's schema
    await session.execute(text(f"SET search_path TO {tenant_id}"))
    return session
