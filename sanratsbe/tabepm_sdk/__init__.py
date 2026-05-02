"""
TABEPM Python SDK - Tenant-Aware Backend Extension Point Management

A Python implementation of the TABEPM Extension Point SDK,
demonstrating language-agnostic architecture compatibility with
the Java-based TABEPM ecosystem.

Usage:
    from tabepm_sdk import extension_point, ExecutionMode, FallbackPolicy, RequestContext, init_sdk
    from tabepm_sdk.config import SDKConfig

    # Initialize on app startup
    init_sdk(SDKConfig(tabepm_url="http://localhost:8085"))

    # Decorate methods with extension points
    @extension_point(key="payroll.salary.calculation", mode=ExecutionMode.REPLACE)
    async def calculate_salary(employee_id: int) -> dict:
        return {"base_salary": 5000}
"""

from .models import ExecutionMode, FallbackPolicy, BindingInfo, SessionCustomizations
from .context import RequestContext
from .decorator import extension_point, init_sdk
from .config import SDKConfig
from .exceptions import CustomizationException, ExtensionPointException

__all__ = [
    "extension_point",
    "init_sdk",
    "ExecutionMode",
    "FallbackPolicy",
    "BindingInfo",
    "SessionCustomizations",
    "RequestContext",
    "SDKConfig",
    "CustomizationException",
    "ExtensionPointException",
]
