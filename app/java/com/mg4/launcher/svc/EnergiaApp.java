// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;

/**
 * 1.0.1 (punto 3a, issue MG4-Energy #3 di rinoa78): se MG4 Energia (com.mg4.energia) è installata e sostituisce l'app
 * Energia originale, il launcher apre direttamente MG4 Energia (riquadro dell'auto, tasti, elenco app): niente
 * schermata SAIC che compare per un attimo. «Sostituisce» = il suo servizio di accessibilità (Guardiano, quello che
 * prende il posto dell'originale) è acceso (scelta di Ernesto del 20/12: la verifica interna di MG4 Energia il launcher
 * non la può leggere). Altrimenti si apre l'originale come prima. Riga verifica.energia a ogni apertura.
 */
public final class EnergiaApp {
    public static final String PKG = "com.mg4.energia";
    public static final String GUARD = PKG + "/" + PKG + ".Guardiano";

    private EnergiaApp() {}

    /** Intent di MG4 Energia se la sostituzione è attiva, altrimenti null; why[0] = motivo. */
    static Intent replacement(Context c, String[] why) {
        PackageManager pm = c.getPackageManager();
        try {
            ApplicationInfo ai = pm.getApplicationInfo(PKG, 0);
            if (!ai.enabled) {
                why[0] = "MG4 Energia disabilitata";
                return null;
            }
        } catch (PackageManager.NameNotFoundException e) {
            why[0] = "MG4 Energia non installata";
            return null;
        }
        if (!guardOn(c)) {
            why[0] = "MG4 Energia installata ma la sostituzione non è attiva (servizio di accessibilità spento)";
            return null;
        }
        Intent i = pm.getLaunchIntentForPackage(PKG);
        if (i == null) {
            why[0] = "MG4 Energia senza schermata di avvio";
            return null;
        }
        why[0] = "sostituzione attiva";
        return i;
    }

    static boolean guardOn(Context c) {
        try {
            String on = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (on == null) return false;
            for (String s : on.split(":")) {
                if (GUARD.equalsIgnoreCase(s) || (PKG + "/.Guardiano").equalsIgnoreCase(s)) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** È l'app Energia originale? */
    public static boolean isOriginal(String pkg) {
        return com.mg4.launcher.apps.MgApps.ENERGY_PKG.equals(pkg);
    }

    /**
     * Apre MG4 Energia se sostituisce l'originale, altrimenti chiama original.
     * @param from da dove (riquadro dell'auto, elenco app, avviso V2L) per il log
     */
    public static void open(Context ctx, String from, Runnable original) {
        Context c = ctx.getApplicationContext();
        String[] why = {""};
        Intent i = replacement(c, why);
        if (i != null) {
            if (!Front.canTakeFront(c, "MG4 Energia (" + from + ")", true)) {
                Diag.put("verifica.energia", "✓ " + from + " · fermato: retromarcia o telecamera");
                return;
            }
            try {
                ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                Diag.put("verifica.energia", "✓ " + from + " → MG4 Energia aperta direttamente (" + why[0] + ")" + saicBar(c));
                return;
            } catch (Throwable e) {
                why[0] = "MG4 Energia non si apre (" + e.getClass().getSimpleName() + ")";
            }
        }
        Diag.put("verifica.energia", "✓ " + from + " → app Energia originale (" + why[0] + ")" + saicBar(c));
        original.run();
    }

    /** Parte della riga verifica.energia sulla barra laterale SAIC (punto 3b). */
    private static String saicBar(Context c) {
        return " · barra laterale SAIC: " + DockHide.lastDecision();
    }
}
