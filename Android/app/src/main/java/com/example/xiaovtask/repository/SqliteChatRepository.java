package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.data.local.ChatMessageDao;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.model.ChatMessage;
import com.example.xiaovtask.service.ask.AskVService;
import com.example.xiaovtask.util.AppExecutors;

import java.util.ArrayList;
import java.util.List;

public class SqliteChatRepository implements ChatRepository {
    private static final int CONTEXT_MESSAGE_LIMIT = 20;

    private final DBHelper dbHelper;
    private final ChatMessageDao chatMessageDao;
    private final AskVService askVService;
    private final AppExecutors appExecutors;

    public SqliteChatRepository(
            DBHelper dbHelper,
            ChatMessageDao chatMessageDao,
            AskVService askVService,
            AppExecutors appExecutors
    ) {
        this.dbHelper = dbHelper;
        this.chatMessageDao = chatMessageDao;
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

    private void prepareQuestion(String question, AppCallback<List<ChatMessage>> callback) {
        SQLiteDatabase db = null;
        boolean transactionStarted = false;
        long assistantMessageId;
        List<ChatMessage> contextMessages;
        List<ChatMessage> displayMessages;
        try {
            long now = System.currentTimeMillis();
            db = dbHelper.getWritableDatabase();
            contextMessages = chatMessageDao.queryRecentMessages(db, CONTEXT_MESSAGE_LIMIT);
            db.beginTransaction();
            transactionStarted = true;

            ChatMessage userMessage = new ChatMessage(0L, ChatRole.USER, question, now, now);
            long userMessageId = chatMessageDao.insertMessage(db, userMessage);
            userMessage.setId(userMessageId);

            ChatMessage assistantMessage = new ChatMessage(0L, ChatRole.ASSISTANT, "", now + 1, now + 1);
            assistantMessageId = chatMessageDao.insertMessage(db, assistantMessage);
            assistantMessage.setId(assistantMessageId);

            db.setTransactionSuccessful();

            contextMessages = filterContextMessages(contextMessages);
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
            if (message.getContent() != null && !message.getContent().trim().isEmpty()) {
                filtered.add(message);
            }
        }
        return filtered;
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
