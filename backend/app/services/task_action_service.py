"""LLM-based task action intent parsing service.

Parses vivo Function Calling output for supported task mutations:
- complete: mark a task as done
- start: begin working on a task
- cancel: cancel a task
- delete: delete a task
"""

import json
import re

from app.schemas.chat import ChatCompletionRequest, ChatMessage
from app.services.llm_router import LlmUseCase
from app.services.vivo_llm import VivoLlmService

SYSTEM_PROMPT = """你是小V学习任务官的任务操作助手。
只有用户明确要求改变任务状态时才能调用工具；不能根据普通问答猜测操作。

你可以使用的工具如下:
<APIs>
[
  {
    "name": "complete_task",
    "description": "当用户明确表示某个学习任务已完成或已提交时使用",
    "parameters": {
      "type": "object",
      "properties": {"target_task": {"type": "string", "description": "用户提到的任务标题关键词"}},
      "required": ["target_task"]
    }
  },
  {
    "name": "start_task",
    "description": "当用户明确要开始某个学习任务时使用",
    "parameters": {
      "type": "object",
      "properties": {"target_task": {"type": "string", "description": "用户提到的任务标题关键词"}},
      "required": ["target_task"]
    }
  },
  {
    "name": "cancel_task",
    "description": "当用户明确要取消或不再做某个学习任务时使用",
    "parameters": {
      "type": "object",
      "properties": {"target_task": {"type": "string", "description": "用户提到的任务标题关键词"}},
      "required": ["target_task"]
    }
  },
  {
    "name": "delete_task",
    "description": "当用户明确要删除某个学习任务时使用",
    "parameters": {
      "type": "object",
      "properties": {"target_task": {"type": "string", "description": "用户提到的任务标题关键词"}},
      "required": ["target_task"]
    }
  }
]
</APIs>

如果用户的问题需要调用工具，只输出以下格式：
<APIs>
[{"name": "函数名", "parameters": {"target_task": "任务关键词"}}]
</APIs>
否则直接回复用户，不要输出任何工具调用。"""

FUNCTION_ACTIONS = {
    "complete_task": "complete",
    "start_task": "start",
    "cancel_task": "cancel",
    "delete_task": "delete",
}


async def parse_task_action(user_message: str) -> dict:
    """Parse user message to detect task operation intent."""
    service = VivoLlmService()
    response = await service.chat(
        ChatCompletionRequest(
            messages=[
                ChatMessage(role="system", content=SYSTEM_PROMPT),
                ChatMessage(role="user", content=user_message.strip()),
            ],
            stream=False,
        ),
        LlmUseCase.TASK_ACTION,
    )
    return _parse_response(response.content)


def _parse_response(content: str) -> dict:
    """Parse vivo's documented <APIs> Function Calling envelope."""
    text = content.strip()
    function_action = _parse_function_action(text)
    if function_action is not None:
        return function_action
    return _parse_legacy_response(text)


def _parse_function_action(text: str) -> dict | None:
    match = re.search(r"<APIs>\s*(\[.*?\])\s*</APIs>", text, re.DOTALL)
    if not match:
        return None
    try:
        calls = json.loads(match.group(1))
    except json.JSONDecodeError:
        return _default_action()
    if not isinstance(calls, list) or len(calls) != 1 or not isinstance(calls[0], dict):
        return _default_action()
    function_call = calls[0]
    action = FUNCTION_ACTIONS.get(str(function_call.get("name") or ""))
    parameters = function_call.get("parameters") or {}
    target_task = str(parameters.get("target_task") or "").strip()[:50]
    if action is None or not target_task:
        return _default_action()
    return _build_function_action(action, target_task)


def _build_function_action(action: str, target_task: str) -> dict:
    return {
        "has_action": True,
        "action": action,
        "target_task": target_task,
        "field": "",
        "value": "",
        "confidence": 0.9,
        "reply": "请确认是否执行这个任务操作。",
    }


def _parse_legacy_response(text: str) -> dict:
    """Accept the previous JSON format during rolling client/server upgrades."""
    if text.startswith("```"):
        text = re.sub(r"^```(?:json)?", "", text).strip()
        text = re.sub(r"```$", "", text).strip()
    try:
        parsed = json.loads(text)
    except json.JSONDecodeError:
        match = re.search(r"\{.*\}", text, re.DOTALL)
        if not match:
            return _default_action()
        try:
            parsed = json.loads(match.group(0))
        except json.JSONDecodeError:
            return _default_action()
    if not isinstance(parsed, dict):
        return _default_action()
    return _normalize_action(parsed)


def _normalize_action(raw: dict) -> dict:
    """Normalize and validate the parsed action."""
    has_action = bool(raw.get("has_action", False))
    action = str(raw.get("action", "none")).strip().lower()
    valid_actions = {"complete", "start", "cancel", "delete", "query", "modify", "remind", "none"}
    if action not in valid_actions:
        action = "none"
    if not has_action:
        action = "none"
    return {
        "has_action": has_action and action != "none",
        "action": action,
        "target_task": str(raw.get("target_task", "")).strip()[:50],
        "field": str(raw.get("field", "")).strip()[:30],
        "value": str(raw.get("value", "")).strip()[:50],
        "confidence": _clamp_confidence(raw.get("confidence", 0.5)),
        "reply": str(raw.get("reply", "")).strip()[:100],
    }


def _clamp_confidence(value: object) -> float:
    try:
        v = float(value)
        return max(0.0, min(1.0, v))
    except (TypeError, ValueError):
        return 0.5


def _default_action() -> dict:
    return {
        "has_action": False,
        "action": "none",
        "target_task": "",
        "field": "",
        "value": "",
        "confidence": 0.0,
        "reply": "",
    }
