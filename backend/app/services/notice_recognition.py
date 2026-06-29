import json
import re
from datetime import date, datetime, time, timedelta
from zoneinfo import ZoneInfo

from pydantic import ValidationError

from app.schemas.chat import ChatCompletionRequest, ChatMessage
from app.schemas.notice import NoticeRecognitionResponse
from app.services.llm_router import LlmUseCase
from app.services.vivo_llm import VivoLlmService
from app.services.vivo_ocr import VivoOcrService


class NoticeRecognitionError(RuntimeError):
    """Raised when the model output cannot be converted to a task card."""


class NoticeRecognitionService:
    """Extract a task card with Lite first and repair invalid structure with Pro once."""

    timezone = ZoneInfo("Asia/Shanghai")
    chinese_number_map = {
        "零": 0,
        "〇": 0,
        "一": 1,
        "二": 2,
        "两": 2,
        "三": 3,
        "四": 4,
        "五": 5,
        "六": 6,
        "七": 7,
        "八": 8,
        "九": 9,
    }
    weekday_map = {
        "一": 0,
        "1": 0,
        "二": 1,
        "2": 1,
        "三": 2,
        "3": 2,
        "四": 3,
        "4": 3,
        "五": 4,
        "5": 4,
        "六": 5,
        "6": 5,
        "日": 6,
        "天": 6,
        "7": 6,
    }

    async def recognize(self, raw_text: str, source_type: str = "文字输入通知") -> NoticeRecognitionResponse:
        primary_content = await self._request_model(raw_text, LlmUseCase.NOTICE_EXTRACTION)
        try:
            return self._parse_response(primary_content, raw_text, source_type)
        except NoticeRecognitionError as primary_error:
            repaired_content = await self._request_model(raw_text, LlmUseCase.NOTICE_REPAIR)
            try:
                return self._parse_response(repaired_content, raw_text, source_type)
            except NoticeRecognitionError as repair_error:
                raise NoticeRecognitionError(
                    f"Lite与Pro均未返回有效任务字段：{repair_error}"
                ) from primary_error

    async def recognize_image(self, image_bytes: bytes, _content_type: str) -> NoticeRecognitionResponse:
        raw_text = (await self._request_ocr_text(image_bytes)).strip()
        if not raw_text:
            raise NoticeRecognitionError("OCR没有从图片中识别出通知文本")
        return await self.recognize(raw_text, source_type="图片通知（OCR截图）")

    async def _request_model(self, raw_text: str, use_case: LlmUseCase) -> str:
        service = VivoLlmService()
        response = await service.chat(
            ChatCompletionRequest(
                messages=[
                    ChatMessage(role="system", content=self._build_system_prompt()),
                    ChatMessage(role="user", content=raw_text.strip()),
                ],
                stream=False,
            ),
            use_case,
            allow_retry=False,
        )
        return response.content

    def _parse_response(
            self,
            content: str,
            raw_text: str,
            source_type: str,
    ) -> NoticeRecognitionResponse:
        payload = self._parse_json_object(content)
        payload["raw_text"] = raw_text
        payload["source_type"] = source_type
        return self._build_response(payload)

    async def _request_ocr_text(self, image_bytes: bytes) -> str:
        return await VivoOcrService().recognize_text(image_bytes)

    def _build_system_prompt(self) -> str:
        now = datetime.now(self.timezone).strftime("%Y-%m-%d %H:%M")
        return (
            "你是学习通知DDL字段抽取器，只做结构化抽取，不聊天、不解释。"
            f"当前时间是 Asia/Shanghai {now}。"
            "请把用户输入的班群通知、学习平台通知或老师语音转写整理成客户端确认页需要的JSON。"
            "只能输出一个JSON对象，不能输出Markdown、代码块、注释或额外文字。"
            "JSON字段必须完全如下："
            "{"
            "\"title\":\"任务标题，尽量是动作+对象，例如提交课程设计报告\","
            "\"subject\":\"科目或课程，无法判断时填学习\","
            "\"deadline_text\":\"从通知中提取的截止时间原文或规范表达，例如明天下午5点、2026年6月20日18:00\","
            "\"deadline\":截止时间的Unix毫秒时间戳，必须按Asia/Shanghai解析相对时间,"
            "\"reminder_before_minutes\":提前提醒分钟数，未说明但提到提醒填60，完全未说明填30,"
            "\"evidence_text\":\"支持任务标题和DDL判断的通知原文短句，尽量不超过50字\","
            "\"ai_inference\":\"简短说明AI如何从证据推断任务字段，例如DDL = 2026-06-20 18:00\","
            "\"submit_entry\":\"提交入口，例如学习通、雨课堂、邮箱、纸质提交，无法判断填空字符串\","
            "\"deadline_time_defaulted\":如果通知只给出日期/星期但没有具体几点则为true，否则为false,"
            "\"submit_entry_missing\":如果没有识别到提交入口则为true，否则为false,"
            "\"clarification_questions\":[\"需要用户确认或补充的问题，最多2条\"],"
            "\"suggested_subtasks\":[\"2到4个可执行子任务\"],"
            "\"confidence\":{\"title\":0.0到1.0,\"subject\":0.0到1.0,\"deadline\":0.0到1.0,\"submit_entry\":0.0到1.0},"
            "\"materials\":[\"从通知推断需要准备的材料，如报告、截图、代码、数据集，没有则留空数组\"],"
            "\"materials_missing\":如果通知提到了需要提交的东西但无法确定完整清单则为true，否则为false"
            "}。"
            "confidence规则：通知原文明确写出该字段值时置信度≥0.8，需要推断时0.5到0.7，完全无法判断时<0.5。"
            "如果通知里有明天、后天、本周、下周、今晚等相对时间，必须结合当前时间换算成deadline。"
            "如果缺少明确截止日期，按最合理的学习任务截止时间推断，仍必须返回deadline。"
        )

    def _parse_json_object(self, content: str) -> dict:
        text = content.strip()
        if text.startswith("```"):
            text = re.sub(r"^```(?:json)?", "", text).strip()
            text = re.sub(r"```$", "", text).strip()
        try:
            parsed = json.loads(text)
        except json.JSONDecodeError as direct_error:
            match = re.search(r"\{.*\}", text, re.DOTALL)
            if not match:
                raise NoticeRecognitionError("大模型没有返回JSON对象") from direct_error
            try:
                parsed = json.loads(match.group(0))
            except json.JSONDecodeError as embedded_error:
                raise NoticeRecognitionError("大模型返回的JSON格式不合法") from embedded_error
        if not isinstance(parsed, dict):
            raise NoticeRecognitionError("大模型返回的不是JSON对象")
        return parsed

    def _build_response(self, payload: dict) -> NoticeRecognitionResponse:
        raw_text = str(payload.get("raw_text") or "").strip()
        normalized_deadline = self._normalize_deadline(raw_text, payload)
        if normalized_deadline is not None:
            payload["deadline"] = normalized_deadline
        payload["evidence_text"] = self._normalize_evidence(payload.get("evidence_text"), raw_text)
        payload["ai_inference"] = self._normalize_ai_inference(
            payload.get("ai_inference"),
            payload.get("deadline"),
        )
        submit_entry = self._normalize_submit_entry(payload.get("submit_entry"), raw_text)
        deadline_time_defaulted = self._deadline_time_defaulted(raw_text, payload)
        submit_entry_missing = not bool(submit_entry)
        payload["submit_entry"] = submit_entry
        payload["deadline_time_defaulted"] = deadline_time_defaulted
        payload["submit_entry_missing"] = submit_entry_missing
        payload["clarification_questions"] = self._build_clarification_questions(
            payload.get("clarification_questions"),
            deadline_time_defaulted,
            submit_entry_missing,
        )
        # 置信度：规范化为 0~1 的浮点数
        payload["confidence"] = self._normalize_confidence(payload.get("confidence"))
        # 材料清单
        payload["materials"] = self._normalize_materials(payload.get("materials"))
        # 紧急程度：根据截止时间自动判断
        payload["urgency"] = self._compute_urgency(payload.get("deadline"))
        # 材料缺失追问
        if payload.get("materials_missing") and len(payload["clarification_questions"]) < 2:
            self._append_question(payload["clarification_questions"], "通知提到了需要提交的内容，是否需要补充完整材料清单？")
        try:
            return NoticeRecognitionResponse.model_validate(payload)
        except ValidationError as exc:
            raise NoticeRecognitionError(f"大模型返回的任务字段不完整：{exc}") from exc

    def _normalize_evidence(self, evidence_text: object, raw_text: str) -> str:
        evidence = str(evidence_text or "").strip()
        if evidence:
            return evidence[:80]
        compact_raw_text = re.sub(r"\s+", " ", raw_text).strip()
        return compact_raw_text[:80]

    def _normalize_ai_inference(self, ai_inference: object, deadline: object) -> str:
        inference = str(ai_inference or "").strip()
        if inference:
            return inference[:80]
        deadline_time = self._coerce_model_deadline(deadline)
        if deadline_time is None:
            return ""
        deadline_text = datetime.fromtimestamp(deadline_time / 1000, self.timezone).strftime("%Y-%m-%d %H:%M")
        return f"DDL = {deadline_text}"

    def _normalize_submit_entry(self, submit_entry: object, raw_text: str) -> str:
        entry = str(submit_entry or "").strip()
        if entry:
            return entry[:40]
        detected_entry = self._detect_submit_entry(raw_text)
        return detected_entry[:40] if detected_entry else ""

    def _detect_submit_entry(self, raw_text: str) -> str:
        candidates = [
            "学习通",
            "雨课堂",
            "智慧树",
            "Canvas",
            "Moodle",
            "邮箱",
            "邮件",
            "QQ群",
            "微信群",
            "教务系统",
            "课程平台",
            "线下",
            "纸质",
        ]
        for candidate in candidates:
            if candidate in raw_text:
                return candidate
        email_match = re.search(r"[\w.+-]+@[\w-]+(?:\.[\w-]+)+", raw_text)
        if email_match:
            return email_match.group(0)
        return ""

    def _deadline_time_defaulted(self, raw_text: str, payload: dict) -> bool:
        now = self._now()
        raw_has_date = self._extract_date(raw_text, now) is not None
        raw_has_time = self._extract_time(raw_text) is not None
        if raw_has_date:
            return not raw_has_time

        deadline_text = str(payload.get("deadline_text") or "").strip()
        if not deadline_text:
            return False
        deadline_has_date = self._extract_date(deadline_text, now) is not None
        deadline_has_time = self._extract_time(deadline_text) is not None
        return deadline_has_date and not deadline_has_time

    def _build_clarification_questions(
            self,
            model_questions: object,
            deadline_time_defaulted: bool,
            submit_entry_missing: bool,
    ) -> list[str]:
        questions: list[str] = []
        if isinstance(model_questions, list):
            for question in model_questions:
                normalized_question = str(question or "").strip()
                if normalized_question and normalized_question not in questions:
                    questions.append(normalized_question[:80])
                if len(questions) >= 2:
                    break
        if deadline_time_defaulted:
            self._append_question(
                questions,
                "未识别到具体提交时间，是否默认当天 23:59？",
            )
        if submit_entry_missing:
            self._append_question(
                questions,
                "未识别到提交入口，是否稍后补充？",
            )
        return questions[:2]

    def _append_question(self, questions: list[str], question: str) -> None:
        if question not in questions:
            questions.append(question)

    def _normalize_deadline(self, raw_text: str, payload: dict) -> int | None:
        now = self._now()
        deadline_text = str(payload.get("deadline_text") or "").strip()
        candidates = [deadline_text, raw_text]
        for candidate in candidates:
            if not candidate:
                continue
            parsed_deadline = self._parse_deadline_text(candidate, now)
            if parsed_deadline is not None:
                return int(parsed_deadline.timestamp() * 1000)
        return self._coerce_model_deadline(payload.get("deadline"))

    def _now(self) -> datetime:
        return datetime.now(self.timezone)

    def _parse_deadline_text(self, text: str, now: datetime) -> datetime | None:
        parsed_date = self._extract_date(text, now)
        parsed_time = self._extract_time(text)
        if parsed_date is None and parsed_time is None:
            return None

        target_date, has_explicit_date = parsed_date or (now.date(), False)
        target_time = parsed_time or time(23, 59)
        deadline = datetime.combine(target_date, target_time, tzinfo=self.timezone)
        if not has_explicit_date and deadline <= now:
            deadline += timedelta(days=1)
        return deadline

    def _extract_date(self, text: str, now: datetime) -> tuple[date, bool] | None:
        explicit_date = self._extract_explicit_date(text, now)
        if explicit_date is not None:
            return explicit_date, True

        relative_date = self._extract_relative_date(text, now)
        if relative_date is not None:
            return relative_date, True

        weekday_date = self._extract_weekday_date(text, now)
        if weekday_date is not None:
            return weekday_date, True
        return None

    def _extract_explicit_date(self, text: str, now: datetime) -> date | None:
        patterns = [
            r"(?:(?P<year>\d{4})年)?(?P<month>\d{1,2}|[零〇一二两三四五六七八九十]{1,3})月"
            r"(?P<day>\d{1,2}|[零〇一二两三四五六七八九十]{1,3})(?:日|号)?",
            r"(?:(?P<year>\d{4})[-/.])(?P<month>\d{1,2})[-/.](?P<day>\d{1,2})",
        ]
        for pattern in patterns:
            match = re.search(pattern, text)
            if not match:
                continue
            year = int(match.group("year")) if match.groupdict().get("year") else now.year
            month = self._to_int(match.group("month"))
            day = self._to_int(match.group("day"))
            if month is None or day is None:
                continue
            try:
                target_date = date(year, month, day)
            except ValueError:
                continue
            if not match.groupdict().get("year") and target_date < now.date():
                try:
                    target_date = date(year + 1, month, day)
                except ValueError:
                    continue
            return target_date
        return None

    def _extract_relative_date(self, text: str, now: datetime) -> date | None:
        relative_days = [
            ("大后天", 3),
            ("后天", 2),
            ("明天", 1),
            ("明早", 1),
            ("明晚", 1),
            ("今天", 0),
            ("今晚", 0),
            ("今早", 0),
        ]
        for keyword, days in relative_days:
            if keyword in text:
                return (now + timedelta(days=days)).date()
        return None

    def _extract_weekday_date(self, text: str, now: datetime) -> date | None:
        match = re.search(r"(?P<prefix>下周|下星期|本周|这周|本星期|星期|周)(?P<weekday>[一二三四五六日天1-7])", text)
        if not match:
            return None
        target_weekday = self.weekday_map.get(match.group("weekday"))
        if target_weekday is None:
            return None
        days_until = target_weekday - now.weekday()
        if match.group("prefix") in {"下周", "下星期"}:
            days_until += 7
        elif days_until < 0:
            days_until += 7
        return (now + timedelta(days=days_until)).date()

    def _extract_time(self, text: str) -> time | None:
        period_match = re.search(r"凌晨|早上|上午|中午|下午|晚上|今晚|傍晚|晚间", text)
        period = period_match.group(0) if period_match else ""
        number = r"\d{1,2}|[零〇一二两三四五六七八九十]{1,3}"

        colon_match = re.search(rf"(?P<hour>{number})\s*[:：]\s*(?P<minute>\d{{1,2}})", text)
        if colon_match:
            return self._build_time(colon_match.group("hour"), colon_match.group("minute"), period)

        point_match = re.search(rf"(?P<hour>{number})\s*(?:点|时)\s*(?P<minute>半|一刻|三刻|\d{{1,2}}|[零〇一二两三四五六七八九十]{{1,3}})?", text)
        if point_match:
            return self._build_time(point_match.group("hour"), point_match.group("minute"), period)
        return None

    def _build_time(self, hour_text: str, minute_text: str | None, period: str) -> time | None:
        hour = self._to_int(hour_text)
        if hour is None:
            return None
        minute = self._parse_minute(minute_text)
        if minute is None:
            return None
        hour = self._apply_period(hour, period)
        if hour is None or hour > 23 or minute > 59:
            return None
        return time(hour, minute)

    def _parse_minute(self, minute_text: str | None) -> int | None:
        if not minute_text:
            return 0
        if minute_text == "半":
            return 30
        if minute_text == "一刻":
            return 15
        if minute_text == "三刻":
            return 45
        return self._to_int(minute_text)

    def _apply_period(self, hour: int, period: str) -> int | None:
        if hour > 24:
            return None
        if period in {"下午", "晚上", "今晚", "傍晚", "晚间"} and 1 <= hour < 12:
            return hour + 12
        if period == "中午" and 1 <= hour < 11:
            return hour + 12
        if period == "凌晨" and hour == 12:
            return 0
        if hour == 24:
            return 0
        return hour

    def _to_int(self, value: str | None) -> int | None:
        if not value:
            return None
        if value.isdigit():
            return int(value)
        if value == "十":
            return 10
        if "十" in value:
            left, right = value.split("十", 1)
            tens = self.chinese_number_map.get(left, 1) if left else 1
            ones = self.chinese_number_map.get(right, 0) if right else 0
            return tens * 10 + ones
        return self.chinese_number_map.get(value)

    def _coerce_model_deadline(self, value: object) -> int | None:
        try:
            deadline = int(value)
        except (TypeError, ValueError):
            return None
        if deadline < 10_000_000_000:
            return deadline * 1000
        return deadline

    def _normalize_confidence(self, confidence: object) -> dict:
        """将置信度规范化为 {field: 0.0~1.0} 的字典。"""
        default = {"title": 0.7, "subject": 0.7, "deadline": 0.7, "submit_entry": 0.5}
        if not isinstance(confidence, dict):
            return default
        result = {}
        for field in ["title", "subject", "deadline", "submit_entry"]:
            raw = confidence.get(field, default[field])
            try:
                val = float(raw)
                result[field] = max(0.0, min(1.0, val))
            except (TypeError, ValueError):
                result[field] = default[field]
        return result

    def _normalize_materials(self, materials: object) -> list[str]:
        """规范化材料清单。"""
        if not isinstance(materials, list):
            return []
        result = []
        for item in materials:
            s = str(item or "").strip()
            if s and s not in result:
                result.append(s[:30])
            if len(result) >= 6:
                break
        return result

    def _compute_urgency(self, deadline: object) -> str:
        """根据截止时间计算紧急程度：normal / urgent / overdue。"""
        deadline_ms = self._coerce_model_deadline(deadline)
        if deadline_ms is None:
            return "normal"
        now_ms = int(self._now().timestamp() * 1000)
        hours_left = (deadline_ms - now_ms) / (1000 * 60 * 60)
        if hours_left < 0:
            return "overdue"
        if hours_left <= 48:
            return "urgent"
        return "normal"
