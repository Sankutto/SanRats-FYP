"""
The @extension_point decorator - core of the Python TABEPM SDK.

Equivalent to Java: com.sanrats.tabepm.sdk.aspect.ExtensionPointAspect (AOP)

This decorator intercepts method calls and executes customization logic
based on the extension point configuration, mirroring Java's @Around AOP advice.

Usage:
    @extension_point(key="payroll.salary.calculation", mode=ExecutionMode.REPLACE)
    async def calculate_salary(self, employee_id: int) -> dict:
        # Default implementation
        return {"base_salary": 5000}
"""

import functools
import logging
import asyncio
from typing import Callable, Any, Optional

from .models import ExecutionMode, FallbackPolicy, BindingInfo, CustomizationResponse
from .context import RequestContext
from .cache import BindingCache
from .client import TabepmClient
from .invoker import CustomizationInvoker
from .config import SDKConfig
from .exceptions import ExtensionPointException

logger = logging.getLogger(__name__)

# Global SDK instances (initialized on app startup via init_sdk)
_cache: Optional[BindingCache] = None
_client: Optional[TabepmClient] = None
_invoker: Optional[CustomizationInvoker] = None
_config: Optional[SDKConfig] = None


def init_sdk(config: SDKConfig):
    """
    Initialize the TABEPM Python SDK.

    Must be called once during application startup before any
    @extension_point decorated methods are invoked.

    Args:
        config: SDK configuration with TABEPM URL, cache settings, etc.
    """
    global _cache, _client, _invoker, _config
    _config = config
    _cache = BindingCache(maxsize=config.cache_maxsize, ttl=config.cache_ttl)
    _client = TabepmClient(config)
    _invoker = CustomizationInvoker()
    logger.info(
        "TABEPM Python SDK initialized (url=%s, enabled=%s)",
        config.tabepm_url,
        config.enabled,
    )


async def shutdown_sdk():
    """Cleanup SDK resources. Call during application shutdown."""
    global _client, _invoker
    if _client:
        await _client.close()
    if _invoker:
        await _invoker.close()
    logger.info("TABEPM Python SDK shut down")


def extension_point(
    key: str,
    mode: ExecutionMode = ExecutionMode.BEFORE,
    fallback_policy: FallbackPolicy = FallbackPolicy.USE_DEFAULT,
    timeout_ms: int = 0,
    description: str = "",
):
    """
    Decorator to mark a method as an extension point.

    Equivalent to Java's @ExtensionPoint annotation + ExtensionPointAspect AOP.

    Args:
        key: Unique extension point key (e.g., "payroll.salary.calculation")
        mode: BEFORE, AFTER, or REPLACE execution mode
        fallback_policy: What to do if customization fails
        timeout_ms: Override timeout (0 = use SDK default)
        description: Human-readable description
    """

    def decorator(func: Callable) -> Callable:
        @functools.wraps(func)
        async def async_wrapper(*args, **kwargs) -> Any:
            return await _execute_with_extension(
                func, args, kwargs, key, mode, fallback_policy, timeout_ms
            )

        @functools.wraps(func)
        def sync_wrapper(*args, **kwargs) -> Any:
            loop = asyncio.get_event_loop()
            return loop.run_until_complete(
                _execute_with_extension(
                    func, args, kwargs, key, mode, fallback_policy, timeout_ms
                )
            )

        if asyncio.iscoroutinefunction(func):
            return async_wrapper
        return sync_wrapper

    return decorator


async def _execute_with_extension(
    func: Callable,
    args: tuple,
    kwargs: dict,
    key: str,
    mode: ExecutionMode,
    fallback_policy: FallbackPolicy,
    timeout_ms: int,
) -> Any:
    """
    Core extension point execution logic.

    Mirrors Java ExtensionPointAspect.aroundExtensionPoint() flow:
    1. Check if SDK is enabled
    2. Check for customization key in context
    3. Look up binding in cache or fetch from TABEPM
    4. Execute based on mode (BEFORE/AFTER/REPLACE)
    5. Handle failures with fallback policy
    """
    # 1. Check if SDK is enabled
    if not _config or not _config.enabled:
        return await _call_function(func, args, kwargs)

    # 2. Get customization key from request context
    customization_key = RequestContext.get_customization_key()
    if not customization_key:
        return await _call_function(func, args, kwargs)

    # 3. Get binding from cache or fetch from TABEPM
    binding = await _resolve_binding(customization_key, key)
    if binding is None:
        return await _call_function(func, args, kwargs)

    if _config.log_invocations:
        logger.info(
            "Extension point [%s] triggered (mode=%s, tenant=%s, customization=%s)",
            key,
            mode.value,
            RequestContext.get_tenant_id(),
            customization_key,
        )

    # 4. Build payload from function arguments
    payload = _extract_payload(func, args, kwargs)

    # 5. Execute based on mode
    try:
        if mode == ExecutionMode.BEFORE:
            return await _execute_before(func, args, kwargs, binding, payload)
        elif mode == ExecutionMode.AFTER:
            return await _execute_after(func, args, kwargs, binding, payload)
        elif mode == ExecutionMode.REPLACE:
            return await _execute_replace(func, args, kwargs, binding, payload, fallback_policy)
    except ExtensionPointException:
        raise
    except Exception as e:
        logger.error("Extension point [%s] error: %s", key, str(e))
        return await _handle_fallback(func, args, kwargs, key, fallback_policy, e)


