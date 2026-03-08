"""
SDK configuration.

Equivalent to Java: com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties
"""

from pydantic import BaseModel


class SDKConfig(BaseModel):
    """Configuration for the TABEPM Python SDK."""

    # TABEPM service URL
    tabepm_url: str = "http://localhost:8085"

    # HTTP client timeout in seconds
    timeout: float = 10.0

    # Default customization call timeout in milliseconds
    default_timeout_ms: int = 5000

    # Retry attempts for RETRY fallback policy
    retry_attempts: int = 1

    # Cache settings
    cache_maxsize: int = 1000
    cache_ttl: int = 1800  # 30 minutes in seconds

    # Feature flags
    enabled: bool = True
    log_invocations: bool = True
    log_customization_calls: bool = True
