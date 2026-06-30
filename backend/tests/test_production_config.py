import pytest

from app.core.config import Settings, validate_production_settings


def test_local_environment_allows_empty_deployment_secrets() -> None:
    config = Settings(_env_file=None, app_env="local")

    validate_production_settings(config)


def test_production_environment_requires_all_secrets() -> None:
    config = Settings(_env_file=None, app_env="production")

    with pytest.raises(RuntimeError, match="JWT_SECRET.*VIVO_APP_KEY"):
        validate_production_settings(config)


def test_production_environment_accepts_complete_configuration() -> None:
    config = Settings(
        _env_file=None,
        app_env="production",
        jwt_secret="a-secure-random-secret-with-at-least-32-characters",
        registration_invite_code="competition-invite",
        vivo_app_id="vivo-app-id",
        vivo_app_key="vivo-app-key",
        vivo_asr_ws_url="wss://api-ai.vivo.com.cn/asr/v2",
    )

    validate_production_settings(config)
