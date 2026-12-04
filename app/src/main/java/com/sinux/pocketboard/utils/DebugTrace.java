package com.sinux.pocketboard.utils;

import android.os.Build;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;

import java.util.ArrayDeque;
import java.util.Locale;

/**
 * Optional recorder of what happens while typing, to find bugs that
 * cannot be reproduced from the outside (for example the cursor
 * jumping backwards).
 *
 * <p>It is OFF unless the user switches it on in Settings, and it
 * keeps only the last {@link #MAX_LINES} lines in memory (nothing is
 * written to disk). It never records the text itself: letters are
 * shown as {@code L}, digits as {@code D} and any other character as
 * {@code p}; letter and digit keys are logged as just "LETTER" or
 * "DIGIT". It does not record at all in password, e-mail and address
 * fields. Turning the setting off clears everything.
 *
 * <p>What it shows is the order of events: which keys reached the
 * keyboard (including cursor keys that a keyboard gesture might
 * send), what the keyboard asked the app to do, and where the app
 * said the cursor ended up. That is enough to tell whether a cursor
 * jump was caused by the keyboard, by the app, or by something else.
 */
public final class DebugTrace {

    private static final int MAX_LINES = 400;

    private static final ArrayDeque<String> LINES = new ArrayDeque<>();

    private static volatile boolean enabled;

    private static long startedAt;

    private DebugTrace() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    /**
     * Called every time an app field gets the keyboard.
     */
    public static synchronized void onStartInput(
            boolean settingOn,
            EditorInfo info,
            boolean restarting) {

        if (!settingOn) {

            // Nothing is kept once the setting is off.
            LINES.clear();
            enabled = false;

            return;
        }

        if (LINES.isEmpty()) {
            startedAt = SystemClock.uptimeMillis();
        }

        if (isSensitive(info)) {

            enabled = false;

            add("-- field excluded: password, e-mail or address --");

            return;
        }

        enabled = true;

        add(String.format(
                Locale.ROOT,
                "START %s restarting=%b inputType=0x%x imeOptions=0x%x",
                info == null ? "?" : info.packageName,
                restarting,
                info == null ? 0 : info.inputType,
                info == null ? 0 : info.imeOptions
        ));
    }

    public static void log(String line) {

        if (!enabled) {
            return;
        }

        synchronized (DebugTrace.class) {
            add(line);
        }
    }

    public static void key(
            boolean down,
            int keyCode,
            int repeatCount) {

        if (!enabled) {
            return;
        }

        log(String.format(
                Locale.ROOT,
                "KEY %s %s repeat=%d",
                down ? "down" : "up  ",
                keyName(keyCode),
                repeatCount
        ));
    }

    /**
     * Name of a key for the trace. Letter and digit keys are not
     * named, so the trace never shows what was typed.
     */
    public static String keyName(int keyCode) {

        if (keyCode >= KeyEvent.KEYCODE_A
                && keyCode <= KeyEvent.KEYCODE_Z) {

            return "LETTER";
        }

        if (keyCode >= KeyEvent.KEYCODE_0
                && keyCode <= KeyEvent.KEYCODE_9) {

            return "DIGIT";
        }

        return KeyEvent.keyCodeToString(keyCode);
    }

    /**
     * What the app reported after an edit: where the cursor is and
     * which part of the text is still being composed.
     */
    public static void selection(
            int oldSelStart,
            int oldSelEnd,
            int newSelStart,
            int newSelEnd,
            int candidatesStart,
            int candidatesEnd) {

        if (!enabled) {
            return;
        }

        String flag = "";

        boolean caretBefore = oldSelStart == oldSelEnd;
        boolean caretNow = newSelStart == newSelEnd;

        if (caretBefore
                && caretNow
                && newSelStart == 0
                && oldSelStart > 1) {

            flag = "   <<< CURSOR JUMPED TO THE START";

        } else if (caretBefore
                && caretNow
                && newSelStart < oldSelStart - 1) {

            flag = "   <<< CURSOR MOVED BACK "
                    + (oldSelStart - newSelStart);
        }

        log(String.format(
                Locale.ROOT,
                "SEL  old=%d-%d new=%d-%d composing=%d-%d%s",
                oldSelStart,
                oldSelEnd,
                newSelStart,
                newSelEnd,
                candidatesStart,
                candidatesEnd,
                flag
        ));
    }

    public static synchronized int lineCount() {
        return LINES.size();
    }

    public static synchronized void clear() {
        LINES.clear();
    }

    public static synchronized String dump() {

        StringBuilder out = new StringBuilder();

        out.append("PocketBoard typing trace | Android ")
                .append(Build.VERSION.SDK_INT)
                .append(" | ")
                .append(Build.MANUFACTURER)
                .append(' ')
                .append(Build.MODEL)
                .append('\n')
                .append("letters = L, digits = D, other characters = p\n");

        for (String line : LINES) {
            out.append(line).append('\n');
        }

        return out.toString();
    }

    /**
     * Letters become L, digits D, other characters p; spaces and
     * line breaks are kept because they matter for the sequence.
     */
    public static String mask(CharSequence text) {

        if (text == null) {
            return "";
        }

        StringBuilder out = new StringBuilder(text.length());

        for (int i = 0; i < text.length(); i++) {

            char c = text.charAt(i);

            if (c == '\n') {
                out.append("\\n");
            } else if (Character.isWhitespace(c)) {
                out.append('_');
            } else if (Character.isLetter(c)) {
                out.append('L');
            } else if (Character.isDigit(c)) {
                out.append('D');
            } else {
                out.append('p');
            }
        }

        return out.toString();
    }

    private static boolean isSensitive(EditorInfo info) {

        if (info == null) {
            return false;
        }

        int type = info.inputType;
        int typeClass = type & InputType.TYPE_MASK_CLASS;
        int variation = type & InputType.TYPE_MASK_VARIATION;

        if (typeClass == InputType.TYPE_CLASS_TEXT) {

            return variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                    || variation == InputType.TYPE_TEXT_VARIATION_URI;
        }

        return typeClass == InputType.TYPE_CLASS_NUMBER
                && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
    }

    private static void add(String line) {

        LINES.addLast(
                "+" + (SystemClock.uptimeMillis() - startedAt)
                        + "ms " + line
        );

        while (LINES.size() > MAX_LINES) {
            LINES.removeFirst();
        }
    }
}
