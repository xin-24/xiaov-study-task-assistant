from typing import Literal

from pydantic import BaseModel, Field


class ChatMessage(BaseModel):
    # function 角色为 vivo Function Calling 结果回传预留。
    role: Literal["system", "user", "assistant", "function"]
    content: str = Field(min_length=1)


class ChatTaskCandidate(BaseModel):
    """Validated client task data used only as a read-only model snapshot."""

    task_id: int = Field(gt=0)
    title: str = Field(min_length=1, max_length=80)
    course: str = Field(default="", max_length=50)
    status: str = Field(max_length=20)
    deadline: int = Field(gt=0)
    updated_at: int = Field(default=0, ge=0)
    estimated_duration_minutes: int | None = Field(default=None, ge=1, le=720)
    planned_start: int | None = Field(default=None, gt=0)
    planned_end: int | None = Field(default=None, gt=0)
    actual_focus_minutes: int = Field(default=0, ge=0, le=100_000)
    completed_subtasks: list[str] = Field(default_factory=list, max_length=20)
    pending_subtasks: list[str] = Field(default_factory=list, max_length=20)


class ChatUserProfile(BaseModel):
    """User-approved local profile data; always treated as untrusted model context."""

    name: str = Field(default="", max_length=50)
    major: str = Field(default="", max_length=80)
    grade: str = Field(default="", max_length=30)
    task_preference: str = Field(default="", max_length=30)
    notes: str = Field(default="", max_length=500)


class ChatCompletionRequest(BaseModel):
    messages: list[ChatMessage] = Field(min_length=1)
    task_candidates: list[ChatTaskCandidate] = Field(default_factory=list, max_length=20)
    user_profile: ChatUserProfile | None = None
    # 仅为兼容旧客户端保留；实际模型由后端按业务场景选择。
    model: str | None = None
    stream: bool = False


class ChatCompletionResponse(BaseModel):
    model: str
    content: str
