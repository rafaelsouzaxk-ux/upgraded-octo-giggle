package com.nexus.rebootx;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** NEXUS STORAGE + THEMES + DEVBOOST: persistência em SharedPreferences, perfis gráficos, temas, exportar/importar. */
final class Prefs {
    static final int GLOW = 0, SAT = 1, SHADOW = 2, PART = 3, SPEED = 4, PARALLAX = 5;
    static final String[] PARAM_NAMES = {"Brilho dos efeitos", "Saturação", "Sombras", "Partículas", "Velocidade", "Paralaxe"};
    static final String[] PROFILES = {"VOXEL CLASSIC", "VOXEL VIVID", "CRYSTAL DEPTH", "POCKET CINEMATIC", "ULTRA PERFORMANCE", "CUSTOM ENGINE"};
    static final int[][] PRESETS = {
            {40, 55, 35, 25, 50, 20},
            {75, 100, 40, 50, 70, 35},
            {55, 75, 80, 40, 55, 90},
            {90, 90, 70, 90, 60, 70},
            {10, 45, 0, 0, 20, 0},
            null};
    static final int CUSTOM = 5;

    // temas: {fundo, destaque(ciano), ação(lima), painel, borda, céu topo, céu base}
    static final String[] THEMES = {"NEXUS COBALTO", "VOXEL ESMERALDA", "CYBER VIOLETA"};
    static final int[][] THEME = {
            {0xFF050B2E, 0xFF18E0FF, 0xFF9CFF1F, 0xCC0B1A5C, 0xFF2F6BFF, 0xFF1B3FD8, 0xFF2EC7FF},
            {0xFF03140B, 0xFF2BFFA0, 0xFFC6FF00, 0xCC06281A, 0xFF14B866, 0xFF0B5A3A, 0xFF4FE89A},
            {0xFF0A0420, 0xFF00E5FF, 0xFFFF2BD6, 0xCC1A0A44, 0xFFB026FF, 0xFF2A0F7A, 0xFFB04CFF}};
    static final String[] SCENES = {"VOXEL DIA", "VOXEL NOITE", "FLORESTA TECH", "CRISTAL HOLO"};

    // DEVBOOST: só mexe no que o próprio NEXUS controla
    static final String[] DEV = {"EQUILIBRADO", "GAMING", "ECONOMIA", "VISUAL ULTRA", "POCKET PERFORMANCE"};
    static final String[] DEV_INFO = {
            "Perfil CRYSTAL DEPTH, movimento normal.",
            "NEXUS em modo ULTRA PERFORMANCE e tela ligada enquanto o NEXUS estiver aberto.",
            "ULTRA PERFORMANCE + movimento reduzido: menos CPU/GPU gasta pelo NEXUS.",
            "Perfil POCKET CINEMATIC (mais efeitos, mais consumo).",
            "Efeitos mínimos próprios, sem paralaxe: pensado para aparelhos fracos."};

    private final SharedPreferences sp;

    Prefs(Context c) { sp = c.getSharedPreferences("nexus", Context.MODE_PRIVATE); }
    SharedPreferences raw() { return sp; }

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

    int theme() { int t = sp.getInt("theme", 0); return (t < 0 || t >= THEMES.length) ? 0 : t; }
    void setTheme(int t) { sp.edit().putInt("theme", t).apply(); }
    int scene() { int s = sp.getInt("scene", 0); return (s < 0 || s >= SCENES.length) ? 0 : s; }
    void setScene(int s) { sp.edit().putInt("scene", s).apply(); }

    boolean gamer() { return sp.getBoolean("gamer", true); }
    void setGamer(boolean b) { sp.edit().putBoolean("gamer", b).apply(); }
    boolean reduceMotion() { return sp.getBoolean("reduce", false); }
    void setReduceMotion(boolean b) { sp.edit().putBoolean("reduce", b).apply(); }
    boolean keepOn() { return sp.getBoolean("keepon", false); }
    void setKeepOn(boolean b) { sp.edit().putBoolean("keepon", b).apply(); }
    int cols() { return Math.max(3, Math.min(6, sp.getInt("cols", 4))); }
    void setCols(int c) { sp.edit().putInt("cols", c).apply(); }
    int devProfile() { return sp.getInt("dev", -1); }

