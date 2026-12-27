// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;

/**
 * 1.0.1 (punto 6): SOLO STUDIO di Android Auto e CarPlay nel riquadro mappe (comportamento visibile invariato).
 * Riga studio.proiezione, scritta solo quando cambia: misura chiesta (dal launcher o da MG4 Link), misura vera del
 * contenuto, densità, chi ha creato lo schermo (proprietario dello schermo virtuale o di presentazione) ed esito.
 * Solo letture: DisplayManager.getDisplays() e il suo ascoltatore. Resoconto e strade possibili in Occorrente
 * (studio-proiezione.md).
 */
public final class ProjectionStudy {
    private static String requested = "—", content = "—", outcome = "—", last;
    private static volatile boolean started;

    private ProjectionStudy() {}

    /** Il launcher (o MG4 Link tramite il riquadro) chiede una misura: chi, larghezza, altezza, densità (0 = non data). */
    public static synchronized void request(Context c, String who, int w, int h, int dpi) {
        requested = who + " " + w + "×" + h + (dpi > 0 ? " densità " + dpi : "");
        report(c);
    }

    /** Misura vera del contenuto disegnato (es. parte utile misurata dai pixel, o risposta di MG4 Link). */
    public static synchronized void content(Context c, String what) {
        content = what;
        report(c);
    }

    /** Esito: immagine arrivata, nera, nessuna risposta… */
    public static synchronized void outcome(Context c, String what) {
        outcome = what;
        report(c);
    }

    /** Ascolta gli schermi (aggiunti, cambiati, tolti): la proiezione AllGo crea o usa uno schermo suo. */
    public static void start(Context ctx) {
        if (started) return;
        started = true;
        final Context c = ctx.getApplicationContext();
        try {
            DisplayManager dm = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE);
            dm.registerDisplayListener(new DisplayManager.DisplayListener() {
                @Override
                public void onDisplayAdded(int id) {
                    report(c);
                }

                @Override
                public void onDisplayRemoved(int id) {
                    report(c);
                }

                @Override
                public void onDisplayChanged(int id) {
                    report(c);
                }
            }, new Handler(Looper.getMainLooper()));
            report(c);
        } catch (Throwable e) {
            Diag.put("studio.proiezione", "ascolto degli schermi non riuscito: " + e.getClass().getSimpleName());
        }
    }

    /** Schermi diversi da quello dell'auto: nome, misura, densità, proprietario. */
    static String displays(Context c) {
        StringBuilder sb = new StringBuilder();
        try {
            DisplayManager dm = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE);
            for (Display d : dm.getDisplays()) {
                if (d.getDisplayId() == Display.DEFAULT_DISPLAY) continue;
                android.util.DisplayMetrics m = new android.util.DisplayMetrics();
                d.getRealMetrics(m);
                String owner;
                try {
                    owner = String.valueOf(Display.class.getMethod("getOwnerPackageName").invoke(d));
                } catch (Throwable e) {
                    owner = "?";
                }
                sb.append(sb.length() == 0 ? "" : " | ").append(d.getName()).append(' ').append(m.widthPixels).append('×')
                        .append(m.heightPixels).append(" densità ").append(m.densityDpi).append(" di ").append(owner);
            }
        } catch (Throwable e) {
            return "schermi non leggibili (" + e.getClass().getSimpleName() + ")";
        }
        return sb.length() == 0 ? "nessuno schermo in più" : sb.toString();
    }

    private static String lastQuadro = "";

    /**
     * 1.0.2 (punto 8, sola lettura): schermo del quadro strumenti (HDMI 800×480 su alcune varianti). Misura, densità e
     * stato degli schermi fisici diversi da quello dell'auto; scritta solo quando cambia. Nessuna scrittura sul quadro.
     */
    static String quadro(Context c) {
        StringBuilder sb = new StringBuilder();
        try {
            DisplayManager dm = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE);
            for (Display d : dm.getDisplays()) {
                if (d.getDisplayId() == Display.DEFAULT_DISPLAY) continue;
                int type;
                try {
                    type = (Integer) Display.class.getMethod("getType").invoke(d);
                } catch (Throwable e) {
                    type = -1;
                }
                if (type == 5) continue;   // TYPE_VIRTUAL: proiezione o riquadro del navigatore, non il quadro
                android.util.DisplayMetrics m = new android.util.DisplayMetrics();
                d.getRealMetrics(m);
                int st = d.getState();
                sb.append(sb.length() == 0 ? "" : " | ").append("id ").append(d.getDisplayId()).append(" «").append(d.getName())
                        .append("» ").append(type == 2 ? "HDMI" : type == 1 ? "interno" : type == 3 ? "Wi-Fi" : type == 4 ? "overlay" : "tipo " + type)
                        .append(' ').append(m.widthPixels).append('×').append(m.heightPixels).append(" dpi ").append(m.densityDpi)
                        .append(" stato ").append(st == Display.STATE_ON ? "acceso" : st == Display.STATE_OFF ? "spento" : String.valueOf(st))
                        .append(" · presentazione ").append((d.getFlags() & Display.FLAG_PRESENTATION) != 0 ? "sì" : "no");
            }
        } catch (Throwable e) {
            return "schermi non leggibili (" + e.getClass().getSimpleName() + ")";
        }
        return sb.length() == 0 ? "nessuno schermo del quadro (solo lo schermo dell'auto)" : sb.toString();
    }

    static synchronized void report(Context c) {
        String q = quadro(c);
        if (!q.equals(lastQuadro)) {
            lastQuadro = q;
            Diag.put("studio.quadro", q);
        }
        String v = "misura chiesta " + requested + " · contenuto " + content + " · schermi " + displays(c) + " · esito " + outcome;
        if (v.equals(last)) return;
        last = v;
        Diag.put("studio.proiezione", v);
    }
}
