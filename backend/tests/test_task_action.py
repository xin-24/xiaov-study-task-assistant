from app.services.task_action_service import _parse_response


def test_parses_vivo_function_call_envelope() -> None:
    result = _parse_response(
        '<APIs>[{"name":"complete_task","parameters":{"target_task":"数学作业"}}]</APIs>'
    )

    assert result["has_action"] is True
    assert result["action"] == "complete"
    assert result["target_task"] == "数学作业"
    assert result["confidence"] >= 0.7


def test_rejects_unknown_or_incomplete_function_call() -> None:
    unknown = _parse_response(
        '<APIs>[{"name":"unknown_task","parameters":{"target_task":"数学作业"}}]</APIs>'
    )
    missing_target = _parse_response(
        '<APIs>[{"name":"delete_task","parameters":{}}]</APIs>'
    )

    assert unknown["has_action"] is False
    assert missing_target["has_action"] is False


def test_plain_answer_does_not_trigger_function_call() -> None:
    result = _parse_response("你今天还有两个学习任务。")

    assert result["has_action"] is False
