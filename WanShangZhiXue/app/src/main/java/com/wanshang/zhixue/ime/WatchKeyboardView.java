package com.wanshang.zhixue.ime;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.wanshang.zhixue.R;

import java.util.List;

/**
 * Built-in compact small-screen fallback keyboard for smartwatches:
 * - Mode 0: T9 9-key Chinese Pinyin with live syllable bar + real Hanzi candidate conversion
 * - Mode 1: English compact keyboard (grouped/paged keys + Caps toggle)
 * - Mode 2: Numbers & Math Symbols (+ - × ÷ = √ ² ³ ( ) π ° ≤ ≥ ≠ ≈ ∠ △)
 */
public class WatchKeyboardView extends LinearLayout {

    private static final int MODE_PINYIN_T9 = 0;
    private static final int MODE_ENGLISH = 1;
    private static final int MODE_NUM_MATH = 2;

    private EditText targetEditText;
    private int currentMode = MODE_PINYIN_T9;
    private boolean engUpperCase = false;
    private int engPage = 0; // 0: a-m, 1: n-z (larger touch targets on small watch screens)

    private final StringBuilder t9Buffer = new StringBuilder();
    private String selectedSyllable = "";

    private LinearLayout syllableRow;
    private LinearLayout candidateRow;
    private LinearLayout keyGridContainer;
    private OnActionListener actionListener;

    public interface OnActionListener {
        void onHideRequested();
        void onSendRequested();
    }

    public WatchKeyboardView(Context context) {
        super(context);
        init(context);
    }

    public WatchKeyboardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public WatchKeyboardView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setOrientation(VERTICAL);
        setBackgroundColor(Color.parseColor("#111318"));
        int pad = dp(4);
        setPadding(pad, pad, pad, pad);

