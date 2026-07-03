package com.example.xiaovtask.service.ai;

import android.net.Uri;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.DeadlineStatus;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.util.AppExecutors;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

public class MockNoticeAnalyzer implements NoticeAnalyzer {
    private final AppExecutors appExecutors;

    public MockNoticeAnalyzer(AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
    }

    @Override
    public void analyzeNotice(String rawText, AppCallback<RecognitionResult> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> {
            try {
                RecognitionResult result = new RecognitionResult();
                result.setRawText(rawText);
                result.setTitle("完成数学练习册第3页");
                result.setSubject("数学");
                result.setDeadline(createDeadlineMillis(2026, 6, 16, 17, 0));
                result.setDeadlineStatus(DeadlineStatus.EXPLICIT);
                result.setReminderBeforeMinutes(60);
                result.setSourceType("文字输入通知");
                result.setEvidenceText("明天下午5点前完成数学练习册第3页，记得提前提醒。");
                result.setAiInference("DDL = 2026-06-16 17:00");
                result.setSubmitEntry("");
                result.setDeadlineTimeDefaulted(false);
                result.setSubmitEntryMissing(true);
                result.setClarificationQuestions(Arrays.asList("未识别到提交入口，是否稍后补充？"));
                result.setSuggestedSubtasks(Arrays.asList("完成第3页练习", "检查错题并标注"));
                result.setConfidenceJson("{\"title\":0.9,\"subject\":0.85,\"deadline\":0.8,\"submit_entry\":0.3}");
                result.setFieldSourcesJson("{\"title\":\"explicit_text\",\"subject\":\"ai_inferred\","
                        + "\"deadline\":\"explicit_text\",\"submit_entry\":\"missing\"}");
                result.setMaterials(Arrays.asList("练习册"));
                result.setUrgency("normal");
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(result)));
            } catch (Exception exception) {
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("通知识别失败", exception)
                ));
            }
        });
    }

    @Override
    public void analyzeNoticeImage(Uri imageUri, AppCallback<RecognitionResult> callback) {
        analyzeNotice("图片通知", callback);
    }

    @Override
    public void analyzeNoticeAudio(Uri audioUri, AppCallback<RecognitionResult> callback) {
        analyzeNotice("语音通知", callback);
    }

    private long createDeadlineMillis(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"), Locale.CHINA);
        calendar.set(Calendar.YEAR, year);
        calendar.set(Calendar.MONTH, month - 1);
        calendar.set(Calendar.DAY_OF_MONTH, day);
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }
}
