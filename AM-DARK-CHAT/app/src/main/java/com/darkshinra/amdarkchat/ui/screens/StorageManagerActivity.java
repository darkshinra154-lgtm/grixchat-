package com.darkshinra.amdarkchat.ui.screens;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.darkshinra.amdarkchat.data.local.LocalCacheDbHelper;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.R;

import java.io.File;

public class StorageManagerActivity extends AppCompatActivity {
    private TextView tvSummary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_storage_manager);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_storage));
        tvSummary = findViewById(R.id.tv_storage_summary);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_clear_media_cache).setOnClickListener(v -> clearCache());
        refreshSummary();
    }

    private void refreshSummary() {
        AppExecutors.getInstance().diskIO().execute(() -> {
            long dbBytes = LocalCacheDbHelper.getInstance(this).getTotalCachedMediaBytes();
            long diskBytes = dirSize(new File(getCacheDir(), "img_cache"));
            long totalMb = (dbBytes + diskBytes) / (1024 * 1024);
            runOnUiThread(() -> tvSummary.setText(
                    "مساحة الوسائط المرجعية: " + (dbBytes / 1024) + " KB\n"
                            + "ذاكرة الصور المؤقتة: " + (diskBytes / 1024) + " KB\n"
                            + "الإجمالي التقريبي: " + totalMb + " MB"));
        });
    }

    private void clearCache() {
        AppExecutors.getInstance().diskIO().execute(() -> {
            deleteRecursive(new File(getCacheDir(), "img_cache"));
            LocalCacheDbHelper.getInstance(this).clearConversationMediaMetadata(null);
            runOnUiThread(() -> {
                Toast.makeText(this, "تم مسح الوسائط المؤقتة مع الاحتفاظ بسجل النصوص.", Toast.LENGTH_SHORT).show();
                refreshSummary();
            });
        });
    }

    private long dirSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        long sum = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) sum += f.isDirectory() ? dirSize(f) : f.length();
        }
        return sum;
    }

    private void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) for (File c : children) deleteRecursive(c);
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
