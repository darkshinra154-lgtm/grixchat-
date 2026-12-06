package com.darkshinra.amdarkchat.ui.screens;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.models.Message;
import com.darkshinra.amdarkchat.data.repositories.ChatRepository;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.ui.adapters.MessageAdapter;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;

import java.util.List;

public class ChannelDetailActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_channel_detail);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_channel_detail));

        String title = getIntent().getStringExtra("channel_title");
        String convId = getIntent().getStringExtra("conversation_id");
        ((TextView) findViewById(R.id.tv_channel_header)).setText(title != null ? title : getString(R.string.title_channels));
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(this).getActiveAccount();
        String uid = acc != null ? acc.userId : "";
        RecyclerView rv = findViewById(R.id.rv_channel_posts);
        MessageAdapter adapter = new MessageAdapter(uid, new MessageAdapter.Listener() {
            @Override public void onMessageLongClick(Message m) {}
            @Override public void onMediaClick(Message m) {}
        });
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        if (convId != null && !convId.isEmpty()) {
            new ChatRepository(this).loadMessages(convId, 30, 0, new ResultCallback<List<Message>>() {
                @Override public void onSuccess(List<Message> data) { adapter.submitList(data); }
                @Override public void onError(String message, int httpCode) {
                    Toast.makeText(ChannelDetailActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }
}
