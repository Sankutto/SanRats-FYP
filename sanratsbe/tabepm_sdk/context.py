"""
Request context management using Python contextvars.

Equivalent to Java's TenantContext (ThreadLocal-based) but using
Python's contextvars which are async-safe and work correctly with
asyncio tasks.
"""

from contextvars import ContextVar
from typing import Optional

_customization_key: ContextVar[Optional[str]] = ContextVar("customization_key", default=None)
_tenant_id: ContextVar[Optional[str]] = ContextVar("tenant_id", default=None)
_user_id: ContextVar[Optional[str]] = ContextVar("user_id", default=None)
_request_id: ContextVar[Optional[str]] = ContextVar("request_id", default=None)


class RequestContext:
    """
    Holds request-scoped tenant and customization information.

    Equivalent to Java: com.sanrats.common.multitenancy.TenantContext
    Uses Python contextvars instead of Java ThreadLocal for async safety.
    """

    @staticmethod
    def set_customization_key(key: str):
        _customization_key.set(key)

    @staticmethod
    def get_customization_key() -> Optional[str]:
        return _customization_key.get()

    @staticmethod
    def set_tenant_id(tenant_id: str):
        _tenant_id.set(tenant_id)

    @staticmethod
    def get_tenant_id() -> Optional[str]:
        return _tenant_id.get()

    @staticmethod
    def set_user_id(user_id: str):
        _user_id.set(user_id)

    @staticmethod
    def get_user_id() -> Optional[str]:
        return _user_id.get()

    @staticmethod
    def set_request_id(request_id: str):
        _request_id.set(request_id)

    @staticmethod
    def get_request_id() -> Optional[str]:
        return _request_id.get()

    @staticmethod
    def clear():
        _customization_key.set(None)
        _tenant_id.set(None)
        _user_id.set(None)
        _request_id.set(None)
