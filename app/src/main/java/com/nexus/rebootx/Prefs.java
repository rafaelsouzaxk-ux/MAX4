package com.nexus.rebootx;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** NEXUS STORAGE + NEXUS THEMES: persistência real em SharedPreferences, perfis gráficos, exportar/importar. */
final class Prefs {
    static final int GLOW = 0, SAT = 1, SHADOW = 2, PART = 3, SPEED = 4, PARALLAX = 5;
    static final String[] PARAM_NAMES = {"Brilho neon", "Saturação", "Sombras", "Partículas", "Velocidade", "Paralaxe"};
    static final String[] PROFILES = {"NEON CLASSIC", "NEON VIVID", "CRYSTAL DEPTH", "CINEMATIC", "PERFORMANCE", "CUSTOM"};
    static final int[][] PRESETS = {
            {40, 55, 35, 25, 50, 20},
            {75, 100, 40, 50, 70, 35},
            {55, 75, 80, 40, 55, 90},
            {90, 90, 70, 90, 60, 70},
            {10, 45, 0, 0, 20, 0},
            null};
    static final int CUSTOM = 5;
    private final SharedPreferences sp;

    Prefs(Context c) { sp = c.getSharedPreferences("nexus", Context.MODE_PRIVATE); }

    int profile() { int p = sp.getInt("profile", 2); return (p < 0 || p > 5) ? 2 : p; }
    void setProfile(int p) { sp.edit().putInt("profile", p).apply(); }
    int custom(int i) { return sp.getInt("c" + i, PRESETS[2][i]); }
    int param(int i) { int p = profile(); return p == CUSTOM ? custom(i) : PRESETS[p][i]; }

    /** Mexer num controle com perfil pronto copia o perfil para CUSTOM e aplica a mudança. */
    void setParamFromUser(int i, int v) {
        int p = profile();
        SharedPreferences.Editor e = sp.edit();
        if (p != CUSTOM) {
            for (int k = 0; k < 6; k++) e.putInt("c" + k, PRESETS[p][k]);
            e.putInt("profile", CUSTOM);
        }
        e.putInt("c" + i, Math.max(0, Math.min(100, v))).apply();
    }

    boolean gamer() { return sp.getBoolean("gamer", true); }
    void setGamer(boolean b) { sp.edit().putBoolean("gamer", b).apply(); }
    boolean reduceMotion() { return sp.getBoolean("reduce", false); }
    void setReduceMotion(boolean b) { sp.edit().putBoolean("reduce", b).apply(); }
    int cols() { return Math.max(3, Math.min(6, sp.getInt("cols", 4))); }
    void setCols(int c) { sp.edit().putInt("cols", c).apply(); }

    Set<String> set(String k) { return new HashSet<>(sp.getStringSet(k, new HashSet<String>())); }
    boolean in(String k, String v) { return set(k).contains(v); }
    void toggle(String k, String v) {
        Set<String> s = set(k);
        if (!s.remove(v)) s.add(v);
        sp.edit().putStringSet(k, s).apply();
    }
    void clear(String k) { sp.edit().remove(k).apply(); }

    List<String> recents() {
        List<String> out = new ArrayList<>();
        String s = sp.getString("recent", "");
        if (!s.isEmpty()) for (String x : s.split(",")) if (!x.isEmpty()) out.add(x);
        return out;
    }
    void pushRecent(String pkg) {
        List<String> r = recents();
        r.remove(pkg);
        r.add(0, pkg);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(8, r.size()); i++) { if (i > 0) sb.append(','); sb.append(r.get(i)); }
        sp.edit().putString("recent", sb.toString()).apply();
    }

    String exportJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("nexus", 1);
            o.put("profile", profile());
            JSONArray a = new JSONArray();
            for (int i = 0; i < 6; i++) a.put(custom(i));
            o.put("custom", a);
            o.put("cols", cols());
            o.put("gamer", gamer());
            o.put("reduce", reduceMotion());
            return o.toString();
        } catch (Exception e) { return "{}"; }
    }

    /** Valida tudo antes de aplicar; devolve false sem alterar nada se o texto for inválido. */
    boolean importJson(String s) {
        try {
            JSONObject o = new JSONObject(s);
            if (o.getInt("nexus") != 1) return false;
            int p = o.getInt("profile"), cols = o.getInt("cols");
            JSONArray a = o.getJSONArray("custom");
            if (p < 0 || p > 5 || cols < 3 || cols > 6 || a.length() != 6) return false;
            int[] c = new int[6];
            for (int i = 0; i < 6; i++) { c[i] = a.getInt(i); if (c[i] < 0 || c[i] > 100) return false; }
            boolean g = o.getBoolean("gamer"), r = o.getBoolean("reduce");
            SharedPreferences.Editor e = sp.edit();
            for (int i = 0; i < 6; i++) e.putInt("c" + i, c[i]);
            e.putInt("profile", p).putInt("cols", cols).putBoolean("gamer", g).putBoolean("reduce", r).apply();
            return true;
        } catch (Exception e) { return false; }
    }

    /** Restaura só o visual; favoritos, jogos manuais e ocultos são preservados. */
    void resetVisual() {
        SharedPreferences.Editor e = sp.edit().remove("profile").remove("gamer").remove("reduce").remove("cols");
        for (int i = 0; i < 6; i++) e.remove("c" + i);
        e.apply();
    }
}
