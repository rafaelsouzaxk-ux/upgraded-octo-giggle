package com.nexus.rebootx;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Outline;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/** NEXUS HOME + SHELL + GAMING HUB + THEMES + SYSTEM + ULTRAPHONE. Interface montada em código (sem libs externas). */
public class MainActivity extends Activity {
    static final int TEXT = 0xFFFFFFFF, DIM = 0xFFA9B8E8, INK = 0xFF04122E;
    static final String[] EMU = {"retroarch", "ppsspp", "dolphin", "drastic", "aethersx2", "nethersx2", "citra", "skyline", "winlator",
            "duckstation", "melonds", "mupen", "redream", "flycast", "lemuroid", "cemu", "vita3k", "mame", "yuzu", "eden", "yaba", "epsxe", "fpse", "pizza"};
    static final String[] TAB_ICON = {"\u2302", "\uD83C\uDFAE", "\u25A6", "\uD83C\uDFA8", "\uD83D\uDCCA", "\u2699"};
    static final String[] TAB_NAME = {"Início", "Jogos", "Apps", "Temas", "Sistema", "Ajustes"};

    static final class AppEntry {
        String pkg, label; Drawable icon; ComponentName cn; boolean autoGame, emu;
    }

    private int[] T;
    private int cBG, cACC, cACT, cPANEL, cEDGE;
    private Prefs prefs;
    private BgView bg;
    private TextView status, heroClock, heroDate, heroInfo;
    private final TextView[] navIcon = new TextView[6], navName = new TextView[6];
    private final LinearLayout[] navBox = new LinearLayout[6];
    private EditText search;
    private HorizontalScrollView chipScroll;
    private LinearLayout chipRow, homeCol, favRow, recRow;
    private TextView favLabel, recLabel;
    private View favScroll, recScroll;
    private GridView grid;
    private ScrollView homeScroll, themesScroll, sysScroll, cfgScroll;
    private LinearLayout listPage;
    private TextView cardBat, cardRam, cardFps, monitorText;
    private Spark sparkRam, sparkFps;
    private final List<AppEntry> all = new ArrayList<>(), shown = new ArrayList<>();
    private BaseAdapter adapter;
    private int tab = 0, gfilter = 0;
    private boolean lastLite;
    private final Handler h = new Handler(Looper.getMainLooper());
    private float dens;
    private BroadcastReceiver pkgReceiver;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            Context c = MainActivity.this;
            int b = SystemMonitor.batteryPct(c);
            status.setText((b >= 0 ? b + "%" : "--%") + "   " + SystemMonitor.net(c).toUpperCase(Locale.getDefault()));
            if (heroClock != null) {
                heroClock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
                heroDate.setText(new SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(new Date()));
            }
            // modo leve automático: bateria quente ou muito baixa -> NEXUS gasta menos (só o próprio app)
            float temp = SystemMonitor.batteryTempC(c);
            boolean lite = temp >= 41f || (b >= 0 && b <= 15 && !SystemMonitor.charging(c));
            if (lite != lastLite) {
                lastLite = lite;
                bg.setLite(lite);
                BgView.EVENTS.add(0, new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date())
                        + (lite ? " modo leve automático ligado (bateria quente ou baixa)" : " modo leve automático desligado"));
                while (BgView.EVENTS.size() > 6) BgView.EVENTS.remove(BgView.EVENTS.size() - 1);
            }
            if (heroInfo != null) heroInfo.setText(lite ? "MODO LEVE AUTOMÁTICO" : (prefs.devProfile() >= 0 ? "DEVBOOST: " + Prefs.DEV[prefs.devProfile()] : Prefs.PROFILES[prefs.profile()]));
            SystemMonitor.sample(c, bg);
            if (tab == 4) updateSys();
            h.postDelayed(this, 1000);
        }
    };

    int dp(int v) { return (int) (v * dens + 0.5f); }

    TextView tv(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    GradientDrawable box(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(radiusDp)); g.setStroke(dp(1), stroke);
        return g;
    }

    GradientDrawable grad(int c1, int c2, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        g.setCornerRadius(dp(radiusDp)); g.setStroke(dp(1), stroke);
        return g;
    }

    void rounded(View v, final int radiusDp) {
        v.setClipToOutline(true);
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) { o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(radiusDp)); }
        });
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dens = getResources().getDisplayMetrics().density;
        prefs = new Prefs(this);
        T = Prefs.THEME[prefs.theme()];
        cBG = T[0]; cACC = T[1]; cACT = T[2]; cPANEL = T[3]; cEDGE = T[4];
        getWindow().setStatusBarColor(cBG);
        getWindow().setNavigationBarColor(cBG);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(cBG);
        bg = new BgView(this, prefs);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(6), dp(12), dp(6));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv("NEXUS REBOOT X", 11, cACT, true);
        status = tv("--%", 11, TEXT, true);
        status.setGravity(Gravity.END);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        col.addView(top);

        FrameLayout area = new FrameLayout(this);
        col.addView(area, new LinearLayout.LayoutParams(-1, 0, 1));

        // INÍCIO
        homeScroll = new ScrollView(this);
        homeScroll.setVerticalScrollBarEnabled(false);
        homeCol = new LinearLayout(this);
        homeCol.setOrientation(LinearLayout.VERTICAL);
        homeScroll.addView(homeCol);
        area.addView(homeScroll, new FrameLayout.LayoutParams(-1, -1));

        // JOGOS / APPS
        listPage = new LinearLayout(this);
        listPage.setOrientation(LinearLayout.VERTICAL);
        search = new EditText(this);
        search.setHint("buscar...");
        search.setHintTextColor(DIM); search.setTextColor(TEXT); search.setSingleLine(true); search.setTextSize(14);
        search.setBackground(box(cPANEL, cEDGE, 12));
        search.setPadding(dp(12), dp(8), dp(12), dp(8));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) { refreshList(); }
            public void afterTextChanged(Editable e) {}
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(4);
        listPage.addView(search, sp);
        chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipRow = new LinearLayout(this);
        chipRow.setPadding(0, dp(6), 0, dp(4));
        chipScroll.addView(chipRow);
        listPage.addView(chipScroll);
        grid = new GridView(this);
        grid.setVerticalSpacing(dp(10));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(box(0x2218E0FF, cACT, 14));
        grid.setDrawSelectorOnTop(true);
        grid.setVerticalScrollBarEnabled(false);
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup parent) { return cell(shown.get(i)); }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, i, id) -> launch(shown.get(i)));
        grid.setOnItemLongClickListener((p, v, i, id) -> { options(shown.get(i)); return true; });
        listPage.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        area.addView(listPage, new FrameLayout.LayoutParams(-1, -1));

        themesScroll = new ScrollView(this); area.addView(themesScroll, new FrameLayout.LayoutParams(-1, -1));
        sysScroll = new ScrollView(this); area.addView(sysScroll, new FrameLayout.LayoutParams(-1, -1));
        cfgScroll = new ScrollView(this); area.addView(cfgScroll, new FrameLayout.LayoutParams(-1, -1));

        // barra de navegação inferior
        LinearLayout nav = new LinearLayout(this);
        nav.setBackground(grad(cPANEL, cBG, cEDGE, 18));
        nav.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            LinearLayout it = new LinearLayout(this);
            it.setOrientation(LinearLayout.VERTICAL);
            it.setGravity(Gravity.CENTER);
            it.setPadding(0, dp(5), 0, dp(5));
            it.setFocusable(true);
            it.setOnClickListener(v -> setTab(idx));
            navIcon[i] = tv(TAB_ICON[i], 18, TEXT, false);
            navName[i] = tv(TAB_NAME[i], 9, DIM, true);
            navIcon[i].setGravity(Gravity.CENTER); navName[i].setGravity(Gravity.CENTER);
            it.addView(navIcon[i]); it.addView(navName[i]);
            navBox[i] = it;
            nav.addView(it, new LinearLayout.LayoutParams(0, -2, 1));
        }
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(6);
        col.addView(nav, np);

        setContentView(root);
        buildHome();
        applyColumns();
        setTab(0);
        loadApps();
    }

    // ---------------- INÍCIO ----------------
    private boolean land() { return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE; }

    private void buildHome() {
        homeCol.removeAllViews();
        int hh = land() ? 150 : 214;
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(grad(T[5], T[6], cACC, 22));
        rounded(hero, 22);

        ImageView ch = new ImageView(this);
        ch.setImageResource(R.drawable.char3d);
        ch.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ch.setContentDescription("Personagem NEXUS");
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(dp(land() ? 70 : 104), dp(hh - 20), Gravity.END | Gravity.CENTER_VERTICAL);
        cp.rightMargin = dp(10);
        rounded(ch, 16);
        hero.addView(ch, cp);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(dp(14), dp(10), dp(120), dp(8));
        TextView l1 = tv("NEXUS", land() ? 20 : 26, TEXT, true); l1.setTypeface(Typeface.DEFAULT, Typeface.BOLD_ITALIC);
        TextView l2 = tv("REBOOT X", land() ? 16 : 20, cACT, true); l2.setTypeface(Typeface.DEFAULT, Typeface.BOLD_ITALIC);
        TextView l3 = tv("ANDROID POCKET MINI", 9, TEXT, true);
        heroClock = tv("--:--", land() ? 22 : 34, TEXT, true);
        heroDate = tv("", 12, 0xFFD6F3FF, false);
        heroInfo = tv("", 9, cACT, true);
        left.addView(l1); left.addView(l2); left.addView(l3);
        left.addView(heroClock); left.addView(heroDate); left.addView(heroInfo);
        TextView go = tv("EXPLORAR  \u25B6", 12, INK, true);
        go.setGravity(Gravity.CENTER);
        go.setPadding(dp(14), dp(7), dp(14), dp(7));
        go.setBackground(box(cACT, cACT, 14));
        go.setOnClickListener(v -> setTab(2));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-2, -2);
        gp.topMargin = dp(6);
        left.addView(go, gp);
        hero.addView(left, new FrameLayout.LayoutParams(-1, -1));
        homeCol.addView(hero, new LinearLayout.LayoutParams(-1, dp(hh)));

        // painel rápido: atalhos para as telas oficiais do Android (o app não muda Wi-Fi/Bluetooth sozinho)
        homeCol.addView(label("PAINEL RÁPIDO"));
        HorizontalScrollView qs = new HorizontalScrollView(this);
        qs.setHorizontalScrollBarEnabled(false);
        LinearLayout qr = new LinearLayout(this);
        qr.setPadding(0, dp(4), 0, dp(4));
        qr.addView(quick("\uD83D\uDCF6", "Wi-Fi", v -> openSettings(Settings.ACTION_WIFI_SETTINGS)));
        qr.addView(quick("\uD83D\uDD35", "Bluetooth", v -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)));
        qr.addView(quick("\u2600", "Brilho", v -> openSettings(Settings.ACTION_DISPLAY_SETTINGS)));
        qr.addView(quick("\uD83D\uDD0A", "Som", v -> openSettings(Settings.ACTION_SOUND_SETTINGS)));
        qr.addView(quick("\uD83C\uDFAE", prefs.devProfile() == 1 ? "Jogo: ON" : "Modo Jogo", v -> {
            if (prefs.devProfile() == 1) { prefs.restoreDev(); Toast.makeText(this, "Modo Jogo desligado, visual anterior restaurado", Toast.LENGTH_SHORT).show(); }
            else { prefs.applyDev(1); Toast.makeText(this, Prefs.DEV_INFO[1], Toast.LENGTH_LONG).show(); }
            bg.refresh(); keepScreen(); buildHome(); refreshList();
        }));
        qr.addView(quick("\u2699", "Config.", v -> setTab(5)));
        qs.addView(qr);
        homeCol.addView(qs);

        favLabel = label("FAVORITOS"); recLabel = label("RECENTES");
        favRow = new LinearLayout(this); recRow = new LinearLayout(this);
        favScroll = scrollRow(favRow); recScroll = scrollRow(recRow);
        homeCol.addView(favLabel); homeCol.addView(favScroll);
        homeCol.addView(recLabel); homeCol.addView(recScroll);
        refreshList();
    }

    private TextView label(String s) {
        TextView t = tv(s, 10, cACC, true);
        t.setPadding(dp(2), dp(10), 0, dp(2));
        return t;
    }

    private View quick(String icon, String name, View.OnClickListener l) {
        LinearLayout q = new LinearLayout(this);
        q.setOrientation(LinearLayout.VERTICAL);
        q.setGravity(Gravity.CENTER);
        q.setBackground(box(cPANEL, cEDGE, 14));
        q.setFocusable(true);
        q.setOnClickListener(l);
        TextView i = tv(icon, 22, TEXT, false); i.setGravity(Gravity.CENTER);
        TextView n = tv(name, 10, TEXT, true); n.setGravity(Gravity.CENTER);
        q.addView(i); q.addView(n);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(74), dp(66));
        lp.rightMargin = dp(8);
        q.setLayoutParams(lp);
        return q;
    }

    private void openSettings(String action) {
        try { startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            catch (Exception e2) { Toast.makeText(this, "Não foi possível abrir os ajustes", Toast.LENGTH_SHORT).show(); }
        }
    }

    private View scrollRow(LinearLayout row) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        row.setPadding(0, dp(4), 0, dp(6));
        hs.addView(row);
        return hs;
    }

    private void applyColumns() { grid.setNumColumns(prefs.cols() + (land() ? 2 : 0)); }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        applyColumns();
        buildHome();
        adapter.notifyDataSetChanged();
    }

    private int iconPx() {
        int w = getResources().getDisplayMetrics().widthPixels;
        int cols = prefs.cols() + (land() ? 2 : 0);
        return Math.min(dp(72), (int) (w / (float) cols * 0.55f));
    }

    private View cell(AppEntry e) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(dp(2), dp(6), dp(2), dp(4));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(e.icon);
        iv.setPadding(dp(6), dp(6), dp(6), dp(6));
        boolean fav = prefs.in("favs", e.pkg);
        iv.setBackground(prefs.gamer() ? grad(cPANEL, T[5] & 0x99FFFFFF, fav ? cACT : cEDGE, 16) : box(0x00000000, 0x00000000, 14));
        int s = iconPx();
        l.addView(iv, new LinearLayout.LayoutParams(s, s));
        TextView t = tv(e.label, 10, TEXT, false);
        t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER);
        l.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return l;
    }

    private View rowCell(final AppEntry e) {
        View v = cell(e);
        v.setFocusable(true);
        v.setOnClickListener(x -> launch(e));
        v.setOnLongClickListener(x -> { options(e); return true; });
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(76), -2));
        return v;
    }

    private void launch(AppEntry e) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(e.cn);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
            prefs.pushRecent(e.pkg);
        } catch (Exception ex) {
            Toast.makeText(this, "Não foi possível abrir " + e.label, Toast.LENGTH_SHORT).show();
            loadApps();
        }
    }

    private boolean isGame(AppEntry e) {
        if (prefs.in("gyes", e.pkg)) return true;
        if (prefs.in("gno", e.pkg)) return false;
        return e.autoGame;
    }

    private void options(final AppEntry e) {
        final boolean fav = prefs.in("favs", e.pkg), game = isGame(e);
        String[] items = {fav ? "Remover dos favoritos" : "Adicionar aos favoritos",
                game ? "Tirar de JOGOS" : "Marcar como jogo", "Ocultar da lista", "Info do app (desinstalar aqui)"};
        new AlertDialog.Builder(this).setTitle(e.label).setItems(items, (d, w) -> {
            if (w == 0) prefs.toggle("favs", e.pkg);
            else if (w == 1) {
                if (game) { prefs.toggle("gno", e.pkg); if (prefs.in("gyes", e.pkg)) prefs.toggle("gyes", e.pkg); }
                else { prefs.toggle("gyes", e.pkg); if (prefs.in("gno", e.pkg)) prefs.toggle("gno", e.pkg); }
            } else if (w == 2) prefs.toggle("hidden", e.pkg);
            else { try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + e.pkg))); } catch (Exception ex) { } }
            refreshList();
        }).show();
    }

    @SuppressWarnings("deprecation")
    private void loadApps() {
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            final List<AppEntry> list = new ArrayList<>();
            HashSet<String> seen = new HashSet<>();
            for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
                AppEntry e = new AppEntry();
                e.pkg = pkg; e.label = String.valueOf(ri.loadLabel(pm)); e.icon = ri.loadIcon(pm);
                e.cn = new ComponentName(pkg, ri.activityInfo.name);
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                e.autoGame = (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0 || (Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME);
                String low = (pkg + " " + e.label).toLowerCase(Locale.ROOT);
                for (String k : EMU) if (low.contains(k)) { e.emu = true; break; }
                list.add(e);
            }
            Collections.sort(list, new Comparator<AppEntry>() {
                public int compare(AppEntry a, AppEntry b) { return a.label.compareToIgnoreCase(b.label); }
            });
            h.post(() -> { all.clear(); all.addAll(list); refreshList(); });
        }).start();
    }

    private AppEntry find(String pkg) { for (AppEntry e : all) if (e.pkg.equals(pkg)) return e; return null; }

    private void buildChips() {
        chipRow.removeAllViews();
        String[] names = {"Todos", "Favoritos", "Recentes", "Emuladores"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            boolean on = gfilter == i;
            TextView t = tv(names[i], 12, on ? INK : TEXT, true);
            t.setPadding(dp(14), dp(7), dp(14), dp(7));
            t.setBackground(box(on ? cACT : cPANEL, on ? cACT : cEDGE, 16));
            t.setOnClickListener(v -> { gfilter = idx; buildChips(); refreshList(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(8);
            chipRow.addView(t, lp);
        }
    }

    private void refreshList() {
        if (search == null) return;
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        List<String> rec = prefs.recents();
        shown.clear();
        for (AppEntry e : all) {
            if (prefs.in("hidden", e.pkg)) continue;
            if (tab == 1) {
                if (!(isGame(e) || e.emu)) continue;
                if (gfilter == 1 && !prefs.in("favs", e.pkg)) continue;
                if (gfilter == 2 && !rec.contains(e.pkg)) continue;
                if (gfilter == 3 && !e.emu) continue;
            }
            if (!q.isEmpty() && !e.label.toLowerCase(Locale.getDefault()).contains(q)) continue;
            shown.add(e);
        }
        adapter.notifyDataSetChanged();
        if (favRow == null) return;
        favRow.removeAllViews(); recRow.removeAllViews();
        for (AppEntry e : all) if (prefs.in("favs", e.pkg) && !prefs.in("hidden", e.pkg)) favRow.addView(rowCell(e));
        for (String p : rec) { AppEntry e = find(p); if (e != null) recRow.addView(rowCell(e)); }
        int fv = favRow.getChildCount() > 0 ? View.VISIBLE : View.GONE, rv = recRow.getChildCount() > 0 ? View.VISIBLE : View.GONE;
        favLabel.setVisibility(fv); favScroll.setVisibility(fv); recLabel.setVisibility(rv); recScroll.setVisibility(rv);
    }

    private void setTab(int i) {
        tab = i;
        for (int k = 0; k < 6; k++) {
            boolean on = k == i;
            navName[k].setTextColor(on ? cACT : DIM);
            navBox[k].setBackground(on ? box(0x3318E0FF, cACT, 14) : null);
        }
        boolean list = i == 1 || i == 2;
        homeScroll.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        listPage.setVisibility(list ? View.VISIBLE : View.GONE);
        chipScroll.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
        themesScroll.setVisibility(i == 3 ? View.VISIBLE : View.GONE);
        sysScroll.setVisibility(i == 4 ? View.VISIBLE : View.GONE);
        cfgScroll.setVisibility(i == 5 ? View.VISIBLE : View.GONE);
        if (i == 1) buildChips();
        if (list || i == 0) refreshList();
        if (i == 3) buildThemes();
        if (i == 4) { buildSys(); updateSys(); }
        if (i == 5) buildCfg();
    }

    // ---------------- helpers de UI ----------------
    interface SeekChange { void change(int v); }

    private TextView btn(String s, View.OnClickListener l) {
        TextView t = tv(s, 13, cACC, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(12), dp(10), dp(12));
        t.setBackground(box(0x55000000 | (cPANEL & 0xFFFFFF), cACC, 12));
        t.setOnClickListener(l);
        t.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView actionBtn(String s, boolean on, View.OnClickListener l) {
        TextView t = btn(s, l);
        t.setTextColor(on ? INK : cACC);
        t.setBackground(box(on ? cACT : (0x55000000 | (cPANEL & 0xFFFFFF)), on ? cACT : cACC, 12));
        return t;
    }

    private void seek(LinearLayout p, final String label, int max, int min, int value, final SeekChange cb) {
        final TextView t = tv(label + ": " + value, 12, TEXT, false);
        t.setPadding(0, dp(10), 0, 0);
        p.addView(t);
        SeekBar s = new SeekBar(this);
        s.setMax(max - min); s.setProgress(value - min);
        s.getProgressDrawable().setColorFilter(cEDGE, PorterDuff.Mode.SRC_IN);
        s.getThumb().setColorFilter(cACT, PorterDuff.Mode.SRC_IN);
        final int mn = min;
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int pr, boolean user) {
                t.setText(label + ": " + (pr + mn));
                if (user) cb.change(pr + mn);
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {}
        });
        p.addView(s);
    }

    private LinearLayout panel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(12), dp(8), dp(12), dp(24));
        p.setBackground(box(cPANEL, cEDGE, 16));
        return p;
    }

    private TextView head(String s) {
        TextView t = tv(s, 11, cACT, true);
        t.setPadding(0, dp(14), 0, 0);
        return t;
    }

    // ---------------- TEMAS ----------------
    private void buildThemes() {
        LinearLayout p = panel();
        p.addView(head("TEMA DE COR (reinicia a tela)"));
        for (int i = 0; i < Prefs.THEMES.length; i++) {
            final int idx = i;
            p.addView(actionBtn(Prefs.THEMES[i], prefs.theme() == i, v -> { prefs.setTheme(idx); recreate(); }));
        }
        p.addView(head("CENÁRIO DE FUNDO"));
        for (int i = 0; i < Prefs.SCENES.length; i++) {
            final int idx = i;
            p.addView(actionBtn(Prefs.SCENES[i], prefs.scene() == i, v -> { prefs.setScene(idx); bg.refresh(); buildThemes(); }));
        }
        p.addView(head("PERFIL GRÁFICO (efeitos do próprio NEXUS)"));
        final TextView[] prof = new TextView[1];
        prof[0] = btn("PERFIL: " + Prefs.PROFILES[prefs.profile()] + "  (tocar para trocar)", v ->
                new AlertDialog.Builder(this).setTitle("Perfil gráfico").setItems(Prefs.PROFILES, (d, w) -> {
                    prefs.setProfile(w); bg.refresh(); buildThemes();
                }).show());
        p.addView(prof[0]);
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            seek(p, Prefs.PARAM_NAMES[i], 100, 0, prefs.param(i), v -> {
                prefs.setParamFromUser(idx, v); bg.refresh();
                prof[0].setText("PERFIL: " + Prefs.PROFILES[prefs.profile()] + "  (tocar para trocar)");
            });
        }
        p.addView(actionBtn("MOVIMENTO REDUZIDO: " + (prefs.reduceMotion() ? "LIGADO" : "DESLIGADO"), prefs.reduceMotion(), v -> {
            prefs.setReduceMotion(!prefs.reduceMotion()); bg.refresh(); buildThemes();
        }));
        p.addView(actionBtn("INTERFACE: " + (prefs.gamer() ? "GAMER (efeitos ligados)" : "SIMPLES (sem efeitos)"), prefs.gamer(), v -> {
            prefs.setGamer(!prefs.gamer()); bg.refresh(); adapter.notifyDataSetChanged(); buildThemes();
        }));
        p.addView(head("GRADE"));
        seek(p, "Colunas (vertical)", 6, 3, prefs.cols(), v -> { prefs.setCols(v); applyColumns(); adapter.notifyDataSetChanged(); });

        p.addView(head("PERFIL DE TEMA"));
        p.addView(btn("EXPORTAR PARA A ÁREA DE TRANSFERÊNCIA", v -> {
            ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("nexus-profile", prefs.exportJson()));
            Toast.makeText(this, "Perfil copiado", Toast.LENGTH_SHORT).show();
        }));
        p.addView(btn("IMPORTAR DA ÁREA DE TRANSFERÊNCIA", v -> {
            boolean ok = false;
            try {
                ClipData cd = ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).getPrimaryClip();
                if (cd != null && cd.getItemCount() > 0) ok = prefs.importJson(String.valueOf(cd.getItemAt(0).coerceToText(this)));
            } catch (Exception e) { ok = false; }
            Toast.makeText(this, ok ? "Perfil aplicado" : "Perfil inválido: nada foi alterado", Toast.LENGTH_SHORT).show();
            if (ok) recreate();
        }));
        p.addView(btn("RESTAURAR VISUAL PADRÃO", v -> { prefs.resetVisual(); recreate(); }));
        p.addView(btn("MOSTRAR APPS OCULTOS", v -> { prefs.clear("hidden"); refreshList(); Toast.makeText(this, "Apps ocultos voltaram à lista", Toast.LENGTH_SHORT).show(); }));
        themesScroll.removeAllViews();
        themesScroll.addView(p);
    }

    // ---------------- SISTEMA (monitor + DEVBOOST) ----------------
    private TextView statCard(LinearLayout row, String label) {
        TextView t = tv("--\n" + label, 12, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(4), dp(10), dp(4), dp(10));
        t.setBackground(grad(cPANEL, T[5] & 0xAAFFFFFF, cACT, 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.rightMargin = dp(6);
        row.addView(t, lp);
        return t;
    }

    private void buildSys() {
        LinearLayout p = panel();
        p.addView(head("NEXUS SYSTEM MONITOR (leituras reais)"));
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(6), 0, dp(6));
        cardBat = statCard(row, "Bateria"); cardRam = statCard(row, "RAM livre"); cardFps = statCard(row, "FPS do NEXUS");
        p.addView(row);
        p.addView(tv("RAM livre do sistema (%), últimos 60 s", 10, DIM, false));
        sparkRam = new Spark(this, cACC, 0x33FFFFFF);
        p.addView(sparkRam, new LinearLayout.LayoutParams(-1, dp(60)));
        p.addView(tv("FPS do renderizador do NEXUS, últimos 60 s", 10, DIM, false));
        sparkFps = new Spark(this, cACT, 0x33FFFFFF);
        p.addView(sparkFps, new LinearLayout.LayoutParams(-1, dp(60)));

        p.addView(head("DEVBOOST: perfis de uso"));
        p.addView(tv("Mudam só o que o NEXUS controla (efeitos, movimento, tela ligada dentro do NEXUS). Não fazem overclock nem liberam RAM de outros apps.", 10, DIM, false));
        for (int i = 0; i < Prefs.DEV.length; i++) {
            final int idx = i;
            p.addView(actionBtn(Prefs.DEV[i], prefs.devProfile() == i, v -> {
                prefs.applyDev(idx); bg.refresh(); keepScreen(); buildHome(); refreshList(); buildSys(); updateSys();
                Toast.makeText(this, Prefs.DEV_INFO[idx], Toast.LENGTH_LONG).show();
            }));
        }
        if (prefs.hasDevPrev()) p.addView(btn("RESTAURAR VISUAL ANTERIOR AO DEVBOOST", v -> {
            boolean ok = prefs.restoreDev(); bg.refresh(); keepScreen(); buildHome(); refreshList(); buildSys(); updateSys();
            Toast.makeText(this, ok ? "Visual anterior restaurado" : "Não foi possível restaurar", Toast.LENGTH_SHORT).show();
        }));
        p.addView(head("RELATÓRIO"));
        monitorText = tv("", 12, TEXT, false);
        p.addView(monitorText);
        p.addView(btn("COPIAR RELATÓRIO", v -> {
            ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("nexus-report", monitorText.getText()));
            Toast.makeText(this, "Relatório copiado", Toast.LENGTH_SHORT).show();
        }));
        sysScroll.removeAllViews();
        sysScroll.addView(p);
    }

    private void updateSys() {
        if (cardBat == null) return;
        int b = SystemMonitor.batteryPct(this);
        long ram = SystemMonitor.ramFreeMb(this);
        cardBat.setText((b >= 0 ? b + "%" : "indisp.") + "\nBateria");
        cardRam.setText((ram >= 0 ? ram + " MB" : "indisp.") + "\nRAM livre");
        cardFps.setText((bg.fps() > 0 && prefs.gamer() ? String.format(Locale.US, "%.0f", bg.fps()) : "--") + "\nFPS do NEXUS");
        sparkRam.set(SystemMonitor.HIST_RAM, 0, 100);
        sparkFps.set(SystemMonitor.HIST_FPS, 0, 70);
        monitorText.setText(SystemMonitor.report(this, bg, prefs));
    }

    // ---------------- AJUSTES (launcher, filtro, ULTRAPHONE, sobre) ----------------
    private void buildCfg() {
        LinearLayout p = panel();
        p.addView(head("LAUNCHER PADRÃO"));
        String home = "indisponível";
        try {
            ResolveInfo r = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
            if (r != null) home = r.activityInfo.packageName.equals(getPackageName()) ? "NEXUS REBOOT X (este app)" : r.activityInfo.packageName;
        } catch (Exception e) { }
        TextView ht = tv("Agora: " + home + "\nPara voltar à interface normal, abra a seleção e escolha o launcher original.", 11, DIM, false);
        p.addView(ht);
        p.addView(btn("TROCAR LAUNCHER PADRÃO", v -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
            catch (Exception e) { openSettings(Settings.ACTION_SETTINGS); }
        }));

        p.addView(head("NEXUS FILTRO DE TELA (vale para todos os apps)"));
        p.addView(tv("Serviço: " + (FilterService.running ? "LIGADO" : "desligado") + ". Desenha uma película de cor sobre a tela (noturno, cinema, escurecer). "
                + "NÃO é shader, não muda saturação nem lê o conteúdo dos apps. Para ligar: Acessibilidade > NEXUS Filtro de tela. "
                + "No Android 13+, se estiver bloqueado: Info do app NEXUS > menu ⋮ > Permitir configurações restritas.", 11, DIM, false));
        p.addView(btn("ABRIR AJUSTES DE ACESSIBILIDADE", v -> openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        for (int i = 0; i < Prefs.FILTERS.length; i++) {
            final int idx = i;
            p.addView(actionBtn(Prefs.FILTERS[i], prefs.filterMode() == i, v -> {
                prefs.setFilterMode(idx); buildCfg();
                if (idx != 0 && !FilterService.running) Toast.makeText(this, "Ligue o serviço em Acessibilidade para o filtro aparecer", Toast.LENGTH_LONG).show();
            }));
        }
        seek(p, "Intensidade do filtro (%)", 60, 5, prefs.filterStrength(), v -> prefs.setFilterStrength(v));

        p.addView(head("ULTRAPHONE: atalhos oficiais do Android"));
        p.addView(btn("Tela e brilho", v -> openSettings(Settings.ACTION_DISPLAY_SETTINGS)));
        p.addView(btn("Som", v -> openSettings(Settings.ACTION_SOUND_SETTINGS)));
        p.addView(btn("Wi-Fi", v -> openSettings(Settings.ACTION_WIFI_SETTINGS)));
        p.addView(btn("Bateria / economia", v -> openSettings(Build.VERSION.SDK_INT >= 22 ? Settings.ACTION_BATTERY_SAVER_SETTINGS : Settings.ACTION_SETTINGS)));
        p.addView(btn("Armazenamento", v -> openSettings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)));
        p.addView(btn("Apps instalados", v -> openSettings(Settings.ACTION_APPLICATION_SETTINGS)));
        p.addView(btn("Opções do desenvolvedor", v -> openSettings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)));

        p.addView(head("SOBRE / STATUS HONESTO"));
        p.addView(tv("REAL: launcher, jogos/emuladores detectados, favoritos, recentes, 3 temas, 4 cenários, perfis gráficos, DEVBOOST (só no NEXUS), "
                + "monitor com histórico, filtro de cor de tela (serviço de acessibilidade), atalhos oficiais, modo leve automático (bateria ≥41 °C ou ≤15%).\n"
                + "NÃO FAZ (limite do Android sem root): shaders de Minecraft em outros apps, saturação global, overclock, liberar RAM de outros apps, "
                + "impedir aquecimento ou travamento do aparelho, mudar Wi-Fi/Bluetooth sozinho.\n"
                + "AINDA NÃO FEITO: papel de parede animado do sistema, widgets, sons, OTA.\n"
                + "Versão de teste: não compilada nem testada em aparelho pelo autor deste código.", 11, DIM, false));
        cfgScroll.removeAllViews();
        cfgScroll.addView(p);
    }

    // ---------------- ciclo de vida ----------------
    private void keepScreen() {
        if (prefs.keepOn()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override protected void onStart() {
        super.onStart();
        pkgReceiver = new BroadcastReceiver() { public void onReceive(Context c, Intent i) { loadApps(); } };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);
    }
    @Override protected void onStop() {
        super.onStop();
        try { unregisterReceiver(pkgReceiver); } catch (Exception e) { }
    }
    @Override protected void onResume() {
        super.onResume(); keepScreen(); h.post(tick); bg.refresh();
        if (tab == 5) buildCfg();
        refreshList();
    }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(tick); }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (Intent.ACTION_MAIN.equals(i.getAction())) { search.setText(""); setTab(0); homeScroll.scrollTo(0, 0); }
    }
    @Override public void onBackPressed() { if (tab != 0) setTab(0); } // launcher não fecha com Voltar

    /** Controle físico: L1/R1 trocam de aba, B volta ao início. D-pad usa o foco padrão do Android. */
    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_BUTTON_L1) { setTab((tab + 5) % 6); return true; }
        if (code == KeyEvent.KEYCODE_BUTTON_R1) { setTab((tab + 1) % 6); return true; }
        if (code == KeyEvent.KEYCODE_BUTTON_B && tab != 0) { setTab(0); return true; }
        return super.onKeyDown(code, e);
    }
}
