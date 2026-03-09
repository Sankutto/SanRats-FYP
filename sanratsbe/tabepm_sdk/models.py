"""
Pydantic models for the TABEPM Python SDK.

These models match the Java SDK's data structures exactly to ensure
protocol compatibility over HTTP/JSON.
"""

from pydantic import BaseModel
from typing import Optional, Dict, Any, List
from enum import Enum


class ExecutionMode(str, Enum):
    """Execution mode for extension points."""
    BEFORE = "BEFORE"
    AFTER = "AFTER"
    REPLACE = "REPLACE"


class FallbackPolicy(str, Enum):
    """Fallback policy when customization fails."""
    USE_DEFAULT = "USE_DEFAULT"
    FAIL = "FAIL"
    RETRY = "RETRY"
    SKIP = "SKIP"


class BindingInfo(BaseModel):
    """
    Binding information from TABEPM service.
    Maps a tenant's extension point to a customization endpoint.

    Matches Java: com.sanrats.tabepm.sdk.model.BindingInfo
    """
    extension_point_key: str
    customization_id: str
    service_endpoint: str
    execution_mode: str = "BEFORE"
    fallback_policy: str = "USE_DEFAULT"
    timeout_ms: Optional[int] = 5000
    priority: Optional[int] = 0
    active: bool = True

    class Config:
        populate_by_name = True


class SessionCustomizations(BaseModel):
    """
    All customization bindings for a tenant session.
    Fetched from TABEPM service and cached locally.

    Matches Java: com.sanrats.tabepm.sdk.model.SessionCustomizations
    """
    customization_key: str
    tenant_id: str
    tenant_name: str
    bindings: List[BindingInfo] = []
    binding_map: Optional[Dict[str, BindingInfo]] = None

    def get_binding(self, extension_point_key: str) -> Optional[BindingInfo]:
        """Get binding for a specific extension point key."""
        for binding in self.bindings:
            if binding.extension_point_key == extension_point_key and binding.active:
                return binding
        return None


class CustomizationRequest(BaseModel):
    """
    Request payload sent TO customization services.

    Matches Java: com.sanrats.tabepm.sdk.model.CustomizationRequest
    Field names use camelCase for JSON compatibility with Java services.
    """
    extensionPointKey: str
    tenantId: str
    customizationKey: str
    userId: Optional[str] = None
    requestId: Optional[str] = None
    payload: Optional[Any] = None
    previousResults: Optional[Any] = None
    metadata: Optional[Dict[str, Any]] = None


class CustomizationResponse(BaseModel):
    """
    Response payload received FROM customization services.

    Matches Java: com.sanrats.tabepm.sdk.model.CustomizationResponse
    """
    success: bool = False
    result: Optional[Any] = None
    errorMessage: Optional[str] = None
    errorCode: Optional[str] = None
    skipDefault: bool = False
    metadata: Optional[Dict[str, Any]] = None
