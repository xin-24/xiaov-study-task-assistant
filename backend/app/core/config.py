from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict

BACKEND_DIR = Path(__file__).resolve().parents[2]


class Settings(BaseSettings):
    app_name: str = "小V学习任务官后端"
    app_env: str = "local"
    api_prefix: str = "/api/v1"
    vivo_ai_base_url: str = "https://api-ai.vivo.com.cn"
    vivo_ai_chat_path: str = "/v1/chat/completions"
    vivo_ocr_path: str = "/ocr/general_recognition"
    # 模型名称只在后端配置，Android 客户端不参与路由。
    vivo_ai_fast_model: str = "Doubao-Seed-2.0-lite"
    vivo_ai_reasoning_model: str = "Doubao-Seed-2.0-pro"
    vivo_ai_fallback_model: str = "qwen3.5-plus"
    vivo_ai_fallback_enabled: bool = False
    vivo_app_id: str = ""
    vivo_app_key: str = ""
    # 内层模型调用必须早于 Android 的 FC 读取超时结束，才能返回可识别错误。
    vivo_ai_fast_timeout_seconds: float = 25.0
    vivo_ai_reasoning_timeout_seconds: float = 45.0
    vivo_ai_total_timeout_seconds: float = 50.0
    # 保留旧配置键兼容已有部署和手工检查脚本。
    vivo_ai_timeout_seconds: float = 50.0
    vivo_ocr_timeout_seconds: float = 10.0
    vivo_asr_ws_url: str = "wss://api-ai.vivo.com.cn/asr/v2"
    vivo_asr_engine_id: str = "shortasrinput"
    vivo_asr_timeout_seconds: float = 75.0
    vivo_asr_end_vad_time_ms: int = 2_000
    auth_database_path: Path = Path("data/auth.db")
    jwt_secret: str = ""
    jwt_issuer: str = "xiaov-task-backend"
    jwt_expire_minutes: int = 7 * 24 * 60
    registration_invite_code: str = ""
    max_registered_users: int = 30
    ai_rate_limit_per_minute: int = 8
    ai_max_concurrent_per_user: int = 2
    ai_max_concurrent_global: int = 8

    model_config = SettingsConfigDict(
        env_file=BACKEND_DIR / ".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    @property
    def resolved_auth_database_path(self) -> Path:
        if self.auth_database_path.is_absolute():
            return self.auth_database_path
        return BACKEND_DIR / self.auth_database_path


settings = Settings()


def validate_production_settings(config: Settings) -> None:
    """Fail startup before serving traffic when production secrets are incomplete."""
    if config.app_env.strip().lower() != "production":
        return
    missing_or_invalid: list[str] = []
    if len(config.jwt_secret.strip()) < 32:
        missing_or_invalid.append("JWT_SECRET(至少32字符)")
    if not config.registration_invite_code.strip():
        missing_or_invalid.append("REGISTRATION_INVITE_CODE")
    if not config.vivo_app_id.strip():
        missing_or_invalid.append("VIVO_APP_ID")
    if not config.vivo_app_key.strip():
        missing_or_invalid.append("VIVO_APP_KEY")
    if not config.vivo_asr_ws_url.startswith("wss://"):
        missing_or_invalid.append("VIVO_ASR_WS_URL(wss://)")
    if missing_or_invalid:
        fields = "、".join(missing_or_invalid)
        raise RuntimeError(f"生产环境配置不完整：{fields}")
