// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 2): controlli che segnavano ✗ per sbaglio appena accesa l'auto (verifica.radioNome, verifica.tasti):
 * partivano con la radio non ancora in onda e l'orologio al 01/01. Ora aspettano che la condizione sia pronta; se non
 * succede entro 2 minuti scrivono «non controllato», mai ✗. Senza Android (per le prove).
 */
public final class CheckGate {
    private CheckGate() {}

    public static final long LIMIT_MS = 2 * 60_000L;
    /** Prima data valida: prima di questa l'orologio dell'auto non è ancora stato messo a posto. */
    public static final long CLOCK_OK_FROM = 1735689600000L;   // 01/01/2025 00:00 UTC

    public static boolean clockOk(long wallMs) {
        return wallMs >= CLOCK_OK_FROM;
    }

    public static final int WAIT = 0, CHECK = 1, SKIP = 2;

    /** CHECK se si può controllare ora, WAIT se si aspetta ancora, SKIP se sono passati 2 minuti senza condizione. */
    public static int decide(boolean ready, long sinceStartMs) {
        if (ready) return CHECK;
        return sinceStartMs >= LIMIT_MS ? SKIP : WAIT;
    }

    /** Riga «non controllato» con il motivo. */
    public static String notChecked(String why) {
        return "— non controllato: " + why + " entro 2 minuti dall'avvio";
    }
}
