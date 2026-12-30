package me.hyunseob.droidpod;

import android.content.Context;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import org.json.JSONObject;

/** Mobilerun Portal–compatible local device API (adb ContentProvider and optional RPC). */
final class LocalDeviceApi {
    static final String AUTHORITY = BridgeService.PACKAGE;

    private LocalDeviceApi() {
    }

    static DeviceApiResponse ping(Context ctx) throws Exception {
        return DeviceApiResponse.success("pong");
    }

    static DeviceApiResponse version(Context ctx) throws Exception {
        String v = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
        return DeviceApiResponse.success(v == null ? "" : v);
    }

    static DeviceApiResponse queryA11yTree() throws Exception {
        PhoneAccessibilityService ax = requireAx();
        guardPortalRead(ax);
        AccessibilityNodeInfo root = ax.activeRootForExport();
        Rect screen = screenRect(ax);
        return DeviceApiResponse.successArray(A11yPortalTree.buildFlatTree(root, screen));
    }

    static DeviceApiResponse queryA11yTreeFull(boolean filter) throws Exception {
        PhoneAccessibilityService ax = requireAx();
        guardPortalRead(ax);
        AccessibilityNodeInfo root = ax.activeRootForExport();
        if (root == null) return DeviceApiResponse.error("No active window or root filtered out");
        Rect screen = screenRect(ax);
        JSONObject tree = A11yPortalTree.buildFullTree(root, screen, filter);
        if (tree == null) return DeviceApiResponse.error("No active window or root filtered out");
        return DeviceApiResponse.successObject(tree);
    }

    static DeviceApiResponse queryPhoneState() throws Exception {
        PhoneAccessibilityService ax = requireAx();
        guardPortalRead(ax);
        return DeviceApiResponse.successObject(A11yPortalTree.phoneState(ax));
    }

    static DeviceApiResponse queryState() throws Exception {
        PhoneAccessibilityService ax = requireAx();
        guardPortalRead(ax);
        AccessibilityNodeInfo root = ax.activeRootForExport();
        return DeviceApiResponse.successObject(
                A11yPortalTree.combinedState(root, screenRect(ax), true, true, ax));
    }

    static DeviceApiResponse queryStateFull(boolean filter) throws Exception {
        PhoneAccessibilityService ax = requireAx();
        guardPortalRead(ax);
        AccessibilityNodeInfo root = ax.activeRootForExport();
        if (root == null) return DeviceApiResponse.error("No active window or root filtered out");
        return DeviceApiResponse.successObject(
                A11yPortalTree.combinedState(root, screenRect(ax), filter, false, ax));
    }

    static DeviceApiResponse keyboardInput(Context ctx, String base64Text, boolean clear) throws Exception {
        guardPortalMutate(ctx);
        return KeyboardBridge.input(base64Text, clear);
    }

    static DeviceApiResponse keyboardClear(Context ctx) throws Exception {
        guardPortalMutate(ctx);
        return KeyboardBridge.input("", true);
    }

    static DeviceApiResponse keyboardKey(Context ctx, int keyCode) throws Exception {
        guardPortalMutate(ctx);
        return KeyboardBridge.key(keyCode, requireAx());
    }

    static DeviceApiResponse clickIndex(Context ctx, int index) throws Exception {
        guardPortalMutate(ctx);
        PhoneAccessibilityService ax = requireAx();
        A11yPortalTree.IndexedElement el = A11yPortalTree.findIndex(index);
        if (el == null) {
            return DeviceApiResponse.error("Unknown element index: " + index + " (read a11y_tree first)");
        }
        int x = el.bounds.centerX();
        int y = el.bounds.centerY();
        JSONObject p = new JSONObject().put("x", x).put("y", y).put("return_tree", false);
        JSONObject r = ax.click(p);
        String outcome = r.optString("outcome", "");
        if (BridgeException.SENT.equals(outcome)) {
            return DeviceApiResponse.success("clicked index " + index + " at (" + x + "," + y + ")");
        }
        return DeviceApiResponse.error(r.optString("error_code", "click_failed")
                + ": " + r.optString("hint", ""));
    }

    private static void guardPortalRead(PhoneAccessibilityService ax) throws BridgeException {
        String blocked = ax.sensitiveOnScreen();
        if (blocked != null) throw BridgeException.blockedApp(blocked);
    }

    private static void guardPortalMutate(Context ctx) throws BridgeException {
        if (Prefs.isPaused(ctx)) {
            throw BridgeException.guarded("paused", "DroidPod is paused on the phone.");
        }
        PhoneAccessibilityService ax = requireAx();
        ax.guardInput(false);
        ax.guardScreen(true);
    }

    private static PhoneAccessibilityService requireAx() throws BridgeException {
        PhoneAccessibilityService ax = PhoneAccessibilityService.instance;
        if (ax == null) {
            throw BridgeException.failed("accessibility_disabled",
                    "The DroidPod accessibility service is not enabled on the phone.");
        }
        return ax;
    }

    private static Rect screenRect(PhoneAccessibilityService ax) {
        return ax.screenBoundsForExport();
    }
}