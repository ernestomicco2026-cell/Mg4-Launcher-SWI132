// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 5B, contributo di rocchellid, PR #86 sul repository SWI68, portato a mano e adattato): consumi per il
 * grafico. Senza Android (lo alimenta la home con potenza e velocità): un punto ogni 2 s, si tengono gli ultimi
 * 10 minuti per la linea; la media è dall'accensione. Decisioni di Ernesto: niente storico salvato, si riparte da zero a
 * ogni accensione (lo storico dei consumi andrà in MG4 Energia).
 */
public final class ConsumptionLog {
    public static final int POINTS = 300;               // 10 minuti
    public static final int SAMPLES_PER_POINT = 2;      // un campione al secondo
    /**
     * 1.0.4 (punto 2, dalla PR SWI68 #93 di rocchellid): distanza minima per disegnare un punto (2 s). Con 0,01 km si
     * perdeva tutto sotto i 18 km/h; ora 0,001 km, circa 1,8 km/h (uguale nei 4 launcher). Da fermo il punto resta vuoto.
     */
    public static final float MIN_KM = 0.001f;
    /** Soglia della media dall'accensione: separata, resta com'era (0,01 km). */
    public static final float MIN_KM_AVG = 0.01f;
    /** 1.0.4: sopra questa velocità media un punto vuoto (con potenza e velocità lette) è un errore (verifica.grafico). */
    public static final float EMPTY_ALARM_KMH = 3f;
    /** Scala FISSA del grafico (decisione di Ernesto): da −10 a 30 kWh/100 km. */
    public static final float SCALE_MIN = -10f, SCALE_MAX = 30f;

    private final float[] kwh = new float[POINTS], km = new float[POINTS];
    private int count, samples;
    private float e, d;
    private double totalKwh, totalKm;
    private long cycle = Long.MIN_VALUE;
    /** 1.0.4: campioni del punto in corso con potenza e velocità lette; punti vuoti in marcia (totale e sopra 3 km/h). */
    private int readSamples;
    private float speedSum;
    private int emptyMoving, emptyAlarm;

    /** Nuovo campione (una volta al secondo). kw positivo = consumo, negativo = recupero. */
    public synchronized void sample(float kw, float kmh, double seconds) {
        if (!Float.isNaN(kw) && !Float.isNaN(kmh) && seconds > 0) {
            float h = (float) (seconds / 3600.0);
            e += kw * h;
            d += Math.max(0f, kmh) * h;
            readSamples++;
            speedSum += Math.max(0f, kmh);
        }
        if (++samples < SAMPLES_PER_POINT) return;
        // 1.0.4: punto vuoto in marcia (velocità media sopra zero ma distanza sotto la soglia)
        float avgKmh = readSamples > 0 ? speedSum / readSamples : 0f;
        if (avgKmh > 0f && d < MIN_KM) {
            emptyMoving++;
            if (readSamples == SAMPLES_PER_POINT && avgKmh > EMPTY_ALARM_KMH) emptyAlarm++;
        }
        readSamples = 0;
        speedSum = 0f;
        if (count == POINTS) {
            System.arraycopy(kwh, 1, kwh, 0, POINTS - 1);
            System.arraycopy(km, 1, km, 0, POINTS - 1);
            count--;
        }
        kwh[count] = e;
        km[count] = d;
        count++;
        totalKwh += e;
        totalKm += d;
        e = d = 0;
        samples = 0;
    }

    /** Nuova accensione (numero del ciclo di accensione): si riparte da zero. true se ha azzerato. */
    public synchronized boolean ignition(long cycleId) {
        if (cycleId == cycle) return false;
        cycle = cycleId;
        reset();
        return true;
    }

    public synchronized void reset() {
        count = samples = 0;
        e = d = 0;
        totalKwh = totalKm = 0;
        readSamples = 0;
        speedSum = 0f;
        emptyMoving = emptyAlarm = 0;
    }

    /** 1.0.4: punti vuoti in marcia dall'accensione. */
    public synchronized int emptyMoving() {
        return emptyMoving;
    }

    /** 1.0.4: punti vuoti sopra 3 km/h con potenza e velocità lette (deve restare 0). */
    public synchronized int emptyAlarm() {
        return emptyAlarm;
    }

    public synchronized int count() {
        return count;
    }

    /** kWh/100 km del punto i; NaN se l'auto era (quasi) ferma. */
    public synchronized float value(int i) {
        if (i < 0 || i >= count) return Float.NaN;
        return km[i] < MIN_KM ? Float.NaN : kwh[i] / km[i] * 100f;
    }

    /** Media dall'accensione in kWh/100 km; NaN se non si è ancora fatta strada. */
    public synchronized float average() {
        return totalKm < MIN_KM_AVG ? Float.NaN : (float) (totalKwh / totalKm * 100.0);
    }

    /** Valore portato dentro la scala fissa (i valori fuori scala si disegnano sul bordo). */
    public static float clamp(float v) {
        return Math.max(SCALE_MIN, Math.min(SCALE_MAX, v));
    }

    /** Posizione verticale del valore tra top (SCALE_MAX) e bottom (SCALE_MIN). */
    public static float y(float v, float top, float bottom) {
        return bottom - (clamp(v) - SCALE_MIN) / (SCALE_MAX - SCALE_MIN) * (bottom - top);
    }
}
