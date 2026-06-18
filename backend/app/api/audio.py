from fastapi import APIRouter, HTTPException, Request, status

from app.schemas.notice import NoticeRecognitionResponse
from app.services.notice_recognition import NoticeRecognitionError, NoticeRecognitionService
from app.services.vivo_asr import VivoAsrConfigError, VivoAsrRequestError, VivoAsrService
from app.services.vivo_llm import VivoLlmConfigError, VivoLlmRequestError

router = APIRouter(prefix="/ai/notice", tags=["ai"])
MAX_AUDIO_BYTES = 10 * 1024 * 1024  # 10MB


@router.post("/recognize-audio", response_model=NoticeRecognitionResponse)
async def recognize_notice_audio(request: Request) -> NoticeRecognitionResponse:
    """接收音频文件，先ASR转写为文本，再识别任务字段。"""
    content_type = request.headers.get("content-type", "").split(";", 1)[0].strip().lower()
    if not content_type.startswith("audio/"):
        raise HTTPException(
            status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE,
            detail="请上传音频文件",
        )

    audio_bytes = await request.body()
    if not audio_bytes:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="音频内容为空")
    if len(audio_bytes) > MAX_AUDIO_BYTES:
        raise HTTPException(status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE, detail="音频不能超过10MB")

    # Step 1: ASR转写
    asr_service = VivoAsrService()
    try:
        raw_text = await asr_service.transcribe(audio_bytes, content_type)
    except (VivoAsrConfigError, VivoAsrRequestError) as exc:
        raise HTTPException(status_code=502, detail=f"语音转写失败：{exc}") from exc

    if not raw_text.strip():
        raise HTTPException(status_code=422, detail="语音转写结果为空，请重新录制")

    # Step 2: 识别任务字段
    notice_service = NoticeRecognitionService()
    try:
        return await notice_service.recognize(raw_text, source_type="语音通知（ASR转写）")
    except (VivoLlmConfigError, VivoLlmRequestError, NoticeRecognitionError) as exc:
        raise HTTPException(status_code=502, detail=str(exc)) from exc
