package com.wanshang.zhixue.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.Editable;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.wanshang.zhixue.R;
import com.wanshang.zhixue.api.DeepSeekClient;
import com.wanshang.zhixue.data.AppPreferences;
import com.wanshang.zhixue.data.ChatMessage;
import com.wanshang.zhixue.data.Conversation;
import com.wanshang.zhixue.data.HistoryDbHelper;
import com.wanshang.zhixue.ime.WatchKeyboardView;
import com.wanshang.zhixue.security.SecureKeyStore;
import com.wanshang.zhixue.util.ImageUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;

/**
 * Core AI study chat & photo-solving screen:
 * - Multi-turn conversation with context persistence in local SQLite
 * - Real-time SSE streaming + Stop generation + Regenerate + Copy
 * - Mixed image + text questioning
 * - Vision unsupported detection -> prompt switch to deepseek-flash or DeepSeek OCR fallback
 * - System IME first + Built-in WatchKeyboardView (T9 Pinyin with Hanzi candidates / EN / Math)
 * - Math symbol quick bar
 */
public class ChatActivity extends AppCompatActivity {

    public static final String EXTRA_CONVERSATION_ID = "conversation_id";
    public static final String EXTRA_INITIAL_IMAGE = "initial_image";
    private static final int REQ_ATTACH_PHOTO = 201;

    private AppPreferences prefs;
    private SecureKeyStore keyStore;
    private HistoryDbHelper db;
    private DeepSeekClient apiClient;

    private RecyclerView rvMessages;
    private ChatAdapter adapter;
    private final List<ChatMessage> messages = new ArrayList<>();

    private TextView tvChatTitle;
    private TextView btnToggleFav;
    private TextView btnToggleWrong;
    private EditText etInput;
    private Button btnSendOrStop;
    private View layoutPendingImage;
    private ImageView ivPendingThumb;
    private WatchKeyboardView watchKeyboard;

    private long conversationId = -1;
    private boolean isFavorite = false;
    private boolean isWrongBook = false;
    private String pendingImagePath = null;

    private boolean isGenerating = false;
    private Call activeCall = null;
    private long lastUiRefreshMs = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        prefs = new AppPreferences(this);
        keyStore = new SecureKeyStore(this);
        db = new HistoryDbHelper(this);
        apiClient = new DeepSeekClient();

        bindViews();
        setupMathQuickBar();
        setupWatchKeyboard();

        long passedConvId = getIntent().getLongExtra(EXTRA_CONVERSATION_ID, -1);
        String initialImage = getIntent().getStringExtra(EXTRA_INITIAL_IMAGE);

        if (passedConvId > 0) {
            loadExistingConversation(passedConvId);
        } else if (initialImage != null && new File(initialImage).exists()) {
            setPendingImage(initialImage);
            sendUserMessage();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        adapter.setBodyTextSp(prefs.getBodyTextSp());
    }

    private void bindViews() {
        tvChatTitle = findViewById(R.id.tvChatTitle);
        btnToggleFav = findViewById(R.id.btnToggleFav);
        btnToggleWrong = findViewById(R.id.btnToggleWrong);
        etInput = findViewById(R.id.etInput);
        btnSendOrStop = findViewById(R.id.btnSendOrStop);
        layoutPendingImage = findViewById(R.id.layoutPendingImage);
        ivPendingThumb = findViewById(R.id.ivPendingThumb);
        watchKeyboard = findViewById(R.id.watchKeyboard);

        rvMessages = findViewById(R.id.rvMessages);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);

        adapter = new ChatAdapter(messages, new ChatAdapter.OnMessageActionListener() {
            @Override
            public void onCopy(ChatMessage message) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("腕上智学解答", message.content));
                    Toast.makeText(ChatActivity.this, "已复制答案", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onRegenerate(int position) {
                regenerateAt(position);
            }
        });
        adapter.setBodyTextSp(prefs.getBodyTextSp());
        rvMessages.setAdapter(adapter);

        findViewById(R.id.btnChatBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnNewChat).setOnClickListener(v -> startNewConversation());
        findViewById(R.id.btnClearPendingImg).setOnClickListener(v -> clearPendingImage());

        findViewById(R.id.btnAttachPhoto).setOnClickListener(v -> {
            Intent i = new Intent(this, CameraActivity.class);
            i.putExtra(CameraActivity.EXTRA_RETURN_ONLY, true);
            startActivityForResult(i, REQ_ATTACH_PHOTO);
        });

