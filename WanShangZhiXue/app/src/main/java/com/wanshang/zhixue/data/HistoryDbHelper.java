package com.wanshang.zhixue.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class HistoryDbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "wanshang_zhixue.db";
    private static final int DB_VERSION = 1;

    private static final String T_CONV = "conversations";
    private static final String T_MSG = "messages";

    public HistoryDbHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_CONV + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL,"
                + "is_favorite INTEGER DEFAULT 0,"
                + "is_wrong_book INTEGER DEFAULT 0)");

        db.execSQL("CREATE TABLE " + T_MSG + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "conversation_id INTEGER NOT NULL,"
                + "role TEXT NOT NULL,"
                + "content TEXT NOT NULL,"
                + "reasoning_content TEXT DEFAULT '',"
                + "image_path TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "FOREIGN KEY(conversation_id) REFERENCES " + T_CONV + "(id) ON DELETE CASCADE)");

        db.execSQL("CREATE INDEX idx_msg_conv ON " + T_MSG + "(conversation_id)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + T_MSG);
        db.execSQL("DROP TABLE IF EXISTS " + T_CONV);
        onCreate(db);
    }

    public long createConversation(String title) {
        long now = System.currentTimeMillis();
        String safeTitle = (title == null || title.trim().isEmpty()) ? "新对话" : title.trim();
        if (safeTitle.length() > 40) {
            safeTitle = safeTitle.substring(0, 40) + "…";
        }
        ContentValues cv = new ContentValues();
        cv.put("title", safeTitle);
        cv.put("created_at", now);
        cv.put("updated_at", now);
        cv.put("is_favorite", 0);
        cv.put("is_wrong_book", 0);
        return getWritableDatabase().insert(T_CONV, null, cv);
    }

    public Conversation getConversation(long id) {
        Cursor c = getReadableDatabase().query(
                T_CONV, null, "id=?", new String[]{String.valueOf(id)},
                null, null, null);
        try {
            if (c.moveToFirst()) {
                return cursorToConv(c);
            }
            return null;
        } finally {
            c.close();
        }
    }

    public List<Conversation> listConversations(boolean onlyFav, boolean onlyWrong) {
        List<Conversation> list = new ArrayList<>();
        String selection = null;
        if (onlyFav) {
            selection = "is_favorite = 1";
        } else if (onlyWrong) {
            selection = "is_wrong_book = 1";
        }
        Cursor c = getReadableDatabase().query(
                T_CONV, null, selection, null, null, null, "updated_at DESC");
        try {
            while (c.moveToNext()) {
                list.add(cursorToConv(c));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public void setFavorite(long convId, boolean fav) {
        ContentValues cv = new ContentValues();
        cv.put("is_favorite", fav ? 1 : 0);
        getWritableDatabase().update(T_CONV, cv, "id=?", new String[]{String.valueOf(convId)});
    }

    public void setWrongBook(long convId, boolean wrong) {
        ContentValues cv = new ContentValues();
        cv.put("is_wrong_book", wrong ? 1 : 0);
        getWritableDatabase().update(T_CONV, cv, "id=?", new String[]{String.valueOf(convId)});
    }

    public long insertMessage(long convId, String role, String content,
                              String reasoningContent, String imagePath) {
        long now = System.currentTimeMillis();
        ContentValues cv = new ContentValues();
        cv.put("conversation_id", convId);
        cv.put("role", role);
        cv.put("content", content != null ? content : "");
        cv.put("reasoning_content", reasoningContent != null ? reasoningContent : "");
        cv.put("image_path", imagePath);
        cv.put("created_at", now);
        long msgId = getWritableDatabase().insert(T_MSG, null, cv);

        ContentValues upd = new ContentValues();
        upd.put("updated_at", now);
        getWritableDatabase().update(T_CONV, upd, "id=?", new String[]{String.valueOf(convId)});
        return msgId;
    }

    public void updateMessageContent(long msgId, String content, String reasoningContent) {
        ContentValues cv = new ContentValues();
        cv.put("content", content != null ? content : "");
        cv.put("reasoning_content", reasoningContent != null ? reasoningContent : "");
        getWritableDatabase().update(T_MSG, cv, "id=?", new String[]{String.valueOf(msgId)});
    }

    public void deleteMessage(long msgId) {
        getWritableDatabase().delete(T_MSG, "id=?", new String[]{String.valueOf(msgId)});
    }

    public List<ChatMessage> getMessages(long convId) {
        List<ChatMessage> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query(
                T_MSG, null, "conversation_id=?", new String[]{String.valueOf(convId)},
                null, null, "created_at ASC, id ASC");
        try {
            while (c.moveToNext()) {
                list.add(new ChatMessage(
                        c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getLong(c.getColumnIndexOrThrow("conversation_id")),
                        c.getString(c.getColumnIndexOrThrow("role")),
                        c.getString(c.getColumnIndexOrThrow("content")),
                        c.getString(c.getColumnIndexOrThrow("reasoning_content")),
                        c.getString(c.getColumnIndexOrThrow("image_path")),
                        c.getLong(c.getColumnIndexOrThrow("created_at"))
                ));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public void deleteConversation(long convId) {
        // Delete saved thumbnails associated with this conversation
        List<ChatMessage> msgs = getMessages(convId);
        for (ChatMessage m : msgs) {
            if (m.imagePath != null && !m.imagePath.isEmpty()) {
                File f = new File(m.imagePath);
                if (f.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
        }
        SQLiteDatabase db = getWritableDatabase();
        db.delete(T_MSG, "conversation_id=?", new String[]{String.valueOf(convId)});
        db.delete(T_CONV, "id=?", new String[]{String.valueOf(convId)});
    }

    public void clearAllHistory() {
        List<Conversation> all = listConversations(false, false);
        for (Conversation conv : all) {
            deleteConversation(conv.id);
        }
    }

    private Conversation cursorToConv(Cursor c) {
        return new Conversation(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getLong(c.getColumnIndexOrThrow("created_at")),
                c.getLong(c.getColumnIndexOrThrow("updated_at")),
                c.getInt(c.getColumnIndexOrThrow("is_favorite")) == 1,
                c.getInt(c.getColumnIndexOrThrow("is_wrong_book")) == 1
        );
    }
}
