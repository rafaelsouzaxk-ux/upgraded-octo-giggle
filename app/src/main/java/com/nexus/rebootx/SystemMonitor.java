package com.nexus.rebootx;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Debug;
import android.os.Process;
import android.util.DisplayMetrics;
import java.util.ArrayList;

/** NEXUS SYSTEM MONITOR: só dados que o Android entrega ao app. O que não existe aparece como "indisponível". */
final class SystemMonitor {
    private SystemMonitor() {}

    static int batteryPct(Context c) {
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return -1;
        int l = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), s = b.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        return (l < 0 || s <= 0) ? -1 : l * 100 / s;
    }

    @SuppressWarnings("deprecation")
    static String net(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (Build.VERSION.SDK_INT >= 23) {
                Network n = cm.getActiveNetwork();
                if (n == null) return "sem conexão";
                NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc == null) return "indisponível";
                if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
                if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "dados móveis";
                if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet";
                return "outra rede";
            }
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return (ni == null || !ni.isConnected()) ? "sem conexão" : ni.getTypeName();
        } catch (Exception e) { return "indisponível"; }
    }

    static String report(Context c, BgView bg, Prefs p) {
        StringBuilder s = new StringBuilder();
        s.append("== RENDERIZADOR (medido) ==\n");
        if (p.gamer()) {
            s.append("FPS: ").append(bg.fps() > 0 ? String.format("%.0f", bg.fps()) : "medindo...").append('\n');
            s.append("Tempo de quadro: ").append(bg.frameMs() > 0 ? String.format("%.1f ms", bg.frameMs()) : "medindo...").append('\n');
            s.append("Perfil: ").append(Prefs.PROFILES[p.profile()]).append(bg.adapted() ? "  (efeitos reduzidos automaticamente)" : "").append('\n');
        } else {
            s.append("Interface SIMPLES ativa: renderizador parado\n");
        }
        s.append("\n== PROCESSO (medido) ==\n");
        Runtime rt = Runtime.getRuntime();
        s.append("Heap: ").append((rt.totalMemory() - rt.freeMemory()) >> 20).append(" MB de ").append(rt.maxMemory() >> 20).append(" MB\n");
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            Debug.MemoryInfo[] mi = am.getProcessMemoryInfo(new int[]{Process.myPid()});
            s.append("PSS: ").append(mi[0].getTotalPss() / 1024).append(" MB\n");
            ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(m);
            s.append("\n== SISTEMA (reportado pelo Android) ==\n");
            s.append("RAM livre: ").append(m.availMem >> 20).append(" MB de ").append(m.totalMem >> 20).append(" MB")
                    .append(m.lowMemory ? "  [POUCA MEMÓRIA]" : "").append('\n');
        } catch (Exception e) { s.append("Memória do sistema: indisponível\n"); }
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int pct = batteryPct(c);
        s.append("Bateria: ").append(pct >= 0 ? pct + "%" : "indisponível");
        if (b != null) {
            int st = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            if (st == BatteryManager.BATTERY_STATUS_CHARGING) s.append(" (carregando)");
            else if (st == BatteryManager.BATTERY_STATUS_FULL) s.append(" (cheia)");
            s.append('\n').append("Temp. da bateria: ");
            if (b.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) s.append(b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f).append(" °C\n");
            else s.append("indisponível\n");
        } else s.append('\n');
        s.append("Rede: ").append(net(c)).append('\n');
        DisplayMetrics d = c.getResources().getDisplayMetrics();
        s.append("Aparelho: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                .append("\nAndroid ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")")
                .append("\nTela: ").append(d.widthPixels).append('x').append(d.heightPixels).append(" @").append(d.densityDpi).append("dpi")
                .append("\nNúcleos de CPU: ").append(Runtime.getRuntime().availableProcessors()).append('\n');
        s.append("\n== NÃO DISPONÍVEL PARA APPS ==\nUso de CPU, temperatura da CPU/GPU e ping não são expostos a um launcher comum. Nenhum número estimado é mostrado.\n");
        s.append("\n== EVENTOS ==\n");
        if (BgView.EVENTS.isEmpty()) s.append("nenhum aviso de desempenho\n");
        for (String e : BgView.EVENTS) s.append(e).append('\n');
        return s.toString();
    }

    // ---- histórico de leituras reais (últimos 60 s, só em memória) ----
    static final ArrayList<Float> HIST_RAM = new ArrayList<>(), HIST_FPS = new ArrayList<>();

    static float batteryTempC(Context c) {
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null || !b.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) return -1f;
        return b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
    }

    static boolean charging(Context c) {
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return false;
        int st = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        return st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
    }

    /** RAM livre do sistema em MB, ou -1 se o Android não informar. */
    static long ramFreeMb(Context c) {
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(m);
            return m.availMem >> 20;
        } catch (Exception e) { return -1; }
    }

    static void sample(Context c, BgView bg) {
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(m);
            if (m.totalMem > 0) push(HIST_RAM, m.availMem * 100f / m.totalMem);
        } catch (Exception e) { }
        if (bg.fps() > 0) push(HIST_FPS, bg.fps());
    }

    private static void push(ArrayList<Float> l, float v) { l.add(v); while (l.size() > 60) l.remove(0); }
}
