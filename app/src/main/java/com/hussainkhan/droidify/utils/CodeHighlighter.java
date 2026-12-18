package com.hussainkhan.droidify.utils;

import android.graphics.Color;
import android.text.Editable;
import android.text.Spannable;
import android.text.style.ForegroundColorSpan;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CodeHighlighter {

    private static final int COLOR_TAG = Color.parseColor("#60A5FA");
    private static final int COLOR_ATTR = Color.parseColor("#35BCEB");
    private static final int COLOR_STRING = Color.parseColor("#4ADE80");
    private static final int COLOR_COMMENT = Color.parseColor("#64748B");
    private static final int COLOR_KEYWORD = Color.parseColor("#C084FC");
    private static final int COLOR_NUMBER = Color.parseColor("#FBBF24");

    private static final Pattern HTML_TAG = Pattern.compile("</?[a-zA-Z0-9-]+|\\s*/?>");
    private static final Pattern HTML_ATTR = Pattern.compile("\\s([a-zA-Z0-9:-]+)=");
    private static final Pattern STRING_LIT = Pattern.compile("\"[^\"\\n]*\"|'[^'\\n]*'|`[^`]*`");
    private static final Pattern HTML_COMMENT = Pattern.compile("<!--[\\s\\S]*?-->");
    private static final Pattern C_COMMENT = Pattern.compile("//[^\\n]*|/\\*[\\s\\S]*?\\*/");
    private static final Pattern JS_KEYWORDS = Pattern.compile("\\b(const|let|var|function|return|if|else|for|while|switch|case|break|new|class|import|export|async|await|try|catch|true|false|null)\\b");
    private static final Pattern CSS_PROP = Pattern.compile("([a-z-]+)\\s*:");
    private static final Pattern NUMBERS = Pattern.compile("\\b\\d+(\\.\\d+)?(px|em|rem|%|vh|vw|ms|s)?\\b");

    public static void highlight(Editable editable, String fileName) {
        if (editable == null || editable.length() > 60000) return;
        ForegroundColorSpan[] old = editable.getSpans(0, editable.length(), ForegroundColorSpan.class);
        for (ForegroundColorSpan s : old) {
            editable.removeSpan(s);
        }

        String text = editable.toString();
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.US);

        if (lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".xml") || lower.endsWith(".svg")) {
            applyPattern(editable, text, HTML_TAG, COLOR_TAG, 0);
            applyPattern(editable, text, HTML_ATTR, COLOR_ATTR, 1);
            applyPattern(editable, text, STRING_LIT, COLOR_STRING, 0);
            applyPattern(editable, text, HTML_COMMENT, COLOR_COMMENT, 0);
        } else if (lower.endsWith(".css")) {
            applyPattern(editable, text, CSS_PROP, COLOR_ATTR, 1);
            applyPattern(editable, text, NUMBERS, COLOR_NUMBER, 0);
            applyPattern(editable, text, STRING_LIT, COLOR_STRING, 0);
            applyPattern(editable, text, C_COMMENT, COLOR_COMMENT, 0);
        } else {
            applyPattern(editable, text, JS_KEYWORDS, COLOR_KEYWORD, 0);
            applyPattern(editable, text, NUMBERS, COLOR_NUMBER, 0);
            applyPattern(editable, text, STRING_LIT, COLOR_STRING, 0);
            applyPattern(editable, text, C_COMMENT, COLOR_COMMENT, 0);
        }
    }

    private static void applyPattern(Editable e, String text, Pattern p, int color, int group) {
        Matcher m = p.matcher(text);
        while (m.find()) {
            int start = m.start(group);
            int end = m.end(group);
            if (start >= 0 && end > start && end <= e.length()) {
                e.setSpan(new ForegroundColorSpan(color), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }
}
