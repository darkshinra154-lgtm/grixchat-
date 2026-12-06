package com.darkshinra.amdarkchat.data.repositories;

import android.content.Context;

import com.darkshinra.amdarkchat.data.models.CallRecord;
import com.darkshinra.amdarkchat.data.models.ChannelItem;
import com.darkshinra.amdarkchat.data.models.StoryItem;
import com.darkshinra.amdarkchat.data.remote.SupabaseRestService;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.ResultCallback;

import java.util.List;

public class SocialRepository {
    private final Context context;
    private final SupabaseRestService rest;

    public SocialRepository(Context context) {
        this.context = context.getApplicationContext();
        this.rest = new SupabaseRestService(this.context);
    }

    public void loadStories(ResultCallback<List<StoryItem>> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                List<StoryItem> list = rest.fetchActiveStories();
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(list));
            } catch (Exception e) {
                AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
            }
        });
    }

    public void publishTextStory(String text, String bgHex, String audience, ResultCallback<Boolean> cb) {
        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(context).getActiveAccount();
        if (acc == null) return;
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                rest.publishTextStory(acc.userId, text, bgHex, audience);
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(true));
            } catch (Exception e) {
                AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
            }
        });
    }

    public void loadChannels(ResultCallback<List<ChannelItem>> cb) {
        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(context).getActiveAccount();
        String uid = acc != null ? acc.userId : "";
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                List<ChannelItem> list = rest.fetchChannels(uid);
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(list));
            } catch (Exception e) {
                AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
            }
        });
    }

    public void loadCallLogs(ResultCallback<List<CallRecord>> cb) {
        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(context).getActiveAccount();
        if (acc == null) return;
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                List<CallRecord> list = rest.fetchCallLogs(acc.userId);
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(list));
            } catch (Exception e) {
                AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
            }
        });
    }

    public void startCall(String conversationId, String callType, String mode, ResultCallback<CallRecord> cb) {
        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(context).getActiveAccount();
        if (acc == null) return;
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                CallRecord rec = rest.createCallSession(acc.userId, conversationId, callType, mode);
                AppExecutors.getInstance().postMain(() -> cb.onSuccess(rec));
            } catch (Exception e) {
                AppExecutors.getInstance().postMain(() -> cb.onError(e.getMessage(), -1));
            }
        });
    }
}
