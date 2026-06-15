package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;

public interface AskVService {
    void ask(String question, AppCallback<String> callback);
}
