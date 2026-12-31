// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 8): tocchi vicini nel menu Clima. Dai log del 25/12: regolando il sedile del passeggero con tocchi veloci
 * un tocco è finito sul tasto del volante e l'ha spento. Un tocco su volante o sedili che arriva entro 400 ms da un tocco
 * su un ALTRO di questi tasti si ignora; i tocchi ripetuti sullo stesso tasto funzionano. Senza Android.
 */
public final class TouchGuard {
    public static final long WINDOW_MS = 400;

    private String lastKey = "";
    private long lastAt;

    /** true se il tocco vale, false se va ignorato. Solo i tocchi validi diventano «l'ultimo tocco». */
    public synchronized boolean accept(String key, long now) {
        boolean ignore = !lastKey.isEmpty() && !lastKey.equals(key) && lastAt > 0 && now - lastAt >= 0 && now - lastAt < WINDOW_MS;
        if (ignore) return false;
        lastKey = key;
        lastAt = now;
        return true;
    }

    public synchronized String lastKey() {
        return lastKey;
    }
}
