// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/**
 * Giro del tasto «Direzione aria» del menu Clima, senza Android (per le prove). Modi SAIC: 0 viso, 1 viso+piedi,
 * 2 piedi, 3 parabrezza+piedi, 4 solo parabrezza (stesso valore di MG4 Clima, SET_DIRECTION 4).
 * 1.0.2 (aggiunta C): «Solo parabrezza» entra nel giro; se l'auto non accetta il 4 (la rilettura non torna) esce dal giro.
 */
public final class ClimaGiro {
    private ClimaGiro() {}

    public static int next(int mode, boolean windscreenOk) {
        switch (mode) {
            case 0: return 1;
            case 1: return 2;
            case 2: return 3;
            case 3: return windscreenOk ? 4 : 0;
            default: return 0;
        }
    }

    /** Modi del giro, per verifica.direzioneAria. */
    public static String giro(boolean windscreenOk) {
        return "viso → viso+piedi → piedi → parabrezza+piedi" + (windscreenOk ? " → solo parabrezza" : " (solo parabrezza non accettato dall'auto)");
    }
}
