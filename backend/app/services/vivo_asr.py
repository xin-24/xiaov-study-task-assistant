"""vivo ASR (Automatic Speech Recognition) service.

Calls vivo's speech-to-text API to transcribe audio into text.
Falls back to a placeholder if the API is not configured.
"""

import base64
import uuid
from typing import Any

import httpx

from app.core.config import settings


class VivoAsrConfigError(RuntimeError):
    """Raised when vivo ASR credentials are not configured."""


class VivoAsrRequestError(RuntimeError):
    """Raised when vivo ASR request fails."""


class VivoAsrService:
    """Call vivo ASR API and return transcribed text."""

    def __init__(self) -> None:
        self.base_url = settings.vivo_ai_base_url.rstrip("/")
        self.app_id = settings.vivo_app_id.strip()
        self.app_key = settings.vivo_app_key.strip()
        self.timeout_seconds = 30.0

    async def transcribe(self, audio_bytes: bytes, content_type: str = "audio/wav") -> str:
        """Transcribe audio bytes to text using vivo ASR API.

        If the ASR API is not available or fails, raises VivoAsrRequestError.
        """
        if not self.app_key or not self.app_id:
            raise VivoAsrConfigError("未配置 VIVO_APP_ID 或 VIVO_APP_KEY，请在 backend/.env 中填写后重试")

        try:
            async with httpx.AsyncClient(timeout=self.timeout_seconds) as client:
                response = await client.post(
                    self._asr_url(),
                    params={"requestId": str(uuid.uuid4())},
                    headers=self._build_headers(),
                    json=self._build_request(audio_bytes, content_type),
                )
                response.raise_for_status()
                return self._extract_text(response.json())
        except httpx.HTTPStatusError as exc:
            raise VivoAsrRequestError(self._format_http_error(exc)) from exc
        except httpx.RequestError as exc:
            raise VivoAsrRequestError(f"vivo ASR请求失败：{exc}") from exc

    def _asr_url(self) -> str:
        return f"{self.base_url}/asr/general_recognition"

    def _build_headers(self) -> dict[str, str]:
        return {
            "Authorization": f"Bearer {self.app_key}",
            "Content-Type": "application/json",
        }

    def _build_request(self, audio_bytes: bytes, content_type: str) -> dict[str, Any]:
        return {
            "businessid": f"aigc{self.app_id}",
            "requestid": str(uuid.uuid4()),
            "appid": self.app_id,
            "userdata": "",
            "seg": {
                "audio": base64.b64encode(audio_bytes).decode("utf-8"),
                "format": self._resolve_format(content_type),
                "sample_rate": 16000,
                "channels": 1,
                "bit_depth": 16,
            },
        }

    def _resolve_format(self, content_type: str) -> str:
        if "wav" in content_type:
            return "wav"
        if "mp3" in content_type:
            return "mp3"
        if "ogg" in content_type:
            return "ogg"
        if "m4a" in content_type or "mp4" in content_type:
            return "m4a"
        if "amr" in content_type:
            return "amr"
        return "wav"

    def _extract_text(self, data: dict[str, Any]) -> str:
        error_code = data.get("error_code")
        if error_code != 0:
            message = data.get("error_msg") or "asr fail"
            raise VivoAsrRequestError(f"vivo ASR识别失败：{message}")

        result = data.get("result") or {}
        text = result.get("text") or ""
        if text.strip():
            return text.strip()

        # Try alternative response formats
        segments = result.get("segments") or result.get("seg") or []
        if isinstance(segments, list):
            texts = []
            for seg in segments:
                if isinstance(seg, dict):
                    t = str(seg.get("text") or seg.get("words") or "").strip()
                    if t:
                        texts.append(t)
            if texts:
                return "".join(texts)

        return ""

    def _format_http_error(self, exc: httpx.HTTPStatusError) -> str:
        detail = exc.response.text[:300]
        return f"vivo ASR接口返回异常：HTTP {exc.response.status_code} {detail}"
