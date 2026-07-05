"""Return deterministic replies for exact greetings without calling an LLM."""

import re

from app.schemas.chat import ChatMessage
from app.services.user_profile_context import build_identity_answer


class LocalChatResponder:
    capability_phrases = (
        "你能做什么",
        "你会做什么",
        "你有什么操作",
        "有什么功能",
        "可以操作什么",
        "fc能做什么",
    )
    capability_answer = (
        "我可以在你确认后执行这些操作：新建任务、开始任务、标记完成、取消或删除任务；"
        "修改任务标题、科目、截止时间和预计用时；为任务制定执行计划和提醒；"
        "安排或重排多项学习任务；启动专注计时。你也可以查询任务或让我拆解学习步骤。"
    )
    greeting_answers = {
        "你好": "你好呀，我是小V。今天有什么学习任务需要一起处理？",
        "您好": "你好呀，我是小V。今天有什么学习任务需要一起处理？",
        "hi": "你好呀，我是小V。今天有什么学习任务需要一起处理？",
        "hello": "你好呀，我是小V。今天有什么学习任务需要一起处理？",
        "谢谢": "不客气，有新任务或学习计划时随时找我。",
        "thanks": "不客气，有新任务或学习计划时随时找我。",
    }

    def answer(self, messages: list[ChatMessage], user_profile: object = None) -> str | None:
        user_text = self._last_user_text(messages)
        normalized_text = re.sub(r"[\s。，！？!?~,]+", "", user_text).lower()
        if normalized_text in {"我是谁", "我的个人信息", "我的档案"}:
            profile_answer = build_identity_answer(user_profile)
            if profile_answer:
                return profile_answer
        if any(phrase in normalized_text for phrase in self.capability_phrases):
            return self.capability_answer
        return self.greeting_answers.get(normalized_text)

    def _last_user_text(self, messages: list[ChatMessage]) -> str:
        for message in reversed(messages):
            if message.role == "user":
                return message.content.strip()
        return ""
