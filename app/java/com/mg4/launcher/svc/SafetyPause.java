// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.os.SystemClock;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 0.4.2 (SWI68 1.2.3). Sulla SWI68 con firmware vecchi (R40–R59) qui c'è anche la pausa di sicurezza di 60 s per la
 * radio dopo READY o un cambio di marcia. La SWI132 non ha quel servizio radio: oldFirmware resta sempre false e la pausa
 * è sempre 0 (stessa classe della SWI68, per tenere le varianti allineate).
 * <p>
 * Qui serve a seguire marcia, velocità (a 10 km/h), READY e accensione per la scatola nera, solo quando cambiano, e a
 * dire se lo schermo che si spegne è una fine normale (auto spenta in P).
 * <p>
 * Valori della SWI132: marcia dal servizio stato auto (1 P, 2 R, 3 N, 4-11 avanti, 0 tra due marce); READY da
 * SENSOR_EPTRDY (1 READY); accensione = IGNITION_STATE di Android (1 bloccata, 2 spenta, 3 accessori, 4 on, 5 avviamento).
 */
public final class SafetyPause {
    public static final long PAUSE_MS = 60_000;
    private static final int NONE = Integer.MIN_VALUE;

    private static volatile boolean oldFirmware;
    private static volatile long until;
    private static int lastGear = NONE, lastReady = NONE, lastIgn = NONE, lastSpeed10 = NONE;

    private SafetyPause() {}

    /** Sulla SWI68 dal MediaClient (profilo radio "vecchio"). Sulla SWI132 non si chiama mai. */
    public static void setOldFirmware(boolean old) {
        oldFirmware = old;
    }

    public static boolean oldFirmware() {
        return oldFirmware;
    }

    /** Millisecondi di pausa che restano (0 = nessuna pausa, sempre 0 sulle auto nuove). */
    public static long left() {
        if (!oldFirmware) return 0;
        return Math.max(0, until - SystemClock.uptimeMillis());
    }

    /** Motivo da scrivere nei log, null se non c'è pausa. */
    public static String why() {
        long l = left();
        return l <= 0 ? null : "pausa di sicurezza dopo READY o cambio marcia (ancora " + (l / 1000 + 1) + " s)";
    }

    /** Dal VehicleClient a ogni lettura di marcia, velocità, READY e accensione. */
    static synchronized void vehicle(int gear, float speed, int ready, int ignition) {
        int s10 = Float.isNaN(speed) ? -1 : Math.round(Math.abs(speed) / 10f) * 10;
        boolean gearChanged = lastGear != NONE && gear != lastGear;
        boolean readyOn = lastReady != NONE && ready == 1 && lastReady != 1;
        if (gear != lastGear || ready != lastReady || ignition != lastIgn || s10 != lastSpeed10) {
            BlackBox.line("auto: marcia " + gearName(gear) + " · velocità " + (s10 < 0 ? "?" : s10 + " km/h")
                    + " · READY " + ready + " · accensione " + (ignition == NONE ? "?" : String.valueOf(ignition)));
        }
        String old = gearName(lastGear);
        Studio.vehicle(gear, speed, ready, ignition);   // 0.5.8 (SWI68 1.3.7): studi (solo letture)
        lastSpeedRaw = speed;
        lastGear = gear;
        lastReady = ready;
        lastIgn = ignition;
        lastSpeed10 = s10;
        if (!oldFirmware || !(gearChanged || readyOn)) return;
        until = SystemClock.uptimeMillis() + PAUSE_MS;
        Diag.put("sicurezza.pausa", (PAUSE_MS / 1000) + " s senza chiamate automatiche alla radio né comandi automatici all'auto: "
                + (readyOn ? "READY appena arrivato" : "marcia " + old + " → " + gearName(gear)) + " · "
                + new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()));
    }

    private static volatile float lastSpeedRaw = Float.NaN;

    /** 0.5.8 (SWI68 1.3.7): retromarcia inserita (ultima lettura). */
    public static synchronized boolean reverse() {
        // 0.5.8 (SWI69 0.6.9) (come SWI68 1.3.8): con il launcher in secondo piano la marcia arriva da VehicleEvents (lettura ogni 1 s)
        int g = VehicleEvents.gear();
        return g != Integer.MIN_VALUE ? g == 2 : lastGear == 2;
    }

    /** 0.5.8 (SWI68 1.3.7): riga dell'auto con l'ultimo stato letto (per la fine normale), null se l'auto non è ancora stata letta. */
    static synchronized String snapshot() {
        if (lastGear == NONE) return null;
        return "auto: marcia " + gearName(lastGear) + " · velocità " + (lastSpeed10 < 0 ? "?" : lastSpeed10 + " km/h")
                + " · READY " + lastReady + " · accensione " + lastIgn;
    }

    /** 1 in P e ferma, 0 no, -1 non si sa ancora (servizio dell'auto non letto). */
    public static synchronized int parked() {
        if (lastGear == NONE || lastGear == -1 || Float.isNaN(lastSpeedRaw)) return -1;
        return lastGear == 1 && Math.abs(lastSpeedRaw) < 1f ? 1 : 0;
    }

    /**
     * In P, ferma e auto spenta (non READY, accensione 1, 2 o 3 come VehicleClient.carOnNow): lo schermo che si spegne
     * adesso è una fine normale.
     */
    public static synchronized boolean carOffParked() {
        return parked() == 1 && lastReady != 1 && lastIgn >= 1 && lastIgn <= 3;
    }

    /** Marcia leggibile (servizio stato auto SWI132: 1 P, 2 R, 3 N, 4-11 avanti, 0 tra due marce). */
    static String gearName(int g) {
        switch (g) {
            case 1:
                return "P";
            case 2:
                return "R";
            case 3:
                return "N";
            case 0:
                return "tra due marce";
            case -1:
            case NONE:
                return "?";
            default:
                return g >= 4 && g <= 11 ? "D" : String.valueOf(g);
        }
    }
}
