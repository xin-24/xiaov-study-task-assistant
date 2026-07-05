import asyncio
import hashlib
import json
import logging
import time
import uuid
from collections.abc import AsyncIterator
from typing import Literal

from fastapi import APIRouter, Depends, HTTPException
from fastapi.responses import StreamingResponse
from pydantic import BaseModel, Field

from app.api.dependencies import AuthenticatedUser, require_authenticated_user
from app.schemas.chat import ChatMessage, ChatUserProfile
from app.services.task_action_request_store import (
    OperationConflictError,
    TaskActionRequestStore,
    provide_task_action_request_store,
)
from app.services.task_action_service import parse_task_action
from app.services.vivo_llm import VivoLlmConfigError, VivoLlmRequestError

router = APIRouter(prefix="/ai/task", tags=["ai"])
logger = logging.getLogger(__name__)
FC_HEARTBEAT_SECONDS = 3.0
FC_PROGRESS_STAGES = (
    (0, "analyzing", "正在分析任务意图…"),
    (6, "matching", "正在核对任务信息…"),
    (15, "planning", "正在生成操作方案…"),
    (30, "validating", "正在校验方案完整性…"),
)


class CandidatePlanBlock(BaseModel):
    planned_start: int = Field(gt=0)
    planned_end: int = Field(gt=0)
    planned_minutes: int = Field(ge=5, le=180)


class TaskCandidate(BaseModel):
    task_id: int = Field(gt=0)
    title: str = Field(min_length=1, max_length=80)
    course: str = Field(default="", max_length=50)
    status: str = Field(max_length=20)
    deadline: int = Field(gt=0)
    # 兼容尚未上报版本号的旧客户端；0 表示不启用乐观锁校验。
    updated_at: int = Field(default=0, ge=0)
    estimated_duration_minutes: int | None = Field(default=None, ge=1, le=720)
    planned_start: int | None = Field(default=None, gt=0)
    planned_end: int | None = Field(default=None, gt=0)
    actual_focus_minutes: int = Field(default=0, ge=0, le=100_000)
    completed_subtasks: list[str] = Field(default_factory=list, max_length=20)
    pending_subtasks: list[str] = Field(default_factory=list, max_length=20)
    plan_blocks: list[CandidatePlanBlock] = Field(default_factory=list, max_length=20)


class TaskActionRequest(BaseModel):
    message: str = Field(min_length=1, description="用户自然语言消息")
    current_time_millis: int = Field(
        default_factory=lambda: int(time.time() * 1000),
        gt=0,
        description="客户端当前 Unix 毫秒时间戳",
    )
    operation_id: str = Field(default_factory=lambda: uuid.uuid4().hex, min_length=8, max_length=64)
    task_candidates: list[TaskCandidate] = Field(default_factory=list, max_length=30)
    recent_messages: list[ChatMessage] = Field(default_factory=list, max_length=8)
    user_profile: ChatUserProfile | None = None


class StudyPlanItemResponse(BaseModel):
    task_id: int
    task_title: str
    subtasks: list[str]
    planned_start: int
    focus_minutes: int
    reminder_before_minutes: int
    expected_updated_at: int
    remaining_minutes: int
    allocated_minutes: int
    reason_codes: list[str]


class TaskActionResponse(BaseModel):
    response_type: Literal["reply", "proposal", "clarification", "invalid_proposal"]
    error_code: str
    match_type: Literal[
        "stable_id", "unique_title", "multiple_candidates", "not_found", "not_applicable"
    ]
    has_action: bool
    action: str
    target_task: str
    field: str
    value: str
    previous_value: str = ""
    confidence: float
    reply: str
    subtasks: list[str]
    planned_start: int
    focus_minutes: int
    reminder_before_minutes: int
    course: str
    deadline: int
    estimated_duration_minutes: int
    expected_updated_at: int
    target_task_id: int
    candidate_task_ids: list[int]
    operation_id: str
    study_plan_items: list[StudyPlanItemResponse]
    coverage_status: Literal["not_applicable", "full", "partial", "unknown"]
    unplanned_task_ids: list[int]


@router.post("/parse-action", response_model=TaskActionResponse)
async def parse_action(
        request: TaskActionRequest,
        user: AuthenticatedUser = Depends(require_authenticated_user),
        request_store: TaskActionRequestStore = Depends(provide_task_action_request_store),
) -> TaskActionResponse:
    """解析用户消息中的任务操作意图。"""
    try:
        return await _run_action_request(request, user, request_store)
    except OperationConflictError as exc:
        raise HTTPException(
            status_code=409,
            detail={"code": "OPERATION_ID_CONFLICT", "message": str(exc), "retryable": False},
        ) from exc
    except VivoLlmConfigError as exc:
        logger.error("task_action_config_error operation_id=%s error=%s", request.operation_id, exc)
        raise HTTPException(
            status_code=503,
            detail={"code": "MODEL_CONFIG_ERROR", "message": str(exc), "retryable": False},
        ) from exc
    except VivoLlmRequestError as exc:
        logger.warning(
            "task_action_model_error operation_id=%s code=%s error=%s",
            request.operation_id,
            exc.code,
            exc,
        )
        raise _model_http_error(exc) from exc
    except Exception as exc:
        logger.exception("task_action_failed operation_id=%s", request.operation_id)
        raise HTTPException(
            status_code=500,
            detail={"code": "AI_ANALYSIS_FAILED", "message": "AI任务分析失败", "retryable": True},
        ) from exc


