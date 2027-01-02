// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;

import java.util.HashMap;
import java.util.Map;

/**
 * Veicolo, versione SWI132 (MG4 MY24). I servizi e i codici dei comandi sono identici alla SWI69 (EH32 Color Radio),
 * verificati nel firmware SWI132-29958-1100R43 (carapi, LocalBinder.queryClient, CarBMSManager, YFVehicleProperty):
 * <ul>
 *   <li>com.saicmotor.caradapter: "hub" (ICarAdapterService.queryClient(codice)) che restituisce i binder di
 *       ricarica, clima, luci, configurazione, quadro e impostazioni veicolo, come la home originale (carapi);</li>
 *   <li>gestore batteria "bms" del CarService (CarBms): percentuale, potenza e i comandi di ricarica, come la
 *       pagina Gestione ricarica dell'app Energia (com.saicmotor.saicev, schede EH32 EU/UK);</li>
 *   <li>proprietà del CarService (CarProps): pressione pneumatici e temperatura interna.</li>
 * </ul>
 */
public final class VehicleClient {
    private static final String PKG = "com.saicmotor.caradapter";
    private static final String ACTION = "com.saicmotor.caradapter.CarAdapterService";

    private static final String HUB = "com.saicmotor.carapi.ICarAdapterService";
    private static final int HUB_QUERY_CLIENT = 1;
    private static final int BIND_EV = 4, BIND_HVAC = 7, BIND_CONFIG = 2, BIND_LAMP = 13, BIND_IPK = 5, BIND_VS = 8;

    private static final String EV = "com.saicmotor.carapi.ev.ICarEvService";
    private static final int EV_PERCENT = 3;          // int  getChargePercentChange
    private static final int EV_STATUS = 4;           // int  getChargeStatus (stessi codici della SWI68)
    private static final int EV_REMAIN_TIME = 6;      // int  getChargingRemainTime (minuti)
    private static final int EV_DISCHG_TIME = 7;      // int  getDisChargingRemainTime
    private static final int EV_UNITS = 11;           // int  getDistanceUnits (0 = km, 1 = miglia)
    private static final int EV_RANGE = 12;           // int  getCurrentRange
    private static final int EV_CHG_CTRL = 20;        // int  getChargeCtrlStatus
    private static final int EV_DISCHG_CTRL = 24;     // int  getDisChargeCtrl
    /** 0.3.5 (solo studio, sola lettura): getDrivingBatteryHeatStatus (13 = set, MAI usato). */
    public static final int CTRL_START = 1, CTRL_STOP = 2, CTRL_PREPARING = 3;
    /** Correnti di ricarica AC ammesse dall'auto (codici 1..4, CarBMSManager.ALTNG_CHRG_CRNT_*). */
    public static final String[] CURRENT_LABELS = {"6 A", "8 A", "16 A", "Max"};

    private static final String AC = "com.saicmotor.carapi.hvac.ICarHvacService";
    private static final int AC_SWITCH_POWER = 5;     // void switchHvacPowerStatus()
    private static final int AC_GET_POWER = 6;        // bool getHvacPowerStatus
    private static final int AC_SWITCH_AUTO = 9;      // void switchAutoStatus()
    private static final int AC_GET_AUTO = 10;        // bool getAutoStatus
    private static final int AC_SET_FAN = 19;         // void setFanSpeed(int)
    private static final int AC_GET_FAN = 20;         // int  getFanSpeed
    private static final int AC_SET_DRV_TEMP = 21;    // void setDriverTemperature(float)
    private static final int AC_GET_DRV_TEMP = 22;    // float getDriverTemperature
    private static final int AC_GET_OUT_TEMP = 25;    // float getOutSideTemperature
    private static final int AC_SWITCH_AC = 7, AC_GET_AC = 8;                 // switchACStatus / getACStatus
    private static final int AC_SWITCH_DEFROST = 27, AC_GET_DEFROST = 28;     // parabrezza
    /**
     * 0.3.5: direzione dell'aria e lunotto (ICarHvacService R43). setFanDirection(int) 17 / getFanDirection 18 con gli
     * stessi sette modi SAIC di AirflowModes (verificato nell'app clima EH32, HvacMainFragment.onBlowClicked:
     * 0 viso, 1 viso+piedi, 2 piedi, 3 parabrezza+piedi, 4 parabrezza, 5 tutti, 6 parabrezza+viso).
     * switchRearDefrostStatus 29 (commuta, senza argomenti) / getRearDefrostStatus 30 (boolean).
     */
    private static final int AC_SET_FAN_DIR = 17, AC_GET_FAN_DIR = 18;
    private static final int AC_SWITCH_REAR_DEFROST = 29, AC_GET_REAR_DEFROST = 30;
    // ricircolo, come la barra clima della home originale: "cambia" senza argomenti; 0 interno, 1 esterno, 2 auto
    private static final int AC_SWITCH_LOOP = 15, AC_GET_LOOP = 16;
    // SWI132: sedili e volante riscaldati, come l'app Clima originale HVAC_my24_ll (HvacManager / t11_eh32):
    // switchSeatHeatStatus(sedile) = "premuto" (l'auto passa al livello successivo), getSeatHeatStatus(sedile) 0..3,
    // setSteeringWheelHeatStatus(1) = "premuto" (commuta), getSteeringWheelHeatStatus 3 = acceso
    private static final int AC_SWITCH_SEAT_HEAT = 31, AC_GET_SEAT_HEAT = 32, AC_SET_WHEEL_HEAT = 70, AC_GET_WHEEL_HEAT = 71;
    private static final int SEAT_DRIVER = 1, SEAT_PASSENGER = 2;
    // chiavi dello stato "previsto" (diverse dai codici già usati)
    private static final int K_SEAT_L = 70032, K_SEAT_R = 70033, K_WHEEL = 70071;

    // fendinebbia, come la schermata dell'auto originale: set(1) = "premuto" (commuta), get 1 = acceso
    private static final String LAMP = "com.saicmotor.carapi.lamp.ICarLampService";
    private static final int LAMP_SET_REAR_FOG = 30, LAMP_GET_REAR_FOG = 31, LAMP_SET_FRONT_FOG = 40, LAMP_GET_FRONT_FOG = 41;
    // 0.3.1: anabbaglianti, luci di posizione e posizione del comando luci, come la home originale SWI132 (ModeManager:
    // getDipdBeamLghtStatus / getVehSideLightMode / getLightSwitchPosition, schermata a riposo ScreenOffView)
    private static final int LAMP_GET_DIPPED = 42, LAMP_GET_SIDE = 43, LAMP_GET_SWITCH = 44;
    private static final String CONFIG = "com.saicmotor.carapi.config.ICarConfigService";
    private static final int CONFIG_RVC_AVM = 11;
    private static final int CONFIG_FRONT_FOG = 60;   // getFrontFrogConfigData: 0 = fendinebbia anteriori presenti
    // assistenza alla guida, come l'app Impostazioni veicolo originale (SWI69 R45, verificata identica su SWI132 R43)
    private static final int CONFIG_LKA = 20;         // getLkaConfigData: 0 = LKA presente, 1 assente
    private static final int CONFIG_ONE_PEDAL = 43;
    // SWI132, come HvacService originale: getCarModelConfigData, getSeatHeatingConfigData (2 = sedili riscaldati
    // assenti), getSteeringWheelHeatConfig (0 = volante riscaldato presente, solo sui modelli EH32 elencati sotto)
    private static final int CONFIG_CAR_MODEL = 8, CONFIG_SEAT_HEAT = 23, CONFIG_WHEEL_HEAT = 52;
    /** AppCache.hasSteeringWheelHeatEH32CarModeConfig() dell'app Clima SWI132. */
    private static final int[] WHEEL_HEAT_MODELS = {69, 130, 131, 166, 173, 177, 132, 198, 200};   // getOnePedalConfig: 0 = One Pedal presente (H17A), 1 assente
    private static final String VS = "com.saicmotor.carapi.vs.ICarVehicleSettingService";
    // LKA (getLasMode/setLasMode): 0 nessuna richiesta, 1 spento, 2 LDW, 3 LDP, 4 LKA, 5 ELK
    private static final int VS_SET_LAS = 30, VS_GET_LAS = 31;
    // One Pedal: setSignalPedalState / getSignalPedalState (1 acceso, 0 spento) / getSignalPedalEnable (blocco:
    // 1 limite di carica, 2 sistema frenante, 3 condizioni, 0 nessuno)
    private static final int VS_SET_OPD = 162, VS_GET_OPD = 163, VS_GET_OPD_INHIBIT = 164;
    // chiavi dello stato "previsto" (diverse dai codici delle luci: 31 è anche il retronebbia)
    private static final int K_LKA = 80031, K_OPD = 80163;
    // assistente di guida (ACC/TJA) e pedale del freno (0.3.8 / 0.2.5): stesse proprietà dell'auto della SWI68
    private static final int VS_SET_ACC_TJA = 152, VS_GET_ACC_TJA = 153, VS_SET_PEDAL = 156, VS_GET_PEDAL = 157;
    private static final int K_ACC_TJA = 80153, K_PEDAL = 80157;
    /**
     * 0.3.9 (SWI68 1.2.0 punto 10, sulla SWI132): modalità di guida, recupero e voci Custom dal servizio impostazioni
     * veicolo (CarAdapterService R43, CarAdapterSettingManager → proprietà 0x2140a17c, 0x2140a191, 0x2140a18c-e):
     * setDrivingMode 62 / getDrivingMode 63 (2 Eco, 3 Normal, 4 Sport, 6 Snow, 7 Custom: verificato nella SystemUI R43,
     * DrivingModeTile); setRegenerativeLevel 159 / getRegenerativeLevel 160 (0 Basso, 1 Medio, 2 Alto, 3 Adattivo:
     * verificato nella SystemUI R43, RegenerativeTile);
     * getRegenerativeLevelEnable 161 solo nel log (significato non noto); Custom: potenza setDrivingPowerTrainMode 82 /
     * get 83 con 2/3/4 (scala delle modalità, come dice MG4 Control per A9; proprietà 0x2140a18c, accanto a sterzo
     * 0x2140a18d e pedale del freno 0x2140a18e: le tre voci Custom), sterzo setSteeringMode 154 / get 155,
     * pedale del freno 156/157 (gli stessi del "Pedale freno" di prima).
     */
    private static final int VS_SET_DRIVE_MODE = 62, VS_GET_DRIVE_MODE = 63, VS_SET_REGEN = 159, VS_GET_REGEN = 160,
            VS_GET_REGEN_ENABLE = 161, VS_SET_POWERTRAIN = 82, VS_GET_POWERTRAIN = 83, VS_SET_STEERING = 154, VS_GET_STEERING = 155;
    private static final int K_DRIVE_MODE = 80063, K_REGEN = 80160, K_POWERTRAIN = 80083, K_STEERING = 80155;
    private static final String IPK = "com.saicmotor.carapi.ipk.ICarIpkService";
    private static final int IPK_TYRE_UNIT = 29;      // 0 bar, 1 kPa, 2 psi (scelta dell'utente sul quadro)
    // 0.3.1: giorno/notte e luminosità del quadro (solo per la diagnostica tema.candidati: significato non verificato)
    private static final int IPK_DAY_NIGHT = 23, IPK_DIM_LEVEL = 25;

    /** Ventola come la barra del launcher: 0 = clima spento, 1..11, 15 = automatico. */
    public static final int FAN_OFF = 0, FAN_AUTO = 15;
    private static final int FAN_MIN = 1, FAN_MAX = 11;
    /** Per quanto tempo il valore impostato dall'utente prevale sulle letture (che arrivano in ritardo). */
    private static final long HOLD_MS = 4000;

    /**
     * Temperatura nella barra: MG4 EU/UK su SWI69 va da 16 a 30 °C, con LO = 15,5 e HI = 30,5
     * (CarModel.isTempRange16to30CarModel della home originale). Nel launcher: 15 = "LO", 31 = "HI".
     */
    public static final int TEMP_MIN = 15;   // "LO"
    public static final int TEMP_MAX = 31;   // "HI"
    private static final float CAR_LO = 15.5f, CAR_HI = 30.5f;

