// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.1 (punto 7b, log del 19/12): per controllo.homeRadio, quando due letture sono la stessa stazione. Senza Android
 * (provabile a parte). Una stazione si scrive come «banda|kHz|sid|nome»:
 * <ul>
 *   <li>FM/AM: con la frequenza nota conta solo la frequenza. Il nome RDS che arriva dopo (fm_8760fm → fm_easyrock, stessa
 *   87,6) non è un cambio di stazione.</li>
 *   <li>DAB: con i due identificativi del servizio (sid) noti conta il sid; se uno dei due non è ancora noto conta il
 *   nome; se manca anche quello è solo l'identificativo che si aggiorna (non è un cambio).</li>
 *   <li>Banda diversa: cambio vero.</li>
 * </ul>
 */
public final class StationCompare {
    /** Come MediaClient.BAND_DAB (qui ripetuto per provare la classe senza Android). */
    public static final int BAND_DAB = 4;

    private StationCompare() {}

    /** Nome normalizzato come StationLogos.norm: minuscole, solo lettere e cifre, senza accenti. */
    static String norm(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    public static String token(int band, int khz, long sid, String name) {
        return band + "|" + Math.max(0, khz) + "|" + Math.max(0, sid) + "|" + norm(name);
    }

    /** true se a e b sono la stessa stazione (token di {@link #token}). */
    public static boolean same(String a, String b) {
        if (a == null || b == null) return true;
        if (a.equals(b)) return true;
        String[] x = a.split("\\|", -1), y = b.split("\\|", -1);
        if (x.length < 4 || y.length < 4) return a.equals(b);
        if (!x[0].equals(y[0])) return false;
        boolean dab = String.valueOf(BAND_DAB).equals(x[0]);
        if (!dab) {
            long ka = parse(x[1]), kb = parse(y[1]);
            if (ka > 0 && kb > 0) return ka == kb;
            return x[3].isEmpty() || y[3].isEmpty() || x[3].equals(y[3]);
        }
        long sa = parse(x[2]), sb = parse(y[2]);
        if (sa > 0 && sb > 0) return sa == sb;
        if (!x[3].isEmpty() && !y[3].isEmpty()) return x[3].equals(y[3]);
        return true;   // identificativo che si aggiorna: non è un cambio di servizio
    }

    private static long parse(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
