package com.nexus.rebootx;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * NEXUS VOXEL: motor gráfico em Canvas. 4 cenas (voxel dia/noite procedurais, floresta e cristal com imagens do projeto),
 * nuvens e árvores em blocos, grade em perspectiva, partículas, vinheta e paralaxe por acelerômetro.
 * Cada parâmetro do perfil muda o desenho. Mede FPS/tempo de quadro e reduz efeitos se ficar lento ou se o NEXUS pedir modo leve.
 */
final class BgView extends View implements SensorEventListener {
    static final ArrayList<String> EVENTS = new ArrayList<>();
    private final Prefs p;
    private final Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect src = new Rect(), dst = new Rect();
    private final float dens;
    private SensorManager sm;
    private boolean sensing, lite;
    private float tx, tTarget, t;
    private long last, winStart;
    private int frames, slow;
    private float ema, fps;
    private boolean adapted;
    private final float[] fx = new float[90], fy = new float[90], fz = new float[90];
    private float[][] far, near, clouds;
    private int sw, sh, builtTheme = -1, builtScene = -1;
    private Shader sky, vig;
    private ColorMatrixColorFilter cf;
    private int cfKey = -1;
    private Bitmap pic;

    BgView(Context c, Prefs prefs) {
        super(c);
        p = prefs;
        dens = c.getResources().getDisplayMetrics().density;
        Random r = new Random(11);
        for (int i = 0; i < fx.length; i++) { fx[i] = r.nextFloat(); fy[i] = r.nextFloat(); fz[i] = r.nextFloat(); }
    }

    float fps() { return fps; }
    float frameMs() { return ema; }
    boolean adapted() { return adapted || lite; }
    void setLite(boolean b) { if (lite != b) { lite = b; invalidate(); } }

    void refresh() {
        adapted = false; slow = 0; cfKey = -1; builtTheme = -1;
        stopSensor();
        if (isAttachedToWindow()) startSensor();
        build();
        invalidate();
    }

