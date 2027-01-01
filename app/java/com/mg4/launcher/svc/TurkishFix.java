// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.4 (punto 3, issue SWI68 #89): titoli della musica USB scritti con la codifica turca (Windows-1254) ma letti come
 * occidentale (Latin-1): «Çakýl Taþlarý» invece di «Çakıl Taşları». Senza Android (per le prove).
 * <p>
 * Si rimettono a posto sei lettere: ý→ı þ→ş ð→ğ Ý→İ Þ→Ş Ð→Ğ. Solo con la lingua turca (del launcher, o di Android
 * quando il launcher è su automatico) e solo per la USB: in islandese queste lettere sono giuste, la ý anche in ceco e
 * slovacco. Radio, Bluetooth, Android Auto e CarPlay non si toccano.
 */
public final class TurkishFix {
    private TurkishFix() {}

    /** La correzione vale per questa lingua (codice ISO, es. "tr")? */
    public static boolean active(String language) {
        return "tr".equals(language);
    }

    /** Testo corretto (o lo stesso oggetto se non c'è niente da cambiare); null resta null. */
    public static String fix(String s) {
        if (s == null || s.isEmpty()) return s;
        char[] c = null;
        for (int i = 0; i < s.length(); i++) {
            char r;
            switch (s.charAt(i)) {
                case '\u00FD': r = '\u0131'; break;   // ý → ı
                case '\u00FE': r = '\u015F'; break;   // þ → ş
                case '\u00F0': r = '\u011F'; break;   // ð → ğ
                case '\u00DD': r = '\u0130'; break;   // Ý → İ
                case '\u00DE': r = '\u015E'; break;   // Þ → Ş
                case '\u00D0': r = '\u011E'; break;   // Ð → Ğ
                default: continue;
            }
            if (c == null) c = s.toCharArray();
            c[i] = r;
        }
        return c == null ? s : new String(c);
    }

    /** Testo da mostrare: corretto solo se la lingua è il turco e la sorgente è una USB. */
    public static String show(String s, String language, boolean usb) {
        return usb && active(language) ? fix(s) : s;
    }
}
