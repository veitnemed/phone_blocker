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
    private static final int PAPER=0xfff5f6f1, INK=0xff142e28, MUTED=0xff51655d,
        PINE=0xff103e36, LEAF=0xffc5f69a, WHITE=0xffffffff, MINT=0xffdceee2, ERR=0xff943f27;
    private static final String LIGHT="Лёгкий", BLACK="Полный блэкаут";
    private Session session;
    private Catalog catalog;
    private LinearLayout page;
    private ScrollView scroll;
    private TextView countdown;
    private boolean full, running, wasReady;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        public void run() {
            if (!running) return;
            if (wasReady != Guard.ready() || (countdown != null && session.remaining() == 0)) {
                session.reconcile();
                render();
            } else if (countdown != null) countdown.setText(clock());
            handler.postDelayed(this, 1000);
        }
    };

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        session = new Session(this);
        full = b != null && b.getBoolean("full");
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(PAPER);
        scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((v,i) -> {
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i.consumeSystemWindowInsets();
        });
        page = box(LinearLayout.VERTICAL);
        page.setPadding(dp(20),dp(18),dp(20),dp(32));
        scroll.addView(page);
        setContentView(scroll);
    }
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("full",full);
    }
    @Override public void onResume() {
        super.onResume();
        running = true;
        session.reconcile();
        catalog = new Catalog(this);
        render();
        handler.postDelayed(tick,1000);
    }
    @Override public void onPause() {
        running = false;
        handler.removeCallbacks(tick);
        super.onPause();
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
    private void add(LinearLayout to, View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin = dp(top);
        to.addView(v,lp);
    }
    private TextView label(String text, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setLineSpacing(0,1.08f);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }
    private Button btn(String text, int color, int ink, Runnable click) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextColor(ink);
        b.setTextSize(15);
        b.setMinHeight(dp(50));
        b.setMinimumHeight(dp(50));
        b.setPadding(dp(10),dp(10),dp(10),dp(10));
        b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x2825826a),
                shape(color,15), null));
        b.setOnClickListener(v -> click.run());
        return b;
    }
    private LinearLayout card(int color, int gap) {
        LinearLayout l = box(LinearLayout.VERTICAL);
        l.setBackground(shape(color,22));
        l.setPadding(dp(17),dp(17),dp(17),dp(17));
        add(page,l,gap);
        return l;
    }
    private void action(String text, Runnable click) { add(page,btn(text,PINE,WHITE,click),14); }
    private void link(String text, Runnable click) { add(page,btn(text,WHITE,PINE,click),9); }
    private void note(String text) { add(page,label(text,14,MUTED,false),12); }
    private void message(String text) { Toast.makeText(this,text,Toast.LENGTH_LONG).show(); }
    private void open(Intent intent) {
        try { startActivity(intent); }
        catch (RuntimeException e) { message("Откройте этот раздел в настройках Android"); }
    }

    private void render() {
        page.removeAllViews();
        countdown = null;
        wasReady = Guard.ready();
        LinearLayout head = box(LinearLayout.HORIZONTAL);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.icon);
        head.addView(mark, dp(34),dp(34));
        TextView title = label("  Phone Blocker",18,INK,true);
        head.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        boolean active = session.remaining() > 0;
        TextView tag = label(active ? "На паузе" : "Выключено",12,PINE,true);
        tag.setPadding(dp(10),dp(6),dp(10),dp(6));
        tag.setBackground(shape(active ? LEAF : MINT,15));
        head.addView(tag);
        add(page,head,0);
        if (active) activePage();
        else if (session.started()) {
            note("Срок истёк. Android ещё не снял все ограничения. Идёт повторная попытка.");
            action("Повторить снятие",() -> { session.end(); render(); });
        } else idlePage();
    }
    private String mode(boolean all) { return all ? BLACK : LIGHT; }
    private String ozon(boolean all) {
        return all ? "Ozon Банк тоже закрыт" : "Ozon Банк останется доступен";
    }
    private void select(boolean all) { full = all; render(); }
    private void idlePage() {
        LinearLayout panel = card(PINE,20);
        add(panel,label("Пауза на 24 часа",26,WHITE,true),0);
        add(panel,label("Банки и МФО, Яндекс Go, Ozon, магазины приложений и установщик Android.",15,0xffd6e8df,false),8);
        LinearLayout chooser = box(LinearLayout.HORIZONTAL);
        Button light = btn(LIGHT,full ? 0xff235449 : LEAF,full ? WHITE : INK,() -> select(false));
        Button dark = btn(BLACK,full ? LEAF : 0xff235449,full ? INK : WHITE,() -> select(true));
        light.setSelected(!full);
        dark.setSelected(full);
        chooser.addView(light,new LinearLayout.LayoutParams(0,-2,0.82f));
        LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(0,-2,1.4f);
        second.leftMargin = dp(6);
        chooser.addView(dark,second);
        add(panel,chooser,16);
        add(panel,label(ozon(full),14,LEAF,true),12);
        boolean key = session.p.contains("secret");
        boolean owner = session.owner();
        boolean ready = owner || wasReady;
        LinearLayout setup = card(WHITE,14);
        add(setup,label("Перед запуском",18,INK,true),0);
        add(setup,label(ready ? (owner ? "✓  Управляемое устройство" : "✓  Служба подключена")
            : "1    Включите службу Phone Blocker",15,ready ? PINE : INK,true),10);
        add(setup,label(key ? "✓  Пароль задан" : "2    Задайте пароль для сброса",15,key ? PINE : INK,true),8);
        if (!ready) {
            add(setup,label("Служба вернёт на главный экран при запуске выбранного приложения. Содержимое окон не читает.",14,MUTED,false),10);
            action("Открыть спецвозможности",this::accessibility);
        } else if (owner && !session.exact()) {
            action("Разрешить точный таймер",() -> open(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:" + getPackageName()))));
        } else if (!key) action("Задать пароль",() -> password(false));
        else action("Включить на 24 часа",this::confirm);
        link("Список приложений  ·  " + names(full).size(),this::showList);
        link("Добавить приложения",this::chooseExtra);
        if (!owner && session.dpm != null) {
            boolean admin = session.isAdmin();
            link(admin ? "Снять права администратора" : "Защита от удаления",this::adminDialog);
        }
        if (key) link("Заменить пароль",() -> password(false));
        else if (!ready) link("Задать пароль",() -> password(false));
        note(owner ? "Android запретит установку и удаление приложений на время паузы."
            : "Служба закрывает окна установщика. Её можно отключить в настройках. Сайты и уведомления остаются доступны.");
    }
    private String clock() {
        long seconds = (session.remaining()+999)/1000;
        return String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60);
    }
    private void activePage() {
        full = session.full();
        LinearLayout panel = card(PINE,20);
        add(panel,label(mode(full),18,LEAF,true),0);
        countdown = label(clock(),45,WHITE,true);
        countdown.setFontFeatureSettings("tnum");
        add(panel,countdown,12);
        add(panel,label("До " + session.endText(),17,WHITE,false),4);
        add(panel,label(ozon(full),15,LEAF,false),18);
        if (!wasReady && !session.owner()) {
            add(page,label("Служба выключена. Пока она не работает, приложения доступны.",16,ERR,true),14);
            action("Восстановить службу",this::accessibility);
        }
        Set<String> refused = session.p.getStringSet("refused",Collections.emptySet());
        if (!refused.isEmpty() || session.p.getBoolean("incomplete",false)) {
            add(page,label("Android применил не все ограничения. Проверьте список приложений.",15,ERR,true),14);
            if (!wasReady) action("Подключить службу",this::accessibility);
        }
        note("Пауза закончится автоматически. До этого времени сменить режим или список можно только после сброса.");
        link("Список приложений  ·  " + names(full).size(),this::showList);
        action("Снять по паролю",() -> password(true));
        note("Звонки и экстренная помощь остаются доступны.");
    }
    private void accessibility() {
        new AlertDialog.Builder(this).setTitle("Служба Phone Blocker")
            .setMessage("В разделе скачанных приложений выберите Phone Blocker и включите службу. Она реагирует на открытие выбранных окон и возвращает домой.\n\nЕсли Android ограничил доступ, проверьте меню «О приложении» → «Разрешить ограниченные настройки».\n\nВернитесь сюда для запуска таймера.")
            .setNegativeButton("Отмена",null)
            .setPositiveButton("К настройкам",(d,w) -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show();
    }
    private void adminDialog() {
        if (session.started() || session.owner()) return;
        if (session.isAdmin()) {
            session.dpm.removeActiveAdmin(session.admin);
            handler.postDelayed(this::render,800);
            return;
        }
        Intent a = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,session.admin)
            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Необязательно. До удаления Phone Blocker сначала нужно будет отключить администратора. После паузы приложение само запросит снятие прав. Без прав стирания данных или смены PIN.");
        open(a);
    }
    private void confirm() {
        if (session.started()) return;
        new AlertDialog.Builder(this).setTitle(mode(full) + " · 24 часа")
            .setMessage(ozon(full) + ".\n\n" + (session.owner() ?
                "Android ограничит установку и удаление приложений." :
                "Служба закроет выбранные приложения и окна установщика. Это не системный запрет.") +
                "\n\nДосрочный сброс только по паролю. Звонки останутся доступны.")
            .setNegativeButton("Отмена",null)
            .setPositiveButton("Включить",(d,w) -> {
                try { session.begin(full,catalog); }
                catch (IllegalStateException e) { message(e.getMessage()); }
                scroll.scrollTo(0,0);
                render();
            }).show();
    }
    private List<String> names(boolean all) {
        Set<String> selected = session.started() ? session.targets() : catalog.targets(all,session.extra());
        Set<String> refused = session.p.getStringSet("refused",Collections.emptySet());
        List<String> result = new ArrayList<>();
        for (Catalog.Entry app : catalog.apps) {
            if (selected.contains(app.pkg)) result.add(app.name +
                (refused.contains(app.pkg) ? " (Android отклонил приостановку)" : ""));
        }
        return result;
    }
    private void showList() {
        List<String> lines = names(full);
        String extra = session.owner() ? "Системный запрет установки и удаления" :
            "Окна установщика и удаления Android";
        new AlertDialog.Builder(this).setTitle(mode(full))
            .setMessage(ozon(full) + ".\n\n" + TextUtils.join("\n",lines) + "\n\n+ " + extra +
                "\n\nЕсли здесь нет нужного приложения, добавьте его вручную до запуска.")
            .setPositiveButton("Закрыть",null).show();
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
        new AlertDialog.Builder(this).setTitle("Добавить в оба режима")
            .setMultiChoiceItems(choices,checked,(d,i,on) -> checked[i]=on)
            .setNegativeButton("Отмена",null)
            .setPositiveButton("Сохранить",(d,w) -> {
                if (session.started()) return;
                Set<String> extra = new HashSet<>();
                for (int i=0; i<checked.length; i++) if (checked[i]) extra.add(list.get(i).pkg);
                session.p.edit().putStringSet("extra",extra).apply();
                render();
            }).show();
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
        AlertDialog d = new AlertDialog.Builder(this).setTitle(unlock ? "Завершить паузу" : "Пароль для сброса")
            .setView(body).setNegativeButton("Отмена",null)
            .setPositiveButton(unlock ? "Снять" : "Сохранить",null).create();
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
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
                        if (isDestroyed() || isFinishing() || !d.isShowing()) return;
                        if (unlock != session.started()) { d.dismiss(); render(); return; }
                        if (!valid) {
                            session.wrongPassword();
                            error.setText(session.waitSeconds()>0 ? "Повторите через минуту" : "Неверный пароль");
                            ok.setEnabled(true);
                            d.setCancelable(true);
                            d.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                            return;
                        }
                        if (unlock) session.end();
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
