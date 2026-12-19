package org.phoneblocker.android;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.telecom.TelecomManager;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.text.Collator;
import java.util.*;

final class Catalog {
    static final class Entry {
        final String pkg, name;
        final Rules.Kind kind;

        Entry(String id, String label, Rules.Kind category) {
            pkg = id;
            name = label;
            kind = category;
        }
    }

    final List<Entry> apps = new ArrayList<>();
    final Set<String> installers = new HashSet<>(Rules.INSTALLERS);
    final Set<String> browsers = new HashSet<>(Rules.BROWSERS);
    private final Set<String> safe = new HashSet<>(Arrays.asList("android",
        "com.android.systemui", "com.android.settings", "com.android.phone",
        "com.android.emergency", "com.android.server.telecom", "com.google.android.dialer",
        "com.android.dialer", "com.android.contacts", "com.samsung.android.dialer", "com.android.permissioncontroller", "com.google.android.permissioncontroller"));

    private Set<String> resolve(PackageManager pm, Intent intent) {
        Set<String> pkgs = new HashSet<>();
        for (ResolveInfo r : pm.queryIntentActivities(intent, 0)) pkgs.add(r.activityInfo.packageName);
        return pkgs;
    }

    Catalog(Context c) {
        PackageManager pm = c.getPackageManager();
        safe.add(c.getPackageName());
        TelecomManager tel = c.getSystemService(TelecomManager.class);
        if (tel != null) safe.add(tel.getDefaultDialerPackage());
        safe.addAll(resolve(pm, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)));
        // Bank transfer apps may handle tel: links. Only exempt the actual dialer and system phone components.
        InputMethodManager imm = c.getSystemService(InputMethodManager.class);
        for (InputMethodInfo input : imm.getEnabledInputMethodList()) safe.add(input.getPackageName());
        browsers.addAll(resolve(pm,new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)));
        Intent link = new Intent(Intent.ACTION_VIEW,Uri.parse("https://example.invalid/"))
                .addCategory(Intent.CATEGORY_BROWSABLE);
        for (ResolveInfo r : pm.queryIntentActivities(link,PackageManager.MATCH_ALL | PackageManager.GET_RESOLVED_FILTER)) {
            if (r.filter != null && r.filter.countDataAuthorities() == 0) browsers.add(r.activityInfo.packageName);
        }
        browsers.removeAll(safe);
        browsers.remove(Rules.OZON);
        Set<String> markets = resolve(pm, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MARKET));
        Set<String> handlers = resolve(pm, new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + c.getPackageName())));
        handlers.addAll(resolve(pm, new Intent(Intent.ACTION_VIEW).setDataAndType(
                Uri.parse("content://example.invalid/file.apk"), "application/vnd.android.package-archive")));
        // Only dedicated system installers. Never block all of Settings or a generic file chooser.
        for (String id : handlers) {
            if (id.endsWith(".packageinstaller")) installers.add(id);
        }
        installers.removeAll(safe);
        Set<String> seen = new HashSet<>(safe);
        for (ResolveInfo r : pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            ApplicationInfo a = r.activityInfo.applicationInfo;
            if (!seen.add(a.packageName) || !a.enabled) continue;
            String name = a.loadLabel(pm).toString().replaceAll("[\\p{Cntrl}]", " ").trim();
            Rules.Kind kind = Rules.kind(a.packageName, name, markets.contains(a.packageName));
            if (kind == Rules.Kind.OTHER && browsers.contains(a.packageName)) kind = Rules.Kind.BROWSER;
            if (kind == Rules.Kind.OTHER && (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            apps.add(new Entry(a.packageName, name, kind));
        }
        Collator order = Collator.getInstance(new Locale("ru"));
        apps.sort((a,b) -> order.compare(a.name, b.name));
    }

    Set<String> targets(boolean full, Set<String> extra) {
        Set<String> result = new HashSet<>();
        result.addAll(Rules.STORES);
        result.addAll(Rules.FINANCE);
        result.add(Rules.GO);
        result.add(Rules.MARKET);
        if (full) {
            result.add(Rules.OZON);
            result.addAll(browsers);
        }
        for (Entry app : apps) {
            if (Rules.block(app.kind, full, extra.contains(app.pkg))) result.add(app.pkg);
        }
        result.removeAll(safe);
        result.removeAll(installers);
        return result;
    }
}
