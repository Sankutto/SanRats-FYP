"""
FastAPI dependency injection for database sessions and services.

Provides tenant-aware database sessions based on the X-Tenant-ID header,
equivalent to Java's TenantConnectionProvider + Spring DI.
"""

from fastapi import Header, HTTPException

import sys
import os
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "..", ".."))

from tabepm_sdk.context import RequestContext
from ..db.database import get_tenant_session
from ..services.payroll_service import PayrollService


async def get_payroll_service(
    x_tenant_id: str = Header(None, alias="X-Tenant-ID"),
) -> PayrollService:
    """
    Create a PayrollService with a tenant-scoped database session.

    The tenant ID comes from the X-Tenant-ID header (set by middleware).
    Falls back to RequestContext if header dependency doesn't resolve.
    """
    tenant_id = x_tenant_id or RequestContext.get_tenant_id()
    if not tenant_id:
        raise HTTPException(
            status_code=400,
            detail="X-Tenant-ID header is required",
        )

    session = await get_tenant_session(tenant_id)
    try:
        yield PayrollService(session)
    finally:
        await session.close()
