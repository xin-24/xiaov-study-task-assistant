"""vivo real-time short-speech ASR WebSocket client."""

import asyncio
import hashlib
import json
import logging
import time
import uuid
from typing import Any
from urllib.parse import urlencode

from websockets.asyncio.client import ClientConnection, connect
from websockets.exceptions import ConnectionClosed, WebSocketException

from app.core.config import settings
from app.services.audio_pcm import MAX_PCM_BYTES, PCM_SAMPLE_WIDTH_BYTES

LOGGER = logging.getLogger(__name__)
PCM_FRAME_BYTES = 1_280
FRAME_INTERVAL_SECONDS = 0.04
END_SIGNAL = b"--end--"
CLOSE_SIGNAL = b"--close--"
MAX_SERVER_MESSAGE_BYTES = 64 * 1024

ASR_ERROR_MESSAGES = {
    10000: "参数校验失败",
    10002: "引擎服务异常",
    10003: "获取中间识别结果失败",
    10004: "获取最终识别结果失败",
    10005: "解析引擎数据异常",
    10006: "引擎内部错误",
    10007: "请求语义理解失败",
    10008: "音频时长超过60秒",
}


class VivoAsrConfigError(RuntimeError):
    """Raised when vivo ASR credentials or endpoint are invalid."""


class VivoAsrRequestError(RuntimeError):
    """Raised when vivo ASR transport or recognition fails."""