    /** Istantanea dello stato del veicolo letta dai servizi. */
    public static final class State {
        public boolean connected;
        /** 1.0.4: presa di ricarica BMS_CHRG_PLUG_CNCTNIO (0 cavo inserito, 1 no, -1 non letta). */
        public int plugProp = -1;
        /**
         * 0.4.5: READY vero da SENSOR_EPTRDY (servizio stato auto SAIC, ICarStateService.getSensorEptrdyState):
         * 1 = READY, 0 = non in READY, -1 = sconosciuto. L'accensione (quadro acceso) NON è READY.
         */
        public int ready = -1;
        public String readySource = "non letto";
        /** 0.4.5: marcia dal servizio stato auto (CarState: 1 P, 2 R, 3 N, 4-11 avanti, 0 tra due marce); -1 non letta. */
        public int gear = -1;
        public float speedKmh = Float.NaN;
        public float soc = -1;            // %
        public int rangeKm = -1;
        public int chargingStatus = -1;   // codici SAIC (uguali alla SWI68), vedi chargeText
        public int predictMinutes = -1;
        public float chargeKw = 0;
        /** 0.3.7: potenza della batteria letta (corrente e tensione BMS valide) in questa lettura. */
        public boolean chargeKwRead;
        /** 1.0.7: tensione della batteria di trazione (getPowerBatteryVol), -1 = non letta. */
        public float batteryVolts = -1;
        public int chargeLimit = -1;      // % (convertito dal codice SAIC)
        public int chargeLimitCode = -1;  // 1..7
        public int currentLimit = -1;     // 1..4 (6 A, 8 A, 16 A, Max), 0 = non disponibile
        public int chargeLock = -1;       // 0.4.0 (punto 6): 1 bloccata, 2 sbloccata, -1 non letta
        public int chargeControl = -1;    // 1 in carica, 2 fermo, 3 in preparazione
        public int dischargeControl = -1; // idem per il V2L
        public int dischargeLimit = -1;   // % sotto cui il V2L si ferma
        public int dischargeMinutes = -1;
        public boolean bmsAvailable;
        public int distUnit = -1;         // 0 km, 1 miglia (dal quadro)
        public int tyreUnitCluster = -1;  // unità pressione del quadro: 0 bar, 1 kPa, 2 psi
        public int dischargeStatus = -1;
        public int loopMode = -1;         // ricircolo: 0 interno, 1 esterno, 2 auto, -1 non supportato
        public int acTemp = -1;           // 15 = LO, 16..30, 31 = HI
        public int hvacPower = -1;
        public int acOn = -1, autoOn = -1, defrostOn = -1;   // 1 acceso, 0 spento, -1 sconosciuto
        /** 0.3.5: direzione dell'aria (modi SAIC 0..6) e lunotto (1 acceso, 0 spento); -1 non disponibile. */
        public int blowerMode = -1, rearDefrostOn = -1;
        /** Riscaldamento batteria DRVNG_PTC_HEAT: 0.4.9 letto 0 acceso, 1 spento, altro non disponibile (vedi heatOn); MIN_VALUE non leggibile. */
        public int batteryHeat = Integer.MIN_VALUE;
        public int seatLeft = -1, seatRight = -1;          // 0..3, -1 non disponibile (dalla configurazione dell'auto)
        /** 0.3.1: limite di ricarica supportato (lettura valida dal gestore batteria). */
        public boolean chargeLimitSupported;
        /** 0.3.1: ricarica programmata (come l'app Energia): -1 non supportata, 0 spenta, 1 attiva; orari "HH:MM". */
        public int scheduled = -1;
        public String schedStart = "", schedEnd = "";
        /** 0.3.1: fari (1 accesi, 0 spenti, -1 non leggibili). */
        public int headlights = -1;
        /**
         * 0.5.5 (SWI69 0.6.5): figura dell'auto con «Luci e gomme» accesa. Abbaglianti 0/1 (MAIN_BEAM_LGHT), leva delle
         * frecce 0/1/2/3 ({@link TurnSignal}), temperatura gomme in °C (AS, AD, PS, PD); -1 / NaN = non letti.
         * Letture nuove solo in P e ferma, a schermo acceso; in marcia restano i valori che il launcher legge già.
         */
        public int highBeam = -1, lever = -1;
        /** 1.0.5: la leva è stata letta davvero (in P) e quando è cominciata la lettura (uptime). */
        public boolean leverRead;
        public long leverAt;
        public float[] tireTemp = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
        /** 0.3.1: fonte della temperatura interna ("" = nessuna fonte valida). */
        public String insideSource = "";
        public int wheelHeat = -1;                         // 1 acceso, 0 spento, -1 non disponibile
        public float[] tireBar = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};   // AS, AD, PS, PD
        public float insideTemp = Float.NaN;
        /** 0.3.8: configurazione delle telecamere (ICarConfigService 11), MIN_VALUE non ancora letta. */
        public int cameraConfig = Integer.MIN_VALUE;
        public int rearFog = -1, frontFog = -1;           // 1 acceso, 0 spento, -1 non disponibile
        public boolean hasFrontFog;
        public int lka = -1;              // 1 acceso, 0 spento, -1 non disponibile
        public int lkaMode = -1;          // valore grezzo dell'auto (vedi VS_GET_LAS)
        /** Assistente di guida (valori dell'auto): 1 ACC, 2 TJA, 4 spento; -1 non disponibile. */
        public int accTja = -1;
        /** Sensibilità del pedale del freno: 1 Comfort, 0 Medium, 2 Sport; -1 non disponibile. */
        public int pedal = -1;
        /** 0.3.9: modalità di guida 2 Eco, 3 Normal, 4 Sport, 6 Snow, 7 Custom; -1 non disponibile. */
        public int driveMode = -1;
        /** 0.3.9: recupero 0 Basso, 1 Medio, 2 Alto, 3 Adattivo; -1 non disponibile. */
        public int regen = -1;
        /** 0.3.9: recupero bloccato dall'auto (sulla SWI132 non si sa leggere: sempre false, decide la rilettura). */
        public boolean regenLocked;
        /** 0.3.9: voci Custom potenza (2/3/4 sulla SWI132) e sterzo (1/2/3); -1 non disponibile. */
        public int powertrain = -1, steering = -1;
        public int opd = -1;              // One Pedal Drive: 1 acceso, 0 spento, -1 non disponibile
        public int opdInhibit;            // motivo del blocco OPD (1 in carica, 2 sistema, 3 condizioni), 0 nessuno
        public int fanLevel = -1;         // 0 spenta, 1..max, 15 auto
        public int fanMin = FAN_MIN, fanMax = FAN_MAX;
        public float outsideTemp = -10000f;   // °C
    }

    public interface Listener {
        void onVehicleState(State s);
    }

    private final Context ctx;
    private final ServiceLink hub;
    private final CarBms bms;
    private final Map<Integer, IBinder> subs = new HashMap<>();
    private final HandlerThread thread = new HandlerThread("mg4-vehicle");
    private Handler bg;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private volatile State last = new State();
    private volatile int pendingTemp = -1, pendingFan = -1;
    private volatile int heldTemp = -1, heldFan = -1;
    private volatile long tempHoldUntil, fanHoldUntil;
    private boolean running;

    public VehicleClient(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        hub = new ServiceLink(ctx, "veicolo", ServiceLink.byAction(PKG, ACTION));
        bms = new CarBms(ctx);
        hub.setOnConnected(() -> {
            synchronized (subs) {
                subs.clear();
            }
            if (bg != null) bg.post(this::poll);
        });
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public State last() {
        return last;
    }

    public void start() {
        if (running) return;
        running = true;
        if (bg == null) {
            thread.start();
            bg = new Handler(thread.getLooper());
        }
        hub.start();
        bms.start();
        bg.post(loop);
        // 1.0.2 (aggiunta D): la home mette l'ascoltatore del consumo prima che il client parta (bg ancora nullo):
        // senza questo il giro della potenza non partiva mai finché non si cambiava l'opzione
        if (powerListener != null || powerWanted) restartPower();
    }

    public void stop() {
        pause();
        hub.stop();
    }

    /** Sospende le letture (launcher non visibile) senza scollegarsi dai servizi. */
    public void pause() {
        running = false;
        if (bg != null) {
            bg.removeCallbacks(loop);
            bg.removeCallbacks(powerLoop);
        }
    }

    // ---- 1.0.7: consumo istantaneo (potenza della batteria) ------------------------------------------------------
    /** kW smussati: positivo = consumo, negativo = recupero; NaN = non leggibile. Sul thread principale. */
    public interface PowerListener {
        void onPower(float kw);
    }

    private volatile PowerListener powerListener;
    private float powerSmooth = Float.NaN;
    /** 1.0.3 (punto 5B, grafico dei consumi di rocchellid): ultimo valore smussato, lo stesso della barra del consumo. */
    private volatile float powerShown = Float.NaN;
    /** 1.0.3 (punto 5B): lettura della potenza anche senza la barra del consumo, SOLO con il grafico acceso. */
    private volatile boolean powerWanted;

    /** kW smussati dell'ultima lettura (NaN se non letta o giro fermo). */
    public float powerNow() {
        return powerShown;
    }

    /**
     * 1.0.3 (punto 5B): il grafico dei consumi chiede la lettura continua della potenza (2 volte al secondo, come la barra).
     * Parte solo con il grafico acceso e si ferma quando lo si spegne o si spegne l'auto: con il grafico spento il
     * launcher legge come prima.
     */
    public void setKeepPower(boolean on) {
        if (powerWanted == on) return;
        powerWanted = on;
        if (!on) powerShown = Float.NaN;
        restartPower();
    }
    private static volatile boolean powerLogged;
    private static final long POWER_MS = 500;   // al massimo 2 volte al secondo

    /**
     * Potenza istantanea = corrente × tensione della batteria di trazione (IVehicleChargingService 7
     * getActualChargingCurrent, 64 getPowerBatteryVol): nei log, a ricarica ferma, la corrente è positiva in consumo e
     * negativa in recupero. Solo letture. null = ferma. Solo mentre il launcher è visibile (pause() la ferma).
     */
    public void setPowerListener(PowerListener l) {
        powerListener = l;
        restartPower();
    }

    /**
     * Riparte da zero il giro della potenza. Tutto sul thread di sfondo: lì il giro non può essere a metà, quindi non
     * restano mai due giri insieme (che leggerebbero 4 volte al secondo).
     */
    private void restartPower() {
        Handler h = bg;
        if (h == null) return;
        h.post(() -> {
            h.removeCallbacks(powerLoop);
            powerSmooth = Float.NaN;
            if (powerListener != null || powerWanted) h.post(powerLoop);
        });
    }

    /** Toglie l'ascoltatore solo se è ancora quello dato (una home ricostruita ha già messo il suo). */
    public void clearPowerListener(PowerListener l) {
        if (powerListener == l) setPowerListener(null);
    }

    private final Runnable powerLoop = new Runnable() {
        @Override
        public void run() {
            PowerListener l = powerListener;
            if ((l == null && !powerWanted) || !running) return;
            float kw = Float.NaN;
            try {
                CarProps p = props;
                if (p != null && p.ready()) {
                    float a = p.getFloat(BMS_PACK_CRNT), v = p.getFloat(BMS_PACK_VOL);
                    // tensione fuori scala o corrente assurda = dato non valido
                    if (!Float.isNaN(a) && !Float.isNaN(v) && v > 100 && v < 1000 && Math.abs(a) < 1000) kw = currentSign() * a * v / 1000f;
                    if (!powerLogged) {
                        powerLogged = true;
                        Diag.put("consumo.fonte", "CarService BMS_PACK_CRNT 0x2160f407 × BMS_PACK_VOL 0x2160f406 (come l'app Energia SWI132) · "
                                + (Float.isNaN(kw) ? "non leggibile (" + a + " A / " + v + " V)"
                                : String.format(java.util.Locale.US, "primo valore %.1f A × %.0f V = %.1f kW · segno %s", a, v, kw, signNote())));
                    }
                }
            } catch (Exception ignored) {
            }
            // smussatura esponenziale: la barra non balla a ogni lettura
            if (Float.isNaN(kw)) powerSmooth = Float.NaN;
            else powerSmooth = Float.isNaN(powerSmooth) ? kw : powerSmooth + 0.3f * (kw - powerSmooth);
            powerShown = powerSmooth;
            final float out = powerSmooth;
            main.post(() -> {
                PowerListener cur = powerListener;
                if (cur != null) cur.onPower(out);
            });
            if (bg != null) bg.postDelayed(this, POWER_MS);
        }
    };

    /**
     * 0.3.6: BMS_PACK_CRNT / BMS_PACK_VOL del CarService (proprietà SAIC lette dall'app Energia della SWI132, firmware R43).
     * Il segno della corrente sulla SWI132 non è verificato in auto: si impara in ricarica (la corrente che entra nella
     * batteria è "recupero"): se in ricarica la corrente è positiva il segno si inverte. Finché non si è vista una
     * ricarica vale come la SWI68 (positiva = consumo). Salvato nelle preferenze (consumoSegno).
     */
    static final int BMS_PACK_CRNT = 0x2160f407, BMS_PACK_VOL = 0x2160f406;
    private int signCache;

    private int currentSign() {
        if (signCache == 0) signCache = ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).getInt("consumoSegno", 1);
        return signCache;
    }

    private String signNote() {
        return ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).contains("consumoSegno")
                ? (currentSign() > 0 ? "imparato in ricarica: positiva = consumo" : "imparato in ricarica: positiva = recupero")
                : "non ancora visto in ricarica: positiva = consumo (da verificare)";
    }

    /** In ricarica vera (cavo inserito, corrente di almeno 3 A) si impara il segno; una riga di log quando cambia. */
    private void learnSign(State s) {
        CarProps p = props;
        if (p == null || !p.ready() || !isCharging(s.chargingStatus)) return;
        float a = p.getFloat(BMS_PACK_CRNT);
        if (Float.isNaN(a) || Math.abs(a) < 3f) return;
        int sign = a > 0 ? -1 : 1;   // entra nella batteria = recupero (negativo)
        android.content.SharedPreferences sp = ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        if (sp.getInt("consumoSegno", 0) == sign) return;
        sp.edit().putInt("consumoSegno", sign).apply();
        signCache = sign;
        Diag.put("consumo.segno", "imparato in ricarica: corrente " + String.format(java.util.Locale.US, "%.1f", a) + " A → "
                + (sign > 0 ? "positiva = consumo" : "positiva = recupero"));
    }

    /** true se la potenza della batteria si legge (per mostrare l'opzione nelle impostazioni). */
    public static boolean powerReadable(State s) {
        return s != null && s.connected && s.batteryVolts > 100 && s.batteryVolts < 1000;
    }

    public void resume() {
        if (bg == null || running) return;
        running = true;
        bg.post(loop);
        if (powerListener != null || powerWanted) restartPower();
    }

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            poll();
            bg.postDelayed(this, 2000);
        }
    };

    /** 0.3.6 (diagnostica completa): servizio del hub (BIND_CODE_CAR_*) per le sole letture; null se non raggiungibile. */
    public IBinder subService(int code) {
        try {
            return sub(code);
        } catch (Throwable e) {
            return null;
        }
    }

    private IBinder sub(int code) throws RemoteException {
        synchronized (subs) {
            IBinder b = subs.get(code);
            if (b != null && b.isBinderAlive()) return b;
        }
        IBinder h = hub.binder();
        if (h == null) return null;
        IBinder b = Rpc.callBinder(h, HUB, HUB_QUERY_CLIENT, p -> p.writeInt(code));
        if (b != null) {
            synchronized (subs) {
                subs.put(code, b);
            }
        }
        return b;
    }

    private void forget(int code) {
        synchronized (subs) {
            subs.remove(code);
        }
    }

    /** Limite di ricarica: codice 1 = 40% … 7 = 100% (CarBMSManager.CHRG_TRGT_SOC_*). */
    static int limitPercent(int code) {
        if (code >= 1 && code <= 7) return (code + 3) * 10;
        return -1;
    }

    /** Temperatura dell'auto (°C, a mezzi gradi) → valore della barra (15 = LO … 31 = HI). */
    static int tempFromCar(float f) {
        if (Float.isNaN(f) || f <= 0) return -1;
        if (f <= CAR_LO + 0.01f) return TEMP_MIN;
        if (f >= CAR_HI - 0.01f) return TEMP_MAX;
        return Math.max(TEMP_MIN + 1, Math.min(TEMP_MAX - 1, Math.round(f)));
    }

    /** Valore della barra → temperatura da inviare all'auto. */
    static float tempToCar(int v) {
        if (v <= TEMP_MIN) return CAR_LO;
        if (v >= TEMP_MAX) return CAR_HI;
        return v;
    }

    private static boolean ok(float v) {
        return !Float.isNaN(v);
    }

    private int distUnit = -1;

    private void poll() {
        State s = new State();
        s.connected = hub.isConnected();
        long now = android.os.SystemClock.uptimeMillis();
        if (s.connected) {
            try {
                IBinder e = sub(BIND_EV);
                if (e != null) {
                    s.soc = Rpc.callInt(e, EV, EV_PERCENT);
                    s.rangeKm = Rpc.callInt(e, EV, EV_RANGE);
                    s.chargingStatus = Rpc.callInt(e, EV, EV_STATUS);
                    s.predictMinutes = Rpc.callInt(e, EV, EV_REMAIN_TIME);
                    s.dischargeStatus = Rpc.callInt(e, EV, EV_DISCHG_CTRL);
                    if (isDischarging(s.chargingStatus)) s.dischargeMinutes = Rpc.callInt(e, EV, EV_DISCHG_TIME);
                    if (distUnit < 0) distUnit = Rpc.callInt(e, EV, EV_UNITS);
                    s.distUnit = distUnit;
                    Diag.put("veicolo.autonomia", s.rangeKm + " (unità " + distUnit + ")");
                    Diag.put("veicolo.statoRicarica", s.chargingStatus);
                    Diag.put("veicolo.minutiRicarica", s.predictMinutes);
                    Diag.put("veicolo.comandoRicarica(ev)", Rpc.callInt(e, EV, EV_CHG_CTRL));
                    Diag.put("veicolo.statoScarica(V2L)", s.dischargeStatus);
                }
            } catch (Exception ex) {
                Diag.error("ricarica", ex.toString());
                forget(BIND_EV);
            }
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null) {
                    sendPending(a);
                    boolean power = Rpc.callBool(a, AC, AC_GET_POWER);
                    boolean auto = Rpc.callBool(a, AC, AC_GET_AUTO);
                    float drv = Rpc.callFloat(a, AC, AC_GET_DRV_TEMP);
                    int readTemp = tempFromCar(drv);
                    s.acTemp = (now < tempHoldUntil && heldTemp > 0) ? heldTemp : readTemp;
                    int speed = Rpc.callInt(a, AC, AC_GET_FAN);
                    int readFan = !power ? FAN_OFF : auto ? FAN_AUTO : speed;
                    s.fanLevel = (now < fanHoldUntil && heldFan >= 0) ? heldFan : readFan;
                    s.hvacPower = power ? 1 : 0;
                    Studio.hvacPower(s.hvacPower);   // 0.5.8 (SWI69 0.6.8/0.6.9): studio della SystemUI (nessuna lettura in più)
                    s.outsideTemp = Rpc.callFloat(a, AC, AC_GET_OUT_TEMP);
                    // 0.9.3: valore non valido (flag del firmware, come il SystemUI originale) o -40 di "nessun dato": non si mostra
                    float rawOut = s.outsideTemp;
                    int outV = outValid;
                    // 0.3.8/0.2.5: qui "nessun dato" vale 0, uguale a 0 °C veri: lo 0 si mostra solo se l'auto lo dà per valido
                    boolean outBad = outV == 1 || rawOut <= -39.5f || (rawOut == 0f && outV != 0);
                    if (outBad) s.outsideTemp = -10000f;
                    else lastOutside = rawOut;
                    Diag.put("clima.tempEsterna", rawOut + (outV == Integer.MIN_VALUE ? "" : " · validità " + (outV == 0 ? "ok" : outV == 1 ? "NON valida" : String.valueOf(outV)))
                            + (outBad ? " → nascosta" : ""));
                    Diag.put("clima.tempGuidatore", drv + (s.acTemp != readTemp ? " (richiesta " + s.acTemp + ")" : ""));
                    Diag.put("clima.ventola", speed + (auto ? " auto" : "") + (s.fanLevel != readFan ? " (richiesta " + s.fanLevel + ")" : ""));
                    Diag.put("clima.accensione", power);
                    s.acOn = held(AC, AC_GET_AC, Rpc.callBool(a, AC, AC_GET_AC) ? 1 : 0, now);
                    s.autoOn = held(AC, AC_GET_AUTO, auto ? 1 : 0, now);
                    s.defrostOn = held(AC, AC_GET_DEFROST, Rpc.callBool(a, AC, AC_GET_DEFROST) ? 1 : 0, now);
                    Diag.put("clima.ac/auto/sbrinamento", s.acOn + " / " + s.autoOn + " / " + s.defrostOn);
                    // 0.3.5: letture facoltative, isolate (un errore non ferma gli altri comandi)
                    if (fanDirSupported) {
                        try {
                            int mode = Rpc.callInt(a, AC, AC_GET_FAN_DIR);
                            s.blowerMode = held(AC, AC_GET_FAN_DIR, mode >= 0 && mode <= 6 ? mode : -1, now);
                        } catch (Exception ex) {
                            fanDirSupported = false;
                            Diag.put("clima.direzione", "non leggibile: " + ex.getClass().getSimpleName());
                        }
                    }
                    if (rearDefrostSupported) {
                        try {
                            s.rearDefrostOn = held(AC, AC_GET_REAR_DEFROST, Rpc.callBool(a, AC, AC_GET_REAR_DEFROST) ? 1 : 0, now);
                        } catch (Exception ex) {
                            rearDefrostSupported = false;
                            Diag.put("clima.lunotto", "non leggibile: " + ex.getClass().getSimpleName());
                        }
                    }
                    Diag.put("clima.direzione/lunotto", s.blowerMode + " / " + s.rearDefrostOn);
                    if (loopSupported) {
                        try {
                            int loop = Rpc.callInt(a, AC, AC_GET_LOOP);
                            s.loopMode = held(AC, AC_GET_LOOP, loop >= 0 && loop <= 2 ? loop : -1, now);
                            Diag.put("clima.ricircolo", loop + " (0 interno, 1 esterno, 2 auto)");
                        } catch (Exception ex) {
                            loopSupported = false;   // non si richiede più: il pulsante resta nascosto
                            Diag.put("clima.ricircolo", "non supportato: " + ex.getClass().getSimpleName());
                        }
                    }
                    try {
                        readComfort(a, s, now);
                    } catch (Exception ex) {
                        Diag.error("comfort", ex.toString());
                    }
                }
            } catch (Exception ex) {
                Diag.error("clima", ex.toString());
                forget(BIND_HVAC);
            }
            readCluster(s);
        }
        readLamps(s);
        readBms(s, now);
        readCarProps(s);
        s.headlights = DayNight.headlights();
        try {
            readFigure(s);   // 0.5.5: solo con «Luci e gomme» accesa
        } catch (Throwable e) {
            Diag.error("home.figura", e.getClass().getSimpleName());   // ripiego: la figura resta com'era
        }
        readChargeSignals(s);
        // 0.4.2 (SWI68 1.2.3): marcia, velocità a 10 km/h, READY e accensione nella scatola nera, solo quando cambiano
        try {
            long tIgn = android.os.SystemClock.uptimeMillis();
            if (tIgn - boxIgnAt > 5000) {   // accensione riletta al massimo ogni 5 s
                boxIgnAt = tIgn;
                boxIgn = ignitionNow();
            }
            SafetyPause.vehicle(s.gear, s.speedKmh, s.ready, boxIgn);
            // 0.6.5 (SWI68 1.4.4): accensioni vere dell'auto. IgnitionCycle usa i codici SAIC della SWI68 (0 spenta,
            // 1 accessori, 2 accesa); qui c'è IGNITION_STATE di Android (2 spenta, 3 accessori, 4 accesa, 5 avviamento)
            CameraGuard.ignition(ignitionSaic(boxIgn), s.ready);
            if (s.gear >= 0) VehicleEvents.setGear(s.gear);   // 0.5.8 (SWI69 0.6.9): stessa marcia per la rete di sicurezza della retromarcia
        } catch (Throwable ignored) {
        }
        last = s;
        lastShared = s;
        main.post(() -> {
            if (listener != null) listener.onVehicleState(s);
        });
    }

    /** 0.4.2: ultima accensione letta per la scatola nera (IGNITION_STATE), e quando. */
    private int boxIgn = Integer.MIN_VALUE;
    private long boxIgnAt;

    private boolean loopSupported = true;
    private boolean fanDirSupported = true, rearDefrostSupported = true;

    /** Unità della pressione scelta sul quadro (per "Automatica"). */
    private void readCluster(State s) {
        long t = android.os.SystemClock.uptimeMillis();
        if (t - dayNightAt > 10_000) {
            dayNightAt = t;
            try {
                IBinder ipk = sub(BIND_IPK);
                if (ipk != null) DayNight.setCluster(Rpc.callInt(ipk, IPK, IPK_DAY_NIGHT), Rpc.callInt(ipk, IPK, IPK_DIM_LEVEL));
            } catch (Exception e) {
                DayNight.setCluster(Integer.MIN_VALUE, Integer.MIN_VALUE);
            }
        }
        if (clusterUnit != Integer.MIN_VALUE && android.os.SystemClock.uptimeMillis() - clusterAt < 60_000) {
            s.tyreUnitCluster = clusterUnit;
            return;
        }
        try {
            IBinder ipk = sub(BIND_IPK);
            if (ipk != null) {
                clusterUnit = Rpc.callInt(ipk, IPK, IPK_TYRE_UNIT);
                clusterAt = android.os.SystemClock.uptimeMillis();
                Diag.put("tpms.unitàQuadro", clusterUnit + " (0 bar, 1 kPa, 2 psi)");
            }
        } catch (Exception e) {
            forget(BIND_IPK);
        }
        s.tyreUnitCluster = clusterUnit == Integer.MIN_VALUE ? -1 : clusterUnit;
    }

    private int clusterUnit = Integer.MIN_VALUE;
    private long clusterAt, dayNightAt;

    /** Gestore batteria: percentuale con decimali, potenza, limite e comandi di ricarica (come l'app Energia). */
    private void readBms(State s, long now) {
        if (!bms.isReady()) {
            Diag.put("bms.letture", "non disponibile");
            return;
        }
        s.bmsAvailable = true;
        // 0.3.8 (SWI69 0.4.9, issue SWI68 #51): riscaldamento intelligente dalla proprietà BMS DRVNG_PTC_HEAT, come l'app
        // di ricarica originale e MG4 Energia (lettura 0 = acceso, 1 = spento). Prima: ICarEvService 14, letto al contrario.
        s.batteryHeat = batteryHeat();
        float socDsp = bms.getFloat(CarBms.PACK_SOC_DSP);
        if (ok(socDsp) && socDsp >= 0 && socDsp <= 100) s.soc = socDsp;
        int code = bms.getInt(CarBms.CHRG_TRGT_SOC);
        if (code >= 1 && code <= 7) {
            s.chargeLimitCode = code;
            s.chargeLimit = limitPercent(code);
            s.chargeLimitSupported = true;
        }
        Diag.put("ricarica.limite", "supportato " + (s.chargeLimitSupported ? "sì" : "no") + " · valore letto " + code
                + (s.chargeLimit > 0 ? " (" + s.chargeLimit + "%)" : "") + " · scelta " + limitMode);
        readSchedule(s, now);
        int lim = held(SVC_BMS, CarBms.CHRG_TRGT_SOC, s.chargeLimitCode, now);
        if (lim >= 1 && lim != s.chargeLimitCode) {
            s.chargeLimitCode = lim;
            s.chargeLimit = limitPercent(lim);
        }
        int cur = bms.getInt(CarBms.ALTNG_CHRG_CRNT);
        s.currentLimit = held(SVC_BMS, CarBms.ALTNG_CHRG_CRNT, cur >= 0 && cur <= 4 ? cur : -1, now);
        int ctl = bms.getInt(CarBms.CHRG_CTRL);
        s.chargeControl = held(SVC_BMS, CarBms.CHRG_CTRL, ctl == Integer.MIN_VALUE ? -1 : ctl, now);
        int v2x = bms.getInt(CarBms.V2X);
        s.dischargeControl = held(SVC_BMS, CarBms.V2X, v2x == Integer.MIN_VALUE ? -1 : v2x, now);
        int lk = bms.getInt(CarBms.CHRG_LOCK);
        s.chargeLock = held(SVC_BMS, CarBms.CHRG_LOCK, lk == 1 || lk == 2 ? lk : -1, now);
        Diag.putQuiet("ricarica.bloccoPresa", s.chargeLock > 0 ? (s.chargeLock == 1 ? "bloccata" : "sbloccata") : "non letto");
        int dl = bms.getInt(CarBms.V2X_SP_SOC);
        s.dischargeLimit = dl >= 0 && dl <= 7 ? (dl + 1) * 10 : -1;
        float amps = bms.getFloat(CarBms.PACK_CRNT);
        float volts = bms.getFloat(CarBms.PACK_VOL);
        if (ok(amps) && ok(volts)) {
            s.chargeKw = Math.abs(amps * volts) / 1000f;
            s.chargeKwRead = true;
        }
        if (s.rangeKm <= 0) {
            int r = bms.getInt(CarBms.ESTD_ELEC_RNG);
            if (r > 0 && r < 2000) s.rangeKm = r;
        }
        Diag.put("bms.soc", socDsp);
        Diag.put("veicolo.limiteRicarica", "codice " + code + " = " + s.chargeLimit + "%");
        Diag.put("ricarica.comandi", "corrente " + cur + " · avvia/ferma " + ctl + " · V2L " + v2x + " · limite V2L " + dl
                + " · unità " + distUnit);
        Diag.putQuiet("veicolo.correnteA/tensioneV", amps + " / " + volts);
    }

    /** Scelta dell'utente per il limite di ricarica (Automatico / Mostra / Nascondi), solo per la diagnostica. */
    public static volatile String limitMode = "auto";

    /** Ricarica programmata: si mostra solo se l'auto risponde con un interruttore valido (1, 2 o 3) e orari validi. */
    private void readSchedule(State s, long now) {
        if (now - schedAt < 10_000 && schedCache != null) {
            s.scheduled = schedCache[0];
            s.schedStart = schedText[0];
            s.schedEnd = schedText[1];
            return;
        }
        schedAt = now;
        int sw = bms.getInt(CarBms.RESV_SWITCH);
        int sh = bms.getInt(CarBms.RESV_START_H), sm = bms.getInt(CarBms.RESV_START_M);
        int eh = bms.getInt(CarBms.RESV_END_H), em = bms.getInt(CarBms.RESV_END_M);
        boolean timesOk = sh >= 0 && sh <= 23 && sm >= 0 && sm <= 59 && eh >= 0 && eh <= 23 && em >= 0 && em <= 59;
        int st = sw >= 1 && sw <= 3 && timesOk ? (sw == 2 ? 0 : 1) : -1;
        st = held(SVC_BMS, CarBms.RESV_SWITCH, st, now);
        schedCache = new int[]{st};
        schedText[0] = timesOk ? String.format(java.util.Locale.US, "%02d:%02d", sh, sm) : "";
        schedText[1] = timesOk ? String.format(java.util.Locale.US, "%02d:%02d", eh, em) : "";
        s.scheduled = st;
        s.schedStart = schedText[0];
        s.schedEnd = schedText[1];
        Diag.put("ricarica.programmata", (st < 0 ? "non supportata" : st == 1 ? "attiva" : "spenta") + " · interruttore " + sw
                + " · " + sh + ":" + sm + "–" + eh + ":" + em);
    }

    private long schedAt;
    private int[] schedCache;
    private final String[] schedText = {"", ""};

    /** Attiva o spegne la ricarica programmata (stessi valori dell'app Energia: 1 attiva, 2 spenta). */
    public void setScheduled(boolean on) {
        if (bg == null) return;
        hold(SVC_BMS, CarBms.RESV_SWITCH, on ? 1 : 0);
        schedAt = 0;
        bg.post(() -> {
            boolean sent = bms.setInt(CarBms.RESV_SWITCH, on ? 1 : 2);
            Diag.put("ricarica.ultimoComando", "programmata " + (on ? "attiva" : "spenta") + (sent ? " · inviato" : " · non inviato"));
            poll();
        });
    }

    // ---- TPMS e validità della temperatura esterna dal CarService (0.9.5: la temperatura interna non c'è) ----------------------------------------------

    private CarProps props;
    private static volatile CarProps shared;

    /** Lettore del CarService condiviso (null finché il servizio veicolo non l'ha creato). */
    public static CarProps carProps() {
        return shared;
    }

    private long propsAt;
    private final float[] tireCache = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
    private volatile int outValid = Integer.MIN_VALUE;
    private volatile float lastOutside = Float.NaN;

    private void readCarProps(State s) {
        if (props == null) {
            props = new CarProps(ctx);
            props.connect();
            shared = props;
        }
        long now = android.os.SystemClock.uptimeMillis();
        if (props.ready() && now - propsAt > 5000) {
            propsAt = now;
            int[] ids = {CarProps.TIRE_FL, CarProps.TIRE_FR, CarProps.TIRE_RL, CarProps.TIRE_RR};
            StringBuilder raw = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                int v = props.getInt(ids[i]);
                tireCache[i] = CarProps.toBar(v);
                raw.append(i == 0 ? "" : " / ").append(v == Integer.MIN_VALUE ? "?" : String.valueOf(v));
            }
            Diag.put("pneumatici (grezzo AS/AD/PS/PD)", raw);
            // 0.9.3: temperatura esterna, validità (0 valida, 1 non valida)
            outValid = props.getIntQuiet(CarProps.HVAC_TEMPERATURE_OUTCARV);
            readInside(s.outsideTemp);
        }
        System.arraycopy(tireCache, 0, s.tireBar, 0, 4);
        s.insideTemp = insideCache;
        s.insideSource = insideSrc;
        DoorLock.vehicle(props, props.ready());   // 0.6.5 (SWI68 1.4.4, punto 7): stato del blocco, sola lettura
    }

    private volatile float insideCache = Float.NaN;
    private volatile String insideSrc = "";

    /**
     * 0.3.1: temperatura interna solo da una fonte valida. Mai l'esterna al posto dell'interna: un valore uguale all'esterna
     * (HVAC_AMBIENT_TEMPERATURE su queste auto è l'esterna), 0 o fuori scala non vale, e allora si mostra "--".
     */
    private void readInside(float outside) {
        boolean outOk = outside > -60 && outside < 70;
        String[] names = {"HVAC_TEMPERATURE_CURRENT", "HVAC_AMBIENT_TEMPERATURE"};
        int[] ids = {CarProps.HVAC_TEMPERATURE_CURRENT, CarProps.HVAC_AMBIENT_TEMPERATURE};
        StringBuilder d = new StringBuilder();
        float found = Float.NaN;
        String src = "";
        for (int i = 0; i < ids.length; i++) {
            Boolean av = props.available(ids[i]);
            float v = Boolean.FALSE.equals(av) ? Float.NaN : props.getFloat(ids[i]);
            boolean sameAsOut = outOk && !Float.isNaN(v) && Math.abs(v - outside) < 0.6f;
            boolean ok = valid(v) && !sameAsOut;
            d.append(i == 0 ? "" : " · ").append(names[i]).append(' ').append(Float.isNaN(v) ? "non leggibile" : String.valueOf(v))
                    .append(ok ? " valida" : sameAsOut ? " = esterna, scartata" : Float.isNaN(v) ? "" : " non valida");
            if (ok && src.isEmpty()) {
                found = v;
                src = names[i];
            }
        }
        // 0.3.2: proprietà assente su questa auto (elenco già letto) → l'opzione Automatico della temperatura interna si
        // nasconde da sola
        Boolean avCur = props.available(CarProps.HVAC_TEMPERATURE_CURRENT);
        if (avCur != null) {
            android.content.SharedPreferences sp = ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
            if (sp.getBoolean("tempInternaAssente", false) != !avCur) sp.edit().putBoolean("tempInternaAssente", !avCur).apply();
        }
        insideCache = found;
        insideSrc = src;
        Diag.put("clima.tempInterna", (src.isEmpty() ? "-- (nessuna fonte valida)" : found + " da " + src) + " · esterna "
                + (outOk ? String.valueOf(outside) : "non valida") + " · " + d);
    }

    /**
     * Segnali per l'animazione di ricarica (SWI69 R45, famiglia EH32: vale anche per SWI131/SWI132):
     * <ul>
     *   <li>presa: proprietà BMS della SWI68 (YFVehicleProperty BMS_CHRG_PLUG_CNCTNIO 557904904: 0 inserito, 1 no);</li>
     *   <li>0.4.5: READY vero da SENSOR_EPTRDY. Servizio stato auto SAIC: CarAdapterService, codice 11
     *       (BIND_CODE_CAR_STATE), interfaccia com.saicmotor.carapi.carstate.ICarStateService, 8 = getSensorEptrdyState
     *       (CarState: 1 READY, 0 non READY), 3 = isServiceReady, 5 = getGearState. Con il servizio non pronto o un
     *       errore READY resta sconosciuto. L'accensione (2 = quadro acceso) non si usa più come READY;</li>
     *   <li>velocità PERF_VEHICLE_SPEED.</li>
     * </ul>
     */
    private static final int BIND_STATE = 11, ST_SERVICE_READY = 3, ST_GEAR = 5, ST_EPTRDY = 8;
    private static final String STATE_DESC = "com.saicmotor.carapi.carstate.ICarStateService";
    private volatile int plugCache = -1;

    private void readChargeSignals(State s) {
        if (props != null && props.ready()) {
            String[] why = new String[1];
            Integer plug = props.readLight(CarProps.BMS_CHRG_PLUG_CNCTNIO, false, why);
            plugCache = plug == null ? -1 : plug;
            Diag.putQuiet("ricarica.presa.segnale", plug == null ? "non letta (" + why[0] + ")" : (plug == 0 ? "cavo inserito" : "cavo non inserito") + " (" + plug + ")");
        }
        s.plugProp = plugCache;
        s.speedKmh = speedKmh();
        // 0.3.6: tensione della batteria di trazione (per l'opzione del consumo istantaneo) e segno della corrente
        if (props != null && props.ready()) {
            float bv = props.getFloat(BMS_PACK_VOL);
            s.batteryVolts = Float.isNaN(bv) ? -1 : bv;
            try {
                learnSign(s);
            } catch (Throwable ignored) {
            }
        }
        try {
            IBinder st = sub(BIND_STATE);
            if (st == null) {
                s.readySource = "servizio stato auto non disponibile";
            } else {
                Boolean ok = Rpc.call(st, STATE_DESC, ST_SERVICE_READY, Rpc.NONE, p -> p.readInt() != 0);
                int r = Rpc.callInt(st, STATE_DESC, ST_EPTRDY);
                int g = Rpc.callInt(st, STATE_DESC, ST_GEAR);
                if (ok == null || !ok) s.readySource = "SENSOR_EPTRDY, servizio non pronto";
                else if (r == 0 || r == 1) {
                    s.ready = r;
                    s.readySource = "SENSOR_EPTRDY";
                } else s.readySource = "SENSOR_EPTRDY valore " + (r == Integer.MIN_VALUE ? "non letto" : String.valueOf(r));
                if (ok != null && ok && g != Integer.MIN_VALUE && g >= 0 && g <= 11) {
                    g = gearD(g);
                    s.gear = g;
                    gearNow = g;
                }
            }
        } catch (Exception e) {
            s.readySource = "SENSOR_EPTRDY errore " + e.getClass().getSimpleName();
        }
        Diag.putQuiet("auto.ready", "ready " + s.ready + " (" + s.readySource + ") · marcia " + gearName(s.gear));
    }

    /** Nome della marcia del servizio stato auto, per i log. */
    public static String gearName(int g) {
        switch (g) {
            case -1: return "non letta";
            case 0: return "tra due marce";
            case 1: return "P";
            case 2: return "R";
            case 3: return "N";
            default: return "D (" + g + ")";
        }
    }

    /** Temperatura interna leggibile? true / false, null finché non si sa (CarService non ancora pronto). */
    public static Boolean insideAvailable() {
        CarProps p = shared;
        if (p == null) return null;
        Boolean a = p.available(CarProps.HVAC_TEMPERATURE_CURRENT), b = p.available(CarProps.HVAC_AMBIENT_TEMPERATURE);
        if (Boolean.TRUE.equals(a) || Boolean.TRUE.equals(b)) return true;
        if (Boolean.FALSE.equals(a) && Boolean.FALSE.equals(b)) return false;
        return null;
    }

    private static boolean valid(float t) {
        return !Float.isNaN(t) && t > -40 && t < 80 && t != 0f;
    }

    /**
     * Telecamere presenti secondo la configurazione dell'auto: true / false, null se non si sa ancora
     * (in quel caso il pulsante 360° resta come prima). Stessi valori della home originale SWI69.
     */
    public static Boolean cameraPresent(int cfg) {
        if (cfg < 0) return null;
        return cfg >= 1 && cfg <= 5;
    }

    /** 0.3.3: fari per il Controllo funzioni: 1 accesi, 0 spenti, -1 non letti. */
    public static int lights() {
        return DayNight.headlights();
    }

    public static String lightsDescription() {
        return Diag.value("luci.fari");
    }

    /** 0.4.4: rilettura immediata dei fari (prova del Controllo funzioni, fuori dal thread principale). */
    public void refreshLightsNow() {
        Handler h = bg;
        if (h == null) return;
        final Object done = new Object();
        final boolean[] ok = {false};
        h.post(() -> {
            try {
                State s = new State();
                s.connected = last.connected;
                readLamps(s);
            } catch (Throwable ignored) {
            }
            synchronized (done) {
                ok[0] = true;
                done.notifyAll();
            }
        });
        synchronized (done) {   // la prova del Controllo funzioni aspetta la lettura (al massimo 1,5 s)
            long until = android.os.SystemClock.uptimeMillis() + 1500;
            while (!ok[0] && android.os.SystemClock.uptimeMillis() < until) {
                try {
                    done.wait(200);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private int rvcAvmConfig = Integer.MIN_VALUE;

    private void readLamps(State s) {
        if (!s.connected) return;
        // 0.3.8 (come la SWI69): telecamere secondo la configurazione dell'auto (ICarConfigService.getRvcAvmConfigData,
        // codice 11, uguale nel firmware SWI132 R43): serve per nascondere il tasto "360 originale" sulle auto senza
        try {
            if (rvcAvmConfig < 0) {
                IBinder cfg = sub(BIND_CONFIG);
                if (cfg != null) {
                    rvcAvmConfig = Rpc.callInt(cfg, CONFIG, CONFIG_RVC_AVM);
                    Diag.put("telecamere.config", rvcAvmConfig + " (" + (rvcAvmConfig == 0 ? "nessuna telecamera"
                            : rvcAvmConfig == 3 ? "360° AVM" : rvcAvmConfig == 5 ? "360° AVM quadro"
                            : rvcAvmConfig >= 1 && rvcAvmConfig <= 5 ? "retrocamera / 360° EVS" : rvcAvmConfig < 0 ? "non ancora nota" : "sconosciuta: nessuna telecamera") + ")");
                }
            }
        } catch (Exception e) {
            Diag.error("telecamere.config", e.toString());
        }
        s.cameraConfig = rvcAvmConfig;
        try {
            if (frontFogConfig == Integer.MIN_VALUE) {
                IBinder cfg = sub(BIND_CONFIG);
                if (cfg != null) {
                    frontFogConfig = Rpc.callInt(cfg, CONFIG, CONFIG_FRONT_FOG);
                    Diag.put("luci.fendinebbiaAnterioriConfig", frontFogConfig);
                }
            }
        } catch (Exception e) {
            Diag.error("luci.config", e.toString());
            forget(BIND_CONFIG);
        }
        try {
            IBinder l = sub(BIND_LAMP);
            if (l != null) {
                long now = android.os.SystemClock.uptimeMillis();
                s.rearFog = held(LAMP, LAMP_GET_REAR_FOG, Rpc.callInt(l, LAMP, LAMP_GET_REAR_FOG) == 1 ? 1 : 0, now);
                s.hasFrontFog = frontFogConfig == 0;
                if (s.hasFrontFog) s.frontFog = held(LAMP, LAMP_GET_FRONT_FOG, Rpc.callInt(l, LAMP, LAMP_GET_FRONT_FOG) == 1 ? 1 : 0, now);
                Diag.put("luci.fendinebbia ant/post", s.frontFog + " / " + s.rearFog);
                if (lampsReadable) {
                    try {
                        int dp = Rpc.callInt(l, LAMP, LAMP_GET_DIPPED), sd = Rpc.callInt(l, LAMP, LAMP_GET_SIDE), sw = Rpc.callInt(l, LAMP, LAMP_GET_SWITCH);
                        DayNight.setLamps(dp, sd, sw);
                        Diag.putQuiet("luci.fari", "anabbaglianti " + dp + " · posizione " + sd + " · comando " + sw + " → "
                                + (DayNight.headlights() == 1 ? "accesi" : DayNight.headlights() == 0 ? "spenti" : "non letti"));
                    } catch (Exception e) {
                        lampsReadable = false;   // servizio senza questi comandi: il disegno resta com'è
                        Diag.put("luci.fari", "non leggibili: " + e.getClass().getSimpleName());
                    }
                }
            }
        } catch (Exception e) {
            Diag.error("luci", e.toString());
            forget(BIND_LAMP);
        }
        try {
            readAssist(s, android.os.SystemClock.uptimeMillis());
        } catch (Exception e) {
            Diag.error("assistenza", e.toString());
            forget(BIND_VS);
        }
    }

    private boolean lampsReadable = true;

    // ---- 0.5.5 (SWI69 0.6.5): luci e gomme sulla figura dell'auto ---------------------------------------------------------

    /** Impostazioni → Home «Luci e gomme sulla figura dell'auto» (spenta di serie): la imposta la home. */
    public static volatile boolean figureWanted;
    /**
     * Proprietà del firmware R43 (YFVehicleProperty / CarLampManager / CarSensorManager nella SystemUI R43, uguali alla
     * SWI69): abbaglianti MAIN_BEAM_LGHT (booleana come DIPD_BEAM_LGHT), leva DIRCN_IND_LAMP (0 spenta, 1 sinistra,
     * 2 destra), temperatura gomme SENSOR_TIRE_TEMP_FL/FR/RL/RR (accanto alle pressioni 557847891-894).
     */
    static final int MAIN_BEAM_LGHT = 555782943, DIRCN_IND_LAMP = 557880102;
    static final int[] TIRE_TEMP = {557847899, 557847900, 557847901, 557847902};
    private long figureTempAt;
    /** 1.0.2 (aggiunta I): ultimo valore valido delle temperature delle gomme (fino a 10 minuti). */
    private final TyreTempHold tempHold = new TyreTempHold();
    /** 1.0.4 (punto 5): quando leggere le temperature (anche in marcia, ogni 10 s). */
    private final TyreTempPoll tempPoll = new TyreTempPoll();
    private boolean tempFresh;
    private long tempGoodAt = Long.MIN_VALUE / 2;
    private String lastTempState = "", tempVerState = "";
    private long tempVerAt = -100_000;
    private int figureHigh = -1, figureHighFails;
    private final float[] figureTemp = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
    private String figureTempRaw = "", figureLast = "", figureHighFrom = "";

    private boolean screenIsOn() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isInteractive();
        } catch (Throwable e) {
            return true;
        }
    }

    /**
     * Valori per la figura. Con l'opzione spenta non si legge niente. In P e ferma, a schermo acceso: abbaglianti e
     * leva a ogni giro, temperatura gomme ogni 5 s (solo proprietà che l'auto elenca: le altre non si chiamano). In
     * marcia (o marcia non ancora letta) o a schermo spento nessuna chiamata nuova: abbaglianti e temperatura non si
     * mostrano, la leva arriva solo dalla telecamera delle frecce se è già accesa.
     */
    private void readFigure(State s) {
        if (!figureWanted) {
            figureHigh = -1;
            java.util.Arrays.fill(figureTemp, Float.NaN);
            figureLast = "";
            return;
        }
        boolean screen = screenIsOn();
        boolean stopped = SafetyPause.parked() == 1 && screen;
        String leverFrom;
        if (stopped && props != null && props.ready()) {
            // abbaglianti: dal gestore "lamp" come le altre luci; dopo 3 letture vuote non si chiede più
            if (figureHighFails < 3) {
                String[] why = new String[1];
                Integer hb = props.readLight(MAIN_BEAM_LGHT, true, why);
                if (hb == null) {
                    figureHighFails++;
                    figureHigh = -1;
                } else {
                    figureHighFails = 0;
                    figureHigh = hb == 1 ? 1 : 0;
                }
                figureHighFrom = why[0] == null ? "" : why[0];
            }
            s.leverAt = android.os.SystemClock.uptimeMillis();
            int avm = TurnSignal.read();
            int dir = props.getIntQuiet(DIRCN_IND_LAMP);   // MIN_VALUE se l'auto non la elenca: nessuna chiamata
            // 1.0.5: anche 3 (quattro frecce); senza nessuna delle due fonti la leva non è «spenta», è non letta
            s.lever = avm != TurnSignal.OFF ? avm : dir >= 1 && dir <= 3 ? dir : 0;
            s.leverRead = avm != TurnSignal.OFF || dir != Integer.MIN_VALUE;
            leverFrom = "AVM " + avm + " / DIRCN_IND_LAMP " + (dir == Integer.MIN_VALUE ? "—" : String.valueOf(dir));
        } else {
            figureHigh = -1;
            s.lever = screen ? com.mg4.launcher.ui.IndicatorCam.lastLever() : -1;
            leverFrom = screen ? "telecamera frecce" : "schermo spento";
        }
        // 1.0.4 (punto 5): temperature delle gomme anche in marcia (ogni 10 s; in P ogni 5 s come prima), solo con
        // l'interruttore acceso e la home davanti; mai in R o con una telecamera davanti. Solo lettura, su questo filo
        // (lo stesso delle pressioni), mai su quello della schermata. Abbaglianti e leva restano letti solo in P.
        boolean tempOn = ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).getBoolean("temperaturaGommeHome", false);
        boolean parkedNow = SafetyPause.parked() == 1;
        long now = android.os.SystemClock.uptimeMillis();
        tempFresh = false;
        String noRead = props == null || !props.ready() ? "servizio auto non pronto"
                : tempPoll.skip(now, tempOn, screen, com.mg4.launcher.MainActivity.launcherInFront(), Front.reverse(), parkedNow);
        if (noRead == null) {
            figureTempAt = now;
            StringBuilder raw = new StringBuilder();
            boolean allZero = true;
            int[] v = new int[4];
            for (int i = 0; i < 4; i++) {
                v[i] = props.getIntQuiet(TIRE_TEMP[i]);
                if (v[i] != 0 && v[i] != Integer.MIN_VALUE) allZero = false;
                raw.append(i == 0 ? "" : " / ").append(v[i] == Integer.MIN_VALUE ? "?" : String.valueOf(v[i]));
            }
            long ms = android.os.SystemClock.uptimeMillis() - now;
            // °C come le altre temperature del CarService; fuori da -30..110 o tutti 0 (sensore che non risponde) = non mostrata
            float[] read = new float[4];
            boolean any = false;
            for (int i = 0; i < 4; i++) {
                read[i] = allZero || v[i] == Integer.MIN_VALUE || v[i] < -30 || v[i] > 110 ? Float.NaN : v[i];
                if (!Float.isNaN(read[i])) any = true;
            }
            figureTempRaw = raw.toString();
            // giro fallito o lento: si salta (non cancella l'ultimo valido); dopo 5 di fila pausa di 1 minuto
            tempFresh = tempPoll.done(now, parkedNow, any, ms);
            if (tempFresh) tempGoodAt = now;
            System.arraycopy(tempFresh ? read : new float[]{Float.NaN, Float.NaN, Float.NaN, Float.NaN}, 0, figureTemp, 0, 4);
        } else if (!tempOn) {
            java.util.Arrays.fill(figureTemp, Float.NaN);
        }
        s.highBeam = figureHigh;
        // 1.0.2 (aggiunta I): in marcia (nessuna lettura) o con una lettura non valida, l'ultimo valido fino a 10 minuti
        // (1.0.4: lettura nuova solo quando il giro è riuscito; il limite di 10 minuti resta come riserva)
        long nowT = android.os.SystemClock.uptimeMillis();
        // la lettura riuscita vale fino al giro dopo (10 s in marcia + margine); poi, senza letture, l'ultimo valido
        String tst = tempHold.update(nowT - tempGoodAt <= TyreTempPoll.DRIVE_MS + 5_000 ? figureTemp : null, nowT, s.tireTemp);
        String tkey = TyreTempPoll.stateKey(parkedNow, tst);
        if (!tkey.equals(lastTempState)) {
            lastTempState = tkey;
            Diag.put("gomme.temp", TyreTempPoll.stateText(parkedNow, tst, tempHold.ageMs(nowT)) + (noRead != null && !"attesa".equals(noRead) ? " · niente letture: " + noRead : ""));
        }
        if (nowT - tempVerAt > 60_000 || !tkey.equals(tempVerState)) {   // verifica.gomme: al cambio e al massimo una volta al minuto
            tempVerAt = nowT;
            tempVerState = tkey;
            Diag.put("verifica.gomme", (tempPoll.alarm() ? "✗ " : "✓ ") + (tempOn ? "interruttore acceso · " : "interruttore spento (di serie): nessuna lettura · ")
                    + "stato " + tst + " · in P ogni 5 s, in marcia ogni 10 s · letture in marcia riuscite " + tempPoll.driveOk()
                    + ", fallite " + tempPoll.driveFail() + (tempPoll.alarm() ? " (nessuna riuscita su almeno 10 giri)" : ""));
        }
        String desc = (!screen ? "schermo spento: niente letture" : stopped ? "in P" : "in marcia: solo temperature gomme")
                + " · anabbaglianti " + DayNight.lowBeam() + " · posizione " + DayNight.positionLights()
                + " · abbaglianti " + s.highBeam + (stopped && !figureHighFrom.isEmpty() ? " (" + figureHighFrom + ")" : "")
                + " · leva " + s.lever + " (" + leverFrom + ")"
                + " · gomme °C grezzo " + (figureTempRaw.isEmpty() ? "—" : figureTempRaw);
        Diag.putQuiet("home.figura", desc);
        if (!desc.equals(figureLast)) {   // riga nel log solo quando cambia qualcosa
            figureLast = desc;
            Diag.put("home.figura", desc);
        }
    }
    private int lkaConfig = Integer.MIN_VALUE, onePedalConfig = Integer.MIN_VALUE;
    private Boolean vsValid;

    /** Servizio impostazioni veicolo, solo se il collegamento 8 risponde con l'interfaccia giusta. */
    private IBinder vs() throws RemoteException {
        IBinder b = sub(BIND_VS);
        if (b == null) return null;
        if (vsValid == null) {
            String d = b.getInterfaceDescriptor();
            vsValid = VS.equals(d);
            Diag.put("assistenza.servizio", String.valueOf(d));
        }
        return vsValid ? b : null;
    }

    /** LKA e OPD: configurazione letta una volta, stato a ogni giro. Senza configurazione valida il pulsante non c'è. */
    private void readAssist(State s, long now) throws Exception {
        if (lkaConfig == Integer.MIN_VALUE || onePedalConfig == Integer.MIN_VALUE) {
            IBinder cfg = sub(BIND_CONFIG);
            if (cfg == null) return;
            lkaConfig = Rpc.callInt(cfg, CONFIG, CONFIG_LKA);
            onePedalConfig = Rpc.callInt(cfg, CONFIG, CONFIG_ONE_PEDAL);
            Diag.put("assistenza.config", "LKA " + lkaConfig + ", One Pedal " + onePedalConfig);
        }
        IBinder v = vs();
        if (v == null) return;
        try {
            int at = Rpc.callInt(v, VS, VS_GET_ACC_TJA);
            s.accTja = held(SVC_AUTO, K_ACC_TJA, at == 1 || at == 2 || at == 4 ? at : -1, now);
            int bp = Rpc.callInt(v, VS, VS_GET_PEDAL);
            s.pedal = held(SVC_AUTO, K_PEDAL, bp >= 0 && bp <= 2 ? bp : -1, now);
            Diag.put("assistenza.guida", "ACC/TJA " + at + ", pedale " + bp);
            // 0.3.9: modalità, recupero e voci Custom (valori fuori scala = non disponibile)
            int dm = Rpc.callInt(v, VS, VS_GET_DRIVE_MODE);
            s.driveMode = held(SVC_AUTO, K_DRIVE_MODE, driveValid(DRV_MODE, dm) ? dm : -1, now);
            int rg = Rpc.callInt(v, VS, VS_GET_REGEN);
            s.regen = held(SVC_AUTO, K_REGEN, driveValid(DRV_REGEN, rg) ? rg : -1, now);
            int re = Rpc.callInt(v, VS, VS_GET_REGEN_ENABLE);
            int pw = Rpc.callInt(v, VS, VS_GET_POWERTRAIN), sg = Rpc.callInt(v, VS, VS_GET_STEERING);
            s.powertrain = held(SVC_AUTO, K_POWERTRAIN, driveValid(DRV_POWER, pw) ? pw : -1, now);
            s.steering = held(SVC_AUTO, K_STEERING, driveValid(DRV_STEER, sg) ? sg : -1, now);
            String gs = "modalità " + dm + " · recupero " + rg + " (abilitazione " + re + ") · potenza " + pw + " · sterzo " + sg
                    + " · pedale " + bp;
            if (!gs.equals(lastDriveState)) {   // solo quando cambia
                lastDriveState = gs;
                Diag.put("guida.stato", gs);
            }
        } catch (Exception e) {
            Diag.put("assistenza.guida", "non leggibile: " + e);
        }
        if (lkaConfig == 0) {
            int mode = Rpc.callInt(v, VS, VS_GET_LAS);
            s.lkaMode = mode;
            int on = mode == 1 ? 0 : mode >= 2 && mode <= 5 ? 1 : -1;
            s.lka = held(SVC_AUTO, K_LKA, on, now);
        }
        if (onePedalConfig == 0) {
            int o = Rpc.callInt(v, VS, VS_GET_OPD);
            s.opd = held(SVC_AUTO, K_OPD, o == 1 ? 1 : o == 0 ? 0 : -1, now);
            s.opdInhibit = Rpc.callInt(v, VS, VS_GET_OPD_INHIBIT);
        }
        Diag.put("assistenza.stato", "LKA " + s.lka + " (modo " + s.lkaMode + "), OPD " + s.opd + " (blocco " + s.opdInhibit + ")");
    }

    // LKA acceso/spento come l'interruttore dell'app originale SWI132: accende con 2 (LDW) e spegne con 1. Sulla SWI132
    // ICarVehicleSettingService non ha la "ultima modalità LKA" né il guasto LKA (cercati nel firmware R43: ci sono solo
    // setLasMode 30 / getLasMode 31): si riaccende sempre con 2, come l'originale.
    // 0.3.7 (SWI68 1.0.8 punto 8): LKA e One Pedal si cambiano anche in marcia, come nell'app originale (UNICA eccezione
    // alla regola "niente comandi in marcia"). Un tocco = un comando: finché non arriva la rilettura i tocchi si ignorano.
    // Valore riletto subito prima del comando (mai con -1/non disponibile) e di nuovo dopo 1 s: se non è cambiato il
    // pulsante torna com'era. Log assistenza.comando: quale, prima, comando, dopo, velocità, esito.
    private static final long ASSIST_REREAD_MS = 1000;
    private volatile boolean lkaBusy, opdBusy;

    private static int lkaOn(int mode) {
        return mode == 1 ? 0 : mode >= 2 && mode <= 5 ? 1 : -1;
    }

    private static String speedTxt() {
        float v = speedKmh();
        return Float.isNaN(v) ? "velocità non letta" : String.format(java.util.Locale.US, "%.0f km/h", Math.abs(v));
    }

    private void unhold(String svc, int key) {
        holds.unhold(svc, key);
    }

    public void toggleLka() {
        if (bg == null || lkaBusy) return;
        int cur = predicted(SVC_AUTO, K_LKA, last.lka);
        if (cur < 0) return;
        lkaBusy = true;
        hold(SVC_AUTO, K_LKA, cur == 0 ? 1 : 0);
        bg.post(() -> {
            try {
                IBinder st = vs();
                if (st == null) throw new RemoteException("servizio impostazioni veicolo assente");
                int modeBefore = Rpc.callInt(st, VS, VS_GET_LAS);
                int before = lkaOn(modeBefore);
                if (before < 0) {
                    unhold(SVC_AUTO, K_LKA);
                    lkaBusy = false;
                    Diag.put("assistenza.comando", "LKA · prima " + modeBefore + " (non disponibile) · nessun comando · " + speedTxt());
                    poll();
                    return;
                }
                boolean turnOn = before == 0;
                final int v = turnOn ? 2 : 1;
                Rpc.call(st, VS, VS_SET_LAS, p -> p.writeInt(v));
                final String head = "LKA · prima " + (before == 1 ? "acceso" : "spento") + " (modo " + modeBefore + ") · comando setLasMode " + v
                        + " · " + speedTxt();
                bg.postDelayed(() -> {
                    String after;
                    try {
                        int modeAfter = Rpc.callInt(st, VS, VS_GET_LAS);
                        boolean ok = lkaOn(modeAfter) == (turnOn ? 1 : 0);
                        if (!ok) unhold(SVC_AUTO, K_LKA);
                        after = "dopo " + (lkaOn(modeAfter) == 1 ? "acceso" : lkaOn(modeAfter) == 0 ? "spento" : "non disponibile")
                                + " (modo " + modeAfter + ")" + (ok ? " · ok" : " · NON cambiato: pulsante rimesso com'era");
                    } catch (Exception e) {
                        unhold(SVC_AUTO, K_LKA);
                        after = "rilettura non riuscita: " + e.getClass().getSimpleName();
                    }
                    Diag.put("assistenza.comando", head + " · " + after);
                    lkaBusy = false;
                    poll();
                }, ASSIST_REREAD_MS);
            } catch (Exception e) {
                unhold(SVC_AUTO, K_LKA);
                lkaBusy = false;
                Diag.error("assistenza.lka", e.toString());
                forget(BIND_VS);
                poll();
            }
        });
    }

    // ---- assistente di guida e pedale (0.9.5 / 0.3.8 / 0.2.5) -------------------------------------

    /** Velocità in km/h dal CarService (NaN se non leggibile). */
    public static float speedKmh() {
        CarProps p = shared;
        if (p == null) return Float.NaN;
        float v = p.getFloat(CarProps.PERF_VEHICLE_SPEED);   // m/s; NaN se l'auto non concede CAR_SPEED (letta una volta sola)
        return Float.isNaN(v) ? Float.NaN : Math.abs(v) * 3.6f;
    }

    /** Si cambiano solo ad auto ferma (sopra 3 km/h no): sono impostazioni della guida. */
    public static boolean stopped() {
        float v = speedKmh();
        return Float.isNaN(v) || v < 3f;
    }

    /** 0.6.4 (SWI68 1.4.3) (punto 6): esiti del cambio ACC/TJA. */
    public static final int ACC_OK = 0, ACC_REVERSE = 1, ACC_UNAVAILABLE = 2, ACC_BUSY = 3;
    private volatile boolean accBusy;
    /** Per le prove: marcia finta (null = vera). */
    static volatile java.util.function.IntSupplier testGear;

    static String accText(int v) {
        return v == 1 ? "ACC" : v == 2 ? "TJA" : v == 4 ? "spento" : "non disponibile (" + v + ")";
    }

    /** 1.4.3: la leva è in R (avviso della marcia o lettura); nel dubbio no. */
    boolean inReverse() {
        java.util.function.IntSupplier t = testGear;
        if (t != null) return t.getAsInt() == GEAR_R;
        return Front.reverse() || last.gear == GEAR_R;
    }

    /**
     * Assistente di guida: Spento → ACC → TJA → Spento, come le impostazioni dell'auto.
     * 1.4.3 (punto 6, issue #70, decisione di Ernesto): anche in marcia, come LKA, One Pedal, modalità e recupero. Si
     * cambia solo la modalità (niente velocità né distanza del cruise). Mai in R: la marcia si ricontrolla subito prima
     * del comando. Valore riletto dopo: se l'auto non lo accetta il pulsante mostra il valore vero e si scrive una riga.
     */
    public int cycleAccTja() {
        if (inReverse()) {
            Diag.put("assistenza.accTja", "rifiutato: leva in R · " + speedTxt());
            return ACC_REVERSE;
        }
        if (bg == null || accBusy) return ACC_BUSY;
        int cur = predicted(SVC_AUTO, K_ACC_TJA, last.accTja);
        if (cur < 0) return ACC_UNAVAILABLE;
        int guess = cur == 4 ? 1 : cur == 1 ? 2 : 4;
        accBusy = true;
        hold(SVC_AUTO, K_ACC_TJA, guess);
        boolean posted = bg.post(() -> {
            try {
                IBinder b = vs();
                if (b == null) throw new RemoteException("servizio impostazioni dell'auto assente");
                int before = Rpc.callInt(b, VS, VS_GET_ACC_TJA);
                if (before != 1 && before != 2 && before != 4) {
                    unhold(SVC_AUTO, K_ACC_TJA);
                    Diag.put("assistenza.accTja", accText(before) + " · nessun comando · " + speedTxt());
                    accBusy = false;
                    poll();
                    return;
                }
                // condizioni ricontrollate subito prima del comando, con la marcia letta adesso: nel dubbio no
                String no = accBlocked();
                if (no != null) {
                    unhold(SVC_AUTO, K_ACC_TJA);
                    Diag.put("assistenza.accTja", "rifiutato: " + no + " · " + speedTxt());
                    accBusy = false;
                    poll();
                    return;
                }
                int next = before == 4 ? 1 : before == 1 ? 2 : 4;
                hold(SVC_AUTO, K_ACC_TJA, next);
                String where = stopped() ? "da fermo" : "in marcia " + speedTxt();
                Rpc.call(b, VS, VS_SET_ACC_TJA, p -> p.writeInt(next));
                bg.postDelayed(() -> {
                    String after;
                    try {
                        int a = Rpc.callInt(b, VS, VS_GET_ACC_TJA);
                        boolean ok = a == next;
                        if (!ok) unhold(SVC_AUTO, K_ACC_TJA);   // il pulsante mostra il valore vero
                        after = accText(a) + (ok ? "" : " (NON accettato dall'auto: pulsante rimesso al valore vero)");
                    } catch (Exception e) {
                        unhold(SVC_AUTO, K_ACC_TJA);
                        after = "rilettura non riuscita: " + e.getClass().getSimpleName();
                    }
                    Diag.put("assistenza.accTja", accText(before) + " → " + after + " · " + where);
                    accBusy = false;
                    poll();
                }, ASSIST_REREAD_MS);
            } catch (Exception e) {
                unhold(SVC_AUTO, K_ACC_TJA);
                accBusy = false;
                Diag.error("assistenza.accTja", e.toString());
                forget(BIND_VS);
                poll();
            }
        });
        if (!posted) {   // thread di lavoro chiuso: il pulsante non resta bloccato
            accBusy = false;
            unhold(SVC_AUTO, K_ACC_TJA);
            return ACC_BUSY;
        }
        return ACC_OK;
    }

    /**
     * 1.4.3 (punto 6): motivo per cui ACC/TJA non si cambia adesso (null = si può). Marcia letta dal servizio adesso:
     * in R mai; marcia non leggibile solo da fermi (nel dubbio no).
     */
    String accBlocked() {
        java.util.function.IntSupplier t = testGear;
        int g = t != null ? t.getAsInt() : gearNow();
        if (g == GEAR_R || Front.reverse()) return "leva in R";
        float v = speedKmh();
        boolean still = !Float.isNaN(v) && v < 3f;   // velocità non letta: non si sa se è ferma (nel dubbio no)
        // 1.4.4 (dalla SWI133 0.6.3): marcia valida solo 1 P, 2 R, 3 N, 4 D; un codice fuori da questi conta come non leggibile
        if (!RetroLogic.validGear(g) && !still) return "marcia non leggibile e auto non ferma";
        return null;
    }

    // ---- 0.3.9 (SWI68 1.2.0 punto 10): modalità di guida, recupero, voci Custom ------------------------

    private volatile String lastDriveState;
    public static final int DRV_MODE = 0, DRV_REGEN = 1, DRV_POWER = 2, DRV_STEER = 3, DRV_PEDAL = 4;
    private static final int[] DRV_GET = {VS_GET_DRIVE_MODE, VS_GET_REGEN, VS_GET_POWERTRAIN, VS_GET_STEERING, VS_GET_PEDAL};
    private static final int[] DRV_SET = {VS_SET_DRIVE_MODE, VS_SET_REGEN, VS_SET_POWERTRAIN, VS_SET_STEERING, VS_SET_PEDAL};
    private static final int[] DRV_KEY = {K_DRIVE_MODE, K_REGEN, K_POWERTRAIN, K_STEERING, K_PEDAL};
    private static final String[] DRV_LOG = {"guida.modalita", "guida.recupero", "guida.custom", "guida.custom", "guida.custom"};
    private static final String[] DRV_NAME = {"modalità", "recupero", "potenza (Custom)", "sterzo (Custom)", "pedale del freno (Custom)"};
    private static final String[] DRV_METHOD = {"setDrivingMode", "setRegenerativeLevel", "setDrivingPowerTrainMode", "setSteeringMode",
            "setBrakePedalMode"};
    /** Valori validi per ogni voce, nell'ordine in cui si mostrano. Potenza: 2/3/4 sulla SWI132 (A9). */
    public static final int[][] DRV_VALUES = {{2, 3, 4, 6, 7}, {0, 1, 2, 3}, {2, 3, 4}, {1, 2, 3}, {1, 0, 2}};
    /** Esiti di setDrive. */
    public static final int DRV_OK = 0, DRV_REFUSED = 1, DRV_NOT_STOPPED = 2, DRV_LOCKED = 3, DRV_UNAVAILABLE = 4, DRV_SAME = 5,
            DRV_NOT_CUSTOM = 6;
    private static final long DRIVE_REREAD_MS = 1000;
    private final java.util.concurrent.ExecutorService driveExec = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mg4-guida");
        t.setDaemon(true);
        return t;
    });

    public static boolean driveValid(int kind, int v) {
        for (int x : DRV_VALUES[kind]) if (x == v) return true;
        return false;
    }

    /** Esito di un comando di guida (sul thread principale): valore riletto e DRV_*. */
    public interface DriveDone {
        void done(int value, int result);
    }

    /** Un comando di guida dal pulsante (esito sul thread principale). Vedi setDriveSync. */
    public void setDrive(int kind, int value, String why, DriveDone done) {
        hold(SVC_AUTO, DRV_KEY[kind], value);
        driveExec.execute(() -> {
            int[] r = setDriveSync(kind, value, why);
            if (r[1] != DRV_OK) unhold(SVC_AUTO, DRV_KEY[kind]);
            pollSoon();
            if (done != null) main.post(() -> done.done(r[0], r[1]));
        });
    }

    /**
     * 0.3.9: comando di guida con le regole del launcher, da un thread di lavoro (aspetta la rilettura):
     * <ul>
     * <li>valore attuale riletto subito prima: se non è valido non si manda niente; se è già quello, niente comando;</li>
     * <li>modalità e recupero anche in marcia, come l'app originale e la tendina di sistema R43 (tessere Modalità e
     * Recupero) e come la SWI68 1.2.0 e la SWI69 0.5.0 (decisione di Ernesto del 04/12);</li>
     * <li>voci Custom solo ad auto ferma (velocità letta, sotto 3 km/h) e solo con la modalità Custom;</li>
     * <li>rilettura dopo 1 s: se non è cambiato, l'esito è "non accettato".</li>
     * </ul>
     * Ritorna {valore riletto, DRV_*}. Log guida.modalita / guida.recupero / guida.custom: prima, comando, dopo.
     */
    public int[] setDriveSync(int kind, int value, String why) {
        String head = DRV_NAME[kind] + " · " + why;
        int before = Integer.MIN_VALUE, after = Integer.MIN_VALUE, res;
        String note;
        try {
            IBinder st = vs();
            if (st == null) throw new RemoteException("servizio impostazioni veicolo assente");
            before = Rpc.callInt(st, VS, DRV_GET[kind]);
            float sp = kind >= DRV_POWER ? speedNow() : Float.NaN;   // voci Custom: velocità riletta subito prima
            if (!driveValid(kind, before) || !driveValid(kind, value)) {
                res = DRV_UNAVAILABLE;
                note = "valore non valido: nessun comando";
            } else if (before == value) {
                res = DRV_SAME;
                after = before;
                note = "già così: nessun comando";
            } else if (kind >= DRV_POWER && Rpc.callInt(st, VS, VS_GET_DRIVE_MODE) != 7) {
                res = DRV_NOT_CUSTOM;
                note = "modalità non Custom: nessun comando";
            } else if (kind >= DRV_POWER && (Float.isNaN(sp) || sp >= 3f)) {
                res = DRV_NOT_STOPPED;
                note = Float.isNaN(sp) ? "velocità non leggibile: nessun comando" : "auto non ferma: nessun comando";
            } else {
                String extra = kind == DRV_REGEN ? " · getRegenerativeLevelEnable " + Rpc.callInt(st, VS, VS_GET_REGEN_ENABLE) : "";
                Rpc.call(st, VS, DRV_SET[kind], p -> p.writeInt(value));
                try {
                    Thread.sleep(DRIVE_REREAD_MS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
                after = Rpc.callInt(st, VS, DRV_GET[kind]);
                res = after == value ? DRV_OK : DRV_REFUSED;
                note = "comando " + DRV_METHOD[kind] + "(" + value + ") · " + (kind >= DRV_POWER
                        ? String.format(java.util.Locale.US, "%.0f km/h", sp) : speedTxt()) + extra + " · "
                        + (res == DRV_OK ? "ok" : "NON accettato dall'auto");
            }
        } catch (Exception e) {
            res = DRV_UNAVAILABLE;
            note = "errore " + e.getClass().getSimpleName();
            forget(BIND_VS);
        }
        Diag.put(DRV_LOG[kind], head + " · prima " + (before == Integer.MIN_VALUE ? "non letto" : before) + " · voluto " + value
                + " · " + note + " · dopo " + (after == Integer.MIN_VALUE ? "—" : after));
        return new int[]{after == Integer.MIN_VALUE ? before : after, res};
    }

    /** 0.3.9 (tasti ★): valore successivo di modalità o recupero, partendo da quello vero letto adesso. -1 = non si sa. */
    public int nextDriveValue(int kind) {
        try {
            IBinder st = vs();
            if (st == null) return -1;
            int cur = Rpc.callInt(st, VS, DRV_GET[kind]);
            int[] vals = DRV_VALUES[kind];
            for (int i = 0; i < vals.length; i++) if (vals[i] == cur) return vals[(i + 1) % vals.length];
        } catch (Exception ignored) {
        }
        return -1;
    }

    // ---- 0.3.9 (SWI68 1.2.0 punto 11): comandi sincroni per i profili di guida ----------------------

    /** Voci dei profili oltre a DRV_*: assistenza e comfort. */
    public static final int PRF_LKA = 10, PRF_OPD = 11, PRF_ACC = 12, PRF_HEAT = 13, PRF_TEMP = 14;

    /** Nuova lettura sul thread del servizio (poll non va chiamato da altri thread). */
    private void pollSoon() {
        Handler h = bg;
        if (h != null) h.post(this::poll);
    }

    /** Velocità (km/h, NaN se non leggibile). */
    public float speedNow() {
        return speedKmh();
    }

    /**
     * Un comando di assistenza o comfort per i profili, da un thread di lavoro: valore riletto prima (se non valido o già
     * quello, niente comando), comando, rilettura dopo 1 s (2 s per batteria e temperatura). Ritorna {prima, dopo, esito
     * DRV_*}. Valori: LKA/OPD 1 acceso, 0 spento; ACC 1 ACC, 2 TJA, 4 spento; riscaldamento 1 acceso, 0 spento;
     * temperatura 15..31. Il controllo di velocità e marcia lo fa chi chiama (DriveProfiles), subito prima.
     */
    public int[] setProfileItemSync(int item, int want) {
        int before = Integer.MIN_VALUE, after = Integer.MIN_VALUE, res = DRV_UNAVAILABLE;
        try {
            switch (item) {
                case PRF_LKA: {
                    IBinder st = vs();
                    if (st == null || lkaConfig != 0) break;
                    before = lkaOn(Rpc.callInt(st, VS, VS_GET_LAS));
                    if (before < 0 || (want != 0 && want != 1)) break;
                    if (before == want) { after = before; res = DRV_SAME; break; }
                    final int v = want == 1 ? 2 : 1;   // come l'originale SWI132: accende con 2 (LDW), spegne con 1
                    Rpc.call(st, VS, VS_SET_LAS, p -> p.writeInt(v));
                    Thread.sleep(ASSIST_REREAD_MS);
                    after = lkaOn(Rpc.callInt(st, VS, VS_GET_LAS));
                    break;
                }
                case PRF_OPD: {
                    IBinder st = vs();
                    if (st == null || onePedalConfig != 0) break;
                    before = Rpc.callInt(st, VS, VS_GET_OPD);
                    if ((before != 0 && before != 1) || (want != 0 && want != 1)) break;
                    if (before == want) { after = before; res = DRV_SAME; break; }
                    Rpc.call(st, VS, VS_SET_OPD, p -> p.writeInt(want));
                    Thread.sleep(ASSIST_REREAD_MS);
                    after = Rpc.callInt(st, VS, VS_GET_OPD);
                    break;
                }
                case PRF_ACC: {
                    IBinder st = vs();
                    if (st == null) break;
                    if (accBlocked() != null) break;   // 0.6.4 (SWI68 1.4.3): mai in R, ricontrollato subito prima del comando
                    before = Rpc.callInt(st, VS, VS_GET_ACC_TJA);
                    if ((before != 1 && before != 2 && before != 4) || (want != 1 && want != 2 && want != 4)) break;
                    if (before == want) { after = before; res = DRV_SAME; break; }
                    Rpc.call(st, VS, VS_SET_ACC_TJA, p -> p.writeInt(want));
                    Thread.sleep(ASSIST_REREAD_MS);
                    after = Rpc.callInt(st, VS, VS_GET_ACC_TJA);
                    break;
                }
                case PRF_HEAT: {
                    int raw = batteryHeat();
                    if (!heatValid(raw) || (want != 0 && want != 1)) break;
                    before = heatOn(raw) ? 1 : 0;
                    if (before == want) { after = before; res = DRV_SAME; break; }
                    bms.setInt(BMS_DRVNG_PTC_HEAT, want == 1 ? 1 : 2);
                    Thread.sleep(2000);
                    int a = batteryHeat();
                    after = heatValid(a) ? (heatOn(a) ? 1 : 0) : Integer.MIN_VALUE;
                    break;
                }
                case PRF_TEMP: {
                    IBinder a = sub(BIND_HVAC);
                    if (a == null) break;
                    before = tempFromCar(Rpc.callFloat(a, AC, AC_GET_DRV_TEMP));
                    if (before < TEMP_MIN || before > TEMP_MAX || want < TEMP_MIN || want > TEMP_MAX) break;
                    if (before == want) { after = before; res = DRV_SAME; break; }
                    final float f = tempToCar(want);
                    Rpc.call(a, AC, AC_SET_DRV_TEMP, p -> p.writeFloat(f));
                    Thread.sleep(2000);
                    after = tempFromCar(Rpc.callFloat(a, AC, AC_GET_DRV_TEMP));
                    break;
                }
                default:
                    break;
            }
            if (res == DRV_UNAVAILABLE && after != Integer.MIN_VALUE) res = after == want ? DRV_OK : DRV_REFUSED;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            res = DRV_UNAVAILABLE;
        }
        pollSoon();
        return new int[]{before, after, res};
    }

    /** One Pedal Drive acceso/spento. Se l'auto lo blocca (in carica, condizioni…) lo stato letto resta com'era. */
    public void toggleOpd() {
        if (bg == null || opdBusy) return;
        int cur = predicted(SVC_AUTO, K_OPD, last.opd);
        if (cur < 0) return;
        opdBusy = true;
        hold(SVC_AUTO, K_OPD, cur == 1 ? 0 : 1);
        bg.post(() -> {
            try {
                IBinder st = vs();
                if (st == null) throw new RemoteException("servizio impostazioni veicolo assente");
                int before = Rpc.callInt(st, VS, VS_GET_OPD);
                if (before != 0 && before != 1) {
                    unhold(SVC_AUTO, K_OPD);
                    opdBusy = false;
                    Diag.put("assistenza.comando", "OPD · prima " + before + " (non disponibile) · nessun comando · " + speedTxt());
                    poll();
                    return;
                }
                int next = before == 1 ? 0 : 1;
                Rpc.call(st, VS, VS_SET_OPD, p -> p.writeInt(next));
                final String head = "OPD · prima " + (before == 1 ? "acceso" : "spento") + " · comando setSignalPedalState " + next + " · " + speedTxt();
                bg.postDelayed(() -> {
                    String after;
                    try {
                        int a = Rpc.callInt(st, VS, VS_GET_OPD);
                        boolean ok = a == next;
                        if (!ok) unhold(SVC_AUTO, K_OPD);
                        after = "dopo " + (a == 1 ? "acceso" : a == 0 ? "spento" : String.valueOf(a)) + " · blocco "
                                + Rpc.callInt(st, VS, VS_GET_OPD_INHIBIT) + (ok ? " · ok" : " · NON cambiato: pulsante rimesso com'era");
                    } catch (Exception e) {
                        unhold(SVC_AUTO, K_OPD);
                        after = "rilettura non riuscita: " + e.getClass().getSimpleName();
                    }
                    Diag.put("assistenza.comando", head + " · " + after);
                    opdBusy = false;
                    poll();
                }, ASSIST_REREAD_MS);
            } catch (Exception e) {
                unhold(SVC_AUTO, K_OPD);
                opdBusy = false;
                Diag.error("assistenza.opd", e.toString());
                forget(BIND_VS);
                poll();
            }
        });
    }

    // ---- stati di ricarica ----------------------------------------------------------------------

    private int frontFogConfig = Integer.MIN_VALUE;


    /** Stati di ricarica (stessi codici della SWI68): in carica / bilanciamento / rapida / wireless. */
    public static boolean isCharging(int st) {
        return st == 1 || st == 3 || st == 10 || st == 16 || st == 11;
    }

    /** V2L: in scarica (13). */
    public static boolean isDischarging(int st) {
        return st == 13;
    }

    /**
     * Modalità del pulsante avvia/ferma, come le due schede della Gestione ricarica originale:
     * 2 = presa V2L collegata (11 collegato, 13 in scarica, 14 sospeso, 15 finito), 1 = cavo di ricarica collegato,
     * 0 = niente di collegato.
     */
    /**
     * 1.0.4 (punto F): cavo di ricarica inserito, anche prima che la colonnina cominci. Segnale della presa
     * (BMS_CHRG_PLUG_CNCTNIO = 0) oppure uno stato di ricarica con il cavo attaccato (1-5, 7-10, 12; 11 solo con potenza).
     * Escluso il V2L (13, 14, 15).
     */
    private static volatile State lastShared;

    /** 0.4.4: cavo inserito adesso (ultima lettura); false se non si sa. */
    public static boolean cablePluggedNow() {
        State s = lastShared;
        return s != null && s.connected && cablePlugged(s);
    }

    /**
     * 0.4.5: cavo inserito. La presa che dice "attaccato" basta da sola; la presa che dice "staccato" NON vince su uno
     * stato di ricarica che dice cavo attaccato (1-5, 7-10, 12; 11 solo con potenza). Se non sono d'accordo si scrive
     * "ricarica.presa = contrasto: presa <p> · stato <s>".
     */
    public static boolean cablePlugged(State s) {
        int st = s.chargingStatus;
        if (st == 13 || st == 14 || st == 15) return false;   // V2L: niente cavo di ricarica
        boolean byState = st == 11 ? s.chargeKw > 0.3f : st >= 1 && st <= 5 || st >= 7 && st <= 10 || st == 12;
        boolean plugged = s.plugProp == 0 || byState;
        String txt;
        if (s.plugProp == 1 && byState || s.plugProp == 0 && !byState && st >= 0) {
            txt = "contrasto: presa " + s.plugProp + " · stato " + st + " → " + (plugged ? "cavo inserito" : "cavo non inserito");
        } else {
            txt = (plugged ? "cavo inserito" : "cavo non inserito") + " · presa " + s.plugProp + " · stato " + st;
        }
        Diag.putQuiet("ricarica.presa", txt);
        return plugged;
    }

    /** 1.0.4: carica finita (2) o ferma al limite (7/8 con la batteria al limite scelto). */
    public static boolean chargeDone(State s) {
        int st = s.chargingStatus;
        if (st == 2) return true;
        return (st == 7 || st == 8) && s.chargeLimit > 0 && s.soc >= s.chargeLimit - 1;
    }

    public static int plugMode(State s) {
        int st = s.chargingStatus;
        if (st == 13 || st == 14 || st == 15) return 2;
        if (st == 11) return s.chargeKw > 0.3f ? 1 : 2;
        if (st == 1 || st == 2 || st == 3 || st == 4 || (st >= 6 && st <= 10)) return 1;
        return 0;
    }

    // ---- 0.3.5: spegnimento della vettura -----------------------------------------------------------------

    /** Marcia P del servizio stato auto (CarState.getGearState). */
    public static final int GEAR_P = 1;
    /** Retromarcia (CarState.getGearState = 2 sulla SWI132). */
    public static final int GEAR_R = 2;
    /** 0.3.8: stesso nome della SWI69 (OrigCamera). Sulla SWI132 la marcia viene da CarState: R = 2. */
    public static final int GEAR_REVERSE = GEAR_R;
    private static volatile int gearNow = Integer.MIN_VALUE;

    /** 0.3.8: ultima marcia letta da CarState (P 1, R 2), Integer.MIN_VALUE se non ancora letta. */
    public static int gear() {
        return gearNow;
    }
    /**
     * Comando: servizio comfort SAIC dal "hub" (CarAdapterClient.queryClient(0xf), BIND_CODE_CAR_CARFORTABLET),
     * ICarComfortabletService.setPowerModeSwitch(int) = transazione 8, valore 2 come il riquadro "Spegni" del SystemUI
     * originale (PowerTile → CarComfortableController.setPowerModeSwitch(2)). Sulla SWI132 getPowerModeSwitch NON esiste:
     * nel log si scrive "non presente". Accensione per la verifica: IGNITION_STATE di Android (2 spenta, 3 accessori, 4 on).
     */
    private static final int BIND_COMFORT = 0xf, COMFORT_SET_POWER_MODE = 8, POWER_OFF = 2;
    private static final String COMFORT = "com.saicmotor.carapi.comfortablet.ICarComfortabletService";
    private static final int IGNITION_STATE = 289408009;

    /** Esito dello spegnimento: "inviato", "non in P", "non disponibile", "errore". */
    public interface PowerOffDone {
        void done(String result);
    }

    /** Marcia riletta adesso (servizio stato auto pronto), MIN_VALUE se non si legge. Da un thread di lavoro. */
    public int gearNow() {
        try {
            IBinder st = sub(BIND_STATE);
            if (st == null) return Integer.MIN_VALUE;
            Boolean ok = Rpc.call(st, STATE_DESC, ST_SERVICE_READY, Rpc.NONE, p -> p.readInt() != 0);
            if (ok == null || !ok) return Integer.MIN_VALUE;
            int g = Rpc.callInt(st, STATE_DESC, ST_GEAR);
            return g >= 0 && g <= 11 ? gearD(g) : Integer.MIN_VALUE;
        } catch (Exception e) {
            forget(BIND_STATE);
            return Integer.MIN_VALUE;
        }
    }

    private int readyNow() {
        try {
            IBinder st = sub(BIND_STATE);
            return st == null ? Integer.MIN_VALUE : Rpc.callInt(st, STATE_DESC, ST_EPTRDY);
        } catch (Exception e) {
            return Integer.MIN_VALUE;
        }
    }

    /**
     * 0.6.5 (revisione): CarState della SWI132 dà 1 P, 2 R, 3 N e 4–11 per le marce avanti. Le regole comuni (RetroLogic,
     * ProfileAccLogic, dalla SWI68 1.4.4) accettano solo 1–4: le marce avanti 5–11 diventano D (4). Nei log finora solo 4.
     */
    public static int gearD(int g) {
        return g >= 5 && g <= 11 ? 4 : g;
    }

    /** 0.6.5: IGNITION_STATE di Android → codici SAIC di IgnitionCycle (0 spenta, 1 accessori, 2 accesa; -1 non letta). */
    static int ignitionSaic(int android) {
        if (android == Integer.MIN_VALUE || android < 0) return -1;
        if (android >= 4) return 2;
        if (android == 3) return 1;
        return android == 0 ? -1 : 0;   // 0 = non definita
    }

    private int ignitionNow() {
        CarProps p = props;
        if (p == null || !p.ready()) return Integer.MIN_VALUE;
        Integer v = p.readLight(IGNITION_STATE, false, new String[1]);
        return v == null ? Integer.MIN_VALUE : v;
    }

    /** 0.3.9 (SWI68 1.2.0, issue #55): ultimo stato letto da carOnNow(), per i log (accensione / ready). */
    private static volatile int powerIgn = Integer.MIN_VALUE, powerRdy = Integer.MIN_VALUE;

    /**
     * 0.3.9 (SWI68 1.2.0, issue #55): auto davvero accesa? Letto adesso dal servizio dell'auto (da un thread di lavoro).
     * SWI132: READY da SENSOR_EPTRDY (servizio stato auto, 1 = READY) e IGNITION_STATE di Android (0 non definito,
     * 1 bloccata, 2 spenta, 3 accessori, 4 on, 5 avviamento). 1 = accesa (READY oppure accensione 4/5), 0 = spenta
     * (accensione 1, 2 o 3 e non READY), -1 = non si sa (servizio non pronto o valore non definito).
     */
    public int carOnNow() {
        int ign = ignitionNow(), rdy = readyNow();
        powerIgn = ign;
        powerRdy = rdy;
        if (rdy == 1 || ign == 4 || ign == 5) return 1;
        if (ign >= 1 && ign <= 3 && rdy != 1) return 0;
        return -1;
    }

    /** 0.3.9: "accensione 4 · ready 1" dell'ultima lettura di carOnNow() (per i log). */
    public static String powerText() {
        int i = powerIgn, r = powerRdy;
        return "accensione " + (i == Integer.MIN_VALUE ? "non letta" : String.valueOf(i)) + " · ready " + (r == Integer.MIN_VALUE ? "non letto" : String.valueOf(r));
    }

    /** Controllo funzioni (sola lettura): il servizio comfort risponde con l'interfaccia giusta? null = non si sa. */
    public Boolean powerOffAvailable() {
        try {
            IBinder b = sub(BIND_COMFORT);
            if (b == null) return hub.isConnected() ? Boolean.FALSE : null;
            return COMFORT.equals(b.getInterfaceDescriptor());
        } catch (Exception e) {
            forget(BIND_COMFORT);
            return Boolean.FALSE;
        }
    }


    /**
     * Spegne la vettura. Solo in P (1) e ferma (sotto 1 km/h): marcia e velocità si RILEGGONO qui, subito prima del
     * comando; se una delle due non si legge non si invia niente. Dopo 5 s si rilegge: "esito confermato" o "nessun effetto".
     */
    public void powerOff(PowerOffDone done) {
        Handler mh = new Handler(Looper.getMainLooper());
        if (bg == null) {
            Diag.put("auto.spegnimento", "richiesto · servizio non collegato · non inviato");
            mh.post(() -> done.done("errore"));
            return;
        }
        bg.post(() -> {
            String res;
            int gear = gearNow();
            float speed = speedKmh();
            int ign = ignitionNow(), rdy = readyNow();
            try {
                if (gear != GEAR_P || Float.isNaN(speed) || speed >= 1f) res = "non in P";
                else {
                    IBinder c = sub(BIND_COMFORT);
                    if (c == null || !COMFORT.equals(c.getInterfaceDescriptor())) res = "non disponibile";
                    else {
                        // ultimo controllo, subito prima dell'invio
                        float sp2 = speedKmh();
                        if (gearNow() != GEAR_P || Float.isNaN(sp2) || sp2 >= 1f) res = "non in P";
                        else {
                            Boolean r = Rpc.call(c, COMFORT, COMFORT_SET_POWER_MODE, p -> p.writeInt(POWER_OFF), p -> p.readInt() != 0);
                            res = "inviato";
                            Diag.put("auto.spegnimento.risposta", String.valueOf(r));
                        }
                    }
                }
            } catch (Exception e) {
                res = "errore";
                forget(BIND_COMFORT);
                Diag.error("auto.spegnimento", e.toString());
            }
            Diag.put("auto.spegnimento", "richiesto · marcia " + gearName(gear == Integer.MIN_VALUE ? -1 : gear) + " · velocità "
                    + (Float.isNaN(speed) ? "non letta" : String.format(java.util.Locale.US, "%.1f", speed))
                    + " · metodo ICarComfortabletService.setPowerModeSwitch(2) · getPowerModeSwitch non presente su SWI132"
                    + " · accensione " + ign + " · ready " + rdy + " · esito " + res);
            if ("inviato".equals(res)) bg.postDelayed(() -> checkPowerOff(ign, rdy), 5000);
            String r = res;
            mh.post(() -> done.done(r));
        });
    }

    private void checkPowerOff(int ignBefore, int readyBefore) {
        int ign = ignitionNow(), rdy = readyNow();
        boolean off = (readyBefore == 1 && rdy == 0) || (ign != Integer.MIN_VALUE && ign <= 3 && (ignBefore == Integer.MIN_VALUE || ign < ignBefore));
        Diag.put("auto.spegnimento", "dopo 5 s · accensione " + ignBefore + " → " + ign + " · ready " + readyBefore + " → " + rdy
                + " · " + (off ? "esito confermato" : "nessun effetto"));
    }

    // ---- pulsanti a commutazione ----------------------------------------------------------------

    /** Letture «tenute» dopo un tocco: chiave servizio + codice (1.0.2, allineamento punto comune 1), vedi HoldMap. */
    private final HoldMap holds = new HoldMap(HOLD_MS);
    /** Spazi dei codici che non sono un servizio SAIC: proprietà dell'auto e comandi di guida (K_*), BMS di CarService. */
    static final String SVC_AUTO = "auto", SVC_BMS = "bms";

    private int held(String svc, int getCode, int read, long now) {
        return holds.held(svc, getCode, read, now);
    }

    private int predicted(String svc, int getCode, int fallback) {
        return holds.predicted(svc, getCode, fallback, android.os.SystemClock.uptimeMillis());
    }

    private void hold(String svc, int getCode, int value) {
        holds.hold(svc, getCode, value, android.os.SystemClock.uptimeMillis());
    }

    /** Commuta: il servizio SWI69 ha solo "cambia stato" (senza argomenti) per il clima, set(1) per le luci. */
    private void press(int bind, String desc, int setCode, boolean withOne, int getCode, int current, String what) {
        if (bg == null) return;
        if (current == 0 || current == 1) hold(desc, getCode, 1 - current);
        bg.post(() -> {
            try {
                IBinder b = sub(bind);
                if (b != null) {
                    if (withOne) Rpc.call(b, desc, setCode, p -> p.writeInt(1));
                    else Rpc.call(b, desc, setCode, Rpc.NONE);
                }
            } catch (Exception e) {
                Diag.error(what, e.toString());
                forget(bind);
            }
            poll();
        });
    }

    public void toggleAc() {
        press(BIND_HVAC, AC, AC_SWITCH_AC, false, AC_GET_AC, last.acOn, "clima.ac");
    }

    public void toggleAuto() {
        press(BIND_HVAC, AC, AC_SWITCH_AUTO, false, AC_GET_AUTO, last.autoOn, "clima.auto");
    }

    public void toggleFrontDefrost() {
        press(BIND_HVAC, AC, AC_SWITCH_DEFROST, false, AC_GET_DEFROST, last.defrostOn, "clima.sbrinamento");
    }

    /** 0.3.5: lunotto termico, separato dal parabrezza (commuta). */
    public void toggleRearDefrost() {
        if (last.rearDefrostOn < 0) return;
        press(BIND_HVAC, AC, AC_SWITCH_REAR_DEFROST, false, AC_GET_REAR_DEFROST, predicted(AC, AC_GET_REAR_DEFROST, last.rearDefrostOn), "clima.lunotto");
    }

    /**
     * 0.5.0 (SWI68 1.3.0, punto 6): direzione dell'aria scelta direttamente (uno dei sette modi SAIC, 0..6, come MG4
     * Clima), con rilettura. Usata dal tasto "Direzione dell'aria" del menu Clima (viso → viso+piedi → piedi →
     * parabrezza+piedi) e dallo sbrinamento rapido. SWI132: ICarHvacService, codice della direzione già usato dalla 0.3.5.
     */
    public void setAirMode(int mode) {
        if (bg == null || !last.connected || mode < 0 || mode > 6) return;
        bg.post(() -> {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a == null) return;
                Rpc.call(a, AC, AC_SET_FAN_DIR, p -> p.writeInt(mode));
                hold(AC, AC_GET_FAN_DIR, mode);   // tocchi rapidi in ordine
                Diag.put("comando.ultimo", "clima.direzione → " + mode);
            } catch (Exception e) {
                holds.unhold(AC, AC_GET_FAN_DIR);
                Diag.error("clima.direzione", e.toString());
                forget(BIND_HVAC);
            }
            poll();
        });
    }

    public void toggleRearFog() {
        press(BIND_LAMP, LAMP, LAMP_SET_REAR_FOG, true, LAMP_GET_REAR_FOG, last.rearFog, "luci.retronebbia");
    }

    public void toggleFrontFog() {
        press(BIND_LAMP, LAMP, LAMP_SET_FRONT_FOG, true, LAMP_GET_FRONT_FOG, last.frontFog, "luci.fendinebbia");
    }

    // ---- riscaldamento intelligente della batteria (0.4.6 studio, 0.4.8 interruttore) ---------------------------
    /**
     * Come l'app di ricarica originale EH32 (ChargeSettingFragment, "batteria in salute"): proprietà BMS
     * DRVNG_PTC_HEAT 557904937. 0.4.9 (issue SWI68 #51): LETTURA 0 = acceso, 1 = spento, altri valori = non
     * disponibile (vedi heatOn/heatValid); COMANDO 1 accende, 2 spegne. Fino alla 0.4.8 la lettura era scritta al
     * contrario. ICarEvService getDrivingBatteryHeatStatus (codice 14, set 13) non si usa. Lettura qui; comando in
     * setBatteryHeat. MIN_VALUE = non leggibile.
     */
    public static final int BMS_DRVNG_PTC_HEAT = 557904937;
    private static final int EV_GET_BATT_HEAT = 14;

    public int batteryHeat() {
        int v = bms.isReady() && bms.supported(BMS_DRVNG_PTC_HEAT) ? bms.getInt(BMS_DRVNG_PTC_HEAT) : Integer.MIN_VALUE;
        return v == 1 || v == 2 || v == 0 ? v : Integer.MIN_VALUE;
    }

    /** 1.1.0: valore letto valido: 0 acceso, 1 spento; ogni altro valore (anche 2, valore iniziale del servizio) = non disponibile. */
    public static boolean heatValid(int v) {
        return v == 0 || v == 1;
    }

    /** 1.1.0: acceso solo con il valore letto 0 (vedi batteryHeat()). */
    public static boolean heatOn(int v) {
        return v == 0;
    }

    /** Esito del comando del riscaldamento: nessun cambio perché l'auto era in movimento (velocità letta, non zero). */
    public static final int HEAT_NOT_STOPPED = 1;
    /** Esito: comando inviato ma il valore riletto non è cambiato (l'auto non l'ha accettato). */
    public static final int HEAT_REFUSED = 2;
    /** Esito: altro (servizio assente, valore non valido, già così, errore). */
    public static final int HEAT_OTHER = 3;

    /** Esito del comando del riscaldamento: valore riletto (0 acceso, 1/2 spento, MIN_VALUE non letto), se è cambiato e perché no. */
    public interface HeatDone {
        void done(int value, boolean changed, int why);
    }

    private volatile boolean heatBusy;

    /**
     * 0.4.8 (punto 11, issue SWI68 #37): "Riscaldamento intelligente della batteria", come la Gestione ricarica SWI69
     * (EvCharge: ChargeSettingFragment → CarBMSManager.setGlobalProperty(ID_DRVNG_PTC_HEAT 557904937, 1 accende, 2 spegne)).
     * 0.4.9 (issue SWI68 #51): il valore LETTO vale 0 = acceso, 1 = spento (vedi heatOn), come MG4 Energia (CarBackend,
     * stessa proprietà) la cui prova dei comandi riesce sulla SWI69. Fino alla 0.4.8 il launcher leggeva al contrario.
     * 0.4.1 (SWI68 1.2.2): si cambia ANCHE IN MARCIA, come nell'app originale; stato riletto subito prima. Rilettura
     * dopo 2 s: se non è cambiato l'interruttore torna com'era e il messaggio lo dice. done sul thread principale. Il launcher non lo accende mai da
     * solo: solo quando lo chiede l'utente. Log ricarica.riscaldamento.
     */
    public void setBatteryHeat(boolean on, HeatDone done) {
        Handler main = new Handler(Looper.getMainLooper());
        if (bg == null || heatBusy) {
            main.post(() -> done.done(last.batteryHeat, false, HEAT_OTHER));
            return;
        }
        heatBusy = true;
        bg.post(() -> {
            int before = Integer.MIN_VALUE;
            float speed = Float.NaN;
            String res;
            int why = HEAT_OTHER;
            try {
                before = batteryHeat();
                speed = speedKmh();
                if (!heatValid(before)) res = "valore non valido: nessun comando";
                // 0.4.1 (SWI68 1.2.2, decisione di Ernesto, issue SWI68 #37): ANCHE IN MARCIA, come l'app originale; la
                // velocità si legge solo per il log
                else if (heatOn(before) == on) res = "già così: nessun comando";
                else {
                    final int cmd = on ? 1 : 2;
                    boolean sent = bms.setInt(BMS_DRVNG_PTC_HEAT, cmd);
                    final int b = before;
                    final float sp = speed;
                    bg.postDelayed(() -> {
                        int after = batteryHeat();
                        boolean ok = heatValid(after) && heatOn(after) == on;
                        Diag.put("ricarica.riscaldamento", "prima " + b + " (" + (heatOn(b) ? "acceso" : "spento") + ") · metodo "
                                + "BMS DRVNG_PTC_HEAT 557904937 valore " + cmd + " (" + (on ? "accendi" : "spegni") + ")" + (sent ? "" : " (invio non riuscito)")
                                + " · dopo " + (after == Integer.MIN_VALUE ? "non letto" : after + " (" + (!heatValid(after) ? "non disponibile" : heatOn(after) ? "acceso" : "spento") + ")")
                                + " · velocità " + (Float.isNaN(sp) ? "non letta" : String.format(java.util.Locale.US, "%.0f", Math.abs(sp)) + " km/h") + " · "
                                + (ok ? "ok" : "NON accettato dall'auto: interruttore rimesso"));
                        last.batteryHeat = after == Integer.MIN_VALUE ? b : after;
                        final int a = last.batteryHeat;
                        heatBusy = false;
                        main.post(() -> done.done(a, ok, ok ? HEAT_OTHER : HEAT_REFUSED));
                    }, 2000);
                    return;
                }
            } catch (Throwable e) {
                res = "errore " + e.getClass().getSimpleName();
            }
            Diag.put("ricarica.riscaldamento", "prima " + (before == Integer.MIN_VALUE ? "non letto" : before + " ("
                    + (!heatValid(before) ? "non disponibile" : heatOn(before) ? "acceso" : "spento") + ")")
                    + " · richiesto " + (on ? "acceso" : "spento") + " · " + res);
            final int v = before;
            final int w = why;
            heatBusy = false;
            main.post(() -> done.done(v, false, w));
        });
    }

    /** Studio per il Controllo funzioni: le due fonti, sola lettura. */
    public String batteryHeatStudy() {
        int b = bms.isReady() ? bms.getInt(BMS_DRVNG_PTC_HEAT) : Integer.MIN_VALUE;
        String ev;
        try {
            IBinder e = sub(BIND_EV);
            ev = e == null ? "servizio assente" : String.valueOf(Rpc.callInt(e, EV, EV_GET_BATT_HEAT));
        } catch (Exception ex) {
            ev = "errore " + ex.getClass().getSimpleName();
        }
        return "BMS DRVNG_PTC_HEAT " + (b == Integer.MIN_VALUE ? "non leggibile" : b + " (" + (!heatValid(b) ? "non disponibile" : heatOn(b) ? "acceso" : "spento") + ")")
                + " · ICarEvService.getDrivingBatteryHeatStatus " + ev + " (solo studio, non usato)";
    }

    // ---- sedili e volante riscaldati (SWI132) ------------------------------------------------------

    private int carModelConfig = Integer.MIN_VALUE, seatHeatConfig = Integer.MIN_VALUE, wheelHeatConfig = Integer.MIN_VALUE;
    private volatile int seatTargetLeft = -1, seatTargetRight = -1;

    /** Configurazione letta una volta (come l'app Clima originale); stato a ogni giro. Senza comando il pulsante non c'è. */
    private void readComfort(IBinder a, State s, long now) throws Exception {
        if (seatHeatConfig == Integer.MIN_VALUE) {
            IBinder cfg = sub(BIND_CONFIG);
            if (cfg == null) return;
            carModelConfig = Rpc.callInt(cfg, CONFIG, CONFIG_CAR_MODEL);
            wheelHeatConfig = Rpc.callInt(cfg, CONFIG, CONFIG_WHEEL_HEAT);
            seatHeatConfig = Rpc.callInt(cfg, CONFIG, CONFIG_SEAT_HEAT);
            Diag.put("comfort.config", "modello " + carModelConfig + ", sedili " + seatHeatConfig + " (2 = assenti), volante "
                    + wheelHeatConfig + " (0 = presente) → sedili " + (hasSeatHeat() ? "sì" : "no") + ", volante " + (hasWheelHeat() ? "sì" : "no"));
        }
        int ls = -1, rs = -1, wh = -1;
        // 0.3.1: Automatico = configurazione dell'auto, come l'app Clima originale (le letture rispondono anche sulle auto
        // senza riscaldamento, quindi la presenza non si decide dalla risposta); Mostra / Nascondi = scelta dell'utente
        boolean show = "show".equals(comfortMode), hide = "hide".equals(comfortMode);
        boolean seats = !hide && (show || hasSeatHeat()), wheel = !hide && (show || hasWheelHeat());
        if (seats) {
            ls = seatLevel(a, SEAT_DRIVER);
            rs = seatLevel(a, SEAT_PASSENGER);
            s.seatLeft = held(SVC_AUTO, K_SEAT_L, ls >= 0 && ls <= 3 ? ls : show ? 0 : -1, now);
            s.seatRight = held(SVC_AUTO, K_SEAT_R, rs >= 0 && rs <= 3 ? rs : show ? 0 : -1, now);
        }
        if (wheel) {
            wh = Rpc.callInt(a, AC, AC_GET_WHEEL_HEAT);
            s.wheelHeat = held(SVC_AUTO, K_WHEEL, wh == 3 ? 1 : 0, now);
        }
        lastSeatRead[0] = ls;
        lastSeatRead[1] = rs;
        lastSeatRead[2] = wh;
        Diag.put("clima.sedili sx/dx · volante", ls + " / " + rs + " · " + wh);
        Diag.put("comfort.riscaldamento", "presenza: configurazione auto (modello " + carModelConfig + ", sedili " + seatHeatConfig
                + ", volante " + wheelHeatConfig + ") → sedili " + (hasSeatHeat() ? "sì" : "no") + ", volante " + (hasWheelHeat() ? "sì" : "no")
                + " · scelta " + comfortMode + " · letti sx " + ls + " dx " + rs + " volante " + wh + " · ultimo comando " + lastComfortCmd);
    }

    /** Scelta dell'utente per sedili e volante riscaldati: "auto", "show", "hide" (dalle impostazioni). */
    public static volatile String comfortMode = "auto";
    private final int[] lastSeatRead = {-1, -1, -1};
    private volatile String lastComfortCmd = "nessuno";

    /**
     * 0.3.1: dopo circa 1 s si rilegge dall'auto; se il valore non è cambiato il pulsante torna allo stato reale e lo si
     * scrive nella diagnostica.
     */
    private void verifyComfort(int key, int seat, int before, String what) {
        bg.postDelayed(() -> {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a == null) return;
                int now = seat > 0 ? seatLevel(a, seat) : Rpc.callInt(a, AC, AC_GET_WHEEL_HEAT);
                boolean changed = now != before;
                if (!changed) {
                    holds.unhold(SVC_AUTO, key);
                }
                lastComfortCmd = what + " · prima " + before + " · riletto " + now + (changed ? " · ok" : " · NON cambiato: pulsante riportato allo stato reale");
                Diag.put("comfort.riscaldamento.comando", lastComfortCmd);
            } catch (Exception e) {
                Diag.error(what, e.toString());
            }
            poll();
        }, 1100);
    }

    private boolean hasSeatHeat() {
        return seatHeatConfig != Integer.MIN_VALUE && seatHeatConfig != 2;
    }

    private boolean hasWheelHeat() {
        if (wheelHeatConfig != 0) return false;
        for (int m : WHEEL_HEAT_MODELS) if (m == carModelConfig) return true;
        return false;
    }

    private static int seatLevel(IBinder a, int seat) throws RemoteException {
        Integer v = Rpc.call(a, AC, AC_GET_SEAT_HEAT, p -> p.writeInt(seat), android.os.Parcel::readInt);
        return v == null ? -1 : v;
    }

    /**
     * Sedile (barra senza gruppi): ogni tocco invia "premuto" e l'auto passa al livello successivo con il suo ciclo,
     * come l'app Clima originale; si mostra subito il livello previsto (spento → 3 → 2 → 1 → spento) e poi quello letto.
     */
    public void pressSeatLeft() {
        pressSeat(SEAT_DRIVER, K_SEAT_L, last.seatLeft, "clima.sedileSx");
    }

    public void pressSeatRight() {
        pressSeat(SEAT_PASSENGER, K_SEAT_R, last.seatRight, "clima.sedileDx");
    }

    private void pressSeat(int seat, int key, int current, String what) {
        if (bg == null) return;
        int cur = predicted(SVC_AUTO, key, current);
        if (cur < 0) return;
        hold(SVC_AUTO, key, cur == 0 ? 3 : cur - 1);
        bg.post(() -> {
            int before = -1;
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null) {
                    before = seatLevel(a, seat);
                    Rpc.call(a, AC, AC_SWITCH_SEAT_HEAT, p -> p.writeInt(seat));
                }
                Diag.put("comando.ultimo", what + " · premuto");
            } catch (Exception e) {
                Diag.error(what, e.toString());
                forget(BIND_HVAC);
            }
            verifyComfort(key, seat, before, what + " premuto");
        });
    }

    /** Volante: acceso ↔ spento con un "premuto", come l'app Clima originale (l'auto usa 3 per acceso). */
    public void toggleWheelHeat() {
        if (bg == null) return;
        int cur = predicted(SVC_AUTO, K_WHEEL, last.wheelHeat);
        if (cur < 0) return;
        hold(SVC_AUTO, K_WHEEL, cur > 0 ? 0 : 1);
        bg.post(() -> {
            int before = -1;
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null) {
                    before = Rpc.callInt(a, AC, AC_GET_WHEEL_HEAT);
                    Rpc.call(a, AC, AC_SET_WHEEL_HEAT, p -> p.writeInt(1));
                }
                Diag.put("comando.ultimo", "clima.volante · premuto");
            } catch (Exception e) {
                Diag.error("clima.volante", e.toString());
                forget(BIND_HVAC);
            }
            verifyComfort(K_WHEEL, 0, before, "volante premuto");
        });
    }

    /**
     * Gruppo Comfort: porta il sedile al livello successivo nell'ordine spento → 1 → 2 → 3 → spento, come la SWI68.
     * L'auto conosce solo "premuto" (e nessun "spegni"): si preme, distanziando e rileggendo, finché il livello letto è
     * quello voluto (al massimo 4 pressioni).
     */
    public void stepSeat(boolean driver) {
        if (bg == null) return;
        int key = driver ? K_SEAT_L : K_SEAT_R, seat = driver ? SEAT_DRIVER : SEAT_PASSENGER;
        int cur = predicted(SVC_AUTO, key, driver ? last.seatLeft : last.seatRight);
        if (cur < 0) return;
        int target = (cur + 1) % 4;
        hold(SVC_AUTO, key, target);
        if (driver) seatTargetLeft = target; else seatTargetRight = target;
        String what = driver ? "clima.sedileSx" : "clima.sedileDx";
        bg.post(() -> {
            if ((driver ? seatTargetLeft : seatTargetRight) != target) return;   // superato da un tocco più recente
            try {
                IBinder a = sub(BIND_HVAC);
                if (a == null) return;
                int now = seatLevel(a, seat), presses = 0;
                while (now != target && presses < 4 && (driver ? seatTargetLeft : seatTargetRight) == target) {
                    Rpc.call(a, AC, AC_SWITCH_SEAT_HEAT, p -> p.writeInt(seat));
                    presses++;
                    Thread.sleep(450);
                    now = seatLevel(a, seat);
                }
                Diag.put("comando.ultimo", what + " · livello " + target + " · pressioni " + presses + " · letto " + now);
                lastComfortCmd = what + " → livello " + target + " · pressioni " + presses + " · riletto " + now + (now == target ? " · ok" : " · NON raggiunto");
                if (now != target) {
                    holds.unhold(SVC_AUTO, key);
                }
            } catch (Exception e) {
                Diag.error(what, e.toString());
                forget(BIND_HVAC);
            }
            poll();
        });
    }

    /**
     * Ricircolo: il servizio ha solo "cambia" (passa allo stato successivo, come il pulsante della home originale);
     * si mostra subito lo stato previsto (interno ↔ esterno) e poi quello letto dall'auto.
     */
    public void toggleRecirc() {
        if (bg == null) return;
        int cur = predicted(AC, AC_GET_LOOP, last.loopMode);
        if (cur < 0) return;
        hold(AC, AC_GET_LOOP, cur == 0 ? 1 : cur == 1 ? 2 : 0);   // giro Interno → Esterno → Auto
        bg.post(() -> {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null) Rpc.call(a, AC, AC_SWITCH_LOOP, Rpc.NONE);
                Diag.put("clima.ricircoloComando", "cambia (era " + cur + ")");
            } catch (Exception e) {
                Diag.error("clima.ricircolo", e.toString());
                forget(BIND_HVAC);
            }
            poll();
        });
    }

    // ---- temperatura e ventola --------------------------------------------------------------------

    /** Imposta la temperatura lato guida (15 = LO … 31 = HI). Il valore richiesto resta visibile per qualche secondo. */
    public void setDriverTemp(int celsius) {
        int t = Math.max(TEMP_MIN, Math.min(TEMP_MAX, celsius));
        heldTemp = t;
        tempHoldUntil = android.os.SystemClock.uptimeMillis() + HOLD_MS;
        pendingTemp = t;
        sendSoon();
    }

    /** Livello ventola: 0 = spegne il clima, 1..11, 15 = automatico. */
    public void setFanLevel(int level) {
        int l = level == FAN_AUTO || level == FAN_OFF ? level : Math.max(FAN_MIN, Math.min(FAN_MAX, level));
        heldFan = l;
        fanHoldUntil = android.os.SystemClock.uptimeMillis() + HOLD_MS;
        // OFF: l'auto non accetta la ventola a 0 (la rimette a 1 dopo un attimo). Come l'app originale, la ventola resta
        // da 1 in su e "OFF" vuol dire spegnere il clima.
        if (l == FAN_OFF) {
            Diag.put("clima.ventolaOff", "ventola OFF → spengo il clima");
            setHvacPower(false);
            return;
        }
        pendingFan = l;
        sendSoon();
    }

    private void sendPending(IBinder a) throws RemoteException {
        int t = pendingTemp;
        if (t > 0) {
            pendingTemp = -1;
            float f = tempToCar(t);
            Rpc.call(a, AC, AC_SET_DRV_TEMP, p -> p.writeFloat(f));
        }
        int fan = pendingFan;
        if (fan >= 0) {
            pendingFan = -1;
            boolean power = Rpc.callBool(a, AC, AC_GET_POWER);
            if (fan == FAN_OFF) {
                if (power) Rpc.call(a, AC, AC_SWITCH_POWER, Rpc.NONE);
            } else if (fan == FAN_AUTO) {
                if (!Rpc.callBool(a, AC, AC_GET_AUTO)) Rpc.call(a, AC, AC_SWITCH_AUTO, Rpc.NONE);
            } else {
                if (!power) Rpc.call(a, AC, AC_SWITCH_POWER, Rpc.NONE);
                Rpc.call(a, AC, AC_SET_FAN, p -> p.writeInt(fan));
            }
        }
    }

    /** Invia il comando subito, senza riscrivere la UI con una lettura immediata. */
    private void sendSoon() {
        if (bg == null) return;
        bg.post(() -> {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null) sendPending(a);
            } catch (Exception e) {
                Diag.error("clima.comando", e.toString());
                forget(BIND_HVAC);
            }
        });
    }

    /** Accende o spegne il clima (il servizio SWI69 ha solo il comando "cambia stato"). */
    public void setHvacPower(boolean on) {
        if (bg == null) return;
        bg.post(() -> {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null && Rpc.callBool(a, AC, AC_GET_POWER) != on) {
                    Rpc.call(a, AC, AC_SWITCH_POWER, Rpc.NONE);
                }
            } catch (Exception e) {
                Diag.error("clima.accensione", e.toString());
            }
            poll();
        });
    }

    // ---- ricarica: comandi del gestore batteria, come la Gestione ricarica dell'app Energia --------

    /** Limite di ricarica: codice 1..7 (40..100 %). */
    public void setChargeLimitCode(int code) {
        if (code < 1 || code > 7) return;
        chargeCommand(CarBms.CHRG_TRGT_SOC, code, code, "ricarica.limite → " + limitPercent(code) + "%");
    }

    /** Corrente di ricarica AC: codice 1..4 (6 A, 8 A, 16 A, Max). */
    public void setCurrentLimit(int code) {
        if (code < 1 || code > 4) return;
        chargeCommand(CarBms.ALTNG_CHRG_CRNT, code, code, "ricarica.corrente → " + CURRENT_LABELS[code - 1]);
    }

    /** Avvia o ferma la ricarica (cavo collegato). */
    public void setCharging(boolean start) {
        chargeCommand(CarBms.CHRG_CTRL, CTRL_PREPARING, start ? CTRL_START : CTRL_STOP, "ricarica." + (start ? "avvia" : "ferma"));
    }

    /** Avvia o ferma la scarica V2L. */
    public void setDischarging(boolean start) {
        chargeCommand(CarBms.V2X, CTRL_PREPARING, start ? CTRL_START : CTRL_STOP, "v2l." + (start ? "avvia" : "ferma"));
    }

    private void chargeCommand(int prop, int shown, int value, String what) {
        if (bg == null) return;
        hold(SVC_BMS, prop, shown);
        bg.post(() -> {
            boolean sent = bms.setInt(prop, value);
            Diag.put("ricarica.ultimoComando", what + (sent ? " · inviato" : " · non inviato (gestore batteria non pronto)"));
            poll();
        });
    }

    /** 0.4.0 (punto 6): sblocca la presa di ricarica (stesso comando della Gestione ricarica: blocco presa = 2). */
    public void unlockChargingSocket() {
        if (bg == null) return;
        hold(SVC_BMS, CarBms.CHRG_LOCK, 2);
        bg.post(() -> {
            boolean sent = bms.setInt(CarBms.CHRG_LOCK, 2);
            String ora = new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(new java.util.Date());
            Diag.put("ricarica.sbloccaPresa", (sent ? "inviato alle " : "NON inviato (gestore batteria non pronto) alle ") + ora);
            poll();
        });
    }
}
