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
        for (String id : BROWSERS) {
            check(!block(kind(id,"Internet",false),false,true));
            check(block(kind(id,"Internet",false),true,false));
        }
        for (String id : Arrays.asList("com.google.android.webview","org.telegram.messenger",
                "com.android.dialer","com.android.settings","com.android.systemui","com.whatsapp")) {
            check(!block(kind(id,"",false),true,false));
        }
        check(block(kind("test.browser","Интернет",false),true,false));
        check(!block(kind("test.browser","Интернет",false),false,false));
        check(!block(kind(OZON,"Ozon Банк",false), false, true));
        check(block(kind(OZON,"Ozon Банк",false), true, false));
        check(block(kind("new","Заём онлайн",false), false, false));
        check(block(kind("new","Неизвестный банк",false), false, false));
        check(block(kind("new","Example",true), false, false));
        check(!block(kind("unknown","Телефон",false), true, false));
        check(block(Kind.OTHER, false, true));
        check(Deadline.COOL==7_200_000L && Deadline.DAY==86_400_000L);
        for (long length : new long[]{Deadline.COOL,Deadline.DAY}) {
            Deadline limit = new Deadline(71,1000+length,500+length,length);
            check(limit.remaining(71,Long.MAX_VALUE,500)==length);
            check(limit.remaining(71,0,500+length-1)==1);
            check(limit.remaining(71,0,500+length)==0);
            check(limit.remaining(71,0,500+length+1)==0);
            check(limit.remaining(72,1000+length-1,4)==1);
            check(limit.remaining(72,1000+length,4)==0);
            check(limit.remaining(72,1,1)==length);
        }
        try { Deadline.checked(1); throw new AssertionError(); }
        catch (IllegalArgumentException expected) {}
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
        System.out.println("OK: rules, browsers, communication, exception, 2h/24h boundaries, reboot, password");
    }
}