@router.post("/parse-action/stream")
async def parse_action_stream(
        request: TaskActionRequest,
        user: AuthenticatedUser = Depends(require_authenticated_user),
        request_store: TaskActionRequestStore = Depends(provide_task_action_request_store),
) -> StreamingResponse:
    """流式返回FC分析进度，仅在完整校验后发送最终操作。"""
    return StreamingResponse(
        _stream_action_events(request, user, request_store),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "X-Accel-Buffering": "no",
        },
    )


async def _run_action_request(
        request: TaskActionRequest,
        user: AuthenticatedUser,
        request_store: TaskActionRequestStore,
) -> TaskActionResponse:
    return await request_store.run(
        user.id,
        request.operation_id,
        _request_fingerprint(request),
        lambda: _parse_action_once(request),
    )


async def _stream_action_events(
        request: TaskActionRequest,
        user: AuthenticatedUser,
        request_store: TaskActionRequestStore,
) -> AsyncIterator[str]:
    started_at = time.monotonic()
    operation_task = asyncio.create_task(_run_action_request(request, user, request_store))
    stage_index = 0
    yield _sse_event("progress", stage=FC_PROGRESS_STAGES[0][1], message=FC_PROGRESS_STAGES[0][2])
    try:
        while not operation_task.done():
            done, _ = await asyncio.wait(
                {operation_task},
                timeout=FC_HEARTBEAT_SECONDS,
            )
            if done:
                break
            elapsed_seconds = int(time.monotonic() - started_at)
            next_stage_index = _progress_stage_index(elapsed_seconds)
            if next_stage_index > stage_index:
                stage_index = next_stage_index
                stage = FC_PROGRESS_STAGES[stage_index]
                yield _sse_event("progress", stage=stage[1], message=stage[2])
            else:
                yield _sse_event("heartbeat", elapsed_seconds=elapsed_seconds)

        result = await operation_task
        # result 已经过完整FC解析和Pydantic校验，半截JSON永远不会下发。
        yield _sse_event("result", action=result.model_dump())
    except asyncio.CancelledError:
        operation_task.cancel()
        raise
    except OperationConflictError as error:
        yield _sse_error("OPERATION_ID_CONFLICT", str(error), retryable=False)
    except VivoLlmConfigError as error:
        logger.error("task_action_stream_config_error operation_id=%s error=%s", request.operation_id, error)
        yield _sse_error("MODEL_CONFIG_ERROR", str(error), retryable=False)
    except VivoLlmRequestError as error:
        logger.warning(
            "task_action_stream_model_error operation_id=%s code=%s error=%s",
            request.operation_id,
            error.code,
            error,
        )
        yield _sse_error(error.code, str(error), retryable=error.retryable)
    except Exception:
        logger.exception("task_action_stream_failed operation_id=%s", request.operation_id)
        yield _sse_error("AI_ANALYSIS_FAILED", "AI任务分析失败", retryable=True)
    yield "data: [DONE]\n\n"


def _progress_stage_index(elapsed_seconds: int) -> int:
    stage_index = 0
    for index, (threshold, _stage, _message) in enumerate(FC_PROGRESS_STAGES):
        if elapsed_seconds >= threshold:
            stage_index = index
    return stage_index


def _sse_event(event_type: str, **payload: object) -> str:
    event = {"type": event_type, **payload}
    return f"data: {json.dumps(event, ensure_ascii=False)}\n\n"


def _sse_error(code: str, message: str, retryable: bool) -> str:
    return _sse_event(
        "error",
        code=code,
        message=message,
        retryable=retryable,
    )


async def _parse_action_once(request: TaskActionRequest) -> TaskActionResponse:
    result = await parse_task_action(
        request.message,
        request.current_time_millis,
        [candidate.model_dump() for candidate in request.task_candidates],
        request.recent_messages,
        request.operation_id,
        request.user_profile,
    )
    return TaskActionResponse(**result)


def _request_fingerprint(request: TaskActionRequest) -> str:
    # 当前时间在重试时会自然变化，不应导致同一语义请求被判定为冲突。
    payload = request.model_dump(exclude={"current_time_millis", "operation_id"})
    encoded = json.dumps(payload, ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(encoded.encode("utf-8")).hexdigest()


def _model_http_error(error: VivoLlmRequestError) -> HTTPException:
    if error.code == VivoLlmRequestError.TIMEOUT:
        status_code = 504
    elif error.code == VivoLlmRequestError.RATE_LIMITED:
        status_code = 429
    elif error.code in {VivoLlmRequestError.BUSY, VivoLlmRequestError.NETWORK}:
        status_code = 503
    else:
        status_code = 502
    headers = {"Retry-After": "2"} if status_code in {429, 503} else None
    return HTTPException(
        status_code=status_code,
        detail={
            "code": error.code,
            "message": str(error),
            "retryable": error.retryable,
        },
        headers=headers,
    )
