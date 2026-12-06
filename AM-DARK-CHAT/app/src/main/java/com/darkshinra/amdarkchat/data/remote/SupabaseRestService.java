package com.darkshinra.amdarkchat.data.remote;

import android.content.Context;
import android.net.Uri;

import com.darkshinra.amdarkchat.data.models.CallRecord;
import com.darkshinra.amdarkchat.data.models.ChannelItem;
import com.darkshinra.amdarkchat.data.models.Conversation;
import com.darkshinra.amdarkchat.data.models.DeviceSession;
import com.darkshinra.amdarkchat.data.models.Message;
import com.darkshinra.amdarkchat.data.models.PrivacySettings;
import com.darkshinra.amdarkchat.data.models.StoryItem;
import com.darkshinra.amdarkchat.data.models.UserProfile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class SupabaseRestService {
    private final SupabaseClient client;

    public SupabaseRestService(Context context) {
        this.client = SupabaseClient.getInstance(context);
    }

    public UserProfile fetchMyProfile(String userId) throws Exception {
        String path = "/rest/v1/profiles?id=eq." + Uri.encode(userId)
                + "&select=id,username,full_name,bio,phone_e164,avatar_path,is_online,last_seen_at&limit=1";
        Request req = client.baseRequest(path).get().build();
        try (Response resp = client.executeWithRefresh(req, null, "GET")) {
            if (!resp.isSuccessful() || resp.body() == null) throw new Exception(SupabaseClient.extractErrorMessage(resp, ""));
            JSONArray arr = new JSONArray(resp.body().string());
            if (arr.length() == 0) return null;
            return UserProfile.fromJson(arr.getJSONObject(0));
        }
    }

    public void updateMyProfile(String userId, String fullName, String username, String bio, String phone, String avatarPath) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("full_name", fullName);
        payload.put("username", username.toLowerCase());
        payload.put("bio", bio);
        if (phone != null && !phone.trim().isEmpty()) payload.put("phone_e164", phone.trim());
        if (avatarPath != null && !avatarPath.isEmpty()) payload.put("avatar_path", avatarPath);

        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/profiles?id=eq." + Uri.encode(userId))
                .patch(body)
                .build();
        try (Response resp = client.executeWithRefresh(req, body, "PATCH")) {
            if (!resp.isSuccessful()) {
                String raw = resp.body() != null ? resp.body().string() : "";
                throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            }
        }
    }

    public void updatePresence(String userId, boolean online) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("is_online", online);
            payload.put("last_seen_at", java.time.Instant.now().toString());
            RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
            Request req = client.baseRequest("/rest/v1/profiles?id=eq." + Uri.encode(userId)).patch(body).build();
            try (Response ignored = client.http().newCall(req).execute()) {}
        } catch (Exception ignored) {}
    }

    public List<UserProfile> searchUsers(String query, String myId) throws Exception {
        String q = Uri.encode("%" + query.trim() + "%");
        String path = "/rest/v1/profiles?or=(username.ilike." + q + ",full_name.ilike." + q + ")"
                + "&id=neq." + Uri.encode(myId)
                + "&select=id,username,full_name,bio,avatar_path,is_online,last_seen_at&limit=30";
        Request req = client.baseRequest(path).get().build();
        try (Response resp = client.executeWithRefresh(req, null, "GET")) {
            String raw = resp.body() != null ? resp.body().string() : "[]";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            JSONArray arr = new JSONArray(raw);
            List<UserProfile> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                out.add(UserProfile.fromJson(arr.getJSONObject(i)));
            }
            return out;
        }
    }

    public String createOrGetDirectConversation(String otherUserId) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("p_other_user_id", otherUserId);
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/rpc/create_or_get_direct_conversation").post(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "POST")) {
            String raw = resp.body() != null ? resp.body().string() : "";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            return raw.replace("\"", "").trim();
        }
    }

    public List<Conversation> fetchMyConversations(String myId) throws Exception {
        String path = "/rest/v1/conversation_members?user_id=eq." + Uri.encode(myId)
                + "&select=role,unread_count,is_pinned,is_archived,is_favorite,is_locked,muted_until,"
                + "conversations(id,type,title,description,avatar_path,last_message_preview,last_message_at,disappearing_seconds,only_admins_send,invite_code)"
                + "&order=is_pinned.desc&limit=50";
        Request req = client.baseRequest(path).get().build();
        try (Response resp = client.executeWithRefresh(req, null, "GET")) {
            String raw = resp.body() != null ? resp.body().string() : "[]";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            JSONArray arr = new JSONArray(raw);
            List<Conversation> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject row = arr.getJSONObject(i);
                JSONObject conv = row.optJSONObject("conversations");
                if (conv == null) continue;
                Conversation c = Conversation.fromJson(conv);
                c.myRole = row.optString("role", "member");
                c.unreadCount = row.optInt("unread_count", 0);
                c.isPinned = row.optBoolean("is_pinned", false);
                c.isArchived = row.optBoolean("is_archived", false);
                c.isFavorite = row.optBoolean("is_favorite", false);
                c.isLocked = row.optBoolean("is_locked", false);
                c.isMuted = !row.isNull("muted_until");
                if ("direct".equals(c.type)) {
                    resolveDirectPeerName(c, myId);
                }
                out.add(c);
            }
            return out;
        }
    }

    private void resolveDirectPeerName(Conversation c, String myId) {
        try {
            String path = "/rest/v1/conversation_members?conversation_id=eq." + Uri.encode(c.id)
                    + "&user_id=neq." + Uri.encode(myId)
                    + "&select=user_id,profiles(id,username,full_name,avatar_path,is_online)&limit=1";
            Request req = client.baseRequest(path).get().build();
            try (Response resp = client.http().newCall(req).execute()) {
                if (resp.isSuccessful() && resp.body() != null) {
                    JSONArray arr = new JSONArray(resp.body().string());
                    if (arr.length() > 0) {
                        JSONObject row = arr.getJSONObject(0);
                        c.otherUserId = row.optString("user_id");
                        JSONObject prof = row.optJSONObject("profiles");
                        if (prof != null) {
                            c.title = prof.optString("full_name", prof.optString("username", "محادثة"));
                            c.otherUsername = prof.optString("username");
                            c.avatarPath = prof.optString("avatar_path", "");
                            c.otherOnline = prof.optBoolean("is_online", false);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    public List<Message> fetchMessages(String conversationId, int limit, int offset) throws Exception {
        String path = "/rest/v1/messages?conversation_id=eq." + Uri.encode(conversationId)
                + "&select=id,conversation_id,sender_id,client_msg_id,message_type,body,reply_to_id,media_path,media_mime,media_size,media_duration_ms,is_hd,is_view_once,is_pinned,edited_at,deleted_for_all_at,expires_at,created_at"
                + "&order=created_at.desc&limit=" + limit + "&offset=" + offset;
        Request req = client.baseRequest(path).get().build();
        try (Response resp = client.executeWithRefresh(req, null, "GET")) {
            String raw = resp.body() != null ? resp.body().string() : "[]";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            JSONArray arr = new JSONArray(raw);
            List<Message> out = new ArrayList<>();
            for (int i = arr.length() - 1; i >= 0; i--) {
                out.add(Message.fromJson(arr.getJSONObject(i)));
            }
            return out;
        }
    }

    public Message sendMessageIdempotent(Message msg) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("conversation_id", msg.conversationId);
        payload.put("sender_id", msg.senderId);
        payload.put("client_msg_id", msg.clientMsgId);
        payload.put("message_type", msg.messageType);
        payload.put("body", msg.body);
        if (msg.replyToId != null && !msg.replyToId.isEmpty()) payload.put("reply_to_id", msg.replyToId);
        if (msg.mediaPath != null && !msg.mediaPath.isEmpty()) payload.put("media_path", msg.mediaPath);
        if (msg.mediaMime != null && !msg.mediaMime.isEmpty()) payload.put("media_mime", msg.mediaMime);
        if (msg.mediaSize > 0) payload.put("media_size", msg.mediaSize);
        if (msg.mediaDurationMs > 0) payload.put("media_duration_ms", msg.mediaDurationMs);
        payload.put("is_hd", msg.isHd);
        payload.put("is_view_once", msg.isViewOnce);

        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/messages?on_conflict=conversation_id,client_msg_id")
                .addHeader("Prefer", "resolution=ignore-duplicates,return=representation")
                .post(body)
                .build();
        try (Response resp = client.executeWithRefresh(req, body, "POST")) {
            String raw = resp.body() != null ? resp.body().string() : "";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            JSONArray arr = new JSONArray(raw);
            if (arr.length() > 0) {
                Message saved = Message.fromJson(arr.getJSONObject(0));
                saved.localSyncStatus = "sent";
                return saved;
            }
            msg.localSyncStatus = "sent";
            return msg;
        }
    }

    public void markConversationRead(String conversationId, String lastMsgId) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("p_conv_id", conversationId);
            payload.put("p_last_msg_id", lastMsgId);
            RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
            Request req = client.baseRequest("/rest/v1/rpc/mark_conversation_read").post(body).build();
            try (Response ignored = client.executeWithRefresh(req, body, "POST")) {}
        } catch (Exception ignored) {}
    }

    public void updateConversationMemberFlag(String conversationId, String myId, String field, boolean value) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put(field, value);
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/conversation_members?conversation_id=eq."
                + Uri.encode(conversationId) + "&user_id=eq." + Uri.encode(myId))
                .patch(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "PATCH")) {
            if (!resp.isSuccessful()) throw new Exception("تعذر التحديث");
        }
    }

    public void editMessage(String messageId, String newBody) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("body", newBody);
        payload.put("edited_at", java.time.Instant.now().toString());
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/messages?id=eq." + Uri.encode(messageId)).patch(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "PATCH")) {
            if (!resp.isSuccessful()) throw new Exception("تعذر تعديل الرسالة");
        }
    }

    public void deleteMessageForEveryone(String messageId) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("body", "");
        payload.put("deleted_for_all_at", java.time.Instant.now().toString());
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/messages?id=eq." + Uri.encode(messageId)).patch(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "PATCH")) {
            if (!resp.isSuccessful()) throw new Exception("تعذر الحذف لدى الجميع");
        }
    }

    public void upsertReaction(String messageId, String userId, String emoji) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("message_id", messageId);
        payload.put("user_id", userId);
        payload.put("emoji", emoji);
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/message_reactions?on_conflict=message_id,user_id")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "POST")) {
            if (!resp.isSuccessful()) throw new Exception("تعذر إضافة التفاعل");
        }
    }

    public void starMessage(String messageId, String userId) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("user_id", userId);
        payload.put("message_id", messageId);
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/starred_messages?on_conflict=user_id,message_id")
                .addHeader("Prefer", "resolution=ignore-duplicates")
                .post(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "POST")) {
            if (!resp.isSuccessful()) throw new Exception("تعذر الحفظ");
        }
    }

    public String createGroup(String myId, String title, String description, List<String> memberIds) throws Exception {
        JSONObject convPayload = new JSONObject();
        convPayload.put("type", "group");
        convPayload.put("title", title.trim());
        convPayload.put("description", description == null ? "" : description.trim());
        convPayload.put("created_by", myId);
        convPayload.put("invite_code", java.util.UUID.randomUUID().toString().substring(0, 8));

        RequestBody convBody = RequestBody.create(convPayload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request convReq = client.baseRequest("/rest/v1/conversations")
                .addHeader("Prefer", "return=representation")
                .post(convBody).build();
        String convId;
        try (Response resp = client.executeWithRefresh(convReq, convBody, "POST")) {
            String raw = resp.body() != null ? resp.body().string() : "[]";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            JSONArray arr = new JSONArray(raw);
            convId = arr.getJSONObject(0).getString("id");
        }

        JSONArray membersArr = new JSONArray();
        JSONObject ownerObj = new JSONObject();
        ownerObj.put("conversation_id", convId);
        ownerObj.put("user_id", myId);
        ownerObj.put("role", "owner");
        membersArr.put(ownerObj);

        if (memberIds != null) {
            for (String uid : memberIds) {
                if (!uid.equals(myId)) {
                    JSONObject mObj = new JSONObject();
                    mObj.put("conversation_id", convId);
                    mObj.put("user_id", uid);
                    mObj.put("role", "member");
                    membersArr.put(mObj);
                }
            }
        }
        RequestBody memBody = RequestBody.create(membersArr.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request memReq = client.baseRequest("/rest/v1/conversation_members").post(memBody).build();
        try (Response resp = client.executeWithRefresh(memReq, memBody, "POST")) {
            if (!resp.isSuccessful()) throw new Exception("تم إنشاء المجموعة لكن تعذر إضافة الأعضاء");
        }
        return convId;
    }

    public List<StoryItem> fetchActiveStories() throws Exception {
        String path = "/rest/v1/stories?select=id,user_id,media_type,text_content,bg_color,media_path,caption,audience_mode,expires_at,created_at,profiles(full_name,username)&order=created_at.desc&limit=50";
        Request req = client.baseRequest(path).get().build();
        try (Response resp = client.executeWithRefresh(req, null, "GET")) {
            String raw = resp.body() != null ? resp.body().string() : "[]";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            JSONArray arr = new JSONArray(raw);
            List<StoryItem> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                StoryItem s = StoryItem.fromJson(o);
                JSONObject prof = o.optJSONObject("profiles");
                if (prof != null) s.authorName = prof.optString("full_name", prof.optString("username", ""));
                out.add(s);
            }
            return out;
        }
    }

    public void publishTextStory(String userId, String text, String bgColor, String audienceMode) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("user_id", userId);
        payload.put("media_type", "text");
        payload.put("text_content", text);
        payload.put("bg_color", bgColor);
        payload.put("audience_mode", audienceMode);
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/stories").post(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "POST")) {
            if (!resp.isSuccessful()) throw new Exception("تعذر نشر الحالة");
        }
    }

    public List<ChannelItem> fetchChannels(String myId) throws Exception {
        String path = "/rest/v1/channels?select=id,conversation_id,slug,is_verified,follower_count,conversations(title,description)&order=follower_count.desc&limit=30";
        Request req = client.baseRequest(path).get().build();
        try (Response resp = client.executeWithRefresh(req, null, "GET")) {
            String raw = resp.body() != null ? resp.body().string() : "[]";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            JSONArray arr = new JSONArray(raw);
            List<ChannelItem> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                out.add(ChannelItem.fromJson(arr.getJSONObject(i)));
            }
            return out;
        }
    }

    public List<CallRecord> fetchCallLogs(String myId) throws Exception {
        String path = "/rest/v1/calls?select=id,conversation_id,caller_id,call_type,mode,status,invite_code,created_at&order=created_at.desc&limit=40";
        Request req = client.baseRequest(path).get().build();
        try (Response resp = client.executeWithRefresh(req, null, "GET")) {
            String raw = resp.body() != null ? resp.body().string() : "[]";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            JSONArray arr = new JSONArray(raw);
            List<CallRecord> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                out.add(CallRecord.fromJson(arr.getJSONObject(i)));
            }
            return out;
        }
    }

    public CallRecord createCallSession(String myId, String conversationId, String callType, String mode) throws Exception {
        JSONObject payload = new JSONObject();
        if (conversationId != null && !conversationId.isEmpty()) payload.put("conversation_id", conversationId);
        payload.put("caller_id", myId);
        payload.put("call_type", callType);
        payload.put("mode", mode);
        payload.put("status", "ringing");
        payload.put("invite_code", java.util.UUID.randomUUID().toString().substring(0, 10));
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/calls")
                .addHeader("Prefer", "return=representation")
                .post(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "POST")) {
            String raw = resp.body() != null ? resp.body().string() : "[]";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            return CallRecord.fromJson(new JSONArray(raw).getJSONObject(0));
        }
    }

    public List<DeviceSession> fetchMyDevices(String myId) throws Exception {
        String path = "/rest/v1/user_devices?user_id=eq." + Uri.encode(myId) + "&revoked_at=is.null&order=last_active_at.desc";
        Request req = client.baseRequest(path).get().build();
        try (Response resp = client.executeWithRefresh(req, null, "GET")) {
            String raw = resp.body() != null ? resp.body().string() : "[]";
            if (!resp.isSuccessful()) throw new Exception(SupabaseClient.extractErrorMessage(resp, raw));
            JSONArray arr = new JSONArray(raw);
            List<DeviceSession> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                out.add(DeviceSession.fromJson(arr.getJSONObject(i)));
            }
            return out;
        }
    }

    public PrivacySettings fetchPrivacySettings(String myId) throws Exception {
        String path = "/rest/v1/privacy_settings?user_id=eq." + Uri.encode(myId) + "&limit=1";
        Request req = client.baseRequest(path).get().build();
        try (Response resp = client.executeWithRefresh(req, null, "GET")) {
            String raw = resp.body() != null ? resp.body().string() : "[]";
            if (!resp.isSuccessful()) return new PrivacySettings();
            JSONArray arr = new JSONArray(raw);
            if (arr.length() == 0) return new PrivacySettings();
            return PrivacySettings.fromJson(arr.getJSONObject(0));
        }
    }

    public void updatePrivacySettings(String myId, PrivacySettings ps) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("last_seen_visibility", ps.lastSeenVisibility);
        payload.put("avatar_visibility", ps.avatarVisibility);
        payload.put("bio_visibility", ps.bioVisibility);
        payload.put("status_visibility", ps.statusVisibility);
        payload.put("read_receipts_enabled", ps.readReceiptsEnabled);
        payload.put("mute_unknown_callers", ps.muteUnknownCallers);
        payload.put("two_factor_enabled", ps.twoFactorEnabled);
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/privacy_settings?user_id=eq." + Uri.encode(myId)).patch(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "PATCH")) {
            if (!resp.isSuccessful()) throw new Exception("تعذر حفظ إعدادات الخصوصية");
        }
    }

    public void blockUser(String myId, String targetUserId, String reason) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("blocker_id", myId);
        payload.put("blocked_id", targetUserId);
        payload.put("reason", reason == null ? "" : reason);
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/rest/v1/blocked_users?on_conflict=blocker_id,blocked_id")
                .addHeader("Prefer", "resolution=ignore-duplicates")
                .post(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "POST")) {
            if (!resp.isSuccessful()) throw new Exception("تعذر الحظر");
        }
    }

    public String uploadBytesToStorage(String bucket, String objectPath, byte[] data, String mime) throws Exception {
        RequestBody body = RequestBody.create(data, MediaType.parse(mime));
        Request req = client.baseRequest("/storage/v1/object/" + bucket + "/" + objectPath)
                .addHeader("x-upsert", "true")
                .post(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "POST")) {
            if (!resp.isSuccessful()) {
                String raw = resp.body() != null ? resp.body().string() : "";
                throw new Exception("فشل رفع الملف: " + SupabaseClient.extractErrorMessage(resp, raw));
            }
            return objectPath;
        }
    }

    public String createSignedUrl(String bucket, String objectPath, int expiresInSeconds) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("expiresIn", expiresInSeconds);
        RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
        Request req = client.baseRequest("/storage/v1/object/sign/" + bucket + "/" + objectPath).post(body).build();
        try (Response resp = client.executeWithRefresh(req, body, "POST")) {
            String raw = resp.body() != null ? resp.body().string() : "";
            if (!resp.isSuccessful()) throw new Exception("تعذر إنشاء رابط التوقيع");
            JSONObject o = new JSONObject(raw);
            String signedPath = o.optString("signedURL");
            if (signedPath.startsWith("http")) return signedPath;
            return client.config().getSupabaseUrl() + "/storage/v1" + signedPath;
        }
    }
}
