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
                {"role": "user", "content": "hello"},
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
                {"role": "user", "content": "hello"},
            ],
            "model": "Volc-DeepSeek-V3.2",
            "stream": True,
        },
    )

    assert response.status_code == 503
    assert "VIVO_APP_KEY" in response.json()["detail"]
