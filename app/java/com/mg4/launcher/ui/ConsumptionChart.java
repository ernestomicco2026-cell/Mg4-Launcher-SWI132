// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.mg4.launcher.L;
import com.mg4.launcher.R;
import com.mg4.launcher.svc.ConsumptionLog;

/**
 * 1.0.3 (punto 5B): grafico dei consumi, contributo di rocchellid (PR #86 sul repository SWI68), riscritto a mano per
 * la SWI132 con le decisioni di Ernesto: scala FISSA da −10 a 30 kWh/100 km, linea dello zero in evidenza, parte sotto
 * lo zero (recupero in frenata) colorata con il verde della batteria semitrasparente, colori della palette giorno/notte,
 * sotto il grafico «dall'accensione · media X kWh/100 km». Si ridisegna non più di 2 volte al secondo.
 */
final class ConsumptionChart extends View {
    private final Theme t;
    private final ConsumptionLog log;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line = new Path(), regen = new Path(), use = new Path();
    private final boolean compact;
    /** Nella scheda «Consumi» la media sta già sopra il grafico: niente riga sotto. */
    boolean showFoot = true;
    private long drawnAt;

    ConsumptionChart(Context c, Theme t, ConsumptionLog log, boolean compact) {
        super(c);
        this.t = t;
        this.log = log;
        this.compact = compact;
        setContentDescription(L.s(R.string.chart_title));
    }

    /** Ridisegno al più 2 volte al secondo. */
    void refresh() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - drawnAt < 500) return;
        drawnAt = now;
        invalidate();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float txt = dp(compact ? 13 : 15) * Math.min(Ui.K, 1.2f);
        float left = dp(8), right = w - dp(40), top = dp(10), bottom = showFoot ? h - txt - dp(14) : h - dp(10);
        if (bottom - top < dp(20)) return;

        // griglia: una linea ogni 10 kWh/100 km, valori a destra
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1));
        p.setColor(t.track);
        p.setPathEffect(new DashPathEffect(new float[]{dp(3), dp(6)}, 0));
        p.setTextSize(txt * 0.85f);
        for (int g = (int) ConsumptionLog.SCALE_MIN; g <= ConsumptionLog.SCALE_MAX; g += 10) {
            if (g == 0) continue;
            float y = ConsumptionLog.y(g, top, bottom);
            cv.drawLine(left, y, right, y, p);
        }
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(t.sub);
        boolean few = bottom - top < dp(110);   // grafico basso: solo 30, 0 e −10, così i numeri non si accavallano
        for (int g = (int) ConsumptionLog.SCALE_MIN; g <= ConsumptionLog.SCALE_MAX; g += 10) {
            if (few && (g == 10 || g == 20)) continue;
            cv.drawText(String.valueOf(g), right + dp(6), ConsumptionLog.y(g, top, bottom) + txt * 0.3f, p);
        }

        // linea e riempimenti
        float zero = ConsumptionLog.y(0, top, bottom);
        build(left, right, top, bottom, zero);
        cv.save();
        cv.clipRect(0, zero, w, bottom + dp(2));
        p.setStyle(Paint.Style.FILL);
        p.setColor((t.battery & 0x00FFFFFF) | 0x66000000);   // recupero: verde della batteria semitrasparente
        cv.drawPath(regen, p);
        cv.restore();
        cv.save();
        cv.clipRect(0, top - dp(2), w, zero);
        p.setColor((t.warm & 0x00FFFFFF) | 0x33000000);      // consumo: arancione della palette, leggero
        cv.drawPath(use, p);
        cv.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2.5f));
        p.setColor(t.text);
        cv.drawPath(line, p);

        // linea dello zero in evidenza
        p.setStyle(Paint.Style.FILL);
        p.setColor(t.text);
        cv.drawRect(left, zero - dp(1), right, zero + dp(1), p);

        // sotto: dall'accensione · media
        if (!showFoot) return;
        float avg = log.average();
        String foot = Float.isNaN(avg) ? L.s(R.string.chart_foot_wait)
                : L.f(R.string.chart_foot, String.format(L.locale(), "%.1f", avg));
        p.setColor(t.sub);
        p.setTextSize(txt);
        cv.drawText(foot, left, h - dp(6), p);
    }

    /** Linea a tratti continui (dove l'auto era ferma il tratto si interrompe), riempimenti chiusi sullo zero. */
    private void build(float left, float right, float top, float bottom, float zero) {
        line.reset();
        regen.reset();
        use.reset();
        int n = log.count();
        float step = (right - left) / (ConsumptionLog.POINTS - 1), px = 0;
        boolean drawing = false;
        for (int i = 0; i < n; i++) {
            float v = log.value(i);
            if (Float.isNaN(v)) {
                if (drawing) {
                    regen.lineTo(px, zero);
                    use.lineTo(px, zero);
                }
                drawing = false;
                continue;
            }
            float x = right - (n - 1 - i) * step, y = ConsumptionLog.y(v, top, bottom);
            if (drawing) {
                line.lineTo(x, y);
                regen.lineTo(x, y);
                use.lineTo(x, y);
            } else {
                line.moveTo(x, y);
                regen.moveTo(x, zero);
                regen.lineTo(x, y);
                use.moveTo(x, zero);
                use.lineTo(x, y);
            }
            drawing = true;
            px = x;
        }
        if (drawing) {
            regen.lineTo(px, zero);
            use.lineTo(px, zero);
        }
    }
}
