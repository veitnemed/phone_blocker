package org.phoneblocker.android;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.provider.Settings;
import java.text.SimpleDateFormat;
import java.util.*;

final class Session {
    private final Context c;
    final SharedPreferences p;
    final DevicePolicyManager dpm;
    final ComponentName admin;
    private final AlarmManager alarms;

    Session(Context context) {
        c = context.getApplicationContext();
        p = c.getSharedPreferences("pause", Context.MODE_PRIVATE);
        dpm = c.getSystemService(DevicePolicyManager.class);
        admin = new ComponentName(c, Admin.class);
        alarms = c.getSystemService(AlarmManager.class);
    }

    boolean owner() { return dpm != null && dpm.isDeviceOwnerApp(c.getPackageName()); }
    boolean isAdmin() { return dpm != null && dpm.isAdminActive(admin); }
    boolean exact() { return Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms(); }
    boolean backupEnabled() { return p.getBoolean("backup",false) && BackupGuard.available(c); }
    boolean debugging() {
        return Settings.Global.getInt(c.getContentResolver(),Settings.Global.ADB_ENABLED,0) != 0 ||
            Settings.Global.getInt(c.getContentResolver(),"adb_wifi_enabled",0) != 0;
    }
    boolean effective() { return owner() || Guard.ready() || (backupEnabled() && BackupGuard.running()); }
    boolean started() { return p.contains("wall"); }
    long duration() { return p.getLong("duration",Deadline.DAY); }
    boolean full() { return p.getBoolean("full",false); }
    Set<String> targets() { return p.getStringSet("targets",Collections.emptySet()); }
    Set<String> extra() { return p.getStringSet("extra",Collections.emptySet()); }
    private int boot() { return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT,-1); }

    long remaining() {
        if (!started() || p.getBoolean("ending",false)) return 0;
        int nowBoot = boot();
        Deadline d = new Deadline(p.getInt("boot",-1),p.getLong("wall",0),p.getLong("elapsed",0),duration());
        long elapsed = SystemClock.elapsedRealtime();
        long left = d.remaining(nowBoot,System.currentTimeMillis(),elapsed);
        if (d.boot != nowBoot && nowBoot >= 0) {
            p.edit().putInt("boot", nowBoot).putLong("elapsed", elapsed + left).commit();
        }
        return left;
    }
    String endText() {
        return new SimpleDateFormat("d MMM, HH:mm",new Locale("ru"))
            .format(new Date(System.currentTimeMillis() + remaining()));
    }

    private PendingIntent alarmIntent() {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, Wake.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private void schedule(long delay) {
        long when = SystemClock.elapsedRealtime() + delay;
        PendingIntent pi = alarmIntent();
        if (exact()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, when, pi);
                return;
            } catch (SecurityException ignored) { /* Exact alarms can be revoked at any time. */ }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, when, pi);
    }

    private Set<String> installed(Set<String> names) {
        Set<String> live = new HashSet<>();
        for (String id : names) {
            try {
                if (c.getPackageManager().getApplicationInfo(id,0).enabled) live.add(id);
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        return live;
    }

    void discover(Catalog catalog) {
        if (remaining() == 0 || owner()) return;
        Set<String> names = new HashSet<>(targets());
        names.addAll(catalog.targets(full(),extra()));
        names.addAll(catalog.installers);
        if (!names.equals(targets())) {
            p.edit().putStringSet("targets",names).commit();
            Guard.refresh();
        }
    }

    private static final String[] LIMITS = {
        UserManager.DISALLOW_INSTALL_APPS, UserManager.DISALLOW_UNINSTALL_APPS,
        UserManager.DISALLOW_CONFIG_DATE_TIME, UserManager.DISALLOW_DEBUGGING_FEATURES
    };

    private Set<String> ownLimits() {
        Set<String> added = new HashSet<>();
        if (owner()) {
            Bundle previous = dpm.getUserRestrictions(admin);
            for (String key : LIMITS) if (!previous.getBoolean(key)) added.add(key);
        }
        return added;
    }

    private void protectControls(boolean protect) {
        if (Build.VERSION.SDK_INT < 30 || p.getBoolean("alreadyProtected",false)) return;
        List<String> protectedApps = new ArrayList<>(dpm.getUserControlDisabledPackages(admin));
        boolean changed = protect ? !protectedApps.contains(c.getPackageName()) : protectedApps.remove(c.getPackageName());
        if (protect && changed) protectedApps.add(c.getPackageName());
        if (changed) dpm.setUserControlDisabledPackages(admin,protectedApps);
    }

    // Only device owners can enforce these Android policies. Ordinary admins never set them.
    private void enforce(Set<String> pkgs) {
        if (!pkgs.isEmpty()) {
            String[] refused = dpm.setPackagesSuspended(admin, pkgs.toArray(new String[0]),true);
            p.edit().putStringSet("refused",new HashSet<>(Arrays.asList(refused))).commit();
        }
        if (p.contains("limits")) protectControls(true);
        Set<String> added = p.getStringSet("limits",new HashSet<>(Arrays.asList(
            UserManager.DISALLOW_INSTALL_APPS, UserManager.DISALLOW_UNINSTALL_APPS)));
        for (String key : LIMITS) if (added.contains(key)) dpm.addUserRestriction(admin,key);
    }

    void begin(boolean full, Catalog catalog, long length) {
        Deadline.checked(length);
        if (started()) throw new IllegalStateException("Уже есть активная пауза");
        if (!p.contains("secret")) throw new IllegalStateException("Сначала задайте пароль");
        boolean managed = owner();
        if (!Guard.ready() && !managed) throw new IllegalStateException("Включите службу Phone Blocker");
        if (managed && !exact()) throw new IllegalStateException("Разрешите точный таймер");
        Set<String> names = catalog.targets(full, extra());
        Set<String> live = installed(names);
        names.addAll(catalog.installers);
        boolean protectedBefore = managed && Build.VERSION.SDK_INT >= 30 &&
            dpm.getUserControlDisabledPackages(admin).contains(c.getPackageName());
        Set<String> added = ownLimits();
        boolean saved = p.edit().putStringSet("limits",added).putBoolean("alreadyProtected",protectedBefore).putBoolean("full", full).putBoolean("managed",managed)
            .putBoolean("adminSession",isAdmin() && !managed)
            .putStringSet("targets",names).putStringSet("live",live)
            .putLong("duration",length).putInt("boot",boot()).putLong("wall",System.currentTimeMillis()+length)
            .putLong("elapsed",SystemClock.elapsedRealtime()+length).commit();
        if (!saved) {
            end();
            throw new IllegalStateException("Не удалось сохранить таймер");
        }
        try {
            schedule(remaining());
            Guard.refresh();
            if (managed) enforce(live);
            else BackupGuard.startIfEnabled(c,this);
        } catch (RuntimeException error) {
            end();
            throw new IllegalStateException("Android не разрешил включить ограничения");
        }
    }

    void reconcile() {
        if (!started()) return;
        long left = remaining();
        if (left == 0) { end(); return; }
        schedule(left);
        if (p.getBoolean("managed",false) && owner()) {
            try { enforce(installed(p.getStringSet("live",Collections.emptySet()))); }
            catch (RuntimeException ignored) { p.edit().putBoolean("incomplete", true).apply(); }
        }
    }

    boolean end() {
        if (!started()) return true;
        p.edit().putBoolean("ending",true).commit();
        Guard.refresh();
        c.stopService(new Intent(c,BackupGuard.class));
        boolean ok = true;
        if (p.getBoolean("managed",false) && owner()) {
            Set<String> added = p.getStringSet("limits",new HashSet<>(Arrays.asList(
                UserManager.DISALLOW_INSTALL_APPS, UserManager.DISALLOW_UNINSTALL_APPS)));
            for (String key : added) {
                try { dpm.clearUserRestriction(admin,key); }
                catch (RuntimeException ignored) { ok = false; }
            }
            try { if (p.contains("limits")) protectControls(false); }
            catch (RuntimeException ignored) { ok = false; }
            Set<String> undo = installed(p.getStringSet("live",Collections.emptySet()));
            undo.removeAll(p.getStringSet("refused",Collections.emptySet()));
            try {
                if (!undo.isEmpty() && dpm.setPackagesSuspended(admin,undo.toArray(new String[0]),false).length > 0)
                    ok = false;
            } catch (RuntimeException ignored) { ok = false; }
        }
        if (p.getBoolean("adminSession",false) && isAdmin() && !owner()) {
            try { dpm.removeActiveAdmin(admin); }
            catch (RuntimeException ignored) { ok = false; }
        }
        if (ok) {
            SharedPreferences.Editor e = p.edit();
            for (String name : new String[]{"duration","full","managed","adminSession","targets","live","refused",
                    "boot","wall","elapsed","ending","failures","retry","incomplete","limits","alreadyProtected","backupFailed"}) e.remove(name);
            ok = e.commit();
        }
        if (ok) alarms.cancel(alarmIntent());
        else schedule(60_000L);
        return ok;
    }

    long waitSeconds() {
        long millis = p.getLong("retry",0) - SystemClock.elapsedRealtime();
        return millis > 0 && millis <= 60_000 ? (millis+999)/1000 : 0;
    }
    void wrongPassword() {
        int count = p.getInt("failures",0)+1;
        SharedPreferences.Editor e = p.edit().putInt("failures",count);
        if (count % 5 == 0) e.putLong("retry",SystemClock.elapsedRealtime()+60_000);
        e.commit();
    }
}
