"""Select a backend-owned model profile for each LLM use case."""

from dataclasses import dataclass
from enum import Enum

from app.core.config import settings
from app.schemas.chat import ChatMessage


class LlmUseCase(str, Enum):
    CHAT = "chat"
    TASK_ACTION = "task_action"
    NOTICE_EXTRACTION = "notice_extraction"
    NOTICE_REPAIR = "notice_repair"
    PLANNING = "planning"


class ThinkingMode(str, Enum):
    ENABLED = "enabled"
    DISABLED = "disabled"


@dataclass(frozen=True)
class LlmRoute:
    name: str
    model: str
    thinking: ThinkingMode

    def request_options(self) -> dict[str, object]:
        """Translate the common thinking mode to the selected model protocol."""
        if self.model.lower().startswith("qwen"):
            return {"enable_thinking": self.thinking == ThinkingMode.ENABLED}
        return {"thinking": {"type": self.thinking.value}}


class LlmRouter:
    """Keep model selection independent from notice/chat business processing."""

    planning_phrases = (
        "帮我安排",
        "怎么安排",
        "学习计划",
        "周末计划",
        "一周计划",
        "优先级",
        "时间冲突",
        "任务冲突",
        "先做什么",
        "多任务规划",
    )

    def resolve(
            self,
            use_case: LlmUseCase,
            messages: list[ChatMessage] | None = None,
    ) -> LlmRoute:
        if use_case in {LlmUseCase.NOTICE_REPAIR, LlmUseCase.PLANNING}:
            return self._reasoning_route()
        if use_case == LlmUseCase.CHAT and self._needs_reasoning(messages or []):
            return self._reasoning_route()
        return self._fast_route()

    def fallback(self) -> LlmRoute | None:
        if not settings.vivo_ai_fallback_enabled:
            return None
        model = settings.vivo_ai_fallback_model.strip()
        if not model:
            return None
        return LlmRoute("fallback", model, ThinkingMode.ENABLED)

    def _fast_route(self) -> LlmRoute:
        return LlmRoute(
            "fast",
            settings.vivo_ai_fast_model.strip(),
            ThinkingMode.DISABLED,
        )

    def _reasoning_route(self) -> LlmRoute:
        return LlmRoute(
            "reasoning",
            settings.vivo_ai_reasoning_model.strip(),
            ThinkingMode.ENABLED,
        )

    def _needs_reasoning(self, messages: list[ChatMessage]) -> bool:
        user_text = self._last_user_text(messages)
        return any(phrase in user_text for phrase in self.planning_phrases)

    def _last_user_text(self, messages: list[ChatMessage]) -> str:
        for message in reversed(messages):
            if message.role == "user":
                return message.content.strip().lower()
        return ""
