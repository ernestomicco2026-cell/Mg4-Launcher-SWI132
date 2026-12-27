// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/**
 * 1.0.2 (aggiunta M): app nel riquadro mappe (es. ABRP) che si blocca. Su Android 9 una sola attività alla volta è
 * «in primo piano» (resumed): con il launcher davanti l'app nello schermo virtuale va in pausa e molte app smettono di
 * disegnare. In marcia la mappa cambia di continuo, quindi un fotogramma fermo da più di 20 s in marcia vuol dire app
 * bloccata: si riporta davanti sul suo schermo, senza riaprirla. Senza Android (per le prove).
 */
public final class TileFreeze {
    public static final long FROZEN_MS = 20_000, MIN_KMH = 5;

    private TileFreeze() {
    }

    /** In marcia: velocità letta e almeno 5 km/h. */
    public static boolean moving(float kmh) {
        return !Float.isNaN(kmh) && kmh >= MIN_KMH;
    }

    /**
     * Va ripresa adesso? Fotogramma fermo (dall'ultimo fotogramma, o dall'avvio se non ne è mai arrivato uno) da più di
     * 20 s, in marcia, e abbastanza tempo dopo l'ultima ripresa: 20 s, poi il doppio a ogni ripresa di fila che non è
     * servita (40, 80, 160 s), al massimo 3 minuti, così il launcher non cede il fuoco all'app ogni 20 s.
     *
     * @param consecutive riprese di fila senza che l'app abbia ripreso a disegnare per almeno un minuto
     */
    public static boolean needsRevive(long now, long lastFrame, long started, boolean moving, long lastRevive, int consecutive) {
        if (!moving || started < 0) return false;
        long since = now - Math.max(lastFrame, started);
        return since > FROZEN_MS && (lastRevive < 0 || now - lastRevive > gap(consecutive));
    }

    /** Attesa minima dopo una ripresa: 20 s × 2^(riprese di fila − 1), al massimo 3 minuti. */
    public static long gap(int consecutive) {
        int n = Math.max(0, Math.min(consecutive - 1, 4));
        return Math.min(MAX_GAP_MS, FROZEN_MS << n);
    }

    public static final long MAX_GAP_MS = 3 * 60_000L, HEALTHY_MS = 60_000;
}
