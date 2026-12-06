package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.models.UserProfile;
import com.darkshinra.amdarkchat.data.remote.SupabaseRestService;
import com.darkshinra.amdarkchat.data.repositories.ChatRepository;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.ui.adapters.UserSearchAdapter;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

public class CreateGroupActivity extends AppCompatActivity {
    private final List<String> selectedIds = new ArrayList<>();
    private ChatRepository repo;
    private UserSearchAdapter adapter;
    private TextView tvCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_create_group));

        repo = new ChatRepository(this);
        TextInputEditText etName = findViewById(R.id.et_group_name);
        TextInputEditText etDesc = findViewById(R.id.et_group_desc);
        TextInputEditText etSearch = findViewById(R.id.et_member_search);
        tvCount = findViewById(R.id.tv_selected_count);
        RecyclerView rv = findViewById(R.id.rv_members_picker);

        adapter = new UserSearchAdapter(user -> {
            if (!selectedIds.contains(user.id)) {
                selectedIds.add(user.id);
                Toast.makeText(this, "تمت إضافة @" + user.username, Toast.LENGTH_SHORT).show();
            } else {
                selectedIds.remove(user.id);
                Toast.makeText(this, "تمت إزالة @" + user.username, Toast.LENGTH_SHORT).show();
            }
            tvCount.setText("الأعضاء المحددون: " + selectedIds.size());
        });
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (s.toString().trim().length() >= 2) {
                    repo.searchUsers(s.toString().trim(), new ResultCallback<List<UserProfile>>() {
                        @Override public void onSuccess(List<UserProfile> data) { adapter.submitList(data); }
                        @Override public void onError(String m, int c) {}
                    });
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        findViewById(R.id.btn_create_group).setOnClickListener(v -> {
            String name = etName.getText() != null ? etName.getText().toString().trim() : "";
            String desc = etDesc.getText() != null ? etDesc.getText().toString().trim() : "";
            if (name.isEmpty()) {
                Toast.makeText(this, "أدخل اسم المجموعة.", Toast.LENGTH_SHORT).show();
                return;
            }
            SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(this).getActiveAccount();
            if (acc == null) return;
            AppExecutors.getInstance().networkIO().execute(() -> {
                try {
                    String convId = new SupabaseRestService(this).createGroup(acc.userId, name, desc, selectedIds);
                    runOnUiThread(() -> {
                        Intent i = new Intent(this, ChatActivity.class);
                        i.putExtra("conversation_id", convId);
                        i.putExtra("chat_title", name);
                        i.putExtra("chat_type", "group");
                        startActivity(i);
                        finish();
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show());
                }
            });
        });
    }
}
