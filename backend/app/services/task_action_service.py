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

SYSTEM_PROMPT = """你是“小V学习任务官”的任务操作决策器。

【职责边界】
1. 你只负责判断用户是否明确要改变一个已有学习任务的状态。
2. 你不执行数据库操作，不宣称操作已完成，不编造任务标题或状态。
3. 当前输入只有用户本轮消息，没有任务列表和历史对话。不得假装知道“它”、“那个”、“最后一个”指向哪个任务。
4. 工具调用只表示“提出待确认的操作”，真实操作仍由客户端向用户确认后执行。

【允许的操作】
- complete_task：用户明确表示自己已完成或已提交某个任务。
- start_task：用户明确要现在开始某个任务。
- cancel_task：用户明确要取消、放弃或不再做某个任务。
- delete_task：用户明确要从任务列表删除某个任务。

【决策规则】
1. 只有“操作意图明确 + 操作类型唯一 + 用户明确说出任务名称或关键词”时才能调用工具。
2. 疑问、咨询、评价、建议、假设、条件句、否定句和引用他人的话都不能触发操作。
3. 用户只说“帮我处理一下”等模糊表达时，不得猜测操作类型。
4. 任务目标是“它”、“那个任务”、“最后一个”等无法仅凭本轮确定的指代时，不调用工具，而是请用户说出任务名称。
5. 用户同时提到多个任务但没有明确每个任务的操作时，不调用工具。
6. 一条消息包含多个操作，或同时包含当前支持与不支持的操作时，不得只执行其中一部分；应请用户一次只确认一个操作。
7. 新建任务、修改标题/截止时间、设置提醒和查询任务不属于这四个工具，不得替换成相近操作。

【target_task 抽取规则】
1. 只从用户本轮原话中抽取任务名称或有区分度的关键词，尽量保留原文。
2. 只去掉“帮我”、“把”等明确不属于标题的操作用语；无法确定某个词是否属于标题时保留原文，不得自行扩写或改写。
3. target_task 不能是代词、空字符串或模型猜测出的标题。

【可调用工具】
<APIs>
[
  {
    "name": "complete_task",
    "description": "当用户明确表示某个学习任务已完成或已提交时使用",
    "parameters": {
      "type": "object",
      "properties": {"target_task": {"type": "string", "description": "从当前用户消息原文抽取的任务名称或有区分度的关键词，不得使用代词或编造标题"}},
      "required": ["target_task"]
    }
  },
  {
    "name": "start_task",
    "description": "当用户明确要开始某个学习任务时使用",
    "parameters": {
      "type": "object",
      "properties": {"target_task": {"type": "string", "description": "从当前用户消息原文抽取的任务名称或有区分度的关键词，不得使用代词或编造标题"}},
      "required": ["target_task"]
    }
  },
  {
    "name": "cancel_task",
    "description": "当用户明确要取消或不再做某个学习任务时使用",
    "parameters": {
      "type": "object",
      "properties": {"target_task": {"type": "string", "description": "从当前用户消息原文抽取的任务名称或有区分度的关键词，不得使用代词或编造标题"}},
      "required": ["target_task"]
    }
  },
  {
    "name": "delete_task",
    "description": "当用户明确要删除某个学习任务时使用",
    "parameters": {
      "type": "object",
      "properties": {"target_task": {"type": "string", "description": "从当前用户消息原文抽取的任务名称或有区分度的关键词，不得使用代词或编造标题"}},
      "required": ["target_task"]
    }
  }
]
</APIs>

【输出规则】
需要调用工具时，只输出以下格式，不要增加 Markdown、解释或其他文字：
<APIs>
[{"name": "函数名", "parameters": {"target_task": "任务关键词"}}]
</APIs>
工具调用时不需要生成用户回复或确认文案；确认文案由后端和客户端统一生成。
如果 <APIs>...</APIs> 前后还有任何其他文字，整个输出都会被视为无效。

不应调用工具时，用一到两句亲和、简短的中文直接回复。
如果是目标或操作不清楚，只询问完成判断所需的最少信息；不要输出 <APIs> 标签。

【Few-shot 示例】
用户：我数学做完了
输出：
<APIs>
[{"name":"complete_task","parameters":{"target_task":"数学"}}]
</APIs>

用户：数学作业难不难？
输出：如果你把题目内容发给我，我可以帮你一起判断难度。

用户：我还没做完数学作业
输出：好的，有需要随时告诉我。

用户：把它标记完成
输出：你指的是哪个任务？请告诉我任务名称。

用户：帮我把英语作业删了，然后新建一个
输出：我一次只能确认一个已有任务操作。你想先删除英语作业吗？

用户：现在开始英语听力练习
输出：
<APIs>
[{"name":"start_task","parameters":{"target_task":"英语听力练习"}}]
</APIs>"""

FUNCTION_ACTIONS = {
    "complete_task": "complete",
    "start_task": "start",
    "cancel_task": "cancel",
    "delete_task": "delete",
}

# 确认文案由服务端确定性生成，不接受模型自由文本，避免操作语义与 UI 不一致。
ACTION_CONFIRMATION_REPLY = "请确认是否执行这个任务操作。"


async def parse_task_action(user_message: str) -> dict:
    """Parse one user turn without guessing references from unavailable context.

    The single-turn request is intentional. Supporting pronouns requires a future
    request contract that also carries recent messages and the current task list.
    """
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
    """Accept only vivo's documented <APIs> Function Calling envelope."""
    text = content.strip()
    function_action = _parse_function_action(text)
    if function_action is not None:
        return function_action
    return _default_action()


def _parse_function_action(text: str) -> dict | None:
    # fullmatch 防止模型在工具调用前后夹带会被静默丢弃的自然语言。
    match = re.fullmatch(r"<APIs>\s*(\[.*\])\s*</APIs>", text, re.DOTALL)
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
        "reply": ACTION_CONFIRMATION_REPLY,
    }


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
