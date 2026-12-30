package me.hyunseob.droidpod;

import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.util.Log;
/** ADB-local API compatible with Mobilerun Portal (tree, state, keyboard). */
public class DroidPodContentProvider extends ContentProvider {
    private static final String TAG = "DroidPodContentProvider";
    private static final int PING = 1;
    private static final int VERSION = 2;
    private static final int A11Y_TREE = 3;
    private static final int A11Y_TREE_FULL = 4;
    private static final int PHONE_STATE = 5;
    private static final int STATE = 6;
    private static final int STATE_FULL = 7;
    private static final int KEYBOARD = 8;
    private static final int CLICK_INDEX = 9;

    private static final UriMatcher MATCHER = new UriMatcher(UriMatcher.NO_MATCH);

    static {
        String auth = LocalDeviceApi.AUTHORITY;
        MATCHER.addURI(auth, "ping", PING);
        MATCHER.addURI(auth, "version", VERSION);
        MATCHER.addURI(auth, "a11y_tree", A11Y_TREE);
        MATCHER.addURI(auth, "a11y_tree_full", A11Y_TREE_FULL);
        MATCHER.addURI(auth, "phone_state", PHONE_STATE);
        MATCHER.addURI(auth, "state", STATE);
        MATCHER.addURI(auth, "state_full", STATE_FULL);
        MATCHER.addURI(auth, "keyboard/*", KEYBOARD);
        MATCHER.addURI(auth, "click/index", CLICK_INDEX);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    private void enforceCaller() {
        int callingUid = Binder.getCallingUid();
        int appUid = getContext().getApplicationInfo().uid;
        if (!ProviderAccessPolicy.isUidAllowed(callingUid, appUid)) {
            throw new SecurityException("Caller uid " + callingUid + " is not allowed");
        }
    }

    private void guardNotPaused() throws BridgeException {
        if (Prefs.isPaused(getContext())) {
            throw BridgeException.guarded("paused", "DroidPod is paused on the phone.");
        }
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        enforceCaller();
        MatrixCursor cursor = new MatrixCursor(new String[] {"result"});
        try {
            boolean filter = uri.getBooleanQueryParameter("filter", true);
            DeviceApiResponse response;
            switch (MATCHER.match(uri)) {
                case PING:
                    response = LocalDeviceApi.ping(getContext());
                    break;
                case VERSION:
                    response = LocalDeviceApi.version(getContext());
                    break;
                case A11Y_TREE:
                    guardNotPaused();
                    response = LocalDeviceApi.queryA11yTree();
                    break;
                case A11Y_TREE_FULL:
                    guardNotPaused();
                    response = LocalDeviceApi.queryA11yTreeFull(filter);
                    break;
                case PHONE_STATE:
                    guardNotPaused();
                    response = LocalDeviceApi.queryPhoneState();
                    break;
                case STATE:
                    guardNotPaused();
                    response = LocalDeviceApi.queryState();
                    break;
                case STATE_FULL:
                    guardNotPaused();
                    response = LocalDeviceApi.queryStateFull(filter);
                    break;
                default:
                    response = DeviceApiResponse.error("Unknown endpoint: " + uri.getPath());
                    break;
            }
            cursor.addRow(new Object[] {response.json});
        } catch (BridgeException e) {
            try {
                cursor.addRow(new Object[] {DeviceApiResponse.error(e.code + ": " + e.getMessage()).json});
            } catch (Exception ex) {
                cursor.addRow(new Object[] {"{\"status\":\"error\",\"error\":\"accessibility_disabled\"}"});
            }
        } catch (Exception e) {
            Log.e(TAG, "query failed", e);
            try {
                cursor.addRow(new Object[] {DeviceApiResponse.error(e.getMessage()).json});
            } catch (Exception ex) {
                cursor.addRow(new Object[] {"{\"status\":\"error\"}"});
            }
        }
        return cursor;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        enforceCaller();
        try {
            guardNotPaused();
            DeviceApiResponse response;
            int match = MATCHER.match(uri);
            if (match == CLICK_INDEX) {
                Integer index = values == null ? null : values.getAsInteger("index");
                response = LocalDeviceApi.clickIndex(getContext(), index == null ? 0 : index);
            } else if (match == KEYBOARD) {
                String action = uri.getLastPathSegment();
                ContentValues v = values == null ? new ContentValues() : values;
                if ("input".equals(action)) {
                    response = LocalDeviceApi.keyboardInput(getContext(), v.getAsString("base64_text"),
                            bool(v, "clear", true));
                } else if ("clear".equals(action)) {
                    response = LocalDeviceApi.keyboardClear(getContext());
                } else if ("key".equals(action)) {
                    Integer code = v.getAsInteger("key_code");
                    response = LocalDeviceApi.keyboardKey(getContext(), code == null ? 0 : code);
                } else {
                    response = DeviceApiResponse.error("Unknown keyboard action");
                }
            } else {
                response = DeviceApiResponse.error("Unsupported insert: " + uri.getPath());
            }
            return resultUri(response);
        } catch (BridgeException e) {
            try {
                return resultUri(DeviceApiResponse.error(e.code));
            } catch (Exception ex) {
                return Uri.parse("content://" + LocalDeviceApi.AUTHORITY + "/result?status=error");
            }
        } catch (Exception e) {
            try {
                return resultUri(DeviceApiResponse.error(e.getMessage()));
            } catch (Exception ex) {
                return Uri.parse("content://" + LocalDeviceApi.AUTHORITY + "/result?status=error");
            }
        }
    }

    private static boolean bool(ContentValues v, String key, boolean defaultValue) {
        Boolean b = v.getAsBoolean(key);
        return b == null ? defaultValue : b;
    }

    private static Uri resultUri(DeviceApiResponse response) throws Exception {
        return Uri.parse("content://" + LocalDeviceApi.AUTHORITY + "/result?payload="
                + Uri.encode(response.json));
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.item/json";
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}