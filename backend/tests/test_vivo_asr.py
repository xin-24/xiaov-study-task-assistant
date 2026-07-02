import asyncio
import io
import json
import wave
from urllib.parse import parse_qs, urlparse

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.schemas.notice import NoticeRecognitionResponse
from app.services import vivo_asr as vivo_asr_module
from app.services.audio_pcm import (
    InvalidAudioError,
    normalize_audio_to_pcm,
)
from app.services.notice_recognition import NoticeRecognitionService
from app.services.vivo_asr import CLOSE_SIGNAL, END_SIGNAL, VivoAsrConfigError, VivoAsrService


def _build_wav(
        pcm_audio: bytes = b"\x01\x00" * 640,
        sample_rate: int = 16_000,
        channels: int = 1,
        sample_width: int = 2,
) -> bytes:
    output = io.BytesIO()
    with wave.open(output, "wb") as wav_file:
        wav_file.setnchannels(channels)
        wav_file.setsampwidth(sample_width)
        wav_file.setframerate(sample_rate)
        wav_file.writeframes(pcm_audio)
    return output.getvalue()


def test_normalize_pcm_wav_removes_header() -> None:
    pcm_audio = b"\x01\x00" * 640

    normalized = normalize_audio_to_pcm(_build_wav(pcm_audio), "audio/wav")

    assert normalized == pcm_audio


def test_normalize_pcm_wav_rejects_wrong_sample_rate() -> None:
    with pytest.raises(InvalidAudioError, match="16kHz"):
        normalize_audio_to_pcm(_build_wav(sample_rate=8_000), "audio/x-wav")


def test_vivo_asr_streams_documented_websocket_protocol(monkeypatch) -> None:
    captured: dict = {}

    class FakeWebSocket:
        def __init__(self) -> None:
            self.sent: list[str | bytes] = []
            self.audio_finished = asyncio.Event()
            self.responses = iter(
                [
                    json.dumps({"action": "started", "code": 0}),
                    json.dumps(
                        {
                            "action": "result",
                            "type": "asr",
                            "code": 0,
                            "data": {
                                "text": "明天",
                                "reformation": 0,
                                "is_last": False,
                            },
                        },
                        ensure_ascii=False,
                    ),
                    json.dumps(
                        {
                            "action": "result",
                            "type": "asr",
                            "code": 0,
                            "data": {
                                "text": "完成数学作业。",
                                "reformation": 0,
                                "is_last": True,
                            },
                        },
                        ensure_ascii=False,
                    ),
                ]
            )

        async def __aenter__(self):
            return self

        async def __aexit__(self, _exc_type, _exc, _traceback) -> None:
            return None

        async def send(self, message: str | bytes) -> None:
            self.sent.append(message)
            if message == END_SIGNAL:
                self.audio_finished.set()

        async def recv(self) -> str:
            await self.audio_finished.wait()
            return next(self.responses)

    fake_websocket = FakeWebSocket()

    def fake_connect(url: str, **kwargs):
        captured["url"] = url
        captured["kwargs"] = kwargs
        return fake_websocket

    monkeypatch.setattr(vivo_asr_module, "connect", fake_connect)
    service = VivoAsrService()
    service.app_key = "test-app-key"
    service.frame_interval_seconds = 0

    transcript = asyncio.run(service.transcribe(b"\x01\x00" * 100, 7))

    assert transcript == "明天完成数学作业。"
    query = parse_qs(urlparse(captured["url"]).query)
    assert query["engineid"] == ["shortasrinput"]
    assert len(query["user_id"][0]) == 32
    assert captured["kwargs"]["additional_headers"] == {
        "Authorization": "Bearer test-app-key"
    }
    start_request = json.loads(fake_websocket.sent[0])
    assert start_request["type"] == "started"
    assert len(start_request["request_id"]) == 32
    assert start_request["asr_info"] == {
        "end_vad_time": 2000,
        "audio_type": "pcm",
        "chinese2digital": 1,
        "punctuation": 1,
    }
    assert isinstance(fake_websocket.sent[1], bytes)
    assert len(fake_websocket.sent[1]) == 1280
    assert fake_websocket.sent[-2:] == [END_SIGNAL, CLOSE_SIGNAL]


def test_vivo_asr_rejects_plaintext_websocket() -> None:
    service = VivoAsrService()
    service.app_key = "test-app-key"
    service.websocket_url = "ws://api-ai.vivo.com.cn/asr/v2"

    with pytest.raises(VivoAsrConfigError, match="wss://"):
        asyncio.run(service.transcribe(b"\x00\x00", 1))


def test_audio_endpoint_normalizes_wav_and_uses_authenticated_user(monkeypatch) -> None:
    captured: dict = {}

    async def fake_transcribe(self, pcm_audio: bytes, application_user_id: int) -> str:
        captured["pcm_audio"] = pcm_audio
        captured["user_id"] = application_user_id
        return "明天下午五点前完成数学作业。"

    async def fake_recognize(self, raw_text: str, source_type: str):
        return NoticeRecognitionResponse(
            raw_text=raw_text,
            title="完成数学作业",
            subject="数学",
            deadline=1_800_000_000_000,
            reminder_before_minutes=30,
            source_type=source_type,
            suggested_subtasks=["完成作业", "检查答案"],
        )

    monkeypatch.setattr(VivoAsrService, "transcribe", fake_transcribe)
    monkeypatch.setattr(NoticeRecognitionService, "recognize", fake_recognize)
    client = TestClient(app)
    pcm_audio = b"\x01\x00" * 640

    response = client.post(
        "/api/v1/ai/notice/recognize-audio",
        content=_build_wav(pcm_audio),
        headers={"Content-Type": "audio/wav"},
    )

    assert response.status_code == 200
    assert response.json()["source_type"] == "语音通知（ASR转写）"
    assert captured == {"pcm_audio": pcm_audio, "user_id": 1}


def test_transcribe_endpoint_returns_text_without_notice_extraction(monkeypatch) -> None:
    captured: dict = {}

    async def fake_transcribe(self, pcm_audio: bytes, application_user_id: int) -> str:
        captured["pcm_audio"] = pcm_audio
        captured["user_id"] = application_user_id
        return "  帮我看看今天还有哪些任务。  "

    async def fail_if_notice_recognition_runs(self, raw_text: str, source_type: str):
        raise AssertionError("Pure ASR endpoint must not extract notice fields")

    monkeypatch.setattr(VivoAsrService, "transcribe", fake_transcribe)
    monkeypatch.setattr(NoticeRecognitionService, "recognize", fail_if_notice_recognition_runs)
    client = TestClient(app)
    pcm_audio = b"\x01\x00" * 640

    response = client.post(
        "/api/v1/ai/audio/transcribe",
        content=_build_wav(pcm_audio),
        headers={"Content-Type": "audio/wav"},
    )

    assert response.status_code == 200
    assert response.json() == {"text": "帮我看看今天还有哪些任务。"}
    assert captured == {"pcm_audio": pcm_audio, "user_id": 1}


def test_audio_endpoint_rejects_unsupported_compressed_audio() -> None:
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/notice/recognize-audio",
        content=b"fake-mp3",
        headers={"Content-Type": "audio/mpeg"},
    )

    assert response.status_code == 415
    assert "PCM" in response.json()["detail"]


def test_audio_endpoint_rejects_body_over_two_megabytes() -> None:
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/notice/recognize-audio",
        content=b"0" * (2 * 1024 * 1024 + 1),
        headers={"Content-Type": "audio/pcm"},
    )

    assert response.status_code == 413
