// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.2 (aggiunta I, issue SWI68 #80): temperature delle gomme che sparivano appena l'auto partiva. In marcia il
 * launcher non fa letture nuove (scelta della 0.5.5) e prima svuotava i valori; ora tiene l'ultimo valido finché non ha
 * più di 10 minuti, anche se una lettura in P arriva non valida. Senza Android (per le prove).
 */
public final class TyreTempHold {
    public static final long MAX_AGE_MS = 10 * 60_000L;
    public static final String SHOWN = "visibili", LAST = "ultimo valido", NONE = "non disponibili";

    private final float[] last = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
    private long lastAt = -1;
    private String state = NONE;

    /** reading = 4 valori letti adesso (NaN = non valido), null = nessuna lettura (in marcia). Scrive in out. */
    public String update(float[] reading, long now, float[] out) {
        boolean valid = false;
        if (reading != null) for (float f : reading) if (!Float.isNaN(f)) valid = true;
        if (valid) {
            System.arraycopy(reading, 0, last, 0, 4);
            lastAt = now;
            System.arraycopy(reading, 0, out, 0, 4);
            return state = SHOWN;
        }
        if (lastAt >= 0 && now - lastAt <= MAX_AGE_MS) {
            System.arraycopy(last, 0, out, 0, 4);
            return state = LAST;
        }
        java.util.Arrays.fill(out, Float.NaN);
        return state = NONE;
    }

    public String state() {
        return state;
    }

    public long ageMs(long now) {
        return lastAt < 0 ? -1 : now - lastAt;
    }
}
