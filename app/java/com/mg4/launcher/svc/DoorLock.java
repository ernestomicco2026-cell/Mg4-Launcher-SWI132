// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Blocco centralizzato dell'auto: proprietà {@code 0x11403800} area {@code 0x01000000} letta dal
 * CarPropertyManager (la stessa della SystemUI originale). L'ascolto è event-driven; se il
 * CarService non permette la sottoscrizione si rilegge nel ciclo veicolo già esistente (2 s).
 * Con gli eventi attivi una rilettura di sicurezza ogni 5 s recupera un eventuale evento perso.
 * La logica delle transizioni sta in {@link DoorLockLogic}. Nessun servizio; con gli eventi
 * attivi resta solo la rilettura di sicurezza ogni 5 s.
 */
public final class DoorLock {
    private static final Object LOCK = new Object();
    private static final DoorLockLogic LOGIC = new DoorLockLogic();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private static CarProps bound;
    private static boolean wasReady, poll, boundLogged;
    private static long nextRead;

    public interface Listener {
        void onDoorLock(boolean locked);
    }

    private DoorLock() {}

    public static void add(Listener l) {
        if (l != null && !LISTENERS.contains(l)) LISTENERS.add(l);
    }

    public static void remove(Listener l) {
        LISTENERS.remove(l);
    }

    /**
     * 0.6.5 (SWI132): la proprietà 0x11403800 (area 0x01000000) c'è su questa auto? 1 sì, 0 no, -1 non ancora letta.
     * Sulla SWI132 non è provata: senza, la voce «Blocco e sblocco» resta nascosta (porte.stato = non disponibile).
     */
    private static volatile int available = -1;

    public static int available() {
        return available;
    }

    public static int state() {
        synchronized (LOCK) {
            return LOGIC.state();
        }
    }

    /** Dal ciclo del VehicleClient: avvia l'ascolto una volta e, se serve, aggiorna a ogni giro. */
    public static void vehicle(CarProps props, boolean ready) {
        if (!ready || props == null) {
            synchronized (LOCK) {
                if (wasReady) {
                    wasReady = false;
                    poll = false;
                    bound = null;
                    boundLogged = false;
                    nextRead = 0;
                    LOGIC.reset();
                }
            }
            return;
        }
        boolean first;
        synchronized (LOCK) {
            if (bound != props) {
                bound = props;
                wasReady = false;
                poll = false;
                boundLogged = false;
                nextRead = 0;
                LOGIC.reset();
            }
            first = !wasReady;
            if (first) wasReady = true;
        }
        if (first) {
            boolean live = props.listenVehicleLock(DoorLock::onValue);
            boolean has = props.has(CarProps.VEHICLE_LOCK);
            synchronized (LOCK) {
                poll = !live && has;
            }
            int was = available;
            available = has ? 1 : 0;
            if (was != available) Diag.put("porte.stato", has ? "disponibile (proprietà 0x11403800 esposta, sola lettura)"
                    : "non disponibile (proprietà 0x11403800 assente): voce «Blocco e sblocco» nascosta");
            if (!boundLogged) {
                boundLogged = true;
                if (!has) Diag.put("auto.blocco", "proprietà 0x11403800 non esposta da questa auto: nessun jingle");
                else Diag.put("auto.blocco", live ? "ascolto eventi 0x11403800 attivo"
                        : "eventi non disponibili: lettura nel ciclo veicolo (2 s)");
            }
            onValue(props.getIntAreaQuiet(CarProps.VEHICLE_LOCK, CarProps.AREA_VEHICLE_LOCK));
            nextRead = SystemClock.elapsedRealtime() + 5_000;
        }
        boolean fallback;
        long now = SystemClock.elapsedRealtime();
        synchronized (LOCK) {
            fallback = poll;
        }
        if (fallback) {
            if (!first) onValue(props.getIntAreaQuiet(CarProps.VEHICLE_LOCK, CarProps.AREA_VEHICLE_LOCK));
        } else if (now >= nextRead) {
            nextRead = now + 5_000;
            onValue(props.getIntAreaQuiet(CarProps.VEHICLE_LOCK, CarProps.AREA_VEHICLE_LOCK));
        }
    }

    static void onValue(int raw) {
        DoorLockLogic.Event ev;
        synchronized (LOCK) {
            ev = LOGIC.update(raw);
        }
        if (ev == DoorLockLogic.Event.NONE) return;
        final boolean locked = ev == DoorLockLogic.Event.LOCKED;
        Diag.put("auto.blocco", (locked ? "bloccate" : "sbloccate") + " · valore " + raw + " · 0x11403800");
        MAIN.post(() -> {
            for (Listener l : LISTENERS) l.onDoorLock(locked);
        });
    }
}
