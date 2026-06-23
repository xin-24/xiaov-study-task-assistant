package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.ProactivePrompt;

/** 应用内小V关怀提示的异步数据入口。 */
public interface ProactivePromptRepository {
    void getProactivePrompt(AppCallback<ProactivePrompt> callback);
}
