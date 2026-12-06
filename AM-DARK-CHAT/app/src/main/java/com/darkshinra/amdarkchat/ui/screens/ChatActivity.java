package com.darkshinra.amdarkchat.ui.screens;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.local.AppConfigStore;
import com.darkshinra.amdarkchat.data.local.LocalCacheDbHelper;
import com.darkshinra.amdarkchat.data.models.Message;
import com.darkshinra.amdarkchat.data.remote.SupabaseRestService;
import com.darkshinra.amdarkchat.data.repositories.ChatRepository;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.services.realtime.SupabaseRealtimeClient;
import com.darkshinra.amdarkchat.ui.adapters.MessageAdapter;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class ChatActivity extends AppCompatActivity implements SupabaseRealtimeClient.Listener {
    private String conversationId;
    private String chatTitle;
    private String chatType;
    private String otherUserId;
    private String myUserId;
    private String replyToId = null;

    private ChatRepository repo;
    private SupabaseRestService restService;
    private SupabaseRealtimeClient realtime;
    private MessageAdapter adapter;
    private final List<Message> messages = new ArrayList<>();

    private RecyclerView rvMessages;
    private EditText etMessage;
    private TextView tvSubtitle, tvReplyPreview, tvPinned;
    private View barReply, bannerPinned;
    private FloatingActionButton btnSendOrVoice;

    private MediaRecorder voiceRecorder;
    private File voiceFile;
    private boolean isRecordingVoice = false;
    private Uri pendingCameraUri;
    private boolean pendingViewOnce = false;

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) uploadUriMedia(uri, "image", pendingViewOnce);
                pendingViewOnce = false;
            });

    private final ActivityResultLauncher<String[]> docPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) uploadUriMedia(uri, "file", false);
            });

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && pendingCameraUri != null) {
                    uploadUriMedia(pendingCameraUri, "image", false);
                }
            });

    private final ActivityResultLauncher<String> cameraPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) launchCameraCapture();
                else Toast.makeText(this, "صلاحية الكاميرا مطلوبة لالتقاط صورة.", Toast.LENGTH_SHORT).show();
            });

    private final ActivityResultLauncher<String> audioPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) toggleVoiceRecording();
                else Toast.makeText(this, "صلاحية الميكروفون مطلوبة لتسجيل صوت.", Toast.LENGTH_SHORT).show();
            });

    private final ActivityResultLauncher<String> locationPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) shareCurrentLocation();
                else Toast.makeText(this, "صلاحية الموقع مطلوبة لمشاركة الموقع.", Toast.LENGTH_SHORT).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_chat));

        conversationId = getIntent().getStringExtra("conversation_id");
        chatTitle = getIntent().getStringExtra("chat_title");
        chatType = getIntent().getStringExtra("chat_type");
        otherUserId = getIntent().getStringExtra("other_user_id");

        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(this).getActiveAccount();
        if (acc == null || conversationId == null) {
            finish();
            return;
        }
        myUserId = acc.userId;
        repo = new ChatRepository(this);
        restService = new SupabaseRestService(this);
        realtime = new SupabaseRealtimeClient(this, this);

        TextView tvTitle = findViewById(R.id.tv_chat_title);
        tvSubtitle = findViewById(R.id.tv_chat_subtitle);
        rvMessages = findViewById(R.id.rv_messages);
        etMessage = findViewById(R.id.et_message);
        barReply = findViewById(R.id.bar_reply_preview);
        tvReplyPreview = findViewById(R.id.tv_reply_preview);
        bannerPinned = findViewById(R.id.banner_pinned);
        tvPinned = findViewById(R.id.tv_pinned_text);
        btnSendOrVoice = findViewById(R.id.btn_send_or_voice);

        tvTitle.setText(chatTitle != null ? chatTitle : "محادثة");
        tvSubtitle.setText("group".equals(chatType) ? "مجموعة" : "متصل عبر Supabase Realtime");

        adapter = new MessageAdapter(myUserId, new MessageAdapter.Listener() {
            @Override
            public void onMessageLongClick(Message m) {
                showMessageContextMenu(m);
            }

            @Override
            public void onMediaClick(Message m) {
                openMediaMessage(m);
            }
        });
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        rvMessages.setAdapter(adapter);

        String draft = LocalCacheDbHelper.getInstance(this).getDraft(conversationId);
        if (!draft.isEmpty()) etMessage.setText(draft);
        updateComposerIcon();

        etMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateComposerIcon();
                sendTypingSignal();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_cancel_reply).setOnClickListener(v -> clearReply());
        findViewById(R.id.btn_attach).setOnClickListener(v -> showAttachOptions());
        findViewById(R.id.btn_camera_msg).setOnClickListener(v -> checkCameraAndLaunch());
        findViewById(R.id.btn_audio_call).setOnClickListener(v -> launchCall("audio"));
        findViewById(R.id.btn_video_call).setOnClickListener(v -> launchCall("video"));
        findViewById(R.id.btn_chat_more).setOnClickListener(this::showChatMenu);
        findViewById(R.id.layout_header_info).setOnClickListener(v -> {
            if ("group".equals(chatType)) {
                Intent i = new Intent(this, GroupInfoActivity.class);
                i.putExtra("conversation_id", conversationId);
                i.putExtra("chat_title", chatTitle);
                startActivity(i);
            }
        });

        btnSendOrVoice.setOnClickListener(v -> {
            String txt = etMessage.getText() != null ? etMessage.getText().toString().trim() : "";
            if (!txt.isEmpty()) {
                sendText(txt);
            } else {
                checkAudioAndRecord();
            }
        });

        loadMessages();
    }

    @Override
    protected void onStart() {
        super.onStart();
        realtime.connectToConversation(conversationId);
    }

    @Override
    protected void onStop() {
        realtime.disconnect();
        if (etMessage.getText() != null) {
            LocalCacheDbHelper.getInstance(this).saveDraft(conversationId, etMessage.getText().toString());
        }
        stopVoiceRecorderSafe();
        super.onStop();
    }

    private void updateComposerIcon() {
        String txt = etMessage.getText() != null ? etMessage.getText().toString().trim() : "";
        btnSendOrVoice.setImageResource(txt.isEmpty() ? R.drawable.ic_mic_24 : R.drawable.ic_send_24);
    }

    private void loadMessages() {
        repo.loadMessages(conversationId, 40, 0, new ResultCallback<List<Message>>() {
            @Override
            public void onSuccess(List<Message> data) {
                messages.clear();
                messages.addAll(data);
                adapter.submitList(new ArrayList<>(messages));
                if (!messages.isEmpty()) {
                    rvMessages.scrollToPosition(messages.size() - 1);
                    updatePinnedBanner();
                }
            }

            @Override
            public void onError(String message, int httpCode) {
                Toast.makeText(ChatActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updatePinnedBanner() {
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i).isPinned) {
                bannerPinned.setVisibility(View.VISIBLE);
                tvPinned.setText(messages.get(i).body);
                return;
            }
        }
        bannerPinned.setVisibility(View.GONE);
    }

    private void sendText(String text) {
        etMessage.setText("");
        LocalCacheDbHelper.getInstance(this).saveDraft(conversationId, "");
        String reply = replyToId;
        clearReply();

        repo.sendTextMessage(conversationId, text, reply, new ResultCallback<Message>() {
            @Override
            public void onSuccess(Message msg) {
                upsertLocalMessage(msg);
            }

            @Override
            public void onError(String message, int httpCode) {
                Toast.makeText(ChatActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void upsertLocalMessage(Message msg) {
        for (int i = 0; i < messages.size(); i++) {
            Message existing = messages.get(i);
            if (msg.clientMsgId != null && msg.clientMsgId.equals(existing.clientMsgId)) {
                messages.set(i, msg);
                adapter.submitList(new ArrayList<>(messages));
                return;
            }
        }
        messages.add(msg);
        adapter.submitList(new ArrayList<>(messages));
        rvMessages.scrollToPosition(messages.size() - 1);
    }

    private void showAttachOptions() {
        String[] opts = {
                "صورة من المعرض (Photo Picker)",
                "صورة عرض لمرة واحدة (View Once)",
                "مستند أو ملف (SAF)",
                "مشاركة الموقع الحالي"
        };
        new AlertDialog.Builder(this)
                .setTitle("إرفاق في المحادثة")
                .setItems(opts, (d, which) -> {
                    if (which == 0) {
                        pendingViewOnce = false;
                        photoPicker.launch(new PickVisualMediaRequest.Builder()
                                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageAndVideo.INSTANCE)
                                .build());
                    } else if (which == 1) {
                        pendingViewOnce = true;
                        photoPicker.launch(new PickVisualMediaRequest.Builder()
                                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                                .build());
                    } else if (which == 2) {
                        docPicker.launch(new String[]{"*/*"});
                    } else if (which == 3) {
                        checkLocationAndShare();
                    }
                })
                .show();
    }

    private void checkCameraAndLaunch() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCameraCapture();
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCameraCapture() {
        try {
            File camDir = new File(getCacheDir(), "camera");
            if (!camDir.exists()) //noinspection ResultOfMethodCallIgnored
                camDir.mkdirs();
            File photo = File.createTempFile("cam_", ".jpg", camDir);
            pendingCameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photo);
            cameraLauncher.launch(pendingCameraUri);
        } catch (Exception e) {
            Toast.makeText(this, "تعذر فتح الكاميرا.", Toast.LENGTH_SHORT).show();
        }
    }

    private void checkAudioAndRecord() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            toggleVoiceRecording();
        } else {
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void toggleVoiceRecording() {
        if (!isRecordingVoice) {
            try {
                File dir = new File(getFilesDir(), "voice");
                if (!dir.exists()) //noinspection ResultOfMethodCallIgnored
                    dir.mkdirs();
                voiceFile = new File(dir, "vn_" + System.currentTimeMillis() + ".m4a");
                voiceRecorder = new MediaRecorder();
                voiceRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
                voiceRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                voiceRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                voiceRecorder.setOutputFile(voiceFile.getAbsolutePath());
                voiceRecorder.prepare();
                voiceRecorder.start();
                isRecordingVoice = true;
                Toast.makeText(this, "جارٍ تسجيل رسالة صوتية... اضغط مرة أخرى للإرسال", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "تعذر بدء التسجيل الصوتي.", Toast.LENGTH_SHORT).show();
            }
        } else {
            stopVoiceRecorderSafe();
            if (voiceFile != null && voiceFile.exists()) {
                AppExecutors.getInstance().diskIO().execute(() -> {
                    byte[] bytes = readFileBytes(voiceFile);
                    if (bytes != null) {
                        boolean hd = AppConfigStore.getInstance(this).isHdMediaDefault();
                        repo.uploadAndSendMedia(conversationId, bytes, voiceFile.getName(), "audio/mp4",
                                "voice_note", "رسالة صوتية", hd, false, new ResultCallback<Message>() {
                                    @Override public void onSuccess(Message data) { upsertLocalMessage(data); }
                                    @Override public void onError(String m, int c) { Toast.makeText(ChatActivity.this, m, Toast.LENGTH_SHORT).show(); }
                                });
                    }
                });
            }
        }
    }

    private void stopVoiceRecorderSafe() {
        isRecordingVoice = false;
        if (voiceRecorder != null) {
            try { voiceRecorder.stop(); } catch (Exception ignored) {}
            try { voiceRecorder.release(); } catch (Exception ignored) {}
            voiceRecorder = null;
        }
    }

    private void checkLocationAndShare() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            shareCurrentLocation();
        } else {
            locationPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    private void shareCurrentLocation() {
        try {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            Location loc = lm != null ? lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) : null;
            if (loc == null && lm != null) loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (loc == null) {
                Toast.makeText(this, "تعذر تحديد الموقع الحالي. فعّل GPS وأعد المحاولة.", Toast.LENGTH_SHORT).show();
                return;
            }
            String mapsUrl = "https://maps.google.com/?q=" + loc.getLatitude() + "," + loc.getLongitude();
            sendText("📍 موقعي الحالي:\n" + mapsUrl);
        } catch (SecurityException se) {
            Toast.makeText(this, "صلاحية الموقع غير متاحة.", Toast.LENGTH_SHORT).show();
        }
    }

    private void uploadUriMedia(Uri uri, String msgType, boolean viewOnce) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is == null) return;
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int r;
                while ((r = is.read(buf)) != -1) bos.write(buf, 0, r);
                byte[] data = bos.toByteArray();
                String mime = getContentResolver().getType(uri);
                if (mime == null) mime = "application/octet-stream";
                boolean hd = AppConfigStore.getInstance(this).isHdMediaDefault();
                String fileName = "upload_" + System.currentTimeMillis();
                repo.uploadAndSendMedia(conversationId, data, fileName, mime,
                        viewOnce ? "view_once_image" : msgType, "", hd, viewOnce,
                        new ResultCallback<Message>() {
                            @Override public void onSuccess(Message data) { upsertLocalMessage(data); }
                            @Override public void onError(String m, int c) { Toast.makeText(ChatActivity.this, m, Toast.LENGTH_SHORT).show(); }
                        });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "تعذر قراءة الملف المحدد.", Toast.LENGTH_SHORT).show());
            }
        });
    }

    private byte[] readFileBytes(File f) {
        try (FileInputStream fis = new FileInputStream(f); ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int r;
            while ((r = fis.read(buf)) != -1) bos.write(buf, 0, r);
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private void openMediaMessage(Message m) {
        if (m.mediaPath == null || m.mediaPath.isEmpty()) return;
        AppExecutors.getInstance().networkIO().execute(() -> {
            try {
                String signed = restService.createSignedUrl("chat-media", m.mediaPath, 120);
                runOnUiThread(() -> {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(signed));
                    startActivity(i);
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "تعذر فتح المرفق.", Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void showMessageContextMenu(Message m) {
        boolean isMine = myUserId.equals(m.senderId);
        List<String> opts = new ArrayList<>();
        opts.add("رد / اقتباس");
        opts.add("تفاعل 👍 ❤️ 😂 🔥");
        opts.add("حفظ بنجمة ★");
        opts.add("نسخ النص");
        if (isMine && (m.deletedForAllAt == null || m.deletedForAllAt.isEmpty())) {
            opts.add("تعديل الرسالة");
            opts.add("حذف لدى الجميع");
        }

        new AlertDialog.Builder(this)
                .setItems(opts.toArray(new String[0]), (d, which) -> {
                    String chosen = opts.get(which);
                    if (chosen.startsWith("رد")) {
                        replyToId = m.id;
                        barReply.setVisibility(View.VISIBLE);
                        tvReplyPreview.setText("الرد على: " + m.body);
                    } else if (chosen.startsWith("تفاعل")) {
                        pickReaction(m);
                    } else if (chosen.startsWith("حفظ")) {
                        AppExecutors.getInstance().networkIO().execute(() -> {
                            try {
                                restService.starMessage(m.id, myUserId);
                                m.isStarred = true;
                                runOnUiThread(() -> adapter.notifyDataSetChanged());
                            } catch (Exception ignored) {}
                        });
                    } else if (chosen.startsWith("نسخ")) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("msg", m.body));
                        Toast.makeText(this, "تم النسخ", Toast.LENGTH_SHORT).show();
                    } else if (chosen.startsWith("تعديل")) {
                        promptEditMessage(m);
                    } else if (chosen.startsWith("حذف")) {
                        AppExecutors.getInstance().networkIO().execute(() -> {
                            try {
                                restService.deleteMessageForEveryone(m.id);
                                m.deletedForAllAt = "deleted";
                                runOnUiThread(() -> adapter.notifyDataSetChanged());
                            } catch (Exception ignored) {}
                        });
                    }
                })
                .show();
    }

    private void pickReaction(Message m) {
        String[] emojis = {"👍", "❤️", "😂", "🔥", "👏", "😮"};
        new AlertDialog.Builder(this)
                .setTitle("اختر تفاعلاً")
                .setItems(emojis, (d, i) -> {
                    String em = emojis[i];
                    AppExecutors.getInstance().networkIO().execute(() -> {
                        try {
                            restService.upsertReaction(m.id, myUserId, em);
                            m.reactionsSummary = em;
                            runOnUiThread(() -> adapter.notifyDataSetChanged());
                        } catch (Exception ignored) {}
                    });
                })
                .show();
    }

    private void promptEditMessage(Message m) {
        EditText input = new EditText(this);
        input.setText(m.body);
        new AlertDialog.Builder(this)
                .setTitle("تعديل الرسالة")
                .setView(input)
                .setPositiveButton("حفظ", (d, w) -> {
                    String newBody = input.getText().toString().trim();
                    if (!newBody.isEmpty()) {
                        AppExecutors.getInstance().networkIO().execute(() -> {
                            try {
                                restService.editMessage(m.id, newBody);
                                m.body = newBody;
                                m.editedAt = "edited";
                                runOnUiThread(() -> adapter.notifyDataSetChanged());
                            } catch (Exception ignored) {}
                        });
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void showChatMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        if ("group".equals(chatType)) {
            popup.getMenu().add(0, 1, 0, "معلومات المجموعة والاستطلاعات");
        }
        if (otherUserId != null && !otherUserId.isEmpty()) {
            popup.getMenu().add(0, 2, 1, "حظر المستخدم");
        }
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                Intent i = new Intent(this, GroupInfoActivity.class);
                i.putExtra("conversation_id", conversationId);
                i.putExtra("chat_title", chatTitle);
                startActivity(i);
                return true;
            } else if (item.getItemId() == 2) {
                AppExecutors.getInstance().networkIO().execute(() -> {
                    try {
                        restService.blockUser(myUserId, otherUserId, "user_action");
                        runOnUiThread(() -> {
                            Toast.makeText(this, "تم حظر المستخدم.", Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    } catch (Exception ignored) {}
                });
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void launchCall(String callType) {
        Intent i = new Intent(this, CallActivity.class);
        i.putExtra("conversation_id", conversationId);
        i.putExtra("call_type", callType);
        i.putExtra("peer_name", chatTitle);
        i.putExtra("mode", "group".equals(chatType) ? "sfu_livekit" : "p2p_webrtc");
        startActivity(i);
    }

    private void clearReply() {
        replyToId = null;
        barReply.setVisibility(View.GONE);
    }

    private void sendTypingSignal() {
        try {
            JSONObject o = new JSONObject();
            o.put("user_id", myUserId);
            o.put("typing", true);
            realtime.sendBroadcast("typing", o);
        } catch (Exception ignored) {}
    }

    @Override
    public void onPostgresInsert(String table, JSONObject record) {
        if ("messages".equals(table)) {
            Message incoming = Message.fromJson(record);
            upsertLocalMessage(incoming);
        }
    }

    @Override
    public void onBroadcastEvent(String event, JSONObject payload) {
        if ("typing".equals(event)) {
            String uid = payload.optString("user_id");
            if (!myUserId.equals(uid)) {
                tvSubtitle.setText("يكتب الآن...");
                tvSubtitle.postDelayed(() -> tvSubtitle.setText("متصل عبر Supabase Realtime"), 2500);
            }
        }
    }

    @Override
    public void onConnectionStateChanged(boolean connected) {
        tvSubtitle.setText(connected ? "متصل عبر Supabase Realtime" : "جارٍ إعادة الاتصال...");
    }
}
