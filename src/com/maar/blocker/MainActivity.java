package com.maar.blocker;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.util.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;

public class MainActivity extends Activity {
    private static final int BG = 0xFF0F1115, CARD = 0xFF1B1F27, MUTED = 0xFF9AA0AE, BLUE = 0xFF3D5AFE, GREY = 0xFF2A2F3A;
    private TextView status, hint;
    private LinearLayout hero, apps, links;
    private Button toggle, protect;
    private boolean asked;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        LinearLayout l = column();
        l.setPadding(dp(20), dp(24), dp(20), dp(32));
        text(l, "MAAR Blocker", 20, Color.WHITE);

        hero = column();
        hero.setPadding(dp(22), dp(24), dp(22), dp(22));
        add(l, hero, 18);
        status = text(hero, "", 28, Color.WHITE);
        hint = text(hero, "", 14, 0xDDFFFFFF);
        toggle = button(hero, "", 0x33FFFFFF, new Runnable() { public void run() { toggle(); } });
        protect = button(l, "Turn on uninstall protection", BLUE, new Runnable() { public void run() { activateAdmin(); } });

        heading(l, "App schedules", "Each app opens only between your two times, every day. Times follow your phone's time zone ("
            + TimeZone.getDefault().getID() + ").");
        apps = column();
        add(l, apps, 0);
        button(l, "Add an installed app", BLUE, new Runnable() { public void run() { chooseApp(); } });
        final EditText store = field(l, "Or paste a Play Store link");
        button(l, "Add from link", GREY, new Runnable() {
            public void run() {
                String id = Links.appId(store.getText().toString());
                if (id == null || id.equals(getPackageName()) || id.contains("settings")) { toast("Paste the app's Play Store link"); return; }
                store.setText("");
                edit(id);
            }
        });

