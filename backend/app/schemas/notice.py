from pydantic import BaseModel, Field


class NoticeRecognitionRequest(BaseModel):
    raw_text: str = Field(min_length=1)


class NoticeRecognitionResponse(BaseModel):
    raw_text: str
    title: str
    subject: str
    deadline: int
    reminder_before_minutes: int
    suggested_subtasks: list[str]
