package com.darkshinra.amdarkchat.data.remote;

import android.content.Context;

import com.darkshinra.amdarkchat.data.local.AppConfigStore;
import com.darkshinra.amdarkchat.security.SecureTokenStore;

import org.json.JSONObject;

import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public final class SupabaseClient {
    public static final MediaType JSON_MEDIA_TYPE = MediaType.parse("application/json; charset=utf-8");
    private static volatile SupabaseClient instance;

    private final Context appContext;
    private final OkHttpClient httpClient;

    private SupabaseClient(Context context) {
        this.appContext = context.getApplicationContext();
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    public static SupabaseClient getInstance(Context context) {
        if (instance == null) {
            synchronized (SupabaseClient.class) {
                if (instance == null) {
                    instance = new SupabaseClient(context);
                }
            }
        }
        return instance;
    }

    public OkHttpClient http() {
        return httpClient;
    }

    public AppConfigStore config() {
        return AppConfigStore.getInstance(appContext);
    }

    public SecureTokenStore tokens() {
        return SecureTokenStore.getInstance(appContext);
    }

    public Request.Builder baseRequest(String path) {
        String url = config().getSupabaseUrl() + path;
        String anon = config().getSupabaseAnonKey();
        Request.Builder b = new Request.Builder()
                .url(url)
                .addHeader("apikey", anon)
                .addHeader("Content-Type", "application/json");
        SecureTokenStore.StoredAccount active = tokens().getActiveAccount();
        if (active != null && active.accessToken != null && !active.accessToken.isEmpty()) {
            b.addHeader("Authorization", "Bearer " + active.accessToken);
        } else {
            b.addHeader("Authorization", "Bearer " + anon);
        }
        return b;
    }

    public static String extractErrorMessage(Response resp, String rawBody) {
        if (rawBody != null && !rawBody.isEmpty()) {
            try {
                JSONObject o = new JSONObject(rawBody);
                if (o.has("msg")) return o.optString("msg");
                if (o.has("message")) return o.optString("message");
                if (o.has("error_description")) return o.optString("error_description");
                if (o.has("error")) return o.optString("error");
            } catch (Exception ignored) {}
        }
        return "HTTP " + resp.code();
    }

    public boolean testHealthCheck() {
        if (!config().isConfigured()) return false;
        Request req = new Request.Builder()
                .url(config().getSupabaseUrl() + "/auth/v1/health")
                .addHeader("apikey", config().getSupabaseAnonKey())
                .get()
                .build();
        try (Response resp = httpClient.newCall(req).execute()) {
            return resp.isSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

    public Response executeWithRefresh(Request originalRequest, RequestBody bodyForRetry, String method) throws Exception {
        Response resp = httpClient.newCall(originalRequest).execute();
        if (resp.code() == 401) {
            SecureTokenStore.StoredAccount acc = tokens().getActiveAccount();
            if (acc != null && acc.refreshToken != null && !acc.refreshToken.isEmpty()) {
                resp.close();
                boolean refreshed = new SupabaseAuthService(appContext).refreshSessionSync();
                if (refreshed) {
                    SecureTokenStore.StoredAccount updated = tokens().getActiveAccount();
                    Request.Builder rb = originalRequest.newBuilder();
                    if (updated != null) {
                        rb.header("Authorization", "Bearer " + updated.accessToken);
                    }
                    if (bodyForRetry != null && method != null) {
                        rb.method(method, bodyForRetry);
                    }
                    return httpClient.newCall(rb.build()).execute();
                }
            }
        }
        return resp;
    }
}
