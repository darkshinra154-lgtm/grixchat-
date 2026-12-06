package com.darkshinra.amdarkchat.ui.screens;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.darkshinra.amdarkchat.data.models.CallRecord;
import com.darkshinra.amdarkchat.data.repositories.SocialRepository;
import com.darkshinra.amdarkchat.services.calls.CallForegroundService;
import com.darkshinra.amdarkchat.services.realtime.SupabaseRealtimeClient;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;

import org.json.JSONObject;

public class CallActivity extends AppCompatActivity implements SupabaseRealtimeClient.Listener {
    private String conversationId;
    private String callType;
    private String mode;
    private String peerName;
    private boolean isMuted = false;
    private boolean isSpeaker = false;
    private SupabaseRealtimeClient realtime;
    private AudioManager audioManager;
    private TextView tvStatus;

    private final ActivityResultLauncher<String[]> permLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), res -> {
                Boolean mic = res.getOrDefault(Manifest.permission.RECORD_AUDIO, false);
                if (Boolean.TRUE.equals(mic)) {
                    startSignalingAndService();
                } else {
                    Toast.makeText(this, "صلاحية الميكروفون مطلوبة لإجراء المكالمة.", Toast.LENGTH_SHORT).show();
                    finish();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_call);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_call_screen));

        conversationId = getIntent().getStringExtra("conversation_id");
        callType = getIntent().getStringExtra("call_type");
        mode = getIntent().getStringExtra("mode");
        peerName = getIntent().getStringExtra("peer_name");
        if (callType == null) callType = "audio";
        if (mode == null) mode = "p2p_webrtc";

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        tvStatus = findViewById(R.id.tv_call_status);
        ((TextView) findViewById(R.id.tv_call_peer_name)).setText(peerName != null ? peerName : "مكالمة");
        ((TextView) findViewById(R.id.tv_call_mode_badge)).setText(
                "sfu_livekit".equals(mode) ? "LiveKit SFU (مكالمة جماعية)" : "WebRTC P2P (" + callType + ")");

        Button btnMute = findViewById(R.id.btn_toggle_mute);
        Button btnSpeaker = findViewById(R.id.btn_toggle_speaker);
        Button btnHand = findViewById(R.id.btn_raise_hand);

        btnMute.setOnClickListener(v -> {
            isMuted = !isMuted;
            if (audioManager != null) audioManager.setMicrophoneMute(isMuted);
            btnMute.setText(isMuted ? "إلغاء الكتم" : "كتم");
        });

        btnSpeaker.setOnClickListener(v -> {
            isSpeaker = !isSpeaker;
            if (audioManager != null) audioManager.setSpeakerphoneOn(isSpeaker);
            btnSpeaker.setText(isSpeaker ? "سماعة: عام" : "سماعة");
        });

        btnHand.setOnClickListener(v -> {
            if (realtime != null) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("action", "raise_hand");
                    realtime.sendBroadcast("call_reaction", o);
                    Toast.makeText(this, "تم إرسال إشارة رفع اليد", Toast.LENGTH_SHORT).show();
                } catch (Exception ignored) {}
            }
        });

        findViewById(R.id.btn_end_call).setOnClickListener(v -> endCall());

        checkPermissionsAndStart();
    }

    private void checkPermissionsAndStart() {
        boolean needMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED;
        boolean needCam = "video".equals(callType) &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                        != PackageManager.PERMISSION_GRANTED;
        if (needMic || needCam) {
            if ("video".equals(callType)) {
                permLauncher.launch(new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA});
            } else {
                permLauncher.launch(new String[]{Manifest.permission.RECORD_AUDIO});
            }
        } else {
            startSignalingAndService();
        }
    }

    private void startSignalingAndService() {
        Intent svc = new Intent(this, CallForegroundService.class);
        svc.putExtra("peer_name", peerName);
        ContextCompat.startForegroundService(this, svc);

        realtime = new SupabaseRealtimeClient(this, this);
        if (conversationId != null) {
            realtime.connectToConversation(conversationId);
        }

        new SocialRepository(this).startCall(conversationId, callType, mode, new ResultCallback<CallRecord>() {
            @Override
            public void onSuccess(CallRecord data) {
                tvStatus.setText("جارٍ الرنين (معرف الدعوة: " + data.inviteCode + ")");
            }

            @Override
            public void onError(String message, int httpCode) {
                tvStatus.setText("تعذر بدء سجل المكالمة: " + message);
            }
        });
    }

    private void endCall() {
        if (audioManager != null) {
            audioManager.setMicrophoneMute(false);
            audioManager.setSpeakerphoneOn(false);
        }
        if (realtime != null) realtime.disconnect();
        stopService(new Intent(this, CallForegroundService.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        if (realtime != null) realtime.disconnect();
        stopService(new Intent(this, CallForegroundService.class));
        super.onDestroy();
    }

    @Override public void onPostgresInsert(String table, JSONObject record) {}
    @Override public void onBroadcastEvent(String event, JSONObject payload) {
        if ("call_reaction".equals(event)) {
            Toast.makeText(this, "تفاعل أثناء المكالمة ✋", Toast.LENGTH_SHORT).show();
        }
    }
    @Override public void onConnectionStateChanged(boolean connected) {}
}
