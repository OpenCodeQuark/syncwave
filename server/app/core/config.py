from functools import lru_cache

from pydantic import model_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    app_name: str = 'SyncWave Signaling Server'
    app_version: str = '1.1.5'
    app_env: str = 'development'
    app_host: str = '0.0.0.0'
    app_port: int = 8000
    websocket_path: str = '/ws'
    protocol_version: str = '1'
    require_server_connection_pin: bool = False
    server_connection_pin: str = ''
    # Legacy setting; listener-only handshakes always skip Server PIN (see handlers).
    allow_listener_only_without_server_pin: bool = True
    redis_url: str = ''
    room_ttl_seconds: int = 21600
    max_participants_per_room: int = 20
    pin_hash_secret: str = 'change-this-in-production'
    allowed_origins: str = '*'
    log_level: str = 'INFO'
    github_redirect: str = 'https://github.com/OpenCodeQuark/syncwave'
    # Uvicorn CLI flags (Dockerfile/Procfile read these from the process env).
    forwarded_allow_ips: str = '*'
    ws_ping_interval: int = 20
    ws_ping_timeout: int = 20
    keep_alive_timeout: int = 10

    @model_validator(mode='after')
    def validate_production_secrets(self) -> 'Settings':
        if self.app_env.lower() == 'production':
            if (
                self.pin_hash_secret == 'change-this-in-production'
                or len(self.pin_hash_secret) < 32
            ):
                raise ValueError('Production PIN_HASH_SECRET must be a strong 32+ character secret.')
            if not self.require_server_connection_pin:
                raise ValueError('REQUIRE_SERVER_CONNECTION_PIN must be enabled in production.')
            if len(self.server_connection_pin) != 8 or not self.server_connection_pin.isdigit():
                raise ValueError('Production SERVER_CONNECTION_PIN must contain exactly 8 digits.')
            if self.allowed_origins.strip() in {'', '*'}:
                raise ValueError('Set explicit ALLOWED_ORIGINS for production.')
        return self

    model_config = SettingsConfigDict(
        env_file='.env',
        env_file_encoding='utf-8',
        case_sensitive=False,
        extra='ignore',
    )


@lru_cache(maxsize=1)
def get_settings() -> Settings:
    return Settings()
