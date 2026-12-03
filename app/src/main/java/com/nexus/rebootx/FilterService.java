package com.nexus.rebootx;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * NEXUS FILTER: filtro de cor REAL sobre a tela inteira (inclui outros apps), feito com uma janela de overlay de acessibilidade.
 * É uma película colorida/escurecedora: não lê o conteúdo da tela, não toca em eventos e não muda shaders nem saturação dos outros apps.
 * Só existe enquanto o usuário mantiver o serviço ligado em Ajustes > Acessibilidade.
 */
public class FilterService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener {
    private View veil;
    private WindowManager wm;
    private Prefs prefs;
    static volatile boolean running;

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        running = true;
        prefs = new Prefs(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs.raw().registerOnSharedPreferenceChangeListener(this);
        apply();
    }

    private void apply() {
        try {
            int mode = prefs.filterMode();
            if (mode == 0) { remove(); return; }
            int alpha = (int) (prefs.filterStrength() / 100f * 255f);
            int color = (alpha << 24) | (Prefs.FILTER_RGB[mode] & 0xFFFFFF);
            if (veil == null) {
                veil = new View(this);
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                        PixelFormat.TRANSLUCENT);
                wm.addView(veil, lp);
            }
            veil.setBackgroundColor(color);
        } catch (Exception e) { veil = null; }
    }

    private void remove() {
        try { if (veil != null) wm.removeView(veil); } catch (Exception e) { }
        veil = null;
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        if ("fmode".equals(key) || "fstr".equals(key)) apply();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { /* não observa nada */ }
    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        running = false;
        if (prefs != null) prefs.raw().unregisterOnSharedPreferenceChangeListener(this);
        remove();
        super.onDestroy();
    }
}
