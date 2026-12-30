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

public class MainActivity extends Activity {
    private TextView status, gameStatus;
    private Button from, to, save, unlock, extra;
    private int start, end;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(48, 48, 48, 48);
        status = new TextView(this);
        status.setTextSize(20);
        l.addView(status);
        button(l, "1. Enable in Accessibility settings", new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        });
        button(l, "2. Turn on uninstall protection", new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin())
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        "Stops MAAR Blocker being uninstalled until you enter an unlock password."));
            }
        });
        TextView info = new TextView(this);
        info.setText("\nTo stop the blocker, email " + Passwords.EMAIL + " to get your 3 passwords.\n");
        l.addView(info);
        final EditText[] pw = new EditText[Passwords.ALL.length];
        for (int i = 0; i < pw.length; i++) {
            pw[i] = passwordField(i);
            l.addView(pw[i]);
        }
        button(l, "Stop blocking", new View.OnClickListener() {
            public void onClick(View v) {
                boolean ok = true;
                ok = correct(pw);
                if (ok) setPaused(true);
                else Toast.makeText(MainActivity.this, "All 3 passwords must be correct", Toast.LENGTH_SHORT).show();
                for (EditText e : pw) e.setText("");
            }
        });
        button(l, "Start blocking again", new View.OnClickListener() {
            public void onClick(View v) { setPaused(false); }
        });
        button(l, "Allow uninstall (stop blocking first)", new View.OnClickListener() {
            public void onClick(View v) {
                if (GameTime.locked(MainActivity.this)) {
                    Toast.makeText(MainActivity.this, "Unlock game time first", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!getSharedPreferences("s", MODE_PRIVATE).getBoolean("paused", false)) {
                    Toast.makeText(MainActivity.this, "Enter all 3 passwords first", Toast.LENGTH_SHORT).show();
                    return;
                }
                DevicePolicyManager d = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
                if (d.isAdminActive(admin())) d.removeActiveAdmin(admin());
                Toast.makeText(MainActivity.this, "You can uninstall now", Toast.LENGTH_SHORT).show();
            }
        });
        button(l, "Email for passwords", new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Passwords.EMAIL + "?subject=Unlock%20request")));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "No email app found", Toast.LENGTH_SHORT).show();
                }
            }
        });
        gameSection(l);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(l);
        setContentView(scroll);
    }

    private void gameSection(LinearLayout l) {
        TextView title = new TextView(this);
        title.setText("\nGame time (separate setting)");
        title.setTextSize(20);
        l.addView(title);
        gameStatus = new TextView(this);
        l.addView(gameStatus);
        start = GameTime.prefs(this).getInt("start", 20 * 60);
        end = GameTime.prefs(this).getInt("end", 22 * 60);
        from = button(l, "", new View.OnClickListener() {
            public void onClick(View v) { pick(true); }
        });
        to = button(l, "", new View.OnClickListener() {
            public void onClick(View v) { pick(false); }
        });
        extra = button(l, "Add games the phone did not detect", new View.OnClickListener() {
            public void onClick(View v) { chooseApps(); }
        });
        save = button(l, "Save and lock", new View.OnClickListener() {
            public void onClick(View v) {
                if (start == end) { toast("Start and end must be different"); return; }
                if (!enabled()) { toast("Enable the blocker in Accessibility first"); return; }
                GameTime.prefs(MainActivity.this).edit().putInt("start", start).putInt("end", end)
                    .putBoolean("locked", true).apply();
                refresh();
            }
        });
        unlock = button(l, "Unlock game time (3 passwords)", new View.OnClickListener() {
            public void onClick(View v) { askUnlock(); }
        });
    }

    private void pick(final boolean isStart) {
        int m = isStart ? start : end;
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            public void onTimeSet(TimePicker t, int h, int min) {
                if (isStart) start = h * 60 + min; else end = h * 60 + min;
                refresh();
            }
        }, m / 60, m % 60, true).show();
    }

    private void chooseApps() {
        final PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        Collections.sort(apps, new ResolveInfo.DisplayNameComparator(pm));
        final Set<String> chosen = new HashSet<String>(
            GameTime.prefs(this).getStringSet("extra", new HashSet<String>()));
        final List<String> packages = new ArrayList<String>();
        List<String> names = new ArrayList<String>();
        for (ResolveInfo r : apps) {
            String p = r.activityInfo.packageName;
            if (p.equals(getPackageName()) || p.contains("settings") || packages.contains(p)) continue;
            packages.add(p);
            names.add(r.loadLabel(pm).toString());
        }
        boolean[] ticked = new boolean[packages.size()];
        for (int i = 0; i < ticked.length; i++) ticked[i] = chosen.contains(packages.get(i));
        new AlertDialog.Builder(this).setTitle("Also treat as games")
            .setMultiChoiceItems(names.toArray(new String[0]), ticked, new DialogInterface.OnMultiChoiceClickListener() {
                public void onClick(DialogInterface d, int i, boolean on) {
                    if (on) chosen.add(packages.get(i)); else chosen.remove(packages.get(i));
                }
            })
            .setPositiveButton("Done", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    GameTime.prefs(MainActivity.this).edit().putStringSet("extra", chosen).apply();
                }
            })
            .setNegativeButton("Cancel", null).show();
    }

    private void askUnlock() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        final EditText[] pw = new EditText[Passwords.ALL.length];
        for (int i = 0; i < pw.length; i++) box.addView(pw[i] = passwordField(i));
        new AlertDialog.Builder(this).setTitle("Unlock game time").setView(box)
            .setPositiveButton("Unlock", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    if (!correct(pw)) { toast("All 3 passwords must be correct"); return; }
                    GameTime.prefs(MainActivity.this).edit().putBoolean("locked", false).apply();
                    refresh();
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

    private Button button(LinearLayout l, String text, View.OnClickListener c) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(c);
        l.addView(b);
        return b;
    }

    private void setPaused(boolean p) {
        getSharedPreferences("s", MODE_PRIVATE).edit().putBoolean("paused", p).apply();
        refresh();
    }

    private void refresh() {
        boolean paused = getSharedPreferences("s", MODE_PRIVATE).getBoolean("paused", false);
        boolean enabled = enabled();
        status.setText(!enabled ? "Blocker is NOT enabled yet" : paused ? "Blocking is stopped" : "Blocking is ON");
        boolean locked = GameTime.locked(this);
        if (locked) { start = GameTime.prefs(this).getInt("start", start); end = GameTime.prefs(this).getInt("end", end); }
        gameStatus.setText(locked ? "Locked. Games only open " + GameTime.clock(start) + " to " + GameTime.clock(end)
            : "Off. Pick your hours, then save.");
        from.setText("Play from: " + GameTime.clock(start));
        to.setText("Play until: " + GameTime.clock(end));
        from.setEnabled(!locked);
        to.setEnabled(!locked);
        save.setEnabled(!locked);
        extra.setEnabled(!locked);
        unlock.setEnabled(locked);
    }

    @Override protected void onResume() { super.onResume(); refresh(); }
}
