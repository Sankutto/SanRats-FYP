"""
HTTP invoker for calling customization service endpoints.

Equivalent to Java: com.sanrats.tabepm.sdk.invoker.CustomizationInvoker
Sends CustomizationRequest and receives CustomizationResponse.
"""

import logging
from typing import Any, Optional, Dict

import httpx

from .models import BindingInfo, CustomizationRequest, CustomizationResponse
from .context import RequestContext

logger = logging.getLogger(__name__)


class CustomizationInvoker:
    """Invokes customization services via HTTP POST."""

    def __init__(self):
        self._client = httpx.AsyncClient()

    async def invoke(
        self,
        binding: BindingInfo,
        payload: Any,
        previous_results: Any = None,
        metadata: Optional[Dict[str, Any]] = None,
    ) -> CustomizationResponse:
        """
        Invoke a customization service endpoint.

        Sends a POST request with CustomizationRequest body matching
        the Java SDK's format exactly (camelCase JSON fields).

        Args:
            binding: The binding info with endpoint URL and config
            payload: The method arguments / input data
            previous_results: Default method result (for AFTER mode)
            metadata: Additional context metadata

        Returns:
            CustomizationResponse from the customization service
        """
        request = CustomizationRequest(
            extensionPointKey=binding.extension_point_key,
            tenantId=RequestContext.get_tenant_id() or "",
            customizationKey=RequestContext.get_customization_key() or "",
            userId=RequestContext.get_user_id(),
            requestId=RequestContext.get_request_id(),
            payload=payload,
            previousResults=previous_results,
            metadata=metadata or {},
        )

        timeout_seconds = (binding.timeout_ms or 5000) / 1000.0
        endpoint = binding.service_endpoint

        try:
            logger.info(
                "Invoking customization [%s] at %s for extension point [%s]",
                binding.customization_id,
                endpoint,
                binding.extension_point_key,
            )

            response = await self._client.post(
                endpoint,
                json=request.model_dump(),
                timeout=timeout_seconds,
                headers={
                    "Content-Type": "application/json",
                    "X-Tenant-ID": request.tenantId,
                    "X-Customization-Key": request.customizationKey,
                },
            )

            if response.status_code == 200:
                data = response.json()
                return CustomizationResponse(**data)
            else:
                logger.warning(
                    "Customization [%s] returned HTTP %d: %s",
                    binding.customization_id,
                    response.status_code,
                    response.text[:200],
                )
                return CustomizationResponse(
                    success=False,
                    errorMessage=f"HTTP {response.status_code}: {response.text[:200]}",
                    errorCode=f"HTTP_{response.status_code}",
                )

        except httpx.TimeoutException:
            logger.error(
                "Timeout invoking customization [%s] at %s (timeout: %ss)",
                binding.customization_id,
                endpoint,
                timeout_seconds,
            )
            return CustomizationResponse(
                success=False,
                errorMessage="Customization call timed out",
                errorCode="TIMEOUT",
            )
        except Exception as e:
            logger.error(
                "Error invoking customization [%s] at %s: %s",
                binding.customization_id,
                endpoint,
                str(e),
            )
            return CustomizationResponse(
                success=False,
                errorMessage=str(e),
                errorCode="INVOCATION_ERROR",
            )

    async def close(self):
        """Close the underlying HTTP client."""
        await self._client.aclose()
