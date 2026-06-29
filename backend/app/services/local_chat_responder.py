"""Return deterministic replies for exact greetings without calling an LLM."""

import re

from app.schemas.chat import ChatMessage


class LocalChatResponder:
    greeting_answers = {
        "你好": "你好呀，我是小V。今天有什么学习任务需要一起处理？",
        "您好": "你好呀，我是小V。今天有什么学习任务需要一起处理？",
        "hi": "你好呀，我是小V。今天有什么学习任务需要一起处理？",
        "hello": "你好呀，我是小V。今天有什么学习任务需要一起处理？",
        "谢谢": "不客气，有新任务或学习计划时随时找我。",
        "thanks": "不客气，有新任务或学习计划时随时找我。",
    }

    def answer(self, messages: list[ChatMessage]) -> str | None:
        user_text = self._last_user_text(messages)
        normalized_text = re.sub(r"[\s。，！？!?~,]+", "", user_text).lower()
        return self.greeting_answers.get(normalized_text)

    def _last_user_text(self, messages: list[ChatMessage]) -> str:
        for message in reversed(messages):
            if message.role == "user":
                return message.content.strip()
        return ""
