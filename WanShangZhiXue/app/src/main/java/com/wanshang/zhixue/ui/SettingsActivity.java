package com.wanshang.zhixue.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.wanshang.zhixue.R;
import com.wanshang.zhixue.api.DeepSeekClient;
import com.wanshang.zhixue.data.AppPreferences;
import com.wanshang.zhixue.security.SecureKeyStore;
import com.wanshang.zhixue.util.ImageUtils;

import okhttp3.Call;

public class SettingsActivity extends AppCompatActivity {

    private AppPreferences prefs;
    private SecureKeyStore keyStore;
    private DeepSeekClient apiClient;
    private Call testCall;

    private EditText etApiKey, etBaseUrl, etModel, etMaxTokens;
    private TextView tvTestResult;
    private RadioGroup rgAnswerMode, rgFontSize, rgImageQuality;
    private SwitchCompat swStream, swThinking, swOcrFallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        prefs = new AppPreferences(this);
        keyStore = new SecureKeyStore(this);
        apiClient = new DeepSeekClient();

        etApiKey = findViewById(R.id.etApiKey);
        etBaseUrl = findViewById(R.id.etBaseUrl);
        etModel = findViewById(R.id.etModel);
        etMaxTokens = findViewById(R.id.etMaxTokens);
        tvTestResult = findViewById(R.id.tvTestResult);
        rgAnswerMode = findViewById(R.id.rgAnswerMode);
        rgFontSize = findViewById(R.id.rgFontSize);
        rgImageQuality = findViewById(R.id.rgImageQuality);
        swStream = findViewById(R.id.swStream);
        swThinking = findViewById(R.id.swThinking);
        swOcrFallback = findViewById(R.id.swOcrFallback);

        loadValues();

        findViewById(R.id.btnSetBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnSaveSettings).setOnClickListener(v -> saveValues(true));
        findViewById(R.id.btnModelFlash).setOnClickListener(v -> etModel.setText("deepseek-flash"));
        findViewById(R.id.btnModelPro).setOnClickListener(v -> etModel.setText("deepseek-v4-pro"));
        findViewById(R.id.btnTestConn).setOnClickListener(v -> runConnectionTest());

        findViewById(R.id.btnManageHistory).setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));

        findViewById(R.id.btnClearCache).setOnClickListener(v -> {
            long freed = ImageUtils.cleanTempImages(this);
            Toast.makeText(this, "已清理临时缓存 " + (freed / 1024) + " KB", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnAbout).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("关于腕上智学")
                        .setMessage(R.string.about_text)
                        .setPositiveButton("确定", null)
                        .show());
    }

    private void loadValues() {
        etApiKey.setText(keyStore.getApiKey());
        etBaseUrl.setText(prefs.getBaseUrl());
        etModel.setText(prefs.getModel());
        etMaxTokens.setText(String.valueOf(prefs.getMaxTokens()));

        String mode = prefs.getAnswerMode();
        if (AppPreferences.MODE_CONCISE.equals(mode)) {
            rgAnswerMode.check(R.id.rbConcise);
        } else if (AppPreferences.MODE_TUTOR.equals(mode)) {
            rgAnswerMode.check(R.id.rbTutor);
        } else {
            rgAnswerMode.check(R.id.rbDetailed);
        }

        int font = prefs.getFontSizeLevel();
        if (font == AppPreferences.FONT_SMALL) rgFontSize.check(R.id.rbFontSmall);
        else if (font == AppPreferences.FONT_LARGE) rgFontSize.check(R.id.rbFontLarge);
        else rgFontSize.check(R.id.rbFontMedium);

        int imgQ = prefs.getImageQuality();
        if (imgQ == AppPreferences.IMG_LOW) rgImageQuality.check(R.id.rbImgLow);
        else if (imgQ == AppPreferences.IMG_HIGH) rgImageQuality.check(R.id.rbImgHigh);
        else rgImageQuality.check(R.id.rbImgMedium);

        swStream.setChecked(prefs.isStreamEnabled());
        swThinking.setChecked(prefs.isThinkingEnabled());
        swOcrFallback.setChecked(prefs.isOcrFallbackEnabled());
    }

    private boolean saveValues(boolean showToast) {
        String baseUrl = etBaseUrl.getText().toString().trim();
        if (!baseUrl.toLowerCase().startsWith("https://")) {
            Toast.makeText(this, "接口地址必须以 https:// 开头", Toast.LENGTH_SHORT).show();
            return false;
        }
        String key = etApiKey.getText().toString().trim();
        if (!keyStore.saveApiKey(key)) {
            Toast.makeText(this, "Keystore 加密保存失败", Toast.LENGTH_SHORT).show();
            return false;
        }
        prefs.setBaseUrl(baseUrl);
        prefs.setModel(etModel.getText().toString().trim());

        try {
            int maxTok = Integer.parseInt(etMaxTokens.getText().toString().trim());
            prefs.setMaxTokens(maxTok);
        } catch (NumberFormatException ignored) {
        }

        int modeId = rgAnswerMode.getCheckedRadioButtonId();
        if (modeId == R.id.rbConcise) prefs.setAnswerMode(AppPreferences.MODE_CONCISE);
        else if (modeId == R.id.rbTutor) prefs.setAnswerMode(AppPreferences.MODE_TUTOR);
        else prefs.setAnswerMode(AppPreferences.MODE_DETAILED);

        int fontId = rgFontSize.getCheckedRadioButtonId();
        if (fontId == R.id.rbFontSmall) prefs.setFontSizeLevel(AppPreferences.FONT_SMALL);
        else if (fontId == R.id.rbFontLarge) prefs.setFontSizeLevel(AppPreferences.FONT_LARGE);
        else prefs.setFontSizeLevel(AppPreferences.FONT_MEDIUM);

        int imgId = rgImageQuality.getCheckedRadioButtonId();
        if (imgId == R.id.rbImgLow) prefs.setImageQuality(AppPreferences.IMG_LOW);
        else if (imgId == R.id.rbImgHigh) prefs.setImageQuality(AppPreferences.IMG_HIGH);
        else prefs.setImageQuality(AppPreferences.IMG_MEDIUM);

        prefs.setStreamEnabled(swStream.isChecked());
        prefs.setThinkingEnabled(swThinking.isChecked());
        prefs.setOcrFallbackEnabled(swOcrFallback.isChecked());

        if (showToast) {
            Toast.makeText(this, "设置已保存", Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    private void runConnectionTest() {
        if (!saveValues(false)) return;
        if (testCall != null) testCall.cancel();
        tvTestResult.setText("正在测试连接…");
        testCall = apiClient.testConnection(
                keyStore.getApiKey(),
                prefs.getBaseUrl(),
                prefs.getModel(),
                new DeepSeekClient.SimpleCallback() {
                    @Override
                    public void onSuccess(String text) {
                        runOnUiThread(() -> tvTestResult.setText("✅ " + text));
                    }

                    @Override
                    public void onError(String errorMessage) {
                        runOnUiThread(() -> tvTestResult.setText("❌ " + errorMessage));
                    }
                });
    }

    @Override
    protected void onDestroy() {
        if (testCall != null) testCall.cancel();
        super.onDestroy();
    }
}
