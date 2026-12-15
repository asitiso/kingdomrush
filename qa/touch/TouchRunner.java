package kr.sanseong.qa.touch;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Self-instrumentation for a named, dedicated test AVD. Does not start or restart the game. */
public final class TouchRunner extends Instrumentation {
    private static final String GAME = "kr.sanseong.game";
    private static final Pattern ZOOM = Pattern.compile("전장\\s*배율\\s*(\\d+)\\s*(?:퍼센트|%)");
    private static final int MOVES = 18;
    private Bundle args;
    private UiAutomation device;
    private int injected, active;
    private long downAt;
    private final MotionEvent.PointerProperties[] fingers = new MotionEvent.PointerProperties[2];
    private final MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[2];

    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        args = arguments == null ? Bundle.EMPTY : arguments;
        start();
    }

    private int number(String key, int min, int max) {
        String value = args.getString(key);
        if (value == null) throw new IllegalArgumentException("Missing " + key);
        int n = Integer.parseInt(value);
        if (n < min || n > max) throw new IllegalArgumentException(key + " out of range");
        return n;
    }

    private AccessibilityNodeInfo gameRoot() {
        long deadline=SystemClock.uptimeMillis()+4000;
        String active="no active accessibility window";
        do {
            AccessibilityNodeInfo root=device.getRootInActiveWindow();
            if(root!=null) {
                active=String.valueOf(root.getPackageName());
                if(GAME.equals(active)) return root;
                root.recycle();
            }
            SystemClock.sleep(80);
        } while(SystemClock.uptimeMillis()<deadline);
        throw new IllegalStateException("Open the battle in "+GAME+" first; active window: "+active);
    }

    private static int zoom(AccessibilityNodeInfo node, int depth) {
        if (depth > 48) return -1;
        CharSequence desc = node.getContentDescription();
        if (desc != null) {
            Matcher match = ZOOM.matcher(desc);
            if (match.find()) return Integer.parseInt(match.group(1));
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            try {
                int result = zoom(child, depth + 1);
                if (result >= 0) return result;
            } finally { child.recycle(); }
        }
        return -1;
    }

    private void send(int action, int count) {
        MotionEvent event = MotionEvent.obtain(downAt, SystemClock.uptimeMillis(), action, count, fingers, coords,
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try {
            if (!device.injectInputEvent(event, true)) throw new IllegalStateException("Rejected touch action " + action);
        } finally { event.recycle(); }
        injected++;
        active = count;
        int type = action & MotionEvent.ACTION_MASK;
        if (type == MotionEvent.ACTION_UP || type == MotionEvent.ACTION_CANCEL) active = 0;
        if (type == MotionEvent.ACTION_POINTER_UP) active--;
    }

    private static void inside(Rect bounds, int x, int y) {
        if (!bounds.contains(x, y)) throw new IllegalArgumentException("Finger lies outside game window " + bounds);
    }

    private void gesture(boolean pinch, int x, int y, int endX, int endY, int startRadius, int endRadius,
                         int duration) {
        for (int i = 0; i < 2; i++) {
            fingers[i] = new MotionEvent.PointerProperties();
            fingers[i].id = i;
            fingers[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].pressure = 1f;
            coords[i].size = 0.04f;
            coords[i].y = y;
        }
        coords[0].x = x - startRadius;
        coords[1].x = x + startRadius;
        downAt = SystemClock.uptimeMillis();
        send(MotionEvent.ACTION_DOWN, 1);
        if (pinch) send(MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2);
        for (int k = 1; k <= MOVES; k++) {
            SystemClock.sleep(Math.max(1L, downAt + k * duration / MOVES - SystemClock.uptimeMillis()));
            float t = k / (float) MOVES;
            float radius = startRadius + (endRadius - startRadius) * t;
            coords[0].x = x + (endX - x) * t - radius;
            coords[0].y = y + (endY - y) * t;
            coords[1].x = x + (endX - x) * t + radius;
            coords[1].y = coords[0].y;
            send(MotionEvent.ACTION_MOVE, pinch ? 2 : 1);
        }
        if (pinch) send(MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2);
        send(MotionEvent.ACTION_UP, 1);
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        int code = Activity.RESULT_CANCELED;
        try {
            device = getUiAutomation();
            AccessibilityNodeInfo root = gameRoot();
            int before;
            Rect bounds = new Rect();
            try {
                root.getBoundsInScreen(bounds);
                before = zoom(root, 0);
            } finally { root.recycle(); }
            String kind = args.getString("gesture", "");
            boolean pinch = kind.equals("Pinch");
            if (!pinch && !kind.equals("Swipe")) throw new IllegalArgumentException("Unknown gesture");
            String expect = args.getString("expectZoom", "None");
            if (!expect.equals("In") && !expect.equals("Out") && !expect.equals("None")) {
                throw new IllegalArgumentException("Unknown expected zoom");
            }
            if (!expect.equals("None") && before < 0) throw new IllegalStateException("Zoom HUD missing before touch");
            int x = number("x", 0, 10000), y = number("y", 0, 10000);
            int endX = number("toX", 0, 10000), endY = number("toY", 0, 10000);
            int a = pinch ? number("startRadius", 1, 4000) : 0;
            int b = pinch ? number("endRadius", 1, 4000) : 0;
            inside(bounds, x - a, y);
            inside(bounds, x + a, y);
            inside(bounds, endX - b, endY);
            inside(bounds, endX + b, endY);
            if (x == endX && y == endY && a == b) throw new IllegalArgumentException("No movement");
            gesture(pinch, x, y, endX, endY, a, b, number("duration", 120, 3000));
            int after;
            long deadline = SystemClock.uptimeMillis() + 1500L;
            do {
                SystemClock.sleep(50);
                root = gameRoot();
                try { after = zoom(root, 0); } finally { root.recycle(); }
                if (expect.equals("None") || (after >= 0 && (expect.equals("In") ? after > before : after < before))) break;
            } while (SystemClock.uptimeMillis() < deadline);
            if (!expect.equals("None") && (after < 0 || (expect.equals("In") ? after <= before : after >= before))) {
                throw new IllegalStateException("Zoom failed to change as expected. Before " + before + ", after " + after);
            }
            result.putString("touchResult", kind + " PASS, injected=" + injected + ", zoom=" + before + "->" + after);
            code = Activity.RESULT_OK;
        } catch (RuntimeException failure) {
            if (active > 0) {
                try { send(MotionEvent.ACTION_CANCEL, active); } catch (RuntimeException ignored) { }
            }
            result.putString("touchError", failure.getClass().getSimpleName() + " " + failure.getMessage());
        } finally { finish(code, result); }
    }
}
