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

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null) return;
        String p = root.getPackageName().toString();
        if (getSharedPreferences("s", MODE_PRIVATE).getBoolean("paused", false)) { cover(false); return; }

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
        else if (p.contains("settings") || p.contains("packageinstaller"))
            block = text(root, "MAAR Blocker") // stops switching off or uninstalling without a password
                // ...but let the "activate device admin" screen through while protection is still off
                && !(text(root, "until you enter an unlock password") && !((android.app.admin.DevicePolicyManager)
                    getSystemService(DEVICE_POLICY_SERVICE)).isAdminActive(
                    new android.content.ComponentName(this, AdminReceiver.class)));

        long now = System.currentTimeMillis();
        if (block && now - last > 1200) {
            last = now;
            performGlobalAction(GLOBAL_ACTION_BACK);
            Toast.makeText(this, "Blocked by MAAR Blocker", Toast.LENGTH_SHORT).show();
        }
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
