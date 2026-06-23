package com.example.xiaovtask.util;

import android.content.Context;

import com.example.xiaovtask.R;
import com.example.xiaovtask.model.ProactivePrompt;

/** 将结构化关怀提示映射为 UI 文案；不持有 Context。 */
public final class ProactivePromptTextFormatter {
    private ProactivePromptTextFormatter() {
    }

    public static String format(Context context, ProactivePrompt prompt) {
        if (ProactivePrompt.TYPE_DUE_SOON.equals(prompt.getType())) {
            return context.getString(
                    R.string.proactive_prompt_due_soon_format,
                    prompt.getRelatedTaskTitle()
            );
        }
        if (ProactivePrompt.TYPE_STALLED.equals(prompt.getType())) {
            return context.getString(
                    R.string.proactive_prompt_stalled_format,
                    prompt.getRelatedTaskTitle()
            );
        }
        if (ProactivePrompt.TYPE_HIGH_LOAD.equals(prompt.getType())) {
            return context.getString(
                    R.string.proactive_prompt_high_load_format,
                    prompt.getRelatedCount()
            );
        }
        if (ProactivePrompt.TYPE_COMPLETION.equals(prompt.getType())) {
            return context.getString(
                    R.string.proactive_prompt_completion_format,
                    prompt.getRelatedCount()
            );
        }
        return context.getString(R.string.proactive_prompt_general);
    }
}
