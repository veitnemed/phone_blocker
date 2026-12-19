package org.phoneblocker.android;

import java.util.Arrays;
import static org.phoneblocker.android.Rules.*;

class Checks {
    static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    public static void main(String[] args) throws Exception {
        java.util.Set<String> defaults = new java.util.HashSet<>(Arrays.asList(GO, MARKET));
        defaults.addAll(INSTALLERS);
        defaults.addAll(STORES);
        defaults.addAll(FINANCE);
        for (String p : defaults) {
            for (boolean full : new boolean[]{true, false}) check(block(kind(p,"",false),full,false));
        }
        check(!block(kind(OZON,"Ozon Банк",false), false, true));
        check(block(kind(OZON,"Ozon Банк",false), true, false));
        check(block(kind("new","Заём онлайн",false), false, false));
        check(block(kind("new","Неизвестный банк",false), false, false));
        check(block(kind("new","Example",true), false, false));
        check(!block(kind("unknown","Телефон",false), true, false));
        check(block(Kind.OTHER, false, true));
        Deadline d = new Deadline(4, 5000 + Deadline.DAY, 800 + Deadline.DAY);
        check(d.remaining(4, 0, 800) == Deadline.DAY);
        check(d.remaining(4, Long.MAX_VALUE, 801) == Deadline.DAY - 1);
        check(d.remaining(4, 0, 800 + Deadline.DAY) == 0);
        check(d.remaining(5, 8000, 0) == Deadline.DAY - 3000);
        check(d.remaining(5, 5001 + Deadline.DAY, 0) == 0);
        check(d.remaining(5, 0, 1) == Deadline.DAY);
        char[] test = "Пример без секретов".toCharArray();
        String a = Secret.create(test.clone()), b = Secret.create(test.clone());
        check(!a.equals(b));
        check(!Secret.verify("wrong-password".toCharArray(),a));
        check(Secret.verify(test,a));
        System.out.println("OK: rules, exception, timer, reboot, password");
    }
}
