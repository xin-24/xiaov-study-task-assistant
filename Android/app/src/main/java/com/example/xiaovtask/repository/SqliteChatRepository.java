package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.data.local.ChatMessageDao;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.TaskDao;
import com.example.xiaovtask.data.local.UserProfileDao;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.UserProfile;
import com.example.xiaovtask.service.ask.AskVService;
import com.example.xiaovtask.util.AppExecutors;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class SqliteChatRepository implements ChatRepository {
    private static final int CONTEXT_MESSAGE_LIMIT = 20;
    private static final int TASK_CONTEXT_LIMIT = 20;

    private final DBHelper dbHelper;
    private final ChatMessageDao chatMessageDao;
    private final TaskDao taskDao;
    private final UserProfileDao userProfileDao;
    private final AskVService askVService;
    private final AppExecutors appExecutors;

    public SqliteChatRepository(
            DBHelper dbHelper,
            ChatMessageDao chatMessageDao,
            TaskDao taskDao,
            UserProfileDao userProfileDao,
            AskVService askVService,
            AppExecutors appExecutors
    ) {
        this.dbHelper = dbHelper;
        this.chatMessageDao = chatMessageDao;
        this.taskDao = taskDao;
        this.userProfileDao = userProfileDao;
        this.askVService = askVService;
        this.appExecutors = appExecutors;
    }

    @Override
    public void getMessages(AppCallback<List<ChatMessage>> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getReadableDatabase();
                List<ChatMessage> messages = chatMessageDao.queryAllMessages(db);
                if (messages.isEmpty()) {
                    appExecutors.mainThread(() -> callback.onResult(AppResult.empty("还没有对话记录")));
                    return;
                }
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(messages)));
            } catch (Exception exception) {
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("读取小V对话失败", exception)
                ));
            }
        });
    }

    @Override
    public void ask(String question, AppCallback<List<ChatMessage>> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> prepareQuestion(question, callback));
    }

    @Override
    public void clearMessages(AppCallback<List<ChatMessage>> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getWritableDatabase();
                chatMessageDao.deleteAllMessages(db);
                appExecutors.mainThread(() -> callback.onResult(AppResult.empty("对话已清空")));
            } catch (Exception exception) {
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("清空小V对话失败", exception)
                ));
            }
        });
    }

    private void prepareQuestion(String question, AppCallback<List<ChatMessage>> callback) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        long assistantMessageId;
        List<ChatMessage> contextMessages;
        List<ChatMessage> displayMessages;
        ChatMessage taskContextMessage;
        ChatMessage userProfileContextMessage;
        try {
            long now = System.currentTimeMillis();
            db = dbHelper.getWritableDatabase();
            contextMessages = chatMessageDao.queryRecentMessages(db, CONTEXT_MESSAGE_LIMIT);
            taskContextMessage = buildTaskContextMessage(taskDao.queryAllCards(db), now);
            userProfileContextMessage = buildUserProfileContextMessage(userProfileDao.queryProfile(db), now);
            db.beginTransaction();
            transactionStarted = true;

            ChatMessage userMessage = new ChatMessage(0L, ChatRole.USER, question, now, now);
            long userMessageId = chatMessageDao.insertMessage(db, userMessage);
            userMessage.setId(userMessageId);

            ChatMessage assistantMessage = new ChatMessage(0L, ChatRole.ASSISTANT, "", now + 1, now + 1);
            assistantMessageId = chatMessageDao.insertMessage(db, assistantMessage);
            assistantMessage.setId(assistantMessageId);

            db.setTransactionSuccessful();

            contextMessages = shouldUseOnlyTaskSnapshot(question)
                    ? new ArrayList<>()
                    : filterContextMessages(contextMessages);
            if (userProfileContextMessage != null) {
                contextMessages.add(userProfileContextMessage);
            }
            contextMessages.add(taskContextMessage);
            contextMessages.add(userMessage);
            displayMessages = chatMessageDao.queryAllMessages(db);
        } catch (Exception exception) {
            appExecutors.mainThread(() -> callback.onResult(
                    AppResult.error("保存提问失败", exception)
            ));
            return;
        } finally {
            if (db != null && transactionStarted) {
                try {
                    db.endTransaction();
                } catch (Exception ignored) {
                    // Preserve the original transaction result.
                }
            }
        }

        List<ChatMessage> mutableDisplayMessages = copyMessages(displayMessages);
        appExecutors.mainThread(() -> callback.onResult(AppResult.streaming(mutableDisplayMessages)));
        askVService.ask(contextMessages, result -> handleAskResult(
                assistantMessageId,
                mutableDisplayMessages,
                result,
                callback
        ));
    }

    private void handleAskResult(
            long assistantMessageId,
            List<ChatMessage> displayMessages,
            AppResult<String> result,
            AppCallback<List<ChatMessage>> callback
    ) {
        if (result.getStatus() == AppResult.Status.STREAMING) {
            updateAssistantInMemory(displayMessages, assistantMessageId, result.getData());
            appExecutors.mainThread(() -> callback.onResult(AppResult.streaming(copyMessages(displayMessages))));
            return;
        }
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            persistAssistantAndNotify(
                    assistantMessageId,
                    displayMessages,
                    result.getData(),
                    callback
            );
            return;
        }
        String errorMessage = result.getMessage() == null ? "小V暂时无法回答" : result.getMessage();
        persistAssistantAndNotify(assistantMessageId, displayMessages, errorMessage, callback);
    }

    private void persistAssistantAndNotify(
            long assistantMessageId,
            List<ChatMessage> displayMessages,
            String answer,
            AppCallback<List<ChatMessage>> callback
    ) {
        updateAssistantInMemory(displayMessages, assistantMessageId, answer);
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getWritableDatabase();
                chatMessageDao.updateMessageContent(
                        db,
                        assistantMessageId,
                        answer == null ? "" : answer,
                        System.currentTimeMillis()
                );
                List<ChatMessage> messages = chatMessageDao.queryAllMessages(db);
                appExecutors.mainThread(() -> callback.onResult(AppResult.success(messages)));
            } catch (Exception exception) {
                appExecutors.mainThread(() -> callback.onResult(
                        AppResult.error("保存小V回答失败", exception)
                ));
            }
        });
    }

    private void updateAssistantInMemory(
            List<ChatMessage> messages,
            long assistantMessageId,
            String content
    ) {
        for (ChatMessage message : messages) {
            if (message.getId() == assistantMessageId) {
                message.setContent(content == null ? "" : content);
                message.setUpdatedAt(System.currentTimeMillis());
                return;
            }
        }
    }

    private List<ChatMessage> filterContextMessages(List<ChatMessage> messages) {
        List<ChatMessage> filtered = new ArrayList<>();
        for (ChatMessage message : messages) {
            if (isUsableContextMessage(message)) {
                filtered.add(message);
            }
        }
        return filtered;
    }

    private boolean isUsableContextMessage(ChatMessage message) {
        if (message.getContent() == null || message.getContent().trim().isEmpty()) {
            return false;
        }
        String content = message.getContent();
        return !content.contains("无法连接小V后端")
                && !content.contains("小V暂时没有生成回答")
                && !content.contains("小V后端请求失败");
    }

    private boolean shouldUseOnlyTaskSnapshot(String question) {
        if (question == null) {
            return false;
        }
        String text = question.trim();
        if (text.isEmpty()) {
            return false;
        }
        boolean asksTaskState = text.contains("任务")
                || text.contains("待办")
                || text.contains("未完成")
                || text.contains("已完成")
                || text.contains("ddl")
                || text.contains("DDL")
                || text.contains("截止")
                || text.contains("作业")
                || text.contains("考试");
        boolean asksCurrentScope = text.contains("还有")
                || text.contains("现在")
                || text.contains("当前")
                || text.contains("今天")
                || text.contains("明天")
                || text.contains("剩")
                || text.contains("列表")
                || text.contains("安排")
                || text.contains("规划");
        return asksTaskState && asksCurrentScope;
    }

    private ChatMessage buildTaskContextMessage(List<LearningActionCard> cards, long now) {
        StringBuilder builder = new StringBuilder();
        builder.append("下面是用户当前保存在客户端本地的最新学习任务快照，是唯一可信的当前任务来源。");
        builder.append("历史聊天里提到但没有出现在此快照中的任务，均视为已经删除或过期，不能再当作当前任务重复提及。");
        builder.append("如果用户询问任务状态，不要说无法访问任务列表，直接基于这个最新快照回答。");
        builder.append("\n当前时间：").append(formatDateTime(now));
        if (cards == null || cards.isEmpty()) {
            builder.append("\n当前任务列表为空。请明确告诉用户当前没有已保存的任务，不要引用历史聊天中出现过的旧任务。");
            return new ChatMessage(0L, ChatRole.SYSTEM, builder.toString(), now, now);
        }

        int count = 0;
        for (LearningActionCard card : cards) {
            if (count >= TASK_CONTEXT_LIMIT) {
                builder.append("\n还有更多任务未列出，请提醒用户到任务页查看完整列表。");
                break;
            }
            builder.append("\n")
                    .append(count + 1)
                    .append(". 标题：")
                    .append(emptyToFallback(card.getTitle(), "未命名任务"))
                    .append("；科目：")
                    .append(emptyToFallback(card.getCourse(), "未分类"))
                    .append("；状态：")
                    .append(toDisplayStatus(card.getStatus()))
                    .append("；截止：")
                    .append(formatDateTime(card.getDeadline()));
            count++;
        }
        return new ChatMessage(0L, ChatRole.SYSTEM, builder.toString(), now, now);
    }

    private ChatMessage buildUserProfileContextMessage(UserProfile profile, long now) {
        if (profile == null || !hasUsableProfile(profile)) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        builder.append("下面是用户在“我的”页面填写的个人信息，请作为回答小V问题时的个性化背景。");
        builder.append("这些信息只用于调整学习建议、任务规划语气和优先级，不要无故复述隐私信息。");
        appendProfileLine(builder, "姓名", profile.getName());
        appendProfileLine(builder, "专业", profile.getMajor());
        appendProfileLine(builder, "年级", profile.getGrade());
        appendProfileLine(builder, "任务偏好", toPreferenceLabel(profile.getTaskPreference()));
        appendProfileLine(builder, "备注", profile.getNotes());
        return new ChatMessage(0L, ChatRole.SYSTEM, builder.toString(), now, now);
    }

    private boolean hasUsableProfile(UserProfile profile) {
        return hasText(profile.getName())
                || hasText(profile.getMajor())
                || hasText(profile.getGrade())
                || hasText(profile.getTaskPreference())
                || hasText(profile.getNotes());
    }

    private void appendProfileLine(StringBuilder builder, String label, String value) {
        if (!hasText(value)) {
            return;
        }
        builder.append("\n").append(label).append("：").append(value.trim());
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String toPreferenceLabel(String preference) {
        if (UserProfile.PREF_GENERAL.equals(preference)) {
            return "以一般学习任务为主";
        }
        if (UserProfile.PREF_COMPETITION.equals(preference)) {
            return "以比赛/竞赛任务为主";
        }
        if (UserProfile.PREF_MIXED.equals(preference)) {
            return "学习与比赛兼顾";
        }
        return preference;
    }

    private String formatDateTime(long timeMillis) {
        if (timeMillis <= 0) {
            return "未设置";
        }
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        formatter.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        return formatter.format(new Date(timeMillis));
    }

    private String toDisplayStatus(String status) {
        if (TaskStatus.TODO.equals(status)) {
            return "待办";
        }
        if (TaskStatus.DOING.equals(status)) {
            return "进行中";
        }
        if (TaskStatus.DONE.equals(status)) {
            return "已完成";
        }
        if (TaskStatus.ENDED.equals(status)) {
            return "已结束";
        }
        if (TaskStatus.CANCELED.equals(status)) {
            return "已取消";
        }
        return emptyToFallback(status, "未知");
    }

    private String emptyToFallback(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private List<ChatMessage> copyMessages(List<ChatMessage> messages) {
        List<ChatMessage> copies = new ArrayList<>();
        for (ChatMessage message : messages) {
            copies.add(new ChatMessage(
                    message.getId(),
                    message.getRole(),
                    message.getContent(),
                    message.getCreatedAt(),
                    message.getUpdatedAt()
            ));
        }
        return copies;
    }
}
