package com.darkshinra.amdarkchat.ui.screens;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.darkshinra.amdarkchat.data.repositories.SocialRepository;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;

public class StatusEditorActivity extends AppCompatActivity {
    private static final String[] COLORS = {"#0F222D", "#005C4B", "#2D1E3E", "#3B1D2A", "#1C2B1E"};
    private int colorIdx = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_status_editor);
        View root = findViewById(R.id.root_status_editor);
        InsetUtils.enableEdgeToEdge(this, root);

        EditText etText = findViewById(R.id.et_status_text);
        Spinner spAudience = findViewById(R.id.sp_audience);
        String[] labels = {"جهات الاتصال فقط", "الجميع", "استثناء أشخاص", "مشاركة مع محددين"};
        String[] codes = {"contacts", "everyone", "except", "only"};
        spAudience.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_cycle_bg).setOnClickListener(v -> {
            colorIdx = (colorIdx + 1) % COLORS.length;
            root.setBackgroundColor(Color.parseColor(COLORS[colorIdx]));
        });

        findViewById(R.id.btn_publish_status).setOnClickListener(v -> {
            String txt = etText.getText().toString().trim();
            if (txt.isEmpty()) {
                Toast.makeText(this, "اكتب نص الحالة أولاً.", Toast.LENGTH_SHORT).show();
                return;
            }
            String aud = codes[spAudience.getSelectedItemPosition()];
            new SocialRepository(this).publishTextStory(txt, COLORS[colorIdx], aud, new ResultCallback<Boolean>() {
                @Override
                public void onSuccess(Boolean data) {
                    Toast.makeText(StatusEditorActivity.this, "تم نشر الحالة لمدة 24 ساعة", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onError(String message, int httpCode) {
                    Toast.makeText(StatusEditorActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            });
        });
    }
}
