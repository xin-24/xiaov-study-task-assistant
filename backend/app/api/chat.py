from fastapi import APIRouter, HTTPException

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
