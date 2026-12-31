package com.maar.blocker;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import android.widget.Toast;

public class BlockService extends AccessibilityService {
    private long last;
    private TextView cover;
    private String front = "";
    private final android.os.Handler timer = new android.os.Handler();
    // A running app sends few or no events, so also check every few seconds for the window closing.
    private final Runnable tick = new Runnable() {
        public void run() {
            AccessibilityNodeInfo r = getRootInActiveWindow();
            stopLink(r);
            stopApp(r != null && r.getPackageName() != null ? r.getPackageName().toString() : front);
            timer.postDelayed(this, 5000);
        }
    };

    @Override protected void onServiceConnected() {
        timer.removeCallbacks(tick);
        timer.post(tick);
    }

    @Override public boolean onUnbind(android.content.Intent i) {
        timer.removeCallbacks(tick);
        return super.onUnbind(i);
    }

    private static final String[] ADDRESS_BARS = {
        "com.android.chrome:id/url_bar", "com.chrome.beta:id/url_bar", "com.brave.browser:id/url_bar",
        "com.microsoft.emmx:id/url_bar", "com.sec.android.app.sbrowser:id/location_bar_edit_text",
        "org.mozilla.firefox:id/mozac_browser_toolbar_url_view", "com.opera.browser:id/url_field",
        "com.duckduckgo.mobile.android:id/omnibarTextInput" };

    /** Leaves a browser page whose address is on the blocked list. */
    private void stopLink(AccessibilityNodeInfo root) {
        if (root == null || root.getPackageName() == null || Locks.links(this).isEmpty()) return;
        String p = root.getPackageName().toString();
        for (String bar : ADDRESS_BARS) {
            if (!bar.startsWith(p + ":")) continue;
            for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(bar)) {
                // Not while the address is still being typed.
                if (!n.isVisibleToUser() || n.isFocused() || n.getText() == null) continue;
                long now = System.currentTimeMillis();
                if (now - last > 1200 && Locks.blockedLink(this, n.getText().toString())) {
                    last = now;
                    performGlobalAction(GLOBAL_ACTION_BACK);
                    Toast.makeText(this, "This website is blocked by MAAR Blocker", Toast.LENGTH_SHORT).show();
                }
            }
        }
    }

    private void stopApp(String pkg) {
        if (!Locks.blocked(this, pkg)) return;
        front = "";
        performGlobalAction(GLOBAL_ACTION_HOME);
        int[] w = Locks.window(this, pkg);
        Toast.makeText(this, w[0] == w[1] ? "This app is always blocked"
            : "Blocked until " + Locks.clock(w[0]), Toast.LENGTH_SHORT).show();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && e.getPackageName() != null) {
            front = e.getPackageName().toString();
            stopApp(front);
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null) return;
        String p = root.getPackageName().toString();
        stopLink(root);
        boolean paused = getSharedPreferences("s", MODE_PRIVATE).getBoolean("paused", false);
        boolean settings = p.contains("settings") || p.contains("packageinstaller")
            || p.contains("permissioncontroller");
        // While anything is locked, settings stay protected even if short video blocking is stopped.
        if (paused && !(settings && Locks.any(this))) { cover(false); return; }

        boolean tiktok = p.equals("com.zhiliaoapp.musically") || p.equals("com.ss.android.ugc.trill");
        // TikTok: cover the feed but leave the bottom bar, so + (upload) and Profile still work.
        cover(tiktok && (text(root, "For You") || (cover != null && text(root, "Following") && !text(root, "Followers"))));

        boolean block = false;
        if (p.equals("com.google.android.youtube"))
            block = id(root, p, "reel_recycler") || id(root, p, "reel_player_page_container");
        else if (p.equals("com.instagram.android"))
            block = id(root, p, "clips_viewer_view_pager");
        else if (p.equals("com.facebook.katana") || p.equals("com.facebook.lite"))
            block = text(root, "Original audio") || text(root, "Reel details");
        else if (tiktok)
            block = text(root, "Add comment");
        // Stops schedules being dodged by changing the phone's clock or time zone.
        else if (settings && !Locks.times(this).getAll().isEmpty() && (text(root, "Set time automatically")
                || text(root, "Automatic date and time") || text(root, "Set time zone automatically")
                || text(root, "Automatic time zone"))) {
            performGlobalAction(GLOBAL_ACTION_HOME);
            Toast.makeText(this, "Date and time are locked while app schedules are on", Toast.LENGTH_SHORT).show();
            return;
        }
        // Any settings or uninstall screen naming the app (device admin, accessibility, app info) goes Home.
        else if (settings && text(root, "MAAR Blocker") && !activating(root, p)) {
            performGlobalAction(GLOBAL_ACTION_HOME);
            Toast.makeText(this, "Enter the 3 passwords in MAAR Blocker first", Toast.LENGTH_SHORT).show();
            return;
        }

        long now = System.currentTimeMillis();
        if (block && now - last > 1200) {
            last = now;
            performGlobalAction(GLOBAL_ACTION_BACK);
            Toast.makeText(this, "Blocked by MAAR Blocker", Toast.LENGTH_SHORT).show();
        }
    }

    /** Lets the "activate device admin" screen through, only while the admin is not active yet. */
    private boolean activating(AccessibilityNodeInfo root, String p) {
        android.app.admin.DevicePolicyManager d =
            (android.app.admin.DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        if (d.isAdminActive(new android.content.ComponentName(this, AdminReceiver.class))) return false;
        if (p.contains("packageinstaller") || text(root, "Uninstall") || text(root, "Force stop")) return false;
        return text(root, "until you enter an unlock password")
            || System.currentTimeMillis() < getSharedPreferences("s", MODE_PRIVATE).getLong("grace", 0);
    }

    private boolean id(AccessibilityNodeInfo root, String pkg, String name) {
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(pkg + ":id/" + name))
            if (n.isVisibleToUser()) return true;
        return false;
    }

    private boolean text(AccessibilityNodeInfo root, String t) {
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(t))
            if (n.isVisibleToUser()) return true;
        return false;
    }

    private void cover(boolean show) {
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (show && cover == null) {
            cover = new TextView(this);
            cover.setText("TikTok feed blocked\nTap + below to upload");
            cover.setTextSize(22);
            cover.setTextColor(Color.WHITE);
            cover.setBackgroundColor(Color.BLACK);
            cover.setGravity(Gravity.CENTER);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.86),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.OPAQUE);
            lp.gravity = Gravity.TOP;
            wm.addView(cover, lp);
        } else if (!show && cover != null) {
            wm.removeView(cover);
            cover = null;
        }
    }

    @Override public void onInterrupt() { }
}
