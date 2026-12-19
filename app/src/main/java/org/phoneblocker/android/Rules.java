package org.phoneblocker.android;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

final class Rules {
    static final String OZON = "ru.ozon.fintech.finance";
    static final String MARKET = "ru.ozon.app.android";
    static final String GO = "ru.yandex.taxi";
    static final Set<String> INSTALLERS = entries(
        "com.google.android.packageinstaller com.android.packageinstaller " +
        "com.miui.packageinstaller com.samsung.android.packageinstaller " +
        "com.oplus.packageinstaller com.coloros.packageinstaller com.huawei.packageinstaller");
    static final Set<String> STORES = entries(
        "com.android.vending ru.vk.store com.huawei.appmarket org.fdroid.fdroid " +
        "org.fdroid.basic com.aurora.store com.sec.android.app.samsungapps " +
        "com.xiaomi.mipicks com.xiaomi.market com.heytap.market com.oppo.market " +
        "com.nearme.gamecenter com.amazon.venezia com.apkpure.aegon " +
        "ru.vk.store.beta ru.rustore.app com.uptodown com.aptoide.pt cm.aptoide.pt " +
        "com.bbk.appstore com.vivo.appstore com.transsion.phoenix.store");
    static final Set<String> FINANCE = entries(
        "ru.sberbankmobile com.idamob.tinkoff.android ru.tinkoff.business " +
        "ru.alfabank.mobile.android ru.vtb24.mobilebanking.android com.bssys.novikomretail " +
        "ru.raiffeisennews ru.sovcombank.halva.client ru.letobank.Prometheus " +
        "ru.gazprombank.android.mobilebank ru.mts.bank ru.psbank.android " +
        "ru.rshb.dbo ru.yoo.money ru.yandex.bank ru.yandex.pay ru.sberbank_sbbol " +
        "ru.bankuralsib.mb.android ru.openbank.moex ru.mkb.mobile " +
        "com.dzbr robot.zaimer.ru ru.moneyman ru.webbankir ru.ekapusta " +
        "ru.zaymer.android ru.creditplus ru.zaymigo ru.turbozaim");
    static final Set<String> BROWSERS = entries(
        "com.android.chrome com.chrome.beta com.chrome.dev com.chrome.canary " +
        "com.heytap.browser com.oppo.browser com.coloros.browser com.android.browser " +
        "org.mozilla.firefox org.mozilla.firefox_beta org.mozilla.fenix org.mozilla.focus " +
        "com.yandex.browser com.yandex.browser.beta com.yandex.browser.lite " +
        "ru.yandex.searchplugin ru.yandex.searchplugin.beta com.google.android.googlequicksearchbox " +
        "com.sec.android.app.sbrowser com.huawei.browser com.mi.globalbrowser " +
        "com.microsoft.emmx com.brave.browser com.opera.browser com.opera.mini.native " +
        "com.vivaldi.browser com.duckduckgo.mobile.android org.torproject.torbrowser " +
        "org.chromium.chrome com.google.android.apps.chrome");
    enum Kind { BROWSER, FINANCE, BANK_OZON, SHOP, TRANSPORT, INSTALLER, STORE, OTHER }

    static Set<String> entries(String words) {
        return new HashSet<>(Arrays.asList(words.split(" ")));
    }

    static Kind kind(String pkg, String label, boolean appMarket) {
        if (BROWSERS.contains(pkg)) return Kind.BROWSER;
        if (OZON.equals(pkg)) return Kind.BANK_OZON;
        if (MARKET.equals(pkg)) return Kind.SHOP;
        if (GO.equals(pkg)) return Kind.TRANSPORT;
        if (INSTALLERS.contains(pkg)) return Kind.INSTALLER;
        if (STORES.contains(pkg) || appMarket) return Kind.STORE;
        String s = label.toLowerCase(Locale.ROOT).replace('ё','е')
            .replaceAll("[^а-яa-z0-9]", "");
        if (s.equals("ozonбанк") || s.equals("ozonbank")) return Kind.BANK_OZON;
        if (s.equals("интернет") || s.equals("браузер") || s.equals("internetbrowser") ||
                s.equals("веббраузер")) return Kind.BROWSER;
        if (FINANCE.contains(pkg) || s.contains("банк") || s.contains("bank") ||
                s.contains("займ") || s.contains("заем") || s.contains("микрокредит") ||
                s.contains("мфо") || s.contains("заимер") || s.contains("екaпуста") ||
                s.contains("екапуста") || s.contains("moneyman") || s.contains("манимен") ||
                s.contains("кредитплюс") || s.contains("займер") || s.contains("вивус") ||
                s.contains("веббанкир") || s.contains("cashli") || s.contains("мигкредит") ||
                s.contains("деньгисразу") || s.contains("быстроденьги") ||
                s.contains("вденьги") || s.equals("втб") || s.equals("сбер") ||
                s.contains("сберонлайн") || s.contains("тинькофф") || s.contains("юmoney") ||
                s.startsWith("zaim") || s.startsWith("zaym")) return Kind.FINANCE;
        if (s.contains("магазинприложений") || s.equals("appmarket") ||
                s.equals("getapps") || s.equals("appgallery") || s.equals("rustore") ||
                s.equals("galaxystore") || s.equals("appstore")) return Kind.STORE;
        return Kind.OTHER;
    }

    static boolean block(Kind kind, boolean full, boolean additional) {
        if (kind == Kind.BANK_OZON || kind == Kind.BROWSER) return full;
        return kind != Kind.OTHER || additional;
    }
}
