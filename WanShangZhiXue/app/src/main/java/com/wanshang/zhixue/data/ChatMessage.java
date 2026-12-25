package com.wanshang.zhixue.data;

public class ChatMessage {
    public static final String ROLE_USER = "user";
    public static final String ROLE_ASSISTANT = "assistant";

    public long id;
    public long conversationId;
    public String role;
    public String content;
    public String reasoningContent;
    public String imagePath;
    public long createdAt;
    public boolean isStreaming;

    public ChatMessage(long id, long conversationId, String role, String content,
                       String reasoningContent, String imagePath, long createdAt) {
        this.id = id;
        this.conversationId = conversationId;
        this.role = role;
        this.content = content != null ? content : "";
        this.reasoningContent = reasoningContent != null ? reasoningContent : "";
        this.imagePath = imagePath;
        this.createdAt = createdAt;
        this.isStreaming = false;
    }
}
