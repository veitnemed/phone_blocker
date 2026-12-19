package org.phoneblocker.android;

import android.content.*;
import android.os.Build;


final class PackageChanges extends BroadcastReceiver {
    static PackageChanges watch(Context context) {
        IntentFilter filter = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        PackageChanges listener = new PackageChanges();
        if (Build.VERSION.SDK_INT >= 33)
            context.registerReceiver(listener,filter,Context.RECEIVER_NOT_EXPORTED);
        else context.registerReceiver(listener,filter);
        return listener;
    }
    @Override public void onReceive(Context c, Intent i) {
        Session s = new Session(c);
        if (s.remaining() > 0 && !s.owner()) s.discover(new Catalog(c));
    }
}