async def _resolve_binding(
    customization_key: str, extension_point_key: str
) -> Optional[BindingInfo]:
    """Resolve binding from cache or TABEPM service."""
    # Try cache first
    binding = _cache.get_binding(customization_key, extension_point_key)
    if binding is not None:
        return binding

    # Fetch from TABEPM
    session = await _client.get_session_customizations(customization_key)
    if session:
        _cache.set_session(customization_key, session)
        return session.get_binding(extension_point_key)

    return None


async def _execute_before(
    func: Callable,
    args: tuple,
    kwargs: dict,
    binding: BindingInfo,
    payload: Any,
) -> Any:
    """
    BEFORE mode: Customization runs before default logic.
    Can modify input (via modified_payload) or short-circuit (via skipDefault).
    """
    response = await _invoker.invoke(binding, payload)

    if response.success:
        # If skipDefault is true, return customization result directly
        if response.skipDefault and response.result is not None:
            return response.result
        # Otherwise proceed with default (customization may have validated/modified input)

    return await _call_function(func, args, kwargs)


async def _execute_after(
    func: Callable,
    args: tuple,
    kwargs: dict,
    binding: BindingInfo,
    payload: Any,
) -> Any:
    """
    AFTER mode: Default logic runs first, then customization enhances result.
    """
    # Execute default method first
    default_result = await _call_function(func, args, kwargs)

    # Call customization with default result as previousResults
    response = await _invoker.invoke(
        binding, payload, previous_results=default_result
    )

    if response.success and response.result is not None:
        return response.result

    # If customization fails, return default result
    return default_result


async def _execute_replace(
    func: Callable,
    args: tuple,
    kwargs: dict,
    binding: BindingInfo,
    payload: Any,
    fallback_policy: FallbackPolicy,
) -> Any:
    """
    REPLACE mode: Customization completely replaces default logic.
    """
    response = await _invoker.invoke(binding, payload)

    if response.success and response.result is not None:
        return response.result

    # Customization failed or returned no result - apply fallback
    return await _handle_fallback(
        func,
        args,
        kwargs,
        binding.extension_point_key,
        fallback_policy,
        Exception(response.errorMessage or "Customization returned no result"),
    )


async def _handle_fallback(
    func: Callable,
    args: tuple,
    kwargs: dict,
    extension_point_key: str,
    fallback_policy: FallbackPolicy,
    error: Exception,
) -> Any:
    """Handle errors based on fallback policy."""
    tenant_id = RequestContext.get_tenant_id()

    if fallback_policy == FallbackPolicy.USE_DEFAULT:
        logger.warning(
            "Extension point [%s] falling back to default (error: %s)",
            extension_point_key,
            str(error),
        )
        return await _call_function(func, args, kwargs)

    elif fallback_policy == FallbackPolicy.FAIL:
        raise ExtensionPointException(
            message=f"Extension point [{extension_point_key}] failed: {error}",
            extension_point_key=extension_point_key,
            tenant_id=tenant_id,
            cause=error,
        )

    elif fallback_policy == FallbackPolicy.RETRY:
        logger.warning(
            "Extension point [%s] retrying after error: %s",
            extension_point_key,
            str(error),
        )
        # For RETRY, we fall back to default after the failed attempt
        return await _call_function(func, args, kwargs)

    elif fallback_policy == FallbackPolicy.SKIP:
        logger.warning(
            "Extension point [%s] skipped due to error: %s",
            extension_point_key,
            str(error),
        )
        return None

    return await _call_function(func, args, kwargs)


async def _call_function(func: Callable, args: tuple, kwargs: dict) -> Any:
    """Call function, handling both sync and async."""
    if asyncio.iscoroutinefunction(func):
        return await func(*args, **kwargs)
    return func(*args, **kwargs)


def _extract_payload(func: Callable, args: tuple, kwargs: dict) -> Any:
    """
    Extract payload from function arguments for sending to customization.

    For class methods (self as first arg), skips self.
    Builds a list of positional arguments matching Java SDK's
    CustomizationRequest.payload format (arguments as a list).
    """
    # Skip 'self' for bound methods
    actual_args = list(args)
    if actual_args and hasattr(actual_args[0], "__class__") and not isinstance(
        actual_args[0], (str, int, float, bool, list, dict)
    ):
        actual_args = actual_args[1:]

    # Build arguments list (matches Java SDK: payload = arguments as list)
    arguments = list(actual_args)

    # Add kwargs values
    if kwargs:
        for value in kwargs.values():
            arguments.append(value)

    return {"arguments": arguments}
