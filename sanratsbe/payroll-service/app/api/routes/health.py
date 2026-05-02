"""
Health check endpoint.

Provides /actuator/health for compatibility with the existing
Spring Boot health check pattern used by docker-compose.yml.
"""

from fastapi import APIRouter

router = APIRouter()


@router.get("/actuator/health")
async def health_check():
    """Health check endpoint matching Spring Boot Actuator format."""
    return {
        "status": "UP",
        "components": {
            "payrollService": {"status": "UP"},
            "tabepmSdk": {"status": "UP"},
        },
    }
