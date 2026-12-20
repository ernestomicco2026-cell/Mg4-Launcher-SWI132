// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import android.content.Context;

/** Colori del launcher (stessi valori del mockup approvato). */
public final class Theme {
    public final boolean day;
    public final int bg, panel, text, sub, track, chip, battery, accent, onAccent, overlay, map, road, roadMinor, glow, shadow;
    /** Palette MG4: caldo FF7A3D in entrambi i temi; freddo (solo raffreddamento/A-C) 0B6BCB giorno / 4FB3FF notte. */
    public final int warm, cold;

    private Theme(boolean day) {
        this.day = day;
        if (day) {
            bg = 0xFFE6E8EB; panel = 0xFFFFFFFF; text = 0xFF111318; sub = 0xFF555C66; track = 0xFFE1E4E8;
            chip = 0xFFF1F3F5; battery = 0xFF1E9E5A; overlay = 0xEBFFFFFF; map = 0xFFEEF0F2; road = 0xFFFFFFFF;
            roadMinor = 0xFFE2E5E9; glow = 0xFFC9D3E0; shadow = 0x1A000000;
        } else {
            bg = 0xFF0A0B0D; panel = 0xFF15171B; text = 0xFFF2F3F5; sub = 0xFF9BA1A9; track = 0xFF262A30;
            chip = 0xFF1E2126; battery = 0xFF34C77B; overlay = 0xEB15171B; map = 0xFF1A1D22; road = 0xFF2A2E35;
            roadMinor = 0xFF22252B; glow = 0xFF1F2A3A; shadow = 0x8C000000;
        }
        // nessun colore d'accento: pulsanti e icone usano lo stesso colore del testo
        accent = text;
        warm = 0xFFFF7A3D;
        cold = day ? 0xFF0B6BCB : 0xFF4FB3FF;
        onAccent = luminance(accent) > 0.6 ? 0xFF111318 : 0xFFFFFFFF;
    }

    /**
     * 1.3.0 (punto 4): colori SOLO per le icone del meteo (decisione di Ernesto): giallo del sole, grigi delle nuvole,
     * blu della neve. Il resto del launcher resta sulla palette MG4 di sempre; arancione e blu sono quelli della palette.
     */
    public static final class Meteo {
        public static final int SUN = 0xFFFFB020, MOON = 0xFFCBD3E1, CLOUD = 0xFFB8C0CA, CLOUD_DARK = 0xFF8A99A6,
                RAIN = 0xFF4FB3FF, SNOW = 0xFF7AD3FF, FOG = 0xFF9AA2AA, WIND = 0xFF7AB9E2, FROST = 0xFF4FB3FF, HOT = 0xFFFF7A3D;

        private Meteo() {}
    }

    /** 0.4.0: ultimo tema applicato e quando è cambiato (per la diagnostica tema.stato). */
    private static Boolean lastDay;
    private static String lastChange = "—";

    /**
     * 0.3.1: in automatico decide la catena di DayNight (uiMode solo se cambia, fari vicino a tramonto/alba, alba e
     * tramonto calcolati); la scelta manuale ha sempre la precedenza.
     */
    public static Theme resolve(Context c, Prefs p) {
        String mode = p.themeMode();
        boolean day;
        String choice;
        if (Prefs.THEME_DAY.equals(mode)) {
            day = true;
            choice = "scelta Giorno";
        } else if (Prefs.THEME_NIGHT.equals(mode)) {
            day = false;
            choice = "scelta Notte";
        } else {
            day = com.mg4.launcher.svc.DayNight.isDay(c);
            choice = "automatico";
        }
        if (lastDay == null || lastDay != day) {
            lastChange = new java.text.SimpleDateFormat("dd/MM HH:mm:ss", java.util.Locale.US).format(new java.util.Date());
            lastDay = day;
        }
        report(c, choice, day);
        return new Theme(day);
    }

    /** Diagnostica tema.stato e tema.candidati (formato comune alle quattro versioni). */
    public static void report(Context c, String choice, boolean day) {
        com.mg4.launcher.svc.Diag.put("tema.stato", choice + " · " + com.mg4.launcher.svc.DayNight.status() + " · applicato "
                + (day ? "giorno" : "notte") + " · tema cambiato il " + lastChange);
        com.mg4.launcher.svc.Diag.putQuiet("tema.candidati", com.mg4.launcher.svc.DayNight.candidates(c));
    }

    /** 0.3.7 (SWI68 1.0.8): tema attuale per le finestre sopra le altre app (gesti, menu rapido, tendina), senza riga di log. */
    public static Theme current(Context c, Prefs p) {
        return new Theme(wouldBeDay(c, p));
    }

    /**
     * 1.4.4 (punto 9, dalla SWI133 0.6.3 e SWI132 0.6.4): icona dell'app per il tema (regola di Ernesto per tutte le app
     * MG4): chiara di giorno, scura di notte. android:icon nel manifest resta la scura; la chiara si trova anche con il
     * meta-data mg4.icona_giorno (Store e launcher).
     */
    public static int appIcon(boolean day) {
        return day ? com.mg4.launcher.R.drawable.ic_launcher_giorno : com.mg4.launcher.R.drawable.ic_launcher;
    }

    /** Tema che si applicherebbe adesso (per ricontrollare al ritorno nel launcher e ogni 10 s). */
    public static boolean wouldBeDay(Context c, Prefs p) {
        String mode = p.themeMode();
        if (Prefs.THEME_DAY.equals(mode)) return true;
        if (Prefs.THEME_NIGHT.equals(mode)) return false;
        return com.mg4.launcher.svc.DayNight.isDay(c);
    }

    private static double luminance(int c) {
        return (0.299 * ((c >> 16) & 0xFF) + 0.587 * ((c >> 8) & 0xFF) + 0.114 * (c & 0xFF)) / 255.0;
    }
}
