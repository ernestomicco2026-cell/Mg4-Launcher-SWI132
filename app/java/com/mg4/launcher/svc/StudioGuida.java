// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;

/**
 * 1.0.1 (punto 4b, issue SWI68 #76 di ToniBecause): SOLO STUDIO di abbaglianti automatici e riconoscimento dei cartelli
 * stradali. Regola di Ernesto per le funzioni nuove che toccano l'auto: prima si legge, poi si comanda. Nessun comando,
 * nessun tasto visibile.
 * <p>
 * Fonti trovate nel firmware SWI132 R43 (app VehicleSettings_my24_ll: HighBeamModel/HighBeamPresenter,
 * AutoHighBeamFragment, onTsrStateChanged, SLIFWarningSwitch), tutte nel hub CarAdapterService (codici dai campi
 * TRANSACTION_* delle classi $Stub, gli stessi di {@link GetterTable}):
 * <ul>
 *   <li>abbaglianti automatici: com.saicmotor.carapi.lamp.ICarLampService (hub 13) getHighBeamState 5 / setHighBeamState
 *   4; dotazione da ICarConfigService (hub 2) getIhcTypeConfig 39 (IHC_TYPE_EQUIPPED / NOT_EQUIPPED) e getLampIhcConfig
 *   16 (LAMP_CONFIG_DATA_IHC_PACKAGE).</li>
 *   <li>cartelli: com.saicmotor.carapi.vs.ICarVehicleSettingService (hub 8) getTsrStatus 141 / setTsrStatus 140; avviso
 *   del limite (SLIF) getSLIFWarningState 53 / setSLIFWarningState 52; suono del limite getSpeedLimitSoundMode 182 /
 *   setSpeedLimitSoundMode 181; dotazione ICarConfigService getVehicleSpeedLimitConfigData 66.</li>
 * </ul>
 * Si leggono all'avvio (appena il servizio veicolo è collegato) e poi ogni minuto; nel log solo quando un valore cambia.
 * Se l'auto permette il cambio in marcia: dalle sole stringhe del firmware non si capisce (non c'è un controllo della
 * marcia accanto a questi metodi): si scrive «non indicato dal firmware».
 */
public final class StudioGuida {
    private static final long FIRST_MS = 10_000, EVERY_MS = 60_000;
    private static Handler h;
    private static String lastHigh, lastSign;

    /** Valori letti di una riga precedente (dopo «stato»), per la nota «prima». */
    private static String stato(String line) {
        int i = line.indexOf("· stato ");
        return i < 0 ? line : line.substring(i + 8);
    }

    private StudioGuida() {}

    public static synchronized void start() {
        if (h != null) return;
        HandlerThread t = new HandlerThread("mg4-studio-guida");
        t.start();
        h = new Handler(t.getLooper());
        h.postDelayed(StudioGuida::tick, FIRST_MS);
    }

    private static void tick() {
        try {
            VehicleClient v = SelfCheck.vehicle();
            if (v == null || !v.last().connected) {
                h.postDelayed(StudioGuida::tick, FIRST_MS);
                return;
            }
            IBinder cfg = v.subService(2), lamp = v.subService(13), vs = v.subService(8);
            String high = "fonte ICarLampService.getHighBeamState (hub 13, codice 5; comando setHighBeamState 4, NON usato) · stato "
                    + read(lamp, "com.saicmotor.carapi.lamp.ICarLampService", 5)
                    + " · dotazione getIhcTypeConfig " + read(cfg, "com.saicmotor.carapi.config.ICarConfigService", 39)
                    + " · getLampIhcConfig " + read(cfg, "com.saicmotor.carapi.config.ICarConfigService", 16)
                    + " · in marcia: non indicato dal firmware";
            String sign = "fonte ICarVehicleSettingService.getTsrStatus (hub 8, codice 141; comando setTsrStatus 140, NON usato) · stato "
                    + read(vs, "com.saicmotor.carapi.vs.ICarVehicleSettingService", 141)
                    + " · avviso limite getSLIFWarningState " + read(vs, "com.saicmotor.carapi.vs.ICarVehicleSettingService", 53)
                    + " · suono limite getSpeedLimitSoundMode " + read(vs, "com.saicmotor.carapi.vs.ICarVehicleSettingService", 182)
                    + " · dotazione getVehicleSpeedLimitConfigData " + read(cfg, "com.saicmotor.carapi.config.ICarConfigService", 66)
                    + " · in marcia: non indicato dal firmware";
            // 1.0.2 (punto 6): i tasti restano nascosti finché non si conoscono i valori dei comandi; la riga dice
            // anche la marcia e il valore di prima, così quando l'utente cambia la funzione dall'app originale si vede
            // quale numero vuol dire acceso e quale spento
            int g = VehicleClient.gear();
            String gear = " · marcia " + (g == Integer.MIN_VALUE ? "?" : g == 1 ? "P" : String.valueOf(g));
            if (!high.equals(lastHigh)) {
                Diag.put("studio.abbaglianti", high + gear + (lastHigh == null ? "" : " · cambiato (prima: " + stato(lastHigh) + ")"));
                lastHigh = high;
            }
            if (!sign.equals(lastSign)) {
                Diag.put("studio.cartelli", sign + gear + (lastSign == null ? "" : " · cambiato (prima: " + stato(lastSign) + ")"));
                lastSign = sign;
            }
        } catch (Throwable e) {
            Diag.put("studio.abbaglianti", "lettura non riuscita: " + e.getClass().getSimpleName());
        }
        h.postDelayed(StudioGuida::tick, EVERY_MS);
    }

    private static String read(IBinder b, String desc, int code) {
        if (b == null) return "servizio assente";
        try {
            return String.valueOf(Rpc.callInt(b, desc, code));
        } catch (Throwable e) {
            return "errore " + e.getClass().getSimpleName();
        }
    }
}
