"""
Custom exceptions for the TABEPM Python SDK.

Matches Java:
- com.sanrats.tabepm.sdk.exception.CustomizationException
- com.sanrats.tabepm.sdk.exception.ExtensionPointException
"""


class CustomizationException(Exception):
    """Raised when a customization service call fails."""

    def __init__(
        self,
        message: str,
        customization_id: str = None,
        service_endpoint: str = None,
        cause: Exception = None,
    ):
        super().__init__(message)
        self.customization_id = customization_id
        self.service_endpoint = service_endpoint
        self.cause = cause


class ExtensionPointException(Exception):
    """Raised when an extension point execution fails with FAIL fallback policy."""

    def __init__(
        self,
        message: str,
        extension_point_key: str = None,
        tenant_id: str = None,
        cause: Exception = None,
    ):
        super().__init__(message)
        self.extension_point_key = extension_point_key
        self.tenant_id = tenant_id
        self.cause = cause
