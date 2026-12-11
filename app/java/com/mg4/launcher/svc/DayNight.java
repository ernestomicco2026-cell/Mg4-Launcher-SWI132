package com.mg4.launcher.svc;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.SystemClock;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * 0.3.1: giorno/notte per il tema automatico. Il sistema dell'auto non cambia uiMode (nei log restava sempre "giorno"),
 * e la home originale della SWI132 (com.saicmotor.launcher, A9_Launcher_V1.0.2.20) non ha un giorno/notte suo: usa
 * solo i temi (SKIN_THEME_CONFIG) e ignora l'avviso giorno/notte del quadro (notifyClusterDayNightModeChange vuoto).
 * Catena delle fonti, la prima valida decide:
 * <ol>
 *   <li>uiMode di sistema, solo se cambia davvero rispetto all'avvio;</li>
 *   <li>segnale della home originale: non esiste su questo firmware (resta nella diagnostica);</li>
 *   <li>fari (anabbaglianti o luci di posizione, come la schermata a riposo della home originale), ma solo intorno ad
 *       alba e tramonto: in Italia gli anabbaglianti sono obbligatori anche di giorno fuori città;</li>
 *   <li>alba e tramonto calcolati senza rete dalla posizione (riserva: fuso orario, poi centro Italia).</li>
 * </ol>
 * 0.3.2: uiMode si ignora anche se resta fermo (giorno o notte) da 12 ore di accensione e contraddice il sole (notte con
 * il sole sopra +6°, giorno con il sole sotto −6°); alla prima accensione senza storico basta "notte" con il sole sopra
 * +10°. Resta ignorato finché uiMode non cambia davvero; allora fari → alba/tramonto.
 * Il cambio si applica solo dopo che il nuovo valore resta uguale per 60 s. La scelta manuale ha sempre la precedenza
 * (la gestisce Theme).
 * <p>
 * 0.3.8 (SWI68 1.1.0 / SWI69 0.4.9): DECIDE IL SOLE (decisione di Ernesto: in Italia gli anabbaglianti sono obbligatori
 * fuori città anche di giorno, e "fari accesi = notte" mandava in notte col sole alto). La catena sopra resta solo nel
 * log ("dettagli"); uiMode non è una fonte (decide il launcher, il sistema segue: syncSystem e riallineamento).
 * <ol>
 *   <li>sole sopra 6°: GIORNO, anche con i fari accesi; unica eccezione la galleria (sensore di luce, sotto);</li>
 *   <li>sole tra l'orizzonte e 6° (alba, tramonto): giorno, ma con i fari accesi NOTTE (anticipa la notte);</li>
 *   <li>sole sotto l'orizzonte: NOTTE.</li>
 * </ol>
 * Galleria: col sole alto si passa a notte solo se il sensore di luce dice buio per almeno 10 s, e si torna a giorno dopo
 * 10 s di luce. Il sensore conta solo se su questa auto ha già misurato la luce del giorno. Mai più di un cambio al minuto
 * (tranne la galleria). Log tema.decisione quando cambia la scelta o il motivo.
 * <p>
 * 0.6.2 (dalla SWI68 1.4.1, punto 9): più veloce e senza cambi avanti e indietro.
 * <ul>
 * <li>fasce del sole: sotto −2° notte, sopra +6° giorno; in mezzo decidono i fari (e l'auto), con UN SOLO passaggio:
 * all'alba solo verso il giorno, al tramonto solo verso la notte (salvo gallerie, col sole alto);</li>
 * <li>fari cambiati: il tema segue dopo circa 5 s (prima 60 s più il giro di 10 s), al massimo un cambio ogni 2 minuti;
 * la galleria resta rapida;</li>
 * <li>avvio e ripartenza: si parte con il tema dell'ultimo viaggio e la prima decisione si prende quando i fari sono
 * leggibili (al massimo 3 s); nessun lampeggio;</li>
 * <li>il sistema che cambia il tema da solo (uiMode o SKIN_THEME_CONFIG non scritti dal launcher): col tema automatico
 * il launcher lo segue e NON lo ribalta, fino al prossimo cambio vero di fari o di fascia del sole. La scelta manuale
 * si rimette come prima.</li>
 * </ul>
 * La regola è in {@link Brain} (pura, per le prove), uguale alla SWI68 1.4.1.
 */
public final class DayNight {
    /** 0.6.2: conferma 5 s (prima 60). */
    static final long CONFIRM_MS = 5_000;
    private static final long STABLE_MS = CONFIRM_MS;
    /** 0.6.2: avvio: attesa massima dei fari leggibili; tema dell'ultimo viaggio. */
    static final long START_WAIT_MS = 3_000;
    static final String K_LAST_DAY = "temaUltimoViaggio";
    /** Intorno ad alba e tramonto (minuti) i fari decidono; fuori da qui decide il sole. */
    private static final int TWILIGHT_MIN = 75;

    private DayNight() {}

    // ---- valori letti dall'auto (VehicleClient) -------------------------------------------------
    static volatile int dipped = Integer.MIN_VALUE, side = Integer.MIN_VALUE, switchPos = Integer.MIN_VALUE;
    static volatile int ipkDayNight = Integer.MIN_VALUE, ipkDim = Integer.MIN_VALUE;
    private static volatile long lampsAt;

    /** Fari letti dall'auto (valori grezzi del servizio luci, come la home originale). */
    static void setLamps(int dippedBeam, int sideLight, int switchPosition) {
        int before = headlights();
        dipped = dippedBeam;
        side = sideLight;
        switchPos = switchPosition;
        lampsAt = SystemClock.uptimeMillis();
        int now = headlights();
        // 0.3.5 (punto 0c): fari prima non leggibili (servizio luci non pronto all'avvio) e ora sì: si ridecide subito
        if (before < 0 && now >= 0 && !lightsSeen) {
            lightsSeen = true;
            redecideNow("fari leggibili (" + (now == 1 ? "accesi" : "spenti") + ")");
        } else if (before >= 0 && now >= 0 && before != now) {
            lightsChanged(now);   // 0.6.2 (SWI68 1.4.1, punto 9a): il tema segue in ~5 s
        }
    }

    /** 0.6.2 (punto 9a): i fari sono cambiati: la home ricontrolla subito e dopo i 5 s di conferma. */
    static void lightsChanged(int now) {
        Runnable r = onChange;
        if (r == null) return;
        MAIN.postDelayed(r, 300);
        MAIN.postDelayed(r, CONFIRM_MS + 300);
    }

    private static volatile boolean lightsSeen;
    private static volatile Context appCtx;
    private static volatile Runnable onChange;

    /** La home si fa avvisare quando il tema automatico cambia subito (senza i 60 s di conferma). */
    public static void setOnChange(Runnable r) {
        onChange = r;
    }

    /**
     * 0.3.5 (punto 0c, da SWI68 1.0.6): i fari sono diventati leggibili o è cambiata la fonte nelle impostazioni: si rilegge
     * e si ridecide SUBITO, senza i 60 s di conferma; se il tema cambia la home si ricostruisce. Log tema.ridecisione.
     */
    public static void redecideNow(String why0) {
        MAIN.post(() -> {
            String why = why0;
            Context c = appCtx;
            if (c == null) return;
            boolean changed;
            String src;
            synchronized (DayNight.class) {
                Eval e;
                try {
                    e = evaluate(c);
                } catch (Throwable t) {
                    Diag.error("tema.ridecisione", t.toString());
                    return;
                }
                pending = null;
                boolean wasStart = startWaiting;
                startWaiting = false;
                brain.pending = null;
                brain.follow = false;
                changed = applied == null || applied != e.day;
                applied = e.day;
                brain.applied = e.day;
                if (changed) brain.appliedAt = SystemClock.elapsedRealtime();
                saveLast(c, e.day);
                if (wasStart) why = "avvio: " + why;
                source = e.source;
                lastDetail = e.detail;
                src = e.source + " → " + (e.day ? "giorno" : "notte");
                if (changed) lastChange = stamp() + " (subito: " + why + ")";
            }
            Diag.put("tema.ridecisione", why + " · fonte " + src + (changed ? "" : " (già così)"));
            if (changed) {
                syncSystem(c, "subito: " + why);
                Runnable r = onChange;
                if (r != null) r.run();
            }
        });
    }

    static void setCluster(int dayNight, int dim) {
        ipkDayNight = dayNight;
        ipkDim = dim;
    }

    /** Anabbaglianti accesi? 1 sì, 0 no, -1 non si sa. */
    public static int lowBeam() {
        int d = dipped;
        if (d == Integer.MIN_VALUE || SystemClock.uptimeMillis() - lampsAt > 30_000) return -1;
        return d >= 1 && d <= 3 ? 1 : d == 0 ? 0 : -1;
    }

    /** Luci di posizione accese? (3 = accese, come isFrontActive della home originale) 1 sì, 0 no, -1 non si sa. */
    public static int positionLights() {
        int s = side;
        if (s == Integer.MIN_VALUE || SystemClock.uptimeMillis() - lampsAt > 30_000) return -1;
        return s == 3 ? 1 : s >= 0 && s <= 2 ? 0 : -1;
    }

    /** Fari sul disegno dell'auto: 1 accesi, 0 spenti, -1 stato non leggibile. */
    public static int headlights() {
        int lb = lowBeam(), pl = positionLights();
        if (lb == 1 || pl == 1) return 1;
        if (lb == 0 || pl == 0) return 0;
        return -1;
    }

    // ---- stato applicato --------------------------------------------------------------------------
    private static Integer startNight;          // uiMode all'avvio
    private static boolean uiModeMoved;
    private static Boolean applied;             // tema automatico applicato (true = giorno)
    private static Boolean pending;
    private static long pendingSince;
    private static String source = "—", lastChange = "—", lastDetail = "";
    private static volatile double lastSunElevation = Double.NaN;
    private static volatile boolean stuckNow;

    // ---- 0.3.2: letture per il Controllo funzioni --------------------------------------------------

    /** Fonte usata adesso. */
    public static synchronized String source() {
        return source;
    }

    /** Tema automatico applicato: true giorno, false notte, null non ancora deciso. */
    public static synchronized Boolean applied() {
        return applied;
    }

    /** Altezza del sole in gradi (NaN se non ancora calcolata). */
    public static double sunElevation() {
        return lastSunElevation;
    }

    /** uiMode considerato bloccato (ignorato). */
    public static boolean uiStuck() {
        return stuckNow;
    }

    /** 0.6.2: regola con il suo stato (conferma, passaggio unico, seguito dell'auto, storia per il controllo). */
    private static final Brain brain = new Brain();
    /** 0.6.2: avvio con il tema dell'ultimo viaggio, in attesa dei fari leggibili. */
    private static boolean startWaiting;
    private static volatile boolean sunRising;
    private static String lastWhyLogged = "";

    private static void saveLast(Context c, boolean day) {
        try {
            c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).edit().putBoolean(K_LAST_DAY, day).apply();
        } catch (Throwable ignored) {
        }
    }

    /**
     * Giorno secondo la regola. Va chiamato spesso (ogni 10 s, al cambio dei fari) e a ogni costruzione della home.
     * 0.6.2 (punto 9b): al primo uso, se il sole è nella fascia dei fari e i fari non sono ancora leggibili, si parte con
     * il tema dell'ultimo viaggio e si decide quando i fari si leggono (al massimo 3 s).
     */
    public static synchronized boolean isDay(Context c) {
        if (appCtx == null) appCtx = c.getApplicationContext();
        if (startWaiting) return applied == null || applied;
        Eval e = evaluate(c);
        long now = SystemClock.elapsedRealtime();
        if (applied == null) {
            SharedPreferences sp = c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
            Boolean saved = sp.contains(K_LAST_DAY) ? sp.getBoolean(K_LAST_DAY, true) : null;
            double el = lastSunElevation;
            boolean band = !Double.isNaN(el) && el >= SUN_NIGHT && el <= SUN_HIGH;
            if (saved != null && band && headlights() < 0) {
                applied = saved;
                startWaiting = true;
                lastChange = stamp() + " (avvio: tema dell'ultimo viaggio)";
                Diag.put("tema.decisione", "avvio con il tema dell'ultimo viaggio (" + (saved ? "giorno" : "notte") + ") · sole "
                        + String.format(Locale.US, "%.1f", el) + "° · aspetto i fari (al massimo 3 s)");
                MAIN.postDelayed(() -> {
                    if (startWaiting) redecideNow("3 s senza fari leggibili");
                }, START_WAIT_MS);
            } else {
                applied = e.day;
                lastChange = stamp() + " (avvio)";
                saveLast(c, e.day);
            }
            brain.applied = applied;
            brain.appliedAt = now;
            source = e.source;
            syncSystem(c, "avvio");
            startDriftWatch(appCtx);
            startLightSensor(appCtx);
            lastDetail = e.detail;
            return applied;
        }
        Brain.Out o = brain.step(now, lastSunElevation, sunRising, headlights(), luxState(lastSunElevation), e.day, clock());
        if (o.why != null && !o.why.equals(lastWhyLogged)) {
            lastWhyLogged = o.why;
            Diag.put("tema.decisione", "regola: " + o.why);
        }
        pending = brain.pending;
        pendingSince = brain.pending == null ? 0 : SystemClock.uptimeMillis() - (now - brain.pendingSince);
        source = e.source;
        if (o.changed) {
            applied = brain.applied;
            appliedAt = SystemClock.uptimeMillis();
            lastChange = stamp() + (e.tunnel ? " (galleria, sensore di luce 10 s)" : "");
            saveLast(c, applied);
            syncSystem(c, "decisione del launcher (" + (e.tunnel ? "galleria" : e.source) + ")");
            Runnable r = onChange;
            if (r != null) MAIN.post(r);
        } else if (brain.pending != null) {
            Runnable r = onChange;   // conferma tra 5 s: la home ricontrolla allora, non al prossimo giro di 10 s
            if (r != null) MAIN.postDelayed(r, Math.max(300, CONFIRM_MS - (now - brain.pendingSince) + 300));
        }
        lastDetail = e.detail;
        return applied;
    }

    /** Per le prove: ora finta (0 = ora vera). */
    static volatile long testWall;

    static long wall() {
        return testWall != 0 ? testWall : System.currentTimeMillis();
    }

    /** Per le prove: altezza del sole adesso con la posizione che usa il tema. */
    static double elevationNow(Context c) {
        Sun s = sun(c);
        return elevation(s.lat, s.lon, wall());
    }

    private static String clock() {
        return new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
    }

    /** 0.6.2: per controllo.tema. */
    public static synchronized String historyCheck() {
        return brain.history();
    }

    public static synchronized boolean historyOk() {
        return brain.reversal == null && brain.late == null;
    }

    /** Per le prove. */
    static synchronized void resetForTest() {
        applied = null;
        pending = null;
        startWaiting = false;
        lightsSeen = false;
        dipped = side = switchPos = Integer.MIN_VALUE;
        lastWhyLogged = "";
        brain.applied = brain.pending = null;
        brain.follow = false;
        brain.lastLights = -2;
        brain.lightsChangedAt = brain.lastOurAt = 0;
        brain.reversal = brain.late = null;
        brain.changes = brain.lightsSeen = 0;
        brain.appliedAt = Long.MIN_VALUE / 4;
    }

    /** Riga per tema.stato (senza la parte della scelta manuale, che aggiunge Theme). */
    public static synchronized String status() {
        String wait = pending == null ? "" : " · in attesa di passare a " + (pending ? "giorno" : "notte") + " ("
                + Math.max(0, (STABLE_MS - (SystemClock.uptimeMillis() - pendingSince)) / 1000) + " s)";
        return "fonte " + source + " · " + lastDetail + wait + " · ultimo cambio " + lastChange;
    }

    private static String stamp() {
        return new SimpleDateFormat("dd/MM HH:mm:ss", Locale.US).format(new Date());
    }

    private static final class Eval {
        boolean day, tunnel;
        String source, detail;
    }

    private static Eval evaluate(Context c) {
        Eval e = new Eval();
        StringBuilder d = new StringBuilder();
        // a) uiMode, solo se cambia davvero
        int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        if (startNight == null) startNight = night;
        if (night != startNight && night != Configuration.UI_MODE_NIGHT_UNDEFINED) uiModeMoved = true;
        d.append("uiMode ").append(night == Configuration.UI_MODE_NIGHT_YES ? "notte" : night == Configuration.UI_MODE_NIGHT_NO ? "giorno" : "non definito")
                .append(uiModeMoved ? " (cambiato)" : " (fermo)");
        // d) sole (serve anche ai fari e al controllo di uiMode)
        Sun sun = sun(c);
        double elev = elevation(sun.lat, sun.lon, wall());
        lastSunElevation = elev;
        sunRising = elevation(sun.lat, sun.lon, wall() + 10 * 60_000L) > elev;   // 0.6.2: alba o tramonto
        // 0.3.2: uiMode fermo da 12 h di accensione che contraddice il sole → bloccato, ignorato
        int uiNight = night == Configuration.UI_MODE_NIGHT_YES ? 1 : night == Configuration.UI_MODE_NIGHT_NO ? 0 : -1;
        SharedPreferences sp = c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        trackUiChanges(sp, uiNight);
        if (uiNight >= 0 && !Double.isNaN(elev)) {
            boolean contradicts = uiNight == 1 ? elev > 6 : elev < -6;
            long onMs = sp.getLong(K_UI_ON_MS, 0) + onPending;
            boolean noHistory = sp.getLong(K_UI_CHANGED_AT, 0) == 0 && onMs < UI_STUCK_ON_MS;
            if (!sp.getBoolean(K_UI_STUCK, false)) {
                if (onMs >= UI_STUCK_ON_MS && contradicts) markStuck(sp, "mai cambiato da 12 h, contraddice il sole");
                else if (noHistory && uiNight == 1 && elev > 10) markStuck(sp, "prima accensione, notte con il sole a " + Math.round(elev) + "°");
            }
        }
        stuckNow = sp.getBoolean(K_UI_STUCK, false);
        if (stuckNow) d.append(" · uiMode bloccato (").append(sp.getString(K_UI_STUCK_WHY, "bloccato")).append("): ignorato");
        long at = sp.getLong(K_UI_CHANGED_AT, 0);
        d.append(" · ultimo cambio uiMode ").append(at == 0 ? "mai visto" : new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(at)))
                .append(" (").append((sp.getLong(K_UI_ON_MS, 0) + onPending) / 3_600_000L).append(" h di accensione da allora)");
        int minNow = minutesNow();
        boolean sunDay = sun.valid ? (minNow >= sun.rise && minNow < sun.set) : (minNow >= 7 * 60 && minNow < 18 * 60);
        boolean twilight = sun.valid && (Math.abs(minNow - sun.rise) <= TWILIGHT_MIN || Math.abs(minNow - sun.set) <= TWILIGHT_MIN);
        // c) fari
        int lb = lowBeam(), pl = positionLights();
        d.append(" · fari anabb. ").append(lb < 0 ? "?" : lb == 1 ? "accesi" : "spenti")
                .append(" posiz. ").append(pl < 0 ? "?" : pl == 1 ? "accese" : "spente")
                .append(" (grezzi ").append(raw(dipped)).append('/').append(raw(side)).append('/').append(raw(switchPos)).append(')');
        d.append(" · sole alba ").append(sun.valid ? hm(sun.rise) : "?").append(" tramonto ").append(sun.valid ? hm(sun.set) : "?")
                .append(" (").append(sun.where).append(')');
        if (!Double.isNaN(elev)) d.append(" · sole a ").append(Math.round(elev)).append('°');
        d.append(" · home originale: nessun segnale (solo temi)");
        // 0.3.3: uiMode non è una fonte (resta nel log). 0.3.8: decide il sole (vedi decide), i fari solo col sole basso
        int hl = headlights();
        double el = Double.isNaN(elev) ? (sunDay ? 30 : -30) : elev;   // senza calcolo del sole: orario
        Decision dec = decide(el, hl, luxState(el));
        e.day = dec.day;
        e.tunnel = dec.tunnel;
        e.source = "sole " + Math.round(el) + "° · fari " + (hl == 1 ? "accesi" : hl == 0 ? "spenti" : "non leggibili") + " · sensore di luce " + luxTxt();
        reason = dec.reason;
        tunnel = dec.tunnel;
        String line = (dec.day ? "giorno" : "notte") + " · " + dec.reason;
        if (!line.equals(lastDecision)) {
            lastDecision = line;   // una riga solo quando cambia la scelta o il motivo, non a ogni giro
            Diag.put("tema.decisione", "sole " + String.format(Locale.US, "%.1f", el) + "° · fari "
                    + (hl == 1 ? "accesi" : hl == 0 ? "spenti" : "non leggibili") + " · sensore di luce " + luxTxt() + " → " + line);
        }
        if (twilight || lb >= 0) d.append(" · (vicino ad alba/tramonto: ").append(twilight ? "sì" : "no").append(')');
        e.detail = d.toString();
        return e;
    }

    // ---- 0.3.8 (SWI68 1.1.0 / SWI69 0.4.9): decide il sole ------------------------------------------------------
    /** Soglie del sole (gradi): sopra SUN_HIGH giorno; sotto l'orizzonte (rifrazione compresa) notte. */
    public static final double SUN_HIGH = 6, HORIZON = -0.833;
    /** 0.6.2 (SWI68 1.4.1): sotto −2° notte; tra −2° e 6° decidono i fari. */
    public static final double SUN_NIGHT = -2;
    /** Non più di un cambio al minuto (tranne la galleria); galleria: 10 s di buio o di luce. */
    private static final long MIN_GAP_MS = 120_000, TUNNEL_MS = 10_000;   // 0.6.2: al massimo un cambio ogni 2 minuti
    /** Sensore di luce: buio sotto LUX_DARK, luce sopra LUX_LIGHT; affidabile dopo averne visto almeno LUX_DAY col sole alto. */
    static final float LUX_DARK = 30, LUX_LIGHT = 100, LUX_DAY = 300;
    private static final String K_LUX_OK = "temaSensoreLuceAffidabile";
    private static long appliedAt;
    private static volatile boolean tunnel;
    private static volatile String reason = "—";
    private static String lastDecision = "";

    /** La decisione di adesso viene dal sensore di luce (galleria). */
    public static boolean tunnelNow() {
        return tunnel;
    }

    /** Motivo della decisione di adesso (Controllo funzioni). */
    public static String reason() {
        return reason;
    }

    static final class Decision {
        final boolean day, tunnel;
        final String reason;

        Decision(boolean day, boolean tunnel, String reason) {
            this.day = day;
            this.tunnel = tunnel;
            this.reason = reason;
        }
    }

    /** Stato del sensore per la galleria: 1 buio da almeno 10 s, 0 luce da almeno 10 s, -1 non usabile / in mezzo. */
    static final int LUX_NONE = -1, LUX_BRIGHT = 0, LUX_TUNNEL = 1;

    /** La regola (pura). elevation: gradi del sole; lights: 1 accesi, 0 spenti, -1 non leggibili; lux: LUX_*. */
    static Decision decide(double elevation, int lights, int lux) {
        if (elevation > SUN_HIGH) {
            if (lux == LUX_TUNNEL) return new Decision(false, true, "galleria: sensore di luce al buio da 10 s col sole alto");
            // con 10 s di luce misurata (uscita dalla galleria) il giorno torna subito, senza i 60 s
            if (lux == LUX_BRIGHT) return new Decision(true, true, "sole alto, sensore di luce in luce da 10 s");
            return new Decision(true, false, lights == 1 ? "sole alto: giorno anche con i fari accesi" : "sole alto");
        }
        if (elevation < SUN_NIGHT) return new Decision(false, false, "sole sotto −2°");
        if (lights == 1) return new Decision(false, false, "sole tra −2° e 6°, fari accesi");
        return new Decision(true, false, "sole tra −2° e 6°, fari " + (lights == 0 ? "spenti" : "non leggibili"));
    }

    private static android.hardware.SensorManager luxSm;
    private static android.hardware.SensorEventListener luxListener;
    private static volatile float lux = Float.NaN;
    /** Inizio del buio / della luce attuali (elapsedRealtime), 0 = non in quello stato. Solo sul thread principale. */
    private static volatile long darkSince, brightSince;
    private static boolean luxPosted;

    /** Una volta sola, sul thread principale: il sensore di luce per la galleria (un evento al secondo). */
    private static void startLightSensor(Context c) {
        MAIN.post(() -> {
            if (luxListener != null) return;
            try {
                luxSm = (android.hardware.SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
                android.hardware.Sensor light = luxSm == null ? null : luxSm.getDefaultSensor(android.hardware.Sensor.TYPE_LIGHT);
                if (light == null) return;
                luxListener = new android.hardware.SensorEventListener() {
                    @Override
                    public void onSensorChanged(android.hardware.SensorEvent ev) {
                        if (ev.values == null || ev.values.length == 0) return;
                        onLux(c, ev.values[0]);
                    }

                    @Override
                    public void onAccuracyChanged(android.hardware.Sensor sn, int a) {
                    }
                };
                luxSm.registerListener(luxListener, light, 1_000_000, MAIN);
            } catch (Throwable e) {
                luxListener = null;
                Diag.error("tema.decisione", "sensore di luce: " + e.getClass().getSimpleName());
            }
        });
    }

    private static void onLux(Context c, float v) {
        lux = v;
        long now = SystemClock.elapsedRealtime();
        SharedPreferences sp = c.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        boolean okSensor = sp.getBoolean(K_LUX_OK, false);
        if (v >= LUX_DAY && lastSunElevation > SUN_HIGH && !okSensor) {
            sp.edit().putBoolean(K_LUX_OK, true).apply();
            okSensor = true;
            Diag.put("tema.decisione", "sensore di luce affidabile: " + Math.round(v) + " lux col sole a " + Math.round(lastSunElevation)
                    + "° (da ora vale per la galleria)");
        }
        if (v < LUX_DARK) {
            brightSince = 0;
            if (darkSince == 0) darkSince = now;
        } else if (v >= LUX_LIGHT) {
            darkSince = 0;
            if (brightSince == 0) brightSince = now;
        } else {
            darkSince = 0;
            brightSince = 0;
        }
        // rivalutazione quando uno dei due stati compie 10 s (una volta, non a ogni evento)
        long since = darkSince != 0 ? darkSince : brightSince;
        if (since != 0 && now - since >= TUNNEL_MS && !luxPosted && okSensor && lastSunElevation > SUN_HIGH) {
            luxPosted = true;
            isDay(c);   // la galleria si applica subito (isDay avvisa la home con onChange)
        }
        if (since == 0 || now - since < TUNNEL_MS) luxPosted = false;
    }

    private static int luxState(double elevation) {
        Context c = appCtx;
        if (c == null || elevation <= SUN_HIGH) return LUX_NONE;
        if (!c.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).getBoolean(K_LUX_OK, false)) return LUX_NONE;
        long now = SystemClock.elapsedRealtime();
        if (darkSince != 0 && now - darkSince >= TUNNEL_MS) return LUX_TUNNEL;
        if (brightSince != 0 && now - brightSince >= TUNNEL_MS) return LUX_BRIGHT;
        return LUX_NONE;
    }

    private static String luxTxt() {
        if (luxListener == null) return "assente";
        float v = lux;
        Context c = appCtx;
        boolean ok = c != null && c.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).getBoolean(K_LUX_OK, false);
        return (Float.isNaN(v) ? "in lettura" : Math.round(v) + " lux") + (ok ? "" : " (non usato: non ha mai misurato la luce del giorno)");
    }

    // ---- 0.3.3 (da SWI69 0.4.4, EH32): il tema si scrive nel sistema come fanno le app SAIC ----------------

    /** Impostazione di sistema delle app SAIC EH32 (SWI69/SWI131/SWI132): 0 = scuro (notte), 1 = chiaro (giorno). */
    public static final String SKIN_KEY = "SKIN_THEME_CONFIG";
    /** Avviso che fa ricaricare il tema a launcher SAIC, SystemUI, Clima e alle altre app SAIC. */
    public static final String SKIN_ACTION = "com.saicmotor.changeSkin";
    private static volatile String sysTxt = "non ancora scritto";
    private static volatile boolean appliedOk = true;
    private static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());

    private static Boolean wanted(Context c) {
        String mode = c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).getString("theme", "auto");
        return "giorno".equals(mode) ? Boolean.TRUE : "notte".equals(mode) ? Boolean.FALSE : applied;
    }

    /** Modo del tema SAIC (Settings.System): 1 automatico (decide SAIC), 0 manuale (ModeConstants SCREEN_SKIN_MODE_*). */
    public static final String SKIN_MODE_KEY = "screen_skin_mode";
    private static final String K_SKIN_MODE_BEFORE = "temaSaicModoPrima";
    /** 0.3.5 (punto 14): SKIN_THEME_CONFIG assente o scrittura rifiutata (IllegalArgumentException): non si scrive più. */
    private static volatile boolean skinRefused;
    private static volatile String absentLogged;

    /** Il tema di sistema SAIC c'è (SKIN_THEME_CONFIG leggibile e scrivibile)? */
    public static boolean skinPresent(Context c) {
        if (skinRefused) return false;
        try {
            return android.provider.Settings.System.getString(c.getContentResolver(), SKIN_KEY) != null;
        } catch (Throwable e) {
            return false;
        }
    }

    private static int skinMode(android.content.ContentResolver cr) {
        try {
            return android.provider.Settings.System.getInt(cr, SKIN_MODE_KEY, -1);
        } catch (Throwable e) {
            return -1;
        }
    }

    /**
     * Scrive nel sistema il tema effettivo (scelta manuale Giorno/Notte, altrimenti quello automatico): Settings.System
     * SKIN_THEME_CONFIG (0 scuro, 1 chiaro) con l'avviso com.saicmotor.changeSkin, come il servizio CarAdapterService e le
     * Impostazioni SAIC, e UiModeManager.setNightMode(MODE_NIGHT_NO/YES) come la SWI68 (permesso MODIFY_DAY_NIGHT_MODE,
     * firma platform). Ognuno si scrive solo se il valore è diverso: all'avvio, alle decisioni del launcher e alla scelta
     * manuale; mai a ogni giro. 3 s dopo si rilegge il tema davvero applicato (SKIN_THEME_CONFIG e Configuration.uiMode).
     * Log tema.sistema.
     * <p>
     * 0.3.7 (SWI68 1.0.8 punto 2): decide il launcher e il sistema segue, anche in automatico. Con screen_skin_mode = 1
     * (tema automatico SAIC) prima il launcher lasciava decidere SAIC: ora si passa a manuale (0) ricordando il valore di
     * prima, che torna con la disinstallazione dal launcher. SKIN_THEME_CONFIG assente o rifiutato: solo l'avviso SAIC e
     * UiModeManager (una riga nel log per valore).
     */
    public static void syncSystem(Context ctx, String why) {
        Context c = ctx.getApplicationContext();
        SharedPreferences sp = c.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        synchronized (DayNight.class) {
            driftWrites.clear();   // nuova decisione del launcher → la protezione dal ping-pong riparte
            driftStopped = false;
        }
        android.content.ContentResolver cr = c.getContentResolver();
        String at = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        int modeBefore = skinMode(cr);
        String modeTxt;
        // screen_skin_mode: con il tema automatico SAIC (1) si passa a manuale (0): il tema lo decide il launcher
        try {
            if (modeBefore == 1) {
                if (!sp.contains(K_SKIN_MODE_BEFORE)) sp.edit().putInt(K_SKIN_MODE_BEFORE, modeBefore).apply();
                android.provider.Settings.System.putInt(cr, SKIN_MODE_KEY, 0);
                modeTxt = " · tema SAIC " + SKIN_MODE_KEY + " 1 → " + skinMode(cr) + " (decide il launcher; il valore di prima torna con la disinstallazione)";
            } else {
                modeTxt = " · tema SAIC " + SKIN_MODE_KEY + " " + modeBefore + (modeBefore == 0 ? " (manuale)" : " (assente)");
            }
        } catch (Throwable e) {
            modeTxt = " · tema SAIC " + SKIN_MODE_KEY + " " + modeBefore + " · scrittura non riuscita " + e.getClass().getSimpleName();
        }
        Boolean day = wanted(c);
        if (day == null) {
            Diag.put("tema.sistema", "alle " + at + " · " + why + modeTxt);
            return;
        }
        String ui = writeUiMode(c, day);
        if (!skinPresent(c)) {
            systemFallback(c, day, "assente", at, why + modeTxt, ui);
            checkApplied(c, day, false);
            return;
        }
        int want = day ? 1 : 0;
        try {
            int now = android.provider.Settings.System.getInt(cr, SKIN_KEY, -1);
            if (now == want) {
                sysTxt = "già " + (day ? "giorno" : "notte") + " (" + SKIN_KEY + " " + now + ") · " + ui + " · controllato alle " + at + " · " + why + modeTxt;
            } else {
                boolean ok;
                try {
                    ok = android.provider.Settings.System.putInt(cr, SKIN_KEY, want);
                } catch (IllegalArgumentException iae) {
                    skinRefused = true;
                    systemFallback(c, day, "scrittura rifiutata (IllegalArgumentException)", at, why + modeTxt, ui);
                    checkApplied(c, day, false);
                    return;
                }
                c.sendBroadcast(new android.content.Intent(SKIN_ACTION));
                int after = android.provider.Settings.System.getInt(cr, SKIN_KEY, -1);
                sysTxt = "scritto " + (day ? "giorno" : "notte") + " (" + SKIN_KEY + " " + now + " → " + want + ", avviso " + SKIN_ACTION
                        + ") · " + ui + " · alle " + at + " · esito " + (ok && after == want ? "ok" : "errore (il sistema dice " + after + ")") + " · " + why + modeTxt;
            }
        } catch (Throwable e) {
            sysTxt = "scritto " + (day ? "giorno" : "notte") + " · " + ui + " · alle " + at + " · esito errore " + e.getClass().getSimpleName() + " · " + why + modeTxt;
        }
        Diag.put("tema.sistema", sysTxt);
        checkApplied(c, day, true);
    }

    /** UiModeManager: si scrive solo se il valore è diverso. Restituisce la parte per il log. */
    private static String writeUiMode(Context c, boolean day) {
        try {
            android.app.UiModeManager um = (android.app.UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);
            int want = day ? android.app.UiModeManager.MODE_NIGHT_NO : android.app.UiModeManager.MODE_NIGHT_YES;
            int now = um.getNightMode();
            if (now == want) return "UiModeManager già " + nightName(now);
            um.setNightMode(want);
            int after = um.getNightMode();
            return "UiModeManager " + nightName(now) + " → " + nightName(after) + (after == want ? "" : " (NON cambiato)");
        } catch (Throwable e) {
            return "UiModeManager non riuscito (" + e.getClass().getSimpleName() + ")";
        }
    }

    static String nightName(int m) {
        return m == android.app.UiModeManager.MODE_NIGHT_NO ? "giorno" : m == android.app.UiModeManager.MODE_NIGHT_YES ? "notte"
                : m == android.app.UiModeManager.MODE_NIGHT_AUTO ? "automatico" : "valore " + m;
    }

    /** 3 s dopo si guarda il tema davvero applicato: SKIN_THEME_CONFIG (se c'è) e Configuration.uiMode. */
    private static void checkApplied(Context c, boolean day, boolean skin) {
        final String base = sysTxt;
        MAIN.postDelayed(() -> {
            int v = -1;
            if (skin) {
                try {
                    v = android.provider.Settings.System.getInt(c.getContentResolver(), SKIN_KEY, -1);
                } catch (Throwable ignored) {
                }
            }
            int ui = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            Boolean eff = ui == Configuration.UI_MODE_NIGHT_NO ? Boolean.TRUE : ui == Configuration.UI_MODE_NIGHT_YES ? Boolean.FALSE : null;
            boolean skinOk = !skin || v == (day ? 1 : 0);
            boolean uiOk = eff != null && eff == day;
            appliedOk = skinOk && uiOk;
            Diag.put("tema.sistema", base + " · dopo 3 s:" + (skin ? " " + SKIN_KEY + " " + (v == 1 ? "giorno" : v == 0 ? "notte" : "non leggibile") + "," : "")
                    + " uiMode " + (eff == null ? "non definito" : eff ? "giorno" : "notte") + (appliedOk ? "" : " (DIVERSO da quello scritto)"));
        }, 3000);
    }

    /** SKIN_THEME_CONFIG assente: niente Settings, solo l'avviso SAIC (UiModeManager già scritto). Una riga nel log per valore. */
    private static void systemFallback(Context c, boolean day, String what, String at, String why, String ui) {
        try {
            c.sendBroadcast(new android.content.Intent(SKIN_ACTION));
        } catch (Throwable ignored) {
        }
        sysTxt = "tema di sistema non presente (" + SKIN_KEY + " " + what + "): niente scrittura in Settings · avviso " + SKIN_ACTION
                + " · " + ui + " · alle " + at + " · " + why;
        String k = what + "/" + day;
        if (!k.equals(absentLogged)) {
            absentLogged = k;
            Diag.put("tema.sistema", sysTxt);
        }
    }

    // ---- 0.3.7 (SWI68 1.0.8 punto 3): tema del sistema cambiato da un'altra app ---------------------------------
    //
    /**
     * 1.4.1 (punto 9): la regola, pura (per le prove). Prende ogni volta sole, verso del sole, fari, sensore di luce e la
     * decisione delle fasce; tiene la conferma di 5 s, il massimo di un cambio ogni 2 minuti, il passaggio unico all'alba
     * e al tramonto, il seguito dell'auto e la storia per il Controllo funzioni.
     */
    static final class Brain {
        Boolean applied, pending;
        long appliedAt = Long.MIN_VALUE / 4, pendingSince;
        /** Seguito del cambio fatto dall'auto: fino al prossimo cambio di fari o di fascia. */
        boolean follow;
        int followLights, followBand;
        int lastLights = -2;
        long lightsChangedAt;
        /** Storia: ultimo cambio nostro (ora di sistema), ritorno indietro entro 2 minuti, fari seguiti in ritardo. */
        long lastOurAt;
        String reversal, late;
        int changes, lightsSeen;

        static final class Out {
            boolean changed;
            String why;
        }

        static int band(double el) {
            return el > SUN_HIGH ? 2 : el < SUN_NIGHT ? 0 : 1;
        }

        /** Il sistema è passato a day da solo: si segue (niente ribaltamento). */
        void carSays(boolean day, double el, int lights) {
            applied = day;
            pending = null;
            follow = true;
            followLights = lights;
            followBand = band(el);
        }

        Out step(long now, double el, boolean rising, int lights, int lux, boolean target, String clock) {
            Out o = new Out();
            if (lights != lastLights) {
                if (lastLights >= 0 && lights >= 0) {
                    lightsChangedAt = now;
                    lightsSeen++;
                }
                lastLights = lights;
            }
            Decision d = decide(el, lights, lux);
            String why = d.reason;
            int b = band(el);
            if (follow) {
                if (lights != followLights || b != followBand) {
                    follow = false;
                    why += " · fine del seguito dell'auto (" + (lights != followLights ? "fari cambiati" : "fascia del sole cambiata") + ")";
                } else {
                    target = applied;
                    why = "seguo il cambio fatto dall'auto";
                }
            }
            if (applied == null) {
                applied = target;
                appliedAt = now;
                o.changed = true;
                o.why = why;
                return o;
            }
            long sinceLights = lightsChangedAt == 0 ? -1 : (now - lightsChangedAt) / 1000;
            String lt = sinceLights >= 0 && sinceLights < 600 ? " · fari cambiati " + sinceLights + " s fa" : "";
            if (target == applied) {
                pending = null;
                o.why = (applied ? "giorno" : "notte") + " · " + why + lt;
                return o;
            }
            // passaggio unico nella fascia dei fari: all'alba solo verso il giorno, al tramonto solo verso la notte
            if (!d.tunnel && b == 1 && !follow) {
                if (rising && !target || !rising && target) {
                    pending = null;
                    o.why = (applied ? "giorno" : "notte") + " · " + (rising ? "alba" : "tramonto") + ": " + why
                            + " ma il passaggio di " + (rising ? "questa alba" : "questo tramonto") + " è già fatto (un solo passaggio)" + lt;
                    return o;
                }
            }
            boolean go;
            if (d.tunnel) go = true;
            else if (pending == null || pending != target) {
                pending = target;
                pendingSince = now;
                go = false;
            } else go = now - pendingSince >= CONFIRM_MS && now - appliedAt >= MIN_GAP_MS;
            if (!go) {
                o.why = (applied ? "giorno" : "notte") + " · in conferma " + (target ? "giorno" : "notte") + " · " + why
                        + (now - appliedAt < MIN_GAP_MS ? " · al massimo un cambio ogni 2 minuti" : "") + lt;
                return o;
            }
            pending = null;
            if (lastOurAt != 0 && now - lastOurAt < MIN_GAP_MS && !d.tunnel) reversal = clock;
            if (!d.tunnel && lightsChangedAt != 0 && now - lightsChangedAt > 10_000 && now - lightsChangedAt < 600_000 && lights >= 0
                    && b == 1) late = clock + " (" + (now - lightsChangedAt) / 1000 + " s)";
            lastOurAt = now;
            applied = target;
            appliedAt = now;
            changes++;
            o.changed = true;
            o.why = (d.tunnel ? "galleria: " : "") + why + lt;
            return o;
        }

        String history() {
            return "cambi " + changes + " · cambi dei fari " + lightsSeen + (reversal != null ? " · RITORNO INDIETRO entro 2 minuti alle " + reversal : "")
                    + (late != null ? " · fari seguiti in RITARDO alle " + late : "") + (follow ? " · segue il cambio fatto dall'auto" : "");
        }
    }

    // Cambio di uiMode sentito anche con il launcher dietro (ComponentCallbacks sul contesto dell'app) e controlli a 30 s
    // e 120 s dall'avvio: se il sistema (uiMode o SKIN_THEME_CONFIG) non è più sul tema deciso dal launcher, si riscrive.
    // Al massimo 3 riscritture in 10 minuti: dopo si smette (un'altra app continua a cambiarlo) fino alla prossima
    // decisione del launcher. Sempre sul thread principale.
    private static final int DRIFT_MAX = 3;
    private static final long DRIFT_WINDOW_MS = 10 * 60_000L;
    private static final java.util.ArrayDeque<Long> driftWrites = new java.util.ArrayDeque<>();
    private static boolean driftStopped, driftStarted;

    /** Una volta sola, al primo tema deciso: ascolto dei cambi di configurazione e controlli a 30 s e 120 s. */
    private static void startDriftWatch(Context c) {
        if (driftStarted) return;
        driftStarted = true;
        try {
            c.registerComponentCallbacks(new android.content.ComponentCallbacks() {
                @Override
                public void onConfigurationChanged(Configuration cfg) {
                    MAIN.postDelayed(() -> checkDrift(c, "cambio di configurazione"), 1500);
                }

                @Override
                public void onLowMemory() {
                }
            });
        } catch (Throwable ignored) {
        }
        MAIN.postDelayed(() -> checkDrift(c, "controllo a 30 s dall'avvio"), 30_000);
        MAIN.postDelayed(() -> checkDrift(c, "controllo a 120 s dall'avvio"), 120_000);
    }

    private static void checkDrift(Context c, String when) {
        Boolean day = wanted(c);
        if (day == null) return;
        String drifted = null;
        int skinNow = -1, uiNow = -1;
        android.app.UiModeManager um = null;
        try {
            um = (android.app.UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);
            uiNow = um.getNightMode();
            if (uiNow != (day ? android.app.UiModeManager.MODE_NIGHT_NO : android.app.UiModeManager.MODE_NIGHT_YES)) drifted = nightName(uiNow);
        } catch (Throwable ignored) {
        }
        if (skinPresent(c)) {
            try {
                skinNow = android.provider.Settings.System.getInt(c.getContentResolver(), SKIN_KEY, -1);
                if (skinNow >= 0 && skinNow != (day ? 1 : 0) && drifted == null) drifted = skinNow == 1 ? "giorno" : "notte";
            } catch (Throwable ignored) {
            }
        }
        if (drifted == null) return;
        // 0.6.2 (SWI68 1.4.1, punto 9c): col tema automatico il cambio fatto dall'auto (non scritto dal launcher) si SEGUE,
        // non si ribalta: è un'informazione (probabilmente il sensore di luce dell'auto) valida fino al prossimo cambio vero
        // di fari o di fascia del sole. La scelta manuale invece si rimette come prima
        String mode = c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).getString("theme", "auto");
        if ("auto".equals(mode) && ("giorno".equals(drifted) || "notte".equals(drifted))) {
            boolean carDay = "giorno".equals(drifted);
            synchronized (DayNight.class) {
                brain.carSays(carDay, lastSunElevation, headlights());
                applied = carDay;
                pending = null;
                lastChange = stamp() + " (cambio fatto dall'auto, seguito)";
            }
            saveLast(c, carDay);
            sysTxt = "il sistema è passato a " + drifted + " senza il launcher (probabilmente l'auto) alle " + clock()
                    + ": seguito, non ribaltato (fino al prossimo cambio dei fari o del sole) · " + when;
            Diag.put("tema.sistema", sysTxt);
            Runnable r = onChange;
            if (r != null) MAIN.post(r);
            return;
        }
        synchronized (DayNight.class) {
            if (driftStopped) return;
            long t = SystemClock.elapsedRealtime();
            while (!driftWrites.isEmpty() && t - driftWrites.peekFirst() > DRIFT_WINDOW_MS) driftWrites.removeFirst();
            if (driftWrites.size() >= DRIFT_MAX) {
                driftStopped = true;
                Diag.put("tema.sistema", "un'altra app continua a cambiarlo (" + DRIFT_MAX + " riscritture in 10 minuti): "
                        + "smetto fino alla prossima decisione del launcher · il sistema ora è " + drifted);
                return;
            }
            driftWrites.addLast(t);
        }
        String ui = writeUiMode(c, day);
        String skin = "";
        int want = day ? 1 : 0;
        if (skinNow >= 0 && skinNow != want) {
            try {
                android.provider.Settings.System.putInt(c.getContentResolver(), SKIN_KEY, want);
                c.sendBroadcast(new android.content.Intent(SKIN_ACTION));
                skin = " · " + SKIN_KEY + " " + skinNow + " → " + android.provider.Settings.System.getInt(c.getContentResolver(), SKIN_KEY, -1);
            } catch (Throwable e) {
                skin = " · " + SKIN_KEY + " non scritto (" + e.getClass().getSimpleName() + ")";
            }
        }
        String at = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        sysTxt = "riallineato: il sistema era passato a " + drifted + " da solo · scritto " + (day ? "giorno" : "notte")
                + " alle " + at + " · " + ui + skin + " · " + when;
        Diag.put("tema.sistema", sysTxt);
    }

    /** Disinstallazione: rimette screen_skin_mode com'era prima della scelta manuale. */
    public static void restoreSkinMode(Context ctx) {
        Context c = ctx.getApplicationContext();
        SharedPreferences sp = c.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        if (!sp.contains(K_SKIN_MODE_BEFORE)) return;
        try {
            int prev = sp.getInt(K_SKIN_MODE_BEFORE, 1);
            int before = skinMode(c.getContentResolver());
            android.provider.Settings.System.putInt(c.getContentResolver(), SKIN_MODE_KEY, prev);
            sp.edit().remove(K_SKIN_MODE_BEFORE).commit();
            Diag.put("tema.sistema", "disinstallazione: " + SKIN_MODE_KEY + " " + before + " → " + prev + " (rimesso com'era)");
        } catch (Throwable e) {
            Diag.error("tema.sistema", "ripristino non riuscito: " + e);
        }
    }

    /** Tema scritto nel sistema adesso: true giorno, false notte, null non leggibile (Controllo funzioni). */
    public static Boolean systemDay(Context c) {
        try {
            int v = android.provider.Settings.System.getInt(c.getContentResolver(), SKIN_KEY, -1);
            return v == 1 ? Boolean.TRUE : v == 0 ? Boolean.FALSE : null;
        } catch (Throwable e) {
            return null;
        }
    }

    public static boolean systemApplied() {
        return appliedOk;
    }

    /** Per il Controllo funzioni: [tema voluto (true giorno), tema del sistema riletto]. */
    public static Boolean[] systemCheck(Context c) {
        return new Boolean[]{wanted(c), systemDay(c)};
    }

    public static String systemTxt() {
        return sysTxt;
    }

    // ---- uiMode bloccato (0.3.2, come SWI68 1.0.3; dalla 0.3.3 solo nel log) -------------------------------------------------

    private static final long UI_STUCK_ON_MS = 12L * 60 * 60 * 1000;
    /** Intervallo massimo contato tra due controlli (il tema si controlla ogni 10 s): il tempo a auto spenta non conta. */
    private static final long MAX_GAP_MS = 30_000;
    private static final String K_UI_LAST = "temaUiUltimo", K_UI_CHANGED_AT = "temaUiCambiatoAlle", K_UI_ON_MS = "temaUiAccesoMs",
            K_UI_STUCK = "temaUiBloccato", K_UI_STUCK_WHY = "temaUiBloccatoPerche";
    private static long onTickAt, onPending, onSavedAt;

    /** Conta il tempo di accensione da quando uiMode è cambiato l'ultima volta (giorno↔notte), anche tra un'accensione e l'altra. */
    private static void trackUiChanges(SharedPreferences sp, int uiNight) {
        long now = SystemClock.elapsedRealtime();
        if (onTickAt > 0) onPending += Math.max(0, Math.min(now - onTickAt, MAX_GAP_MS));
        onTickAt = now;
        if (uiNight < 0) return;
        int last = sp.getInt(K_UI_LAST, -1);
        SharedPreferences.Editor e = null;
        if (last != uiNight) {
            e = sp.edit().putInt(K_UI_LAST, uiNight);
            if (last >= 0) {
                // cambio reale: si azzera il conteggio e uiMode torna affidabile
                e.putLong(K_UI_CHANGED_AT, System.currentTimeMillis()).putLong(K_UI_ON_MS, 0).putBoolean(K_UI_STUCK, false).remove(K_UI_STUCK_WHY);
                onPending = 0;
                onSavedAt = now;
            }
        }
        if (onPending > 0 && (now - onSavedAt > 5 * 60_000L || e != null)) {
            if (e == null) e = sp.edit();
            e.putLong(K_UI_ON_MS, sp.getLong(K_UI_ON_MS, 0) + onPending);
            onPending = 0;
            onSavedAt = now;
        }
        if (e != null) e.apply();
    }

    private static void markStuck(SharedPreferences sp, String why) {
        sp.edit().putBoolean(K_UI_STUCK, true).putString(K_UI_STUCK_WHY, why).apply();
        Diag.put("tema.uiMode", "bloccato: " + why);
    }

    /** Altezza del sole sull'orizzonte (gradi) in quel momento (formule NOAA). */
    static double elevation(double lat, double lon, long utcMs) {
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        cal.setTimeInMillis(utcMs);
        int doy = cal.get(Calendar.DAY_OF_YEAR);
        double hour = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0 + cal.get(Calendar.SECOND) / 3600.0;
        double g = 2 * Math.PI / 365.0 * (doy - 1 + (hour - 12) / 24);
        double eqt = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g) - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
        double decl = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) - 0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g)
                - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
        double tst = hour * 60 + eqt + 4 * lon;
        double ha = Math.toRadians(tst / 4 - 180);
        double latR = Math.toRadians(lat);
        double cosZ = Math.sin(latR) * Math.sin(decl) + Math.cos(latR) * Math.cos(decl) * Math.cos(ha);
        return 90 - Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, cosZ))));
    }

    private static String raw(int v) {
        return v == Integer.MIN_VALUE ? "?" : String.valueOf(v);
    }

    private static String hm(int min) {
        return String.format(Locale.US, "%02d:%02d", min / 60, min % 60);
    }

    private static int minutesNow() {
        Calendar cal = Calendar.getInstance();
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
    }

    /** Segnali giorno/notte leggibili, per tema.candidati. */
    public static String candidates(Context c) {
        StringBuilder sb = new StringBuilder();
        int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        sb.append("uiMode ").append(night == Configuration.UI_MODE_NIGHT_YES ? "notte" : night == Configuration.UI_MODE_NIGHT_NO ? "giorno" : "?");
        try {
            android.app.UiModeManager um = (android.app.UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);
            sb.append(" · UiModeManager ").append(um.getNightMode());
        } catch (Throwable ignored) {
        }
        sb.append(" · quadro giorno/notte ").append(raw(ipkDayNight)).append(" (luminosità quadro ").append(raw(ipkDim)).append(')');
        sb.append(" · fari ").append(raw(dipped)).append('/').append(raw(side)).append('/').append(raw(switchPos));
        for (String k : new String[]{"screen_skin_mode", "screen_brightness_mode", "screen_brightness", "SKIN_THEME_CONFIG"}) {
            try {
                sb.append(" · ").append(k).append(' ').append(android.provider.Settings.System.getInt(c.getContentResolver(), k, Integer.MIN_VALUE));
            } catch (Throwable ignored) {
            }
        }
        return sb.toString().replace(String.valueOf(Integer.MIN_VALUE), "?");
    }

    // ---- alba e tramonto senza rete ---------------------------------------------------------------

    private static final class Sun {
        boolean valid;
        int rise, set;      // minuti locali
        double lat = 42.5, lon = 12.5;
        String where = "";
    }

    private static Sun cachedSun;
    private static long sunAt;

    private static Sun sun(Context c) {
        long now = SystemClock.uptimeMillis();
        if (cachedSun != null && now - sunAt < 10 * 60_000L) return cachedSun;
        sunAt = now;
        Sun s = new Sun();
        double[] pos = position(c, s);
        s.lat = pos[0];
        s.lon = pos[1];
        Calendar cal = Calendar.getInstance();
        int doy = cal.get(Calendar.DAY_OF_YEAR);
        double offsetH = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3_600_000.0;
        double[] rs = riseSet(pos[0], pos[1], doy, offsetH);
        if (rs != null) {
            s.valid = true;
            s.rise = (int) Math.round(rs[0] * 60);
            s.set = (int) Math.round(rs[1] * 60);
        }
        cachedSun = s;
        return s;
    }

    /**
     * Ore locali di alba e tramonto (algoritmo NOAA semplificato, zenit 90,833°); null per notte o giorno polare.
     */
    static double[] riseSet(double lat, double lon, int dayOfYear, double tzOffsetHours) {
        double g = 2 * Math.PI / 365.0 * (dayOfYear - 1);
        double eqt = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g) - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
        double decl = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) - 0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g)
                - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
        double latR = Math.toRadians(lat);
        double cosH = (Math.cos(Math.toRadians(90.833)) / (Math.cos(latR) * Math.cos(decl))) - Math.tan(latR) * Math.tan(decl);
        if (cosH > 1 || cosH < -1) return null;
        double ha = Math.toDegrees(Math.acos(cosH));
        double riseUtcMin = 720 - 4 * (lon + ha) - eqt;
        double setUtcMin = 720 - 4 * (lon - ha) - eqt;
        return new double[]{(riseUtcMin / 60.0 + tzOffsetHours + 24) % 24, (setUtcMin / 60.0 + tzOffsetHours + 24) % 24};
    }

    /**
     * 0.5.1 (SWI68 1.3.1, meteo): posizione che il launcher tiene per il tema dal sole (già arrotondata a 0,1°),
     * {lat, lon}, null se non c'è (il fuso orario non conta: non è una posizione vera). Solo per Open-Meteo.
     */
    public static double[] savedPosition(Context c) {
        try {
            SharedPreferences p = c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
            if (!p.contains("dnLat")) return null;
            return new double[]{p.getFloat("dnLat", 0), p.getFloat("dnLon", 0)};
        } catch (Throwable e) {
            return null;
        }
    }

    /** Posizione: ultima nota del sistema (arrotondata), poi quella salvata, poi il fuso orario, poi il centro Italia. */
    private static double[] position(Context c, Sun s) {
        SharedPreferences sp = c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        try {
            // 0.5.0 (come la SWI68): anche la posizione precisa, perché sull'auto la posizione arriva dal GPS (serve anche al meteo)
            for (String perm : new String[]{"android.permission.ACCESS_COARSE_LOCATION", "android.permission.ACCESS_FINE_LOCATION"}) {
                if (c.checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED) continue;
                try {
                    android.content.pm.PackageManager pm = c.getPackageManager();
                    pm.getClass().getMethod("grantRuntimePermission", String.class, String.class, android.os.UserHandle.class)
                            .invoke(pm, c.getPackageName(), perm, android.os.Process.myUserHandle());
                } catch (Throwable ignored) {
                }
            }
            android.location.LocationManager lm = (android.location.LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
            android.location.Location best = null;
            for (String p : lm.getProviders(true)) {
                try {   // 0.5.0: un fornitore che rifiuta non ferma gli altri
                    android.location.Location l = lm.getLastKnownLocation(p);
                    if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                } catch (Throwable ignored) {
                }
            }
            if (best != null) {
                // un decimale (circa 10 km) basta per l'alba e il tramonto
                double lat = Math.round(best.getLatitude() * 10) / 10.0, lon = Math.round(best.getLongitude() * 10) / 10.0;
                sp.edit().putFloat("dnLat", (float) lat).putFloat("dnLon", (float) lon).apply();
                s.where = "posizione dell'auto";
                return new double[]{lat, lon};
            }
        } catch (Throwable ignored) {
        }
        if (sp.contains("dnLat")) {
            s.where = "ultima posizione salvata";
            return new double[]{sp.getFloat("dnLat", 42.5f), sp.getFloat("dnLon", 12.5f)};
        }
        double[] tz = byTimeZone(TimeZone.getDefault().getID());
        if (tz != null) {
            s.where = "fuso orario " + TimeZone.getDefault().getID();
            return tz;
        }
        s.where = "centro Italia (riserva)";
        return new double[]{42.5, 12.5};
    }

    /** Capitali dei fusi orari più comuni tra gli utenti (riserva senza posizione). */
    private static double[] byTimeZone(String id) {
        switch (id) {
            case "Europe/Rome": case "Europe/San_Marino": case "Europe/Vatican": return new double[]{42.5, 12.5};
            case "Europe/London": case "Europe/Dublin": return new double[]{52.5, -1.5};
            case "Europe/Madrid": return new double[]{40.4, -3.7};
            case "Europe/Lisbon": return new double[]{39.5, -8.0};
            case "Europe/Paris": return new double[]{46.6, 2.4};
            case "Europe/Berlin": return new double[]{51.2, 10.4};
            case "Europe/Vienna": return new double[]{47.6, 14.1};
            case "Europe/Zurich": return new double[]{46.8, 8.2};
            case "Europe/Brussels": return new double[]{50.6, 4.6};
            case "Europe/Amsterdam": return new double[]{52.2, 5.3};
            case "Europe/Warsaw": return new double[]{52.1, 19.4};
            case "Europe/Prague": return new double[]{49.8, 15.5};
            case "Europe/Budapest": return new double[]{47.2, 19.5};
            case "Europe/Ljubljana": case "Europe/Zagreb": return new double[]{45.8, 15.5};
            case "Europe/Istanbul": return new double[]{39.0, 35.0};
            case "Europe/Athens": return new double[]{38.5, 23.5};
            case "Europe/Stockholm": return new double[]{60.1, 15.6};
            case "Europe/Oslo": return new double[]{60.5, 9.0};
            case "Europe/Copenhagen": return new double[]{56.0, 10.0};
            case "Europe/Helsinki": return new double[]{61.9, 25.7};
            default: return null;
        }
    }
}
