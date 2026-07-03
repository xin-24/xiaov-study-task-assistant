from datetime import datetime
from zoneinfo import ZoneInfo

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.services.llm_router import LlmUseCase
from app.services.notice_recognition import NoticeRecognitionService


def test_notice_recognition_extracts_task_fields(monkeypatch) -> None:
    async def fake_request_model(self, raw_text: str, use_case: LlmUseCase) -> str:
        return """
        {
          "title": "提交数据结构课程设计报告",
          "subject": "数据结构",
          "deadline_text": "2026年6月20日下午6点",
          "deadline": 1781949600000,
          "reminder_before_minutes": 120,
          "suggested_subtasks": ["完成报告正文", "检查格式", "按要求提交并确认成功"]
        }
        """

    monkeypatch.setattr(NoticeRecognitionService, "_request_model", fake_request_model)
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/notice/recognize",
        json={"raw_text": "请在2026年6月20日下午6点前提交数据结构课程设计报告，提前2小时提醒。"},
    )

    assert response.status_code == 200
    data = response.json()
    expected_deadline = datetime(2026, 6, 20, 18, 0, tzinfo=ZoneInfo("Asia/Shanghai"))
    assert data["raw_text"]
    assert data["subject"] == "数据结构"
    assert "课程设计报告" in data["title"]
    assert data["deadline"] == int(expected_deadline.timestamp() * 1000)
    assert data["reminder_before_minutes"] == 120
    assert data["source_type"] == "文字输入通知"
    assert data["evidence_text"]
    assert data["ai_inference"]
    assert data["deadline_time_defaulted"] is False
    assert data["submit_entry_missing"] is True
    assert data["suggested_subtasks"]


def test_notice_recognition_normalizes_relative_deadline(monkeypatch) -> None:
    async def fake_request_model(self, raw_text: str, use_case: LlmUseCase) -> str:
        return """
        {
          "title": "完成数学作业",
          "subject": "数学",
          "deadline_text": "明天下午5点",
          "deadline": 1794808800000,
          "reminder_before_minutes": 60,
          "suggested_subtasks": ["完成习题", "检查答案", "提交作业"]
        }
        """

    def fake_now(self) -> datetime:
        return datetime(2026, 6, 16, 21, 55, tzinfo=ZoneInfo("Asia/Shanghai"))

    monkeypatch.setattr(NoticeRecognitionService, "_request_model", fake_request_model)
    monkeypatch.setattr(NoticeRecognitionService, "_now", fake_now)
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/notice/recognize",
        json={"raw_text": "明天下午5点前完成数学作业，提前1小时提醒"},
    )

    assert response.status_code == 200
    data = response.json()
    expected_deadline = datetime(2026, 6, 17, 17, 0, tzinfo=ZoneInfo("Asia/Shanghai"))
    assert data["deadline"] == int(expected_deadline.timestamp() * 1000)


def test_notice_recognition_flags_missing_time_and_submit_entry(monkeypatch) -> None:
    async def fake_request_model(self, raw_text: str, use_case: LlmUseCase) -> str:
        return """
        {
          "title": "提交实验报告",
          "subject": "实验课",
          "deadline_text": "下周五",
          "deadline": 1794808800000,
          "reminder_before_minutes": 60,
          "suggested_subtasks": ["完成实验报告", "检查格式", "提交作业"]
        }
        """

    def fake_now(self) -> datetime:
        return datetime(2026, 6, 16, 21, 55, tzinfo=ZoneInfo("Asia/Shanghai"))

    monkeypatch.setattr(NoticeRecognitionService, "_request_model", fake_request_model)
    monkeypatch.setattr(NoticeRecognitionService, "_now", fake_now)
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/notice/recognize",
        json={"raw_text": "实验报告下周五交"},
    )

    assert response.status_code == 200
    data = response.json()
    expected_deadline = datetime(2026, 6, 26, 23, 59, tzinfo=ZoneInfo("Asia/Shanghai"))
    assert data["deadline"] == int(expected_deadline.timestamp() * 1000)
    assert data["deadline_time_defaulted"] is True
    assert data["deadline_status"] == "time_defaulted"
    assert data["field_sources"]["deadline"] == "rule_derived"
    assert data["submit_entry_missing"] is True
    assert "未识别到具体提交时间" in data["clarification_questions"][0]
    assert "未识别到提交入口" in data["clarification_questions"][1]


def test_notice_recognition_never_invents_missing_deadline(monkeypatch) -> None:
    async def fake_request_model(self, raw_text: str, use_case: LlmUseCase) -> str:
        return """
        {
          "title": "完成实验报告",
          "subject": "实验课",
          "deadline_text": "明天晚上8点",
          "deadline": 1893456000000,
          "reminder_before_minutes": 30,
          "clarification_questions": [],
          "suggested_subtasks": ["整理实验数据", "撰写报告"]
        }
        """

    monkeypatch.setattr(NoticeRecognitionService, "_request_model", fake_request_model)
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/notice/recognize",
        json={"raw_text": "请记得完成实验报告。"},
    )

    assert response.status_code == 200
    data = response.json()
    assert data["deadline"] is None
    assert data["deadline_status"] == "missing"
    assert data["field_sources"]["deadline"] == "missing"
    assert data["deadline_time_defaulted"] is False
    assert any("补充" in question for question in data["clarification_questions"])