        heading(l, "Blocked websites", "Removing one needs all 3 passwords.");
        links = column();
        add(l, links, 0);
        final EditText site = field(l, "example.com or example.com/page");
        button(l, "Block website", BLUE, new Runnable() {
            public void run() {
                final String rule = Links.clean(site.getText().toString());
                if (rule == null) { toast("That is not a web address"); return; }
                if (!ready()) return;
                confirm("Block " + rule + "? Removing it needs all 3 passwords.", new Runnable() {
                    public void run() { saveLink(rule, true); site.setText(""); }
                });
            }
        });
        button(l, "Email for passwords", GREY, new Runnable() {
            public void run() {
                try {
                    startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Passwords.EMAIL + "?subject=Unlock%20request")));
                } catch (Exception e) { toast("No email app found"); }
            }
        });

        heading(l, "Uninstall", "Enter all 3 passwords to remove every lock and uninstall in one go.");
        button(l, "Unlock everything and uninstall", GREY, new Runnable() { public void run() { uninstall(); } });

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFitsSystemWindows(true);
        scroll.addView(l);
        setContentView(scroll);
    }

    private void uninstall() {
        withPasswords("Unlock everything and uninstall", new Runnable() {
            public void run() {
                Locks.times(MainActivity.this).edit().clear().apply();
                Locks.prefs(MainActivity.this).edit().clear().apply();
                setPaused(true);
                releaseAdmin();
                // Android needs a moment to drop uninstall protection before the uninstall screen.
                new android.os.Handler().postDelayed(new Runnable() {
                    public void run() {
                        startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + getPackageName())));
                    }
                }, 1500);
            }
        });
    }

    private void toggle() {
        if (!enabled()) { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); return; }
        if (paused()) {
            setPaused(false);
            if (!adminOn()) activateAdmin();
        } else withPasswords("Stop short video blocking", new Runnable() {
            public void run() { setPaused(true); releaseAdmin(); refresh(); }
        });
    }

    private String name(String pkg) {
        try { return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString(); }
        catch (PackageManager.NameNotFoundException e) { return pkg + " (not installed)"; }
    }

    private void chooseApp() {
        final PackageManager pm = getPackageManager();
        List<ResolveInfo> found = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        Collections.sort(found, new ResolveInfo.DisplayNameComparator(pm));
        final List<String> packages = new ArrayList<String>();
        List<String> names = new ArrayList<String>();
        for (ResolveInfo r : found) {
            String p = r.activityInfo.packageName;
            if (p.equals(getPackageName()) || p.contains("settings") || packages.contains(p)) continue;
            packages.add(p);
            names.add(r.loadLabel(pm).toString());
        }
        new AlertDialog.Builder(this).setTitle("Choose an app")
            .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int i) { edit(packages.get(i)); }
            }).setNegativeButton("Cancel", null).show();
    }

    /** New schedules are free to add; changing a saved one needs the passwords. */
    private void edit(final String pkg) {
        if (!ready()) return;
        final Runnable ask = new Runnable() {
            public void run() {
                time("Allowed from", 10 * 60, new Picked() {
                    public void at(final int start) {
                        time("Allowed until (same time = always blocked)", 22 * 60, new Picked() {
                            public void at(final int end) {
                                String what = start == end ? " will be blocked all day, every day."
                                    : " will open only from " + Locks.clock(start) + " to " + Locks.clock(end) + ", every day.";
                                confirm(name(pkg) + what + " Changing this needs all 3 passwords.", new Runnable() {
                                    public void run() { Locks.set(MainActivity.this, pkg, start, end); refresh(); }
                                });
                            }
                        });
                    }
                });
            }
        };
        if (Locks.window(this, pkg) == null) ask.run();
        else withPasswords("Change " + name(pkg), ask);
    }

    private interface Picked { void at(int minutes); }

    private void time(String title, int initial, final Picked then) {
        TimePickerDialog d = new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            public void onTimeSet(TimePicker t, int h, int m) { then.at(h * 60 + m); }
        }, initial / 60, initial % 60, true);
        TextView head = new TextView(this);
        head.setText(title);
        head.setTextSize(18);
        head.setPadding(dp(20), dp(16), dp(20), 0);
        d.setCustomTitle(head);
        d.show();
    }

    private void saveLink(String rule, boolean add) {
        Set<String> all = Locks.links(this);
        if (add) all.add(rule); else all.remove(rule);
        Locks.prefs(this).edit().putStringSet("links", all).apply();
        refresh();
    }

    private void card(LinearLayout into, String title, String detail, final Runnable change, final Runnable remove) {
        LinearLayout c = column();
        c.setBackground(shape(CARD));
        c.setPadding(dp(16), dp(14), dp(16), dp(10));
        add(into, c, 10);
        text(c, title, 16, Color.WHITE);
        text(c, detail, 13, MUTED);
        if (change != null) button(c, "Change times", GREY, change);
        button(c, "Remove", GREY, remove);
    }

    /** A lock only holds with the blocker and uninstall protection both on. */
    private boolean ready() {
        if (!enabled()) { toast("Enable the blocker in Accessibility first"); return false; }
        if (!adminOn()) { activateAdmin(); toast("Activate protection, then try again"); return false; }
        return true;
    }

    private void confirm(String message, final Runnable yes) {
        new AlertDialog.Builder(this).setMessage(message)
            .setPositiveButton("Lock", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { yes.run(); }
            }).setNegativeButton("Cancel", null).show();
    }

    private void withPasswords(String title, final Runnable then) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        final EditText[] pw = new EditText[Passwords.ALL.length];
        for (int i = 0; i < pw.length; i++) box.addView(pw[i] = passwordField(i));
        new AlertDialog.Builder(this).setTitle(title).setView(box)
            .setPositiveButton("Unlock", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    if (!correct(pw)) { toast("All 3 passwords must be correct"); return; }
                    then.run();
                }
            })
            .setNegativeButton("Cancel", null).show();
    }

    private EditText passwordField(int i) {
        EditText e = new EditText(this);
        e.setHint("Password " + (i + 1));
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return e;
    }

    private boolean correct(EditText[] pw) {
        boolean ok = true;
        for (int i = 0; i < pw.length; i++) ok &= pw[i].getText().toString().trim().equals(Passwords.ALL[i]);
        return ok;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private boolean enabled() {
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return on != null && on.contains(getPackageName() + "/");
    }

    private ComponentName admin() { return new ComponentName(this, AdminReceiver.class); }

    private DevicePolicyManager policy() { return (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE); }

    private boolean adminOn() { return policy().isAdminActive(admin()); }

    private void activateAdmin() {
        if (adminOn()) { toast("Uninstall protection is already on"); return; }
        getSharedPreferences("s", MODE_PRIVATE).edit().putLong("grace", System.currentTimeMillis() + 60000).apply();
        startActivity(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin())
            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Stops MAAR Blocker being uninstalled until you enter an unlock password."));
    }

    /** Frees the app for uninstalling once short video blocking is stopped and nothing is locked. */
    private void releaseAdmin() {
        if (!paused() || Locks.any(this) || !adminOn()) return;
        policy().removeActiveAdmin(admin());
        toast("Uninstall protection is off");
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable shape(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(20));
        return g;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private void add(LinearLayout to, View v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        to.addView(v, p);
    }

    private TextView text(LinearLayout l, String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        add(l, t, 4);
        return t;
    }

    private void heading(LinearLayout l, String title, String detail) {
        text(l, title, 20, Color.WHITE).setPadding(0, dp(28), 0, 0);
        text(l, detail, 13, MUTED);
    }

    private EditText field(LinearLayout l, String hintText) {
        EditText e = new EditText(this);
        e.setHint(hintText);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(MUTED);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        add(l, e, 14);
        return e;
    }

    private Button button(LinearLayout l, String s, int color, final Runnable then) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), shape(color), null));
        b.setStateListAnimator(null);
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { then.run(); } });
        add(l, b, 10);
        return b;
    }

    private boolean paused() { return getSharedPreferences("s", MODE_PRIVATE).getBoolean("paused", false); }

    private void setPaused(boolean p) {
        getSharedPreferences("s", MODE_PRIVATE).edit().putBoolean("paused", p).apply();
        refresh();
    }

    private void refresh() {
        boolean on = enabled() && !paused();
        status.setText(!enabled() ? "Not set up yet" : on ? "Short videos blocked" : "Short video blocking stopped");
        hint.setText(!enabled() ? "Enable MAAR Blocker in Accessibility settings to begin."
            : on ? "Shorts, Reels and the TikTok feed are closed." : "Your schedules and websites are still locked.");
        toggle.setText(!enabled() ? "Open Accessibility settings" : on ? "Stop (3 passwords)" : "Start blocking");
        hero.setBackground(shape(on ? 0xFF2F54D0 : 0xFF7A2C45));
        protect.setVisibility(adminOn() ? View.GONE : View.VISIBLE);
        apps.removeAllViews();
        for (final String p : new TreeSet<String>(Locks.times(this).getAll().keySet())) {
            int[] w = Locks.window(this, p);
            card(apps, name(p), w[0] == w[1] ? "Always blocked" : "Allowed " + Locks.clock(w[0]) + " to " + Locks.clock(w[1]),
                new Runnable() { public void run() { edit(p); } },
                new Runnable() { public void run() {
                    withPasswords("Remove schedule", new Runnable() {
                        public void run() { Locks.remove(MainActivity.this, p); releaseAdmin(); refresh(); }
                    });
                } });
        }
        links.removeAllViews();
        for (final String s : new TreeSet<String>(Locks.links(this))) {
            card(links, s, "Blocked in supported browsers", null, new Runnable() { public void run() {
                withPasswords("Remove " + s, new Runnable() {
                    public void run() { saveLink(s, false); releaseAdmin(); }
                });
            } });
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
        // Like MAAR Shield: once the blocker is on, ask for uninstall protection straight away.
        if (!asked && !paused() && enabled() && !adminOn()) { asked = true; activateAdmin(); }
    }
}
