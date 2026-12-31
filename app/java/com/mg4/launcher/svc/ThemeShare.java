// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;

/**
 * 1.0.3 (punto 4, ALLEGATO 2): il launcher scrive il tema per le altre app MG4 in Settings.Global «mg4_tema»
 * (giorno / notte) a ogni cambio, oltre a UiModeManager; «» quando smette di decidere (officina, home MG tornata
 * predefinita, launcher disattivato o disinstallato). Regole in {@link ThemeKey}. Si scrive solo se il valore cambia.
 */
public final class ThemeShare {
    private ThemeShare() {}

    private static volatile String lastWritten;
    private static volatile String lastLine = "";

    /** Il launcher decide il tema adesso? (home predefinita attiva e niente officina) */
    static boolean deciding(Context c) {
        return HomeMode.active(c);
    }

    /** Dopo una decisione del tema (DayNight.syncSystem). */
    static void write(Context c, Boolean day, String why) {
        if (!StartGuard.unlocked(c)) return;
        put(c, ThemeKey.value(deciding(c), day), why);
    }

    /** Quando cambia chi decide (officina, interruttore): ricalcola con il tema attuale. */
    public static void write(Context c, String why) {
        if (!StartGuard.unlocked(c)) return;   // 1.0.3: il tema voluto sta nelle impostazioni (memoria CE)
        put(c, ThemeKey.value(deciding(c), DayNight.wantedDay(c)), why);
    }

    /** Disinstallazione: il launcher non decide più. */
    public static void clear(Context c, String why) {
        put(c, ThemeKey.NONE, why);
    }

    private static synchronized void put(Context c, String v, String why) {
        // 1.0.3: il valore dipende dalle impostazioni del launcher (memoria CE): si calcola e si scrive solo dopo lo sblocco
        if (!StartGuard.unlocked(c)) return;
        String now;
        try {
            now = android.provider.Settings.Global.getString(c.getContentResolver(), ThemeKey.KEY);
        } catch (Throwable e) {
            now = null;
        }
        boolean ok = true;
        if (!v.equals(now == null ? "" : now)) {
            try {
                ok = android.provider.Settings.Global.putString(c.getContentResolver(), ThemeKey.KEY, v);
            } catch (Throwable e) {
                ok = false;
            }
            Diag.put("tema.chiave", ThemeKey.KEY + " = «" + v + "» · " + why + (ok ? "" : " · scrittura NON riuscita"));
        }
        lastWritten = ok ? v : lastWritten;
        lastLine = (ok ? "✓ " : "✗ ") + "chiave " + ThemeKey.KEY + " = «" + v + "» · " + (v.isEmpty()
                ? "il launcher non decide ora (" + why + ")" : "uguale al tema deciso dal launcher") + " · meta-data mg4.tema_fonte = 1";
        Diag.put("verifica.tema", lastLine);
    }
}
