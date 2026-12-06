package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.models.UserProfile;
import com.darkshinra.amdarkchat.data.repositories.ChatRepository;
import com.darkshinra.amdarkchat.ui.adapters.UserSearchAdapter;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;

import java.util.List;

public class UserSearchActivity extends AppCompatActivity {
    private ChatRepository repo;
    private UserSearchAdapter adapter;
    private ProgressBar progress;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_search);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_user_search));

        repo = new ChatRepository(this);
        progress = findViewById(R.id.progress_search);
        tvEmpty = findViewById(R.id.tv_search_empty);
        EditText etQuery = findViewById(R.id.et_search_query);
        RecyclerView rv = findViewById(R.id.rv_search_results);

        adapter = new UserSearchAdapter(user -> openDirectChat(user));
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        etQuery.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s.toString().trim();
                if (q.length() >= 2) performSearch(q);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void performSearch(String q) {
        progress.setVisibility(View.VISIBLE);
        repo.searchUsers(q, new ResultCallback<List<UserProfile>>() {
            @Override
            public void onSuccess(List<UserProfile> data) {
                progress.setVisibility(View.GONE);
                adapter.submitList(data);
                tvEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
                if (data.isEmpty()) tvEmpty.setText("لم يتم العثور على مستخدمين مطابقين.");
            }

            @Override
            public void onError(String message, int httpCode) {
                progress.setVisibility(View.GONE);
                Toast.makeText(UserSearchActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openDirectChat(UserProfile user) {
        progress.setVisibility(View.VISIBLE);
        repo.startDirectChat(user.id, new ResultCallback<String>() {
            @Override
            public void onSuccess(String convId) {
                progress.setVisibility(View.GONE);
                Intent i = new Intent(UserSearchActivity.this, ChatActivity.class);
                i.putExtra("conversation_id", convId);
                i.putExtra("chat_title", user.fullName != null && !user.fullName.isEmpty() ? user.fullName : user.username);
                i.putExtra("chat_type", "direct");
                i.putExtra("other_user_id", user.id);
                startActivity(i);
                finish();
            }

            @Override
            public void onError(String message, int httpCode) {
                progress.setVisibility(View.GONE);
                Toast.makeText(UserSearchActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
