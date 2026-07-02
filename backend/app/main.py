import asyncio
from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI

from app.api.auth import router as auth_router
from app.api.dependencies import enforce_ai_request_limit
from app.api.audio import asr_router, router as audio_router
from app.api.chat import router as chat_router
from app.api.health import router as health_router
from app.api.notice import router as notice_router
from app.api.task_action import router as task_action_router
from app.core.config import settings, validate_production_settings
from app.data.auth_database import provide_auth_database
from app.services.ai_request_limiter import provide_ai_request_limiter
from app.services.vivo_llm import close_shared_http_client


@asynccontextmanager
async def lifespan(_app: FastAPI):
    """Initialize lightweight persistence and close shared clients on shutdown."""
    validate_production_settings(settings)
    await asyncio.to_thread(provide_auth_database().initialize)
    provide_ai_request_limiter()
    yield
    await close_shared_http_client()


def create_app() -> FastAPI:
    app = FastAPI(
        title=settings.app_name,
        version="0.1.0",
        docs_url="/docs",
        redoc_url="/redoc",
        lifespan=lifespan,
    )
    protected_ai = [Depends(enforce_ai_request_limit)]
    app.include_router(auth_router, prefix=settings.api_prefix)
    app.include_router(chat_router, prefix=settings.api_prefix, dependencies=protected_ai)
    app.include_router(notice_router, prefix=settings.api_prefix, dependencies=protected_ai)
    app.include_router(audio_router, prefix=settings.api_prefix, dependencies=protected_ai)
    app.include_router(asr_router, prefix=settings.api_prefix, dependencies=protected_ai)
    app.include_router(task_action_router, prefix=settings.api_prefix, dependencies=protected_ai)
    app.include_router(health_router, prefix=settings.api_prefix)
    return app


app = create_app()
