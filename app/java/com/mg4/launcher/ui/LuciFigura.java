// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/**
 * 1.0.2 (punto 3, issue SWI68 #78): luci sulla figura dell'auto, senza Android (per le prove).
 * Opzione «Luci e gomme» accesa = luci, frecce e stop visibili; spenta = niente (prima era al contrario: con l'opzione
 * spenta si vedevano i fari del disegno di base). La luce di stop è solo estetica, mai un comando o un'indicazione.
 * 1.0.2 (allineamento dei 4 launcher, punto comune 3, regola della SWI68): si accende recuperando oltre 2 kW (consumo
 * sotto −2 kW) e si spegne appena si torna sopra −1 kW, così non lampeggia.
 */
public final class LuciFigura {
    private LuciFigura() {}

    /** Niente luci sulla figura. */
    public static final int HIDDEN = -1;
    /** Stop: si accende a −2 kW o meno (recupero oltre 2 kW), si spegne sopra −1 kW. */
    public static final float STOP_ON_KW = -2f, STOP_OFF_KW = -1f;

    /**
     * Fari da disegnare: HIDDEN con l'opzione spenta; con l'opzione accesa 3 abbaglianti, 2 anabbaglianti, 1 posizione,
     * 0 spenti. Se le fonti distinte non si leggono ma i fari risultano accesi, almeno le luci di posizione.
     */
    public static int beam(boolean option, int lowBeam, int position, int highBeam, int headlights) {
        if (!option) return HIDDEN;
        if (highBeam == 1) return 3;
        if (lowBeam == 1) return 2;
        if (position == 1) return 1;
        return headlights == 1 ? 1 : 0;
    }

    /** Frecce sulla figura: solo con l'opzione accesa. */
    public static int lever(boolean option, int lever) {
        return option && lever > 0 ? lever : 0;
    }

    /** Luce di stop: opzione accesa e recupero; wasOn = acceso adesso (soglia di spegnimento −1 kW). */
    public static boolean stop(boolean option, float kw, boolean wasOn) {
        if (!option || Float.isNaN(kw)) return false;
        return kw <= STOP_ON_KW || wasOn && kw <= STOP_OFF_KW;
    }
}
