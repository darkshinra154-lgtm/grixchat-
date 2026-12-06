package com.darkshinra.amdarkchat.ui.screens;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.models.DeviceSession;
import com.darkshinra.amdarkchat.data.remote.SupabaseRestService;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.R;

import java.util.ArrayList;
import java.util.List;

public class DevicesSessionsActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_devices_sessions);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_devices));
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        RecyclerView rv = findViewById(R.id.rv_devices);
        rv.setLayoutManager(new LinearLayoutManager(this));
        List<DeviceSession> list = new ArrayList<>();

        RecyclerView.Adapter<RecyclerView.ViewHolder> adapter = new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @NonNull
            @Override
            public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                View v = LayoutInflater.from(parent.getContext()).inflate(android.R.layout.simple_list_item_2, parent, false);
                return new RecyclerView.ViewHolder(v) {};
            }

            @Override
            public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
                DeviceSession d = list.get(position);
                TextView t1 = holder.itemView.findViewById(android.R.id.text1);
                TextView t2 = holder.itemView.findViewById(android.R.id.text2);
                t1.setTextColor(getColor(R.color.text_primary));
                t2.setTextColor(getColor(R.color.text_secondary));
                t1.setText(d.deviceName + " (" + d.platform + ")");
                t2.setText("آخر نشاط: " + d.lastActiveAt);
            }

            @Override
            public int getItemCount() {
                return list.size();
            }
        };
        rv.setAdapter(adapter);

        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(this).getActiveAccount();
        if (acc != null) {
            AppExecutors.getInstance().networkIO().execute(() -> {
                try {
                    List<DeviceSession> fetched = new SupabaseRestService(this).fetchMyDevices(acc.userId);
                    runOnUiThread(() -> {
                        list.clear();
                        list.addAll(fetched);
                        adapter.notifyDataSetChanged();
                    });
                } catch (Exception ignored) {}
            });
        }
    }
}
