from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, Field

from app.services.task_action_service import parse_task_action
from app.services.vivo_llm import VivoLlmConfigError, VivoLlmRequestError

router = APIRouter(prefix="/ai/task", tags=["ai"])


class TaskActionRequest(BaseModel):
    message: str = Field(min_length=1, description="用户自然语言消息")


class TaskActionResponse(BaseModel):
    has_action: bool
    action: str
    target_task: str
    field: str
    value: str
    confidence: float
    reply: str


@router.post("/parse-action", response_model=TaskActionResponse)
async def parse_action(request: TaskActionRequest) -> TaskActionResponse:
    """解析用户消息中的任务操作意图。"""
    try:
        result = await parse_task_action(request.message)
        return TaskActionResponse(**result)
    except (VivoLlmConfigError, VivoLlmRequestError) as exc:
        raise HTTPException(status_code=502, detail=str(exc)) from exc
    except Exception as exc:
        raise HTTPException(status_code=500, detail=f"意图解析失败: {exc}") from exc
