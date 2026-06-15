import json
from collections.abc import AsyncIterator
from typing import Any

import httpx

from app.core.config import settings
from app.schemas.chat import ChatCompletionRequest, ChatCompletionResponse


class VivoLlmConfigError(RuntimeError):
    """Raised when vivo model credentials are not configured."""


class VivoLlmRequestError(RuntimeError):
    """Raised when vivo model request fails."""


class VivoLlmService:
    def __init__(self) -> None:
        self.base_url = settings.vivo_ai_base_url.rstrip("/")
        self.chat_path = settings.vivo_ai_chat_path
        self.default_model = settings.vivo_ai_model
        self.app_id = settings.vivo_app_id.strip()
        self.app_key = settings.vivo_app_key.strip()
        self.timeout_seconds = settings.vivo_ai_timeout_seconds

    async def chat(self, request: ChatCompletionRequest) -> ChatCompletionResponse:
        self._ensure_credentials()
        payload = self._build_payload(request)
        if payload["stream"]:
            content = await self._request_stream(payload)
        else:
            content = await self._request_once(payload)
        return ChatCompletionResponse(model=payload["model"], content=content)

    def validate_config(self) -> None:
        self._ensure_credentials()

    async def stream_chat(self, request: ChatCompletionRequest) -> AsyncIterator[str]:
        self._ensure_credentials()
        payload = self._build_payload(request)
        payload["stream"] = True
        try:
            async with httpx.AsyncClient(timeout=self.timeout_seconds) as client:
                async with client.stream(
                    "POST",
                    self._chat_url(),
                    headers=self._build_headers(),
                    json=payload,
                ) as response:
                    response.raise_for_status()
                    async for line in response.aiter_lines():
                        for content in self._extract_stream_line(line):
                            yield self._to_sse_event({"content": content})
                    yield "data: [DONE]\n\n"
        except httpx.HTTPStatusError as exc:
            yield self._to_sse_event({"error": self._format_http_error(exc)})
        except httpx.RequestError as exc:
            yield self._to_sse_event({"error": f"vivo 大模型流式请求失败：{exc}"})

    def _ensure_credentials(self) -> None:
        if not self.app_key:
            raise VivoLlmConfigError("未配置 VIVO_APP_KEY，请在 backend/.env 中填写后重试")

    def _build_payload(self, request: ChatCompletionRequest) -> dict[str, Any]:
        return {
            "messages": [message.model_dump() for message in request.messages],
            "model": request.model or self.default_model,
            "stream": request.stream,
        }

    def _build_headers(self) -> dict[str, str]:
        headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {self.app_key}",
        }
        if self.app_id:
            headers["X-App-ID"] = self.app_id
        return headers

    async def _request_once(self, payload: dict[str, Any]) -> str:
        try:
            async with httpx.AsyncClient(timeout=self.timeout_seconds) as client:
                response = await client.post(
                    self._chat_url(),
                    headers=self._build_headers(),
                    json=payload,
                )
                response.raise_for_status()
                return self._extract_content(response.json())
        except httpx.HTTPStatusError as exc:
            raise VivoLlmRequestError(self._format_http_error(exc)) from exc
        except httpx.RequestError as exc:
            raise VivoLlmRequestError(f"vivo 大模型请求失败：{exc}") from exc

    async def _request_stream(self, payload: dict[str, Any]) -> str:
        chunks: list[str] = []
        try:
            async with httpx.AsyncClient(timeout=self.timeout_seconds) as client:
                async with client.stream(
                    "POST",
                    self._chat_url(),
                    headers=self._build_headers(),
                    json=payload,
                ) as response:
                    response.raise_for_status()
                    async for line in response.aiter_lines():
                        chunks.extend(self._extract_stream_line(line))
        except httpx.HTTPStatusError as exc:
            raise VivoLlmRequestError(self._format_http_error(exc)) from exc
        except httpx.RequestError as exc:
            raise VivoLlmRequestError(f"vivo 大模型流式请求失败：{exc}") from exc
        return "".join(chunks)

    def _chat_url(self) -> str:
        path = self.chat_path if self.chat_path.startswith("/") else f"/{self.chat_path}"
        return f"{self.base_url}{path}"

    def _extract_content(self, data: dict[str, Any]) -> str:
        choices = data.get("choices")
        if not choices:
            return ""
        first_choice = choices[0]
        message = first_choice.get("message") or {}
        delta = first_choice.get("delta") or {}
        return message.get("content") or delta.get("content") or ""

    def _extract_stream_line(self, line: str) -> list[str]:
        if not line.startswith("data:"):
            return []
        data = line.removeprefix("data:").strip()
        if not data or data == "[DONE]":
            return []
        try:
            event = json.loads(data)
        except json.JSONDecodeError:
            return []
        content = self._extract_content(event)
        return [content] if content else []

    def _to_sse_event(self, data: dict[str, Any]) -> str:
        return f"data: {json.dumps(data, ensure_ascii=False)}\n\n"

    def _format_http_error(self, exc: httpx.HTTPStatusError) -> str:
        detail = exc.response.text[:300]
        return f"vivo 大模型接口返回异常：HTTP {exc.response.status_code} {detail}"
