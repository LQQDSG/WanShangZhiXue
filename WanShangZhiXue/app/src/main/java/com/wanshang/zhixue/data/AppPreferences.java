package com.wanshang.zhixue.data;

import android.content.Context;
import android.content.SharedPreferences;

public final class AppPreferences {

    public static final String DEFAULT_BASE_URL = "https://api.deepseek.com";
    public static final String DEFAULT_MODEL = "deepseek-flash";

    public static final String MODE_CONCISE = "concise";
    public static final String MODE_DETAILED = "detailed";
    public static final String MODE_TUTOR = "tutor";

    public static final int FONT_SMALL = 0;
    public static final int FONT_MEDIUM = 1;
    public static final int FONT_LARGE = 2;

    public static final int IMG_LOW = 0;
    public static final int IMG_MEDIUM = 1;
    public static final int IMG_HIGH = 2;

    private static final String PREF_NAME = "wszx_settings";
    private static final String KEY_BASE_URL = "base_url";
    private static final String KEY_MODEL = "model";
    private static final String KEY_MAX_TOKENS = "max_tokens";
    private static final String KEY_FONT_SIZE = "font_size";
    private static final String KEY_ANSWER_MODE = "answer_mode";
    private static final String KEY_IMAGE_QUALITY = "image_quality";
    private static final String KEY_STREAM = "stream_enabled";
    private static final String KEY_THINKING = "thinking_enabled";
    private static final String KEY_OCR_FALLBACK = "ocr_fallback";
    private static final String KEY_UPLOAD_CONSENT = "upload_consent_shown";

    private final SharedPreferences prefs;

    public AppPreferences(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public String getBaseUrl() {
        String url = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL);
        if (url == null || url.trim().isEmpty()) {
            return DEFAULT_BASE_URL;
        }
        url = url.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    public void setBaseUrl(String baseUrl) {
        String clean = baseUrl == null ? DEFAULT_BASE_URL : baseUrl.trim();
        while (clean.endsWith("/")) {
            clean = clean.substring(0, clean.length() - 1);
        }
        if (clean.isEmpty()) {
            clean = DEFAULT_BASE_URL;
        }
        prefs.edit().putString(KEY_BASE_URL, clean).apply();
    }

    public String getModel() {
        String m = prefs.getString(KEY_MODEL, DEFAULT_MODEL);
        return (m == null || m.trim().isEmpty()) ? DEFAULT_MODEL : m.trim();
    }

    public void setModel(String model) {
        String clean = (model == null || model.trim().isEmpty()) ? DEFAULT_MODEL : model.trim();
        prefs.edit().putString(KEY_MODEL, clean).apply();
    }

    public int getMaxTokens() {
        return prefs.getInt(KEY_MAX_TOKENS, 2048);
    }

    public void setMaxTokens(int maxTokens) {
        int clamped = Math.max(256, Math.min(maxTokens, 16384));
        prefs.edit().putInt(KEY_MAX_TOKENS, clamped).apply();
    }

    public int getFontSizeLevel() {
        return prefs.getInt(KEY_FONT_SIZE, FONT_MEDIUM);
    }

    public void setFontSizeLevel(int level) {
        prefs.edit().putInt(KEY_FONT_SIZE, level).apply();
    }

    public float getBodyTextSp() {
        switch (getFontSizeLevel()) {
            case FONT_SMALL:
                return 12.5f;
            case FONT_LARGE:
                return 16.5f;
            default:
                return 14.5f;
        }
    }

    public String getAnswerMode() {
        return prefs.getString(KEY_ANSWER_MODE, MODE_DETAILED);
    }

    public void setAnswerMode(String mode) {
        prefs.edit().putString(KEY_ANSWER_MODE, mode).apply();
    }

    public int getImageQuality() {
        return prefs.getInt(KEY_IMAGE_QUALITY, IMG_MEDIUM);
    }

    public void setImageQuality(int quality) {
        prefs.edit().putInt(KEY_IMAGE_QUALITY, quality).apply();
    }

    public int getImageMaxDimension() {
        switch (getImageQuality()) {
            case IMG_LOW:
                return 800;
            case IMG_HIGH:
                return 1600;
            default:
                return 1280;
        }
    }

    public int getImageJpegQuality() {
        switch (getImageQuality()) {
            case IMG_LOW:
                return 78;
            case IMG_HIGH:
                return 90;
            default:
                return 85;
        }
    }

    public String getDeepSeekImageDetail() {
        switch (getImageQuality()) {
            case IMG_LOW:
                return "low";
            case IMG_HIGH:
                return "high";
            default:
                return "auto";
        }
    }

    public boolean isStreamEnabled() {
        return prefs.getBoolean(KEY_STREAM, true);
    }

    public void setStreamEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_STREAM, enabled).apply();
    }

    public boolean isThinkingEnabled() {
        return prefs.getBoolean(KEY_THINKING, false);
    }

    public void setThinkingEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_THINKING, enabled).apply();
    }

    public boolean isOcrFallbackEnabled() {
        return prefs.getBoolean(KEY_OCR_FALLBACK, true);
    }

    public void setOcrFallbackEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_OCR_FALLBACK, enabled).apply();
    }

    public boolean hasUploadConsent() {
        return prefs.getBoolean(KEY_UPLOAD_CONSENT, false);
    }

    public void setUploadConsent(boolean accepted) {
        prefs.edit().putBoolean(KEY_UPLOAD_CONSENT, accepted).apply();
    }

    /**
     * Builds the official system prompt with answer mode & structured watch-friendly format.
     */
    public String buildSystemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一名专业的全学科学习辅导老师。请准确识别用户提供的图片或文字题目，使用简体中文回答。\n")
          .append("优先帮助用户理解题目和掌握解题方法，确保计算过程准确、逻辑清晰。根据用户选择的回答模式调整详细程度。\n")
          .append("考虑到用户使用的是小屏幕智能手表，请采用短段落、清晰的结构和容易阅读的数学公式（优先使用 × ÷ √ ² ³ ≤ ≥ ≠ π ∠ △ 等直观符号，避免堆砌难以阅读的复杂 LaTeX 源码），避免不必要的长篇废话。\n")
          .append("如果图片模糊、无法识别图片、题目缺少条件或者无法确定答案，请明确指出并提示用户重新拍摄，绝对不要编造题目或信息。\n\n");

        String mode = getAnswerMode();
        if (MODE_CONCISE.equals(mode)) {
            sb.append("【当前回答模式：简洁回答】请用尽量精炼的语言直接给出核心结论和简要解释。\n");
        } else if (MODE_TUTOR.equals(mode)) {
            sb.append("【当前回答模式：学习辅导】请先不要急于直接塞满步骤，重点给出审题线索、关键思路提示与分步引导问题，帮助学生自行推导出答案。\n");
        } else {
            sb.append("【当前回答模式：详细解析】请展示完整、严谨、逐步推导的解题过程。\n");
        }

        sb.append("\n解答题目时，请按以下清晰结构输出（连续追问时可灵活精简）：\n")
          .append("【识别出的题目】\n")
          .append("【最终答案】\n")
          .append("【解题步骤】\n")
          .append("【知识点】\n")
          .append("【易错点】");
        return sb.toString();
    }
}
