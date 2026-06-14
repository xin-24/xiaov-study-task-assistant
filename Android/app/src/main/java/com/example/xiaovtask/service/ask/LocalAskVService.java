package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.AssistantAnswer;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.DateTimeUtil;
import com.example.xiaovtask.util.LogUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class LocalAskVService implements AskVService {
    private final AppExecutors appExecutors;

    public LocalAskVService(AppExecutors appExecutors) {
        this.appExecutors = appExecutors;
    }

    @Override
    public void ask(String question, List<LearningActionCard> cards, AppCallback<AssistantAnswer> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.networkIO(() -> {
            try {
                List<LearningActionCard> cardList = cards == null ? new ArrayList<>() : cards;
                if (cardList.isEmpty()) {
                    appExecutors.mainThread(() -> callback.onResult(
                            AppResult.empty("还没有学习行动卡，先识别一条班群通知吧")
                    ));
                    return;
                }
                LearningActionCard earliestCard = Collections.min(
                        cardList,
                        Comparator.comparingLong(LearningActionCard::getDeadline)
                );
                String answer = buildAnswer(question, earliestCard);
                List<Long> relatedIds = Collections.singletonList(earliestCard.getId());
                AssistantAnswer assistantAnswer = new AssistantAnswer(answer, relatedIds, "OPEN_CARD");
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(assistantAnswer)));
            } catch (Exception exception) {
                LogUtil.e("Local AskV failed", exception);
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("小V追问失败", exception)
                ));
            }
        });
    }

    private String buildAnswer(String question, LearningActionCard card) {
        if (question != null && question.contains("材料")) {
            return "这张行动卡需要准备：" + joinMaterials(card.getMaterials()) + "。";
        }
        return "最早是" + card.getTitle() + "，"
                + DateTimeUtil.formatDeadline(card.getDeadline())
                + "。建议先完成子任务，再复核材料清单。";
    }

    private String joinMaterials(List<String> materials) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < materials.size(); i++) {
            if (i > 0) {
                builder.append("、");
            }
            builder.append(materials.get(i));
        }
        return builder.toString();
    }
}
