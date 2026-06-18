package com.example.xiaovtask.ui.ask;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.model.ChatMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatMessageAdapter extends RecyclerView.Adapter<ChatMessageAdapter.ChatMessageViewHolder> {
    private static final Pattern BOLD_MARKDOWN_PATTERN = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private final List<ChatMessage> messages = new ArrayList<>();

    public void submitMessages(List<ChatMessage> newMessages) {
        messages.clear();
        if (newMessages != null) {
            messages.addAll(newMessages);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChatMessageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat_message, parent, false);
        return new ChatMessageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatMessageViewHolder holder, int position) {
        ChatMessage message = messages.get(position);
        boolean isUser = ChatRole.USER.equals(message.getRole());
        holder.container.setGravity(isUser ? Gravity.END : Gravity.START);
        holder.assistantAvatarImage.setVisibility(isUser ? View.GONE : View.VISIBLE);
        holder.userAvatarText.setVisibility(isUser ? View.VISIBLE : View.GONE);
        holder.messageText.setBackgroundResource(isUser
                ? R.drawable.bg_user_bubble
                : R.drawable.bg_assistant_bubble);
        holder.messageText.setText(formatDisplayText(resolveDisplayText(holder.itemView, message)));

        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) holder.messageText.getLayoutParams();
        params.setMarginStart(isUser ? dp(holder.itemView, 48) : 0);
        params.setMarginEnd(isUser ? 0 : dp(holder.itemView, 12));
        holder.messageText.setLayoutParams(params);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    private String resolveDisplayText(View view, ChatMessage message) {
        String content = message.getContent();
        if (ChatRole.ASSISTANT.equals(message.getRole())
                && (content == null || content.trim().isEmpty())) {
            return view.getContext().getString(R.string.ask_thinking);
        }
        return content == null ? "" : content;
    }

    private CharSequence formatDisplayText(String content) {
        String normalized = normalizeMarkdownLines(content == null ? "" : content);
        SpannableStringBuilder builder = new SpannableStringBuilder();
        Matcher matcher = BOLD_MARKDOWN_PATTERN.matcher(normalized);
        int cursor = 0;
        while (matcher.find()) {
            builder.append(normalized, cursor, matcher.start());
            int boldStart = builder.length();
            builder.append(matcher.group(1));
            builder.setSpan(
                    new StyleSpan(Typeface.BOLD),
                    boldStart,
                    builder.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
            cursor = matcher.end();
        }
        builder.append(normalized, cursor, normalized.length());
        return builder.toString().contains("**")
                ? builder.toString().replace("**", "")
                : builder;
    }

    private String normalizeMarkdownLines(String content) {
        return content
                .replaceAll("(?m)^#{1,6}\\s*", "")
                .replaceAll("(?m)^\\s*[-*]\\s+", "• ")
                .replace("✔", "✓");
    }

    private int dp(View view, int value) {
        float density = view.getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }

    static class ChatMessageViewHolder extends RecyclerView.ViewHolder {
        private final LinearLayout container;
        private final ImageView assistantAvatarImage;
        private final TextView messageText;
        private final TextView userAvatarText;

        ChatMessageViewHolder(@NonNull View itemView) {
            super(itemView);
            container = itemView.findViewById(R.id.chatMessageContainer);
            assistantAvatarImage = itemView.findViewById(R.id.assistantAvatarImage);
            messageText = itemView.findViewById(R.id.chatMessageText);
            userAvatarText = itemView.findViewById(R.id.userAvatarText);
        }
    }
}
