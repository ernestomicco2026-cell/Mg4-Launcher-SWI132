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

    /**
     * 1.0.5: la stazione in onda è questa? DAB dal sid (0 = non noto, mai uguale), FM e AM dalla frequenza.
     */
    public static boolean same(boolean dabA, int khzA, long sidA, boolean dabB, int khzB, long sidB) {
        if (dabA != dabB) return false;
        return dabA ? sidA != 0 && sidA == sidB : khzA == khzB;
    }

    /**
     * 1.0.5: preferita che la levetta deve sintonizzare, o -1 se non ce n'è una diversa da quella in onda (nessuna
     * preferita, oppure l'unica è già in onda): in quel caso si scorre l'elenco delle stazioni.
     */
    public static int target(int count, int current, boolean forward) {
        int t = next(count, current, forward);
        return t == current ? -1 : t;
    }

    /** 1.0.5: «2 → 3 di 5» per verifica.levetta (solo numeri, mai i nomi). */
    public static String text(int count, int current, int target) {
        return (current < 0 ? "non preferita" : String.valueOf(current + 1)) + " → " + (target + 1) + " di " + count;
    }
}
