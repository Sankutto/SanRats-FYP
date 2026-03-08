"""
HTTP client for communicating with the TABEPM service.

Equivalent to Java: com.sanrats.tabepm.sdk.client.TabepmClient
Fetches session customizations (bindings) for a given customization key.
"""

import logging
import httpx
from typing import Optional

from .models import SessionCustomizations, BindingInfo
from .config import SDKConfig

logger = logging.getLogger(__name__)


class TabepmClient:
    """Async HTTP client for the TABEPM platform service."""

    def __init__(self, config: SDKConfig):
        self.base_url = config.tabepm_url.rstrip("/")
        self.timeout = config.timeout
        self._client = httpx.AsyncClient(timeout=self.timeout)

    async def get_session_customizations(
        self, customization_key: str
    ) -> Optional[SessionCustomizations]:
        """
        Fetch all bindings for a customization key from TABEPM service.

        Calls: GET /api/v1/session/customizations/{customizationKey}

        Returns SessionCustomizations with all active bindings for the tenant,
        or None if the request fails.
        """
        url = f"{self.base_url}/api/v1/session/customizations/{customization_key}"
        try:
            response = await self._client.get(url)
            if response.status_code == 200:
                data = response.json()
                # TABEPM wraps response in {"success": true, "data": {...}}
                payload = data.get("data", data)

                # Parse bindings - handle camelCase from Java
                bindings = []
                raw_bindings = payload.get("bindings", [])
                for b in raw_bindings:
                    bindings.append(
                        BindingInfo(
                            extension_point_key=b.get("extensionPointKey", ""),
                            customization_id=b.get("customizationId", ""),
                            service_endpoint=b.get("serviceEndpoint", b.get("customizationEndpoint", "")),
                            execution_mode=b.get("executionMode", "BEFORE"),
                            fallback_policy=b.get("fallbackPolicy", "USE_DEFAULT"),
                            timeout_ms=b.get("timeoutMs", 5000),
                            priority=b.get("priority", 0),
                            active=b.get("active", True),
                        )
                    )

                return SessionCustomizations(
                    customization_key=payload.get("customizationKey", customization_key),
                    tenant_id=payload.get("tenantId", ""),
                    tenant_name=payload.get("tenantName", ""),
                    bindings=bindings,
                )
            else:
                logger.warning(
                    "TABEPM returned %d for customization key: %s",
                    response.status_code,
                    customization_key,
                )
                return None
        except Exception as e:
            logger.error("Error fetching session customizations: %s", e)
            return None

    async def close(self):
        """Close the underlying HTTP client."""
        await self._client.aclose()
