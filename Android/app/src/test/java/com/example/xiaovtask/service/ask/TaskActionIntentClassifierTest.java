package com.example.xiaovtask.service.ask;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TaskActionIntentClassifierTest {
    @Test
    public void readOnlyTaskAnalysisUsesStreamingChat() {
        assertFalse(TaskActionIntentClassifier.mightRequireFunctionCall("分析一下我今天的任务压力"));
        assertFalse(TaskActionIntentClassifier.mightRequireFunctionCall("我还有哪些任务？"));
        assertTrue(TaskActionIntentClassifier.needsTaskContext("分析一下我的任务"));
        assertFalse(TaskActionIntentClassifier.needsTaskContext("你好"));
    }

    @Test
    public void possibleMutationKeepsFunctionCallValidation() {
        assertTrue(TaskActionIntentClassifier.mightRequireFunctionCall("帮我安排今晚的学习计划"));
        assertTrue(TaskActionIntentClassifier.mightRequireFunctionCall("数学作业做完了"));
        assertTrue(TaskActionIntentClassifier.mightRequireFunctionCall("删除英语作业"));
    }
}
