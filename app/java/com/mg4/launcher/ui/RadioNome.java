// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/**
 * 1.0.2 (aggiunta A, issue SWI69 #20): nome della stazione per il riquadro radio grande, senza Android (per le prove).
 * Stessa fonte del riquadro in basso (titolo e riga sotto della sorgente): nome RDS o del servizio DAB se c'è; se il
 * titolo è solo la frequenza ma la riga sotto ha un nome, quello; altrimenti la frequenza (FM/AM) o «DAB+».
 * Ritorna {nome, fonte}.
 */
public final class RadioNome {
    private RadioNome() {}

    /** «101.5 MHz», «FM 87.50», «87,5», «DAB+»: frequenza o banda, non un nome. */
    public static boolean isFreq(String s) {
        if (s == null) return true;
        String t = s.trim();
        return t.isEmpty() || t.matches("(?i)(FM|AM|DAB\\+?)?\\s*[0-9.,\\s]*(MHz|kHz)?");
    }

    public static String[] name(boolean dab, String title, String subtitle, String band, String freq, String unit) {
        if (!isFreq(title)) return new String[]{title.trim(), dab ? "DAB (servizio)" : "RDS"};
        if (!isFreq(subtitle)) return new String[]{subtitle.trim(), "riga sotto della sorgente"};
        if (dab) return new String[]{"DAB+", "DAB senza nome"};
        String f = freq == null ? "" : freq.trim();
        return new String[]{f.isEmpty() ? band : band + " " + f + (unit == null || unit.isEmpty() ? "" : " " + unit), "frequenza"};
    }
}
