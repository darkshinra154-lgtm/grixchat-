package com.darkshinra.amdarkchat.data.remote;

import android.content.Context;
import android.net.Uri;

import com.darkshinra.amdarkchat.security.PkceUtils;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.ResultCallback;

import org.json.JSONArray;
import org.json.JSONObject;

import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class SupabaseAuthService {
    public static final String REDIRECT_URI = "amdarkchat://auth-callback";
    private final SupabaseClient client;

    public SupabaseAuthService(Context context) {
        this.client = SupabaseClient.getInstance(context);
    }

    public void signInWithPassword(String email, String password, boolean remember,
                                   ResultCallback<SecureTokenStore.StoredAccount> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            if (!client.config().isConfigured()) {
                postError(cb, "إعدادات Supabase غير مضبوطة.", 0);
                return;
            }
            try {
                JSONObject payload = new JSONObject();
                payload.put("email", email.trim());
                payload.put("password", password);

                Request req = new Request.Builder()
                        .url(client.config().getSupabaseUrl() + "/auth/v1/token?grant_type=password")
                        .addHeader("apikey", client.config().getSupabaseAnonKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE))
                        .build();

                try (Response resp = client.http().newCall(req).execute()) {
                    String raw = resp.body() != null ? resp.body().string() : "";
                    if (!resp.isSuccessful()) {
                        postError(cb, mapAuthError(SupabaseClient.extractErrorMessage(resp, raw)), resp.code());
                        return;
                    }
                    SecureTokenStore.StoredAccount account = parseSessionAndSave(raw, remember);
                    postSuccess(cb, account);
                }
            } catch (Exception e) {
                postError(cb, "تعذر الاتصال بالخادم. تحقق من الإنترنت.", -1);
            }
        });
    }

    public void signUp(String email, String password, String fullName, String username, String phone,
                       ResultCallback<Boolean> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            if (!client.config().isConfigured()) {
                postError(cb, "إعدادات Supabase غير مضبوطة.", 0);
                return;
            }
            try {
                // Step 1: check username uniqueness at DB level before signup
                String normalizedUser = username.trim().toLowerCase();
                Request checkReq = new Request.Builder()
                        .url(client.config().getSupabaseUrl() + "/rest/v1/profiles?username=ilike." + Uri.encode(normalizedUser) + "&select=id")
                        .addHeader("apikey", client.config().getSupabaseAnonKey())
                        .addHeader("Authorization", "Bearer " + client.config().getSupabaseAnonKey())
                        .get()
                        .build();
                try (Response checkResp = client.http().newCall(checkReq).execute()) {
                    String checkBody = checkResp.body() != null ? checkResp.body().string() : "[]";
                    if (checkResp.isSuccessful()) {
                        JSONArray arr = new JSONArray(checkBody);
                        if (arr.length() > 0) {
                            postError(cb, "اسم المستخدم مستخدم بالفعل، اختر اسماً آخر.", 409);
                            return;
                        }
                    }
                }

                // Step 2: create user in Supabase Auth (with user metadata for trigger)
                JSONObject meta = new JSONObject();
                meta.put("full_name", fullName.trim());
                meta.put("username", normalizedUser);
                if (phone != null && !phone.trim().isEmpty()) {
                    meta.put("phone_e164", phone.trim());
                }
                JSONObject payload = new JSONObject();
                payload.put("email", email.trim());
                payload.put("password", password);
                payload.put("data", meta);

                Request req = new Request.Builder()
                        .url(client.config().getSupabaseUrl() + "/auth/v1/signup")
                        .addHeader("apikey", client.config().getSupabaseAnonKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE))
                        .build();

                try (Response resp = client.http().newCall(req).execute()) {
                    String raw = resp.body() != null ? resp.body().string() : "";
                    if (!resp.isSuccessful()) {
                        postError(cb, mapAuthError(SupabaseClient.extractErrorMessage(resp, raw)), resp.code());
                        return;
                    }
                    JSONObject o = new JSONObject(raw);
                    boolean hasSession = o.has("access_token");
                    if (hasSession) {
                        parseSessionAndSave(raw, true);
                    }
                    // true = email verification OTP required, false = immediate session created
                    postSuccess(cb, !hasSession);
                }
            } catch (Exception e) {
                postError(cb, "حدث خطأ أثناء إنشاء الحساب.", -1);
            }
        });
    }

    public void verifyEmailOtp(String email, String token, ResultCallback<SecureTokenStore.StoredAccount> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("type", "signup");
                payload.put("email", email.trim());
                payload.put("token", token.trim());

                Request req = new Request.Builder()
                        .url(client.config().getSupabaseUrl() + "/auth/v1/verify")
                        .addHeader("apikey", client.config().getSupabaseAnonKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE))
                        .build();

                try (Response resp = client.http().newCall(req).execute()) {
                    String raw = resp.body() != null ? resp.body().string() : "";
                    if (!resp.isSuccessful()) {
                        postError(cb, mapAuthError(SupabaseClient.extractErrorMessage(resp, raw)), resp.code());
                        return;
                    }
                    SecureTokenStore.StoredAccount acc = parseSessionAndSave(raw, true);
                    postSuccess(cb, acc);
                }
            } catch (Exception e) {
                postError(cb, "تعذر التحقق من الرمز.", -1);
            }
        });
    }

    public void resendSignupOtp(String email, ResultCallback<Boolean> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("type", "signup");
                payload.put("email", email.trim());

                Request req = new Request.Builder()
                        .url(client.config().getSupabaseUrl() + "/auth/v1/resend")
                        .addHeader("apikey", client.config().getSupabaseAnonKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE))
                        .build();

                try (Response resp = client.http().newCall(req).execute()) {
                    String raw = resp.body() != null ? resp.body().string() : "";
                    if (!resp.isSuccessful()) {
                        postError(cb, mapAuthError(SupabaseClient.extractErrorMessage(resp, raw)), resp.code());
                        return;
                    }
                    postSuccess(cb, true);
                }
            } catch (Exception e) {
                postError(cb, "تعذر إعادة إرسال الرمز.", -1);
            }
        });
    }

    public void sendPasswordReset(String email, ResultCallback<Boolean> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            if (!client.config().isConfigured()) {
                postError(cb, "إعدادات Supabase غير مضبوطة.", 0);
                return;
            }
            try {
                JSONObject payload = new JSONObject();
                payload.put("email", email.trim());

                Request req = new Request.Builder()
                        .url(client.config().getSupabaseUrl() + "/auth/v1/recover")
                        .addHeader("apikey", client.config().getSupabaseAnonKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE))
                        .build();

                try (Response resp = client.http().newCall(req).execute()) {
                    String raw = resp.body() != null ? resp.body().string() : "";
                    if (!resp.isSuccessful()) {
                        postError(cb, mapAuthError(SupabaseClient.extractErrorMessage(resp, raw)), resp.code());
                        return;
                    }
                    postSuccess(cb, true);
                }
            } catch (Exception e) {
                postError(cb, "تعذر إرسال رابط الاستعادة.", -1);
            }
        });
    }

    public String buildPkceAuthorizeUrl(String provider) {
        String verifier = PkceUtils.generateCodeVerifier();
        String challenge = PkceUtils.generateCodeChallenge(verifier);
        client.tokens().savePkceVerifier(verifier);
        return client.config().getSupabaseUrl()
                + "/auth/v1/authorize?provider=" + Uri.encode(provider)
                + "&redirect_to=" + Uri.encode(REDIRECT_URI)
                + "&code_challenge=" + Uri.encode(challenge)
                + "&code_challenge_method=S256";
    }

    public void exchangePkceCode(String authCode, ResultCallback<SecureTokenStore.StoredAccount> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            String verifier = client.tokens().consumePkceVerifier();
            if (verifier == null || verifier.isEmpty()) {
                postError(cb, "انتهت جلسة PKCE. أعد المحاولة.", 400);
                return;
            }
            try {
                JSONObject payload = new JSONObject();
                payload.put("auth_code", authCode);
                payload.put("code_verifier", verifier);

                Request req = new Request.Builder()
                        .url(client.config().getSupabaseUrl() + "/auth/v1/token?grant_type=pkce")
                        .addHeader("apikey", client.config().getSupabaseAnonKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE))
                        .build();

                try (Response resp = client.http().newCall(req).execute()) {
                    String raw = resp.body() != null ? resp.body().string() : "";
                    if (!resp.isSuccessful()) {
                        postError(cb, mapAuthError(SupabaseClient.extractErrorMessage(resp, raw)), resp.code());
                        return;
                    }
                    postSuccess(cb, parseSessionAndSave(raw, true));
                }
            } catch (Exception e) {
                postError(cb, "تعذر إكمال تسجيل الدخول الخارجي.", -1);
            }
        });
    }

    public boolean refreshSessionSync() {
        SecureTokenStore.StoredAccount acc = client.tokens().getActiveAccount();
        if (acc == null || acc.refreshToken == null || acc.refreshToken.isEmpty()) return false;
        try {
            JSONObject payload = new JSONObject();
            payload.put("refresh_token", acc.refreshToken);
            Request req = new Request.Builder()
                    .url(client.config().getSupabaseUrl() + "/auth/v1/token?grant_type=refresh_token")
                    .addHeader("apikey", client.config().getSupabaseAnonKey())
                    .addHeader("Content-Type", "application/json")
                    .post(RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE))
                    .build();
            try (Response resp = client.http().newCall(req).execute()) {
                String raw = resp.body() != null ? resp.body().string() : "";
                if (!resp.isSuccessful()) return false;
                parseSessionAndSave(raw, client.tokens().isRememberEnabled());
                return true;
            }
        } catch (Exception e) {
            return false;
        }
    }

    public void updatePassword(String newPassword, ResultCallback<Boolean> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("password", newPassword);
                RequestBody body = RequestBody.create(payload.toString(), SupabaseClient.JSON_MEDIA_TYPE);
                Request req = client.baseRequest("/auth/v1/user").put(body).build();
                try (Response resp = client.executeWithRefresh(req, body, "PUT")) {
                    String raw = resp.body() != null ? resp.body().string() : "";
                    if (!resp.isSuccessful()) {
                        postError(cb, mapAuthError(SupabaseClient.extractErrorMessage(resp, raw)), resp.code());
                        return;
                    }
                    postSuccess(cb, true);
                }
            } catch (Exception e) {
                postError(cb, "تعذر تحديث كلمة المرور.", -1);
            }
        });
    }

    public void signOut(boolean globalOthers, ResultCallback<Boolean> cb) {
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                String scope = globalOthers ? "others" : "local";
                RequestBody empty = RequestBody.create("", SupabaseClient.JSON_MEDIA_TYPE);
                Request req = client.baseRequest("/auth/v1/logout?scope=" + scope).post(empty).build();
                try (Response resp = client.http().newCall(req).execute()) {
                    if (!globalOthers) {
                        client.tokens().removeActiveAccount();
                    }
                    postSuccess(cb, resp.isSuccessful() || !globalOthers);
                }
            } catch (Exception e) {
                if (!globalOthers) client.tokens().removeActiveAccount();
                postSuccess(cb, true);
            }
        });
    }

    private SecureTokenStore.StoredAccount parseSessionAndSave(String rawJson, boolean remember) throws Exception {
        JSONObject o = new JSONObject(rawJson);
        JSONObject user = o.optJSONObject("user");
        SecureTokenStore.StoredAccount acc = new SecureTokenStore.StoredAccount();
        acc.accessToken = o.optString("access_token");
        acc.refreshToken = o.optString("refresh_token");
        long expiresIn = o.optLong("expires_in", 3600);
        acc.expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + expiresIn;
        if (user != null) {
            acc.userId = user.optString("id");
            acc.email = user.optString("email");
            JSONObject meta = user.optJSONObject("user_metadata");
            if (meta != null) {
                acc.username = meta.optString("username", "");
                acc.fullName = meta.optString("full_name", "");
            }
        }
        client.tokens().saveSession(acc, remember);
        return acc;
    }

    private String mapAuthError(String msg) {
        if (msg == null) return "حدث خطأ غير متوقع.";
        String low = msg.toLowerCase();
        if (low.contains("invalid login")) return "البريد الإلكتروني أو كلمة المرور غير صحيحة.";
        if (low.contains("email not confirmed")) return "يجب تأكيد بريدك الإلكتروني عبر رمز التحقق أولاً.";
        if (low.contains("already registered")) return "هذا البريد الإلكتروني مسجل مسبقاً.";
        if (low.contains("expired") || low.contains("otp")) return "رمز التحقق غير صحيح أو منتهي الصلاحية.";
        return msg;
    }

    private <T> void postSuccess(ResultCallback<T> cb, T data) {
        AppExecutors.getInstance().postMain(() -> cb.onSuccess(data));
    }

    private <T> void postError(ResultCallback<T> cb, String msg, int code) {
        AppExecutors.getInstance().postMain(() -> cb.onError(msg, code));
    }
}
