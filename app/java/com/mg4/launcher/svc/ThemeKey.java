// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 4, ALLEGATO 2, regola comune): il tema deciso dal launcher per le altre app MG4. Senza Android.
 * Settings.Global «mg4_tema» = «giorno» o «notte» a ogni cambio; «» quando il launcher smette di decidere (officina, home
 * MG tornata predefinita, launcher disattivato o disinstallato). Meta-data del manifest: mg4.tema_fonte = 1.
 */
public final class ThemeKey {
    private ThemeKey() {}

    public static final String KEY = "mg4_tema";
    public static final String DAY = "giorno", NIGHT = "notte", NONE = "";

    /**
     * Valore da scrivere.
     *
     * @param deciding il launcher decide il tema (home predefinita attiva, niente officina)
     * @param day tema deciso (null = non ancora deciso)
     */
    public static String value(boolean deciding, Boolean day) {
        if (!deciding || day == null) return NONE;
        return day ? DAY : NIGHT;
    }

    /** Come le altre app leggono la chiave: true giorno, false notte, null = launcher assente (segue il sistema). */
    public static Boolean read(String v) {
        if (DAY.equals(v)) return Boolean.TRUE;
        if (NIGHT.equals(v)) return Boolean.FALSE;
        return null;
    }
}
