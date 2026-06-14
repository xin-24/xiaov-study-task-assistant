package com.example.xiaovtask.ui.main;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.ConfidenceScore;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.util.ConfidenceUtil;
import com.example.xiaovtask.util.DateTimeUtil;

import java.util.List;

public class MainActivity extends Activity {
    private TextView resultText;
    private Button runSampleButton;
    private Button saveCardButton;
    private MainViewModel viewModel;
    private RecognitionResult pendingRecognitionResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        viewModel = new MainViewModel(
                ServiceLocator.provideOcrService(),
                ServiceLocator.provideNoticeAnalyzer(),
                ServiceLocator.provideTaskRepository()
        );
        resultText = findViewById(R.id.resultText);
        runSampleButton = findViewById(R.id.runSampleButton);
        saveCardButton = findViewById(R.id.saveCardButton);
        runSampleButton.setOnClickListener(this::runSampleRecognition);
        saveCardButton.setOnClickListener(this::savePendingRecognition);
    }

    private void runSampleRecognition(View view) {
        pendingRecognitionResult = null;
        saveCardButton.setEnabled(false);
        viewModel.runSampleRecognition(result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                resultText.setText(R.string.sample_recognition_loading);
                runSampleButton.setEnabled(false);
                return;
            }
            runSampleButton.setEnabled(true);
            if (result.getStatus() == AppResult.Status.ERROR) {
                resultText.setText(R.string.sample_recognition_error);
                return;
            }
            if (result.getStatus() == AppResult.Status.EMPTY) {
                resultText.setText(result.getMessage());
                return;
            }
            pendingRecognitionResult = result.getData();
            saveCardButton.setEnabled(true);
            resultText.setText(formatRecognitionResult(pendingRecognitionResult));
        });
    }

    private void savePendingRecognition(View view) {
        if (pendingRecognitionResult == null) {
            resultText.setText(R.string.sample_recognition_empty);
            return;
        }
        viewModel.saveRecognitionResult(pendingRecognitionResult, result -> {
            if (result.getStatus() == AppResult.Status.LOADING) {
                resultText.setText(R.string.sample_save_loading);
                saveCardButton.setEnabled(false);
                return;
            }
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                resultText.setText(formatSaveResult(result.getData()));
                pendingRecognitionResult = null;
                return;
            }
            if (result.getStatus() == AppResult.Status.EMPTY) {
                resultText.setText(result.getMessage());
                saveCardButton.setEnabled(true);
                return;
            }
            resultText.setText(R.string.sample_save_error);
            saveCardButton.setEnabled(true);
        });
    }

    private String formatRecognitionResult(RecognitionResult result) {
        StringBuilder builder = new StringBuilder();
        builder.append("来源证据：").append(result.getEvidenceId()).append('\n');
        builder.append("课程/事项：").append(result.getCourse()).append('\n');
        builder.append("任务：").append(result.getTask()).append('\n');
        builder.append("DDL：").append(DateTimeUtil.formatDeadline(result.getDeadline())).append('\n');
        builder.append("材料：").append(joinStrings(result.getMaterials())).append('\n');
        builder.append("提交入口：").append(result.getEntry()).append('\n');
        builder.append("子任务：").append(joinStrings(result.getSuggestedSubtasks())).append('\n');
        appendConfidence(builder, result.getConfidenceScore());
        builder.append('\n').append("原始通知：").append(result.getSourceText());
        return builder.toString();
    }

    private String formatSaveResult(SaveCardResult result) {
        StringBuilder builder = new StringBuilder();
        builder.append("行动卡已保存").append('\n');
        builder.append("cardId：").append(result.getCardId()).append('\n');
        builder.append("提醒状态：").append(result.isReminderScheduled() ? "已设置" : "未设置").append('\n');
        if (result.getMessage() != null) {
            builder.append("说明：").append(result.getMessage());
        }
        return builder.toString();
    }

    private void appendConfidence(StringBuilder builder, ConfidenceScore score) {
        if (score == null) {
            return;
        }
        builder.append("置信度：")
                .append("课程 ").append(score.getCourse()).append(' ')
                .append(ConfidenceUtil.toLevel(score.getCourse())).append("，")
                .append("任务 ").append(score.getTask()).append(' ')
                .append(ConfidenceUtil.toLevel(score.getTask())).append("，")
                .append("DDL ").append(score.getDeadline()).append(' ')
                .append(ConfidenceUtil.toLevel(score.getDeadline())).append('\n');
    }

    private String joinStrings(List<String> values) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                builder.append("、");
            }
            builder.append(values.get(i));
        }
        return builder.toString();
    }
}
