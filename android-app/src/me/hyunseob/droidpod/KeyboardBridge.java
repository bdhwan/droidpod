package me.hyunseob.droidpod;

import android.accessibilityservice.AccessibilityService;
import android.os.SystemClock;
import android.view.KeyEvent;
import org.json.JSONObject;

final class KeyboardBridge {
    private KeyboardBridge() {
    }

    static DeviceApiResponse input(String base64Text, boolean clear) throws Exception {
        DroidPodKeyboardIME ime = DroidPodKeyboardIME.getInstance();
        if (ime != null && ime.hasConnection()) {
            if (ime.inputB64(base64Text, clear)) {
                return DeviceApiResponse.success("input done via IME (clear=" + clear + ")");
            }
        }
        byte[] raw = android.util.Base64.decode(base64Text, android.util.Base64.DEFAULT);
        String text = new String(raw, java.nio.charset.StandardCharsets.UTF_8);
        PhoneAccessibilityService ax = PhoneAccessibilityService.instance;
        if (ax != null) {
            try {
                if (ax.setFocusedText(text, clear)) {
                    return DeviceApiResponse.success("input done via accessibility (clear=" + clear + ")");
                }
            } catch (BridgeException ignored) {
            }
        }
        return DeviceApiResponse.error(
                "input failed (enable DroidPod keyboard with ime enable / ime set, or focus an editable field)");
    }

    static DeviceApiResponse key(int keyCode, PhoneAccessibilityService ax) throws Exception {
        switch (keyCode) {
            case KeyEvent.KEYCODE_BACK:
                return global(ax, AccessibilityService.GLOBAL_ACTION_BACK, "back");
            case KeyEvent.KEYCODE_HOME:
                return global(ax, AccessibilityService.GLOBAL_ACTION_HOME, "home");
            case KeyEvent.KEYCODE_APP_SWITCH:
                return global(ax, AccessibilityService.GLOBAL_ACTION_RECENTS, "recents");
            default:
                break;
        }
        DroidPodKeyboardIME ime = DroidPodKeyboardIME.getInstance();
        if (ime != null && ime.hasConnection() && ime.sendKey(keyCode)) {
            return DeviceApiResponse.success("key " + keyCode + " sent via IME");
        }
        JSONObject p = new JSONObject();
        p.put("key", keyCodeName(keyCode));
        try {
            JSONObject r = ax.pressKey(p, SystemClock.uptimeMillis() + 5000);
            if (BridgeException.SENT.equals(r.optString("outcome"))) {
                return DeviceApiResponse.success("key " + keyCode + " sent");
            }
            return DeviceApiResponse.error(r.optString("error_code", "key_failed"));
        } catch (BridgeException e) {
            return DeviceApiResponse.error(e.code);
        }
    }

    private static DeviceApiResponse global(PhoneAccessibilityService ax, int action, String name) throws Exception {
        if (!ax.performGlobalAction(action)) {
            return DeviceApiResponse.error("global action refused: " + name);
        }
        return DeviceApiResponse.success(name);
    }

    private static String keyCodeName(int keyCode) {
        if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) return "enter";
        if (keyCode == KeyEvent.KEYCODE_DEL) return "backspace";
        if (keyCode == KeyEvent.KEYCODE_FORWARD_DEL) return "delete";
        return "enter";
    }
}