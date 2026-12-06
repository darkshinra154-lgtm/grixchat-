package com.darkshinra.amdarkchat.ui.screens;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.R;

public class StatusViewerActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_status_viewer);
        View root = findViewById(R.id.root_status_viewer);
        InsetUtils.enableEdgeToEdge(this, root);

        String author = getIntent().getStringExtra("author");
        String text = getIntent().getStringExtra("text");
        String bg = getIntent().getStringExtra("bg_color");
        String exp = getIntent().getStringExtra("expires_at");

        if (bg != null && bg.startsWith("#")) {
            try { root.setBackgroundColor(Color.parseColor(bg)); } catch (Exception ignored) {}
        }

        ((TextView) findViewById(R.id.tv_viewer_author)).setText(author != null ? author : "حالة");
        ((TextView) findViewById(R.id.tv_viewer_content)).setText(text != null ? text : "");
        ((TextView) findViewById(R.id.tv_viewer_expiry)).setText(exp != null ? "تنتهي تلقائياً في: " + exp : "");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
    }
}
