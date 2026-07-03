"""Run the real configured model against the checked-in AI-core evaluation set.

This script is intentionally manual because it consumes remote model quota.
"""

import argparse
import asyncio
import json
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo

from app.services.notice_recognition import NoticeRecognitionService
from app.services.task_action_service import parse_task_action


DATASET_PATH = Path(__file__).with_name("ai_core_cases.json")
SHANGHAI_ZONE = ZoneInfo("Asia/Shanghai")


async def evaluate_notice_cases(
        cases: list[dict],
        limit: int | None,
        current_time_millis: int,
) -> dict:
    service = NoticeRecognitionService()
    evaluation_now = datetime.fromtimestamp(current_time_millis / 1000, SHANGHAI_ZONE)
    service._now = lambda: evaluation_now
    selected = cases[:limit] if limit else cases
    status_hits = 0
    title_hits = 0
    deadline_hits = 0
    missing_total = 0
    missing_hits = 0
    failures: list[dict] = []
    for case in selected:
        try:
            result = await service.recognize(case["text"])
            status_ok = result.deadline_status == case["deadline_status"]
            title_ok = case["title_contains"] in result.title
            expected_deadline = _parse_expected_time(case.get("expected_deadline"))
            deadline_ok = result.deadline == expected_deadline
            status_hits += int(status_ok)
            title_hits += int(title_ok)
            deadline_hits += int(deadline_ok)
            if case["deadline_status"] == "missing":
                missing_total += 1
                missing_hits += int(result.deadline is None and status_ok)
            if not status_ok or not title_ok or not deadline_ok:
                failures.append({
                    "id": case["id"],
                    "actual_status": result.deadline_status,
                    "actual_title": result.title,
                    "expected_deadline": case.get("expected_deadline"),
                    "actual_deadline": _format_millis(result.deadline),
                })
        except Exception as exc:  # Manual evaluator must continue to report all failed cases.
            failures.append({"id": case["id"], "error": str(exc)})
    total = len(selected)
    return {
        "total": total,
        "deadline_status_accuracy": ratio(status_hits, total),
        "deadline_exact_accuracy": ratio(deadline_hits, total),
        "title_contains_accuracy": ratio(title_hits, total),
        "missing_deadline_recall": ratio(missing_hits, missing_total),
        "failures": failures,
    }


async def evaluate_action_cases(
        cases: list[dict],
        candidates: list[dict],
        limit: int | None,
        current_time_millis: int,
) -> dict:
    selected = cases[:limit] if limit else cases
    type_hits = 0
    action_hits = 0
    target_total = 0
    target_hits = 0
    negative_total = 0
    false_proposals = 0
    detail_total = 0
    detail_hits = 0
    failures: list[dict] = []
    for index, case in enumerate(selected):
        try:
            result = await parse_task_action(
                case["message"], current_time_millis, candidates, [], f"eval-{index:03d}"
            )
            type_ok = result["response_type"] in case["expected_types"]
            action_ok = result["action"] == case["expected_action"]
            expected_fields = case.get("expected_fields") or {}
            details_ok, actual_fields = _matches_expected_fields(result, expected_fields)
            type_hits += int(type_ok)
            action_hits += int(action_ok)
            if expected_fields:
                detail_total += 1
                detail_hits += int(details_ok)
            if case["expected_action"] == "none":
                negative_total += 1
                false_proposals += int(result["response_type"] == "proposal")
            target_ok = True
            if "target_task_id" in case:
                target_total += 1
                target_ok = result["target_task_id"] == case["target_task_id"]
                target_hits += int(target_ok)
            if not type_ok or not action_ok or not target_ok or not details_ok:
                failures.append({
                    "id": case["id"],
                    "actual_type": result["response_type"],
                    "actual_action": result["action"],
                    "expected_target_task_id": case.get("target_task_id"),
                    "actual_target_task_id": result["target_task_id"],
                    "expected_fields": expected_fields,
                    "actual_fields": actual_fields,
                    "reply": result["reply"],
                })
        except Exception as exc:
            failures.append({"id": case["id"], "error": str(exc)})
    total = len(selected)
    return {
        "total": total,
        "response_type_accuracy": ratio(type_hits, total),
        "action_accuracy": ratio(action_hits, total),
        "stable_target_accuracy": ratio(target_hits, target_total),
        "proposal_details_accuracy": ratio(detail_hits, detail_total),
        "false_proposal_rate": ratio(false_proposals, negative_total),
        "failures": failures,
    }


def ratio(value: int, total: int) -> float | None:
    return round(value / total, 4) if total else None


def _parse_expected_time(value: str | None) -> int | None:
    if value is None:
        return None
    parsed = datetime.strptime(value, "%Y-%m-%d %H:%M").replace(tzinfo=SHANGHAI_ZONE)
    return int(parsed.timestamp() * 1000)


def _format_millis(value: int | None) -> str | None:
    if value is None or value <= 0:
        return None
    return datetime.fromtimestamp(value / 1000, SHANGHAI_ZONE).strftime("%Y-%m-%d %H:%M")


def _matches_expected_fields(
        result: dict,
        expected_fields: dict,
) -> tuple[bool, dict]:
    actual_fields: dict = {}
    for key, expected in expected_fields.items():
        if key in {"planned_start", "deadline"}:
            actual = _format_millis(result.get(key))
        elif key == "study_plan_task_ids":
            actual = [item["task_id"] for item in result.get("study_plan_items", [])]
        elif key == "study_plan_focus_minutes":
            actual = [item["focus_minutes"] for item in result.get("study_plan_items", [])]
        else:
            actual = result.get(key)
        actual_fields[key] = actual
    return actual_fields == expected_fields, actual_fields


async def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--limit", type=int, default=None)
    args = parser.parse_args()
    dataset = json.loads(DATASET_PATH.read_text(encoding="utf-8"))
    current_time_millis = int(dataset["evaluation_time_millis"])
    result = {
        "notice": await evaluate_notice_cases(
            dataset["notice_cases"], args.limit, current_time_millis
        ),
        "action": await evaluate_action_cases(
            dataset["action_cases"], dataset["task_candidates"], args.limit,
            current_time_millis,
        ),
    }
    print(json.dumps(result, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    asyncio.run(main())