    private static int a(int rgb, int alpha) { return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF); }

    /** Colunas de terreno em degraus de bloco: {x, largura, altura em blocos, tem árvore(0/1)}. */
    private float[][] terrain(long seed, float colW, int minB, int maxB, float chanceTree) {
        Random r = new Random(seed);
        ArrayList<float[]> l = new ArrayList<>();
        int cur = minB + r.nextInt(maxB - minB + 1);
        float x = -colW;
        while (x < sw + colW) {
            int d = r.nextInt(5) - 2;
            cur = Math.max(minB, Math.min(maxB, cur + (d > 1 ? 1 : d < -1 ? -1 : 0)));
            l.add(new float[]{x, colW, cur, r.nextFloat() < chanceTree ? 1 : 0});
            x += colW;
        }
        return l.toArray(new float[0][]);
    }

    private void build() {
        if (sw <= 0 || sh <= 0) return;
        int th = p.theme(), sc = p.scene();
        if (th == builtTheme && sc == builtScene && sky != null) return;
        int[] T = Prefs.THEME[th];
        float hor = sh * 0.62f;
        boolean night = sc == 1;
        sky = new LinearGradient(0, 0, 0, hor, night ? new int[]{0xFF020418, 0xFF0B1650, T[5]} : new int[]{T[5], T[6], 0xFFBFF3FF},
                null, Shader.TileMode.CLAMP);
        vig = new RadialGradient(sw / 2f, sh / 2f, Math.max(sw, sh) * 0.75f, new int[]{0x00000000, 0xFF000000}, new float[]{0.45f, 1f}, Shader.TileMode.CLAMP);
        float bs = 16 * dens;
        far = terrain(3, bs, 2, 6, 0.10f);
        near = terrain(5, bs * 1.4f, 1, 4, 0.16f);
        Random r = new Random(9);
        clouds = new float[7][];
        for (int i = 0; i < clouds.length; i++) clouds[i] = new float[]{r.nextFloat(), 0.06f + r.nextFloat() * 0.22f, 2 + r.nextInt(3), 0.4f + r.nextFloat() * 0.8f};
        if (pic != null) { pic.recycle(); pic = null; }
        if (sc >= 2) {
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                pic = BitmapFactory.decodeResource(getResources(), sc == 2 ? R.drawable.bg_jungle : R.drawable.bg_crystal, o);
            } catch (Throwable e) { pic = null; EVENTS.add(0, "falha ao carregar imagem de fundo: cena procedural usada"); }
        }
        builtTheme = th; builtScene = sc;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        sw = w; sh = h; builtTheme = -1;
        build();
    }

    @Override protected void onDraw(Canvas c) {
        int[] T = Prefs.THEME[p.theme()];
        if (!p.gamer()) { c.drawColor(T[0]); return; }
        if (sw <= 0 || sh <= 0) return;
        build();
        if (sky == null) return;
        long now = System.nanoTime();
        float dt = 0;
        if (last != 0) {
            dt = (now - last) / 1e9f;
            float ms = dt * 1000f;
            if (ms < 250f) {
                ema = ema == 0 ? ms : ema * 0.95f + ms * 0.05f;
                if (ema > 34f && ++slow > 150 && !adapted && p.profile() != 4) {
                    adapted = true;
                    EVENTS.add(0, new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " quadro lento (" + (int) ema + " ms): partículas, brilho e janelas reduzidos");
                    while (EVENTS.size() > 6) EVENTS.remove(EVENTS.size() - 1);
                }
                if (ema <= 30f) slow = 0;
            }
        }
        last = now;
        frames++;
        if (winStart == 0) winStart = now;
        if (now - winStart >= 1_000_000_000L) { fps = frames * 1e9f / (now - winStart); frames = 0; winStart = now; }

        boolean low = adapted || lite;
        int glow = p.param(Prefs.GLOW), sat = p.param(Prefs.SAT), shadow = p.param(Prefs.SHADOW), part = p.param(Prefs.PART), spd = p.param(Prefs.SPEED), par = p.param(Prefs.PARALLAX);
        boolean still = p.reduceMotion();
        if (still) { par = 0; spd = Math.min(spd, 15); }
        if (lite) { par = 0; part = Math.min(part, 10); }
        boolean fx2 = glow >= 20 && !low;
        float speed = (0.2f + spd / 50f) * (still ? 0.3f : 1f);
        t += dt * speed;
        tx += (tTarget - tx) * 0.12f;

        if (sat != cfKey) { ColorMatrix m = new ColorMatrix(); m.setSaturation(0.35f + sat / 100f * 1.15f); cf = new ColorMatrixColorFilter(m); cfKey = sat; }
        pt.setColorFilter(cf);

        float hor = sh * 0.62f, k = par / 100f;
        int sc = p.scene();
        if (pic != null) {
            drawPicture(c, k);
        } else {
            drawVoxelWorld(c, T, hor, k, glow, fx2, sc == 1);
        }
        pt.setStyle(Paint.Style.FILL);
        int n = (int) (fx.length * part / 100f * (low ? 0.5f : 1f));
        for (int i = 0; i < n; i++) {
            float z = fz[i];
            float y = ((fy[i] - t * (0.02f + 0.06f * z)) % 1f + 1f) % 1f;
            float x = fx[i] * sw - tx * k * z * sw * 0.08f;
            float sz = (1.5f + 3.5f * z) * dens;
            pt.setColor(a((i & 1) == 0 ? T[1] : T[2], 60 + (int) (170 * z)));
            c.drawRect(x, y * sh, x + sz, y * sh + sz, pt);
        }
        if (pic != null) { pt.setColor(0x66000000); c.drawRect(0, 0, sw, sh, pt); } // legibilidade do texto sobre a imagem
        if (shadow > 0) {
            pt.setShader(vig); pt.setColor(0xFF000000); pt.setAlpha((int) (shadow * 2.1f));
            c.drawRect(0, 0, sw, sh, pt); pt.setShader(null);
        }
        pt.setColorFilter(null);
        if (isShown()) postInvalidateOnAnimation();
    }

    private void drawPicture(Canvas c, float k) {
        float s = Math.max(sw * 1.08f / pic.getWidth(), sh * 1.08f / pic.getHeight());
        float w = pic.getWidth() * s, h = pic.getHeight() * s;
        float ox = (sw - w) / 2f - tx * k * sw * 0.03f, oy = (sh - h) / 2f;
        src.set(0, 0, pic.getWidth(), pic.getHeight());
        dst.set((int) ox, (int) oy, (int) (ox + w), (int) (oy + h));
        pt.setShader(null);
        c.drawBitmap(pic, src, dst, pt);
    }

    private void drawVoxelWorld(Canvas c, int[] T, float hor, float k, int glow, boolean fx2, boolean night) {
        pt.setStyle(Paint.Style.FILL);
        pt.setShader(sky); c.drawRect(0, 0, sw, hor, pt); pt.setShader(null);
        if (night) { // estrelas e lua quadrada
            for (int i = 0; i < 40; i++) {
                pt.setColor(a(0xFFFFFF, 90 + (int) (150 * fz[i])));
                float s = (1f + 1.5f * fz[i]) * dens;
                c.drawRect(fx[i] * sw, fy[i] * hor * 0.8f, fx[i] * sw + s, fy[i] * hor * 0.8f + s, pt);
            }
            pt.setColor(0xFFEFF6FF); float m = 26 * dens; c.drawRect(sw * 0.78f, hor * 0.12f, sw * 0.78f + m, hor * 0.12f + m, pt);
        } else { // nuvens em blocos
            float bsz = 14 * dens;
            for (float[] cl : clouds) {
                float x = ((cl[0] * (sw + 240 * dens) + t * 9 * dens * cl[3]) % (sw + 240 * dens)) - 120 * dens - tx * k * sw * 0.02f;
                float y = cl[1] * hor;
                pt.setColor(0xDDFFFFFF);
                int bw = (int) cl[2] + 2;
                c.drawRect(x, y, x + bw * bsz, y + bsz, pt);
                c.drawRect(x + bsz, y - bsz, x + (bw - 1) * bsz, y, pt);
            }
        }
        drawTerrain(c, far, hor, -tx * k * sw * 0.025f, night ? 0xFF1B6B2A : 0xFF3FB52A, night ? 0xFF2A2230 : 0xFF6E4A2A, 0, 0.55f);
        drawTerrain(c, near, hor, -tx * k * sw * 0.05f, night ? 0xFF2E9A33 : 0xFF58E02F, night ? 0xFF3A2C3A : 0xFF8B5E34, fx2 ? glow : 0, 1f);

        pt.setStyle(Paint.Style.FILL); pt.setColor(a(T[0], 255));
        c.drawRect(0, hor, sw, sh, pt);
        float vpx = sw / 2f - tx * k * sw * 0.08f;
        pt.setStyle(Paint.Style.STROKE);
        for (int pass = fx2 ? 0 : 1; pass < 2; pass++) {
            pt.setStrokeWidth(pass == 0 ? dens * 4f : dens * 1.1f);
            int al = pass == 0 ? (int) (glow * 0.8f) : 150;
            pt.setColor(a(T[4], al));
            for (int i = -9; i <= 9; i++) c.drawLine(vpx, hor, vpx + i * sw * 0.28f, sh, pt);
            float off = t % 1f;
            for (int j = 0; j < 12; j++) {
                float z = (j + off) / 12f, y = hor + (sh - hor) * z * z;
                pt.setColor(a(T[1], (int) ((pass == 0 ? glow * 0.7f : 190f) * (0.25f + z))));
                c.drawLine(0, y, sw, y, pt);
            }
        }
        pt.setColor(a(T[2], 220)); pt.setStrokeWidth(dens * 1.5f);
        c.drawLine(0, hor, sw, hor, pt);
    }

    private void drawTerrain(Canvas c, float[][] l, float hor, float dx, int grass, int dirt, int glow, float shade) {
        if (l == null) return;
        c.save(); c.translate(dx, 0);
        float bs = l[0][1];
        pt.setStyle(Paint.Style.FILL);
        for (float[] col : l) {
            float top = hor - col[2] * bs;
            pt.setColor(dirt); c.drawRect(col[0], top + bs * 0.45f, col[0] + col[1], hor, pt);
            pt.setColor(grass); c.drawRect(col[0], top, col[0] + col[1], top + bs * 0.45f, pt);
            pt.setColor(0x33FFFFFF); c.drawRect(col[0], top, col[0] + col[1], top + bs * 0.1f, pt);
            pt.setColor(0x22000000); c.drawRect(col[0] + col[1] - dens, top, col[0] + col[1], hor, pt);
            if (col[3] > 0) { // árvore em blocos
                float tx0 = col[0] + col[1] * 0.35f, tw = col[1] * 0.3f;
                pt.setColor(0xFF5A3A1C); c.drawRect(tx0, top - bs * 2f, tx0 + tw, top, pt);
                pt.setColor(shade < 1f ? 0xFF2A8A22 : 0xFF2FB02A);
                c.drawRect(col[0] - bs * 0.5f, top - bs * 3.4f, col[0] + col[1] + bs * 0.5f, top - bs * 1.6f, pt);
                c.drawRect(col[0], top - bs * 4.2f, col[0] + col[1], top - bs * 3.4f, pt);
                pt.setColor(0x33FFFFFF); c.drawRect(col[0], top - bs * 4.2f, col[0] + col[1], top - bs * 4.05f, pt);
            }
        }
        if (glow > 0) { // contorno luminoso no topo do bloco
            pt.setStyle(Paint.Style.STROKE); pt.setStrokeWidth(dens * 1.2f); pt.setColor(a(0xFFFFFF, (int) (glow * 1.2f)));
            for (float[] col : l) { float top = hor - col[2] * bs; c.drawLine(col[0], top, col[0] + col[1], top, pt); }
            pt.setStyle(Paint.Style.FILL);
        }
        c.restore();
    }

    // ----- paralaxe por acelerômetro (só se o aparelho tiver o sensor) -----
    private void startSensor() {
        if (sensing || !p.gamer() || p.reduceMotion() || lite || p.param(Prefs.PARALLAX) <= 0) return;
        try {
            sm = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
            Sensor s = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (s != null) sensing = sm.registerListener(this, s, SensorManager.SENSOR_DELAY_GAME);
        } catch (Exception e) { sensing = false; }
    }
    private void stopSensor() { if (sensing && sm != null) sm.unregisterListener(this); sensing = false; tTarget = 0; }
    @Override public void onSensorChanged(SensorEvent e) { tTarget = Math.max(-1f, Math.min(1f, -e.values[0] / 9.81f)); }
    @Override public void onAccuracyChanged(Sensor s, int a) {}
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); startSensor(); }
    @Override protected void onDetachedFromWindow() {
        stopSensor();
        if (pic != null) { pic.recycle(); pic = null; builtScene = -1; }
        super.onDetachedFromWindow();
    }
    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        last = 0; winStart = 0; frames = 0;
        if (v == VISIBLE) { startSensor(); builtTheme = -1; invalidate(); } else stopSensor();
    }
}
