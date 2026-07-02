from fastapi import APIRouter, Depends, HTTPException, Request, status

from app.api.dependencies import AuthenticatedUser, require_authenticated_user
from app.schemas.audio import AudioTranscriptionResponse
from app.schemas.notice import NoticeRecognitionResponse
from app.services.audio_pcm import (
    AudioTooLongError,
    InvalidAudioError,
    UnsupportedAudioTypeError,
    normalize_audio_to_pcm,
)
from app.services.notice_recognition import NoticeRecognitionError, NoticeRecognitionService
from app.services.vivo_asr import VivoAsrConfigError, VivoAsrRequestError, VivoAsrService
from app.services.vivo_llm import VivoLlmConfigError, VivoLlmRequestError

router = APIRouter(prefix="/ai/notice", tags=["ai"])
asr_router = APIRouter(prefix="/ai/audio", tags=["ai"])
MAX_AUDIO_UPLOAD_BYTES = 2 * 1024 * 1024


@router.post("/recognize-audio", response_model=NoticeRecognitionResponse)
async def recognize_notice_audio(
        request: Request,
        user: AuthenticatedUser = Depends(require_authenticated_user),
) -> NoticeRecognitionResponse:
    """Upload PCM/WAV, transcribe it through vivo ASR, then extract task fields."""
    raw_text = await _transcribe_request(request, user.id)
    return await _recognize_transcript(raw_text)


@asr_router.post("/transcribe", response_model=AudioTranscriptionResponse)
async def transcribe_audio(
        request: Request,
        user: AuthenticatedUser = Depends(require_authenticated_user),
) -> AudioTranscriptionResponse:
    """Upload PCM/WAV and return the transcript without task-field extraction."""
    raw_text = await _transcribe_request(request, user.id)
    return AudioTranscriptionResponse(text=raw_text)


async def _transcribe_request(request: Request, application_user_id: int) -> str:
    content_type = request.headers.get("content-type", "")
    audio_bytes = await _read_limited_audio(request)
    try:
        pcm_audio = normalize_audio_to_pcm(audio_bytes, content_type)
    except UnsupportedAudioTypeError as error:
        raise HTTPException(
            status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE,
            detail=str(error),
        ) from error
    except AudioTooLongError as error:
        raise HTTPException(
            status_code=status.HTTP_413_CONTENT_TOO_LARGE,
            detail=str(error),
        ) from error
    except InvalidAudioError as error:
        raise HTTPException(
            status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
            detail=str(error),
        ) from error

    try:
        raw_text = await VivoAsrService().transcribe(pcm_audio, application_user_id)
    except VivoAsrConfigError as error:
        raise HTTPException(
            status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
            detail=f"语音转写不可用：{error}",
        ) from error
    except VivoAsrRequestError as error:
        raise HTTPException(status_code=502, detail=f"语音转写失败：{error}") from error

    if not raw_text.strip():
        raise HTTPException(status_code=422, detail="语音转写结果为空，请重新录制")
    return raw_text.strip()


async def _read_limited_audio(request: Request) -> bytes:
    content_length = request.headers.get("content-length")
    if content_length and content_length.isdigit():
        if int(content_length) > MAX_AUDIO_UPLOAD_BYTES:
            raise _audio_too_large()

    audio_body = bytearray()
    async for chunk in request.stream():
        if len(chunk) > MAX_AUDIO_UPLOAD_BYTES - len(audio_body):
            raise _audio_too_large()
        audio_body.extend(chunk)
    if not audio_body:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="音频内容为空")
    return bytes(audio_body)


async def _recognize_transcript(raw_text: str) -> NoticeRecognitionResponse:
    try:
        return await NoticeRecognitionService().recognize(
            raw_text,
            source_type="语音通知（ASR转写）",
        )
    except (VivoLlmConfigError, VivoLlmRequestError, NoticeRecognitionError) as error:
        raise HTTPException(status_code=502, detail=str(error)) from error


def _audio_too_large() -> HTTPException:
    return HTTPException(
        status_code=status.HTTP_413_CONTENT_TOO_LARGE,
        detail="音频上传不能超过2MB，且识别时长不能超过60秒",
    )
