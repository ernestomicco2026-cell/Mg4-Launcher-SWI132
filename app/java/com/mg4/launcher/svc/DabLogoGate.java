// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 2, SWI68 #81): un logo trasmesso in DAB si salva solo se è sicuro. Senza Android (per le prove).
 * <ul>
 *   <li>la stazione ha il suo identificativo (SId): il logo è legato al servizio in onda;</li>
 *   <li>la stazione non è cambiata mentre arrivava;</li>
 *   <li>segnale buono: il servizio radio non dà la qualità del segnale, quindi (scelta di Ernesto del 28/12, uguale
 *       nelle 4 varianti) serve la stessa immagine letta due volte di fila, a distanza di almeno 1 s, con la stessa
 *       stazione. Con ricezione debole un'immagine di un'altra stazione del multiplex arriva per un attimo e si scarta.</li>
 * </ul>
 */
public final class DabLogoGate {
    public static final long MIN_GAP_MS = 1000;

    private String key = "";
    private long sid;
    private int art;
    private long firstAt;
    private boolean saved;

    /** Motivo dell'ultimo scarto (per il log), vuoto se l'ultima lettura non è stata scartata. */
    public String lastReason = "";

    /**
     * Nuova lettura dell'immagine della stazione.
     *
     * @return true una sola volta, quando l'immagine si può salvare
     */
    public synchronized boolean offer(String stationKey, long stationSid, int artId, long now) {
        if (artId == 0 || stationKey == null || stationKey.isEmpty()) {
            lastReason = "nessuna immagine";
            return false;
        }
        if (stationSid == 0) {
            reset(stationKey, stationSid, artId, now);
            lastReason = "stazione senza SId";
            return false;
        }
        if (!stationKey.equals(key) || stationSid != sid || artId != art) {
            boolean stationChanged = !stationKey.equals(key) && !key.isEmpty();
            reset(stationKey, stationSid, artId, now);
            lastReason = stationChanged ? "stazione cambiata, si riparte" : "prima lettura, si aspetta la seconda";
            return false;
        }
        if (saved) {
            lastReason = "";
            return false;
        }
        if (now - firstAt < MIN_GAP_MS) {
            lastReason = "seconda lettura troppo vicina";
            return false;
        }
        saved = true;
        lastReason = "";
        return true;
    }

    private void reset(String k, long s, int a, long now) {
        key = k;
        sid = s;
        art = a;
        firstAt = now;
        saved = false;
    }
}
