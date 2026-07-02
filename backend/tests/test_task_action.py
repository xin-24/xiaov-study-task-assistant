from app.services.task_action_service import (
    ACTION_CONFIRMATION_REPLY,
    SYSTEM_PROMPT,
    _parse_response,
)


def test_parses_vivo_function_call_envelope() -> None:
    result = _parse_response(
        '<APIs>[{"name":"complete_task","parameters":{"target_task":"数学作业"}}]</APIs>'
    )

    assert result["has_action"] is True
    assert result["action"] == "complete"
    assert result["target_task"] == "数学作业"
    assert result["confidence"] >= 0.7
    assert result["reply"] == ACTION_CONFIRMATION_REPLY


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


def test_rejects_text_outside_function_call_envelope() -> None:
    result = _parse_response(
        '<APIs>[{"name":"complete_task","parameters":{"target_task":"数学作业"}}]</APIs>'
        "\n我帮你标记完成。"
    )

    assert result["has_action"] is False


def test_rejects_legacy_json_action() -> None:
    result = _parse_response(
        '{"has_action":true,"action":"delete","target_task":"英语作业"}'
    )

    assert result["has_action"] is False


def test_system_prompt_defines_conservative_action_boundaries() -> None:
    required_rules = (
        "没有任务列表和历史对话",
        "疑问、咨询、评价、建议、假设、条件句、否定句",
        "不得只执行其中一部分",
        "target_task 不能是代词",
        "确认文案由后端和客户端统一生成",
        "整个输出都会被视为无效",
    )

    for rule in required_rules:
        assert rule in SYSTEM_PROMPT


def test_system_prompt_contains_boundary_few_shots() -> None:
    examples = (
        "我数学做完了",
        "数学作业难不难",
        "我还没做完数学作业",
        "把它标记完成",
        "然后新建一个",
        "好的，有需要随时告诉我",
    )

    for example in examples:
        assert example in SYSTEM_PROMPT
