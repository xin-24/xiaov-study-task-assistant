package com.example.xiaovtask.ui.ask;

import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.constant.ChatMessageStatus;
import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.model.ChatMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatMessageAdapter extends RecyclerView.Adapter<ChatMessageAdapter.ChatMessageViewHolder> {
    private static final Pattern BOLD_MARKDOWN_PATTERN = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final long TYPEWRITER_INTERVAL_MS = 24L;
    private static final long NO_MESSAGE_ID = -1L;

    private final List<ChatMessage> messages = new ArrayList<>();
    private final OnRetryClickListener retryClickListener;
    private final OnStreamLineWrapListener streamLineWrapListener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable typewriterRunnable = this::displayNextCharacter;

    private long streamingAssistantMessageId = NO_MESSAGE_ID;
    private String streamTargetContent = "";
    private List<ChatMessage> finalMessagesAfterAnimation;
    private boolean typewriterFrameScheduled;

    public interface OnRetryClickListener {
        void onRetry(long assistantMessageId);
    }

    public interface OnStreamLineWrapListener {
        void onLineWrapped();
    }

    public ChatMessageAdapter(
            OnRetryClickListener retryClickListener,
            OnStreamLineWrapListener streamLineWrapListener
    ) {
        this.retryClickListener = retryClickListener;
        this.streamLineWrapListener = streamLineWrapListener;
    }

    public void submitMessages(List<ChatMessage> newMessages) {
        stopTypewriter();
        messages.clear();
        if (newMessages != null) {
            messages.addAll(copyMessages(newMessages));
        }
        notifyDataSetChanged();
    }

    /**
     * 接收网络流式快照。只为最后一条 pending 的小V消息设置新的目标文本，
     * 避免每个 SSE 分片都刷新整个 RecyclerView。
     */
    public void submitStreamingMessages(List<ChatMessage> streamingMessages) {
        int incomingIndex = findPendingAssistantIndex(streamingMessages);
        if (incomingIndex < 0) {
            submitMessages(streamingMessages);
            return;
        }

        ChatMessage incomingMessage = streamingMessages.get(incomingIndex);
        if (incomingMessage.getId() != streamingAssistantMessageId) {
            startNewStream(streamingMessages, incomingIndex);
        } else {
            streamTargetContent = safeContent(incomingMessage.getContent());
            scheduleNextCharacter();
        }
    }

    /**
     * 网络已完成时不立即跳到完整回答；先让已接收的内容播放完，再一次性切换为成功状态。
     */
    public void submitCompletedMessages(List<ChatMessage> completedMessages) {
        int incomingIndex = findMessageIndex(completedMessages, streamingAssistantMessageId);
        if (incomingIndex < 0) {
            submitMessages(completedMessages);
            return;
        }

        ChatMessage completedMessage = completedMessages.get(incomingIndex);
        streamTargetContent = safeContent(completedMessage.getContent());
        finalMessagesAfterAnimation = copyMessages(completedMessages);
        scheduleNextCharacter();
    }

    public void release() {
        stopTypewriter();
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
        bindRetryAction(holder, message, isUser);
        notifyWhenAssistantWraps(holder, message);
        updateBubbleLayout(holder, isUser);
    }

    private void updateBubbleLayout(ChatMessageViewHolder holder, boolean isUser) {
        int screenWidth = holder.itemView.getResources().getDisplayMetrics().widthPixels;
        int responsiveMaxWidth = Math.round(screenWidth * 0.76f);
        int absoluteMaxWidth = holder.itemView.getResources()
                .getDimensionPixelSize(R.dimen.chat_bubble_max_width);
        holder.messageText.setMaxWidth(Math.min(responsiveMaxWidth, absoluteMaxWidth));

        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) holder.messageContentContainer.getLayoutParams();
        params.setMarginStart(isUser
                ? holder.itemView.getResources().getDimensionPixelSize(R.dimen.spacing_48)
                : 0);
        params.setMarginEnd(isUser
                ? 0
                : holder.itemView.getResources().getDimensionPixelSize(R.dimen.spacing_12));
        holder.messageContentContainer.setLayoutParams(params);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    private String resolveDisplayText(View view, ChatMessage message) {
        String content = message.getContent();
        if (ChatRole.ASSISTANT.equals(message.getRole())
                && ChatMessageStatus.FAILED.equals(message.getStatus())) {
            return resolveFailureText(view, message.getErrorMessage());
        }
        if (ChatRole.ASSISTANT.equals(message.getRole())
                && (content == null || content.trim().isEmpty())) {
            return view.getContext().getString(R.string.ask_thinking);
        }
        return content == null ? "" : content;
    }

    private String resolveFailureText(View view, String errorCode) {
        if (AppConstants.ERROR_AI_ANALYSIS_TIMEOUT.equals(errorCode)) {
            return view.getContext().getString(R.string.ask_analysis_timeout);
        }
        if (AppConstants.ERROR_AI_RATE_LIMITED.equals(errorCode)) {
            return view.getContext().getString(R.string.ask_rate_limited);
        }
        if (AppConstants.ERROR_AI_BUSY.equals(errorCode)) {
            return view.getContext().getString(R.string.ask_model_busy);
        }
        if (AppConstants.ERROR_AI_OPERATION_CONFLICT.equals(errorCode)) {
            return view.getContext().getString(R.string.ask_operation_conflict);
        }
        if (AppConstants.ERROR_AI_NETWORK_UNAVAILABLE.equals(errorCode)) {
            return view.getContext().getString(R.string.ask_network_unavailable);
        }
        if (AppConstants.ERROR_AI_REQUEST_FAILED.equals(errorCode)) {
            return view.getContext().getString(R.string.ask_request_failed);
        }
        return view.getContext().getString(R.string.ask_message_failed);
    }

    private void bindRetryAction(ChatMessageViewHolder holder, ChatMessage message, boolean isUser) {
        boolean canRetry = !isUser
                && ChatMessageStatus.FAILED.equals(message.getStatus())
                && retryClickListener != null;
        holder.retryButton.setVisibility(canRetry ? View.VISIBLE : View.GONE);
        holder.retryButton.setOnClickListener(canRetry
                ? view -> retryClickListener.onRetry(message.getId())
                : null);
    }

    /** 文本布局完成后，仅在新增可见行时请求列表滚动，避免逐字滚动造成卡顿。 */
    private void notifyWhenAssistantWraps(ChatMessageViewHolder holder, ChatMessage message) {
        if (!ChatRole.ASSISTANT.equals(message.getRole()) || streamLineWrapListener == null) {
            return;
        }
        if (holder.boundMessageId != message.getId()) {
            holder.boundMessageId = message.getId();
            holder.lastMeasuredLineCount = 0;
        }
        long boundMessageId = message.getId();
        holder.messageText.post(() -> {
            if (holder.boundMessageId != boundMessageId) {
                return;
            }
            int lineCount = holder.messageText.getLineCount();
            if (lineCount > holder.lastMeasuredLineCount && lineCount > 1) {
                streamLineWrapListener.onLineWrapped();
            }
            holder.lastMeasuredLineCount = lineCount;
        });
    }

    private void startNewStream(List<ChatMessage> streamingMessages, int incomingIndex) {
        stopTypewriter();
        messages.clear();
        messages.addAll(copyMessages(streamingMessages));
        ChatMessage displayMessage = messages.get(incomingIndex);
        displayMessage.setContent("");
        streamingAssistantMessageId = displayMessage.getId();
        streamTargetContent = safeContent(streamingMessages.get(incomingIndex).getContent());
        notifyDataSetChanged();
        scheduleNextCharacter();
    }

    private void scheduleNextCharacter() {
        if (hasMoreCharactersToDisplay()) {
            if (!typewriterFrameScheduled) {
                typewriterFrameScheduled = true;
                mainHandler.postDelayed(typewriterRunnable, TYPEWRITER_INTERVAL_MS);
            }
            return;
        }
        applyCompletedMessagesIfReady();
    }

    private void displayNextCharacter() {
        typewriterFrameScheduled = false;
        int messageIndex = findMessageIndex(messages, streamingAssistantMessageId);
        if (messageIndex < 0) {
            stopTypewriter();
            return;
        }
        ChatMessage displayMessage = messages.get(messageIndex);
        String displayedContent = safeContent(displayMessage.getContent());
        if (!streamTargetContent.startsWith(displayedContent)) {
            displayMessage.setContent("");
            displayedContent = "";
        }
        if (displayedContent.length() < streamTargetContent.length()) {
            int nextEnd = streamTargetContent.offsetByCodePoints(
                    displayedContent.length(),
                    1
            );
            displayMessage.setContent(streamTargetContent.substring(0, nextEnd));
            notifyItemChanged(messageIndex);
        }
        scheduleNextCharacter();
    }

    private boolean hasMoreCharactersToDisplay() {
        int messageIndex = findMessageIndex(messages, streamingAssistantMessageId);
        if (messageIndex < 0) {
            return false;
        }
        String displayedContent = safeContent(messages.get(messageIndex).getContent());
        return !streamTargetContent.startsWith(displayedContent)
                || displayedContent.length() < streamTargetContent.length();
    }

    private void applyCompletedMessagesIfReady() {
        if (finalMessagesAfterAnimation == null) {
            return;
        }
        messages.clear();
        messages.addAll(finalMessagesAfterAnimation);
        finalMessagesAfterAnimation = null;
        streamingAssistantMessageId = NO_MESSAGE_ID;
        streamTargetContent = "";
        notifyDataSetChanged();
    }

    private void stopTypewriter() {
        mainHandler.removeCallbacks(typewriterRunnable);
        typewriterFrameScheduled = false;
        streamingAssistantMessageId = NO_MESSAGE_ID;
        streamTargetContent = "";
        finalMessagesAfterAnimation = null;
    }

    private int findPendingAssistantIndex(List<ChatMessage> sourceMessages) {
        if (sourceMessages == null) {
            return -1;
        }
        for (int index = sourceMessages.size() - 1; index >= 0; index--) {
            ChatMessage message = sourceMessages.get(index);
            if (ChatRole.ASSISTANT.equals(message.getRole())
                    && ChatMessageStatus.PENDING.equals(message.getStatus())) {
                return index;
            }
        }
        return -1;
    }

    private int findMessageIndex(List<ChatMessage> sourceMessages, long messageId) {
        if (sourceMessages == null || messageId == NO_MESSAGE_ID) {
            return -1;
        }
        for (int index = sourceMessages.size() - 1; index >= 0; index--) {
            if (sourceMessages.get(index).getId() == messageId) {
                return index;
            }
        }
        return -1;
    }

    private List<ChatMessage> copyMessages(List<ChatMessage> sourceMessages) {
        List<ChatMessage> copies = new ArrayList<>();
        if (sourceMessages == null) {
            return copies;
        }
        for (ChatMessage message : sourceMessages) {
            copies.add(new ChatMessage(
                    message.getId(),
                    message.getRole(),
                    message.getContent(),
                    message.getStatus(),
                    message.getRequestId(),
                    message.getErrorMessage(),
                    message.getCreatedAt(),
                    message.getUpdatedAt()
            ));
        }
        return copies;
    }

    private String safeContent(String content) {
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

    static class ChatMessageViewHolder extends RecyclerView.ViewHolder {
        private final LinearLayout container;
        private final ImageView assistantAvatarImage;
        private final LinearLayout messageContentContainer;
        private final TextView messageText;
        private final TextView userAvatarText;
        private final Button retryButton;
        private long boundMessageId = NO_MESSAGE_ID;
        private int lastMeasuredLineCount;

        ChatMessageViewHolder(@NonNull View itemView) {
            super(itemView);
            container = itemView.findViewById(R.id.chatMessageContainer);
            assistantAvatarImage = itemView.findViewById(R.id.assistantAvatarImage);
            messageContentContainer = itemView.findViewById(R.id.chatMessageContentContainer);
            messageText = itemView.findViewById(R.id.chatMessageText);
            userAvatarText = itemView.findViewById(R.id.userAvatarText);
            retryButton = itemView.findViewById(R.id.chatRetryButton);
        }
    }
}
