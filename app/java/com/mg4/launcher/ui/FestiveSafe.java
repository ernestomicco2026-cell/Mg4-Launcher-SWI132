// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/**
 * 1.0.3 (aggiunta finale, punto 1): regole per disegnare le decorazioni delle feste senza mai chiudere il launcher.
 * Senza Android (per le prove). Crash visto sulla SWI68 2.0.2 il 30/12 (Prova di Halloween): «radius must be > 0» in
 * RadialGradient dentro Festive.Bats.draw. Un raggio, una misura o una densità che non è un numero positivo = quel giro
 * non si disegna; un errore qualsiasi = decorazioni spente fino al prossimo avvio.
 */
public final class FestiveSafe {
    private FestiveSafe() {}

    /** Raggio (o misura) usabile per uno Shader: numero finito e maggiore di zero. */
    public static boolean ok(float v) {
        return v > 0 && !Float.isNaN(v) && !Float.isInfinite(v);
    }

    public static boolean ok(float a, float b) {
        return ok(a) && ok(b);
    }

    /**
     * Motivo per saltare il giro delle decorazioni animate (null = si disegna).
     *
     * @param w larghezza della home, h altezza, density densità dello schermo, rad raggio di pipistrelli e fuochi
     * @param freeSpots punti liberi trovati (0 = nessuna zona libera: niente pipistrelli/fuochi, ma nessun errore)
     */
    public static String skip(int w, int h, float density, float rad, int freeSpots) {
        if (w <= 0 || h <= 0) return "home non ancora misurata";
        if (!ok(density)) return "densità dello schermo non valida";
        if (!ok(rad)) return "raggio non valido";
        if (freeSpots <= 0) return "nessuna zona libera";
        return null;
    }

    /** Dopo un errore le decorazioni restano spente fino al prossimo avvio; la riga del log al massimo una al giorno. */
    public static boolean logToday(String lastDay, String today) {
        return today != null && !today.equals(lastDay);
    }
}
