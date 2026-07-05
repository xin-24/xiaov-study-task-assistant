package com.example.xiaovtask.service.ask;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.model.ChatMessage;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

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
        assertTrue(TaskActionIntentClassifier.mightRequireFunctionCall("结束数学练习册任务"));
        assertTrue(TaskActionIntentClassifier.mightRequireFunctionCall("修改数学练习册截止时间"));
        assertTrue(TaskActionIntentClassifier.mightRequireFunctionCall("明天下午一点有数学考试请记录"));
    }

    @Test
    public void shortAnswerContinuesPreviousActionClarification() {
        ChatMessage request = new ChatMessage(
                1L, ChatRole.USER, "帮我安排高数作业，7月6日19点开始", 1L, 1L
        );
        ChatMessage clarification = new ChatMessage(
                2L, ChatRole.ASSISTANT, "请告诉我高数作业的截止时间。", 2L, 2L
        );

        assertTrue(TaskActionIntentClassifier.shouldUseActionFlow(
                "7月7日晚上七点截止", Arrays.asList(request, clarification)
        ));
        assertFalse(TaskActionIntentClassifier.shouldUseActionFlow(
                "七点", Collections.singletonList(new ChatMessage(
                        3L, ChatRole.ASSISTANT, "现在是几点？", 3L, 3L
                ))
        ));
    }

    @Test
    public void confirmationContinuesRecordTaskFlow() {
        ChatMessage request = new ChatMessage(
                1L, ChatRole.USER, "明天下午一点有数学考试请记录", 1L, 1L
        );
        ChatMessage clarification = new ChatMessage(
                2L, ChatRole.ASSISTANT, "请确认是否创建这个学习任务？", 2L, 2L
        );

        assertTrue(TaskActionIntentClassifier.shouldUseActionFlow(
                "是的", Arrays.asList(request, clarification)
        ));
    }
}
