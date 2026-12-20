// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.apps;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;

import java.util.Set;
import java.util.TreeSet;

/**
 * 1.0.1 (regola «Icone col tema», issue SWI68 #77 e SWI133 #5): icone delle app MG4 mostrate dal launcher. Col tema
 * chiaro l'icona chiara del meta-data {@code mg4.icona_giorno}, col tema scuro {@code android:icon} (la scura). Un'app
 * MG4 senza meta-data (versione vecchia) usa {@code android:icon} com'è. Le icone delle app originali e di altri autori
 * non passano di qui: restano come sono.
 */
public final class Mg4Icons {
    public static final String META = "mg4.icona_giorno";

    private Mg4Icons() {}

    /** Ultimo conteggio per la riga verifica.icone (thread principale e thread delle icone). */
    private static final Set<String> RIGHT = new TreeSet<>(), NO_META = new TreeSet<>(), WRONG = new TreeSet<>();

    /** App MG4 di Ernesto: pacchetti com.mg4.* e it.mg4.*, più ogni app con il meta-data dell'icona chiara. */
    public static boolean isMg4(Context c, String pkg) {
        if (pkg == null) return false;
        if (pkg.startsWith("com.mg4.") || pkg.startsWith("it.mg4.")) return true;
        return dayRes(c, pkg) != 0;
    }

    /** Risorsa dell'icona chiara (0 se l'app non ha il meta-data). */
    static int dayRes(Context c, String pkg) {
        try {
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, PackageManager.GET_META_DATA);
            return ai.metaData == null ? 0 : ai.metaData.getInt(META, 0);
        } catch (Throwable e) {
            return 0;
        }
    }

    /**
     * Icona di un'app MG4 per il tema in uso. {@code comp} può essere null (icona dell'app). Restituisce null se l'app
     * non c'è.
     */
    public static Drawable icon(Context c, String pkg, ComponentName comp, boolean day) {
        PackageManager pm = c.getPackageManager();
        Drawable dark;
        try {
            dark = comp != null ? pm.getActivityIcon(comp) : pm.getApplicationIcon(pkg);
        } catch (Throwable e) {
            return null;
        }
        int res = dayRes(c, pkg);
        synchronized (RIGHT) {
            if (res == 0) {
                NO_META.add(pkg);
                RIGHT.remove(pkg);
                WRONG.remove(pkg);
                return dark;
            }
            NO_META.remove(pkg);
        }
        if (!day) {
            mark(pkg, true);
            return dark;
        }
        try {
            Drawable light = pm.getResourcesForApplication(pkg).getDrawable(res, null);
            if (light != null) {
                mark(pkg, true);
                return light;
            }
        } catch (Throwable ignored) {
        }
        mark(pkg, false);   // meta-data c'è ma la chiara non si legge: si mostra la scura (variante sbagliata)
        return dark;
    }

    private static void mark(String pkg, boolean ok) {
        synchronized (RIGHT) {
            if (ok) {
                RIGHT.add(pkg);
                WRONG.remove(pkg);
            } else {
                WRONG.add(pkg);
                RIGHT.remove(pkg);
            }
        }
    }

    /** Si riparte a contare (a ogni ricostruzione della home, cioè anche a ogni cambio di tema). */
    public static void resetCount() {
        synchronized (RIGHT) {
            RIGHT.clear();
            NO_META.clear();
            WRONG.clear();
        }
    }

    /** {giuste, senza meta-data (pacchetti), sbagliate (pacchetti)} per la riga verifica.icone. */
    public static String[] count() {
        synchronized (RIGHT) {
            return new String[]{String.valueOf(RIGHT.size()), String.join(", ", NO_META), String.join(", ", WRONG)};
        }
    }
}
