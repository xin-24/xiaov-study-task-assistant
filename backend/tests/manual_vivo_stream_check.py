import asyncio
import json
import sys
import time
import uuid
from pathlib import Path
from typing import Any

import httpx

PROJECT_ROOT = Path(__file__).resolve().parents[1]
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from app.core.config import settings  # noqa: E402

PROFILE = sys.argv[1].strip().lower() if len(sys.argv) > 1 else "fast"


def mask_secret(value: str) -> str:
    if not value:
        return "未配置"
    if len(value) <= 8:
        return "****"
    return f"{value[:4]}****{value[-4:]}"


def chat_url() -> str:
    base_url = settings.vivo_ai_base_url.rstrip("/")
    path = settings.vivo_ai_chat_path
    if not path.startswith("/"):
        path = f"/{path}"
    return f"{base_url}{path}"


def build_headers() -> dict[str, str]:
    headers = {
        "Content-Type": "application/json",
        "Authorization": f"Bearer {settings.vivo_app_key}",
    }
    if settings.vivo_app_id:
        headers["X-App-ID"] = settings.vivo_app_id
    return headers


def build_payload() -> dict[str, Any]:
    use_reasoning = PROFILE == "reasoning"
    return {
        "messages": [
            {
                "role": "system",
                "content": "You are a helpful assistant.",
            },
            {
                "role": "user",
                "content": "hello，请用一句中文回复我。",
            },
        ],
        "model": settings.vivo_ai_reasoning_model if use_reasoning else settings.vivo_ai_fast_model,
        "stream": True,
        "thinking": {"type": "enabled" if use_reasoning else "disabled"},
    }


def extract_content(data: dict[str, Any]) -> str:
    choices = data.get("choices") or []
    if not choices:
        return ""
    first_choice = choices[0]
    delta = first_choice.get("delta") or {}
    message = first_choice.get("message") or {}
    return delta.get("content") or message.get("content") or ""


def extract_stream_content(line: str) -> str:
    text = line.strip()
    if not text:
        return ""
    if text.startswith("data:"):
        text = text.removeprefix("data:").strip()
    if text == "[DONE]":
        return ""
    try:
        return extract_content(json.loads(text))
    except json.JSONDecodeError:
        return ""


async def main() -> int:
    if PROFILE not in {"fast", "reasoning"}:
        print("错误：profile 只能是 fast 或 reasoning。")
        return 5
    print("读取配置：")
    print(f"- VIVO_APP_ID: {mask_secret(settings.vivo_app_id)}")
    print(f"- VIVO_APP_KEY: {mask_secret(settings.vivo_app_key)}")
    print(f"- PROFILE: {PROFILE}")
    print(f"- MODEL: {build_payload()['model']}")
    print(f"- API: {chat_url()}")

    if not settings.vivo_app_key:
        print("\n错误：未读取到 VIVO_APP_KEY，请确认 backend/.env 存在并已填写。")
        return 1

    started_at = time.perf_counter()
    received_chunks: list[str] = []

    try:
        async with httpx.AsyncClient(timeout=settings.vivo_ai_timeout_seconds) as client:
            async with client.stream(
                "POST",
                chat_url(),
                headers=build_headers(),
                params={"request_id": str(uuid.uuid4())},
                json=build_payload(),
            ) as response:
                if response.status_code >= 400:
                    error_body = (await response.aread()).decode("utf-8", errors="replace")
                    print(f"\n请求失败：HTTP {response.status_code}")
                    print(error_body)
                    return 2

                print("\n流式返回：")
                print("AI：", end="", flush=True)
                async for line in response.aiter_lines():
                    content = extract_stream_content(line)
                    if not content:
                        continue
                    received_chunks.append(content)
                    print(content, end="", flush=True)
                print()
    except httpx.RequestError as exc:
        print(f"\n请求异常：{exc}")
        return 3

    full_content = "".join(received_chunks).strip()
    elapsed_seconds = time.perf_counter() - started_at
    if not full_content:
        print("\n请求完成，但没有解析到流式文本内容。")
        return 4

    print(f"\n流式调用成功，用时 {elapsed_seconds:.2f}s，内容长度 {len(full_content)}。")
    return 0


if __name__ == "__main__":
    raise SystemExit(asyncio.run(main()))
