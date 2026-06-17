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
    vivo_ai_model: str = "Volc-DeepSeek-V3.2"
    vivo_app_id: str = ""
    vivo_app_key: str = ""
    vivo_ai_timeout_seconds: float = 60.0
    vivo_ocr_timeout_seconds: float = 10.0

    model_config = SettingsConfigDict(
        env_file=BACKEND_DIR / ".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )


settings = Settings()
