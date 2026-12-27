// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.Locale;

/**
 * 1.0.2 (punto 9, issue SWI69 #13): STUDIO IN SOLA LETTURA dei tasti ★ del volante e del tasto SOS/eCall «salvavita».
 * Nessun comando, nessun tasto preso, nessuna impostazione cambiata: il SOS non si tocca.
 * <ul>
 *   <li>studio.tastiStella: tasti del volante arrivati con l'avviso dei tasti (WheelKeys) che non sono volume, muto,
 *   avanti/indietro o Home, con la funzione che l'auto dà ai tasti ★ (Settings.System star_key_function e
 *   right_star_key_function). Una riga quando arriva un tasto nuovo o cambia la funzione.</li>
 *   <li>studio.salvavita: voci delle impostazioni di sistema e app installate che parlano di SOS/eCall (nomi e valori),
 *   all'avvio e quando cambiano.</li>
 * </ul>
 */
public final class StudioTasti {
    private StudioTasti() {}

    private static volatile Context app;
    private static final java.util.Set<Integer> seen = new java.util.TreeSet<>();
    private static String lastStella = "", lastSalvavita = "";

    public static void start(Context c) {
        if (app != null) return;
        app = c.getApplicationContext();
        Handler h = new Handler(Looper.getMainLooper());
        ContentObserver o = new ContentObserver(h) {
            @Override
            public void onChange(boolean self) {
                report("cambio della funzione dei tasti");
                new Thread(StudioTasti::salvavita, "mg4-studio-tasti").start();   // letture delle impostazioni fuori dal thread principale
            }
        };
        try {
            app.getContentResolver().registerContentObserver(android.provider.Settings.System.getUriFor("star_key_function"), false, o);
            app.getContentResolver().registerContentObserver(android.provider.Settings.System.getUriFor("right_star_key_function"), false, o);
        } catch (Throwable ignored) {
        }
        h.postDelayed(() -> {
            report("avvio");
            new Thread(StudioTasti::salvavita, "mg4-studio-tasti").start();
        }, 15_000);
    }

    /** Da WheelKeys: codice grezzo di un tasto del volante (via = avviso o tasti multimediali). */
    static void onKey(String via, int raw, int code, boolean down) {
        if (!down) return;
        if (code == 1 || code == 2 || code == 3 || code == WheelKeys.PREV || code == WheelKeys.NEXT) return;
        if (raw == 3 || raw == 24 || raw == 25 || raw == 164) return;   // Home, volume, muto: non sono ★
        boolean added;
        synchronized (seen) {
            added = seen.add(raw);
        }
        if (added) report("tasto " + raw + " (" + via + ")");
    }

    private static synchronized void report(String why) {
        Context c = app;
        if (c == null) return;
        StringBuilder codes = new StringBuilder();
        synchronized (seen) {
            for (Integer r : seen) codes.append(codes.length() == 0 ? "" : ", ").append(r);
        }
        String line = "tasti non assegnati visti: " + (codes.length() == 0 ? "nessuno" : codes) + " · " + StarKeys.carFunctions(c)
                + " (4 recupero, 5 modalità, 6 sorgente…) · nessun tasto preso";
        if (line.equals(lastStella)) return;
        lastStella = line;
        Diag.put("studio.tastiStella", why + " · " + line);
    }

    private static void salvavita() {
        Context c = app;
        if (c == null) return;
        StringBuilder sb = new StringBuilder();
        for (String table : new String[]{"system", "global", "secure"}) {
            try (Cursor cur = c.getContentResolver().query(Uri.parse("content://settings/" + table), new String[]{"name", "value"}, null, null, null)) {
                if (cur == null) continue;
                while (cur.moveToNext()) {
                    String n = cur.getString(0);
                    if (n == null) continue;
                    String low = n.toLowerCase(Locale.ROOT);
                    if (low.contains("sos") || low.contains("ecall") || low.contains("emergen") || low.contains("icall") || low.contains("bcall"))
                        sb.append(sb.length() == 0 ? "" : ", ").append(table).append('.').append(n).append('=').append(cur.getString(1));
                }
            } catch (Throwable e) {
                sb.append(sb.length() == 0 ? "" : ", ").append(table).append(" non leggibile");
            }
        }
        StringBuilder pk = new StringBuilder();
        try {
            for (android.content.pm.ApplicationInfo ai : c.getPackageManager().getInstalledApplications(0)) {
                String low = ai.packageName.toLowerCase(Locale.ROOT);
                if (low.contains("ecall") || low.contains("sos") || low.contains("tbox") || low.contains("emergency") || low.contains("rescue"))
                    pk.append(pk.length() == 0 ? "" : ", ").append(ai.packageName);
            }
        } catch (Throwable ignored) {
        }
        String line = "impostazioni: " + (sb.length() == 0 ? "nessuna voce SOS/eCall" : sb) + " · app: " + (pk.length() == 0 ? "nessuna" : pk)
                + " · solo lettura, il SOS non si tocca";
        synchronized (StudioTasti.class) {
            if (line.equals(lastSalvavita)) return;
            lastSalvavita = line;
        }
        Diag.put("studio.salvavita", line);
    }
}
