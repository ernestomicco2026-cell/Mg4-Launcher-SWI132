// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/** 1.0.5 (studio dei dati 4G): quando leggere la T-Box, cosa si può chiedere e come si scrive. Senza Android. */
public final class StudioDatiRegola {
    /** ITboxService, le sole letture permesse: pronto, collegato, segnale, tipo di rete. */
    public static final int PRONTO = 3, COLLEGATO = 4, CSQ = 8, WAN = 9;
    public static final long OGNI_MS = 5 * 60_000L;
    /** Riletture dall'accensione: servono a capire se segnale e rete arrivano tardi. */
    static final long[] DOPO_MS = {2 * 60_000L, 5 * 60_000L, 10 * 60_000L};

    private long ultima = Long.MIN_VALUE / 2;
    private int fatte;
    private final StringBuilder riletture = new StringBuilder();

    /** Solo queste letture: qualunque altro codice (apnAllowedRequest 6, isAgree 7…) viene rifiutato. */
    public static boolean permesso(int codice) {
        return codice == PRONTO || codice == COLLEGATO || codice == CSQ || codice == WAN;
    }

    /** Si legge adesso? ms dall'accensione. Solo con la home davanti: se non lo è si aspetta che torni. */
    public boolean tocca(long ms, boolean homeDavanti) {
        if (!homeDavanti) return false;
        boolean rilettura = fatte < DOPO_MS.length && ms >= DOPO_MS[fatte];
        if (!rilettura && ms - ultima < OGNI_MS) return false;
        while (fatte < DOPO_MS.length && ms >= DOPO_MS[fatte]) fatte++;
        daSegnare = rilettura;
        ultima = ms;
        return true;
    }

    private boolean daSegnare;

    /**
     * Esito della lettura appena fatta: dopo l'ultima rilettura ritorna «2 min 0/0, 5 min 0/0, 10 min 0/0» (segnale/rete),
     * una volta sola, anche se non è cambiato niente; se no null.
     */
    public String letto(long ms, int csq, int wan) {
        if (!daSegnare) return null;
        daSegnare = false;
        riletture.append(riletture.length() == 0 ? "" : ", ").append(ms / 60_000).append(" min ").append(csq).append('/').append(wan);
        return fatte == DOPO_MS.length ? riletture.toString() : null;
    }

    /** Segnale a fasce (scala CSQ dei modem: 0-31, 99 = non noto). */
    public static String segnale(int csq) {
        if (csq == 0) return "assente o non fornito (0)";
        if (csq < 0 || csq > 31) return "non noto";
        return csq < 10 ? "debole" : csq < 20 ? "medio" : "buono";
    }

    /** Tipo di rete (costanti CarTbox.WAN_STATUS_* del firmware SWI132 R43). */
    public static String rete(int wan) {
        switch (wan) {
            case 0: return "assente o non fornita (0)";
            case 1: return "solo voce";
            case 2: return "2G";
            case 3: return "3G";
            case 4: return "4G";
            default: return "valore " + wan;
        }
    }
}
