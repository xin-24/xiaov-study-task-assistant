package com.example.xiaovtask.ui.ask;

import static org.junit.Assert.assertEquals;

import com.example.xiaovtask.model.TaskAction;

import org.junit.Test;

public class AskVViewModelTest {

    @Test
    public void taskActionCarriesStableIdentityAndIdempotencyKey() {
        TaskAction action = new TaskAction();
        action.setTargetTaskId(42L);
        action.setOperationId("operation-42");

        assertEquals(42L, action.getTargetTaskId());
        assertEquals("operation-42", action.getOperationId());
    }
}
