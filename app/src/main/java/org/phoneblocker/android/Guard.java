package org.phoneblocker.android;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.view.accessibility.AccessibilityEvent;
import android.os.SystemClock;
import android.widget.Toast;
import java.util.*;

public final class Guard extends AccessibilityService {
    private static Guard instance;
    private Set<String> blocked = Collections.emptySet();
    private long messageTime;
    private PackageChanges listener;

    static boolean ready() { return instance != null; }

    static void refresh() {
        if (instance == null) return;
        Session s = new Session(instance);
        instance.blocked = s.remaining() > 0 ? s.targets() : Collections.emptySet();
        AccessibilityServiceInfo info = instance.getServiceInfo();
        if (info == null) return;
        info.packageNames = instance.blocked.isEmpty()
                ? new String[]{instance.getPackageName()} : instance.blocked.toArray(new String[0]);
        info.eventTypes = instance.blocked.isEmpty() ? 0 : AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        instance.setServiceInfo(info);
    }

    @Override protected void onServiceConnected() {
        instance = this;
        if (listener == null) listener = PackageChanges.watch(this);
        Session session = new Session(this);
        session.reconcile();
        if (session.remaining()>0) session.discover(new Catalog(this));
        refresh();
    }
    @Override public void onDestroy() {
        if (listener != null) unregisterReceiver(listener);
        if (instance == this) instance = null;
        super.onDestroy();
    }
    @Override public void onInterrupt() {}

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                !blocked.contains(String.valueOf(event.getPackageName()))) return;
        Session s = new Session(this);
        if (s.remaining() <= 0) {
            s.reconcile();
            refresh();
            return;
        }
        if (!performGlobalAction(GLOBAL_ACTION_HOME)) performGlobalAction(GLOBAL_ACTION_BACK);
        long now = SystemClock.elapsedRealtime();
        if (now - messageTime > 2500) {
            Toast.makeText(this, "Пауза до " + s.endText() + "  ·  Phone Blocker", Toast.LENGTH_SHORT).show();
            messageTime = now;
        }
    }
}
