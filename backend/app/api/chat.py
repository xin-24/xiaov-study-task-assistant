from fastapi import APIRouter, HTTPException
from fastapi.responses import StreamingResponse

from app.schemas.chat import ChatCompletionRequest, ChatCompletionResponse
from app.services.vivo_llm import VivoLlmConfigError, VivoLlmRequestError, VivoLlmService

router = APIRouter(prefix="/ai", tags=["ai"])


@router.post("/chat", response_model=ChatCompletionResponse)
async def chat_completion(request: ChatCompletionRequest) -> ChatCompletionResponse:
    service = VivoLlmService()
    try:
        return await service.chat(request)
    except VivoLlmConfigError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc
    except VivoLlmRequestError as exc:
        raise HTTPException(status_code=502, detail=str(exc)) from exc


@router.post("/chat/stream")
async def chat_completion_stream(request: ChatCompletionRequest) -> StreamingResponse:
    service = VivoLlmService()
    try:
        service.validate_config()
        stream = service.stream_chat(request)
    except VivoLlmConfigError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc
    return StreamingResponse(stream, media_type="text/event-stream")
