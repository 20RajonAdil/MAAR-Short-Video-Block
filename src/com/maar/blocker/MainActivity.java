package com.maar.blocker;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.util.Arrays;

public class MainActivity extends Activity {
    private TextView status;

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
        info.setText("\nTo stop the blocker, email " + Passwords.EMAIL + " to get a password.\n");
        l.addView(info);
        final EditText pw = new EditText(this);
        pw.setHint("Password");
        pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        l.addView(pw);
        button(l, "Stop blocking", new View.OnClickListener() {
            public void onClick(View v) {
                if (Arrays.asList(Passwords.ALL).contains(pw.getText().toString().trim())) setPaused(true);
                else Toast.makeText(MainActivity.this, "Wrong password", Toast.LENGTH_SHORT).show();
                pw.setText("");
            }
        });
        button(l, "Start blocking again", new View.OnClickListener() {
            public void onClick(View v) { setPaused(false); }
        });
        button(l, "Allow uninstall (stop blocking first)", new View.OnClickListener() {
            public void onClick(View v) {
                if (!getSharedPreferences("s", MODE_PRIVATE).getBoolean("paused", false)) {
                    Toast.makeText(MainActivity.this, "Enter a password first", Toast.LENGTH_SHORT).show();
                    return;
                }
                DevicePolicyManager d = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
                if (d.isAdminActive(admin())) d.removeActiveAdmin(admin());
                Toast.makeText(MainActivity.this, "You can uninstall now", Toast.LENGTH_SHORT).show();
            }
        });
        button(l, "Email for a password", new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Passwords.EMAIL + "?subject=Unlock%20request")));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "No email app found", Toast.LENGTH_SHORT).show();
                }
            }
        });
        setContentView(l);
    }

    private ComponentName admin() { return new ComponentName(this, AdminReceiver.class); }

    private void button(LinearLayout l, String text, View.OnClickListener c) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(c);
        l.addView(b);
    }

    private void setPaused(boolean p) {
        getSharedPreferences("s", MODE_PRIVATE).edit().putBoolean("paused", p).apply();
        refresh();
    }

    private void refresh() {
        boolean paused = getSharedPreferences("s", MODE_PRIVATE).getBoolean("paused", false);
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        boolean enabled = on != null && on.contains(getPackageName() + "/");
        status.setText(!enabled ? "Blocker is NOT enabled yet" : paused ? "Blocking is stopped" : "Blocking is ON");
    }

    @Override protected void onResume() { super.onResume(); refresh(); }
}
