package me.hyunseob.droidpod;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Optional adb route:
 * adb shell am broadcast -a me.hyunseob.droidpod.KEYBOARD -n me.hyunseob.droidpod/.KeyboardBroadcastReceiver
 *   --es cmd input --es base64_text SGVsbG8= --ez clear true
 */
public class KeyboardBroadcastReceiver extends BroadcastReceiver {
    private static final String TAG = "DroidPodKeyboard";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !"me.hyunseob.droidpod.KEYBOARD".equals(intent.getAction())) return;
        int uid = android.os.Binder.getCallingUid();
        if (!ProviderAccessPolicy.isUidAllowed(uid, context.getApplicationInfo().uid)) {
            Log.w(TAG, "Rejected keyboard broadcast from uid=" + uid);
            return;
        }
        String cmd = intent.getStringExtra("cmd");
        try {
            if ("input".equals(cmd)) {
                KeyboardBridge.input(intent.getStringExtra("base64_text"), intent.getBooleanExtra("clear", true));
            } else if ("clear".equals(cmd)) {
                KeyboardBridge.input("", true);
            } else if ("key".equals(cmd)) {
                PhoneAccessibilityService ax = PhoneAccessibilityService.instance;
                if (ax != null) {
                    KeyboardBridge.key(intent.getIntExtra("key_code", 0), ax);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "keyboard broadcast failed", e);
        }
    }
}