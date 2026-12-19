package org.phoneblocker.android;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class Wake extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Session s = new Session(c);
        s.reconcile();
        Guard.refresh();
    }
}
