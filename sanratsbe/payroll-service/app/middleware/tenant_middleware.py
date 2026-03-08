"""
Tenant middleware for extracting tenant context from request headers.

Equivalent to Java's TenantInterceptor which extracts tenant info
from JWT token and X-Tenant-ID header, then sets TenantContext.
"""

import logging
from starlette.middleware.base import BaseHTTPMiddleware
from starlette.requests import Request
from starlette.responses import Response

import sys
import os

# Add parent directory to path for tabepm_sdk import
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "..", ".."))
from tabepm_sdk.context import RequestContext

logger = logging.getLogger(__name__)


class TenantMiddleware(BaseHTTPMiddleware):
    """
    Extracts tenant and customization context from HTTP headers.

    Expected headers:
    - X-Tenant-ID: The tenant identifier (e.g., "tenant_001")
    - X-Customization-ID: The customization key (e.g., "techcorp-v2")
    - Authorization: Bearer JWT token (for future JWT parsing)

    Sets RequestContext for the duration of the request.
    """

    async def dispatch(self, request: Request, call_next) -> Response:
        # Extract tenant headers
        tenant_id = request.headers.get("X-Tenant-ID")
        customization_key = request.headers.get("X-Customization-ID")

        # Set request context
        if tenant_id:
            RequestContext.set_tenant_id(tenant_id)
        if customization_key:
            RequestContext.set_customization_key(customization_key)

        if tenant_id:
            logger.debug(
                "Tenant context set: tenant_id=%s, customization_key=%s",
                tenant_id,
                customization_key,
            )

        try:
            response = await call_next(request)
            return response
        finally:
            # Clear context after request completes
            RequestContext.clear()
