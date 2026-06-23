package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.ProactivePrompt;

import java.util.List;

/** 可替换的应用内关怀提示能力；未来可由远程 AI 扩展语气，但不改变触发规则。 */
public interface ProactiveMessageGenerator {
    void generatePrompt(List<LearningActionCard> tasks, AppCallback<ProactivePrompt> callback);
}
