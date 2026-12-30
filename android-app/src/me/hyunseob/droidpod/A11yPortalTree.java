package me.hyunseob.droidpod;

import android.graphics.Rect;
import android.os.Build;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Mobilerun Portal–style accessibility exports: flat indexed elements and full
 * hierarchies. Applies the same Sensitive App Guard / pairing redaction as {@link ScreenTree}.
 */
final class A11yPortalTree {
    private static final int MIN_ELEMENT_PX = 6;
    private static final float VISIBILITY_THRESHOLD = 0.01f;
    private static final int MAX_DEPTH = 60;

    /** Last flat export, for {@link #clickByIndex(int)}. */
    static volatile List<IndexedElement> lastFlat = new ArrayList<>(0);

    static final class IndexedElement {
        final int index;
        final Rect bounds = new Rect();
        final String className;
        final String resourceId;
        final String text;

        IndexedElement(int index, Rect b, String className, String resourceId, String text) {
            this.index = index;
            bounds.set(b);
            this.className = className;
            this.resourceId = resourceId;
            this.text = text;
        }
    }

    private A11yPortalTree() {
    }

    static JSONArray buildFlatTree(AccessibilityNodeInfo root, Rect screen) throws Exception {
        List<IndexedElement> elements = new ArrayList<>();
        JSONArray out = new JSONArray();
        if (root == null) {
            lastFlat = elements;
            return out;
        }
        int[] next = {1};
        collectFlat(root, screen, elements, out, next, 0, new HashSet<>());
        lastFlat = elements;
        return out;
    }

    private static void collectFlat(AccessibilityNodeInfo node, Rect screen, List<IndexedElement> elements,
            JSONArray out, int[] nextIndex, int depth, Set<Integer> path) throws Exception {
        if (node == null || depth > MAX_DEPTH) return;
        if (PhoneAccessibilityService.isActivityLogNode(node)) return;
        int key = System.identityHashCode(node);
        if (path.contains(key)) return;
        path.add(key);

        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        boolean onScreen = Rect.intersects(rect, screen)
                && rect.width() >= MIN_ELEMENT_PX && rect.height() >= MIN_ELEMENT_PX
                && node.isVisibleToUser();

        AccessibilityNodeInfo child;
        if (onScreen && !PhoneAccessibilityService.isProtectedNode(node)) {
            ScreenTree.N n = ScreenTree.describe(node);
            if (!n.hidden) {
                int index = nextIndex[0]++;
                String label = flatLabel(n);
                JSONObject o = new JSONObject();
                o.put("index", index);
                o.put("resourceId", n.resId.isEmpty() ? "" : node.getViewIdResourceName());
                o.put("className", n.cls);
                o.put("text", label);
                o.put("bounds", boundsString(rect));
                o.put("clickable", n.clickable);
                o.put("focusable", node.isFocusable());
                o.put("editable", n.editable);
                o.put("scrollable", n.scrollable);
                o.put("checked", n.checked);
                o.put("enabled", n.enabled);
                out.put(o);
                elements.add(new IndexedElement(index, rect, n.cls, n.resId, label));
            }
        }

        int cc = node.getChildCount();
        for (int i = 0; i < cc; i++) {
            child = node.getChild(i);
            if (child == null) continue;
            collectFlat(child, screen, elements, out, nextIndex, depth + 1, path);
        }
        path.remove(key);
    }

    private static String flatLabel(ScreenTree.N n) {
        if (!n.text.isEmpty()) return n.text;
        if (!n.desc.isEmpty()) return n.desc;
        if (!n.resId.isEmpty()) return n.resId;
        return n.cls;
    }

    static JSONObject buildFullTree(AccessibilityNodeInfo root, Rect screen, boolean filter) throws Exception {
        if (root == null) return null;
        Rect bounds = filter ? screen : null;
        return nodeFullJson(root, bounds, 0, new HashSet<>());
    }

    private static JSONObject nodeFullJson(AccessibilityNodeInfo node, Rect screenBounds, int depth,
            Set<Integer> path) throws Exception {
        if (node == null || depth > MAX_DEPTH) return null;
        if (PhoneAccessibilityService.isActivityLogNode(node)) return null;
        int key = System.identityHashCode(node);
        if (path.contains(key)) return null;
        path.add(key);

        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        boolean passes = screenBounds == null || visibleFraction(rect, screenBounds) >= VISIBILITY_THRESHOLD;

        JSONArray children = new JSONArray();
        int cc = node.getChildCount();
        for (int i = 0; i < cc; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null || child == node) continue;
            JSONObject cj = nodeFullJson(child, screenBounds, depth + 1, path);
            if (cj != null) children.put(cj);
        }

