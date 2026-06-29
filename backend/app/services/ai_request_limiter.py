import math
import threading
import time
from collections import defaultdict, deque
from collections.abc import Callable
from dataclasses import dataclass
from enum import Enum
from functools import lru_cache

from app.core.config import settings


class RateLimitReason(str, Enum):
    USER_RATE = "user_rate"
    USER_CONCURRENCY = "user_concurrency"
    GLOBAL_CONCURRENCY = "global_concurrency"


class RateLimitExceededError(RuntimeError):
    def __init__(self, reason: RateLimitReason, retry_after_seconds: int) -> None:
        super().__init__(reason.value)
        self.reason = reason
        self.retry_after_seconds = retry_after_seconds


@dataclass(frozen=True)
class AiRequestLease:
    user_id: int


class AiRequestLimiter:
    """Single-process limiter for the competition's one-worker deployment."""

    WINDOW_SECONDS = 60.0
    BUSY_RETRY_AFTER_SECONDS = 2

    def __init__(
            self,
            requests_per_minute: int,
            max_concurrent_per_user: int,
            max_concurrent_global: int,
            clock: Callable[[], float] = time.monotonic,
    ) -> None:
        if min(requests_per_minute, max_concurrent_per_user, max_concurrent_global) <= 0:
            raise ValueError("AI rate-limit settings must all be greater than zero")
        self.requests_per_minute = requests_per_minute
        self.max_concurrent_per_user = max_concurrent_per_user
        self.max_concurrent_global = max_concurrent_global
        self.clock = clock
        self._lock = threading.Lock()
        self._request_times: dict[int, deque[float]] = defaultdict(deque)
        self._active_by_user: dict[int, int] = defaultdict(int)
        self._active_global = 0

    def acquire(self, user_id: int) -> AiRequestLease:
        now = self.clock()
        with self._lock:
            request_times = self._request_times[user_id]
            self._discard_expired(request_times, now)
            if len(request_times) >= self.requests_per_minute:
                retry_after = math.ceil(self.WINDOW_SECONDS - (now - request_times[0]))
                raise RateLimitExceededError(RateLimitReason.USER_RATE, max(1, retry_after))
            if self._active_by_user[user_id] >= self.max_concurrent_per_user:
                raise RateLimitExceededError(
                    RateLimitReason.USER_CONCURRENCY,
                    self.BUSY_RETRY_AFTER_SECONDS,
                )
            if self._active_global >= self.max_concurrent_global:
                raise RateLimitExceededError(
                    RateLimitReason.GLOBAL_CONCURRENCY,
                    self.BUSY_RETRY_AFTER_SECONDS,
                )
            request_times.append(now)
            self._active_by_user[user_id] += 1
            self._active_global += 1
            return AiRequestLease(user_id=user_id)

    def release(self, lease: AiRequestLease) -> None:
        with self._lock:
            active_for_user = self._active_by_user.get(lease.user_id, 0)
            if active_for_user <= 0:
                return
            if active_for_user == 1:
                self._active_by_user.pop(lease.user_id, None)
            else:
                self._active_by_user[lease.user_id] = active_for_user - 1
            self._active_global = max(0, self._active_global - 1)

    def _discard_expired(self, request_times: deque[float], now: float) -> None:
        cutoff = now - self.WINDOW_SECONDS
        while request_times and request_times[0] <= cutoff:
            request_times.popleft()


@lru_cache(maxsize=1)
def provide_ai_request_limiter() -> AiRequestLimiter:
    return AiRequestLimiter(
        requests_per_minute=settings.ai_rate_limit_per_minute,
        max_concurrent_per_user=settings.ai_max_concurrent_per_user,
        max_concurrent_global=settings.ai_max_concurrent_global,
    )
