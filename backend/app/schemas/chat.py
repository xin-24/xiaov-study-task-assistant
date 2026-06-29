from typing import Literal

from pydantic import BaseModel, Field


class ChatMessage(BaseModel):
    # function 角色为 vivo Function Calling 结果回传预留。
    role: Literal["system", "user", "assistant", "function"]
    content: str = Field(min_length=1)


class ChatCompletionRequest(BaseModel):
    messages: list[ChatMessage] = Field(min_length=1)
    # 仅为兼容旧客户端保留；实际模型由后端按业务场景选择。
    model: str | None = None
    stream: bool = False


class ChatCompletionResponse(BaseModel):
    model: str
    content: str
