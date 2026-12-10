"""Application settings loaded from environment variables."""

from __future__ import annotations

from pathlib import Path
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")

    app_name: str = "GreenLoop API"
    environment: str = "development"
    database_url: str = "sqlite:///./greenloop.db"
    secret_key: str = "greenloop-dev-secret-change-in-production"
    access_token_expire_minutes: int = 60 * 24 * 7
    signed_url_ttl_seconds: int = 900
    storage_dir: Path = Path(__file__).resolve().parents[2] / "storage"
    emission_factors_csv: Path = (
        Path(__file__).resolve().parents[3]
        / "emission-engine"
        / "emission_engine"
        / "data"
        / "emission_factors.csv"
    )
    cors_origins: list[str] = [
        "http://localhost:3000",
        "http://127.0.0.1:3000",
        "http://localhost:8080",
    ]


settings = Settings()
