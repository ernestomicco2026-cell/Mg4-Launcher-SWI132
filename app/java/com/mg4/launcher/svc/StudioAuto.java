// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;

/**
 * 1.0.3 (aggiunta finale, punti 4 e 5): SOLO STUDIO, sola lettura. Nessun comando, nessun tasto, nessun avviso.
 * <p>
 * <b>studio.dati4g</b> (tasto dei dati 4G nel pannello in alto). Fonti trovate nel firmware SWI132 R43:
 * <ul>
 *   <li>T-Box: com.saicmotor.carapi.tbox.ITboxService nel hub CarAdapterService (BIND_CODE_CAR_TBOX = 16):
 *   isServiceReady 3, isConnected 4, getCSQ 8 (segnale), getWANStatus 9 (rete dati). Il comando apnAllowedRequest 6
 *   («apnAllowedRequest: onoff», risposta onApnAllowedRespond) è con ogni probabilità quello del tasto: NON usato.</li>
 *   <li>Impostazioni di sistema SAIC: com.saicmotor.sdk.systemsettings.IDataUsageService (getDataEnabled 4,
 *   setDataEnabled 3 NON usato), servizio del pacchetto com.saicmotor.service.systemsettings (azione ricavata dalle
 *   stringhe della SDK, da confermare con il log); IHotspotService.getTetheringEnabled 5 per l'hotspot.</li>
 *   <li>Chiave del riquadro del pannello: «systemui_hiboard_datatraffic__» (si legge in Global, System e Secure).</li>
 * </ul>
 * <b>studio.fineViaggio</b> (issue SWI68 #91): tergicristalli in automatico, posizione della leva delle luci, cintura
 * del guidatore, porta del guidatore, marcia. Proprietà del CarService (SWI132) e, dove c'è, il servizio SAIC.
 * <p>
 * Si legge 15 s dopo l'avvio e poi ogni 30 s; nel log una riga solo quando un valore cambia, con il valore di prima.
 */
public final class StudioAuto {
    private static final long FIRST_MS = 15_000, EVERY_MS = 30_000;
    private static final String TBOX = "com.saicmotor.carapi.tbox.ITboxService";
    private static final String LAMP = "com.saicmotor.carapi.lamp.ICarLampService";
    private static final String STATE = "com.saicmotor.carapi.carstate.ICarStateService";
    private static final String SYS_PKG = "com.saicmotor.service.systemsettings";
    private static final String DATA_ACTION = "com.saicmotor.service.systemsettings.IDataUsageService";
    private static final String DATA_DESC = "com.saicmotor.sdk.systemsettings.IDataUsageService";
    private static final String HOT_ACTION = "com.saicmotor.service.systemsettings.IHotspotService";
    private static final String HOT_DESC = "com.saicmotor.sdk.systemsettings.IHotspotService";
    private static final String KEY = "systemui_hiboard_datatraffic__";

    // proprietà del CarService (valori dei campi ID_* del firmware SWI132)
    static final int FRT_WIPER_MD_STS = 557897519, WIPER_SW_STS = 557897511, ICM_FRT_WIPER_MD_STS = 557847978,
            FRONT_WIPER_SWITCH = 289421399, WIPER_INTMT_SNSTVT = 557897518;
    static final int SEAT_BELT_DRVR_STATE = 557847888, SEAT_BELT_BUCKLED = 354421634;
    static final int DOOR_POS = 373295872, DLOCK_DOOR_OPEN_STS = 641779235;
    static final int AREA_ROW1_LEFT = 0x0001;   // guidatore (porta e sedile della prima fila a sinistra)

    private static Handler h;
    private static Context app;
    private static String lastData, lastTrip;
    private static IBinder dataSvc, hotSvc;
    private static boolean dataBound, hotBound;
    private static String dataWhy = "non ancora cercato", hotWhy = "non ancora cercato";

    private StudioAuto() {}

