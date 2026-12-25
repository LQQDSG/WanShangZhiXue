package com.wanshang.zhixue.util;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts common LaTeX math expressions and Markdown markers into clean,
 * readable Unicode math + styled spans suitable for small watch screens.
 */
public final class MathFormatter {

    private static final Pattern FRAC_PATTERN = Pattern.compile("\\\\frac\\{([^{}]+)\\}\\{([^{}]+)\\}");
    private static final Pattern SQRT_PATTERN = Pattern.compile("\\\\sqrt\\{([^{}]+)\\}");
    private static final Pattern SUP_BRACE = Pattern.compile("\\^\\{([^{}]+)\\}");
    private static final Pattern SUB_BRACE = Pattern.compile("_\\{([^{}]+)\\}");
    private static final Pattern BOLD_PATTERN = Pattern.compile("\\*\\*([^*]+)\\*\\*");
    private static final Pattern SECTION_TAG = Pattern.compile("【(识别出的题目|最终答案|解题步骤|知识点|易错点)】");

    private MathFormatter() {}

    public static CharSequence formatForWatch(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String text = convertLatexToUnicode(raw);

        // Clean markdown heading hashes at start of line
        text = text.replaceAll("(?m)^#{1,4}\\s*", "");

        SpannableStringBuilder ssb = new SpannableStringBuilder();
        // Parse **bold** segments
        Matcher boldMatcher = BOLD_PATTERN.matcher(text);
        int lastEnd = 0;
        while (boldMatcher.find()) {
            ssb.append(text.substring(lastEnd, boldMatcher.start()));
            int start = ssb.length();
            ssb.append(boldMatcher.group(1));
            ssb.setSpan(new StyleSpan(Typeface.BOLD), start, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            lastEnd = boldMatcher.end();
        }
        ssb.append(text.substring(lastEnd));

        // Highlight structured answer section headers
        String finalStr = ssb.toString();
        Matcher secMatcher = SECTION_TAG.matcher(finalStr);
        while (secMatcher.find()) {
            String title = secMatcher.group(1);
            int color = Color.parseColor("#29B6F6");
            if ("最终答案".equals(title)) {
                color = Color.parseColor("#66BB6A");
            } else if ("易错点".equals(title)) {
                color = Color.parseColor("#FFB300");
            }
            ssb.setSpan(new ForegroundColorSpan(color), secMatcher.start(), secMatcher.end(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssb.setSpan(new StyleSpan(Typeface.BOLD), secMatcher.start(), secMatcher.end(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return ssb;
    }

    public static String convertLatexToUnicode(String input) {
        String s = input;
        // Strip display/inline math delimiters
        s = s.replace("\\[", "").replace("\\]", "")
             .replace("\\(", "").replace("\\)", "")
             .replace("$$", "").replace("$", "");

        // Expand nested \frac{a}{b} up to 3 passes
        for (int pass = 0; pass < 3; pass++) {
            Matcher m = FRAC_PATTERN.matcher(s);
            if (!m.find()) break;
            s = m.replaceAll("($1)/($2)");
        }
        // \sqrt{x} -> √(x)
        for (int pass = 0; pass < 2; pass++) {
            Matcher m = SQRT_PATTERN.matcher(s);
            if (!m.find()) break;
            s = m.replaceAll("√($1)");
        }

        // Common LaTeX operators & symbols
        String[][] map = {
                {"\\\\times", "×"}, {"\\\\cdot", "·"}, {"\\\\div", "÷"},
                {"\\\\pm", "±"}, {"\\\\mp", "∓"},
                {"\\\\leq", "≤"}, {"\\\\le", "≤"},
                {"\\\\geq", "≥"}, {"\\\\ge", "≥"},
                {"\\\\neq", "≠"}, {"\\\\ne", "≠"},
                {"\\\\approx", "≈"}, {"\\\\equiv", "≡"},
                {"\\\\infty", "∞"}, {"\\\\pi", "π"},
                {"\\\\alpha", "α"}, {"\\\\beta", "β"}, {"\\\\gamma", "γ"},
                {"\\\\delta", "δ"}, {"\\\\Delta", "Δ"}, {"\\\\theta", "θ"},
                {"\\\\lambda", "λ"}, {"\\\\mu", "μ"}, {"\\\\sigma", "σ"},
                {"\\\\omega", "ω"}, {"\\\\Omega", "Ω"}, {"\\\\phi", "φ"},
                {"\\\\angle", "∠"}, {"\\\\triangle", "△"},
                {"\\\\perp", "⊥"}, {"\\\\parallel", "∥"},
                {"\\\\circ", "°"}, {"\\\\degree", "°"},
                {"\\\\sum", "∑"}, {"\\\\int", "∫"},
                {"\\\\rightarrow", "→"}, {"\\\\to", "→"}, {"\\\\Rightarrow", "⇒"},
                {"\\\\leftarrow", "←"}, {"\\\\Leftrightarrow", "⇔"},
                {"\\\\because", "∵"}, {"\\\\therefore", "∴"},
                {"\\\\in", "∈"}, {"\\\\notin", "∉"},
                {"\\\\subset", "⊂"}, {"\\\\cup", "∪"}, {"\\\\cap", "∩"},
                {"\\\\left", ""}, {"\\\\right", ""},
                {"\\\\,", " "}, {"\\\\;", " "}, {"\\\\!", ""}, {"\\\\quad", "  "},
                {"\\\\text\\{", ""}, {"\\\\mathrm\\{", ""}
        };
        for (String[] pair : map) {
            s = s.replaceAll(pair[0], pair[1]);
        }

        // Convert ^{2} / ^2 to Unicode superscripts when possible
        Matcher supM = SUP_BRACE.matcher(s);
        StringBuffer supBuf = new StringBuffer();
        while (supM.find()) {
            supM.appendReplacement(supBuf, Matcher.quoteReplacement(toSuperscript(supM.group(1))));
        }
        supM.appendTail(supBuf);
        s = supBuf.toString();

        s = s.replace("^2", "²").replace("^3", "³").replace("^0", "⁰")
             .replace("^1", "¹").replace("^n", "ⁿ");

        // Convert _{1} / _1 to Unicode subscripts when possible
        Matcher subM = SUB_BRACE.matcher(s);
        StringBuffer subBuf = new StringBuffer();
        while (subM.find()) {
            subM.appendReplacement(subBuf, Matcher.quoteReplacement(toSubscript(subM.group(1))));
        }
        subM.appendTail(subBuf);
        s = subBuf.toString();

        return s;
    }

    private static String toSuperscript(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '0': out.append('⁰'); break;
                case '1': out.append('¹'); break;
                case '2': out.append('²'); break;
                case '3': out.append('³'); break;
                case '4': out.append('⁴'); break;
                case '5': out.append('⁵'); break;
                case '6': out.append('⁶'); break;
                case '7': out.append('⁷'); break;
                case '8': out.append('⁸'); break;
                case '9': out.append('⁹'); break;
                case '+': out.append('⁺'); break;
                case '-': out.append('⁻'); break;
                case 'n': out.append('ⁿ'); break;
                default: return "^(" + s + ")";
            }
        }
        return out.toString();
    }

    private static String toSubscript(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '0': out.append('₀'); break;
                case '1': out.append('₁'); break;
                case '2': out.append('₂'); break;
                case '3': out.append('₃'); break;
                case '4': out.append('₄'); break;
                case '5': out.append('₅'); break;
                case '6': out.append('₆'); break;
                case '7': out.append('₇'); break;
                case '8': out.append('₈'); break;
                case '9': out.append('₉'); break;
                default: return "_" + s;
            }
        }
        return out.toString();
    }
}
