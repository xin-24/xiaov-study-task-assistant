package com.example.xiaovtask.data.mock;

import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.model.ConfidenceScore;
import com.example.xiaovtask.model.NoticeSource;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.model.ReminderPolicy;
import com.example.xiaovtask.util.DateTimeUtil;

import java.util.Arrays;

public final class MockNoticeData {
    private static final String SAMPLE_TEXT = "各组请在5月11日8:00前提交AIGC初赛策划书，"
            + "材料包括PPT、Demo及附件，提交入口见竞赛平台。";

    private MockNoticeData() {
    }

    public static NoticeSource sampleSource() {
        return new NoticeSource(
                "source_demo_001",
                AppConstants.SOURCE_TYPE_SCREENSHOT_TEXT,
                SAMPLE_TEXT,
                "local_screenshot_001",
                System.currentTimeMillis()
        );
    }

    public static RecognitionResult sampleRecognitionResult(NoticeSource source) {
        RecognitionResult result = new RecognitionResult();
        result.setEvidenceId("evidence_demo_001");
        result.setCourse("AIGC创新赛");
        result.setTask("提交初赛策划书");
        result.setDeadline(DateTimeUtil.createMillis(2026, 5, 11, 8, 0));
        result.setMaterials(Arrays.asList("PPT", "Demo", "附件"));
        result.setEntry("竞赛平台链接");
        result.setConfidenceScore(new ConfidenceScore(0.93d, 0.91d, 0.94d, 0.88d, 0.82d));
        result.setSuggestedSubtasks(Arrays.asList("完成策划书大纲", "补齐痛点数据", "检查模板格式"));
        result.setSuggestedReminderPolicy(new ReminderPolicy(Arrays.asList(24, 2), true));
        result.setSourceText(source == null ? SAMPLE_TEXT : source.getSourceText());
        return result;
    }
}