    public static synchronized void start(Context c) {
        if (h != null || c == null) return;
        app = c.getApplicationContext();
        HandlerThread t = new HandlerThread("mg4-studio-auto");
        t.start();
        h = new Handler(t.getLooper());
        h.postDelayed(StudioAuto::tick, FIRST_MS);
    }

    private static void tick() {
        try {
            if (StartGuard.unlocked(app)) {   // nessuna lettura prima dello sblocco
                bindOnce();
                String d = dati4g();
                if (!d.equals(lastData)) {
                    Diag.put("studio.dati4g", d + (lastData == null ? "" : " · cambiato (prima: " + lastData + ")"));
                    lastData = d;
                }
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

    // ---- dati 4G -----------------------------------------------------------------------------------------------------

    private static String dati4g() {
        StringBuilder sb = new StringBuilder();
        VehicleClient v = SelfCheck.vehicle();
        IBinder tbox = v != null && v.last().connected ? v.subService(16) : null;
        sb.append("T-Box ITboxService (hub 16): ");
        if (tbox == null) sb.append(v == null || !v.last().connected ? "servizio veicolo non collegato" : "servizio assente");
        else sb.append("pronto ").append(readBool(tbox, TBOX, 3)).append(" · collegato ").append(readBool(tbox, TBOX, 4))
                .append(" · rete dati getWANStatus ").append(readInt(tbox, TBOX, 9))
                .append(" · segnale getCSQ ").append(readInt(tbox, TBOX, 8));
        sb.append(" · comando del tasto probabile apnAllowedRequest (codice 6), NON usato");
        sb.append(" · IDataUsageService.getDataEnabled (4): ").append(dataSvc == null ? dataWhy : readBool(dataSvc, DATA_DESC, 4));
        sb.append(" · hotspot IHotspotService.getTetheringEnabled (5): ").append(hotSvc == null ? hotWhy : readBool(hotSvc, HOT_DESC, 5));
        sb.append(" · chiave ").append(KEY).append(": global ").append(setting(0)).append(", system ").append(setting(1))
                .append(", secure ").append(setting(2));
        return sb.toString();
    }

    private static String setting(int ns) {
        try {
            android.content.ContentResolver r = app.getContentResolver();
            String s = ns == 0 ? android.provider.Settings.Global.getString(r, KEY)
                    : ns == 1 ? android.provider.Settings.System.getString(r, KEY) : android.provider.Settings.Secure.getString(r, KEY);
            return s == null ? "assente" : s;
        } catch (Throwable e) {
            return "errore " + e.getClass().getSimpleName();
        }
    }

    /** Collegamento (solo lettura) ai servizi delle impostazioni di sistema SAIC, una volta per avvio. */
    private static void bindOnce() {
        if (!dataBound) {
            dataBound = true;
            dataWhy = bind(DATA_ACTION, true);
        }
        if (!hotBound) {
            hotBound = true;
            hotWhy = bind(HOT_ACTION, false);
        }
    }

    private static String bind(String action, final boolean data) {
        try {
            Intent i = new Intent(action).setPackage(SYS_PKG);
            if (app.getPackageManager().resolveService(i, 0) == null) return "servizio assente (" + SYS_PKG + ")";
            boolean ok = app.bindService(i, new ServiceConnection() {
                @Override
                public void onServiceConnected(ComponentName n, IBinder b) {
                    if (data) dataSvc = b;
                    else hotSvc = b;
                }

                @Override
                public void onServiceDisconnected(ComponentName n) {
                    if (data) dataSvc = null;
                    else hotSvc = null;
                }
            }, Context.BIND_AUTO_CREATE);
            return ok ? "in collegamento" : "collegamento rifiutato";
        } catch (Throwable e) {
            return "errore " + e.getClass().getSimpleName();
        }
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

    private static String readBool(IBinder b, String desc, int code) {
        try {
            return Rpc.callBool(b, desc, code) ? "sì" : "no";
        } catch (Throwable e) {
            return "errore " + e.getClass().getSimpleName();
        }
    }
}
