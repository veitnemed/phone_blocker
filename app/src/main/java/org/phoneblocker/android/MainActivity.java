package org.phoneblocker.android;

import android.app.*;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int PAPER=0xfff4f4fa, INK=0xff191930, MUTED=0xff63657b,
        PRIMARY=0xff533cda, LIGHTER=0xffede9ff, WHITE=0xffffffff, LIME=0xffdbf8ac,
        GOOD=0xff126851, MINT=0xffd9f5e8, ERR=0xff953915, AMBER=0xffffedda;
    private static final String LIGHT="Лёгкий", BLACK="Полный блэкаут";
    private Session session;
    private Catalog catalog;
    private LinearLayout root, page, nav;
    private ScrollView scroll;
    private Login login;
    private TextView countdown;
    private Art dial;
    private boolean full, running, unlocked, prompting, autoAsked, wasActive;
    private int tab, state;
    private Dialog dialog;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        public void run() {
            if (!running || !unlocked) return;
            long left = session.remaining();
            if ((left>0)!=wasActive || state != status()) {
                if (left==0 && session.started()) session.reconcile();
                render();
            } else if (countdown != null) {
                countdown.setText(clock());
                dial.progress((float)left/session.duration());
            }
            handler.postDelayed(this,1000);
        }
    };
    private int status() {
        return (Guard.ready()?1:0) + (BackupGuard.running()?2:0) + (session.isAdmin()?4:0)
            + (session.debugging()?8:0) + (session.backupEnabled()?16:0);
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        session = new Session(this);
        login = new Login(this,this::verified,() -> { prompting=false; if (running) locked(); });
        full = b != null && b.getBoolean("full");
        tab = b == null ? 0 : b.getInt("tab");
        root = box(LinearLayout.VERTICAL);
        root.setBackgroundColor(PAPER);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR |
                View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().setNavigationBarColor(WHITE);
        if (Build.VERSION.SDK_INT>=30) {
            int light=WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS |
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
            WindowInsetsController controller=getWindow().getInsetsController();
            if (controller!=null) controller.setSystemBarsAppearance(light,light);
        }
        if (Build.VERSION.SDK_INT>=33) setRecentsScreenshotEnabled(false);
        root.setOnApplyWindowInsetsListener((v,i) -> {
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i.consumeSystemWindowInsets();
        });
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        page = box(LinearLayout.VERTICAL);
        page.setPadding(dp(18),dp(17),dp(18),dp(24));
        scroll.addView(page);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        nav = box(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(WHITE);
        nav.setPadding(dp(8),dp(7),dp(8),dp(7));
        root.addView(nav,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);
        if (login.secured()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("full",full);
        b.putInt("tab",tab);
    }
    @Override public void onResume() {
        super.onResume();
        running = true;
        session.reconcile();
        if (!login.secured() || unlocked) verified();
        else {
            locked();
            if (!autoAsked && !login.authenticating()) {
                autoAsked = true;
                root.post(() -> { if (running && !unlocked) authenticate(); });
            }
        }
    }
    private void authenticate() {
        if (prompting || login.authenticating()) return;
        prompting = true;
        login.request();
    }
    private void verified() {
        if (isFinishing() || isDestroyed()) return;
        prompting = false;
        unlocked = true;
        if (!running) return;
        catalog = new Catalog(this);
        session.discover(catalog);
        if (session.remaining()>0) BackupGuard.startIfEnabled(this,session);
        render();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick,1000);
    }
    @Override public void onActivityResult(int request,int result,Intent i) {
        super.onActivityResult(request,result,i);
        if (request==Login.CREDENTIAL) login.result(result);
    }
    @Override public void onPause() {
        running=false;
        handler.removeCallbacks(tick);
        super.onPause();
    }
    @Override public void onStop() {
        if (dialog!=null) dialog.dismiss();
        if (unlocked) {
            unlocked=false;
            autoAsked=false;
            page.removeAllViews();
            nav.removeAllViews();
            catalog=null;
        }
        super.onStop();
    }
    @Override public void onDestroy() { login.cancel(); super.onDestroy(); }
    @Override public void onBackPressed() {
        if (tab!=0 && unlocked) navigate(0); else super.onBackPressed();
    }
    private void locked() {
        page.removeAllViews();
        nav.removeAllViews();
        nav.setVisibility(View.GONE);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.icon);
        center(page,mark,72,72,84);
        TextView title = label("Phone Blocker",28,INK,true);
        title.setGravity(Gravity.CENTER);
        add(page,title,16);
        TextView sub = label("Подтвердите вход на устройстве",15,MUTED,false);
        sub.setGravity(Gravity.CENTER);
        add(page,sub,8);
        center(page,new Art(this,"finger",PRIMARY),58,58,50);
        action(login.biometric() ? "Войти по отпечатку или коду" : "Войти по коду устройства",this::authenticate);
        TextView text = label("Для завершения паузы нужен отдельный пароль.",14,MUTED,false);
        text.setGravity(Gravity.CENTER);
        add(page,text,16);
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout box(int direction) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(direction);
        if (direction == LinearLayout.HORIZONTAL) l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
    private void center(LinearLayout to, View v, int width,int height,int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(width),dp(height));
        lp.gravity=Gravity.CENTER_HORIZONTAL;
        lp.topMargin=dp(top);
        to.addView(v,lp);
    }
    private void add(LinearLayout to, View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin = dp(top);
        to.addView(v,lp);
    }
    private void flex(LinearLayout to,View v) {
        to.addView(v,new LinearLayout.LayoutParams(0,-2,1));
    }
    private TextView label(String text, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setLineSpacing(0,1.04f);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }
    private void touch(View v,Runnable onClick) {
        v.setForeground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x23553dde),
                null,shape(WHITE,16)));
        v.setOnClickListener(x -> onClick.run());
        v.setFocusable(true);
    }
    private Button btn(String text, int color, int ink, Runnable click) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextColor(ink);
        b.setTextSize(15);
        b.setMinHeight(dp(52));
        b.setMinimumHeight(dp(52));
        b.setPadding(dp(8),dp(10),dp(8),dp(10));
        b.setStateListAnimator(null);
        b.setBackground(shape(color,16));
        touch(b,click);
        return b;
    }
    private void action(String text, Runnable click) { add(page,btn(text,PRIMARY,WHITE,click),14); }
    private void link(String text, Runnable click) { add(page,btn(text,WHITE,PRIMARY,click),10); }
    private void note(String text) { add(page,label(text,14,MUTED,false),10); }
    private void message(String text) { Toast.makeText(this,text,Toast.LENGTH_LONG).show(); }
    private void open(Intent intent) {
        try { startActivity(intent); }
        catch (RuntimeException e) { message("Откройте этот раздел в настройках Android"); }
    }
    private void navigate(int dest) {
        tab=dest;
        scroll.scrollTo(0,0);
        render();
    }
    private void tabs() {
        nav.setVisibility(View.VISIBLE);
        nav.removeAllViews();
        String[] names={"Пауза","Приложения","Защита"};
        String[] icons={"timer","apps","shield"};
        for (int i=0;i<names.length;i++) {
            final int id=i;
            int color = id==tab ? PRIMARY : MUTED;
            LinearLayout button=box(LinearLayout.VERTICAL);
            button.setGravity(Gravity.CENTER);
            button.setPadding(dp(2),dp(6),dp(2),dp(5));
            if (id==tab) button.setBackground(shape(LIGHTER,16));
            button.setSelected(id==tab);
            center(button,new Art(this,icons[i],color),22,22,0);
            TextView t=label(names[i],12,color,id==tab);
            t.setGravity(Gravity.CENTER);
            add(button,t,3);
            touch(button,() -> navigate(id));
            flex(nav,button);
        }
    }
    private String mode(boolean all) { return all ? BLACK : LIGHT; }
    private String clock() {
        long seconds=(session.remaining()+999)/1000;
        return String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60);
    }
    private void render() {
        if (!unlocked || catalog==null) return;
        page.removeAllViews();
        countdown=null;
        state=status();
        wasActive=session.remaining()>0;
        if (wasActive) full=session.full();
        tabs();
        LinearLayout head=box(LinearLayout.HORIZONTAL);
        if (tab==0) {
            ImageView mark=new ImageView(this);
            mark.setImageResource(R.drawable.icon);
            head.addView(mark,dp(34),dp(34));
            flex(head,label("  Phone Blocker",19,INK,true));
            boolean issue=wasActive && !session.effective();
            TextView badge=label(issue ? "Сбой" : wasActive ? "Активно" : "Выключено",12,
                    issue?ERR:wasActive?GOOD:MUTED,true);
            badge.setBackground(shape(issue?AMBER:wasActive?MINT:0xffe6e6f0,18));
            badge.setPadding(dp(10),dp(6),dp(10),dp(6));
            head.addView(badge);
        } else flex(head,label(tab==1 ? "Приложения" : "Защита",27,INK,true));
        add(page,head,0);
        if (session.started() && !wasActive) {
            note("Время вышло. Android ещё не снял все ограничения.");
            action("Повторить снятие",() -> { session.end(); render(); });
        } else if (tab==1) apps();
        else if (tab==2) protection();
        else home();
    }
    private String countLabel(int size) {
        int n=size%100;
        String suffix=n>=11 && n<=14 ? "приложений" :
                n%10==1 ? "приложение" : n%10>=2 && n%10<=4 ? "приложения" : "приложений";
        return size+" "+suffix;
    }
    private void hero() {
        boolean cool=wasActive && session.duration()==Deadline.COOL;
        LinearLayout band=box(LinearLayout.HORIZONTAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                full ? new int[]{0xff21213e,0xff3f3268} : new int[]{0xff5943db,0xff7963eb});
        bg.setCornerRadius(dp(26));
        band.setBackground(bg);
        band.setPadding(dp(19),dp(20),dp(14),dp(20));
        LinearLayout text=box(LinearLayout.VERTICAL);
        add(text,label(wasActive ? (cool ? "Охлаждение" : "Осталось") : "Режим защиты",14,0xffe5e3ff,true),0);
        if (wasActive) {
            countdown=label(clock(),32,WHITE,true);
            countdown.setFontFeatureSettings("tnum");
            countdown.setAutoSizeTextTypeUniformWithConfiguration(17,32,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            countdown.setMaxLines(1);
            countdown.setMinHeight(dp(43));
            add(text,countdown,4);
        } else add(text,label(full ? "Блэкаут" : LIGHT,30,WHITE,true),2);
        TextView detail=label(wasActive ? "До "+session.endText() : countLabel(names(full).size()),14,WHITE,false);
        add(text,detail,5);
        flex(band,text);
        dial=new Art(this,"dial",LIME);
        if (wasActive) dial.progress((float)session.remaining()/session.duration());
        band.addView(dial,dp(88),dp(88));
        if (!wasActive) touch(band,() -> navigate(1));
        add(page,band,18);
    }
    private void selector() {
        if (wasActive) return;
        LinearLayout chooser=box(LinearLayout.HORIZONTAL);
        chooser.setPadding(dp(4),dp(4),dp(4),dp(4));
        chooser.setBackground(shape(0xffe6e6f1,18));
        for (int i=0;i<2;i++) {
            boolean chosen=i==1;
            Button b=btn(mode(chosen),full==chosen?WHITE:Color.TRANSPARENT,full==chosen?PRIMARY:MUTED,
                () -> {full=chosen; render();});
            b.setSelected(full==chosen);
            b.setMinHeight(dp(44)); b.setMinimumHeight(dp(44));
            chooser.addView(b,new LinearLayout.LayoutParams(0,-2,i==0?.79f:1.21f));
        }
        add(page,chooser,14);
    }
    private void smallTitle(String text) {
        TextView t=label(text,16,INK,true);
        t.setPadding(dp(3),0,0,0);
        add(page,t,18);
    }
    private void row(String icon, String name,String subtitle,int color,Runnable click) {
        LinearLayout line=box(LinearLayout.HORIZONTAL);
        line.setBackground(shape(WHITE,17));
        line.setPadding(dp(13),dp(12),dp(11),dp(12));
        Art art=new Art(this,icon,color);

        LinearLayout holder=box(LinearLayout.HORIZONTAL);
        holder.setGravity(Gravity.CENTER);
        holder.setBackground(shape(color==ERR ? AMBER : color==GOOD ? MINT : LIGHTER,12));
        holder.addView(art,dp(20),dp(20));
        line.addView(holder,dp(36),dp(36));
        LinearLayout body=box(LinearLayout.VERTICAL);
        body.setPadding(dp(12),0,dp(5),0);
        add(body,label(name,15,INK,true),0);
        if (subtitle!=null) add(body,label(subtitle,13,color==ERR?ERR:MUTED,false),3);
        flex(line,body);
        if (click!=null) {
            line.addView(new Art(this,"next",MUTED),dp(16),dp(16));
            touch(line,click);
        }
        add(page,line,9);
    }
    private boolean ready() { return Guard.ready() || session.owner(); }
    private boolean key() { return session.p.contains("secret"); }
    private void home() {
        hero();
        selector();
        if (wasActive) smallTitle(mode(full));
        note(full ? "Закрыты банки, МФО, Ozon, Яндекс Go, магазины и браузеры. Связь и VPN остаются."
            : "Ozon Банк и браузеры доступны. Через сайты всё ещё можно войти в банк или МФО.");
        if (wasActive) {
            boolean healthy=session.effective();
            if (!healthy || (!session.owner()&&!Guard.ready())) {
                row("shield",healthy ? "Работает резерв" : "Защита прервана",
                        "Восстановите основную службу",ERR,this::accessibility);
            }
            if (session.p.getBoolean("incomplete",false) || !session.p.getStringSet("refused",Collections.emptySet()).isEmpty())
                row("shield","Android отклонил часть правил","Проверьте список",ERR,() -> navigate(1));
            row("apps","На паузе · "+names(full).size(),"Список нельзя изменить до сброса",PRIMARY,() -> navigate(1));
            row("shield","Состояние защиты",summary(),weak()?ERR:GOOD,() -> navigate(2));
            action("Снять по ключу",() -> password(true));
            note("Пауза завершится сама. Отпечаток и код экрана не заменяют ключ сброса.");
            return;
        }
        if (!ready() || !key() || (session.owner() && !session.exact())) {
            smallTitle("Подготовка");
            if (!ready()) row("shield","Включить службу","Специальные возможности Android",PRIMARY,this::accessibility);
            if (!key()) row("lock","Задать ключ сброса","Отдельный пароль для снятия паузы",PRIMARY,() -> password(false));
            if (session.owner() && !session.exact()) row("timer","Разрешить точный таймер",null,PRIMARY,this::alarm);
        } else {
            action("Включить на 24 часа",() -> confirm(Deadline.DAY));
            add(page,btn("Остыть на 2 часа",LIGHTER,PRIMARY,() -> {
                if (session.owner()) confirm(Deadline.COOL); else begin(Deadline.COOL);
            }),9);
        }
        row("shield","Проверить защиту",summary(),weak()?ERR:GOOD,() -> navigate(2));
        if (!key() || !ready()) note("После настройки выберите паузу на сутки или охлаждение на 2 часа.");
    }
    private boolean weak() {
        return !session.owner() && (!session.isAdmin() || session.debugging() ||
            !session.backupEnabled() || !Guard.ready() || (wasActive && !BackupGuard.running()));
    }
    private String summary() {
        if (session.owner()) return "Системные правила Android";
        List<String> info=new ArrayList<>();
        if (session.debugging()) info.add("Включена отладка");
        if (!session.isAdmin()) info.add("Нет защиты удаления");
        if (!session.backupEnabled() || (wasActive && !BackupGuard.running())) info.add("Нет резерва");
        if (info.isEmpty()) return "Администратор и резерв подключены";
        return TextUtils.join(" · ",info);
    }
    private void alarm() {
        open(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));
    }
    private void show(AlertDialog.Builder b) {
        if (dialog!=null) dialog.dismiss();
        dialog=b.show();
        if (dialog.getWindow()!=null && login.secured())
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void confirm(long length) {
        if (session.started()) return;
        String extra=session.owner() ?
            "Android запретит установку, удаление, отладку и перевод часов. USB-отладку позже понадобится включить вручную." :
            "Служба вернёт на главный экран при открытии выбранных приложений. Доступ через настройки Android сохраняется.";
        show(new AlertDialog.Builder(this).setTitle(mode(full)+(length==Deadline.COOL ? " · 2 часа":" · 24 часа"))
            .setMessage(extra+"\n\n"+(full ? "Браузеры закроются. Встроенные страницы других приложений могут остаться." :
                "Браузеры останутся доступны, в том числе сайты банков и МФО.")+"\n\nДосрочный сброс только по ключу.")
            .setNegativeButton("Отмена",null)
            .setPositiveButton("Включить",(d,w) -> begin(length)));
    }
    private void begin(long length) {
        if (!unlocked || !running || session.started()) return;
        try {
            catalog=new Catalog(this);
            session.begin(full,catalog,length);
        } catch (RuntimeException error) {
            message(error instanceof IllegalStateException ? error.getMessage() : "Проверьте разрешения Android");
        }
        navigate(0);
    }
    private void apps() {
        selector();
        if (wasActive) smallTitle(mode(full)+" · список зафиксирован");
        note(full ? "Браузеры и Ozon Банк на паузе. Встроенные страницы мессенджеров могут открываться."
            : "Браузеры и Ozon Банк доступны. Сайты банков и МФО не фильтруются.");
        if (!wasActive) link("Добавить приложения",this::chooseExtra);
        Set<String> selected=session.started()?session.targets():catalog.targets(full,session.extra());
        Set<String> refused=session.p.getStringSet("refused",Collections.emptySet());
        smallTitle("Под ограничением · "+names(full).size());
        LinearLayout list=box(LinearLayout.VERTICAL);
        list.setBackground(shape(WHITE,19));
        list.setPadding(dp(14),dp(6),dp(10),dp(6));
        for (Catalog.Entry a : catalog.apps) {
            if (!selected.contains(a.pkg)) continue;
            LinearLayout item=box(LinearLayout.HORIZONTAL);
            item.setPadding(0,dp(9),0,dp(9));
            ImageView icon=new ImageView(this);
            try { icon.setImageDrawable(getPackageManager().getApplicationIcon(a.pkg)); }
            catch (Exception e) { icon.setImageResource(R.drawable.icon); }
            item.addView(icon,dp(34),dp(34));
            TextView title=label(a.name,15,INK,true);
            title.setPadding(dp(12),0,dp(4),0);
            flex(item,title);
            item.addView(label(refused.contains(a.pkg)?"Отклонено":"Пауза",12,refused.contains(a.pkg)?ERR:PRIMARY,false));
            add(list,item,0);
        }
        add(page,list,10);
        note(session.owner()?"Установка и удаление ограничиваются системой.":
                "Дополнительно закрываются стандартные окна установки и удаления Android.");
    }
    private List<String> names(boolean all) {
        Set<String> selected=session.started()?session.targets():catalog.targets(all,session.extra());
        List<String> result=new ArrayList<>();
        for (Catalog.Entry app:catalog.apps) if (selected.contains(app.pkg)) result.add(app.name);
        return result;
    }
    private void protection() {
        boolean managed=session.owner(), backup=session.backupEnabled();
        smallTitle("Ограничения Android");
        if (managed) {
            row("shield","Владелец устройства","Системный запрет установки, удаления и отладки во время паузы",GOOD,null);
            if (!session.exact()) row("timer","Точный таймер","Разрешить",ERR,this::alarm);
        } else {
            row("shield","Основная служба",Guard.ready() ? "Подключена" : "Нажмите для настройки",
                Guard.ready()?GOOD:PRIMARY,this::accessibility);
            boolean admin=session.isAdmin();
            row("lock","Защита от удаления",admin ? "Администратор активен" : "Дополнительное подтверждение Android",
                admin?GOOD:PRIMARY,admin&&wasActive?null:this::adminDialog);
            row("apps","Резервная проверка",backup ?
                (wasActive ? (BackupGuard.running()?"Работает":"Требуется повторный запуск") : "Готова к запуску") :
                "Если отключат основную службу",backup?GOOD:PRIMARY,
                (backup && wasActive && BackupGuard.running())?null:this::backupDialog);
            if (session.debugging())
                row("lock","Отладка включена","Через компьютер можно снять защиту. Выключите отладку по USB и Wi-Fi.",ERR,
                    () -> open(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)));
            else row("check","Отладка выключена","USB и Wi-Fi",GOOD,null);
            note("На личном телефоне Android позволяет отозвать разрешения. Полный запрет доступен владельцу управляемого устройства.");
        }
        smallTitle("Вход и сброс");
        row("finger","Вход в приложение",login.biometric()?"Биометрия или код устройства":
            login.secured()?"Код устройства":"Настройте блокировку экрана",login.secured()?GOOD:ERR,
            () -> open(new Intent(Settings.ACTION_SECURITY_SETTINGS)));
        row("lock",key()?"Ключ сброса":"Задать ключ сброса",
            wasActive?"Смена закрыта до конца паузы":key()?"Задан · нажмите для замены":"Минимум 8 символов",
            key()?GOOD:PRIMARY,wasActive?null:() -> password(false));
        smallTitle("Связь");
        note("Phone Blocker не отключает интернет и не меняет VPN. В лёгком режиме доступны сайты банков и МФО. В полном закрываются браузеры и поиск Google.");
    }
    private void accessibility() {
        show(new AlertDialog.Builder(this).setTitle("Служба Phone Blocker")
            .setMessage("Выберите Phone Blocker среди скачанных служб и включите её. Служба реагирует на открытие выбранных окон и возвращает домой. Содержимое окон не читает.\n\nЕсли Android ограничил доступ, проверьте меню «О приложении» → «Разрешить ограниченные настройки».")
            .setNegativeButton("Отмена",null)
            .setPositiveButton("К настройкам",(d,w) -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
    }
    private void adminDialog() {
        if (session.owner() || session.dpm==null) return;
        if (session.isAdmin()) {
            if (session.started()) return;
            show(new AlertDialog.Builder(this).setTitle("Снять права администратора?")
                .setMessage("Удаление Phone Blocker снова станет доступно без дополнительного шага.")
                .setNegativeButton("Отмена",null).setPositiveButton("Снять",(d,w) -> {
                    if (!session.started()) session.dpm.removeActiveAdmin(session.admin);
                }));
            return;
        }
        Intent a=new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,session.admin)
            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Перед удалением Phone Blocker потребуется отключить администратора. После паузы приложение запросит снятие прав. Без прав стирания данных или смены PIN.");
        open(a);
    }
    private void backupDialog() {
        boolean available=BackupGuard.available(this);
        boolean active=session.backupEnabled();
        String text="Резерв возвращает на домашний экран, если основная служба отключена. Пока идёт пауза, Android показывает уведомление.\n\nНужны доступ к статистике запуска и разрешение поверх окон для возврата домой. История не сохраняется. Поверх других приложений ничего не рисуется.\n\n";
        boolean usage=BackupGuard.usageAllowed(this);
        String step=!usage?"1. Разрешите доступ к статистике использования.":!available?
                "2. Разрешите действие поверх других приложений.":"Оба разрешения получены.";
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle("Резервная проверка").setMessage(text+step)
            .setNegativeButton("Отмена",null);
        if (!available) b.setPositiveButton("Настройки",(d,w) -> {
            Uri pkg=Uri.parse("package:"+getPackageName());
            Intent intent=new Intent(usage?Settings.ACTION_MANAGE_OVERLAY_PERMISSION:Settings.ACTION_USAGE_ACCESS_SETTINGS,pkg);
            if (intent.resolveActivity(getPackageManager())==null) intent.setData(null);
            open(intent);
        });
        else if (active && !wasActive) b.setPositiveButton("Выключить",(d,w)->{
            if (!session.started()) session.p.edit().putBoolean("backup",false).apply();
            render();
        });
        else b.setPositiveButton("Включить",(d,w)->{
            session.p.edit().putBoolean("backup",true).apply();
            if (Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0)
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},710);
            BackupGuard.startIfEnabled(this,session);
            render();
        });
        show(b);
    }
    private void chooseExtra() {
        if (session.started()) return;
        List<Catalog.Entry> list = new ArrayList<>();
        for (Catalog.Entry a : catalog.apps) if (a.kind == Rules.Kind.OTHER) list.add(a);
        boolean[] checked = new boolean[list.size()];
        String[] choices = new String[list.size()];
        for (int i=0; i<list.size(); i++) {
            Catalog.Entry a = list.get(i);
            choices[i] = a.name;
            checked[i] = session.extra().contains(a.pkg);
        }
        show(new AlertDialog.Builder(this).setTitle("Добавить в оба режима")
            .setMultiChoiceItems(choices,checked,(d,i,on) -> checked[i]=on)
            .setNegativeButton("Отмена",null)
            .setPositiveButton("Сохранить",(d,w) -> {
                if (session.started()) return;
                Set<String> extra = new HashSet<>();
                for (int i=0; i<checked.length; i++) if (checked[i]) extra.add(list.get(i).pkg);
                session.p.edit().putStringSet("extra",extra).apply();
                render();
            }));
    }
    private EditText input(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD |
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
        e.setSaveEnabled(false);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(128)});
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        return e;
    }
    private void password(boolean unlock) {
        if (unlock != session.started()) return;
        LinearLayout box = box(LinearLayout.VERTICAL);
        box.setPadding(dp(22),dp(10),dp(22),0);
        EditText a = input("Пароль"), b = input("Повторите пароль");
        if (!unlock) add(box,label("Минимум 8 символов. Можно попросить близкого человека задать пароль. Если его забыть, пауза закончится сама.",14,MUTED,false),0);
        add(box,a,8);
        if (!unlock) add(box,b,6);
        TextView error = label("",14,ERR,true);
        add(box,error,4);
        ScrollView body = new ScrollView(this);
        body.addView(box);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(unlock ? "Завершить паузу" : "Ключ для сброса")
            .setView(body).setNegativeButton("Отмена",null)
            .setPositiveButton(unlock ? "Снять" : "Сохранить",null).create();
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog=d;
        d.show();
        Button ok = d.getButton(AlertDialog.BUTTON_POSITIVE);
        ok.setOnClickListener(v -> {
            if (unlock && session.waitSeconds()>0) {
                error.setText("Повторите через " + session.waitSeconds() + " с");
                return;
            }
            if (!unlock && (a.length()<8 || a.getText().toString().trim().isEmpty())) {
                error.setText("Введите минимум 8 символов");
                return;
            }
            if (!unlock && !TextUtils.equals(a.getText(),b.getText())) {
                error.setText("Пароли не совпадают");
                return;
            }
            char[] chars = new char[a.length()];
            a.getText().getChars(0,chars.length,chars,0);
            a.getText().clear();
            b.getText().clear();
            ok.setEnabled(false);
            d.setCancelable(false);
            d.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
            error.setText("Проверка…");
            String stored = session.p.getString("secret","");
            new Thread(() -> {
                try {
                    String saved = unlock ? null : Secret.create(chars);
                    boolean valid = !unlock || Secret.verify(chars,stored);
                    runOnUiThread(() -> {
                        if (isDestroyed() || isFinishing() || !unlocked || !d.isShowing()) return;
                        if (unlock != session.started()) { d.dismiss(); render(); return; }
                        if (!valid) {
                            session.wrongPassword();
                            error.setText(session.waitSeconds()>0 ? "Повторите через минуту" : "Неверный ключ");
                            ok.setEnabled(true);
                            d.setCancelable(true);
                            d.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                            return;
                        }
                        if (unlock) { session.end(); tab=0; }
                        else if (!session.p.edit().putString("secret",saved).commit()) message("Пароль не сохранён");
                        d.dismiss();
                        scroll.scrollTo(0,0);
                        render();
                    });
                } catch (Exception ex) {
                    runOnUiThread(() -> {
                        if (!isDestroyed()) { d.dismiss(); message("Не удалось проверить пароль"); }
                    });
                } finally { Arrays.fill(chars,'\0'); }
            }).start();
        });
    }
}
