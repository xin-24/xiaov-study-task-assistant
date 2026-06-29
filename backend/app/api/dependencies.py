from dataclasses import dataclass
from collections.abc import AsyncIterator

from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from app.core.security import (
    AuthConfigurationError,
    InvalidAccessTokenError,
    decode_access_token,
)
from app.data.auth_database import AuthDatabase, provide_auth_database
from app.services.ai_request_limiter import (
    AiRequestLimiter,
    RateLimitExceededError,
    RateLimitReason,
    provide_ai_request_limiter,
)

bearer_scheme = HTTPBearer(auto_error=False)


@dataclass(frozen=True)
class AuthenticatedUser:
    id: int
    username: str


def require_authenticated_user(
        credentials: HTTPAuthorizationCredentials | None = Depends(bearer_scheme),
        database: AuthDatabase = Depends(provide_auth_database),
) -> AuthenticatedUser:
    if credentials is None or credentials.scheme.lower() != "bearer":
        raise _unauthorized()
    try:
        user_id = decode_access_token(credentials.credentials)
    except AuthConfigurationError as error:
        raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=str(error)) from error
    except InvalidAccessTokenError as error:
        raise _unauthorized() from error
    user = database.get_user_by_id(user_id)
    if user is None:
        raise _unauthorized()
    if not user.enabled:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="账号已停用")
    return AuthenticatedUser(id=user.id, username=user.username)


def _unauthorized() -> HTTPException:
    return HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="登录已过期，请重新登录",
        headers={"WWW-Authenticate": "Bearer"},
    )


async def enforce_ai_request_limit(
        user: AuthenticatedUser = Depends(require_authenticated_user),
        limiter: AiRequestLimiter = Depends(provide_ai_request_limiter),
) -> AsyncIterator[None]:
    try:
        lease = limiter.acquire(user.id)
    except RateLimitExceededError as error:
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail=_rate_limit_message(error.reason),
            headers={"Retry-After": str(error.retry_after_seconds)},
        ) from error
    try:
        yield
    finally:
        limiter.release(lease)


def _rate_limit_message(reason: RateLimitReason) -> str:
    if reason == RateLimitReason.USER_RATE:
        return "请求过于频繁，请稍后再试"
    if reason == RateLimitReason.USER_CONCURRENCY:
        return "请等待当前AI请求完成"
    return "当前使用人数较多，请稍后重试"
