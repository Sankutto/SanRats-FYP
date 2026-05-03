"""
In-memory binding cache with TTL expiration.

Equivalent to Java: com.sanrats.tabepm.sdk.cache.BindingCache
Uses cachetools TTLCache for automatic expiration.
"""

import logging
from typing import Optional
from cachetools import TTLCache

from .models import SessionCustomizations, BindingInfo

logger = logging.getLogger(__name__)


class BindingCache:
    """
    TTL-based in-memory cache for session customizations.

    Caches SessionCustomizations objects keyed by customization_key.
    Entries expire after the configured TTL (default 30 minutes).
    """

    def __init__(self, maxsize: int = 1000, ttl: int = 1800):
        self._cache: TTLCache = TTLCache(maxsize=maxsize, ttl=ttl)

    def get_session(self, customization_key: str) -> Optional[SessionCustomizations]:
        """Get cached session customizations."""
        return self._cache.get(customization_key)

    def set_session(self, customization_key: str, session: SessionCustomizations):
        """Cache session customizations."""
        self._cache[customization_key] = session
        logger.debug("Cached session for customization key: %s", customization_key)

    def get_binding(
        self, customization_key: str, extension_point_key: str
    ) -> Optional[BindingInfo]:
        """Get a specific binding from cached session."""
        session = self.get_session(customization_key)
        if session:
            return session.get_binding(extension_point_key)
        return None

    def invalidate(self, customization_key: str):
        """Remove a specific session from cache."""
        self._cache.pop(customization_key, None)

    def clear(self):
        """Clear entire cache."""
        self._cache.clear()
