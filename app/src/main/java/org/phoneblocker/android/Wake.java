package org.phoneblocker.android;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class Wake extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Session s = new Session(c);
        s.reconcile();
        if (s.remaining()>0) {
            s.discover(new Catalog(c));
            if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) ||
                    Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) BackupGuard.startIfEnabled(c,s);
        }
        Guard.refresh();
    }
}
