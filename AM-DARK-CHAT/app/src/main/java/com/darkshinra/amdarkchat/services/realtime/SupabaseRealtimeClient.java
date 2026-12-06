package com.darkshinra.amdarkchat.services.realtime;

import android.content.Context;

import com.darkshinra.amdarkchat.data.local.AppConfigStore;
import com.darkshinra.amdarkchat.data.remote.SupabaseClient;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.utils.AppExecutors;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/**
 * Native Java WebSocket client implementing Supabase Realtime Phoenix Channel protocol
 * for filtered postgres_changes, Broadcast (typing & WebRTC signaling), and Presence.
 */
public class SupabaseRealtimeClient {
    public interface Listener {
        void onPostgresInsert(String table, JSONObject record);
        void onBroadcastEvent(String event, JSONObject payload);
        void onConnectionStateChanged(boolean connected);
    }

    private final Context context;
    private final Listener listener;
    private final AtomicInteger refCounter = new AtomicInteger(1);
    private WebSocket webSocket;
    private ScheduledExecutorService heartbeatExec;
    private String currentTopic;
    private boolean manuallyClosed = false;

    public SupabaseRealtimeClient(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public synchronized void connectToConversation(String conversationId) {
        manuallyClosed = false;
        disconnect();
        AppConfigStore cfg = AppConfigStore.getInstance(context);
        if (!cfg.isConfigured()) return;

        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(context).getActiveAccount();
        if (acc == null || acc.accessToken == null) return;

        String wsBase = cfg.getSupabaseUrl().replaceFirst("^https://", "wss://").replaceFirst("^http://", "ws://");
        String url = wsBase + "/realtime/v1/websocket?apikey=" + cfg.getSupabaseAnonKey() + "&vsn=1.0.0";
        this.currentTopic = "realtime:public:messages:conversation_id=eq." + conversationId;

        Request req = new Request.Builder().url(url).build();
        webSocket = SupabaseClient.getInstance(context).http().newWebSocket(req, new WebSocketListener() {
            @Override
            public void onOpen(WebSocket ws, Response response) {
                joinTopic(ws, currentTopic, conversationId, acc.accessToken);
                startHeartbeat(ws);
                AppExecutors.getInstance().postMain(() -> listener.onConnectionStateChanged(true));
            }

            @Override
            public void onMessage(WebSocket ws, String text) {
                handleIncomingFrame(text);
            }

            @Override
            public void onClosed(WebSocket ws, int code, String reason) {
                stopHeartbeat();
                AppExecutors.getInstance().postMain(() -> listener.onConnectionStateChanged(false));
            }

            @Override
            public void onFailure(WebSocket ws, Throwable t, Response response) {
                stopHeartbeat();
                AppExecutors.getInstance().postMain(() -> listener.onConnectionStateChanged(false));
            }
        });
    }

    private void joinTopic(WebSocket ws, String topic, String conversationId, String jwt) {
        try {
            JSONObject pgFilter = new JSONObject();
            pgFilter.put("event", "INSERT");
            pgFilter.put("schema", "public");
            pgFilter.put("table", "messages");
            pgFilter.put("filter", "conversation_id=eq." + conversationId);

            JSONArray pgArr = new JSONArray();
            pgArr.put(pgFilter);

            JSONObject broadcastCfg = new JSONObject();
            broadcastCfg.put("self", false);

            JSONObject config = new JSONObject();
            config.put("broadcast", broadcastCfg);
            config.put("postgres_changes", pgArr);

            JSONObject payload = new JSONObject();
            payload.put("config", config);
            payload.put("access_token", jwt);

            JSONObject joinFrame = new JSONObject();
            joinFrame.put("topic", topic);
            joinFrame.put("event", "phx_join");
            joinFrame.put("payload", payload);
            joinFrame.put("ref", String.valueOf(refCounter.getAndIncrement()));
            ws.send(joinFrame.toString());
        } catch (Exception ignored) {}
    }

    public void sendBroadcast(String eventName, JSONObject data) {
        if (webSocket == null || currentTopic == null) return;
        try {
            JSONObject payload = new JSONObject();
            payload.put("type", "broadcast");
            payload.put("event", eventName);
            payload.put("payload", data);

            JSONObject frame = new JSONObject();
            frame.put("topic", currentTopic);
            frame.put("event", "broadcast");
            frame.put("payload", payload);
            frame.put("ref", String.valueOf(refCounter.getAndIncrement()));
            webSocket.send(frame.toString());
        } catch (Exception ignored) {}
    }

    private void handleIncomingFrame(String raw) {
        try {
            JSONObject frame = new JSONObject(raw);
            String event = frame.optString("event");
            JSONObject payload = frame.optJSONObject("payload");
            if (payload == null) return;

            if ("postgres_changes".equals(event)) {
                JSONObject data = payload.optJSONObject("data");
                if (data != null && "INSERT".equals(data.optString("type"))) {
                    String table = data.optString("table");
                    JSONObject record = data.optJSONObject("record");
                    if (record != null) {
                        AppExecutors.getInstance().postMain(() -> listener.onPostgresInsert(table, record));
                    }
                }
            } else if ("broadcast".equals(event)) {
                String bEvent = payload.optString("event");
                JSONObject bPayload = payload.optJSONObject("payload");
                if (bPayload != null) {
                    AppExecutors.getInstance().postMain(() -> listener.onBroadcastEvent(bEvent, bPayload));
                }
            }
        } catch (Exception ignored) {}
    }

    private void startHeartbeat(WebSocket ws) {
        stopHeartbeat();
        heartbeatExec = Executors.newSingleThreadScheduledExecutor();
        heartbeatExec.scheduleAtFixedRate(() -> {
            if (manuallyClosed) return;
            try {
                JSONObject hb = new JSONObject();
                hb.put("topic", "phoenix");
                hb.put("event", "heartbeat");
                hb.put("payload", new JSONObject());
                hb.put("ref", String.valueOf(refCounter.getAndIncrement()));
                ws.send(hb.toString());
            } catch (Exception ignored) {}
        }, 25, 25, TimeUnit.SECONDS);
    }

    private void stopHeartbeat() {
        if (heartbeatExec != null) {
            heartbeatExec.shutdownNow();
            heartbeatExec = null;
        }
    }

    public synchronized void disconnect() {
        manuallyClosed = true;
        stopHeartbeat();
        if (webSocket != null) {
            webSocket.close(1000, "client_disconnect");
            webSocket = null;
        }
    }
}
