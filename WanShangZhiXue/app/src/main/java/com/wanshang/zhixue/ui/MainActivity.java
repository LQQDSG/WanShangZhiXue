package com.wanshang.zhixue.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.wanshang.zhixue.R;
import com.wanshang.zhixue.data.AppPreferences;
import com.wanshang.zhixue.security.SecureKeyStore;
import com.wanshang.zhixue.util.ImageUtils;

public class MainActivity extends AppCompatActivity {

    private SecureKeyStore keyStore;
    private AppPreferences prefs;
    private TextView tvApiStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        keyStore = new SecureKeyStore(this);
        prefs = new AppPreferences(this);
        tvApiStatus = findViewById(R.id.tvApiStatus);

        // Clean leftover temp images at launch to conserve watch storage
        ImageUtils.cleanTempImages(this);

        findViewById(R.id.btnPhotoSolve).setOnClickListener(v -> {
            if (!checkApiKeyConfigured()) return;
            startActivity(new Intent(this, CameraActivity.class));
        });

        findViewById(R.id.btnTextAsk).setOnClickListener(v -> {
            if (!checkApiKeyConfigured()) return;
            startActivity(new Intent(this, ChatActivity.class));
        });

        findViewById(R.id.btnHistory).setOnClickListener(v -> {
            Intent i = new Intent(this, HistoryActivity.class);
            i.putExtra(HistoryActivity.EXTRA_INITIAL_TAB, HistoryActivity.TAB_ALL);
            startActivity(i);
        });

        findViewById(R.id.btnFavorites).setOnClickListener(v -> {
            Intent i = new Intent(this, HistoryActivity.class);
            i.putExtra(HistoryActivity.EXTRA_INITIAL_TAB, HistoryActivity.TAB_FAV);
            startActivity(i);
        });

        findViewById(R.id.btnSettings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (keyStore.hasApiKey()) {
            tvApiStatus.setText(prefs.getModel());
        } else {
            tvApiStatus.setText("未配置Key");
        }
    }

    private boolean checkApiKeyConfigured() {
        if (!keyStore.hasApiKey()) {
            Toast.makeText(this, "请先在【设置】中填写 DeepSeek API Key", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, SettingsActivity.class));
            return false;
        }
        return true;
    }
}
