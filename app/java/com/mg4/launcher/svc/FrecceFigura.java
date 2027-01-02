// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * 1.0.5 (punto 2): frecce sulla figura dell'auto anche in marcia. Ascolta la leva solo con la voce «Luci e gomme» accesa,
 * la home davanti e l'utente sbloccato; se no niente ascolto e niente giri. Non apre telecamere e non manda comandi.
 * La regola sta in {@link FrecceRegola}. Tutto sul filo della schermata.
 */
public final class FrecceFigura {
    /** La home: disegna la freccia e risponde {disegnata, visibile 0/1}. */
    public interface Figura {
        int[] freccia(int leva);
    }

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final FrecceRegola R = new FrecceRegola();
    private static Figura figura;
    private static String lastKey = "";

    private static final LevaFrecce.Ascolto ASCOLTO = new LevaFrecce.Ascolto() {
        @Override
        public void leva(int stato) {
            R.event(stato, SystemClock.uptimeMillis());
            draw();
        }

        @Override
        public void persa() {
            R.lost();
            draw();
            H.removeCallbacks(AVM);
            H.post(AVM);
        }
    };

    private static final Runnable AVM = new Runnable() {
        @Override
        public void run() {
            if (!R.isActive()) return;
            if (R.wantsAvm(parked())) {
                int v = TurnSignal.present() ? TurnSignal.read() : -1;
                R.avm(v, SystemClock.uptimeMillis());
                draw();
            }
            H.postDelayed(this, FrecceRegola.AVM_EVERY_MS);
        }
    };

    private FrecceFigura() {}

    private static boolean parked() {
        return SafetyPause.parked() == 1;
    }

    /** Stato della voce e della home (onResume, onPause, home ricostruita). f = la home che disegna. */
    public static void sync(Context c, boolean optionOn, boolean front, Figura f) {
        figura = f;
        boolean want = optionOn && front && StartGuard.unlocked(c);
        if (want == R.isActive()) {
            if (want) draw();   // home ricostruita: la figura nuova parte dal valore di adesso
            return;
        }
        R.active(want);
        H.removeCallbacks(AVM);
        if (want) {
            LevaFrecce.ascolta(c, ASCOLTO);
            H.post(AVM);
        } else {
            LevaFrecce.smetti(ASCOLTO);
        }
        draw();
        if (!want) figura = null;   // spenta la freccia: niente riferimento alla home che va via
    }

    public static boolean active() {
        return R.isActive();
    }

    /** Lettura di sempre, in P (dal giro della home). */
    public static void read(int leva, long at) {
        R.read(leva, at);
    }

    public static int value() {
        return R.value(parked(), SystemClock.uptimeMillis());
    }

    /** Disegna e aggiorna verifica.frecceFigura: una riga solo quando cambia l'esito, mai a ogni freccia. */
    public static void draw() {
        Figura f = figura;
        if (f == null) return;
        int v = value();
        int[] out = f.freccia(v);
        R.drawn(parked(), v, out[0], out[1] == 1);
        if (!R.isActive()) return;
        String key = R.mark() + R.source();
        if (key.equals(lastKey)) Diag.putQuiet("verifica.frecceFigura", R.report());
        else {
            lastKey = key;
            Diag.put("verifica.frecceFigura", R.report());
        }
    }
}
