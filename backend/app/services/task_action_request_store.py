"""Coalesce duplicate FC analysis requests by user and operation id."""

import asyncio
import time
from collections.abc import Awaitable, Callable
from dataclasses import dataclass
from typing import Any


class OperationConflictError(RuntimeError):
    """Raised when one operation id is reused for different request content."""


@dataclass
class _RequestEntry:
    fingerprint: str
    task: asyncio.Task[Any]
    expires_at: float


class TaskActionRequestStore:
    """Keep one in-flight model call and a short-lived successful result per operation."""

    def __init__(self, ttl_seconds: float = 600.0) -> None:
        self.ttl_seconds = ttl_seconds
        self._entries: dict[tuple[int, str], _RequestEntry] = {}
        self._lock = asyncio.Lock()

    async def run(
            self,
            user_id: int,
            operation_id: str,
            fingerprint: str,
            operation: Callable[[], Awaitable[Any]],
    ) -> Any:
        key = (user_id, operation_id)
        async with self._lock:
            self._discard_expired()
            entry = self._entries.get(key)
            if entry is not None and entry.fingerprint != fingerprint:
                raise OperationConflictError("操作标识已用于其他请求")
            if entry is None:
                task = asyncio.create_task(operation())
                entry = _RequestEntry(
                    fingerprint=fingerprint,
                    task=task,
                    expires_at=time.monotonic() + self.ttl_seconds,
                )
                self._entries[key] = entry
                task.add_done_callback(
                    lambda completed_task: asyncio.create_task(
                        self._finalize_entry(key, completed_task)
                    )
                )

        try:
            # 客户端断开不取消已提交的模型请求，重连可继续等待同一任务。
            return await asyncio.shield(entry.task)
        except asyncio.CancelledError:
            raise
        except Exception:
            await self._remove_failed_entry(key, entry.task)
            raise

    async def _remove_failed_entry(
            self,
            key: tuple[int, str],
            failed_task: asyncio.Task[Any],
    ) -> None:
        async with self._lock:
            current = self._entries.get(key)
            if current is not None and current.task is failed_task:
                self._entries.pop(key, None)

    async def _finalize_entry(
            self,
            key: tuple[int, str],
            completed_task: asyncio.Task[Any],
    ) -> None:
        failed = completed_task.cancelled() or completed_task.exception() is not None
        async with self._lock:
            current = self._entries.get(key)
            if current is None or current.task is not completed_task:
                return
            if failed:
                self._entries.pop(key, None)
            else:
                current.expires_at = time.monotonic() + self.ttl_seconds

    def _discard_expired(self) -> None:
        now = time.monotonic()
        expired_keys = [
            key
            for key, entry in self._entries.items()
            if entry.task.done() and entry.expires_at <= now
        ]
        for key in expired_keys:
            self._entries.pop(key, None)


_task_action_request_store = TaskActionRequestStore()


def provide_task_action_request_store() -> TaskActionRequestStore:
    return _task_action_request_store
