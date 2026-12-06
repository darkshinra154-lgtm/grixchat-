package com.darkshinra.amdarkchat.ui.screens;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.darkshinra.amdarkchat.data.repositories.ChatRepository;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;

public class GroupInfoActivity extends AppCompatActivity {
    private String conversationId;
    private ChatRepository repo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_info);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_group_info));

        conversationId = getIntent().getStringExtra("conversation_id");
        String title = getIntent().getStringExtra("chat_title");
        repo = new ChatRepository(this);

        TextView tvTitle = findViewById(R.id.tv_group_title);
        TextView tvDesc = findViewById(R.id.tv_group_desc);
        TextView tvInvite = findViewById(R.id.tv_invite_code);

        tvTitle.setText(title != null ? title : "معلومات المجموعة");
        tvDesc.setText("إدارة صلاحيات المجموعة، الاستطلاعات، والأحداث المرتبطة بالخادم.");
        tvInvite.setText("معرف الدعوة: amdarkchat://group/" + conversationId);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_create_poll).setOnClickListener(v -> promptPoll());
        findViewById(R.id.btn_create_event).setOnClickListener(v -> promptEvent());
        findViewById(R.id.btn_leave_group).setOnClickListener(v -> finish());
    }

    private void promptPoll() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(36, 16, 36, 8);
        EditText etQ = new EditText(this);
        etQ.setHint("سؤال الاستطلاع");
        EditText etOpts = new EditText(this);
        etOpts.setHint("الخيارات مفصولة بفاصلة (مثال: نعم, لا)");
        layout.addView(etQ);
        layout.addView(etOpts);

        new AlertDialog.Builder(this)
                .setTitle(R.string.title_create_poll)
                .setView(layout)
                .setPositiveButton("نشر", (d, w) -> {
                    String body = "📊 استطلاع: " + etQ.getText().toString().trim() + "\nالخيارات: " + etOpts.getText().toString().trim();
                    repo.sendTextMessage(conversationId, body, null, new ResultCallback<com.darkshinra.amdarkchat.data.models.Message>() {
                        @Override public void onSuccess(com.darkshinra.amdarkchat.data.models.Message data) {
                            Toast.makeText(GroupInfoActivity.this, "تم نشر الاستطلاع", Toast.LENGTH_SHORT).show();
                        }
                        @Override public void onError(String m, int c) {}
                    });
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void promptEvent() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(36, 16, 36, 8);
        EditText etTitle = new EditText(this);
        etTitle.setHint("عنوان الحدث");
        EditText etTime = new EditText(this);
        etTime.setHint("الموعد والمكان/الرابط");
        layout.addView(etTitle);
        layout.addView(etTime);

        new AlertDialog.Builder(this)
                .setTitle(R.string.title_create_event)
                .setView(layout)
                .setPositiveButton("إنشاء", (d, w) -> {
                    String body = "📅 حدث: " + etTitle.getText().toString().trim() + "\n🕒 " + etTime.getText().toString().trim();
                    repo.sendTextMessage(conversationId, body, null, new ResultCallback<com.darkshinra.amdarkchat.data.models.Message>() {
                        @Override public void onSuccess(com.darkshinra.amdarkchat.data.models.Message data) {
                            Toast.makeText(GroupInfoActivity.this, "تم إنشاء الحدث", Toast.LENGTH_SHORT).show();
                        }
                        @Override public void onError(String m, int c) {}
                    });
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
