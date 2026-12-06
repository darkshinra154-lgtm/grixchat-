package com.darkshinra.amdarkchat.utils;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.util.Patterns;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ValidationUtils {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-z0-9_.]{3,24}$");
    private static final Pattern E164_PATTERN = Pattern.compile("^\\+[1-9]\\d{6,14}$");

    private ValidationUtils() {}

    public static boolean isValidEmail(String email) {
        return email != null && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches();
    }

    public static boolean isValidUsername(String username) {
        if (username == null) return false;
        return USERNAME_PATTERN.matcher(username.trim().toLowerCase(Locale.US)).matches();
    }

    public static boolean isStrongPassword(String password) {
        if (password == null || password.length() < 8) return false;
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isLetter(c)) hasLetter = true;
            if (Character.isDigit(c)) hasDigit = true;
        }
        return hasLetter && hasDigit;
    }

    public static boolean isValidOptionalPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) return true;
        return E164_PATTERN.matcher(phone.trim()).matches();
    }

    public static String extractFirstUrl(String text) {
        if (text == null || text.isEmpty()) return null;
        Matcher m = Patterns.WEB_URL.matcher(text);
        if (m.find()) {
            String url = m.group();
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                return "https://" + url;
            }
            return url;
        }
        return null;
    }

    /**
     * Parses WhatsApp-like lightweight formatting (*bold*, _italic_, ~strike~, `mono`)
     */
    public static CharSequence formatChatText(String raw) {
        if (raw == null) return "";
        SpannableStringBuilder sb = new SpannableStringBuilder(raw);
        applySpanPattern(sb, "\\*([^*\\n]+)\\*", () -> new StyleSpan(Typeface.BOLD));
        applySpanPattern(sb, "_([^_\\n]+)_", () -> new StyleSpan(Typeface.ITALIC));
        applySpanPattern(sb, "~([^~\\n]+)~", StrikethroughSpan::new);
        applySpanPattern(sb, "`([^`\\n]+)`", () -> new TypefaceSpan("monospace"));
        return sb;
    }

    private interface SpanFactory {
        Object create();
    }

    private static void applySpanPattern(SpannableStringBuilder sb, String regex, SpanFactory factory) {
        Pattern p = Pattern.compile(regex);
        Matcher m = p.matcher(sb.toString());
        int offset = 0;
        while (m.find()) {
            int start = m.start() - offset;
            int end = m.end() - offset;
            if (start >= 0 && end <= sb.length() && end - start > 2) {
                String inner = m.group(1);
                if (inner != null) {
                    sb.replace(start, end, inner);
                    sb.setSpan(factory.create(), start, start + inner.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    offset += 2;
                }
            }
        }
    }
}
