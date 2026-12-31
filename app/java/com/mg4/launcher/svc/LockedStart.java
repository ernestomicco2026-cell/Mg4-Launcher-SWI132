// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (aggiunta «avvio prima dello sblocco», per non ripetere il crash della SWI68 2.0.2): regole dell'officina comune
 * con l'utente non ancora sbloccato, senza Android (per le prove).
 * <p>
 * Prima dello sblocco le preferenze stanno nella memoria cifrata (CE) e aprirle manda il launcher in crash. Quindi: con
 * l'utente bloccato si registra SOLO l'osservatore di Settings.Global; se scatta, non si legge niente (si conta e si
 * rimanda); allo sblocco, una sola volta, passaggio dalla vecchia officina e primo controllo completo.
 */
public final class LockedStart {
    private long connectedAt = -1, unlockedAt = -1;
    private int observerLocked, deferred;
    private boolean full, connectedLocked;

    /** Servizio collegato (o primo avvio del controllo). true = si può fare subito il controllo completo. */
    public synchronized boolean connected(boolean unlocked, long now) {
        if (connectedAt < 0) connectedAt = now;
        if (unlocked) return !full;
        if (!connectedLocked) {
            connectedLocked = true;
            deferred += 2;   // passaggio dalla vecchia officina + primo controllo
        }
        return false;
    }

    /**
     * L'osservatore della chiave comune è scattato. true = si può leggere tutto (sbloccato e controllo completo già
     * fatto); false = si rimanda (bloccato) o prima serve il controllo completo (vedi {@link #needFull()}).
     */
    public synchronized boolean observer(boolean unlocked) {
        if (!unlocked) {
            observerLocked++;
            deferred++;
            return false;
        }
        return full;
    }

    /** Serve ancora il controllo completo (passaggio + primo controllo)? */
    public synchronized boolean needFull() {
        return !full;
    }

    /** Sblocco arrivato: true una sola volta, quando si fanno passaggio e primo controllo. */
    public synchronized boolean unlocked(long now) {
        if (full) return false;
        full = true;
        unlockedAt = now;
        return true;
    }

    public synchronized int deferred() {
        return deferred;
    }

    /** Riga di verifica.avvioBloccato. */
    public synchronized String report() {
        if (!connectedLocked)
            return "✓ servizio collegato con l'utente già sbloccato: nessun accesso da rimandare";
        String wait = unlockedAt >= 0 && connectedAt >= 0
                ? String.format(java.util.Locale.US, "%.1f s", (unlockedAt - connectedAt) / 1000.0) : "non ancora arrivato";
        return "✓ accessi rimandati allo sblocco: " + deferred + " (passaggio dalla vecchia officina, primo controllo"
                + (observerLocked > 0 ? ", osservatore dell'officina scattato " + observerLocked + " volte" : "")
                + ") · sblocco dopo " + wait + " · preferenze lette prima dello sblocco: 0";
    }
}
