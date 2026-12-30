package me.hyunseob.droidpod;

import android.os.SystemClock;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;

/** Types into the active {@link InputConnection} (DroidPod keyboard IME). */
final class ImeConnectionEditor {
    private static final long RETRY_MS = 100;

    enum Result {
        VERIFIED, ACCEPTED, REJECTED, NO_CONNECTION
    }

  private final InputConnectionProvider connections;
    private final GenerationProvider generations;

    interface InputConnectionProvider {
        InputConnection get();
    }

    interface GenerationProvider {
        long get();
    }

    ImeConnectionEditor(InputConnectionProvider connections, GenerationProvider generations) {
        this.connections = connections;
        this.generations = generations;
    }

    Result inputText(String text, boolean clear) {
        long gen = generations.get();
        for (int attempt = 0; attempt < 2; attempt++) {
            if (generations.get() != gen) return Result.REJECTED;
            InputConnection ic = connections.get();
            if (ic == null) {
                if (attempt == 0) {
                    SystemClock.sleep(RETRY_MS);
                    continue;
                }
                return Result.NO_CONNECTION;
            }
            try {
                ic.finishComposingText();
            } catch (RuntimeException ignored) {
            }
            ExtractedText extracted = ic.getExtractedText(new ExtractedTextRequest(), 0);
            String before = extracted == null || extracted.text == null ? "" : extracted.text.toString();
            int start = clear ? 0 : Math.min(
                    Math.max(0, extracted == null ? 0 : extracted.selectionStart),
                    before.length());
            int end = clear ? before.length() : Math.min(
                    Math.max(0, extracted == null ? before.length() : extracted.selectionEnd),
                    before.length());
            if (!ic.setSelection(start, end)) {
                if (attempt == 0) {
                    SystemClock.sleep(RETRY_MS);
                    continue;
                }
                if (!clear) {
                    if (ic.commitText(text, 1)) return Result.ACCEPTED;
                }
                return Result.REJECTED;
            }
            if (!ic.commitText(clear ? text : text, 1)) {
                return Result.REJECTED;
            }
            SystemClock.sleep(RETRY_MS);
            if (generations.get() != gen) return Result.REJECTED;
            ExtractedText after = ic.getExtractedText(new ExtractedTextRequest(), 0);
            String afterText = after == null || after.text == null ? "" : after.text.toString();
            String expected = clear ? text : before.substring(0, start) + text + before.substring(end);
            if (afterText.equals(expected) || afterText.contains(text)) {
                return Result.VERIFIED;
            }
            return Result.ACCEPTED;
        }
        return Result.REJECTED;
    }

    boolean sendKeyEvent(int keyCode, android.view.KeyEvent event) {
        InputConnection ic = connections.get();
        if (ic == null) return false;
        ic.sendKeyEvent(event);
        return true;
    }
}