        // Syllable selector strip (for T9 Pinyin)
        HorizontalScrollView svSyl = new HorizontalScrollView(context);
        svSyl.setHorizontalScrollBarEnabled(false);
        syllableRow = new LinearLayout(context);
        syllableRow.setOrientation(HORIZONTAL);
        svSyl.addView(syllableRow);
        addView(svSyl, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Hanzi candidate bar
        HorizontalScrollView svCand = new HorizontalScrollView(context);
        svCand.setHorizontalScrollBarEnabled(false);
        candidateRow = new LinearLayout(context);
        candidateRow.setOrientation(HORIZONTAL);
        svCand.addView(candidateRow);
        addView(svCand, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Main key grid
        keyGridContainer = new LinearLayout(context);
        keyGridContainer.setOrientation(VERTICAL);
        addView(keyGridContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        renderKeyboard();
    }

    public void attachEditText(EditText editText) {
        this.targetEditText = editText;
    }

    public void setOnActionListener(OnActionListener listener) {
        this.actionListener = listener;
    }

    private void renderKeyboard() {
        keyGridContainer.removeAllViews();
        if (currentMode == MODE_PINYIN_T9) {
            renderPinyinT9();
        } else if (currentMode == MODE_ENGLISH) {
            clearT9Buffer();
            renderEnglish();
        } else {
            clearT9Buffer();
            renderNumMath();
        }
        renderBottomControlRow();
    }

    private void renderPinyinT9() {
        String[][] rows = {
                {"1 ,.?", "2 abc", "3 def"},
                {"4 ghi", "5 jkl", "6 mno"},
                {"7 pqrs", "8 tuv", "9 wxyz"}
        };
        for (String[] row : rows) {
            LinearLayout line = makeRow();
            for (String label : row) {
                char digit = label.charAt(0);
                TextView key = makeKey(label, 1f);
                key.setOnClickListener(v -> {
                    if (digit == '1') {
                        commitText("，");
                    } else {
                        t9Buffer.append(digit);
                        refreshPinyinCandidates();
                    }
                });
                line.addView(key);
            }
            keyGridContainer.addView(line);
        }
        refreshPinyinCandidates();
    }

    private void refreshPinyinCandidates() {
        syllableRow.removeAllViews();
        candidateRow.removeAllViews();

        if (t9Buffer.length() == 0) {
            selectedSyllable = "";
            // Show common quick study phrases when idle
            String[] quick = {"请", "帮我", "解答", "为什么", "怎么算", "？", "。"};
            for (String q : quick) {
                TextView tv = makeCandidateChip(q, false);
                tv.setOnClickListener(v -> commitText(q));
                candidateRow.addView(tv);
            }
            return;
        }

        List<String> syllables = PinyinDictionary.getMatchingSyllablesForT9(t9Buffer.toString());
        if (syllables.isEmpty()) {
            TextView tv = makeCandidateChip(t9Buffer.toString(), false);
            tv.setOnClickListener(v -> {
                commitText(t9Buffer.toString());
                clearT9Buffer();
            });
            syllableRow.addView(tv);
            return;
        }

        if (selectedSyllable.isEmpty() || !syllables.contains(selectedSyllable)) {
            selectedSyllable = syllables.get(0);
        }

        for (String syl : syllables) {
            boolean active = syl.equals(selectedSyllable);
            TextView tv = makeCandidateChip(syl, active);
            tv.setOnClickListener(v -> {
                selectedSyllable = syl;
                refreshPinyinCandidates();
            });
            syllableRow.addView(tv);
        }

        List<String> chars = PinyinDictionary.getCandidatesForSyllable(selectedSyllable);
        for (String ch : chars) {
            TextView tv = makeCandidateChip(ch, false);
            tv.setTextSize(15f);
            tv.setOnClickListener(v -> {
                commitText(ch);
                clearT9Buffer();
            });
            candidateRow.addView(tv);
        }
    }

    private void renderEnglish() {
        syllableRow.removeAllViews();
        candidateRow.removeAllViews();

        String[][] page0 = {
                {"a", "b", "c", "d", "e"},
                {"f", "g", "h", "i", "j"},
                {"k", "l", "m", "⇧", "N-Z"}
        };
        String[][] page1 = {
                {"n", "o", "p", "q", "r"},
                {"s", "t", "u", "v", "w"},
                {"x", "y", "z", "⇧", "A-M"}
        };
        String[][] rows = (engPage == 0) ? page0 : page1;
        for (String[] row : rows) {
            LinearLayout line = makeRow();
            for (String k : row) {
                String label = k;
                if (k.length() == 1 && Character.isLetter(k.charAt(0)) && engUpperCase) {
                    label = k.toUpperCase();
                }
                final String out = label;
                TextView key = makeKey(out, 1f);
                key.setOnClickListener(v -> {
                    if ("⇧".equals(k)) {
                        engUpperCase = !engUpperCase;
                        renderKeyboard();
                    } else if ("N-Z".equals(k)) {
                        engPage = 1;
                        renderKeyboard();
                    } else if ("A-M".equals(k)) {
                        engPage = 0;
                        renderKeyboard();
                    } else {
                        commitText(out);
                    }
                });
                line.addView(key);
            }
            keyGridContainer.addView(line);
        }
    }

    private void renderNumMath() {
        syllableRow.removeAllViews();
        candidateRow.removeAllViews();

        String[][] rows = {
                {"1", "2", "3", "4", "5", "+"},
                {"6", "7", "8", "9", "0", "-"},
                {"×", "÷", "=", "√", "²", "³"},
                {"(", ")", "π", "°", "≤", "≥"},
                {".", "/", "^", "≠", "∠", "△"}
        };
        for (String[] row : rows) {
            LinearLayout line = makeRow();
            for (String sym : row) {
                TextView key = makeKey(sym, 1f);
                key.setOnClickListener(v -> commitText(sym));
                line.addView(key);
            }
            keyGridContainer.addView(line);
        }
    }

    private void renderBottomControlRow() {
        LinearLayout bar = makeRow();

        TextView btnMode = makeKey(
                currentMode == MODE_PINYIN_T9 ? "拼→En"
                        : (currentMode == MODE_ENGLISH ? "En→数" : "数→拼"), 1.3f);
        btnMode.setTextColor(Color.parseColor("#29B6F6"));
        btnMode.setOnClickListener(v -> {
            currentMode = (currentMode + 1) % 3;
            renderKeyboard();
        });
        bar.addView(btnMode);

        TextView btnSpace = makeKey("空格", 1.2f);
        btnSpace.setOnClickListener(v -> {
            if (currentMode == MODE_PINYIN_T9 && !selectedSyllable.isEmpty()) {
                List<String> cands = PinyinDictionary.getCandidatesForSyllable(selectedSyllable);
                if (!cands.isEmpty()) {
                    commitText(cands.get(0));
                    clearT9Buffer();
                    return;
                }
            }
            commitText(" ");
        });
        bar.addView(btnSpace);

        TextView btnDel = makeKey("⌫", 1f);
        btnDel.setOnClickListener(v -> handleBackspace());
        bar.addView(btnDel);

        TextView btnHide = makeKey("收起", 1f);
        btnHide.setOnClickListener(v -> {
            if (actionListener != null) actionListener.onHideRequested();
        });
        bar.addView(btnHide);

        TextView btnSend = makeKey("发送", 1.2f);
        btnSend.setBackgroundResource(R.drawable.bg_btn_blue);
        btnSend.setOnClickListener(v -> {
            if (actionListener != null) actionListener.onSendRequested();
        });
        bar.addView(btnSend);

        keyGridContainer.addView(bar);
    }

    private void clearT9Buffer() {
        t9Buffer.setLength(0);
        selectedSyllable = "";
        if (currentMode == MODE_PINYIN_T9) {
            refreshPinyinCandidates();
        }
    }

    private void commitText(String text) {
        if (targetEditText == null || text == null) return;
        Editable editable = targetEditText.getText();
        int start = Math.max(0, targetEditText.getSelectionStart());
        int end = Math.max(0, targetEditText.getSelectionEnd());
        editable.replace(Math.min(start, end), Math.max(start, end), text);
    }

    private void handleBackspace() {
        if (currentMode == MODE_PINYIN_T9 && t9Buffer.length() > 0) {
            t9Buffer.deleteCharAt(t9Buffer.length() - 1);
            refreshPinyinCandidates();
            return;
        }
        if (targetEditText == null) return;
        Editable editable = targetEditText.getText();
        int start = targetEditText.getSelectionStart();
        int end = targetEditText.getSelectionEnd();
        if (start != end) {
            editable.delete(Math.min(start, end), Math.max(start, end));
        } else if (start > 0) {
            editable.delete(start - 1, start);
        }
    }

    private LinearLayout makeRow() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(2);
        row.setLayoutParams(lp);
        return row;
    }

    private TextView makeKey(String text, float weight) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackgroundResource(R.drawable.bg_chip);
        LayoutParams lp = new LayoutParams(0, getResources().getDimensionPixelSize(R.dimen.key_height), weight);
        lp.setMargins(dp(1.5f), 0, dp(1.5f), 0);
        tv.setLayoutParams(lp);
        return tv;
    }

    private TextView makeCandidateChip(String text, boolean selected) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(selected ? Color.WHITE : Color.parseColor("#E0E6F0"));
        tv.setTextSize(13f);
        tv.setGravity(Gravity.CENTER);
        tv.setBackgroundResource(selected ? R.drawable.bg_btn_blue : R.drawable.bg_chip);
        int hp = dp(8);
        int vp = dp(4);
        tv.setPadding(hp, vp, hp, vp);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        tv.setLayoutParams(lp);
        return tv;
    }

    private int dp(float val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }
}
