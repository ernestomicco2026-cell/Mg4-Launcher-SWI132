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
     * Fari da disegnare: HIDDEN con l'opzione spenta; con l'opzione accesa 3 abbaglianti, 2 fari accesi, 0 spenti.
     * <p>
     * 1.0.4 (punto 6, issue SWI68 #92): l'auto NON distingue luci di posizione e anabbaglianti. In tutti i log delle 4
     * varianti «anabbaglianti» e leva valgono sempre 0, anche di notte in marcia; cambia solo la posizione, che vale 3
     * con le luci accese. Fino alla 1.0.3 quel 3 diventava il livello 1 («posizione») e i fari non si vedevano mai.
     * Ora luci accese (posizione 3, oppure anabbaglianti, oppure leva su acceso) = livello 2, fari disegnati.
     * Il livello 1 NON si usa più per questo dato: non tornare indietro.
     */
    public static int beam(boolean option, int lowBeam, int position, int highBeam, int headlights) {
        if (!option) return HIDDEN;
        if (highBeam == 1) return 3;
        return lightsOn(lowBeam, position, headlights) ? 2 : 0;
    }

    /** 1.0.4: il launcher considera le luci accese (posizione 3 = 1 qui, anabbaglianti o leva su acceso). */
    public static boolean lightsOn(int lowBeam, int position, int headlights) {
        return position == 1 || lowBeam == 1 || headlights == 1;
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
