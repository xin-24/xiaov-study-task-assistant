from typing import Literal

from pydantic import BaseModel, Field


class NoticeRecognitionRequest(BaseModel):
    raw_text: str = Field(min_length=1)


class NoticeRecognitionResponse(BaseModel):
    raw_text: str
    title: str
    subject: str
    # 缺少日期时保持为空，禁止为了满足字段要求让模型编造截止时间。
    deadline: int | None = None
    deadline_status: Literal["explicit", "time_defaulted", "missing"] = "missing"
    reminder_before_minutes: int
    source_type: str = "文字输入通知"
    evidence_text: str = ""
    ai_inference: str = ""
    submit_entry: str = ""
    deadline_time_defaulted: bool = False
    submit_entry_missing: bool = False
    clarification_questions: list[str] = Field(default_factory=list)
    suggested_subtasks: list[str]
    field_sources: dict[str, str] = Field(default_factory=dict)
    # 置信度：每个字段 0~1，表示 AI 对该字段识别的确定程度
    confidence: dict = Field(default_factory=dict)
    # 材料清单：LLM 从通知中推断需要准备的材料
    materials: list[str] = Field(default_factory=list)
    # 紧急程度：normal / urgent(DDL≤48h) / overdue
    urgency: str = "normal"
