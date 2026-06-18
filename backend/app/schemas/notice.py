from pydantic import BaseModel, Field


class NoticeRecognitionRequest(BaseModel):
    raw_text: str = Field(min_length=1)


class NoticeRecognitionResponse(BaseModel):
    raw_text: str
    title: str
    subject: str
    deadline: int
    reminder_before_minutes: int
    source_type: str = "文字输入通知"
    evidence_text: str = ""
    ai_inference: str = ""
    submit_entry: str = ""
    deadline_time_defaulted: bool = False
    submit_entry_missing: bool = False
    clarification_questions: list[str] = Field(default_factory=list)
    suggested_subtasks: list[str]
    # 置信度：每个字段 0~1，表示 AI 对该字段识别的确定程度
    confidence: dict = Field(default_factory=dict)
    # 材料清单：LLM 从通知中推断需要准备的材料
    materials: list[str] = Field(default_factory=list)
    # 紧急程度：normal / urgent(DDL≤48h) / overdue
    urgency: str = "normal"
