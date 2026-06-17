from fastapi import APIRouter, HTTPException, Request, status

from app.schemas.notice import NoticeRecognitionRequest, NoticeRecognitionResponse
from app.services.notice_recognition import NoticeRecognitionError, NoticeRecognitionService
from app.services.vivo_llm import VivoLlmConfigError, VivoLlmRequestError
from app.services.vivo_ocr import VivoOcrConfigError, VivoOcrRequestError

router = APIRouter(prefix="/ai/notice", tags=["ai"])
MAX_NOTICE_IMAGE_BYTES = 8 * 1024 * 1024


@router.post("/recognize", response_model=NoticeRecognitionResponse)
async def recognize_notice(request: NoticeRecognitionRequest) -> NoticeRecognitionResponse:
    service = NoticeRecognitionService()
    try:
        return await service.recognize(request.raw_text)
    except (VivoLlmConfigError, VivoLlmRequestError, NoticeRecognitionError) as exc:
        raise _to_http_exception(exc) from exc


@router.post("/recognize-image", response_model=NoticeRecognitionResponse)
async def recognize_notice_image(request: Request) -> NoticeRecognitionResponse:
    content_type = request.headers.get("content-type", "").split(";", 1)[0].strip().lower()
    if not content_type.startswith("image/"):
        raise HTTPException(
            status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE,
            detail="请上传图片文件",
        )

    image_bytes = await request.body()
    if not image_bytes:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="图片内容为空")
    if len(image_bytes) > MAX_NOTICE_IMAGE_BYTES:
        raise HTTPException(status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE, detail="图片不能超过8MB")

    service = NoticeRecognitionService()
    try:
        return await service.recognize_image(image_bytes, content_type)
    except (
        VivoLlmConfigError,
        VivoLlmRequestError,
        VivoOcrConfigError,
        VivoOcrRequestError,
        NoticeRecognitionError,
    ) as exc:
        raise _to_http_exception(exc) from exc


def _to_http_exception(exc: Exception) -> HTTPException:
    if isinstance(exc, (VivoLlmConfigError, VivoOcrConfigError)):
        return HTTPException(status_code=503, detail=str(exc))
    return HTTPException(status_code=502, detail=str(exc))
