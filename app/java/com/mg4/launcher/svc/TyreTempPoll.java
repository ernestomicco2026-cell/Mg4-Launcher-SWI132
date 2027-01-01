// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.4 (punto 5, issue SWI68 #80): quando leggere le temperature delle gomme. Senza Android (per le prove).
 * <p>
 * Fino alla 1.0.3 si leggevano solo in P e da ferma; in marcia restava l'ultimo valore per 10 minuti (TyreTempHold),
 * poi spariva. Le stesse proprietà (SENSOR_TIRE_TEMP 557847899-557847902) le legge già in marcia il modulo «Gomme» del
 * quadro strumenti (ClusterModule.update), dallo stesso CarService: è una lettura, non un comando.
 * <p>
 * Regola: interruttore «Temperatura delle gomme» acceso, schermo acceso e home davanti. In P ogni 5 s (come prima), in
 * marcia ogni 10 s. In R o con una telecamera davanti (home non davanti) nessuna lettura nuova. Una lettura fallita o
 * lenta fa saltare il giro; dopo 5 giri falliti di fila si aspetta 1 minuto. Interruttore spento: nessuna lettura.
 */
public final class TyreTempPoll {
    public static final long PARK_MS = 5_000, DRIVE_MS = 10_000, PAUSE_MS = 60_000, SLOW_MS = 1_000;
    public static final int MAX_FAILS = 5, ALARM_ROUNDS = 10;

    private long lastAt = Long.MIN_VALUE / 2, pauseUntil = Long.MIN_VALUE / 2;
    private int fails;
    private int driveOk, driveFail;

    /** Motivo per non leggere adesso (null = si legge). */
    public String skip(long now, boolean switchOn, boolean screen, boolean homeFront, boolean reverse, boolean parked) {
        if (!switchOn) return "interruttore spento";
        if (!screen) return "schermo spento";
        if (reverse) return "R";
        if (!homeFront) return "home non davanti";
        if (now < pauseUntil) return "pausa dopo " + MAX_FAILS + " letture fallite";
        if (now - lastAt < (parked ? PARK_MS : DRIVE_MS)) return "attesa";
        return null;
    }

    /**
     * Esito di un giro di lettura. ok = almeno un valore valido, ms = durata della lettura (oltre SLOW_MS = lenta,
     * il giro non conta). true se i valori vanno usati.
     */
    public boolean done(long now, boolean parked, boolean ok, long ms) {
        lastAt = now;
        boolean good = ok && ms <= SLOW_MS;
        if (!parked) {
            if (good) driveOk++;
            else driveFail++;
        }
        if (good) {
            fails = 0;
            return true;
        }
        if (++fails >= MAX_FAILS) {
            fails = 0;
            pauseUntil = now + PAUSE_MS;
        }
        return false;
    }

    public int driveOk() {
        return driveOk;
    }

    public int driveFail() {
        return driveFail;
    }

    /** verifica.gomme ✗: in marcia nessuna lettura riuscita su almeno 10 giri. */
    public boolean alarm() {
        return driveOk == 0 && driveFail >= ALARM_ROUNDS;
    }

    /** Testo di gomme.temp in marcia (o in P), dal risultato di TyreTempHold. */
    public static String stateText(boolean parked, String holdState, long ageMs) {
        if (TyreTempHold.NONE.equals(holdState)) return "non disponibili";
        String where = parked ? "in P" : "in marcia";
        if (TyreTempHold.SHOWN.equals(holdState)) return where + ": lettura nuova";
        return where + ": ultimo valido da " + Math.max(0, ageMs / 1000) + " s";
    }

    /** Chiave per scrivere gomme.temp solo quando cambia lo stato (non a ogni secondo dell'età). */
    public static String stateKey(boolean parked, String holdState) {
        return (parked ? "P " : "marcia ") + holdState;
    }
}
