package com.sinux.pocketboard.utils;

import android.view.KeyEvent;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;

/**
 * Passes every call to the real connection unchanged and, while the
 * typing trace is on, writes down which edits the keyboard asked the
 * app to make (text is masked, see {@link DebugTrace}).
 */
public class TracingInputConnection extends InputConnectionWrapper {

    public TracingInputConnection(InputConnection target) {
        super(target, true);
    }

    @Override
    public boolean commitText(
            CharSequence text,
            int newCursorPosition) {

        DebugTrace.log(
                "  commit \"" + DebugTrace.mask(text)
                        + "\" cursor=" + newCursorPosition
        );

        return super.commitText(text, newCursorPosition);
    }

    @Override
    public boolean setComposingText(
            CharSequence text,
            int newCursorPosition) {

        DebugTrace.log(
                "  compose \"" + DebugTrace.mask(text)
                        + "\" cursor=" + newCursorPosition
        );

        return super.setComposingText(text, newCursorPosition);
    }

    @Override
    public boolean finishComposingText() {

        DebugTrace.log("  finishComposing");

        return super.finishComposingText();
    }

    @Override
    public boolean deleteSurroundingText(
            int beforeLength,
            int afterLength) {

        DebugTrace.log(
                "  delete before=" + beforeLength
                        + " after=" + afterLength
        );

        return super.deleteSurroundingText(beforeLength, afterLength);
    }

    @Override
    public boolean deleteSurroundingTextInCodePoints(
            int beforeLength,
            int afterLength) {

        DebugTrace.log(
                "  deleteCodePoints before=" + beforeLength
                        + " after=" + afterLength
        );

        return super.deleteSurroundingTextInCodePoints(
                beforeLength,
                afterLength
        );
    }

    @Override
    public boolean setSelection(
            int start,
            int end) {

        DebugTrace.log("  setSelection " + start + "-" + end);

        return super.setSelection(start, end);
    }

    @Override
    public boolean setComposingRegion(
            int start,
            int end) {

        DebugTrace.log("  setComposingRegion " + start + "-" + end);

        return super.setComposingRegion(start, end);
    }

    @Override
    public boolean beginBatchEdit() {

        DebugTrace.log("  batch begin");

        return super.beginBatchEdit();
    }

    @Override
    public boolean endBatchEdit() {

        DebugTrace.log("  batch end");

        return super.endBatchEdit();
    }

    @Override
    public boolean sendKeyEvent(KeyEvent event) {

        if (event != null) {

            DebugTrace.log(
                    "  sendKey "
                            + (event.getAction() == KeyEvent.ACTION_DOWN
                            ? "down "
                            : "up   ")
                            + DebugTrace.keyName(event.getKeyCode())
            );
        }

        return super.sendKeyEvent(event);
    }
}
