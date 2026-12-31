// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 7, SWI69 #25): «Musica nella barra in basso: Sempre / Solo se non è già nella home» (di serie Sempre).
 * Con la seconda scelta, quando il pannello Media della home mostra già la musica, la barra non la mostra: niente spazio
 * vuoto, i tasti del clima già presenti si distribuiscono su tutta la larghezza (scelta di Ernesto del 28/12, nessun
 * comando nuovo). Senza Android.
 */
public final class BarMusicRule {
    private BarMusicRule() {}

    public static final String ALWAYS = "sempre", NOT_IN_HOME = "nonNellaHome";

    /**
     * La barra mostra la musica?
     *
     * @param barHasPlayer la barra ha il mini-player (non c'è con barra grande o comandi molto grandi, né con i
     *                     preferiti del telefono o le scorciatoie al suo posto)
     * @param mediaPanelShowsMusic il pannello di destra della home mostra la scheda Media
     */
    public static boolean showMusic(String option, boolean barHasPlayer, boolean mediaPanelShowsMusic) {
        if (!barHasPlayer) return false;
        return !NOT_IN_HOME.equals(option) || !mediaPanelShowsMusic;
    }

    /** I tasti del clima si allargano (spazi elastici accesi) quando il mini-player c'era ma ora è nascosto. */
    public static boolean spreadClimate(String option, boolean barHasPlayer, boolean mediaPanelShowsMusic) {
        return barHasPlayer && !showMusic(option, true, mediaPanelShowsMusic);
    }
}