    /** Guarda o estado atual (uma vez) e aplica o perfil DEVBOOST. */
    void applyDev(int i) {
        if (sp.getString("devprev", null) == null) sp.edit().putString("devprev", exportJson()).apply();
        SharedPreferences.Editor e = sp.edit().putInt("dev", i);
        switch (i) {
            case 0: e.putInt("profile", 2).putBoolean("reduce", false).putBoolean("keepon", false); break;
            case 1: e.putInt("profile", 4).putBoolean("reduce", false).putBoolean("keepon", true); break;
            case 2: e.putInt("profile", 4).putBoolean("reduce", true).putBoolean("keepon", false); break;
            case 3: e.putInt("profile", 3).putBoolean("reduce", false).putBoolean("keepon", false); break;
            default:
                int[] v = {20, 60, 10, 15, 35, 0};
                for (int k = 0; k < 6; k++) e.putInt("c" + k, v[k]);
                e.putInt("profile", CUSTOM).putBoolean("reduce", false).putBoolean("keepon", false);
        }
        e.apply();
    }

    boolean hasDevPrev() { return sp.getString("devprev", null) != null; }
    /** Restaura o visual de antes do primeiro perfil DEVBOOST. */
    boolean restoreDev() {
        String s = sp.getString("devprev", null);
        if (s == null) return false;
        boolean ok = importJson(s);
        sp.edit().remove("devprev").remove("dev").apply();
        return ok;
    }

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

    // ---- filtro de tela (FilterService) ----
    static final String[] FILTERS = {"DESLIGADO", "NOTURNO QUENTE", "CINEMA AZUL", "VERDE LIMA", "ESCURECER"};
    static final int[] FILTER_RGB = {0, 0xFF8A00, 0x0A2A8F, 0x9CFF1F, 0x000000};
    int filterMode() { int m = sp.getInt("fmode", 0); return (m < 0 || m >= FILTERS.length) ? 0 : m; }
    void setFilterMode(int m) { sp.edit().putInt("fmode", m).apply(); }
    int filterStrength() { return Math.max(5, Math.min(60, sp.getInt("fstr", 25))); }
    void setFilterStrength(int s) { sp.edit().putInt("fstr", s).apply(); }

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
            o.put("keepon", keepOn());
            o.put("theme", theme());
            o.put("scene", scene());
            return o.toString();
        } catch (Exception e) { return "{}"; }
    }

    /** Valida tudo antes de aplicar; devolve false sem alterar nada se o texto for inválido. */
    boolean importJson(String s) {
        try {
            JSONObject o = new JSONObject(s);
            if (o.getInt("nexus") != 1) return false;
            int p = o.getInt("profile"), cols = o.getInt("cols");
            int th = o.optInt("theme", theme()), sc = o.optInt("scene", scene());
            JSONArray a = o.getJSONArray("custom");
            if (p < 0 || p > 5 || cols < 3 || cols > 6 || a.length() != 6) return false;
            if (th < 0 || th >= THEMES.length || sc < 0 || sc >= SCENES.length) return false;
            int[] c = new int[6];
            for (int i = 0; i < 6; i++) { c[i] = a.getInt(i); if (c[i] < 0 || c[i] > 100) return false; }
            boolean g = o.getBoolean("gamer"), r = o.getBoolean("reduce"), k = o.optBoolean("keepon", false);
            SharedPreferences.Editor e = sp.edit();
            for (int i = 0; i < 6; i++) e.putInt("c" + i, c[i]);
            e.putInt("profile", p).putInt("cols", cols).putBoolean("gamer", g).putBoolean("reduce", r)
                    .putBoolean("keepon", k).putInt("theme", th).putInt("scene", sc).apply();
            return true;
        } catch (Exception e) { return false; }
    }

    /** Restaura só o visual; favoritos, jogos manuais e ocultos são preservados. */
    void resetVisual() {
        SharedPreferences.Editor e = sp.edit().remove("profile").remove("gamer").remove("reduce").remove("cols")
                .remove("theme").remove("scene").remove("keepon").remove("dev").remove("devprev");
        for (int i = 0; i < 6; i++) e.remove("c" + i);
        e.apply();
    }
}
