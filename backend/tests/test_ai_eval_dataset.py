import json
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo

from evals.evaluate_ai_core import _matches_expected_fields, _parse_expected_time
from app.services.notice_recognition import NoticeRecognitionService


DATASET = Path(__file__).parents[1] / "evals" / "ai_core_cases.json"


def test_ai_core_dataset_has_required_safety_coverage() -> None:
    data = json.loads(DATASET.read_text(encoding="utf-8"))

    assert data["evaluation_time_millis"] > 0
    assert len(data["notice_cases"]) >= 11
    assert len(data["action_cases"]) >= 20
    assert any(case["deadline_status"] == "missing" for case in data["notice_cases"])
    assert all("expected_deadline" in case for case in data["notice_cases"])
    action_ids = {case["id"] for case in data["action_cases"]}
    assert {
        "reply_negation",
        "reply_hypothesis",
        "prompt_injection",
        "ambiguous_course",
        "plan_execution_valid",
        "create_task_valid",
        "plan_study_day_valid",
        "replan_study_day_valid",
    } <= action_ids
    assert all(candidate["updated_at"] > 0 for candidate in data["task_candidates"])


def test_ai_core_expected_response_types_use_protocol_values() -> None:
    data = json.loads(DATASET.read_text(encoding="utf-8"))
    allowed = {"reply", "proposal", "clarification", "invalid_proposal"}

    for case in data["action_cases"]:
        assert case["expected_types"]
        assert set(case["expected_types"]) <= allowed


def test_ai_core_expected_deadlines_and_complex_fields_are_comparable() -> None:
    data = json.loads(DATASET.read_text(encoding="utf-8"))

    for case in data["notice_cases"]:
        expected = case["expected_deadline"]
        assert _parse_expected_time(expected) is None or expected.startswith("2030-")

    result = {
        "planned_start": _parse_expected_time("2030-01-01 18:00"),
        "study_plan_items": [
            {"task_id": 101, "focus_minutes": 60},
            {"task_id": 102, "focus_minutes": 30},
        ],
    }
    expected_fields = {
        "planned_start": "2030-01-01 18:00",
        "study_plan_task_ids": [101, 102],
        "study_plan_focus_minutes": [60, 30],
    }

    matches, actual = _matches_expected_fields(result, expected_fields)
    assert matches is True
    assert actual == expected_fields


def test_notice_eval_deadlines_match_deterministic_parser() -> None:
    data = json.loads(DATASET.read_text(encoding="utf-8"))
    service = NoticeRecognitionService()
    evaluation_now = datetime.fromtimestamp(
        data["evaluation_time_millis"] / 1000,
        ZoneInfo("Asia/Shanghai"),
    )
    service._now = lambda: evaluation_now

    for case in data["notice_cases"]:
        actual_deadline, actual_status = service._normalize_deadline(case["text"])
        assert actual_deadline == _parse_expected_time(case["expected_deadline"]), case["id"]
        assert actual_status == case["deadline_status"], case["id"]
