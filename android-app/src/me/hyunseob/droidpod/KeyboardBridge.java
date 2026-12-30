package me.hyunseob.droidpod;

import android.accessibilityservice.AccessibilityService;
import android.os.SystemClock;
import android.view.KeyEvent;
import org.json.JSONObject;

final class KeyboardBridge {
    private KeyboardBridge() {
    }

    static DeviceApiResponse input(String base64Text, boolean clear) throws Exception {
        PhoneAccessibilityService ax = requireAx();
        ax.guardInput(false);
        ax.guardScreen(true);

        DroidPodKeyboardIME ime = DroidPodKeyboardIME.getInstance();
        if (ime != null && ime.hasConnection()) {
            if (ime.inputB64(base64Text, clear)) {
                return DeviceApiResponse.success("input done via IME (clear=" + clear + ")");
            }
        }
        byte[] raw = android.util.Base64.decode(base64Text, android.util.Base64.DEFAULT);
        String text = new String(raw, java.nio.charset.StandardCharsets.UTF_8);
        try {
            if (ax.setFocusedText(text, clear)) {
                return DeviceApiResponse.success("input done via accessibility (clear=" + clear + ")");
            }
        } catch (BridgeException e) {
            return DeviceApiResponse.error(e.code);
        }
        return DeviceApiResponse.error(
                "input failed (enable DroidPod keyboard with ime enable / ime set, or focus an editable field)");
    }

    static DeviceApiResponse key(int keyCode, PhoneAccessibilityService ax) throws Exception {
        ax.guardInput(false);
        ax.guardScreen(true);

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
        String keyName = keyCodeToPressKeyName(keyCode);
        if (keyName == null) {
            return DeviceApiResponse.error("unsupported_key: key code " + keyCode);
        }
        JSONObject p = new JSONObject();
        p.put("key", keyName);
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

  /** Maps Android key codes to phone_key names; null when there is no supported fallback. */
    private static String keyCodeToPressKeyName(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                return "enter";
            case KeyEvent.KEYCODE_DEL:
                return "backspace";
            case KeyEvent.KEYCODE_FORWARD_DEL:
                return "delete";
            case KeyEvent.KEYCODE_TAB:
                return "tab";
            case KeyEvent.KEYCODE_ESCAPE:
                return "escape";
            case KeyEvent.KEYCODE_MOVE_HOME:
                return "move_home";
            case KeyEvent.KEYCODE_MOVE_END:
                return "move_end";
            case KeyEvent.KEYCODE_PAGE_UP:
                return "page_up";
            case KeyEvent.KEYCODE_PAGE_DOWN:
                return "page_down";
            case KeyEvent.KEYCODE_DPAD_UP:
                return "dpad_up";
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return "dpad_down";
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return "dpad_left";
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return "dpad_right";
            case KeyEvent.KEYCODE_DPAD_CENTER:
                return "dpad_center";
            default:
                return null;
        }
    }

    private static PhoneAccessibilityService requireAx() throws BridgeException {
        PhoneAccessibilityService ax = PhoneAccessibilityService.instance;
        if (ax == null) {
            throw BridgeException.failed("accessibility_disabled",
                    "The DroidPod accessibility service is not enabled on the phone.");
        }
        return ax;
    }
}