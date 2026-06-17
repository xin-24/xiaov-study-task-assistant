import base64
import uuid
from typing import Any

import httpx

from app.core.config import settings


class VivoOcrConfigError(RuntimeError):
    """Raised when vivo OCR credentials are not configured."""


class VivoOcrRequestError(RuntimeError):
    """Raised when vivo OCR request fails."""


class VivoOcrService:
    """Call vivo general OCR and return plain recognized text."""

    def __init__(self) -> None:
        self.base_url = settings.vivo_ai_base_url.rstrip("/")
        self.ocr_path = settings.vivo_ocr_path
        self.app_id = settings.vivo_app_id.strip()
        self.app_key = settings.vivo_app_key.strip()
        self.timeout_seconds = settings.vivo_ocr_timeout_seconds

    async def recognize_text(self, image_bytes: bytes) -> str:
        self._ensure_credentials()
        try:
            async with httpx.AsyncClient(timeout=self.timeout_seconds) as client:
                response = await client.post(
                    self._ocr_url(),
                    params={"requestId": str(uuid.uuid4())},
                    headers=self._build_headers(),
                    data=self._build_form(image_bytes),
                )
                response.raise_for_status()
                return self._extract_text(response.json())
        except httpx.HTTPStatusError as exc:
            raise VivoOcrRequestError(self._format_http_error(exc)) from exc
        except httpx.RequestError as exc:
            raise VivoOcrRequestError(f"vivo OCR请求失败：{exc}") from exc

    def _ensure_credentials(self) -> None:
        if not self.app_key or not self.app_id:
            raise VivoOcrConfigError("未配置 VIVO_APP_ID 或 VIVO_APP_KEY，请在 backend/.env 中填写后重试")

    def _ocr_url(self) -> str:
        path = self.ocr_path if self.ocr_path.startswith("/") else f"/{self.ocr_path}"
        return f"{self.base_url}{path}"

    def _build_headers(self) -> dict[str, str]:
        return {
            "Authorization": f"Bearer {self.app_key}",
            "Content-Type": "application/x-www-form-urlencoded",
        }

    def _build_form(self, image_bytes: bytes) -> dict[str, str]:
        return {
            "image": base64.b64encode(image_bytes).decode("utf-8"),
            "pos": "2",
            "businessid": f"aigc{self.app_id}",
            "sessid": str(uuid.uuid4()),
        }

    def _extract_text(self, data: dict[str, Any]) -> str:
        error_code = data.get("error_code")
        if error_code != 0:
            message = data.get("error_msg") or "ocr fail"
            raise VivoOcrRequestError(f"vivo OCR识别失败：{message}")

        result = data.get("result") or {}
        words = self._extract_words(result.get("words"))
        if words:
            return "\n".join(words)

        ocr_items = result.get("OCR") or result.get("ocr")
        words = self._extract_words(ocr_items)
        if words:
            return "\n".join(words)
        return ""

    def _extract_words(self, items: Any) -> list[str]:
        if not isinstance(items, list):
            return []
        words: list[str] = []
        for item in items:
            if not isinstance(item, dict):
                continue
            text = str(item.get("words") or "").strip()
            if text:
                words.append(text)
        return words

    def _format_http_error(self, exc: httpx.HTTPStatusError) -> str:
        detail = exc.response.text[:300]
        return f"vivo OCR接口返回异常：HTTP {exc.response.status_code} {detail}"
