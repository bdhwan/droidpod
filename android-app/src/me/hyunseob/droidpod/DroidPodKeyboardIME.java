package me.hyunseob.droidpod;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.provider.Settings;
import android.util.Base64;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Mobilerun Portal–style IME: type Unicode (including Korean) without clipboard or adb input text. */
public class DroidPodKeyboardIME extends InputMethodService {
    private static final String TAG = "DroidPodKeyboardIME";
    private static volatile DroidPodKeyboardIME instance;

    private volatile long inputGeneration;
    private final ImeConnectionEditor editor = new ImeConnectionEditor(
            this::getCurrentInputConnection,
            () -> inputGeneration);

    public static DroidPodKeyboardIME getInstance() {
        return instance;
    }

    public static boolean isSelected(Context ctx) {
        String current = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        String mine = new ComponentName(ctx, DroidPodKeyboardIME.class).flattenToShortString();
        return mine.equals(current);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onStartInput(android.view.inputmethod.EditorInfo attribute, boolean restarting) {
        inputGeneration++;
        super.onStartInput(attribute, restarting);
    }

    @Override
    public void onFinishInput() {
        inputGeneration++;
        super.onFinishInput();
    }

    public boolean inputB64(String base64Text, boolean clear) {
        try {
            byte[] raw = Base64.decode(base64Text, Base64.DEFAULT);
            return inputText(new String(raw, java.nio.charset.StandardCharsets.UTF_8), clear);
        } catch (Exception e) {
            Log.e(TAG, "base64 decode failed", e);
            return false;
        }
    }

    public boolean inputText(String text, boolean clear) {
        ImeConnectionEditor.Result r = editor.inputText(text, clear);
        return r == ImeConnectionEditor.Result.VERIFIED || r == ImeConnectionEditor.Result.ACCEPTED;
    }

    public boolean clearText() {
        return inputText("", true);
    }

    public boolean sendKey(int keyCode) {
        return editor.sendKeyEvent(keyCode, new KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                && editor.sendKeyEvent(keyCode, new KeyEvent(KeyEvent.ACTION_UP, keyCode));
    }

    public boolean hasConnection() {
        return getCurrentInputConnection() != null;
    }

    @Override
    public View onCreateInputView() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        row.setPadding(pad, pad, pad, pad);

        TextView label = new TextView(this);
        label.setText(R.string.keyboard_on);
        label.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(label);

        Button switchBtn = new Button(this);
        switchBtn.setText(R.string.switch_keyboard);
        switchBtn.setAllCaps(false);
        switchBtn.setOnClickListener(v -> openImePickerOrSettings());
        row.addView(switchBtn);
        return row;
    }

    private void openImePickerOrSettings() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && imm.getEnabledInputMethodList().size() > 1) {
            try {
                imm.showInputMethodPicker();
                return;
            } catch (RuntimeException ignored) {
            }
        }
        try {
            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            Log.e(TAG, "Could not open IME settings", e);
        }
    }
}