package com.example.xiaovtask.ui.ask;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.model.ChatMessage;

import java.util.ArrayList;
import java.util.List;

public class ChatMessageAdapter extends RecyclerView.Adapter<ChatMessageAdapter.ChatMessageViewHolder> {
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
        holder.messageText.setBackgroundResource(isUser
                ? R.drawable.bg_user_bubble
                : R.drawable.bg_assistant_bubble);
        holder.messageText.setText(resolveDisplayText(holder.itemView, message));

        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) holder.messageText.getLayoutParams();
        params.setMarginStart(isUser ? dp(holder.itemView, 56) : 0);
        params.setMarginEnd(isUser ? 0 : dp(holder.itemView, 24));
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

    private int dp(View view, int value) {
        float density = view.getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }

    static class ChatMessageViewHolder extends RecyclerView.ViewHolder {
        private final LinearLayout container;
        private final TextView messageText;

        ChatMessageViewHolder(@NonNull View itemView) {
            super(itemView);
            container = itemView.findViewById(R.id.chatMessageContainer);
            messageText = itemView.findViewById(R.id.chatMessageText);
        }
    }
}