@pytest.mark.parametrize(
    ("raw_text", "expected_deadline"),
    [
        (
            "7月3日发布作业，7月5日20点截止",
            datetime(2026, 7, 5, 20, 0, tzinfo=ZoneInfo("Asia/Shanghai")),
        ),
        (
            "原定7月5日，现改为7月6日截止",
            datetime(2026, 7, 6, 23, 59, tzinfo=ZoneInfo("Asia/Shanghai")),
        ),
        (
            "7月5日上午9点答疑，晚上8点前提交报告",
            datetime(2026, 7, 5, 20, 0, tzinfo=ZoneInfo("Asia/Shanghai")),
        ),
        (
            "报告完成时间为7月3日至7月5日截止",
            datetime(2026, 7, 5, 23, 59, tzinfo=ZoneInfo("Asia/Shanghai")),
        ),
    ],
)
def test_notice_recognition_selects_semantic_deadline_candidate(
        monkeypatch,
        raw_text: str,
        expected_deadline: datetime,
) -> None:
    async def fake_request_model(self, text: str, use_case: LlmUseCase) -> str:
        return """
        {
          "title": "提交课程报告",
          "subject": "课程",
          "deadline_text": "7月99日",
          "deadline": 1893456000000,
          "evidence_text": "通知明确写着7月99日截止",
          "ai_inference": "DDL = 2099-01-01 00:00",
          "reminder_before_minutes": 30,
          "suggested_subtasks": ["完成报告", "检查并提交"]
        }
        """

    def fake_now(self) -> datetime:
        return datetime(2026, 7, 3, 10, 0, tzinfo=ZoneInfo("Asia/Shanghai"))

    monkeypatch.setattr(NoticeRecognitionService, "_request_model", fake_request_model)
    monkeypatch.setattr(NoticeRecognitionService, "_now", fake_now)
    response = TestClient(app).post(
        "/api/v1/ai/notice/recognize",
        json={"raw_text": raw_text},
    )

    assert response.status_code == 200
    data = response.json()
    assert data["deadline"] == int(expected_deadline.timestamp() * 1000)
    assert data["evidence_text"] == raw_text
    assert data["ai_inference"] == f"DDL = {expected_deadline:%Y-%m-%d %H:%M}"


def test_notice_image_recognition_extracts_task_fields(monkeypatch) -> None:
    async def fake_request_ocr_text(self, image_bytes: bytes) -> str:
        assert image_bytes == b"fake-image"
        return "请在2026年6月20日下午6点前提交数据结构课程设计报告，提前2小时提醒。"

    async def fake_request_model(self, raw_text: str, use_case: LlmUseCase) -> str:
        assert raw_text == "请在2026年6月20日下午6点前提交数据结构课程设计报告，提前2小时提醒。"
        return """
        {
          "title": "提交数据结构课程设计报告",
          "subject": "数据结构",
          "deadline_text": "2026年6月20日下午6点",
          "deadline": 1781949600000,
          "reminder_before_minutes": 120,
          "suggested_subtasks": ["完成报告正文", "检查格式", "按要求提交并确认成功"]
        }
        """

    monkeypatch.setattr(NoticeRecognitionService, "_request_ocr_text", fake_request_ocr_text)
    monkeypatch.setattr(NoticeRecognitionService, "_request_model", fake_request_model)
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/notice/recognize-image",
        content=b"fake-image",
        headers={"Content-Type": "image/png"},
    )

    assert response.status_code == 200
    data = response.json()
    expected_deadline = datetime(2026, 6, 20, 18, 0, tzinfo=ZoneInfo("Asia/Shanghai"))
    assert "课程设计报告" in data["title"]
    assert data["raw_text"].startswith("请在2026年6月20日")
    assert data["deadline"] == int(expected_deadline.timestamp() * 1000)
    assert data["source_type"] == "图片通知（OCR截图）"
    assert data["evidence_text"]
    assert data["ai_inference"]
    assert data["submit_entry_missing"] is True


def test_notice_image_recognition_rejects_non_image() -> None:
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/notice/recognize-image",
        content=b"not-image",
        headers={"Content-Type": "text/plain"},
    )

    assert response.status_code == 415


def test_notice_recognition_rejects_invalid_model_json(monkeypatch) -> None:
    async def fake_request_model(self, raw_text: str, use_case: LlmUseCase) -> str:
        return "我觉得这个任务挺重要的"

    monkeypatch.setattr(NoticeRecognitionService, "_request_model", fake_request_model)
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/notice/recognize",
        json={"raw_text": "明天下午5点前完成数学练习册第3页，记得提前提醒。"},
    )

    assert response.status_code == 502
    assert "JSON" in response.json()["detail"]


def test_notice_recognition_upgrades_invalid_lite_output_to_pro(monkeypatch) -> None:
    use_cases: list[LlmUseCase] = []

    async def fake_request_model(self, raw_text: str, use_case: LlmUseCase) -> str:
        use_cases.append(use_case)
        if use_case == LlmUseCase.NOTICE_EXTRACTION:
            return "这不是JSON"
        return """
        {
          "title": "提交英语作文",
          "subject": "英语",
          "deadline_text": "2026年6月30日20:00",
          "deadline": 1782820800000,
          "reminder_before_minutes": 30,
          "suggested_subtasks": ["完成初稿", "检查语法", "提交"]
        }
        """

    monkeypatch.setattr(NoticeRecognitionService, "_request_model", fake_request_model)
    client = TestClient(app)

    response = client.post(
        "/api/v1/ai/notice/recognize",
        json={"raw_text": "请6月30日晚8点前提交英语作文"},
    )

    assert response.status_code == 200
    assert response.json()["title"] == "提交英语作文"
    assert use_cases == [LlmUseCase.NOTICE_EXTRACTION, LlmUseCase.NOTICE_REPAIR]
