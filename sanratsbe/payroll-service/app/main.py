"""
FastAPI application entry point for the Payroll Service.

Initializes the TABEPM Python SDK and registers all routes.
Equivalent to Java's PayrollServiceApplication.java.
"""

import logging
import sys
import os
from contextlib import asynccontextmanager

from fastapi import FastAPI

# Add parent directory to path for tabepm_sdk import
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", ".."))

from tabepm_sdk import init_sdk, SDKConfig
from tabepm_sdk.decorator import shutdown_sdk

from .config import settings
from .middleware.tenant_middleware import TenantMiddleware
from .api.routes import health, payroll

# Configure logging
logging.basicConfig(
    level=logging.DEBUG,
    format="%(asctime)s [%(levelname)s] %(name)s - %(message)s",
)
logger = logging.getLogger(__name__)


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Application lifespan events (startup / shutdown)."""
    # Startup: Initialize TABEPM SDK
    logger.info("Starting Payroll Service (Python/FastAPI) on port %s", settings.SERVICE_PORT)
    logger.info("TABEPM URL: %s", settings.TABEPM_URL)
    logger.info("Database: %s:%s/%s", settings.DATABASE_HOST, settings.DATABASE_PORT, settings.DATABASE_NAME)

    init_sdk(
        SDKConfig(
            tabepm_url=settings.TABEPM_URL,
            timeout=settings.TABEPM_TIMEOUT,
            cache_ttl=settings.TABEPM_CACHE_TTL,
            enabled=settings.TABEPM_SDK_ENABLED,
        )
    )
    logger.info("TABEPM Python SDK initialized successfully")

    yield

    # Shutdown: Cleanup SDK resources
    await shutdown_sdk()
    logger.info("Payroll Service shut down")


# Create FastAPI application
app = FastAPI(
    title="Payroll Service",
    description=(
        "Python (FastAPI) implementation of the TABEPM Payroll Service. "
        "Demonstrates language-agnostic extension point architecture with "
        "the Python TABEPM SDK (@extension_point decorator)."
    ),
    version="1.0.0",
    lifespan=lifespan,
)

# Add tenant middleware
app.add_middleware(TenantMiddleware)

# Register routes
app.include_router(health.router)
app.include_router(payroll.router)


if __name__ == "__main__":
    import uvicorn

    uvicorn.run(
        "app.main:app",
        host="0.0.0.0",
        port=settings.SERVICE_PORT,
        reload=True,
    )
