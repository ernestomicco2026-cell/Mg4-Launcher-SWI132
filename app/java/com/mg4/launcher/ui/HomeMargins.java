// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/**
 * 1.0.1 (punto 1d, SWI68 #74 e SWI133 #5): margini intorno ai riquadri della home, senza Android (provabile a parte).
 * Di serie bordo 20, tra i riquadri 16, sopra la barra 14; con «Margini ridotti» 8 · 10 · 8 (scelta di Ernesto,
 * uguale nelle 4 varianti). Misure in px a densità 1, come il resto della home.
 */
public final class HomeMargins {
    public static final int EDGE = 20, BETWEEN = 16, ABOVE_BAR = 14;
    public static final int EDGE_COMPACT = 8, BETWEEN_COMPACT = 10, ABOVE_BAR_COMPACT = 8;
    /** Larghezza fissa del riquadro dell'auto. */
    public static final int CAR_PANEL = 720;

    private HomeMargins() {}

    public static int edge(boolean compact) {
        return compact ? EDGE_COMPACT : EDGE;
    }

    public static int between(boolean compact) {
        return compact ? BETWEEN_COMPACT : BETWEEN;
    }

    public static int aboveBar(boolean compact) {
        return compact ? ABOVE_BAR_COMPACT : ABOVE_BAR;
    }

    /** Larghezza del pannello di destra (con l'auto visibile). */
    public static int rightWidth(int screenW, boolean compact) {
        return screenW - 2 * edge(compact) - CAR_PANEL - between(compact);
    }

    /** Altezza dei riquadri sopra la barra. */
    public static int topHeight(int screenH, int barH, boolean compact) {
        return screenH - 2 * edge(compact) - aboveBar(compact) - barH;
    }

    /** Riga verifica.margini: opzione e misure dei riquadri. */
    public static String describe(boolean compact, int screenW, int screenH, int barH) {
        return (compact ? "ridotti" : "normali") + " · bordo " + edge(compact) + " · tra i riquadri " + between(compact)
                + " · sopra la barra " + aboveBar(compact) + " · auto " + CAR_PANEL + "×" + topHeight(screenH, barH, compact)
                + " · destra " + rightWidth(screenW, compact) + "×" + topHeight(screenH, barH, compact);
    }
}