        btnToggleFav.setOnClickListener(v -> {
            if (conversationId <= 0) {
                Toast.makeText(this, "发送题目后即可收藏", Toast.LENGTH_SHORT).show();
                return;
            }
            isFavorite = !isFavorite;
            db.setFavorite(conversationId, isFavorite);
            updateTagButtons();
            Toast.makeText(this, isFavorite ? "已加入收藏" : "已取消收藏", Toast.LENGTH_SHORT).show();
        });

        btnToggleWrong.setOnClickListener(v -> {
            if (conversationId <= 0) {
                Toast.makeText(this, "发送题目后即可加入错题本", Toast.LENGTH_SHORT).show();
                return;
            }
            isWrongBook = !isWrongBook;
            db.setWrongBook(conversationId, isWrongBook);
            updateTagButtons();
            Toast.makeText(this, isWrongBook ? "已加入错题本" : "已移出错题本", Toast.LENGTH_SHORT).show();
        });

        btnSendOrStop.setOnClickListener(v -> {
            if (isGenerating) {
                stopGeneration();
            } else {
                sendUserMessage();
            }
        });

        // Prefer system IME on focus; user can tap "键" to switch to built-in watch keyboard
        etInput.setOnClickListener(v -> {
            if (watchKeyboard.getVisibility() == View.VISIBLE) {
                watchKeyboard.setVisibility(View.GONE);
            }
        });
    }

    private void setupMathQuickBar() {
        int[] ids = {R.id.symPlus, R.id.symMinus, R.id.symMul, R.id.symDiv,
                R.id.symSqrt, R.id.symSq, R.id.symParen, R.id.symEq};
        String[] syms = {"+", "-", "×", "÷", "√", "²", "()", "="};
        for (int i = 0; i < ids.length; i++) {
            final String s = syms[i];
            findViewById(ids[i]).setOnClickListener(v -> insertAtCursor(s));
        }
    }

    private void setupWatchKeyboard() {
        watchKeyboard.attachEditText(etInput);
        watchKeyboard.setOnActionListener(new WatchKeyboardView.OnActionListener() {
            @Override
            public void onHideRequested() {
                watchKeyboard.setVisibility(View.GONE);
            }

            @Override
            public void onSendRequested() {
                watchKeyboard.setVisibility(View.GONE);
                if (!isGenerating) {
                    sendUserMessage();
                }
            }
        });

        findViewById(R.id.btnToggleWatchIme).setOnClickListener(v -> {
            if (watchKeyboard.getVisibility() == View.VISIBLE) {
                watchKeyboard.setVisibility(View.GONE);
            } else {
                hideSystemKeyboard();
                watchKeyboard.setVisibility(View.VISIBLE);
            }
        });
    }

    private void insertAtCursor(String symbol) {
        Editable ed = etInput.getText();
        int start = Math.max(0, etInput.getSelectionStart());
        int end = Math.max(0, etInput.getSelectionEnd());
        ed.replace(Math.min(start, end), Math.max(start, end), symbol);
        if ("()".equals(symbol)) {
            etInput.setSelection(Math.min(start, end) + 1);
        }
    }

    private void hideSystemKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) {
            imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
    }

    private void loadExistingConversation(long convId) {
        Conversation conv = db.getConversation(convId);
        if (conv == null) return;
        this.conversationId = conv.id;
        this.isFavorite = conv.isFavorite;
        this.isWrongBook = conv.isWrongBook;
        tvChatTitle.setText(conv.title);
        updateTagButtons();

        messages.clear();
        messages.addAll(db.getMessages(convId));
        adapter.notifyDataSetChanged();
        scrollToBottom();
    }

    private void startNewConversation() {
        stopGeneration();
        conversationId = -1;
        isFavorite = false;
        isWrongBook = false;
        tvChatTitle.setText("新对话");
        updateTagButtons();
        clearPendingImage();
        messages.clear();
        adapter.notifyDataSetChanged();
        Toast.makeText(this, "已开启新对话", Toast.LENGTH_SHORT).show();
    }

    private void updateTagButtons() {
        btnToggleFav.setText(isFavorite ? "★" : "☆");
        btnToggleWrong.setBackgroundResource(isWrongBook ? R.drawable.bg_btn_blue : R.drawable.bg_chip);
    }

    private void setPendingImage(String path) {
        pendingImagePath = path;
        layoutPendingImage.setVisibility(View.VISIBLE);
        try {
            Bitmap b = ImageUtils.decodeSampledWithExif(path, 96);
            ivPendingThumb.setImageBitmap(b);
        } catch (Exception ignored) {
        }
    }

    private void clearPendingImage() {
        pendingImagePath = null;
        layoutPendingImage.setVisibility(View.GONE);
        ivPendingThumb.setImageDrawable(null);
    }

    private void sendUserMessage() {
        if (isGenerating) {
            Toast.makeText(this, "正在解答中，请稍候", Toast.LENGTH_SHORT).show();
            return;
        }
        String text = etInput.getText().toString().trim();
        if (text.isEmpty() && pendingImagePath == null) {
            Toast.makeText(this, "请输入题目或拍摄图片", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!keyStore.hasApiKey()) {
            Toast.makeText(this, "请先在【设置】中配置 DeepSeek API Key", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }

        hideSystemKeyboard();
        watchKeyboard.setVisibility(View.GONE);

        String imgPath = pendingImagePath;
        clearPendingImage();
        etInput.setText("");

        if (conversationId <= 0) {
            String title = !text.isEmpty() ? text : "拍照搜题";
            conversationId = db.createConversation(title);
            tvChatTitle.setText(title.length() > 14 ? title.substring(0, 14) + "…" : title);
        }

        long userMsgId = db.insertMessage(conversationId, ChatMessage.ROLE_USER, text, "", imgPath);
        ChatMessage userMsg = new ChatMessage(
                userMsgId, conversationId, ChatMessage.ROLE_USER, text, "", imgPath, System.currentTimeMillis());
        messages.add(userMsg);
        adapter.notifyItemInserted(messages.size() - 1);
        scrollToBottom();

        requestAiCompletion(null);
    }

    private void regenerateAt(int assistantPosition) {
        if (isGenerating || assistantPosition < 0 || assistantPosition >= messages.size()) return;
        ChatMessage target = messages.get(assistantPosition);
        if (!ChatMessage.ROLE_ASSISTANT.equals(target.role)) return;

        // Remove this assistant message and any messages after it
        while (messages.size() > assistantPosition) {
            ChatMessage removed = messages.remove(messages.size() - 1);
            if (removed.id > 0) {
                db.deleteMessage(removed.id);
            }
        }
        adapter.notifyDataSetChanged();
        requestAiCompletion(null);
    }

    private void requestAiCompletion(String ocrExtractedOverride) {
        isGenerating = true;
        updateSendStopButton();

        // Snapshot history before adding placeholder assistant bubble
        List<ChatMessage> requestHistory = new ArrayList<>(messages);

        ChatMessage aiMsg = new ChatMessage(
                -1, conversationId, ChatMessage.ROLE_ASSISTANT, "", "", null, System.currentTimeMillis());
        aiMsg.isStreaming = true;
        messages.add(aiMsg);
        int aiIndex = messages.size() - 1;
        adapter.notifyItemInserted(aiIndex);
        scrollToBottom();

        StringBuilder contentBuf = new StringBuilder();
        StringBuilder reasoningBuf = new StringBuilder();

        activeCall = apiClient.sendChat(
                keyStore.getApiKey(),
                prefs,
                requestHistory,
                ocrExtractedOverride,
                new DeepSeekClient.StreamCallback() {
                    @Override
                    public void onReasoningDelta(String delta) {
                        reasoningBuf.append(delta);
                        throttledUiUpdate(aiIndex, aiMsg, contentBuf, reasoningBuf);
                    }

                    @Override
                    public void onContentDelta(String delta) {
                        contentBuf.append(delta);
                        throttledUiUpdate(aiIndex, aiMsg, contentBuf, reasoningBuf);
                    }

                    @Override
                    public void onComplete(String fullContent, String fullReasoning) {
                        runOnUiThread(() -> {
                            aiMsg.content = fullContent.isEmpty() ? "模型未返回内容，请重试。" : fullContent;
                            aiMsg.reasoningContent = fullReasoning;
                            aiMsg.isStreaming = false;
                            aiMsg.id = db.insertMessage(conversationId, ChatMessage.ROLE_ASSISTANT,
                                    aiMsg.content, aiMsg.reasoningContent, null);
                            isGenerating = false;
                            activeCall = null;
                            updateSendStopButton();
                            adapter.notifyItemChanged(aiIndex);
                            scrollToBottom();
                        });
                    }

                    @Override
                    public void onVisionUnsupported(String errorMessage) {
                        runOnUiThread(() -> {
                            // Remove empty streaming placeholder
                            if (aiIndex < messages.size() && messages.get(aiIndex) == aiMsg) {
                                messages.remove(aiIndex);
                                adapter.notifyItemRemoved(aiIndex);
                            }
                            isGenerating = false;
                            activeCall = null;
                            updateSendStopButton();
                            handleVisionUnsupportedFallback(requestHistory, errorMessage);
                        });
                    }

                    @Override
                    public void onError(String errorMessage) {
                        runOnUiThread(() -> {
                            String partial = contentBuf.toString();
                            if (!partial.isEmpty()) {
                                aiMsg.content = partial + "\n\n[" + errorMessage + "]";
                            } else {
                                aiMsg.content = "⚠️ " + errorMessage;
                            }
                            aiMsg.reasoningContent = reasoningBuf.toString();
                            aiMsg.isStreaming = false;
                            aiMsg.id = db.insertMessage(conversationId, ChatMessage.ROLE_ASSISTANT,
                                    aiMsg.content, aiMsg.reasoningContent, null);
                            isGenerating = false;
                            activeCall = null;
                            updateSendStopButton();
                            adapter.notifyItemChanged(aiIndex);
                            scrollToBottom();
                        });
                    }
                });
    }

    private void handleVisionUnsupportedFallback(List<ChatMessage> history, String errorMessage) {
        ChatMessage lastUser = history.isEmpty() ? null : history.get(history.size() - 1);
        final File imgFile = (lastUser != null && lastUser.imagePath != null)
                ? new File(lastUser.imagePath) : null;

        if (prefs.isOcrFallbackEnabled() && imgFile != null && imgFile.exists()) {
            Toast.makeText(this, "当前模型不支持图片，自动切换 DeepSeek OCR 识别…", Toast.LENGTH_SHORT).show();
            runOcrAndSolve(imgFile);
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("当前模型不支持图片")
                .setMessage(errorMessage)
                .setPositiveButton("切换 deepseek-flash 重试", (d, w) -> {
                    prefs.setModel(AppPreferences.DEFAULT_MODEL);
                    requestAiCompletion(null);
                })
                .setNeutralButton("用 OCR 识别文字", (d, w) -> {
                    if (imgFile != null && imgFile.exists()) {
                        runOcrAndSolve(imgFile);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void runOcrAndSolve(File imgFile) {
        isGenerating = true;
        updateSendStopButton();
        activeCall = apiClient.recognizeImageWithOcr(
                keyStore.getApiKey(),
                prefs.getBaseUrl(),
                imgFile,
                new DeepSeekClient.SimpleCallback() {
                    @Override
                    public void onSuccess(String recognizedText) {
                        runOnUiThread(() -> {
                            isGenerating = false;
                            activeCall = null;
                            requestAiCompletion(recognizedText);
                        });
                    }

                    @Override
                    public void onError(String errorMessage) {
                        runOnUiThread(() -> {
                            isGenerating = false;
                            activeCall = null;
                            updateSendStopButton();
                            Toast.makeText(ChatActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                        });
                    }
                });
    }

    private void throttledUiUpdate(int index, ChatMessage aiMsg,
                                   StringBuilder contentBuf, StringBuilder reasoningBuf) {
        long now = System.currentTimeMillis();
        if (now - lastUiRefreshMs < 80) {
            return;
        }
        lastUiRefreshMs = now;
        final String c = contentBuf.toString();
        final String r = reasoningBuf.toString();
        runOnUiThread(() -> {
            aiMsg.content = c;
            aiMsg.reasoningContent = r;
            adapter.notifyItemChanged(index);
            scrollToBottom();
        });
    }

    private void stopGeneration() {
        if (activeCall != null) {
            activeCall.cancel();
            activeCall = null;
        }
        isGenerating = false;
        updateSendStopButton();
    }

    private void updateSendStopButton() {
        if (isGenerating) {
            btnSendOrStop.setText(R.string.btn_stop);
            btnSendOrStop.setBackgroundResource(R.drawable.bg_btn_red);
        } else {
            btnSendOrStop.setText(R.string.btn_send);
            btnSendOrStop.setBackgroundResource(R.drawable.bg_btn_blue);
        }
    }

    private void scrollToBottom() {
        if (!messages.isEmpty()) {
            rvMessages.scrollToPosition(messages.size() - 1);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_ATTACH_PHOTO && resultCode == RESULT_OK && data != null) {
            String path = data.getStringExtra(ImageEditActivity.RESULT_PROCESSED_PATH);
            if (path != null && new File(path).exists()) {
                setPendingImage(path);
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (watchKeyboard.getVisibility() == View.VISIBLE) {
            watchKeyboard.setVisibility(View.GONE);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        stopGeneration();
        super.onDestroy();
    }
}
