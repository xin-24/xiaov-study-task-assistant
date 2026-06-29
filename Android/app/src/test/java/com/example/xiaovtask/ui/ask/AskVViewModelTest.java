package com.example.xiaovtask.ui.ask;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AskVViewModelTest {

    @Test
    public void greetingDoesNotTriggerTaskActionModel() {
        assertFalse(AskVViewModel.shouldParseTaskAction("你好，谢谢"));
    }

    @Test
    public void taskMutationTriggersTaskActionModel() {
        assertTrue(AskVViewModel.shouldParseTaskAction("数学作业做完了"));
        assertTrue(AskVViewModel.shouldParseTaskAction("帮我删除英语作业"));
    }

    @Test
    public void taskQueryDoesNotTriggerMutationParser() {
        assertFalse(AskVViewModel.shouldParseTaskAction("我今天还有哪些任务"));
    }
}
