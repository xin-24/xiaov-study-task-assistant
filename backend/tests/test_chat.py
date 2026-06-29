from fastapi.testclient import TestClient

from app.core.config import settings
from app.main import app


def test_chat_without_app_key_returns_503(monkeypatch) -> None:
    monkeypatch.setattr(settings, "vivo_app_key", "")
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/chat",
        json={
            "messages": [
                {"role": "system", "content": "You are a helpful assistant."},
                {"role": "user", "content": "请帮我看看今天的学习任务"},
            ],
            "model": "Volc-DeepSeek-V3.2",
            "stream": True,
        },
    )

    assert response.status_code == 503
    assert "VIVO_APP_KEY" in response.json()["detail"]


def test_stream_chat_without_app_key_returns_503(monkeypatch) -> None:
    monkeypatch.setattr(settings, "vivo_app_key", "")
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/chat/stream",
        json={
            "messages": [
                {"role": "system", "content": "You are a helpful assistant."},
                {"role": "user", "content": "请帮我看看今天的学习任务"},
            ],
            "model": "Volc-DeepSeek-V3.2",
            "stream": True,
        },
    )

    assert response.status_code == 503
    assert "VIVO_APP_KEY" in response.json()["detail"]


def test_exact_greeting_uses_local_reply_without_app_key(monkeypatch) -> None:
    monkeypatch.setattr(settings, "vivo_app_key", "")
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/chat",
        json={"messages": [{"role": "user", "content": "你好！"}]},
    )

    assert response.status_code == 200
    assert response.json()["model"] == "local-rule"
    assert "小V" in response.json()["content"]


def test_greeting_with_real_request_is_not_misclassified(monkeypatch) -> None:
    monkeypatch.setattr(settings, "vivo_app_key", "")
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/chat",
        json={"messages": [{"role": "user", "content": "你好，帮我安排周末学习计划"}]},
    )

    assert response.status_code == 503
