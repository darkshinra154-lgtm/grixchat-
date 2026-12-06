package com.darkshinra.amdarkchat.data.repositories;

import android.content.Context;

import com.darkshinra.amdarkchat.data.local.LocalCacheDbHelper;
import com.darkshinra.amdarkchat.data.models.Conversation;
import com.darkshinra.amdarkchat.data.models.Message;
import com.darkshinra.amdarkchat.data.models.UserProfile;
import com.darkshinra.amdarkchat.data.remote.SupabaseRestService;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.ResultCallback;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class ChatRepository {
    private final Context context;
    private final SupabaseRestService rest;
    private final LocalCacheDbHelper cache;

    public ChatRepository(Context context) {
        this.context = context.getApplicationContext();
        this.rest = new SupabaseRestService(this.context);
        this.cache = LocalCacheDbHelper.getInstance(this.context);
    }

    public void loadConversations(ResultCallback<List<Conversation>> cb) {
        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(context).getActiveAccount();
        if (acc == null) {
            AppExecutors.getInstance().postMain(() -> cb.onError("لا توجد جلسة نشطة", 401));
            return;
        }
        AppExecutors.getInstance().diskIO().execute(() -> {
            List<Conversation> cached = cache.getCachedConversations(acc.userId);
            if (!cached.isEmpty()) {
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(cached));
            }
            AppExecutors.getInstance().networkIO().execute(() -> {
                try {
                    List<Conversation> remote = rest.fetchMyConversations(acc.userId);
                    cache.upsertConversations(acc.userId, remote);
                    AppExecutors.getInstance().postMain(() -> cb.onSuccess(remote));
                } catch (Exception e) {
                    if (cached.isEmpty()) {
                        AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
                    }
                }
            });
        });
    }

    public void loadMessages(String conversationId, int limit, int offset, ResultCallback<List<Message>> cb) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            if (offset == 0) {
                List<Message> cached = cache.getCachedMessages(conversationId, limit);
                List<Message> pending = cache.getPendingOutbox(conversationId);
                cached.addAll(pending);
                if (!cached.isEmpty()) {
                    AppExecutors.getInstance().postMain(() -> cb.onSuccess(cached));
                }
            }
            AppExecutors.getInstance().networkIO().execute(() -> {
                try {
                    List<Message> remote = rest.fetchMessages(conversationId, limit, offset);
                    cache.upsertMessages(remote);
                    if (!remote.isEmpty()) {
                        rest.markConversationRead(conversationId, remote.get(remote.size() - 1).id);
                    }
                    List<Message> pending = cache.getPendingOutbox(conversationId);
                    remote.addAll(pending);
                    AppExecutors.getInstance().postMain(() -> cb.onSuccess(remote));
                } catch (Exception e) {
                    AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
                }
            });
        });
    }

    public void sendTextMessage(String conversationId, String body, String replyToId, ResultCallback<Message> cb) {
        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(context).getActiveAccount();
        if (acc == null) {
            cb.onError("غير مسجل الدخول", 401);
            return;
        }
        Message msg = new Message();
        msg.clientMsgId = UUID.randomUUID().toString();
        msg.id = msg.clientMsgId;
        msg.conversationId = conversationId;
        msg.senderId = acc.userId;
        msg.messageType = "text";
        msg.body = body;
        msg.replyToId = replyToId;
        msg.createdAt = Instant.now().toString();
        msg.localSyncStatus = "pending";

        cache.enqueueOutbox(msg);
        AppExecutors.getInstance().postMain(() -> cb.onSuccess(msg));

        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                Message sent = rest.sendMessageIdempotent(msg);
                cache.removeFromOutbox(msg.clientMsgId);
                cache.upsertMessages(java.util.Collections.singletonList(sent));
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(sent));
            } catch (Exception e) {
                msg.localSyncStatus = "failed";
                AppExecutors.getInstance().postMain(() -> cb.onError("فشل الإرسال — محفوظ في قائمة الانتظار لإعادة المحاولة", -1));
            }
        });
    }

    public void flushOutbox(ResultCallback<Integer> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            List<Message> pending = cache.getPendingOutbox(null);
            int flushed = 0;
            for (Message m : pending) {
                try {
                    Message sent = rest.sendMessageIdempotent(m);
                    cache.removeFromOutbox(m.clientMsgId);
                    cache.upsertMessages(java.util.Collections.singletonList(sent));
                    flushed++;
                } catch (Exception ignored) {}
            }
            int finalFlushed = flushed;
            if (cb != null) AppExecutors.getInstance().postMain(() -> cb.onSuccess(finalFlushed));
        });
    }

    public void searchUsers(String query, ResultCallback<List<UserProfile>> cb) {
        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(context).getActiveAccount();
        if (acc == null) return;
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                List<UserProfile> res = rest.searchUsers(query, acc.userId);
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(res));
            } catch (Exception e) {
                AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
            }
        });
    }

    public void startDirectChat(String otherUserId, ResultCallback<String> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                String convId = rest.createOrGetDirectConversation(otherUserId);
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(convId));
            } catch (Exception e) {
                AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
            }
        });
    }

    public void toggleConversationFlag(String conversationId, String field, boolean value, ResultCallback<Boolean> cb) {
        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(context).getActiveAccount();
        if (acc == null) return;
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                rest.updateConversationMemberFlag(conversationId, acc.userId, field, value);
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(true));
            } catch (Exception e) {
                AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
            }
        });
    }

    public void uploadAndSendMedia(String conversationId, byte[] bytes, String fileName, String mime, String messageType, String caption, boolean isHd, boolean viewOnce, ResultCallback<Message> cb) {
        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(context).getActiveAccount();
        if (acc == null) return;
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                String path = conversationId + "/" + UUID.randomUUID() + "_" + fileName;
                rest.uploadBytesToStorage("chat-media", path, bytes, mime);
                Message msg = new Message();
                msg.clientMsgId = UUID.randomUUID().toString();
                msg.conversationId = conversationId;
                msg.senderId = acc.userId;
                msg.messageType = messageType;
                msg.body = caption == null ? "" : caption;
                msg.mediaPath = path;
                msg.mediaMime = mime;
                msg.mediaSize = bytes.length;
                msg.isHd = isHd;
                msg.isViewOnce = viewOnce;
                msg.createdAt = Instant.now().toString();
                Message saved = rest.sendMessageIdempotent(msg);
                cache.upsertMessages(java.util.Collections.singletonList(saved));
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(saved));
            } catch (Exception e) {
                AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
            }
        });
    }
}
