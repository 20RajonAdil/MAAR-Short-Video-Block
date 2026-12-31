package com.maar.blocker;

import android.content.Context;
import android.content.Intent;

/** While this device admin is active, Android refuses to uninstall the app. */
public class AdminReceiver extends android.app.admin.DeviceAdminReceiver {
    @Override public CharSequence onDisableRequested(Context c, Intent i) {
        return "MAAR Blocker cannot be removed without the 3 passwords.";
    }
}
