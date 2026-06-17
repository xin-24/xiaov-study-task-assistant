import base64

import pytest

from app.services.vivo_ocr import VivoOcrRequestError, VivoOcrService


def test_vivo_ocr_extracts_words_result() -> None:
    service = VivoOcrService()

    text = service._extract_text(
        {
            "error_code": 0,
            "error_msg": "succ",
            "result": {
                "words": [
                    {"words": "明天下午5点前"},
                    {"words": "完成数学作业"},
                ],
                "angle": 0,
            },
        }
    )

    assert text == "明天下午5点前\n完成数学作业"


def test_vivo_ocr_extracts_coordinate_result() -> None:
    service = VivoOcrService()

    text = service._extract_text(
        {
            "error_code": 0,
            "error_msg": "succ",
            "result": {
                "OCR": [
                    {"words": "提交课程设计报告", "location": {}},
                    {"words": "截止6月20日18点", "location": {}},
                ],
                "angle": 0,
            },
        }
    )

    assert text == "提交课程设计报告\n截止6月20日18点"


def test_vivo_ocr_raises_on_service_error() -> None:
    service = VivoOcrService()

    with pytest.raises(VivoOcrRequestError, match="图像错误"):
        service._extract_text({"error_code": 2, "error_msg": "图像错误"})


def test_vivo_ocr_builds_documented_form() -> None:
    service = VivoOcrService()
    service.app_id = "demo_app_id"

    form = service._build_form(b"image-bytes")

    assert form["image"] == base64.b64encode(b"image-bytes").decode("utf-8")
    assert form["pos"] == "2"
    assert form["businessid"] == "aigcdemo_app_id"
    assert form["sessid"]