        path.remove(key);
        if (!passes && children.length() == 0) return null;
        if (PhoneAccessibilityService.isProtectedNode(node)) return children.length() == 0 ? null : wrapChildrenOnly(children);

        ScreenTree.N n = ScreenTree.describe(node);
        if (n.hidden && children.length() == 0) return null;

        JSONObject o = new JSONObject();
        o.put("resourceId", node.getViewIdResourceName() == null ? "" : node.getViewIdResourceName());
        o.put("className", node.getClassName() == null ? "" : node.getClassName().toString());
        o.put("packageName", node.getPackageName() == null ? "" : node.getPackageName().toString());
        o.put("text", n.hidden ? "" : n.text);
        o.put("contentDescription", n.hidden ? "" : n.desc);
        o.put("hint", n.hidden ? "" : n.hint);
        o.put("boundsInScreen", boundsObject(rect));
        o.put("isClickable", node.isClickable());
        o.put("isLongClickable", node.isLongClickable());
        o.put("isFocusable", node.isFocusable());
        o.put("isFocused", node.isFocused());
        o.put("isSelected", node.isSelected());
        o.put("isCheckable", node.isCheckable());
        o.put("isChecked", node.isChecked());
        o.put("isEnabled", node.isEnabled());
        o.put("isVisibleToUser", node.isVisibleToUser());
        o.put("isEditable", node.isEditable());
        o.put("isScrollable", node.isScrollable());
        o.put("isPassword", n.password);
        o.put("children", children);
        return o;
    }

    private static JSONObject wrapChildrenOnly(JSONArray children) throws Exception {
        JSONObject o = new JSONObject();
        o.put("resourceId", "");
        o.put("className", "");
        o.put("packageName", "");
        o.put("text", "");
        o.put("contentDescription", "");
        o.put("hint", "");
        o.put("boundsInScreen", boundsObject(new Rect()));
        o.put("children", children);
        return o;
    }

    static JSONObject phoneState(PhoneAccessibilityService ax) throws Exception {
        ax.sensitiveOnScreen();
        JSONObject o = new JSONObject();
        String pkg = ax.foregroundPackage();
        o.put("packageName", pkg == null ? "" : pkg);
        o.put("currentApp", pkg == null ? "" : pkg);
        o.put("activityName", ax.lastActivityClass);
        o.put("keyboardVisible", ax.isImeVisible());
        AccessibilityNodeInfo focused = ax.getFocusedElementForExport();
        JSONObject fe = new JSONObject();
        if (focused != null) {
            ScreenTree.N n = ScreenTree.describe(focused);
            boolean hide = n.hidden || PhoneAccessibilityService.isProtectedNode(focused);
            fe.put("text", hide ? "" : ScreenTree.clip(n.text, 200));
            fe.put("className", n.cls);
            fe.put("resourceId", n.resId);
            fe.put("editable", n.editable);
        } else {
            fe.put("text", JSONObject.NULL);
            fe.put("className", "");
            fe.put("resourceId", "");
            fe.put("editable", false);
        }
        o.put("focusedElement", fe);
        o.put("isEditable", focused != null && focused.isEditable());
        o.put("screen_on", ax.isScreenOn());
        o.put("is_locked", ax.isLocked());
        return o;
    }

    static JSONObject combinedState(AccessibilityNodeInfo root, Rect screen, boolean filterFull,
            boolean flatNotFull, PhoneAccessibilityService ax) throws Exception {
        JSONObject o = new JSONObject();
        if (flatNotFull) {
            o.put("a11y_tree", buildFlatTree(root, screen));
        } else {
            JSONObject full = buildFullTree(root, screen, filterFull);
            o.put("a11y_tree", full == null ? JSONObject.NULL : full);
        }
        o.put("phone_state", phoneState(ax));
        return o;
    }

    static IndexedElement findIndex(int index) {
        for (IndexedElement e : lastFlat) {
            if (e.index == index) return e;
        }
        return null;
    }

    private static float visibleFraction(Rect r, Rect screen) {
        if (!Rect.intersects(r, screen)) return 0f;
        Rect clip = new Rect(r);
        if (!clip.intersect(screen)) return 0f;
        float area = (float) r.width() * r.height();
        if (area <= 0f) return 0f;
        return (clip.width() * clip.height()) / area;
    }

    private static JSONObject boundsObject(Rect r) throws Exception {
        JSONObject b = new JSONObject();
        b.put("left", r.left);
        b.put("top", r.top);
        b.put("right", r.right);
        b.put("bottom", r.bottom);
        return b;
    }

    private static String boundsString(Rect r) {
        return r.left + ", " + r.top + ", " + r.right + ", " + r.bottom;
    }
}