package com.wanshang.zhixue.data;

public class Conversation {
    public long id;
    public String title;
    public long createdAt;
    public long updatedAt;
    public boolean isFavorite;
    public boolean isWrongBook;

    public Conversation(long id, String title, long createdAt, long updatedAt,
                        boolean isFavorite, boolean isWrongBook) {
        this.id = id;
        this.title = title;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.isFavorite = isFavorite;
        this.isWrongBook = isWrongBook;
    }
}
