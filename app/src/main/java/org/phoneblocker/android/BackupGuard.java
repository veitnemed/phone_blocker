package org.phoneblocker.android;

import android.app.*;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.*;
import android.os.*;
import android.provider.Settings;

/** Opt-in visible fallback. No overlay windows, network calls or saved usage history. */
public final class BackupGuard extends Service {
    private static volatile boolean running;
    private static final String CHANNEL = "session";
    private final Handler loop = new Handler(Looper.getMainLooper());
    private Session session;
    private long cursor;
    private PackageChanges listener;
    private PowerManager power;
    private UsageStatsManager usage;

    static boolean running() { return running; }
    static boolean usageAllowed(Context c) {
        AppOpsManager ops = c.getSystemService(AppOpsManager.class);
        return ops != null && ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }
    static boolean available(Context c) {
        return usageAllowed(c) && Settings.canDrawOverlays(c);
    }

    static void startIfEnabled(Context c, Session s) {
        if (running || !s.backupEnabled() || s.owner() || s.remaining() <= 0) return;
        try { c.startForegroundService(new Intent(c,BackupGuard.class)); }
        catch (RuntimeException ex) { s.p.edit().putBoolean("backupFailed",true).apply(); }
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        session = new Session(this);
        power = getSystemService(PowerManager.class);
        usage = getSystemService(UsageStatsManager.class);
        NotificationManager mgr = getSystemService(NotificationManager.class);
        mgr.createNotificationChannel(new NotificationChannel(CHANNEL,"Резервная защита",
            NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this,0,new Intent(this, MainActivity.class),
            PendingIntent.FLAG_IMMUTABLE);
        startForeground(23,new Notification.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.shield).setContentTitle("Phone Blocker · пауза")
            .setContentText("Резервная защита до " + session.endText())
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).build());
        running = true;
        listener = PackageChanges.watch(this);
        session.p.edit().remove("backupFailed").apply();
        cursor = System.currentTimeMillis() - 1500;
        loop.post(check);
    }
    @Override public int onStartCommand(Intent intent,int flags,int id) { return START_NOT_STICKY; }

    private final Runnable check = new Runnable() {
        @Override public void run() {
            if (session.remaining() == 0) {
                session.reconcile();
                stopSelf();
                return;
            }
            if (!session.backupEnabled() || !available(BackupGuard.this)) {
                stopSelf();
                return;
            }
            long now = System.currentTimeMillis();
            boolean needed = !Guard.ready() && power.isInteractive();
            if (needed) {
                try { checkForeground(now); }
                catch (RuntimeException e) {
                    session.p.edit().putBoolean("backupFailed",true).apply();
                    stopSelf();
                    return;
                }
            } else cursor = now - 1000;
            loop.postDelayed(this, needed ? 450 : 1200);
        }
    };

    private void checkForeground(long now) {
        if (cursor > now) cursor = now - 1200;
        UsageEvents entries = usage.queryEvents(Math.max(cursor,now-4000),now+1);
        if (entries == null) return;
        UsageEvents.Event e = new UsageEvents.Event();
        String latest = null;
        while (entries.hasNextEvent()) {
            entries.getNextEvent(e);
            if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                latest = e.getPackageName();
                cursor = Math.max(cursor,e.getTimeStamp()+1);
            }
        }
        if (latest != null && session.targets().contains(latest) && session.remaining()>0) {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    @Override public void onDestroy() {
        loop.removeCallbacksAndMessages(null);
        running = false;
        if (listener != null) unregisterReceiver(listener);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
