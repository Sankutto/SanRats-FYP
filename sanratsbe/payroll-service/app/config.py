"""Application configuration loaded from environment variables."""

import os


class Settings:
    """Payroll service configuration."""

    # Database
    DATABASE_HOST: str = os.getenv("DATABASE_HOST", "localhost")
    DATABASE_PORT: str = os.getenv("DATABASE_PORT", "5432")
    DATABASE_NAME: str = os.getenv("DATABASE_NAME", "sanratsdb")
    DATABASE_USER: str = os.getenv("DATABASE_USER", "postgres")
    DATABASE_PASSWORD: str = os.getenv("DATABASE_PASSWORD", "root")

    @property
    def DATABASE_URL(self) -> str:
        return (
            f"postgresql+asyncpg://{self.DATABASE_USER}:{self.DATABASE_PASSWORD}"
            f"@{self.DATABASE_HOST}:{self.DATABASE_PORT}/{self.DATABASE_NAME}"
        )

    # TABEPM SDK
    TABEPM_URL: str = os.getenv("TABEPM_URL", "http://localhost:8085")
    TABEPM_CACHE_TTL: int = int(os.getenv("TABEPM_CACHE_TTL", "1800"))
    TABEPM_TIMEOUT: float = float(os.getenv("TABEPM_TIMEOUT", "10.0"))
    TABEPM_SDK_ENABLED: bool = os.getenv("TABEPM_SDK_ENABLED", "true").lower() == "true"

    # Server
    SERVICE_PORT: int = int(os.getenv("SERVICE_PORT", "8084"))
    SERVICE_NAME: str = "payroll-service"


settings = Settings()
