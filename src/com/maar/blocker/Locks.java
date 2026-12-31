package com.maar.blocker;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;
import java.util.HashSet;
import java.util.Set;

/** The timed app block and the blocked links. Both stay on when short video blocking is stopped. */
final class Locks {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("locks", Context.MODE_PRIVATE); }

    static Set<String> apps(Context c) { return new HashSet<String>(prefs(c).getStringSet("apps", new HashSet<String>())); }

    static Set<String> links(Context c) { return new HashSet<String>(prefs(c).getStringSet("links", new HashSet<String>())); }

    private static int boot(Context c) { return Settings.Global.getInt(c.getContentResolver(), "boot_count", 0); }

    static void start(Context c, long millis) {
        prefs(c).edit().putLong("until", System.currentTimeMillis() + millis)
            .putLong("elapsed", SystemClock.elapsedRealtime() + millis).putInt("boot", boot(c)).apply();
    }

    static void stop(Context c) { prefs(c).edit().remove("until").remove("elapsed").apply(); }

    /** Time left. Changing the phone's clock does not shorten it unless the phone is also restarted. */
    static long left(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.contains("until")) return 0;
        long ms = p.getInt("boot", -1) == boot(c) ? p.getLong("elapsed", 0) - SystemClock.elapsedRealtime()
            : p.getLong("until", 0) - System.currentTimeMillis();
        return Math.max(0, ms);
    }

    static boolean blocked(Context c, String pkg) { return left(c) > 0 && apps(c).contains(pkg); }

    static boolean blockedLink(Context c, String address) {
        for (String rule : links(c)) if (Links.matches(rule, address)) return true;
        return false;
    }

    /** True while anything is locked, so settings and uninstalling stay protected. */
    static boolean any(Context c) { return GameTime.locked(c) || left(c) > 0 || !links(c).isEmpty(); }
}
