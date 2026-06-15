package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.util.AppExecutors;

public class LocalAskVService implements AskVService {
    private final AppExecutors appExecutors;

    public LocalAskVService(AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
    }

    @Override
    public void ask(String question, AppCallback<String> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> {
            String answer = buildAnswer(question);
            appExecutors.mainThread(() -> callback.onResult(AppResult.success(answer)));
        });
    }

    private String buildAnswer(String question) {
        if (question != null && question.contains("今天")) {
            return "你今天可以先处理截止时间最近的学习任务，完成后再检查材料是否齐全。";
        }
        if (question != null && question.contains("提醒")) {
            return "已保存的学习行动卡会按确认页里的提前提醒时间注册系统提醒。";
        }
        return "我可以帮你整理学习任务、查看截止时间，并把通知变成可执行的学习行动卡。";
    }
}
