import asyncio
import json

import httpx

from app.core.config import settings
from app.schemas.chat import ChatCompletionRequest, ChatMessage
from app.services.llm_router import LlmRoute, LlmRouter, LlmUseCase, ThinkingMode
from app.services.vivo_llm import VivoLlmService


def test_router_uses_lite_for_normal_chat(monkeypatch) -> None:
    monkeypatch.setattr(settings, "vivo_ai_fast_model", "Doubao-Seed-2.0-lite")
    route = LlmRouter().resolve(
        LlmUseCase.CHAT,
        [ChatMessage(role="user", content="我今天还有什么任务")],
    )

    assert route.model == "Doubao-Seed-2.0-lite"
    assert route.thinking == ThinkingMode.DISABLED


def test_router_uses_pro_for_planning_chat(monkeypatch) -> None:
    monkeypatch.setattr(settings, "vivo_ai_reasoning_model", "Doubao-Seed-2.0-pro")
    route = LlmRouter().resolve(
        LlmUseCase.CHAT,
        [ChatMessage(role="user", content="帮我安排周末学习计划")],
    )

    assert route.model == "Doubao-Seed-2.0-pro"
    assert route.thinking == ThinkingMode.ENABLED


def test_payload_ignores_client_model_and_uses_doubao_thinking(monkeypatch) -> None:
    monkeypatch.setattr(settings, "vivo_ai_fast_model", "Doubao-Seed-2.0-lite")
    service = VivoLlmService()
    request = ChatCompletionRequest(
        messages=[ChatMessage(role="user", content="任务查询")],
        model="Volc-DeepSeek-V3.2",
    )
    route = LlmRouter().resolve(LlmUseCase.TASK_ACTION, request.messages)

    payload = service._build_payload(request, route)

    assert payload["model"] == "Doubao-Seed-2.0-lite"
    assert payload["thinking"] == {"type": "disabled"}
    assert "enable_thinking" not in payload


def test_qwen_route_uses_boolean_thinking_parameter() -> None:
    route = LlmRoute("fallback", "qwen3.5-plus", ThinkingMode.ENABLED)

    assert route.request_options() == {"enable_thinking": True}


def test_retryable_failure_retries_once(monkeypatch) -> None:
    monkeypatch.setattr(settings, "vivo_app_key", "test-key")
    monkeypatch.setattr(settings, "vivo_ai_fallback_enabled", False)
    call_count = 0

    def handler(request: httpx.Request) -> httpx.Response:
        nonlocal call_count
        call_count += 1
        assert request.url.params.get("request_id")
        if call_count == 1:
            return httpx.Response(503, text="busy", request=request)
        body = json.loads(request.content)
        assert body["model"] == settings.vivo_ai_fast_model
        return httpx.Response(
            200,
            json={"choices": [{"message": {"content": "重试成功"}}]},
            request=request,
        )

    async def run_request() -> str:
        async with httpx.AsyncClient(transport=httpx.MockTransport(handler)) as client:
            service = VivoLlmService(http_client=client)
            response = await service.chat(
                ChatCompletionRequest(
                    messages=[ChatMessage(role="user", content="查看任务")],
                ),
                LlmUseCase.CHAT,
            )
            return response.content

    assert asyncio.run(run_request()) == "重试成功"
    assert call_count == 2


def test_retryable_failure_uses_qwen_when_fallback_enabled(monkeypatch) -> None:
    monkeypatch.setattr(settings, "vivo_app_key", "test-key")
    monkeypatch.setattr(settings, "vivo_ai_fallback_enabled", True)
    monkeypatch.setattr(settings, "vivo_ai_fallback_model", "qwen3.5-plus")
    requested_models: list[str] = []

    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        requested_models.append(body["model"])
        if len(requested_models) == 1:
            return httpx.Response(503, text="busy", request=request)
        assert body["enable_thinking"] is True
        assert "thinking" not in body
        return httpx.Response(
            200,
            json={"choices": [{"message": {"content": "灾备成功"}}]},
            request=request,
        )

    async def run_request() -> str:
        async with httpx.AsyncClient(transport=httpx.MockTransport(handler)) as client:
            service = VivoLlmService(http_client=client)
            response = await service.chat(
                ChatCompletionRequest(
                    messages=[ChatMessage(role="user", content="查看任务")],
                ),
                LlmUseCase.CHAT,
            )
            return response.content

    assert asyncio.run(run_request()) == "灾备成功"
    assert requested_models == [settings.vivo_ai_fast_model, "qwen3.5-plus"]
