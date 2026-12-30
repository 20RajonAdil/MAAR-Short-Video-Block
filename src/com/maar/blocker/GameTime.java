package com.maar.blocker;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

/** Game time setting, separate from the short video blocker: games only open inside the saved hours. */
final class GameTime {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("games", Context.MODE_PRIVATE); }
    static boolean locked(Context c) { return prefs(c).getBoolean("locked", false); }

    /** Times are minutes after midnight. A window may run past midnight, e.g. 22:00 to 01:00. */
    static boolean inWindow(int now, int start, int end) {
        return start < end ? now >= start && now < end : now >= start || now < end;
    }

    static boolean isGame(Context c, String pkg) {
        if (prefs(c).getStringSet("extra", new HashSet<String>()).contains(pkg)) return true;
        try {
            ApplicationInfo a = c.getPackageManager().getApplicationInfo(pkg, 0);
            if ((a.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return true;
            // "category" arrived in Android 8 (0 = game); read by name as we build against an older SDK
            return ApplicationInfo.class.getField("category").getInt(a) == 0;
        } catch (Exception e) {
            return false;
        }
    }

    static boolean blocked(Context c, String pkg) {
        if (!locked(c) || pkg.equals(c.getPackageName())) return false;
        Calendar n = Calendar.getInstance();
        int now = n.get(Calendar.HOUR_OF_DAY) * 60 + n.get(Calendar.MINUTE);
        return !inWindow(now, prefs(c).getInt("start", 1200), prefs(c).getInt("end", 1320)) && isGame(c, pkg);
    }

    static String clock(int m) { return String.format(java.util.Locale.UK, "%02d:%02d", m / 60, m % 60); }
}
