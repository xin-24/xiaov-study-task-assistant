import json
from collections.abc import AsyncIterator

from fastapi import APIRouter, HTTPException
from fastapi.responses import StreamingResponse

from app.schemas.chat import ChatCompletionRequest, ChatCompletionResponse
from app.services.llm_router import LlmUseCase
from app.services.local_chat_responder import LocalChatResponder
from app.services.vivo_llm import VivoLlmConfigError, VivoLlmRequestError, VivoLlmService

router = APIRouter(prefix="/ai", tags=["ai"])
local_chat_responder = LocalChatResponder()


@router.post("/chat", response_model=ChatCompletionResponse)
async def chat_completion(request: ChatCompletionRequest) -> ChatCompletionResponse:
    local_answer = local_chat_responder.answer(request.messages)
    if local_answer is not None:
        return ChatCompletionResponse(model="local-rule", content=local_answer)
    service = VivoLlmService()
    try:
        return await service.chat(request, LlmUseCase.CHAT)
    except VivoLlmConfigError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc
    except VivoLlmRequestError as exc:
        raise HTTPException(status_code=502, detail=str(exc)) from exc


@router.post("/chat/stream")
async def chat_completion_stream(request: ChatCompletionRequest) -> StreamingResponse:
    local_answer = local_chat_responder.answer(request.messages)
    if local_answer is not None:
        return StreamingResponse(
            _stream_local_answer(local_answer),
            media_type="text/event-stream",
        )
    service = VivoLlmService()
    try:
        service.validate_config()
        stream = service.stream_chat(request, LlmUseCase.CHAT)
    except VivoLlmConfigError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc
    return StreamingResponse(stream, media_type="text/event-stream")


async def _stream_local_answer(answer: str) -> AsyncIterator[str]:
    event = json.dumps({"content": answer}, ensure_ascii=False)
    yield f"data: {event}\n\n"
    yield "data: [DONE]\n\n"
