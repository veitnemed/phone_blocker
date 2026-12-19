package org.phoneblocker.android;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;

public final class Admin extends DeviceAdminReceiver {
    @Override public void onEnabled(Context context,Intent intent) {
        Session s=new Session(context);
        if (s.remaining()>0 && !s.owner()) s.p.edit().putBoolean("adminSession",true).apply();
    }
}
