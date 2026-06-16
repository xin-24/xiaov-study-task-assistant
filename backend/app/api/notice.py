from fastapi import APIRouter, HTTPException

from app.schemas.notice import NoticeRecognitionRequest, NoticeRecognitionResponse
from app.services.notice_recognition import NoticeRecognitionError, NoticeRecognitionService
from app.services.vivo_llm import VivoLlmConfigError, VivoLlmRequestError

router = APIRouter(prefix="/ai/notice", tags=["ai"])


@router.post("/recognize", response_model=NoticeRecognitionResponse)
async def recognize_notice(request: NoticeRecognitionRequest) -> NoticeRecognitionResponse:
    service = NoticeRecognitionService()
    try:
        return await service.recognize(request.raw_text)
    except VivoLlmConfigError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc
    except VivoLlmRequestError as exc:
        raise HTTPException(status_code=502, detail=str(exc)) from exc
    except NoticeRecognitionError as exc:
        raise HTTPException(status_code=502, detail=str(exc)) from exc
