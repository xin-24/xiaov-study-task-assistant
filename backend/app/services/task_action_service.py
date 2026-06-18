"""LLM-based task action intent parsing service.

Parses natural language user messages to detect task operation intents:
- complete: mark a task as done
- start: begin working on a task
- cancel: cancel a task
- delete: delete a task
- query: ask about task status/details
- modify: change a task field (deadline, reminder, etc.)
- remind: set or modify reminders
"""

import json
import re

from app.core.config import settings
from app.schemas.chat import ChatCompletionRequest, ChatMessage
from app.services.vivo_llm import VivoLlmService

SYSTEM_PROMPT = """你是小V学习任务官的任务操作意图解析器。用户会发送自然语言消息，你需要判断用户是否想要对任务进行操作。

只输出一个JSON对象，不能输出Markdown、代码块、注释或额外文字。

JSON格式：
{
  "has_action": true或false，用户是否表达了明确的任务操作意图,
  "action": "complete/start/cancel/delete/query/modify/none",
  "target_task": "用户提到的任务标题关键词，用于匹配本地任务列表",
  "field": "如果是modify操作，用户想修改的字段名(deadline/reminder/submit_entry)",
  "value": "如果是modify操作，用户想设置的新值",
  "confidence": 0.0到1.0，你对意图判断的置信度,
  "reply": "给用户的简短确认文字，例如'好的，帮你把英语作业标记为完成'"
}

action说明：
- complete: 完成/搞定/做完/交了/提交了
- start: 开始做/开始/着手
- cancel: 取消/不做了/算了
- delete: 删除/删掉/不要了
- query: 查看/还有哪些/状态/进度
- modify: 改/修改/延期/推迟/提前
- remind: 提醒/设置提醒/改提醒时间
- none: 不是任务操作，是普通问答

注意事项：
- 只有当用户明确表达了操作意图时has_action才为true
- target_task应该是用户提到的任务关键词，不需要完全匹配
- 如果用户说"我最急的任务是什么"，这是query操作，target_task为空字符串
- reply要简洁自然，像一个助手的确认回复"""


async def parse_task_action(user_message: str) -> dict:
    """Parse user message to detect task operation intent."""
    service = VivoLlmService()
    response = await service.chat(
        ChatCompletionRequest(
            messages=[
                ChatMessage(role="system", content=SYSTEM_PROMPT),
                ChatMessage(role="user", content=user_message.strip()),
            ],
            model=settings.vivo_ai_model,
            stream=False,
        )
    )
    return _parse_response(response.content)


def _parse_response(content: str) -> dict:
    """Parse LLM response into a structured action dict."""
    text = content.strip()
    if text.startswith("```"):
        text = re.sub(r"^```(?:json)?", "", text).strip()
        text = re.sub(r"```$", "", text).strip()
    try:
        parsed = json.loads(text)
    except json.JSONDecodeError:
        match = re.search(r"\{.*\}", text, re.DOTALL)
        if not match:
            return _default_action()
        parsed = json.loads(match.group(0))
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
