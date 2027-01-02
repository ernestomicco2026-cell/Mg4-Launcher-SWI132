// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.2 (aggiunta F): «Levetta: solo stazioni preferite», senza Android (per le prove). Avanti/indietro passano alla
 * preferita successiva/precedente, in giro; se la stazione in onda non è tra le preferite si va alla prima.
 */
public final class FavCycle {
    private FavCycle() {}

    /** Indice della preferita da sintonizzare, o -1 senza preferite. current = indice in onda, -1 se non è preferita. */
    public static int next(int count, int current, boolean forward) {
        if (count <= 0) return -1;
        if (current < 0 || current >= count) return 0;
        return forward ? (current + 1) % count : (current - 1 + count) % count;
    }
}
