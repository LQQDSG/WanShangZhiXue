package com.wanshang.zhixue.data;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class ChatMessage {
    public static final String ROLE_USER = "user";
    public static final String ROLE_ASSISTANT = "assistant";

    public long id;
    public long conversationId;
    public String role;
    public String content;
    public String reasoningContent;
    /** Single path or newline-separated multiple image paths (backward-compatible with v1.0 DB). */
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

    public List<String> getExistingImagePaths() {
        List<String> list = new ArrayList<>();
        if (imagePath == null || imagePath.trim().isEmpty()) {
            return list;
        }
        String[] parts = imagePath.split("\n");
        for (String p : parts) {
            String trimmed = p.trim();
            if (!trimmed.isEmpty() && new File(trimmed).exists()) {
                list.add(trimmed);
            }
        }
        return list;
    }

    public static String joinImagePaths(List<String> paths) {
        if (paths == null || paths.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String p : paths) {
            if (p != null && !p.trim().isEmpty()) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(p.trim());
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }
}
