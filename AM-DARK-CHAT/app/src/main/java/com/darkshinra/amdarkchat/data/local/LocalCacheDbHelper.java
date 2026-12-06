package com.darkshinra.amdarkchat.data.local;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.darkshinra.amdarkchat.data.models.Conversation;
import com.darkshinra.amdarkchat.data.models.Message;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Android SDK SQLiteOpenHelper cache & offline Outbox (CodeAssist compatible, zero KSP/Room overhead).
 */
public class LocalCacheDbHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "amdarkchat_cache.db";
    private static final int DB_VERSION = 1;

    private static volatile LocalCacheDbHelper instance;

    private LocalCacheDbHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    public static LocalCacheDbHelper getInstance(Context context) {
        if (instance == null) {
            synchronized (LocalCacheDbHelper.class) {
                if (instance == null) {
                    instance = new LocalCacheDbHelper(context);
                }
            }
        }
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS conversations (" +
                "id TEXT PRIMARY KEY," +
                "owner_uid TEXT NOT NULL," +
                "type TEXT NOT NULL," +
                "title TEXT," +
                "other_user_id TEXT," +
                "other_username TEXT," +
                "last_preview TEXT," +
                "last_at TEXT," +
                "unread_count INTEGER DEFAULT 0," +
                "is_pinned INTEGER DEFAULT 0," +
                "is_archived INTEGER DEFAULT 0," +
                "is_favorite INTEGER DEFAULT 0," +
                "is_muted INTEGER DEFAULT 0," +
                "is_locked INTEGER DEFAULT 0," +
                "disappearing_sec INTEGER DEFAULT 0)");

        db.execSQL("CREATE TABLE IF NOT EXISTS messages (" +
                "id TEXT PRIMARY KEY," +
                "conversation_id TEXT NOT NULL," +
                "sender_id TEXT NOT NULL," +
                "client_msg_id TEXT NOT NULL," +
                "message_type TEXT NOT NULL," +
                "body TEXT," +
                "reply_to_id TEXT," +
                "media_path TEXT," +
                "media_size INTEGER DEFAULT 0," +
                "sync_status TEXT DEFAULT 'sent'," +
                "is_pinned INTEGER DEFAULT 0," +
                "is_starred INTEGER DEFAULT 0," +
                "deleted_for_all_at TEXT," +
                "created_at TEXT NOT NULL," +
                "UNIQUE(conversation_id, client_msg_id))");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_msg_conv ON messages(conversation_id, created_at DESC)");

        db.execSQL("CREATE TABLE IF NOT EXISTS outbox (" +
                "client_msg_id TEXT PRIMARY KEY," +
                "conversation_id TEXT NOT NULL," +
                "sender_id TEXT NOT NULL," +
                "message_type TEXT NOT NULL," +
                "body TEXT," +
                "reply_to_id TEXT," +
                "media_local_uri TEXT," +
                "retry_count INTEGER DEFAULT 0," +
                "created_at TEXT NOT NULL)");

        db.execSQL("CREATE TABLE IF NOT EXISTS drafts (" +
                "conversation_id TEXT PRIMARY KEY," +
                "draft_text TEXT," +
                "updated_at INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS conversations");
        db.execSQL("DROP TABLE IF EXISTS messages");
        db.execSQL("DROP TABLE IF EXISTS outbox");
        db.execSQL("DROP TABLE IF EXISTS drafts");
        onCreate(db);
    }

    public synchronized void upsertConversations(String ownerUid, List<Conversation> list) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (Conversation c : list) {
                ContentValues cv = new ContentValues();
                cv.put("id", c.id);
                cv.put("owner_uid", ownerUid);
                cv.put("type", c.type);
                cv.put("title", c.title);
                cv.put("other_user_id", c.otherUserId);
                cv.put("other_username", c.otherUsername);
                cv.put("last_preview", c.lastMessagePreview);
                cv.put("last_at", c.lastMessageAt);
                cv.put("unread_count", c.unreadCount);
                cv.put("is_pinned", c.isPinned ? 1 : 0);
                cv.put("is_archived", c.isArchived ? 1 : 0);
                cv.put("is_favorite", c.isFavorite ? 1 : 0);
                cv.put("is_muted", c.isMuted ? 1 : 0);
                cv.put("is_locked", c.isLocked ? 1 : 0);
                cv.put("disappearing_sec", c.disappearingSeconds);
                db.insertWithOnConflict("conversations", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public synchronized List<Conversation> getCachedConversations(String ownerUid) {
        List<Conversation> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cur = db.rawQuery(
                "SELECT * FROM conversations WHERE owner_uid = ? ORDER BY is_pinned DESC, last_at DESC",
                new String[]{ownerUid})) {
            while (cur.moveToNext()) {
                Conversation c = new Conversation();
                c.id = cur.getString(cur.getColumnIndexOrThrow("id"));
                c.type = cur.getString(cur.getColumnIndexOrThrow("type"));
                c.title = cur.getString(cur.getColumnIndexOrThrow("title"));
                c.otherUserId = cur.getString(cur.getColumnIndexOrThrow("other_user_id"));
                c.otherUsername = cur.getString(cur.getColumnIndexOrThrow("other_username"));
                c.lastMessagePreview = cur.getString(cur.getColumnIndexOrThrow("last_preview"));
                c.lastMessageAt = cur.getString(cur.getColumnIndexOrThrow("last_at"));
                c.unreadCount = cur.getInt(cur.getColumnIndexOrThrow("unread_count"));
                c.isPinned = cur.getInt(cur.getColumnIndexOrThrow("is_pinned")) == 1;
                c.isArchived = cur.getInt(cur.getColumnIndexOrThrow("is_archived")) == 1;
                c.isFavorite = cur.getInt(cur.getColumnIndexOrThrow("is_favorite")) == 1;
                c.isMuted = cur.getInt(cur.getColumnIndexOrThrow("is_muted")) == 1;
                c.isLocked = cur.getInt(cur.getColumnIndexOrThrow("is_locked")) == 1;
                c.disappearingSeconds = cur.getInt(cur.getColumnIndexOrThrow("disappearing_sec"));
                out.add(c);
            }
        }
        return out;
    }

    public synchronized void upsertMessages(List<Message> messages) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (Message m : messages) {
                ContentValues cv = new ContentValues();
                cv.put("id", m.id != null && !m.id.isEmpty() ? m.id : m.clientMsgId);
                cv.put("conversation_id", m.conversationId);
                cv.put("sender_id", m.senderId);
                cv.put("client_msg_id", m.clientMsgId);
                cv.put("message_type", m.messageType);
                cv.put("body", m.body);
                cv.put("reply_to_id", m.replyToId);
                cv.put("media_path", m.mediaPath);
                cv.put("media_size", m.mediaSize);
                cv.put("sync_status", m.localSyncStatus == null ? "sent" : m.localSyncStatus);
                cv.put("is_pinned", m.isPinned ? 1 : 0);
                cv.put("is_starred", m.isStarred ? 1 : 0);
                cv.put("deleted_for_all_at", m.deletedForAllAt);
                cv.put("created_at", m.createdAt);
                db.insertWithOnConflict("messages", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public synchronized List<Message> getCachedMessages(String conversationId, int limit) {
        List<Message> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cur = db.rawQuery(
                "SELECT * FROM messages WHERE conversation_id = ? ORDER BY created_at ASC LIMIT ?",
                new String[]{conversationId, String.valueOf(limit)})) {
            while (cur.moveToNext()) {
                Message m = new Message();
                m.id = cur.getString(cur.getColumnIndexOrThrow("id"));
                m.conversationId = cur.getString(cur.getColumnIndexOrThrow("conversation_id"));
                m.senderId = cur.getString(cur.getColumnIndexOrThrow("sender_id"));
                m.clientMsgId = cur.getString(cur.getColumnIndexOrThrow("client_msg_id"));
                m.messageType = cur.getString(cur.getColumnIndexOrThrow("message_type"));
                m.body = cur.getString(cur.getColumnIndexOrThrow("body"));
                m.replyToId = cur.getString(cur.getColumnIndexOrThrow("reply_to_id"));
                m.mediaPath = cur.getString(cur.getColumnIndexOrThrow("media_path"));
                m.mediaSize = cur.getLong(cur.getColumnIndexOrThrow("media_size"));
                m.localSyncStatus = cur.getString(cur.getColumnIndexOrThrow("sync_status"));
                m.isPinned = cur.getInt(cur.getColumnIndexOrThrow("is_pinned")) == 1;
                m.isStarred = cur.getInt(cur.getColumnIndexOrThrow("is_starred")) == 1;
                m.deletedForAllAt = cur.getString(cur.getColumnIndexOrThrow("deleted_for_all_at"));
                m.createdAt = cur.getString(cur.getColumnIndexOrThrow("created_at"));
                out.add(m);
            }
        }
        return out;
    }

    public synchronized void enqueueOutbox(Message m) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("client_msg_id", m.clientMsgId);
        cv.put("conversation_id", m.conversationId);
        cv.put("sender_id", m.senderId);
        cv.put("message_type", m.messageType);
        cv.put("body", m.body);
        cv.put("reply_to_id", m.replyToId);
        cv.put("media_local_uri", m.mediaPath);
        cv.put("created_at", m.createdAt);
        db.insertWithOnConflict("outbox", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public synchronized List<Message> getPendingOutbox(String conversationId) {
        List<Message> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String sql = conversationId == null
                ? "SELECT * FROM outbox ORDER BY created_at ASC"
                : "SELECT * FROM outbox WHERE conversation_id = ? ORDER BY created_at ASC";
        String[] args = conversationId == null ? null : new String[]{conversationId};
        try (Cursor cur = db.rawQuery(sql, args)) {
            while (cur.moveToNext()) {
                Message m = new Message();
                m.clientMsgId = cur.getString(cur.getColumnIndexOrThrow("client_msg_id"));
                m.conversationId = cur.getString(cur.getColumnIndexOrThrow("conversation_id"));
                m.senderId = cur.getString(cur.getColumnIndexOrThrow("sender_id"));
                m.messageType = cur.getString(cur.getColumnIndexOrThrow("message_type"));
                m.body = cur.getString(cur.getColumnIndexOrThrow("body"));
                m.replyToId = cur.getString(cur.getColumnIndexOrThrow("reply_to_id"));
                m.mediaPath = cur.getString(cur.getColumnIndexOrThrow("media_local_uri"));
                m.createdAt = cur.getString(cur.getColumnIndexOrThrow("created_at"));
                m.localSyncStatus = "pending";
                out.add(m);
            }
        }
        return out;
    }

    public synchronized void removeFromOutbox(String clientMsgId) {
        getWritableDatabase().delete("outbox", "client_msg_id = ?", new String[]{clientMsgId});
    }

    public synchronized void saveDraft(String conversationId, String text) {
        SQLiteDatabase db = getWritableDatabase();
        if (text == null || text.trim().isEmpty()) {
            db.delete("drafts", "conversation_id = ?", new String[]{conversationId});
            return;
        }
        ContentValues cv = new ContentValues();
        cv.put("conversation_id", conversationId);
        cv.put("draft_text", text);
        cv.put("updated_at", System.currentTimeMillis());
        db.insertWithOnConflict("drafts", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized String getDraft(String conversationId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT draft_text FROM drafts WHERE conversation_id = ?", new String[]{conversationId})) {
            if (c.moveToFirst()) return c.getString(0);
        }
        return "";
    }

    public synchronized long getTotalCachedMediaBytes() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COALESCE(SUM(media_size), 0) FROM messages", null)) {
            if (c.moveToFirst()) return c.getLong(0);
        }
        return 0;
    }

    public synchronized void clearConversationMediaMetadata(String conversationId) {
        ContentValues cv = new ContentValues();
        cv.put("media_path", "");
        cv.put("media_size", 0);
        if (conversationId == null) {
            getWritableDatabase().update("messages", cv, null, null);
        } else {
            getWritableDatabase().update("messages", cv, "conversation_id = ?", new String[]{conversationId});
        }
    }

    public synchronized void clearAllForLogout() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("conversations", null, null);
        db.delete("messages", null, null);
        db.delete("outbox", null, null);
        db.delete("drafts", null, null);
    }
}
