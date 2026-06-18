from fastapi import FastAPI

from app.api.audio import router as audio_router
from app.api.chat import router as chat_router
from app.api.health import router as health_router
from app.api.notice import router as notice_router
from app.api.task_action import router as task_action_router
from app.core.config import settings


def create_app() -> FastAPI:
    app = FastAPI(
        title=settings.app_name,
        version="0.1.0",
        docs_url="/docs",
        redoc_url="/redoc",
    )
    app.include_router(chat_router, prefix=settings.api_prefix)
    app.include_router(notice_router, prefix=settings.api_prefix)
    app.include_router(audio_router, prefix=settings.api_prefix)
    app.include_router(task_action_router, prefix=settings.api_prefix)
    app.include_router(health_router, prefix=settings.api_prefix)
    return app


app = create_app()
