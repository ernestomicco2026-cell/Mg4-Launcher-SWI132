// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Piccoli costruttori di viste: tutta l'interfaccia è creata da codice. */
public final class Ui {
    private Ui() {}

    public static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    public static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    public static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    /** Dimensione dei comandi toccabili: 1 Normale, 1,15 Grande, 1,3 Molto grande. */
    public static float K = 1f;

    /** Misura di un comando toccabile (dp × K). */
    public static int tp(Context c, float v) {
        return dp(c, v * K);
    }

    /** Testo scritto su un comando toccabile (sp × K). */
    public static float ts(float sp) {
        return sp * K;
    }

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** Sfondo con effetto pressione (ripple) dentro una forma arrotondata. */
    public static Drawable pressable(Context c, int color, float radiusDp, Theme t) {
        int r = dp(c, radiusDp);
        int ripple = t.day ? 0x22000000 : 0x33FFFFFF;
        return new RippleDrawable(ColorStateList.valueOf(ripple), Color.alpha(color) == 0 ? null : round(color, r), round(Color.WHITE, r));
    }

    public static TextView text(Context c, String s, float sizeSp, int color, Typeface tf) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTextColor(color);
        tv.setTypeface(tf);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    public static TextView oneLine(TextView tv) {
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    public static ImageView icon(Context c, int res, int color, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return iv;
    }

    /** Pulsante-icona tondo o arrotondato, area di tocco ≥ 56 px. */
    public static FrameLayout iconButton(Context c, Theme t, int res, int iconColor, int bgColor, int sizeDp, int iconDp,
                                         float radiusDp, String description, View.OnClickListener click) {
        sizeDp = Math.round(sizeDp * K);
        iconDp = Math.round(iconDp * K);
        radiusDp = radiusDp * K;
        FrameLayout f = new FrameLayout(c);
        f.setBackground(pressable(c, bgColor, radiusDp, t));
        f.setContentDescription(description);
        ImageView iv = icon(c, res, iconColor, iconDp);
        f.addView(iv, new FrameLayout.LayoutParams(dp(c, iconDp), dp(c, iconDp), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        f.setClickable(true);
        f.setOnClickListener(click);
        return f;
    }

    // ---- 1.0.1 (regola comune «X e ingranaggio», 19/12) -----------------------------------------------------------

    /** Tasti della regola: tasto → {nome, misura, icona} (dp prima della scala dei comandi), per verifica.tasti. */
    private static final java.util.Map<View, Object[]> KEYS = new java.util.WeakHashMap<>();

    /**
     * Tasto grande (schermata principale): riquadro 72, angoli 22, fondo «chip», icona 40×40 colore «sub» (ingranaggio
     * ic_gear del launcher, viewport 24, tratto 1.8). Effetto alla pressione come gli altri tasti.
     */
    public static FrameLayout bigKey(Context c, Theme t, int res, String name, String description, View.OnClickListener click) {
        FrameLayout f = iconButton(c, t, res, t.sub, t.chip, 72, 40, 22, description, click);
        synchronized (KEYS) {
            KEYS.put(f, new Object[]{name, 72, 40, true});
        }
        return f;
    }

    /** Tasto grande a misura fissa (senza la scala dei comandi), per le righe di altezza fissa come la tendina. */
    public static FrameLayout bigKeyFixed(Context c, Theme t, int res, String name, String description, View.OnClickListener click) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(pressable(c, t.chip, 22, t));
        f.setContentDescription(description);
        f.addView(icon(c, res, t.sub, 40), new FrameLayout.LayoutParams(dp(c, 40), dp(c, 40), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 72), dp(c, 72)));
        f.setClickable(true);
        f.setOnClickListener(click);
        synchronized (KEYS) {
            KEYS.put(f, new Object[]{name, 72, 40, false});
        }
        return f;
    }

    /** Tasto piccolo (impostazioni, pannelli, finestre): cerchio 64, fondo «chip», ic_close del launcher da 30 colore «text». */
    public static FrameLayout smallClose(Context c, Theme t, String name, String description, View.OnClickListener click) {
        FrameLayout f = iconButton(c, t, com.mg4.launcher.R.drawable.ic_close, t.text, t.chip, 64, 30, 32, description, click);
        synchronized (KEYS) {
            KEYS.put(f, new Object[]{name, 64, 30, true});
        }
        return f;
    }

    /**
     * Riga verifica.tasti: per ogni tasto della regola visibile, misura vera del riquadro e dell'icona rispetto alla regola.
     * ✓ se tutti coincidono, ✗ con il motivo.
     */
    public static String checkKeys(Context c) {
        StringBuilder ok = new StringBuilder(), bad = new StringBuilder(), skipped = new StringBuilder();
        synchronized (KEYS) {
            for (java.util.Map.Entry<View, Object[]> e : KEYS.entrySet()) {
                View v = e.getKey();
                // 1.0.2 (aggiunta O): solo le viste davvero a schermo (l'elenco app chiuso misurava 0×0 e dava un falso ✗)
                if (v == null || !v.isAttachedToWindow() || !v.isShown() || v.getWidth() == 0) {
                    if (v != null) skipped.append(skipped.length() == 0 ? "" : ", ").append(e.getValue()[0]);
                    continue;
                }
                Object[] k = e.getValue();
                float sc = Boolean.TRUE.equals(k[3]) ? K : 1f;
                int want = dp(c, Math.round((Integer) k[1] * sc)), wantIcon = dp(c, Math.round((Integer) k[2] * sc));
                View ic = v instanceof android.view.ViewGroup && ((android.view.ViewGroup) v).getChildCount() > 0 ? ((android.view.ViewGroup) v).getChildAt(0) : null;
                int icw = ic == null ? -1 : ic.getWidth();
                String item = k[0] + " " + v.getWidth() + "×" + v.getHeight() + " icona " + icw;
                if (v.getWidth() == want && v.getHeight() == want && icw == wantIcon) ok.append(ok.length() == 0 ? "" : ", ").append(item);
                else bad.append(bad.length() == 0 ? "" : ", ").append(item).append(" (regola ").append(want).append(" e ").append(wantIcon).append(')');
            }
        }
        if (ok.length() == 0 && bad.length() == 0) return null;
        return (bad.length() == 0 ? "✓ " : "✗ ") + (ok.length() == 0 ? "" : "giusti: " + ok) + (bad.length() == 0 ? "" : (ok.length() == 0 ? "" : " · ") + "diversi: " + bad)
                + (skipped.length() == 0 ? "" : " · non controllati ora (non a schermo): " + skipped)
                + " · " + com.mg4.launcher.svc.WheelKeys.pressText();
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpWeight(int w, int h, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.weight = weight;
        return p;
    }

    public static <T extends ViewGroup.MarginLayoutParams> T margins(T p, int l, int t, int r, int b) {
        p.setMargins(l, t, r, b);
        return p;
    }

    public static View spacer(Context c) {
        View v = new View(c);
        v.setLayoutParams(lpWeight(0, 1, 1f));
        return v;
    }

    public static View divider(Context c, int color, int heightDp) {
        View v = new View(c);
        v.setBackgroundColor(color);
        v.setLayoutParams(margins(new LinearLayout.LayoutParams(dp(c, 1), dp(c, heightDp)), dp(c, 6), 0, dp(c, 6), 0));
        return v;
    }
}
