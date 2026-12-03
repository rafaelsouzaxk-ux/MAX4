package com.nexus.rebootx;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.BroadcastReceiver;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Color;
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
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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
import java.util.List;
import java.util.Locale;

/** NEXUS HOME + SHELL + GAMING HUB + SETTINGS. Interface montada em código (sem libs externas). */
public class MainActivity extends Activity {
    static final int BG = 0xFF04172B, CYAN = 0xFF00E5FF, PURPLE = 0xFF2457FF, PINK = 0xFF7CFF00, TEXT = 0xFFF5FDFF, DIM = 0xFF86B8D8, PANEL = 0xD90A2C49;

    static final class AppEntry {
        String pkg, label; Drawable icon; ComponentName cn; boolean autoGame;
    }

    private Prefs prefs;
    private BgView bg;
    private TextView clock, status, profBtn;
    private final TextView[] tabs = new TextView[4];
    private EditText search;
    private GridView grid;
    private LinearLayout favBox, favRow, recRow;
    private ScrollView monitorScroll, settingsScroll;
    private TextView monitorText;
    private final List<AppEntry> all = new ArrayList<>(), shown = new ArrayList<>();
    private BaseAdapter adapter;
    private int tab = 0;
    private final Handler h = new Handler(Looper.getMainLooper());
    private float dens;
    private BroadcastReceiver pkgReceiver;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
            int b = SystemMonitor.batteryPct(MainActivity.this);
            status.setText((b >= 0 ? b + "%" : "--%") + "  " + SystemMonitor.net(MainActivity.this).toUpperCase(Locale.getDefault()));
            if (tab == 2) monitorText.setText(SystemMonitor.report(MainActivity.this, bg, prefs));
            h.postDelayed(this, 1000);
        }
    };

    int dp(int v) { return (int) (v * dens + 0.5f); }

    TextView tv(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    GradientDrawable box(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(radiusDp)); g.setStroke(dp(1), stroke);
        return g;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dens = getResources().getDisplayMetrics().density;
        prefs = new Prefs(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        bg = new BgView(this, prefs);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(8), dp(14), dp(8));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        clock = tv("--:--", 26, CYAN, true);
        TextView title = tv("NEXUS REBOOT X", 12, 0xFF7CFF00, true);
        title.setGravity(Gravity.CENTER);
        status = tv("--%", 12, TEXT, true);
        status.setGravity(Gravity.END);
        top.addView(clock, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1.4f));
        top.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        col.addView(top);

        search = new EditText(this);
        search.setHint("buscar app...");
        search.setHintTextColor(DIM); search.setTextColor(TEXT); search.setSingleLine(true);
        search.setTextSize(14); search.setTypeface(Typeface.MONOSPACE);
        search.setBackground(box(PANEL, PURPLE, 10));
        search.setPadding(dp(12), dp(8), dp(12), dp(8));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) { refreshList(); }
            public void afterTextChanged(Editable e) {}
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(8);
        col.addView(search, sp);

        LinearLayout tabRow = new LinearLayout(this);
        String[] names = {"APPS", "GAMES", "SYSTEM", "CONFIG"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView t = tv(names[i], 12, DIM, true);
            t.setGravity(Gravity.CENTER); t.setPadding(0, dp(10), 0, dp(10));
            t.setOnClickListener(v -> setTab(idx));
            tabs[i] = t;
            tabRow.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = dp(6);
        col.addView(tabRow, tp);

        FrameLayout area = new FrameLayout(this);
        col.addView(area, new LinearLayout.LayoutParams(-1, 0, 1));

        // APPS / GAMES
        LinearLayout appsCol = new LinearLayout(this);
        appsCol.setOrientation(LinearLayout.VERTICAL);
        favBox = new LinearLayout(this);
        favBox.setOrientation(LinearLayout.VERTICAL);
        favRow = new LinearLayout(this); recRow = new LinearLayout(this);
        favBox.addView(tv("FAVORITOS", 10, CYAN, true));
        favBox.addView(scrollRow(favRow));
        favBox.addView(tv("RECENTES", 10, PINK, true));
        favBox.addView(scrollRow(recRow));
        appsCol.addView(favBox);
        grid = new GridView(this);
        grid.setVerticalSpacing(dp(10));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(box(0x2200E5FF, CYAN, 12));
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
        appsCol.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        area.addView(appsCol, new FrameLayout.LayoutParams(-1, -1));

        monitorScroll = new ScrollView(this);
        monitorText = tv("", 12, TEXT, false);
        monitorText.setPadding(dp(12), dp(12), dp(12), dp(12));
        monitorText.setBackground(box(PANEL, PURPLE, 18));
        monitorScroll.addView(monitorText);
        area.addView(monitorScroll, new FrameLayout.LayoutParams(-1, -1));

        settingsScroll = new ScrollView(this);
        area.addView(settingsScroll, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);
        applyColumns();
        setTab(0);
        loadApps();
    }

    private View scrollRow(LinearLayout row) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        row.setPadding(0, dp(4), 0, dp(6));
        hs.addView(row);
        return hs;
    }

    private void applyColumns() {
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        grid.setNumColumns(prefs.cols() + (land ? 2 : 0));
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        applyColumns();
        adapter.notifyDataSetChanged();
    }

    private int iconPx() {
        int w = getResources().getDisplayMetrics().widthPixels;
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int cols = prefs.cols() + (land ? 2 : 0);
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
        iv.setBackground(prefs.gamer() ? box(0xCC082B48, fav ? PINK : PURPLE, 18) : box(0x00000000, 0x00000000, 14));
        int s = iconPx();
        l.addView(iv, new LinearLayout.LayoutParams(s, s));
        TextView t = tv(e.label, 10, TEXT, false);
        t.setSingleLine(true); t.setEllipsize(android.text.TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER);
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
                game ? "Tirar de GAMES" : "Marcar como jogo", "Ocultar da lista", "Info do app (desinstalar aqui)"};
        new AlertDialog.Builder(this).setTitle(e.label).setItems(items, (d, w) -> {
            if (w == 0) prefs.toggle("favs", e.pkg);
            else if (w == 1) { if (game) { prefs.toggle("gno", e.pkg); if (prefs.in("gyes", e.pkg)) prefs.toggle("gyes", e.pkg); }
                else { prefs.toggle("gyes", e.pkg); if (prefs.in("gno", e.pkg)) prefs.toggle("gno", e.pkg); } }
            else if (w == 2) prefs.toggle("hidden", e.pkg);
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
            java.util.HashSet<String> seen = new java.util.HashSet<>();
            for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
                AppEntry e = new AppEntry();
                e.pkg = pkg; e.label = String.valueOf(ri.loadLabel(pm)); e.icon = ri.loadIcon(pm);
                e.cn = new ComponentName(pkg, ri.activityInfo.name);
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                e.autoGame = (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0 || (Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME);
                list.add(e);
            }
            Collections.sort(list, new Comparator<AppEntry>() {
                public int compare(AppEntry a, AppEntry b) { return a.label.compareToIgnoreCase(b.label); }
            });
            h.post(() -> { all.clear(); all.addAll(list); refreshList(); });
        }).start();
    }

    private AppEntry find(String pkg) { for (AppEntry e : all) if (e.pkg.equals(pkg)) return e; return null; }

    private void refreshList() {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        shown.clear();
        for (AppEntry e : all) {
            if (prefs.in("hidden", e.pkg)) continue;
            if (tab == 1 && !isGame(e)) continue;
            if (!q.isEmpty() && !e.label.toLowerCase(Locale.getDefault()).contains(q)) continue;
            shown.add(e);
        }
        adapter.notifyDataSetChanged();
        favRow.removeAllViews(); recRow.removeAllViews();
        boolean rows = tab == 0 && q.isEmpty();
        if (rows) {
            for (AppEntry e : all) if (prefs.in("favs", e.pkg) && !prefs.in("hidden", e.pkg)) favRow.addView(rowCell(e));
            for (String p : prefs.recents()) { AppEntry e = find(p); if (e != null) recRow.addView(rowCell(e)); }
        }
        favBox.setVisibility(rows && (favRow.getChildCount() > 0 || recRow.getChildCount() > 0) ? View.VISIBLE : View.GONE);
        favBox.getChildAt(0).setVisibility(favRow.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        favBox.getChildAt(1).setVisibility(favRow.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        favBox.getChildAt(2).setVisibility(recRow.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        favBox.getChildAt(3).setVisibility(recRow.getChildCount() > 0 ? View.VISIBLE : View.GONE);
    }

    private void setTab(int i) {
        tab = i;
        for (int k = 0; k < 4; k++) {
            tabs[k].setTextColor(k == i ? CYAN : DIM);
            tabs[k].setBackground(k == i ? box(0x442457FF, CYAN, 16) : null);
        }
        boolean list = i < 2;
        grid.setVisibility(list ? View.VISIBLE : View.GONE);
        search.setVisibility(list ? View.VISIBLE : View.GONE);
        monitorScroll.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
        settingsScroll.setVisibility(i == 3 ? View.VISIBLE : View.GONE);
        if (list) refreshList(); else favBox.setVisibility(View.GONE);
        if (i == 2) monitorText.setText(SystemMonitor.report(this, bg, prefs));
        if (i == 3) buildSettings();
    }

    // ---------------- CONFIG ----------------
    private TextView btn(String s, View.OnClickListener l) {
        TextView t = tv(s, 13, CYAN, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(12), dp(10), dp(12));
        t.setBackground(box(0xAA082B48, CYAN, 16));
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        t.setLayoutParams(lp);
        return t;
    }

    private void seek(LinearLayout p, final String label, int max, int min, int value, final SeekChange cb) {
        final TextView t = tv(label + ": " + value, 12, TEXT, false);
        t.setPadding(0, dp(10), 0, 0);
        p.addView(t);
        SeekBar s = new SeekBar(this);
        s.setMax(max - min); s.setProgress(value - min);
        s.getProgressDrawable().setColorFilter(PURPLE, PorterDuff.Mode.SRC_IN);
        s.getThumb().setColorFilter(CYAN, PorterDuff.Mode.SRC_IN);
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

    interface SeekChange { void change(int v); }

    private void buildSettings() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(12), dp(8), dp(12), dp(24));
        p.setBackground(box(PANEL, PURPLE, 18));

        p.addView(tv("INTERFACE", 11, PINK, true));
        p.addView(btn("INTERFACE: " + (prefs.gamer() ? "GAMER (efeitos ligados)" : "SIMPLES (sem efeitos)"), v -> {
            prefs.setGamer(!prefs.gamer()); bg.refresh(); adapter.notifyDataSetChanged(); buildSettings();
        }));
        String home = "indisponível";
        try {
            ResolveInfo r = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
            if (r != null) home = r.activityInfo.packageName.equals(getPackageName()) ? "NEXUS REBOOT X (este app)" : r.activityInfo.packageName;
        } catch (Exception e) { }
        TextView ht = tv("Launcher padrão agora: " + home + "\nPara voltar à interface normal, abra a seleção e escolha o launcher original do aparelho.", 11, DIM, false);
        ht.setPadding(0, dp(8), 0, 0);
        p.addView(ht);
        p.addView(btn("TROCAR LAUNCHER PADRÃO (ajustes do Android)", v -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
            catch (Exception e) { try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Exception e2) { Toast.makeText(this, "Abra Ajustes > Apps > Apps padrão > App inicial", Toast.LENGTH_LONG).show(); } }
        }));

        p.addView(tv("\nGRÁFICOS", 11, PINK, true));
        profBtn = btn("PERFIL: " + Prefs.PROFILES[prefs.profile()] + "  (tocar para trocar)", v ->
                new AlertDialog.Builder(this).setTitle("Perfil gráfico").setItems(Prefs.PROFILES, (d, w) -> {
                    prefs.setProfile(w); bg.refresh(); buildSettings();
                }).show());
        p.addView(profBtn);
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            seek(p, Prefs.PARAM_NAMES[i], 100, 0, prefs.param(i), v -> {
                prefs.setParamFromUser(idx, v); bg.refresh();
                profBtn.setText("PERFIL: " + Prefs.PROFILES[prefs.profile()] + "  (tocar para trocar)");
            });
        }
        p.addView(btn("MOVIMENTO REDUZIDO: " + (prefs.reduceMotion() ? "LIGADO" : "DESLIGADO"), v -> {
            prefs.setReduceMotion(!prefs.reduceMotion()); bg.refresh(); buildSettings();
        }));

        p.addView(tv("\nGRADE", 11, PINK, true));
        seek(p, "Colunas (vertical)", 6, 3, prefs.cols(), v -> { prefs.setCols(v); applyColumns(); adapter.notifyDataSetChanged(); });

        p.addView(tv("\nPERFIL DE TEMA", 11, PINK, true));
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
            if (ok) { bg.refresh(); applyColumns(); adapter.notifyDataSetChanged(); buildSettings(); }
        }));
        p.addView(btn("RESTAURAR VISUAL PADRÃO", v -> { prefs.resetVisual(); bg.refresh(); applyColumns(); adapter.notifyDataSetChanged(); buildSettings(); }));
        p.addView(btn("MOSTRAR APPS OCULTOS", v -> { prefs.clear("hidden"); refreshList(); Toast.makeText(this, "Apps ocultos voltaram à lista", Toast.LENGTH_SHORT).show(); }));
        settingsScroll.removeAllViews();
        settingsScroll.addView(p);
    }

    // ---------------- ciclo de vida ----------------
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
    @Override protected void onResume() { super.onResume(); h.post(tick); bg.refresh(); if (tab < 2) refreshList(); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(tick); }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (Intent.ACTION_MAIN.equals(i.getAction())) { search.setText(""); setTab(0); grid.smoothScrollToPosition(0); }
    }
    @Override public void onBackPressed() { if (tab != 0) setTab(0); } // launcher não fecha com Voltar
}
