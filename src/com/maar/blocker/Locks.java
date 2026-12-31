package com.maar.blocker;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

/** Daily app schedules and blocked links. Both stay on when short video blocking is stopped. */
final class Locks {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("locks", Context.MODE_PRIVATE); }
    static SharedPreferences times(Context c) { return c.getSharedPreferences("schedules", Context.MODE_PRIVATE); }
    static Set<String> links(Context c) { return new HashSet<String>(prefs(c).getStringSet("links", new HashSet<String>())); }

    /** Minutes after midnight. The same start and end means blocked all day, every day. */
    static void set(Context c, String pkg, int start, int end) { times(c).edit().putString(pkg, start + "," + end).apply(); }
    static void remove(Context c, String pkg) { times(c).edit().remove(pkg).apply(); }
    static int[] window(Context c, String pkg) {
        String v = times(c).getString(pkg, null);
        if (v == null) return null;
        String[] s = v.split(",");
        return new int[] { Integer.parseInt(s[0]), Integer.parseInt(s[1]) };
    }

    /** True outside the app's allowed hours, in the phone's own time zone. Windows may pass midnight. */
    static boolean blocked(Context c, String pkg) {
        int[] w = window(c, pkg);
        if (w == null) return false;
        if (w[0] == w[1]) return true;
        Calendar n = Calendar.getInstance();
        int now = n.get(Calendar.HOUR_OF_DAY) * 60 + n.get(Calendar.MINUTE);
        boolean open = w[0] < w[1] ? now >= w[0] && now < w[1] : now >= w[0] || now < w[1];
        return !open;
    }

    static String clock(int m) { return String.format(java.util.Locale.UK, "%02d:%02d", m / 60, m % 60); }

    static boolean blockedLink(Context c, String address) {
        for (String rule : links(c)) if (Links.matches(rule, address)) return true;
        return false;
    }

    /** True while anything is locked, so settings and uninstalling stay protected. */
    static boolean any(Context c) { return !times(c).getAll().isEmpty() || !links(c).isEmpty(); }
}
