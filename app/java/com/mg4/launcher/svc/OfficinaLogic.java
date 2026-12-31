// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 4, ALLEGATO 1, regola comune di tutte le app MG4): officina comune, senza Android (per le prove).
 * Contratto: Settings.Global «mg4_officina_fino» = fine in millisecondi UTC scritta come testo (vuota, «0», non numerica o
 * già passata = spenta) e «mg4_officina_da» = pacchetto dell'app che l'ha accesa (solo per i log).
 */
public final class OfficinaLogic {
    private OfficinaLogic() {}

    public static final String KEY_UNTIL = "mg4_officina_fino";
    public static final String KEY_FROM = "mg4_officina_da";
    public static final String META = "mg4.officina_comune";
    public static final int[] DAYS = {1, 3, 7};

    /** Fine dell'officina in ms, 0 se spenta (vuota, 0, testo, passata). */
    public static long until(String value, long now) {
        if (value == null) return 0;
        String v = value.trim();
        if (v.isEmpty()) return 0;
        long t;
        try {
            t = Long.parseLong(v);
        } catch (NumberFormatException e) {
            return 0;
        }
        return t > now ? t : 0;
    }

    public static boolean active(String value, long now) {
        return until(value, now) > 0;
    }

    /** Valore da scrivere per accendere l'officina per alcuni giorni. */
    public static String startValue(long now, int days) {
        return String.valueOf(now + days * 24L * 60 * 60 * 1000);
    }

    /** Valore di «Termina». */
    public static final String END_VALUE = "0";

    /**
     * Passaggio dalla vecchia officina del launcher: se era attiva, la sua fine si scrive nella chiave comune solo se è
     * più lontana di quella già scritta. Restituisce il valore da scrivere, oppure null se non si scrive niente.
     */
    public static String migrate(long localUntil, String commonValue, long now) {
        if (localUntil <= now) return null;
        long common = until(commonValue, now);
        return localUntil > common ? String.valueOf(localUntil) : null;
    }

    /** Riga del log al cambio di stato. */
    public static String stateLine(boolean on, long until, String from, boolean expired, String dateText) {
        String f = from == null || from.isEmpty() ? "app sconosciuta" : from;
        if (on) return "accesa da " + f + " fino al " + dateText;
        return expired ? "spenta (scaduta)" : "spenta (Termina da " + f + ")";
    }
}
