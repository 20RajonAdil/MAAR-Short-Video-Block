package com.maar.blocker;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns pasted links into rules and matches them. No Android code, so it can be tested on its own. */
final class Links {
    /** "https://www.Site.com/page/" becomes "site.com/page". Returns null if it is not a web address. */
    static String clean(String s) {
        if (s == null) return null;
        s = s.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.indexOf(' ') >= 0) return null;
        s = s.replaceFirst("^[a-z]+://", "").replaceFirst("^(www\\.|m\\.)", "").replaceFirst("[/?#]+$", "");
        return s.matches("([a-z0-9_-]+\\.)+[a-z][a-z0-9-]+(:\\d+)?([/?#].*)?") ? s : null;
    }

    /** A rule with no path blocks the whole site and its subdomains; otherwise that page and anything under it. */
    static boolean matches(String rule, String address) {
        String url = clean(address);
        if (url == null) return false;
        if (rule.matches("[^/?#]+")) {
            String host = url.split("[/?#:]", 2)[0];
            return host.equals(rule) || host.endsWith("." + rule);
        }
        return url.startsWith(rule)
            && (url.length() == rule.length() || "/?#&".indexOf(url.charAt(rule.length())) >= 0);
    }

    /** The app id from a Play Store link, or from a typed id such as com.supercell.clashofclans. */
    static String appId(String s) {
        s = s.trim();
        Matcher m = Pattern.compile("(?:play\\.google\\.com/store/apps/details|market://details)\\?(?:[^#]*&)?id=([A-Za-z0-9_.]+)").matcher(s);
        if (m.find()) return m.group(1);
        return s.matches("(com|org|net|io|air|jp|kr|cn|me|co)(\\.[A-Za-z0-9_]+)+") ? s : null;
    }
}
