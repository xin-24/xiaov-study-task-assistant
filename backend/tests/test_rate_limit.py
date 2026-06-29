import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.services.ai_request_limiter import (
    AiRequestLimiter,
    RateLimitExceededError,
    RateLimitReason,
    provide_ai_request_limiter,
)


def test_sliding_window_rejects_then_recovers() -> None:
    now = [100.0]
    limiter = AiRequestLimiter(2, 2, 8, clock=lambda: now[0])
    first = limiter.acquire(1)
    limiter.release(first)
    second = limiter.acquire(1)
    limiter.release(second)

    with pytest.raises(RateLimitExceededError) as error_info:
        limiter.acquire(1)

    assert error_info.value.reason == RateLimitReason.USER_RATE
    assert error_info.value.retry_after_seconds == 60
    now[0] += 61.0
    recovered = limiter.acquire(1)
    limiter.release(recovered)


def test_concurrency_limits_user_and_global_capacity() -> None:
    limiter = AiRequestLimiter(100, 2, 3)
    first = limiter.acquire(1)
    second = limiter.acquire(1)

    with pytest.raises(RateLimitExceededError) as user_error:
        limiter.acquire(1)
    assert user_error.value.reason == RateLimitReason.USER_CONCURRENCY

    third = limiter.acquire(2)
    with pytest.raises(RateLimitExceededError) as global_error:
        limiter.acquire(3)
    assert global_error.value.reason == RateLimitReason.GLOBAL_CONCURRENCY

    limiter.release(first)
    limiter.release(second)
    limiter.release(third)
    available_again = limiter.acquire(3)
    limiter.release(available_again)


def test_ai_endpoint_returns_429_and_retry_after() -> None:
    limiter = AiRequestLimiter(2, 2, 8)
    app.dependency_overrides[provide_ai_request_limiter] = lambda: limiter
    client = TestClient(app)

    first = client.post(
        "/api/v1/ai/chat",
        json={"messages": [{"role": "user", "content": "你好"}]},
    )
    second = client.post(
        "/api/v1/ai/chat",
        json={"messages": [{"role": "user", "content": "你好"}]},
    )
    rejected = client.post(
        "/api/v1/ai/chat",
        json={"messages": [{"role": "user", "content": "你好"}]},
    )

    assert first.status_code == 200
    assert second.status_code == 200
    assert rejected.status_code == 429
    assert rejected.headers["retry-after"]
    assert "频繁" in rejected.json()["detail"]
