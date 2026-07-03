import time
import uuid
from typing import Literal

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, Field

from app.schemas.chat import ChatMessage
from app.services.task_action_service import parse_task_action
from app.services.vivo_llm import VivoLlmConfigError, VivoLlmRequestError

router = APIRouter(prefix="/ai/task", tags=["ai"])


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
async def parse_action(request: TaskActionRequest) -> TaskActionResponse:
    """解析用户消息中的任务操作意图。"""
    try:
        result = await parse_task_action(
            request.message,
            request.current_time_millis,
            [candidate.model_dump() for candidate in request.task_candidates],
            request.recent_messages,
            request.operation_id,
        )
        return TaskActionResponse(**result)
    except (VivoLlmConfigError, VivoLlmRequestError) as exc:
        raise HTTPException(status_code=502, detail=str(exc)) from exc
    except Exception as exc:
        raise HTTPException(status_code=500, detail=f"意图解析失败: {exc}") from exc
