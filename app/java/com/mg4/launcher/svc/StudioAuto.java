// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;

/**
 * 1.0.3 (aggiunta finale, punto 5): SOLO STUDIO, sola lettura. Nessun comando, nessun tasto, nessun avviso. Lo studio dei
 * dati 4G (studio.dati4g) dalla 1.0.5 è in {@link StudioDati}, che parte da qui.
 * <p>
 * <b>studio.fineViaggio</b> (issue SWI68 #91): tergicristalli in automatico, posizione della leva delle luci, cintura
 * del guidatore, porta del guidatore, marcia. Proprietà del CarService (SWI132) e, dove c'è, il servizio SAIC.
 * <p>
 * Si legge 15 s dopo l'avvio e poi ogni 30 s; nel log una riga solo quando un valore cambia, con il valore di prima.
 */
public final class StudioAuto {
    private static final long FIRST_MS = 15_000, EVERY_MS = 30_000;
    private static final String LAMP = "com.saicmotor.carapi.lamp.ICarLampService";
    private static final String STATE = "com.saicmotor.carapi.carstate.ICarStateService";

    // proprietà del CarService (valori dei campi ID_* del firmware SWI132)
    static final int FRT_WIPER_MD_STS = 557897519, WIPER_SW_STS = 557897511, ICM_FRT_WIPER_MD_STS = 557847978,
            FRONT_WIPER_SWITCH = 289421399, WIPER_INTMT_SNSTVT = 557897518;
    static final int SEAT_BELT_DRVR_STATE = 557847888, SEAT_BELT_BUCKLED = 354421634;
    static final int DOOR_POS = 373295872, DLOCK_DOOR_OPEN_STS = 641779235;
    static final int AREA_ROW1_LEFT = 0x0001;   // guidatore (porta e sedile della prima fila a sinistra)

    private static Handler h;
    private static Context app;
    private static String lastTrip;

    private StudioAuto() {}

    public static synchronized void start(Context c) {
        if (h != null || c == null) return;
        app = c.getApplicationContext();
        HandlerThread t = new HandlerThread("mg4-studio-auto");
        t.start();
        h = new Handler(t.getLooper());
        h.postDelayed(StudioAuto::tick, FIRST_MS);
        StudioDati.start(app);
    }

    private static void tick() {
        try {
            if (StartGuard.unlocked(app)) {   // nessuna lettura prima dello sblocco
                String f = fineViaggio();
                if (f != null && !f.equals(lastTrip)) {
                    Diag.put("studio.fineViaggio", f + (lastTrip == null ? "" : " · cambiato (prima: " + lastTrip + ")"));
                    lastTrip = f;
                }
            }
        } catch (Throwable e) {
            Diag.put("studio.fineViaggio", "lettura non riuscita: " + e.getClass().getSimpleName());
        }
        h.postDelayed(StudioAuto::tick, EVERY_MS);
    }

    // ---- fine viaggio ------------------------------------------------------------------------------------------------

    private static String fineViaggio() {
        CarProps p = VehicleClient.carProps();
        VehicleClient v = SelfCheck.vehicle();
        boolean hub = v != null && v.last().connected;
        if ((p == null || !p.ready()) && !hub) return null;   // niente da leggere ancora
        IBinder lamp = hub ? v.subService(13) : null, state = hub ? v.subService(11) : null;
        StringBuilder sb = new StringBuilder();
        sb.append("tergicristalli: FRT_WIPER_MD_STS ").append(i(p, FRT_WIPER_MD_STS))
                .append(", WIPER_SW_STS ").append(i(p, WIPER_SW_STS))
                .append(", ICM_FRT_WIPER_MD_STS ").append(i(p, ICM_FRT_WIPER_MD_STS))
                .append(", FRONT_WIPER_SWITCH ").append(i(p, FRONT_WIPER_SWITCH))
                .append(", sensibilità ").append(i(p, WIPER_INTMT_SNSTVT));
        sb.append(" · leva luci: LIGHT_SWITCH_POS_STS ").append(i(p, CarProps.LIGHT_SWITCH_POS_STS))
                .append(", SAIC getLightSwitchPosition (hub 13, 44) ").append(lamp == null ? "assente" : readInt(lamp, LAMP, 44));
        sb.append(" · cintura guidatore: SEAT_BELT_DRVR_STATE ").append(i(p, SEAT_BELT_DRVR_STATE))
                .append(", SEAT_BELT_BUCKLED (fila 1 sx) ").append(p == null ? "?" : str(p.getBoolAreaQuiet(SEAT_BELT_BUCKLED, AREA_ROW1_LEFT)));
        sb.append(" · porta guidatore: DOOR_POS (fila 1 sx) ").append(p == null ? "?" : str(p.getIntAreaQuiet(DOOR_POS, AREA_ROW1_LEFT)))
                .append(", DLOCK_DOOR_OPEN_STS ").append(p == null ? "?" : vec(p.getIntVecQuiet(DLOCK_DOOR_OPEN_STS, 0)));
        int g = VehicleClient.gear();
        sb.append(" · marcia: GEAR_SELECTION ").append(i(p, CarProps.GEAR_SELECTION))
                .append(", launcher ").append(g == Integer.MIN_VALUE ? "?" : g == 1 ? "P" : String.valueOf(g))
                .append(", SAIC getGearState (hub 11, 5) ").append(state == null ? "assente" : readInt(state, STATE, 5));
        return sb.toString();
    }

    private static String i(CarProps p, int prop) {
        if (p == null || !p.ready()) return "?";
        Boolean has = p.available(prop);
        if (has != null && !has) return "assente";
        return str(p.getIntQuiet(prop));
    }

    static String str(int v) {
        return v == Integer.MIN_VALUE ? "non letto" : String.valueOf(v);
    }

    static String str(Boolean b) {
        return b == null ? "non letto" : b ? "sì" : "no";
    }

    static String vec(int[] a) {
        if (a == null) return "non letto";
        StringBuilder s = new StringBuilder("[");
        for (int k = 0; k < a.length && k < 8; k++) s.append(k == 0 ? "" : ",").append(a[k] == Integer.MIN_VALUE ? "?" : String.valueOf(a[k]));
        return s.append(a.length > 8 ? ",…]" : "]").toString();
    }

    private static String readInt(IBinder b, String desc, int code) {
        try {
            return String.valueOf(Rpc.callInt(b, desc, code));
        } catch (Throwable e) {
            return "errore " + e.getClass().getSimpleName();
        }
    }
}