class VivoAsrService:
    """Stream PCM frames to vivo ASR and return the final transcript."""

    def __init__(self) -> None:
        self.websocket_url = settings.vivo_asr_ws_url.strip()
        self.engine_id = settings.vivo_asr_engine_id.strip()
        self.app_key = settings.vivo_app_key.strip()
        self.timeout_seconds = settings.vivo_asr_timeout_seconds
        self.end_vad_time_ms = settings.vivo_asr_end_vad_time_ms
        self.frame_interval_seconds = FRAME_INTERVAL_SECONDS

    async def transcribe(self, pcm_audio: bytes, application_user_id: int) -> str:
        """Recognize one PCM utterance no longer than 60 seconds."""
        self._ensure_configuration()
        self._validate_pcm(pcm_audio)
        request_id = uuid.uuid4().hex
        websocket_url = self._build_websocket_url(application_user_id)
        try:
            return await asyncio.wait_for(
                self._connect_and_transcribe(websocket_url, request_id, pcm_audio),
                timeout=self.timeout_seconds,
            )
        except VivoAsrRequestError as error:
            LOGGER.warning("vivo ASR request failed requestId=%s error=%s", request_id, error)
            raise
        except TimeoutError as error:
            LOGGER.warning("vivo ASR timed out requestId=%s", request_id)
            raise VivoAsrRequestError("vivo ASR识别超时，请重试") from error
        except (OSError, WebSocketException) as error:
            LOGGER.warning("vivo ASR transport failed requestId=%s error=%s", request_id, error)
            raise VivoAsrRequestError("无法连接vivo ASR服务，请稍后重试") from error

    async def _connect_and_transcribe(
            self,
            websocket_url: str,
            request_id: str,
            pcm_audio: bytes,
    ) -> str:
        async with connect(
            websocket_url,
            additional_headers={"Authorization": f"Bearer {self.app_key}"},
            compression=None,
            open_timeout=min(self.timeout_seconds, 10.0),
            close_timeout=5.0,
            max_size=MAX_SERVER_MESSAGE_BYTES,
            proxy=None,
        ) as websocket:
            return await self._exchange_audio(websocket, request_id, pcm_audio)

    async def _exchange_audio(
            self,
            websocket: ClientConnection,
            request_id: str,
            pcm_audio: bytes,
    ) -> str:
        sender = asyncio.create_task(self._send_audio(websocket, request_id, pcm_audio))
        receiver = asyncio.create_task(self._receive_text(websocket))
        try:
            completed, _ = await asyncio.wait(
                {sender, receiver},
                return_when=asyncio.FIRST_COMPLETED,
            )
            if receiver in completed:
                return receiver.result()
            await sender
            return await receiver
        finally:
            await self._cancel_tasks(sender, receiver)
            await self._send_close_signal(websocket)

    async def _send_audio(
            self,
            websocket: ClientConnection,
            request_id: str,
            pcm_audio: bytes,
    ) -> None:
        await websocket.send(json.dumps(self._build_start_request(request_id), ensure_ascii=False))
        for offset in range(0, len(pcm_audio), PCM_FRAME_BYTES):
            frame = pcm_audio[offset:offset + PCM_FRAME_BYTES]
            await websocket.send(frame.ljust(PCM_FRAME_BYTES, b"\x00"))
            if self.frame_interval_seconds > 0:
                await asyncio.sleep(self.frame_interval_seconds)
        await websocket.send(END_SIGNAL)

    async def _receive_text(self, websocket: ClientConnection) -> str:
        recognized_text = ""
        while True:
            message = await websocket.recv()
            response = self._parse_response(message)
            self._raise_for_service_error(response)
            if response.get("action") != "result" or response.get("type") != "asr":
                continue
            result_data = response.get("data")
            if not isinstance(result_data, dict):
                raise VivoAsrRequestError("vivo ASR返回的识别结果格式异常")
            recognized_text = self._merge_result_text(recognized_text, result_data)
            if (
                    result_data.get("is_last") is True
                    or result_data.get("is_finish") is True
                    or response.get("is_finish") is True
            ):
                return recognized_text.strip()

    def _build_websocket_url(self, application_user_id: int) -> str:
        query = {
            "client_version": "1.0",
            "package": "com.example.xiaovtask",
            "sdk_version": "xiaov-backend-1.0",
            "user_id": self._build_vivo_user_id(application_user_id),
            "android_version": "unknown",
            "system_time": str(int(time.time() * 1000)),
            "net_type": "1",
            "engineid": self.engine_id,
            "requestId": str(uuid.uuid4()),
        }
        separator = "&" if "?" in self.websocket_url else "?"
        return f"{self.websocket_url}{separator}{urlencode(query)}"

    def _build_start_request(self, request_id: str) -> dict[str, Any]:
        return {
            "type": "started",
            "request_id": request_id,
            "asr_info": {
                "end_vad_time": self.end_vad_time_ms,
                "audio_type": "pcm",
                "chinese2digital": 1,
                "punctuation": 1,
            },
        }

    def _ensure_configuration(self) -> None:
        if not self.app_key:
            raise VivoAsrConfigError("未配置VIVO_APP_KEY，请在backend/.env中填写后重试")
        if not self.websocket_url.startswith("wss://"):
            raise VivoAsrConfigError("VIVO_ASR_WS_URL必须使用wss://加密连接")
        if not self.engine_id:
            raise VivoAsrConfigError("未配置VIVO_ASR_ENGINE_ID")
        if self.timeout_seconds <= 0 or self.end_vad_time_ms <= 0:
            raise VivoAsrConfigError("vivo ASR超时和VAD配置必须大于0")

    def _validate_pcm(self, pcm_audio: bytes) -> None:
        if not pcm_audio:
            raise VivoAsrRequestError("音频内容为空")
        if len(pcm_audio) % PCM_SAMPLE_WIDTH_BYTES != 0:
            raise VivoAsrRequestError("PCM音频字节数不完整")
        if len(pcm_audio) > MAX_PCM_BYTES:
            raise VivoAsrRequestError("单次语音识别时长不能超过60秒")

    def _parse_response(self, message: str | bytes) -> dict[str, Any]:
        try:
            if isinstance(message, bytes):
                message = message.decode("utf-8")
            response = json.loads(message)
        except (UnicodeDecodeError, json.JSONDecodeError) as error:
            raise VivoAsrRequestError("vivo ASR返回了无法解析的数据") from error
        if not isinstance(response, dict):
            raise VivoAsrRequestError("vivo ASR返回的数据格式异常")
        return response

    def _raise_for_service_error(self, response: dict[str, Any]) -> None:
        code = response.get("code", 0)
        action = response.get("action")
        if action != "error" and code == 0:
            return
        message = ASR_ERROR_MESSAGES.get(code) or str(response.get("desc") or "未知错误")
        raise VivoAsrRequestError(f"vivo ASR识别失败（{code}）：{message}")

    def _merge_result_text(self, current_text: str, result_data: dict[str, Any]) -> str:
        text = str(result_data.get("text") or "").strip()
        if not text:
            return current_text
        if result_data.get("reformation") != 0:
            return text
        if text.startswith(current_text) or current_text.endswith(text):
            return text if len(text) >= len(current_text) else current_text
        return f"{current_text}{text}"

    def _build_vivo_user_id(self, application_user_id: int) -> str:
        source = f"{settings.jwt_issuer}:{application_user_id}".encode("utf-8")
        return hashlib.sha256(source).hexdigest()[:32]

    async def _cancel_tasks(self, *tasks: asyncio.Task[Any]) -> None:
        for task in tasks:
            if not task.done():
                task.cancel()
        await asyncio.gather(*tasks, return_exceptions=True)

    async def _send_close_signal(self, websocket: ClientConnection) -> None:
        try:
            await websocket.send(CLOSE_SIGNAL)
        except (ConnectionClosed, OSError, WebSocketException):
            return
