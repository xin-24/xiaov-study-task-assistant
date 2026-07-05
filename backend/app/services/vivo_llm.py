import asyncio
import json
import logging
import time
import uuid
from collections.abc import AsyncIterator
from typing import Any

import httpx

from app.core.config import settings
from app.schemas.chat import ChatCompletionRequest, ChatCompletionResponse
from app.services.llm_router import LlmRoute, LlmRouter, LlmUseCase, ThinkingMode

logger = logging.getLogger(__name__)
_shared_http_client: httpx.AsyncClient | None = None


class VivoLlmConfigError(RuntimeError):
    """Raised when vivo model credentials are not configured."""


class VivoLlmRequestError(RuntimeError):
    """Raised when vivo model request fails."""

    TIMEOUT = "AI_ANALYSIS_TIMEOUT"
    RATE_LIMITED = "MODEL_RATE_LIMITED"
    BUSY = "MODEL_BUSY"
    NETWORK = "MODEL_NETWORK_ERROR"
    INVALID_RESPONSE = "MODEL_INVALID_RESPONSE"
    REQUEST_FAILED = "MODEL_REQUEST_FAILED"

    def __init__(
            self,
            message: str,
            retryable: bool = False,
            code: str = REQUEST_FAILED,
    ) -> None:
        super().__init__(message)
        self.retryable = retryable
        self.code = code


def provide_shared_http_client() -> httpx.AsyncClient:
    """Reuse network connections without doing heavy work during app startup."""
    global _shared_http_client
    if _shared_http_client is None or _shared_http_client.is_closed:
        _shared_http_client = httpx.AsyncClient()
    return _shared_http_client


async def close_shared_http_client() -> None:
    global _shared_http_client
    if _shared_http_client is not None and not _shared_http_client.is_closed:
        await _shared_http_client.aclose()
    _shared_http_client = None


