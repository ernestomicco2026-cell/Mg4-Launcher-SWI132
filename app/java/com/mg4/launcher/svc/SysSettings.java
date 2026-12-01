package com.mg4.launcher.svc;

import android.content.Context;
import android.provider.Settings;

/**
 * 0.3.7 (SWI68 1.0.8 punto 6): luminosità dello schermo come la tendina di sistema SAIC.
 * <p>
 * Adattato alla SWI132: nel firmware R43 la SystemUI EH32 (com.android.systemui.controller.DisplayController) non usa
 * il servizio SettingsService della SWI68 ma direttamente Settings.System: setBrightness scrive "screen_brightness"
 * (0-255) e, se il cambio viene dall'utente con l'automatico acceso, mette "screen_brightness_mode" a 0;
 * setAutoBrightness scrive "screen_brightness_mode" 1/0. Qui si fa lo stesso (permesso WRITE_SETTINGS, già presente).
 * Chiamate leggere: si possono fare da qualunque thread.
 */
public final class SysSettings {
    private static final String BRIGHTNESS = Settings.System.SCREEN_BRIGHTNESS;          // "screen_brightness"
    private static final String MODE = Settings.System.SCREEN_BRIGHTNESS_MODE;           // "screen_brightness_mode"

    private static volatile Context app;

    private SysSettings() {}

    /** Ricorda il contesto (dal thread principale o di lavoro). Nessun servizio da collegare sulla SWI132. */
    public static void start(Context c) {
        if (app == null) app = c.getApplicationContext();
    }

    /** Luminosità 0-255, -1 se non leggibile. */
    public static int brightness() {
        Context c = app;
        if (c == null) return -1;
        try {
            return Settings.System.getInt(c.getContentResolver(), BRIGHTNESS, -1);
        } catch (Throwable e) {
            return -1;
        }
    }

    /** Come la tendina SAIC: la luminosità scelta a mano spegne la luminosità automatica. */
    public static void setBrightness(int v) throws Exception {
        Context c = app;
        if (c == null) throw new IllegalStateException("impostazioni non pronte");
        int x = Math.max(0, Math.min(255, v));
        Settings.System.putInt(c.getContentResolver(), BRIGHTNESS, x);
        if (autoBrightness() == 1) Settings.System.putInt(c.getContentResolver(), MODE, 0);
    }

    /** Luminosità automatica: 1 accesa, 0 spenta, -1 non leggibile. */
    public static int autoBrightness() {
        Context c = app;
        if (c == null) return -1;
        try {
            int m = Settings.System.getInt(c.getContentResolver(), MODE, -1);
            return m == 1 ? 1 : m == 0 ? 0 : -1;
        } catch (Throwable e) {
            return -1;
        }
    }

    public static void setAutoBrightness(boolean on) throws Exception {
        Context c = app;
        if (c == null) throw new IllegalStateException("impostazioni non pronte");
        Settings.System.putInt(c.getContentResolver(), MODE, on ? 1 : 0);
    }
}
