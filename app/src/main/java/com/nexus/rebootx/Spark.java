package com.nexus.rebootx;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import java.util.List;

/** Gráfico de linha simples (histórico de leituras reais coletadas durante a execução). */
final class Spark extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private List<Float> data;
    private float min, max;
    private int color, grid;
    private final float dens;

    Spark(Context c, int color, int grid) {
        super(c);
        this.color = color; this.grid = grid;
        dens = c.getResources().getDisplayMetrics().density;
    }

    void set(List<Float> d, float min, float max) { data = d; this.min = min; this.max = max; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dens); p.setColor(grid);
        for (int i = 1; i < 4; i++) c.drawLine(0, h * i / 4f, w, h * i / 4f, p);
        if (data == null || data.size() < 2) return;
        path.reset();
        int n = data.size();
        float span = Math.max(0.0001f, max - min);
        for (int i = 0; i < n; i++) {
            float x = w * i / (float) (Math.max(n, 30) - 1);
            float v = Math.max(min, Math.min(max, data.get(i)));
            float y = h - (v - min) / span * (h - 4 * dens) - 2 * dens;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        p.setColor(color); p.setStrokeWidth(2f * dens); p.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(path, p);
    }
}