class VivoLlmService:
    def __init__(
            self,
            router: LlmRouter | None = None,
            http_client: httpx.AsyncClient | None = None,
    ) -> None:
        self.router = router or LlmRouter()
        self.http_client = http_client

    async def chat(
            self,
            request: ChatCompletionRequest,
            use_case: LlmUseCase = LlmUseCase.CHAT,
            allow_retry: bool = True,
    ) -> ChatCompletionResponse:
        self._ensure_credentials()
        try:
            async with asyncio.timeout(settings.vivo_ai_total_timeout_seconds):
                return await self._chat_with_routes(request, use_case, allow_retry)
        except TimeoutError as error:
            raise VivoLlmRequestError(
                "AI任务分析超时",
                retryable=False,
                code=VivoLlmRequestError.TIMEOUT,
            ) from error

    async def _chat_with_routes(
            self,
            request: ChatCompletionRequest,
            use_case: LlmUseCase,
            allow_retry: bool,
    ) -> ChatCompletionResponse:
        primary_route = self.router.resolve(use_case, request.messages)
        self._ensure_route(primary_route)
        routes = self._attempt_routes(primary_route, allow_retry)
        last_error: VivoLlmRequestError | None = None
        for index, route in enumerate(routes):
            try:
                content = await self._request_content(request, route, use_case)
                return ChatCompletionResponse(model=route.model, content=content)
            except VivoLlmRequestError as error:
                last_error = error
                if not error.retryable or index == len(routes) - 1:
                    raise
        raise last_error or VivoLlmRequestError("大模型请求失败")

    def validate_config(self) -> None:
        self._ensure_credentials()

    async def stream_chat(
            self,
            request: ChatCompletionRequest,
            use_case: LlmUseCase = LlmUseCase.CHAT,
    ) -> AsyncIterator[str]:
        self._ensure_credentials()
        try:
            async with asyncio.timeout(settings.vivo_ai_total_timeout_seconds):
                primary_route = self.router.resolve(use_case, request.messages)
                self._ensure_route(primary_route)
                routes = self._attempt_routes(primary_route, allow_retry=True)
                for index, route in enumerate(routes):
                    emitted_content = False
                    try:
                        async for content in self._stream_route(request, route, use_case):
                            emitted_content = True
                            yield self._to_sse_event({"content": content})
                        yield "data: [DONE]\n\n"
                        return
                    except VivoLlmRequestError as error:
                        can_retry = (
                            error.retryable
                            and not emitted_content
                            and index < len(routes) - 1
                        )
                        if not can_retry:
                            yield self._to_sse_event({"error": str(error), "code": error.code})
                            return
        except TimeoutError:
            yield self._to_sse_event({
                "error": "AI任务分析超时",
                "code": VivoLlmRequestError.TIMEOUT,
            })

    async def _request_content(
            self,
            request: ChatCompletionRequest,
            route: LlmRoute,
            use_case: LlmUseCase,
    ) -> str:
        started_at = time.perf_counter()
        request_id = uuid.uuid4().hex
        try:
            payload = self._build_payload(request, route)
            content = await (
                self._request_stream(payload, request_id, self._route_timeout(route))
                if payload["stream"]
                else self._request_once(payload, request_id, self._route_timeout(route))
            )
            if not content.strip():
                raise VivoLlmRequestError("大模型返回了空内容", retryable=True)
            self._log_call(request_id, use_case, route, started_at, "success")
            return content
        except VivoLlmRequestError:
            self._log_call(request_id, use_case, route, started_at, "error")
            raise

    async def _stream_route(
            self,
            request: ChatCompletionRequest,
            route: LlmRoute,
            use_case: LlmUseCase,
    ) -> AsyncIterator[str]:
        started_at = time.perf_counter()
        request_id = uuid.uuid4().hex
        received_content = False
        first_token_ms: int | None = None
        try:
            payload = self._build_payload(request, route)
            payload["stream"] = True
            async for content in self._iter_stream_content(
                    payload,
                    request_id,
                    self._route_timeout(route),
            ):
                if first_token_ms is None:
                    first_token_ms = int((time.perf_counter() - started_at) * 1000)
                received_content = True
                yield content
            if not received_content:
                raise VivoLlmRequestError("大模型返回了空内容", retryable=True)
            self._log_call(
                request_id,
                use_case,
                route,
                started_at,
                "success",
                first_token_ms,
            )
        except VivoLlmRequestError:
            self._log_call(request_id, use_case, route, started_at, "error")
            raise

    def _attempt_routes(self, primary: LlmRoute, allow_retry: bool) -> list[LlmRoute]:
        if not allow_retry:
            return [primary]
        fallback = self.router.fallback()
        if fallback is not None and fallback.model != primary.model:
            return [primary, fallback]
        # 没有独立灾备模型时不重复请求同一模型，避免耗时和限流翻倍。
        return [primary]

    def _route_timeout(self, route: LlmRoute) -> float:
        if route.thinking == ThinkingMode.ENABLED:
            return settings.vivo_ai_reasoning_timeout_seconds
        return settings.vivo_ai_fast_timeout_seconds

    def _ensure_credentials(self) -> None:
        if not settings.vivo_app_key.strip():
            raise VivoLlmConfigError("未配置 VIVO_APP_KEY，请在 backend/.env 中填写后重试")

    def _ensure_route(self, route: LlmRoute) -> None:
        if not route.model:
            raise VivoLlmConfigError(f"未配置{route.name}模型，请检查 backend/.env")

    def _build_payload(
            self,
            request: ChatCompletionRequest,
            route: LlmRoute,
    ) -> dict[str, Any]:
        payload: dict[str, Any] = {
            "messages": [message.model_dump() for message in request.messages],
            "model": route.model,
            "stream": request.stream,
        }
        payload.update(route.request_options())
        return payload

    def _build_headers(self) -> dict[str, str]:
        headers = {
            "Content-Type": "application/json; charset=utf-8",
            "Authorization": f"Bearer {settings.vivo_app_key.strip()}",
        }
        if settings.vivo_app_id.strip():
            headers["X-App-ID"] = settings.vivo_app_id.strip()
        return headers

    async def _request_once(
            self,
            payload: dict[str, Any],
            request_id: str,
            timeout_seconds: float,
    ) -> str:
        try:
            response = await self._client().post(
                self._chat_url(),
                headers=self._build_headers(),
                params={"request_id": request_id},
                json=payload,
                timeout=timeout_seconds,
            )
            response.raise_for_status()
            try:
                response_data = response.json()
            except ValueError as error:
                raise VivoLlmRequestError(
                    "大模型返回了非JSON响应",
                    retryable=True,
                    code=VivoLlmRequestError.INVALID_RESPONSE,
                ) from error
            return self._extract_content(response_data)
        except httpx.HTTPStatusError as error:
            raise self._http_status_error(error) from error
        except httpx.TimeoutException as error:
            raise VivoLlmRequestError(
                "AI任务分析超时",
                retryable=False,
                code=VivoLlmRequestError.TIMEOUT,
            ) from error
        except httpx.RequestError as error:
            raise VivoLlmRequestError(
                f"vivo 大模型请求失败：{error}",
                retryable=True,
                code=VivoLlmRequestError.NETWORK,
            ) from error

    async def _request_stream(
            self,
            payload: dict[str, Any],
            request_id: str,
            timeout_seconds: float,
    ) -> str:
        chunks: list[str] = []
        async for content in self._iter_stream_content(payload, request_id, timeout_seconds):
            chunks.append(content)
        return "".join(chunks)

    async def _iter_stream_content(
            self,
            payload: dict[str, Any],
            request_id: str,
            timeout_seconds: float,
    ) -> AsyncIterator[str]:
        try:
            async with self._client().stream(
                "POST",
                self._chat_url(),
                headers=self._build_headers(),
                params={"request_id": request_id},
                json=payload,
                timeout=timeout_seconds,
            ) as response:
                response.raise_for_status()
                async for line in response.aiter_lines():
                    for content in self._extract_stream_line(line):
                        yield content
        except httpx.HTTPStatusError as error:
            raise self._http_status_error(error) from error
        except httpx.TimeoutException as error:
            raise VivoLlmRequestError(
                "AI任务分析超时",
                retryable=False,
                code=VivoLlmRequestError.TIMEOUT,
            ) from error
        except httpx.RequestError as error:
            raise VivoLlmRequestError(
                f"vivo 大模型流式请求失败：{error}",
                retryable=True,
                code=VivoLlmRequestError.NETWORK,
            ) from error

    def _client(self) -> httpx.AsyncClient:
        return self.http_client or provide_shared_http_client()

    def _chat_url(self) -> str:
        path = settings.vivo_ai_chat_path
        normalized_path = path if path.startswith("/") else f"/{path}"
        return f"{settings.vivo_ai_base_url.rstrip('/')}{normalized_path}"

    def _extract_content(self, data: dict[str, Any]) -> str:
        choices = data.get("choices") or []
        if not choices:
            return ""
        first_choice = choices[0]
        message = first_choice.get("message") or {}
        delta = first_choice.get("delta") or {}
        content = message.get("content") or delta.get("content") or ""
        return content if isinstance(content, str) else ""

    def _extract_stream_line(self, line: str) -> list[str]:
        if not line.startswith("data:"):
            return []
        encoded_event = line.removeprefix("data:").strip()
        if not encoded_event or encoded_event == "[DONE]":
            return []
        try:
            event = json.loads(encoded_event)
        except json.JSONDecodeError:
            return []
        if event.get("error"):
            raise VivoLlmRequestError(f"vivo 大模型返回错误：{event['error']}")
        content = self._extract_content(event)
        return [content] if content else []

    def _http_status_error(self, error: httpx.HTTPStatusError) -> VivoLlmRequestError:
        status_code = error.response.status_code
        detail = error.response.text[:300]
        retryable = status_code == 429 or status_code >= 500
        if status_code == 429:
            code = VivoLlmRequestError.RATE_LIMITED
        elif status_code >= 500:
            code = VivoLlmRequestError.BUSY
        else:
            code = VivoLlmRequestError.REQUEST_FAILED
        return VivoLlmRequestError(
            f"vivo 大模型接口返回异常：HTTP {status_code} {detail}",
            retryable=retryable,
            code=code,
        )

    def _to_sse_event(self, data: dict[str, Any]) -> str:
        return f"data: {json.dumps(data, ensure_ascii=False)}\n\n"

    def _log_call(
            self,
            request_id: str,
            use_case: LlmUseCase,
            route: LlmRoute,
            started_at: float,
            outcome: str,
            first_token_ms: int | None = None,
    ) -> None:
        duration_ms = int((time.perf_counter() - started_at) * 1000)
        logger.info(
            "llm_call request_id=%s use_case=%s route=%s model=%s thinking=%s outcome=%s "
            "duration_ms=%s first_token_ms=%s",
            request_id,
            use_case.value,
            route.name,
            route.model,
            route.thinking.value,
            outcome,
            duration_ms,
            first_token_ms,
        )
