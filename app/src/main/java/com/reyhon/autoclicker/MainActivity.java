package com.reyhon.autoclicker;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int ACCENT = Color.parseColor("#2ECC8F");
    private static final int CARD = Color.parseColor("#0D120F");
    private static final int MUTED = Color.parseColor("#A9BDB2");
    private static final int RED = Color.parseColor("#FF7A7A");

    private TextView statusText;
    private TextView cpsText;
    private TextView macroText;
    private Button overlayBtn;
    private Button startBtn;
    private LinearLayout tabClick, tabMacro, tabProfiles;
    private Button tabBtn1, tabBtn2, tabBtn3;
    private LinearLayout profileList;
    private EditText profileName;
    private EditText macroPoint;
    private EditText macroWait;
    private final Button[] modeBtns = new Button[4];

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.BLACK);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(20), dp(26), dp(20), dp(26));
        scroll.addView(root);

        root.addView(text("کلیکر", 30, Color.WHITE, true));
        TextView sub = text("کلیک، نگه داشتن، سوایپ و ماکرو — جایی که می‌خوای، با سرعتی که می‌خوای.", 14, MUTED, false);
        sub.setPadding(0, dp(4), 0, dp(16));
        root.addView(sub);

        statusText = text("", 14, ACCENT, true);
        root.addView(card(statusText));

        // Tabs
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabBtn1 = tabButton("کلیک", 0);
        tabBtn2 = tabButton("ماکرو", 1);
        tabBtn3 = tabButton("پروفایل‌ها", 2);
        tabs.addView(tabBtn1, weightLp());
        tabs.addView(tabBtn2, weightLp());
        tabs.addView(tabBtn3, weightLp());
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tabsLp.bottomMargin = dp(14);
        tabs.setLayoutParams(tabsLp);
        root.addView(tabs);

        tabClick = section();
        tabMacro = section();
        tabProfiles = section();
        root.addView(tabClick);
        root.addView(tabMacro);
        root.addView(tabProfiles);
        buildClickTab();
        buildMacroTab();
        buildProfilesTab();
        selectTab(0);

        TextView warn = text("بعضی برنامه‌ها و بازی‌ها کلیکر خودکار رو تشخیص می‌دن و ممکنه حسابت رو محدود یا بن کنن؛ با مسئولیت خودت استفاده کن.", 12, MUTED, false);
        warn.setPadding(dp(4), dp(14), dp(4), 0);
        root.addView(warn);

        setContentView(scroll);
    }

    private LinearLayout section() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams weightLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1);
        lp.setMarginStart(dp(3));
        lp.setMarginEnd(dp(3));
        return lp;
    }

    private Button tabButton(String s, final int idx) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectTab(idx); }
        });
        return b;
    }

    private void selectTab(int idx) {
        tabClick.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
        tabMacro.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
        tabProfiles.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
        Button[] all = {tabBtn1, tabBtn2, tabBtn3};
        for (int i = 0; i < 3; i++) {
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(999));
            bg.setColor(i == idx ? ACCENT : CARD);
            all[i].setBackground(bg);
            all[i].setTextColor(i == idx ? Color.BLACK : Color.WHITE);
        }
        if (idx == 2) refreshProfiles();
        refresh();
    }

    // ---------- Click tab ----------
    private void buildClickTab() {
        Button accBtn = button("۱. فعال کردن دسترسی کلیکر", true);
        accBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                Toast.makeText(MainActivity.this,
                        "توی لیست «کلیکر» رو پیدا کن و روشنش کن. اگه «تنظیمات محدودشده» داد: اطلاعات برنامه ← سه‌نقطه ← اجازه تنظیمات محدودشده",
                        Toast.LENGTH_LONG).show();
            }
        });
        tabClick.addView(accBtn);

        Button ovBtn = button("۲. اجازه نمایش روی برنامه‌های دیگه", false);
        ovBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(MainActivity.this)) {
                    Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                    Toast.makeText(MainActivity.this, "اجازه نمایش روی بقیه برنامه‌ها رو روشن کن",
                            Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(MainActivity.this, "این اجازه از قبل داده شده ✓", Toast.LENGTH_SHORT).show();
                }
            }
        });
        tabClick.addView(ovBtn);

        overlayBtn = button("۳. نمایش نشانگر روی صفحه", false);
        overlayBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (ClickService.instance == null) {
                    Toast.makeText(MainActivity.this,
                            "سرویس کلیکر وصل نیست؛ اول قدم ۱ رو انجام بده و برگرد",
                            Toast.LENGTH_LONG).show();
                    refresh();
                    return;
                }
                if (ClickService.instance.isOverlayShown()) ClickService.instance.hideOverlay();
                else ClickService.instance.showOverlay();
                refresh();
            }
        });
        tabClick.addView(overlayBtn);

        TextView hint = text("نشانگر سبز رو بکش بذار روی نقطه. دکمه گرد سبز شروع و توقفه و شمارش کلیک‌ها روش دیده می‌شه. روی شیائومی اگه نشانگر نیومد، قدم ۲ رو حتماً انجام بده.", 13, MUTED, false);
        hint.setPadding(dp(4), dp(4), dp(4), dp(12));
        tabClick.addView(hint);

        // Mode
        LinearLayout modeCard = section();
        modeCard.addView(text("حالت حرکت", 16, Color.WHITE, true));
        String[] modes = {"کلیک", "نگه داشتن", "سوایپ ۱←۲", "ماکرو"};
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, dp(10), 0, dp(4));
        for (int i = 0; i < 4; i++) {
            final int m = i;
            Button b = new Button(this);
            b.setText(modes[i]);
            b.setTextSize(13);
            b.setAllCaps(false);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.get(MainActivity.this).edit().putInt("mode", m).apply();
                    if (m == 2 && Prefs.points(MainActivity.this) < 2)
                        Prefs.get(MainActivity.this).edit().putInt("points", 2).apply();
                    if (ClickService.instance != null && ClickService.instance.isOverlayShown())
                        ClickService.instance.showOverlay();
                    refreshModes();
                    refresh();
                }
            });
            modeBtns[i] = b;
            modeRow.addView(b, weightLp());
        }
        modeCard.addView(modeRow);
        modeCard.addView(text("سوایپ از نقطه ۱ به نقطه ۲ می‌کشه. ماکرو قدم‌هایی رو که توی تب ماکرو چیدی پشت سر هم اجرا می‌کنه.", 12, MUTED, false));
        tabClick.addView(card(modeCard));
        refreshModes();

        // Speed
        LinearLayout speedCard = section();
        cpsText = text("", 17, Color.WHITE, true);
        speedCard.addView(cpsText);
        SeekBar seek = new SeekBar(this);
        seek.setMax(49);
        seek.setProgress(Prefs.cps(this) - 1);
        seek.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                Prefs.get(MainActivity.this).edit().putInt("cps", p + 1).apply();
                updateCpsText();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        speedCard.addView(seek);
        speedCard.addView(text("سرعت ۱ تا ۵۰ کلیک در ثانیه. خیلی بالا روی بعضی گوشی‌ها کامل اجرا نمی‌شه.", 12, MUTED, false));
        tabClick.addView(card(speedCard));
        updateCpsText();

        // Options
        LinearLayout optCard = section();
        optCard.addView(numberRow("تعداد نقطه‌ها (۱ تا ۵)", "points", Prefs.points(this)));
        optCard.addView(numberRow("تعداد کلیک (۰ یعنی نامحدود)", "count", Prefs.countLimit(this)));
        optCard.addView(numberRow("نوسان تصادفی فاصله‌ها (میلی‌ثانیه)", "jitter", Prefs.jitter(this)));
        optCard.addView(numberRow("جابه‌جایی تصادفی نقطه (پیکسل)", "offset", Prefs.offset(this)));
        optCard.addView(numberRow("مدت نگه داشتن هر کلیک (میلی‌ثانیه)", "hold", Prefs.hold(this)));
        optCard.addView(numberRow("مدت سوایپ (میلی‌ثانیه)", "swipeDur", Prefs.swipeDur(this)));
        optCard.addView(numberRow("تأخیر شروع (ثانیه)", "delaySec", Prefs.delaySec(this)));
        optCard.addView(numberRow("توقف خودکار (دقیقه، ۰ یعنی هرگز)", "autoStopMin", Prefs.autoStopMin(this)));
        tabClick.addView(card(optCard));

        startBtn = button("شروع", true);
        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (ClickService.instance == null) {
                    Toast.makeText(MainActivity.this, "اول دسترسی کلیکر رو فعال کن", Toast.LENGTH_LONG).show();
                    return;
                }
                if (!ClickService.instance.isOverlayShown()) {
                    if (!ClickService.instance.showOverlay()) { refresh(); return; }
                }
                if (ClickService.instance.isRunning()) ClickService.instance.stopClicking();
                else ClickService.instance.startClicking();
                refresh();
            }
        });
        tabClick.addView(startBtn);
    }

    private void refreshModes() {
        int mode = Prefs.mode(this);
        for (int i = 0; i < 4; i++) {
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(999));
            bg.setColor(i == mode ? ACCENT : Color.BLACK);
            if (i != mode) bg.setStroke(dp(1), Color.parseColor("#1E352A"));
            modeBtns[i].setBackground(bg);
            modeBtns[i].setTextColor(i == mode ? Color.BLACK : Color.WHITE);
        }
    }

    // ---------- Macro tab ----------
    private void buildMacroTab() {
        LinearLayout c = section();
        c.addView(text("قدم‌های ماکرو", 16, Color.WHITE, true));
        macroText = text("", 14, MUTED, false);
        macroText.setPadding(0, dp(8), 0, dp(8));
        c.addView(macroText);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        row1.addView(text("شماره نقطه:", 14, Color.WHITE, false));
        macroPoint = smallInput("1");
        row1.addView(macroPoint);
        c.addView(row1);

        Button addTap = button("＋ کلیک روی این نقطه", false);
        addTap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addStep("T" + pointNum()); }
        });
        c.addView(addTap);
        Button addLong = button("＋ نگه داشتن روی این نقطه", false);
        addLong.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addStep("L" + pointNum()); }
        });
        c.addView(addLong);
        Button addSwipe = button("＋ سوایپ از نقطه ۱ به ۲", false);
        addSwipe.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addStep("S1-2"); }
        });
        c.addView(addSwipe);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        row2.addView(text("مکث (میلی‌ثانیه):", 14, Color.WHITE, false));
        macroWait = smallInput("500");
        row2.addView(macroWait);
        c.addView(row2);
        Button addWait = button("＋ مکث", false);
        addWait.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int ms = parse(macroWait, 500);
                addStep("W" + Math.max(0, Math.min(600000, ms)));
            }
        });
        c.addView(addWait);

        Button undo = button("حذف آخرین قدم", false);
        undo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String m = Prefs.macro(MainActivity.this);
                int i = m.lastIndexOf(';');
                Prefs.get(MainActivity.this).edit()
                        .putString("macro", i < 0 ? "" : m.substring(0, i)).apply();
                refreshMacro();
            }
        });
        c.addView(undo);
        Button clear = button("پاک کردن همه قدم‌ها", false);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.get(MainActivity.this).edit().putString("macro", "").apply();
                refreshMacro();
            }
        });
        c.addView(clear);
        c.addView(numberRow("تکرار ماکرو (۰ یعنی بی‌نهایت)", "macroRepeat", Prefs.macroRepeat(this)));
        tabMacro.addView(card(c));

        Button play = button("اجرای ماکرو", true);
        play.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.get(MainActivity.this).edit().putInt("mode", 3).apply();
                refreshModes();
                if (ClickService.instance == null) {
                    Toast.makeText(MainActivity.this, "اول دسترسی کلیکر رو فعال کن", Toast.LENGTH_LONG).show();
                    return;
                }
                if (!ClickService.instance.isOverlayShown())
                    if (!ClickService.instance.showOverlay()) return;
                if (ClickService.instance.isRunning()) ClickService.instance.stopClicking();
                else ClickService.instance.startClicking();
                refresh();
            }
        });
        tabMacro.addView(play);
        refreshMacro();
    }

    private int pointNum() {
        int n = parse(macroPoint, 1);
        return Math.max(1, Math.min(5, n));
    }

    private void addStep(String step) {
        String m = Prefs.macro(this);
        Prefs.get(this).edit().putString("macro", m.isEmpty() ? step : m + ";" + step).apply();
        refreshMacro();
    }

    private void refreshMacro() {
        String m = Prefs.macro(this);
        if (m.trim().isEmpty()) {
            macroText.setText("هنوز قدمی نیست. نقطه‌ها رو روی صفحه بچین، بعد قدم اضافه کن.");
            return;
        }
        String[] steps = m.split(";");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < steps.length; i++) {
            String s = steps[i].trim();
            sb.append(i + 1).append(". ");
            if (s.startsWith("T")) sb.append("کلیک روی نقطه ").append(s.substring(1));
            else if (s.startsWith("L")) sb.append("نگه داشتن روی نقطه ").append(s.substring(1));
            else if (s.startsWith("S")) sb.append("سوایپ ").append(s.substring(1).replace("-", " به "));
            else if (s.startsWith("W")) sb.append("مکث ").append(s.substring(1)).append(" میلی‌ثانیه");
            else sb.append(s);
            if (i < steps.length - 1) sb.append("\n");
        }
        macroText.setText(sb.toString());
    }

    // ---------- Profiles tab ----------
    private void buildProfilesTab() {
        LinearLayout c = section();
        c.addView(text("پروفایل یعنی ذخیره همه تنظیمات و جای نقطه‌ها و ماکرو با یه اسم.", 13, MUTED, false));
        profileName = new EditText(this);
        profileName.setHint("اسم پروفایل");
        profileName.setTextColor(Color.WHITE);
        profileName.setHintTextColor(MUTED);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.BLACK);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), Color.parseColor("#1E352A"));
        profileName.setBackground(bg);
        profileName.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        lp.bottomMargin = dp(10);
        profileName.setLayoutParams(lp);
        c.addView(profileName);
        Button save = button("ذخیره پروفایل فعلی", true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveProfile(); }
        });
        c.addView(save);
        tabProfiles.addView(card(c));
        profileList = section();
        tabProfiles.addView(profileList);
        refreshProfiles();
    }

    private static final String[] PROFILE_KEYS = {
            "cps", "jitter", "count", "hold", "points", "mode", "swipeDur", "offset",
            "delaySec", "autoStopMin", "macroRepeat",
            "pos0x", "pos0y", "pos1x", "pos1y", "pos2x", "pos2y", "pos3x", "pos3y", "pos4x", "pos4y"
    };

    private void saveProfile() {
        String name = profileName.getText().toString().trim()
                .replace("\t", " ").replace("\n", " ");
        if (name.isEmpty()) {
            Toast.makeText(this, "یه اسم برای پروفایل بنویس", Toast.LENGTH_SHORT).show();
            return;
        }
        SharedPreferences p = Prefs.get(this);
        StringBuilder data = new StringBuilder();
        for (String k : PROFILE_KEYS)
            data.append(k).append("=").append(p.getInt(k, 0)).append(";");
        data.append("macro=").append(Prefs.macro(this));
        String all = p.getString("profiles", "");
        StringBuilder out = new StringBuilder();
        if (!all.isEmpty()) {
            for (String line : all.split("\n")) {
                if (!line.startsWith(name + "\t")) out.append(line).append("\n");
            }
        }
        out.append(name).append("\t").append(data);
        p.edit().putString("profiles", out.toString()).apply();
        Toast.makeText(this, "پروفایل «" + name + "» ذخیره شد", Toast.LENGTH_SHORT).show();
        refreshProfiles();
    }

    private void refreshProfiles() {
        if (profileList == null) return;
        profileList.removeAllViews();
        String all = Prefs.get(this).getString("profiles", "");
        if (all.trim().isEmpty()) {
            profileList.addView(text("هنوز پروفایلی ذخیره نکردی.", 14, MUTED, false));
            return;
        }
        for (final String line : all.split("\n")) {
            if (line.trim().isEmpty()) continue;
            final String name = line.split("\t")[0];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            Button load = button(name, false);
            load.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { loadProfile(line); }
            });
            Button del = button("حذف", false);
            del.setTextColor(RED);
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String cur = Prefs.get(MainActivity.this).getString("profiles", "");
                    StringBuilder out = new StringBuilder();
                    for (String l : cur.split("\n"))
                        if (!l.equals(line) && !l.trim().isEmpty()) out.append(l).append("\n");
                    Prefs.get(MainActivity.this).edit()
                            .putString("profiles", out.toString().trim()).apply();
                    refreshProfiles();
                }
            });
            row.addView(load, new LinearLayout.LayoutParams(0, dp(54), 3));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, dp(54), 1);
            dlp.setMarginStart(dp(8));
            row.addView(del, dlp);
            profileList.addView(row);
        }
    }

    private void loadProfile(String line) {
        String[] parts = line.split("\t", 2);
        if (parts.length < 2) return;
        SharedPreferences.Editor ed = Prefs.get(this).edit();
        for (String kv : parts[1].split(";")) {
            int i = kv.indexOf('=');
            if (i < 0) continue;
            String k = kv.substring(0, i), val = kv.substring(i + 1);
            if (k.equals("macro")) ed.putString("macro", val);
            else {
                try { ed.putInt(k, Integer.parseInt(val)); } catch (Exception ignored) {}
            }
        }
        ed.apply();
        if (ClickService.instance != null && ClickService.instance.isOverlayShown())
            ClickService.instance.showOverlay();
        refreshModes();
        refreshMacro();
        updateCpsText();
        refresh();
        Toast.makeText(this, "پروفایل «" + parts[0] + "» لود شد", Toast.LENGTH_SHORT).show();
    }

    // ---------- Common ----------
    @Override protected void onResume() { super.onResume(); refresh(); }

    private void updateCpsText() {
        int cps = Prefs.cps(this);
        cpsText.setText("سرعت: " + cps + " کلیک در ثانیه  (" + Math.round(1000.0 / cps) + " میلی‌ثانیه)");
    }

    private boolean serviceEnabledInSettings() {
        String flat = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (flat == null) return false;
        ComponentName cn = new ComponentName(this, ClickService.class);
        return flat.contains(cn.flattenToString()) || flat.contains(cn.flattenToShortString());
    }

    private void refresh() {
        boolean inSettings = serviceEnabledInSettings();
        boolean bound = ClickService.instance != null;
        boolean overlayPerm = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
        boolean shown = bound && ClickService.instance.isOverlayShown();
        StringBuilder sb = new StringBuilder();
        sb.append(inSettings ? "✓" : "✗").append(" دسترسی کلیکر در تنظیمات\n");
        sb.append(bound ? "✓" : "✗").append(" سرویس کلیکر وصل شده");
        if (inSettings && !bound) sb.append(" (یه بار خاموش و روشنش کن)");
        sb.append("\n");
        sb.append(overlayPerm ? "✓" : "✗").append(" اجازه نمایش روی برنامه‌های دیگه\n");
        sb.append(shown ? "✓" : "✗").append(" نشانگر روی صفحه");
        if (bound && ClickService.instance.clicksDone() > 0)
            sb.append("\nکلیک‌های انجام‌شده: ").append(ClickService.instance.clicksDone());
        String err = Prefs.lastError(this);
        if (!err.isEmpty()) sb.append("\n⚠ ").append(err);
        statusText.setText(sb.toString());
        statusText.setTextColor(bound ? ACCENT : RED);
        overlayBtn.setText(shown ? "۳. پنهان کردن نشانگر" : "۳. نمایش نشانگر روی صفحه");
        startBtn.setText(bound && ClickService.instance.isRunning() ? "توقف" : "شروع");
    }

    private int parse(EditText e, int def) {
        try { return Integer.parseInt(e.getText().toString().trim()); }
        catch (Exception ex) { return def; }
    }

    private EditText smallInput(String val) {
        EditText e = new EditText(this);
        e.setText(val);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setTextColor(Color.WHITE);
        e.setGravity(Gravity.CENTER);
        e.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.BLACK);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), Color.parseColor("#1E352A"));
        e.setBackground(bg);
        e.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                dp(90), LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(dp(10));
        e.setLayoutParams(lp);
        return e;
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.START);
        return t;
    }

    private View card(View inner) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), Color.parseColor("#16211B"));
        c.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        c.addView(inner);
        return c;
    }

    private Button button(String s, boolean primary) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(15);
        b.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(999));
        bg.setColor(primary ? ACCENT : CARD);
        if (!primary) bg.setStroke(dp(1), Color.parseColor("#1E352A"));
        b.setBackground(bg);
        b.setTextColor(primary ? Color.BLACK : Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(54));
        lp.bottomMargin = dp(10);
        b.setLayoutParams(lp);
        return b;
    }

    private View numberRow(String label, final String key, int value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        TextView t = text(label, 14, Color.WHITE, false);
        row.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        final EditText e = smallInput(String.valueOf(value));
        row.addView(e);
        e.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                if (!hasFocus) saveNumber(key, e);
            }
        });
        return row;
    }

    private void saveNumber(String key, EditText e) {
        int val = parse(e, 0);
        if (key.equals("points")) val = Math.max(1, Math.min(5, val));
        if (key.equals("hold")) val = Math.max(1, Math.min(10000, val));
        if (key.equals("jitter")) val = Math.max(0, Math.min(5000, val));
        if (key.equals("offset")) val = Math.max(0, Math.min(200, val));
        if (key.equals("swipeDur")) val = Math.max(50, Math.min(10000, val));
        if (key.equals("delaySec")) val = Math.max(0, Math.min(3600, val));
        if (key.equals("autoStopMin")) val = Math.max(0, Math.min(1440, val));
        if (key.equals("macroRepeat")) val = Math.max(0, val);
        if (key.equals("count")) val = Math.max(0, val);
        e.setText(String.valueOf(val));
        Prefs.get(this).edit().putInt(key, val).apply();
        if (key.equals("points") && ClickService.instance != null
                && ClickService.instance.isOverlayShown()) {
            ClickService.instance.showOverlay();
        }
    }
}
