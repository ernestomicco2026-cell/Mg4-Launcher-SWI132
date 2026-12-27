// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.HashMap;
import java.util.Map;

/**
 * Letture «tenute» dopo un tocco: per qualche secondo il pulsante mostra il valore voluto finché l'auto non lo conferma.
 * 1.0.2 (allineamento dei 4 launcher, punto comune 1, trovato dalla SWI133): la chiave è SERVIZIO + CODICE, mai il solo
 * codice. Con il solo codice, numeri uguali di servizi diversi si mescolavano (sulla SWI68 il 77 dei cartelli e il 77 del
 * sedile del guidatore). Senza Android (per le prove).
 */
public final class HoldMap {
    private final Map<String, long[]> holds = new HashMap<>();   // "servizio#codice" -> {valore, scadenza}
    private final long holdMs;

    public HoldMap(long holdMs) {
        this.holdMs = holdMs;
    }

    public static String key(String svc, int code) {
        return svc + "#" + code;
    }

    /** Valore da mostrare: quello tenuto finché non scade o finché l'auto non legge lo stesso valore. */
    public synchronized int held(String svc, int code, int read, long now) {
        String k = key(svc, code);
        long[] h = holds.get(k);
        if (h == null) return read;
        if (now < h[1] && read != h[0]) return (int) h[0];
        holds.remove(k);
        return read;
    }

    public synchronized int predicted(String svc, int code, int fallback, long now) {
        long[] h = holds.get(key(svc, code));
        return h != null && now < h[1] ? (int) h[0] : fallback;
    }

    public synchronized void hold(String svc, int code, int value, long now) {
        holds.put(key(svc, code), new long[]{value, now + holdMs});
    }

    public synchronized void unhold(String svc, int code) {
        holds.remove(key(svc, code));
    }
}
