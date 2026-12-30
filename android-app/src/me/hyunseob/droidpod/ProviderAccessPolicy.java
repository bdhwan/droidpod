package me.hyunseob.droidpod;

/** Who may call the local ContentProvider (shell via adb, root, or this app). */
final class ProviderAccessPolicy {
    private static final int ROOT_UID = 0;
  // `adb shell content ...` uses the shell user on supported Android versions.
    private static final int SHELL_UID = 2000;

    private ProviderAccessPolicy() {
    }

    static boolean isUidAllowed(int callingUid, int appUid) {
        return callingUid == appUid || callingUid == SHELL_UID || callingUid == ROOT_UID;
    }
}