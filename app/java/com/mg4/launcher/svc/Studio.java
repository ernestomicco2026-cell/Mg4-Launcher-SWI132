package com.mg4.launcher.svc;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityWindowInfo;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 0.5.8 (come la SWI68 1.3.7, adattato alla SystemUI «famiglia B» SWI69/SWI132 e al firmware R43): moduli di STUDIO,
 * solo letture (regola di Ernesto: prima si studia, poi si sviluppa). Nessun comando all'auto, nessun comando alla
 * SystemUI, nessuna transact verso la SystemUI, nessun broadcast mandato, nessuna finestra, nessuna voce nelle
 * impostazioni. Stessi nomi delle righe della SWI68.
 * <ul>
 *   <li><b>studio.finestrini</b> (8A): sulla R43 non ci sono letture dei finestrini nei servizi carapi (GetterTable,
 *   404 letture, nessuna «window»). Ci sono le proprietà del CarService (YFVehicleProperty nella SystemUI R43):
 *   WINDOW_POS 322964416 per area (VehicleAreaWindow 16 guidatore, 64 passeggero, 256 posteriore sx, 1024 posteriore
 *   dx), VEHICLE_DRIVERWINDOW/PSGWINDOW/RLWINDOW/RRWINDOW 291518465–468 (richieste 0 nessuna, 1 su, 2 giù, 3 su auto,
 *   4 giù auto: si LEGGONO soltanto) e CAL_DRIVER_WINDOW_OPERATING 561005064. Una volta per accensione ad auto ferma
 *   in P e all'uscita da READY con la leva in P a 5, 20, 40, 60 s. Solo le proprietà che l'auto elenca.</li>
 *   <li><b>studio.climaAvvio</b> (8B): sulla famiglia B non c'è StartActivityService né IPageService (RESOCONTO-SYSTEMUI
 *   3.2): si controlla la presenza e, nei primi 60 s dopo l'accensione, se compare il dialogo grande del clima
 *   («HvacLargeDialogImplEH32», titolo della finestra = nome della classe) e perché.</li>
 *   <li><b>studio.systemui</b> (9): identità della SystemUI; comando al volante SWC_FUNCTION_CHANGE_SWA 0x21407b14
 *   (2 = clima) letto ogni 1 s; tasti del volante; dialoghi del clima (grande e piccolo «HvacDialogImpl») a 200, 500,
 *   1000, 2000 ms dopo ogni evento e quanto restano aperti; pannello rapido «QSPanel» aperto/chiuso con gli eventi di
 *   poco prima (app davanti, sorgente audio, broadcast com.system.menu.visibility ascoltato, tasti); launcher originale
 *   vivo; ricarica wireless (ICarConfigService.getWirelessChargingConfig 57 una volta all'avvio, stato dalla proprietà
 *   0x2140f445 PHONE_WIRELESS_CHAEGER_WORKING_STATE ogni 10 s, stessa via delle letture dell'auto già in uso).</li>
 * </ul>
 * Le finestre si leggono dall'elenco del servizio di accessibilità (lettura locale, più leggera di dumpsys window);
 * dumpsys solo per la barra di stato, una volta, al massimo 300 ms. Righe con l'ora al millisecondo; studio.systemui al
 * massimo 200 righe al giorno; tutto si spegne 14 giorni dopo il primo avvio della 0.5.8; niente letture in
 * retromarcia o con una telecamera davanti; ogni lettura che fallisce o supera 300 ms scrive una riga e si salta.
 */
public final class Studio {
    static final long DAYS_14 = 14L * 24 * 3600_000L;
    static final int SYSUI_MAX_PER_DAY = 200;
    static final long SLOW_MS = 300;
    private static final String SYSUI = "com.android.systemui";
    private static final String START_SERVICE = "com.android.systemui.StartActivityService";
    private static final String START_ACTION = "com.android.systemui.saicmotor.action.StartActivity";
    private static final String MENU_ACTION = "com.system.menu.visibility";
    /** Titoli delle finestre della SystemUI famiglia B (setTitle(getClass().getSimpleName()) / "QSPanel"), minuscoli. */
    static final String HVAC_LARGE = "hvaclargedialogimpleh32", HVAC_SMALL = "hvacdialogimpl", QS = "qspanel";
    private static final String ORIG_LAUNCHER = "com.saicmotor.launcher";
    private static final String HVAC_APP = "com.saicmotor.hvac";
    // proprietà del CarService (YFVehicleProperty, SystemUI R43)
    static final int SWC_FUNCTION = 0x21407b14, WIRELESS_STATE = 0x2140f445, WINDOW_POS = 322964416, DRIVER_WIN_OPERATING = 561005064;
    static final int[] WIN_REQ = {291518465, 291518466, 291518467, 291518468};
    static final int[] WIN_AREAS = {16, 64, 256, 1024};
    static final String[] WIN_NAMES = {"guidatore", "passeggero", "posteriore sx", "posteriore dx"};
    // servizi carapi (hub, BIND_CODE_CAR_*): config 2, ev 4
    private static final String CONFIG = "com.saicmotor.carapi.config.ICarConfigService";
    static final int BIND_CONFIG = 2, CFG_WIRELESS = 57;
    static final String[] WIRELESS_TEXT = {"0 riservato", "1 in attesa", "2 in carica", "3 sovratensione", "4 sottotensione",
            "5 oggetto estraneo", "6 sovratemperatura", "7 altro guasto", "8 bloccata dalla chiave (PEPS)"};
    static final String[] SWC_TEXT = {"0 radio/media", "1 quadro", "2 clima", "3 riservato"};

    private static volatile Context app;
    private static volatile java.lang.ref.WeakReference<AccessibilityService> svcRef;
    private static volatile Handler h;
    private static volatile boolean off;
    private static volatile String offWhy = "";
    private static volatile String sysuiVer = "", family = "", wirelessCfg = "";
    /** Per le prove: ora finta (null = vera). */
    static volatile java.util.function.LongSupplier testNow;

    // eventi recenti (per "cosa è successo poco prima")
    private static volatile String lastFg = "", lastFgCls = "";
    private static volatile long lastFgAt, lastProjAt, lastReverseAt, lastKeyAt, lastSysClickAt, lastMenuAt, lastAudioAt, lastSwcAt;
    private static volatile String lastProj = "", lastKey = "", lastMenu = "", lastAudio = "", lastSwc = "";

    private Studio() {}

    static long now() {
        java.util.function.LongSupplier t = testNow;
        return t != null ? t.getAsLong() : System.currentTimeMillis();
    }

    static String ms(long t) {
        return new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(new Date(t));
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("mg4studio", Context.MODE_PRIVATE);
    }

    /** true se gli studi sono ancora attivi (14 giorni dal primo avvio della 0.5.8). */
    static boolean active(Context c) {
        if (off) return false;
        if (c == null) return false;
        try {
            SharedPreferences p = sp(c);
            long first = p.getLong("primoAvvio058", 0);
            if (first == 0) {
                first = now();
                p.edit().putLong("primoAvvio058", first).apply();
            }
            if (now() - first > DAYS_14) {
                off = true;
                offWhy = "spento da solo: 14 giorni dal primo avvio della 0.5.8 (" + new SimpleDateFormat("dd/MM", Locale.ROOT).format(new Date(first)) + ")";
                Diag.put("studio.systemui", offWhy);
                return false;
            }
            return true;
        } catch (Throwable e) {
            off = true;
            offWhy = "preferenze non leggibili (" + e.getClass().getSimpleName() + ")";
            return false;
        }
    }

    /** Righe studio.systemui di oggi (al massimo 200). */
    static boolean sysuiLine(String text) {
        Context c = app;
        if (c == null) return false;
        try {
            SharedPreferences p = sp(c);
            String day = new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date(now()));
            int n = day.equals(p.getString("giorno", "")) ? p.getInt("righe", 0) : 0;
            if (n >= SYSUI_MAX_PER_DAY) return false;
            n++;
            p.edit().putString("giorno", day).putInt("righe", n).apply();
            Diag.put("studio.systemui", ms(now()) + " " + text + (n == SYSUI_MAX_PER_DAY ? " · (200 righe oggi: basta fino a domani)" : ""));
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    static int linesToday() {
        Context c = app;
        if (c == null) return 0;
        SharedPreferences p = sp(c);
        String day = new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date(now()));
        return day.equals(p.getString("giorno", "")) ? p.getInt("righe", 0) : 0;
    }

    // ---- avvio ---------------------------------------------------------------------------------------------------

    /** Dal servizio di accessibilità, una volta per processo dopo lo sblocco. */
    public static synchronized void start(AccessibilityService svc) {
        svcRef = new java.lang.ref.WeakReference<>(svc);
        if (h != null) return;
        app = svc.getApplicationContext();
        if (!active(app)) return;
        HandlerThread t = new HandlerThread("mg4-studio");
        t.start();
        h = new Handler(t.getLooper());
        h.postDelayed(Studio::startupInfo, 15_000);   // dopo l'avvio, a sistema calmo
        h.postDelayed(WIRELESS_POLL, 20_000);
        h.postDelayed(SWC_POLL, 16_000);
        try {   // broadcast del pannello rapido: si ASCOLTA soltanto (chi lo manda e quando), non si manda mai
            app.registerReceiver(MENU, new IntentFilter(MENU_ACTION), null, h);
        } catch (Throwable e) {
            Diag.putQuiet("studio.systemui.errore", "ascolto di " + MENU_ACTION + " non riuscito (" + e.getClass().getSimpleName() + ")");
        }
    }

    private static final BroadcastReceiver MENU = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            int v = i.getIntExtra("visibility", -1);
            lastMenu = "menu.visibility " + v + (v == 1 ? " (alterna)" : v == 2 ? " (apri)" : v == 3 ? " (chiudi)" : "");
            lastMenuAt = now();
        }
    };

    /** true se la SystemUI ha StartActivityService (famiglia A); sulla SWI132 ci si aspetta di no. */
    static boolean familyA(Context c) {
        try {
            c.getPackageManager().getServiceInfo(new ComponentName(SYSUI, START_SERVICE), 0);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * Punto 9: una volta all'avvio, solo ad auto ferma in P (dumpsys e lettura della configurazione sono chiamate nuove:
     * in marcia, o con l'auto non ancora letta, si riprova ogni 60 s).
     */
    static void startupInfo() {
        Context c = app;
        if (c == null || !active(c)) return;
        if (SafetyPause.parked() != 1 || blocked(c)) {
            Handler hh = h;
            if (hh != null) hh.postDelayed(Studio::startupInfo, 60_000);
            return;
        }
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(SYSUI, 0);
            boolean upd = (pi.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
            sysuiVer = pi.versionName == null ? "?" : pi.versionName;
            sysuiLine("avvio · SystemUI " + sysuiVer + " (" + pi.getLongVersionCode() + ") · " + pi.applicationInfo.sourceDir
                    + " · aggiornata in /data " + (upd ? "SÌ" : "no") + " · ultimo aggiornamento "
                    + new SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(new Date(pi.lastUpdateTime)));
        } catch (Throwable e) {
            sysuiLine("avvio · SystemUI non letta (" + e.getClass().getSimpleName() + ")");
        }
        StringBuilder comp = new StringBuilder();
        for (String a : new String[]{START_ACTION, "com.android.systemui.service.MESSENGER", "com.android.systemui.service.SYNC_MESSENGER"}) {
            boolean there = false;
            try {
                there = c.getPackageManager().resolveService(new Intent(a).setPackage(SYSUI), 0) != null;
            } catch (Throwable ignored) {
            }
            comp.append(comp.length() == 0 ? "" : " · ").append(a.substring(a.lastIndexOf('.') + 1)).append(there ? " sì" : " no");
        }
        boolean a = familyA(c);
        family = a ? "A (StartActivityService presente: inatteso sulla SWI132)" : "B (dialogo clima HvacLargeDialogImplEH32, pannello QSPanel)";
        sysuiLine("componenti · " + comp + " · famiglia " + family);
        if (a) readDescriptor(c);
        else sysuiLine("interfaccia del pannello clima · StartActivityService assente (famiglia B): IPageService no, IStartActivityService no");
        statusBarDump();
        originalLauncher(c);
        wirelessConfig();
    }

    /** Solo se c'è StartActivityService (non atteso sulla SWI132): getInterfaceDescriptor() e pingBinder(), poi scollega. */
    static void readDescriptor(Context c) {
        final long t0 = SystemClock.uptimeMillis();
        ServiceConnection conn = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder b) {
                Handler hh = h;
                if (hh == null) return;
                ServiceConnection self = this;
                hh.post(() -> {
                    String d;
                    boolean ping;
                    try {
                        d = b.getInterfaceDescriptor();
                        ping = b.pingBinder();
                    } catch (Throwable e) {
                        d = "errore " + e.getClass().getSimpleName();
                        ping = false;
                    }
                    sysuiLine("interfaccia del pannello clima · " + d + " · pingBinder " + (ping ? "sì" : "no") + " · collegamento "
                            + (SystemClock.uptimeMillis() - t0) + " ms · scollegato");
                    try {
                        c.unbindService(self);
                    } catch (Throwable ignored) {
                    }
                });
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
            }
        };
        try {
            boolean ok = c.bindService(new Intent(START_ACTION).setComponent(new ComponentName(SYSUI, START_SERVICE)), conn, Context.BIND_AUTO_CREATE);
            if (!ok) sysuiLine("interfaccia del pannello clima · collegamento non riuscito");
        } catch (Throwable e) {
            sysuiLine("interfaccia del pannello clima · collegamento rifiutato (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** dumpsys statusbar (permesso DUMP), una volta, al massimo 300 ms; si tiene solo un riassunto. */
    static void statusBarDump() {
        String out = dump("statusbar", SLOW_MS);
        if (out == null) {
            sysuiLine("barra di stato · dumpsys non riuscito o oltre 300 ms: saltato");
            return;
        }
        String disabled = "";
        for (String l : out.split("\n")) {
            String t = l.trim();
            if (t.startsWith("mDisabled1=") || t.startsWith("mDisabled2=")) disabled += (disabled.isEmpty() ? "" : " ") + t;
        }
        boolean bar = out.contains("mBar=") && !out.contains("mBar=null");
        sysuiLine("barra di stato · dumpsys " + out.length() + " caratteri · " + (disabled.isEmpty() ? "disable —" : disabled)
                + " · barra registrata: " + (bar ? "sì" : out.contains("mBar") ? "no (mBar=null)" : "non scritto nel dump di Android 9"));
    }

    /** Launcher originale (com.saicmotor.launcher) ancora vivo con MG4 Launcher come home? Una volta all'avvio. */
    static void originalLauncher(Context c) {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            List<android.app.ActivityManager.RunningAppProcessInfo> ps = am == null ? null : am.getRunningAppProcesses();
            boolean alive = false, hvac = false;
            if (ps != null) for (android.app.ActivityManager.RunningAppProcessInfo p : ps) {
                if (ORIG_LAUNCHER.equals(p.processName)) alive = true;
                if (p.processName != null && p.processName.startsWith(HVAC_APP)) hvac = true;
            }
            sysuiLine("launcher originale " + ORIG_LAUNCHER + " vivo: " + (alive ? "SÌ" : "no") + " · clima originale vivo: " + (hvac ? "sì" : "no")
                    + " · processi letti " + (ps == null ? 0 : ps.size()));
        } catch (Throwable e) {
            sysuiLine("launcher originale · processi non letti (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** Dump di un servizio di sistema in un tubo, con tempo massimo; null se fallisce o è lento. */
    static String dump(String service, long maxMs) {
        try {
            Class<?> sm = Class.forName("android.os.ServiceManager");
            IBinder b = (IBinder) sm.getMethod("getService", String.class).invoke(null, service);
            if (b == null) return null;
            android.os.ParcelFileDescriptor[] p = android.os.ParcelFileDescriptor.createPipe();
            Thread w = new Thread(() -> {
                try {
                    b.dump(p[1].getFileDescriptor(), new String[0]);
                } catch (Throwable ignored) {
                } finally {
                    try {
                        p[1].close();
                    } catch (Throwable ignored) {
                    }
                }
            }, "mg4-studio-dump");
            w.start();
            long until = SystemClock.uptimeMillis() + maxMs;
            StringBuilder sb = new StringBuilder();
            try (java.io.FileInputStream in = new java.io.FileInputStream(p[0].getFileDescriptor())) {
                byte[] buf = new byte[4096];
                while (SystemClock.uptimeMillis() < until) {
                    if (in.available() <= 0) {
                        if (!w.isAlive() && in.available() <= 0) break;
                        Thread.sleep(10);
                        continue;
                    }
                    int n = in.read(buf);
                    if (n <= 0) break;
                    if (sb.length() < 32_000) sb.append(new String(buf, 0, n, "UTF-8"));
                }
            } finally {
                p[0].close();
            }
            if (w.isAlive()) return null;   // oltre il tempo massimo: si salta
            return sb.toString();
        } catch (Throwable e) {
            return null;
        }
    }

    // ---- eventi --------------------------------------------------------------------------------------------------

    /** App davanti sullo schermo centrale (pacchetto e classe dell'attività, mai il contenuto). */
    public static void onForeground(String pkg, CharSequence cls) {
        if (pkg == null) return;
        lastFg = pkg;
        lastFgCls = cls == null ? "" : cls.toString();
        lastFgAt = now();
    }

    /** CarPlay / Android Auto collegato o scollegato. */
    public static void projection(String what) {
        lastProj = what;
        lastProjAt = now();
    }

    /** Tasto al volante o fisico (codice grezzo e via, dai tasti del launcher). */
    public static void key(String via, int raw) {
        lastKey = raw + " (" + via + ")";
        lastKeyAt = now();
        Context c = app;
        Handler hh = h;
        // con il comando al volante su «clima» (0x21407b14 = 2) il tasto personalizzabile apre il clima: riga sempre;
        // gli altri tasti scrivono la riga solo se un dialogo del clima si vede (le 200 righe al giorno restano per i casi utili)
        boolean clima = lastSwcVal == 2;
        String what = "tasto " + lastKey + (clima ? " con il comando al volante su clima" : "");
        if (c != null && hh != null && !off) hh.post(() -> afterEvent(what, !clima));
    }

    /** Tocco su un pulsante della SystemUI. */
    public static void sysUiClick() {
        lastSysClickAt = now();
        Handler hh = h;
        if (hh != null && !off) hh.post(() -> afterEvent("tocco sulla SystemUI", true));
    }

    /** Cambio della sorgente audio (dal giro della media). */
    public static void audio(String what) {
        lastAudio = what;
        lastAudioAt = now();
    }

    private static volatile String camPkg;
    private static volatile boolean camIs;

    /**
     * Retromarcia o una telecamera davanti. Il controllo della telecamera chiede al PackageManager: si fa una volta per
     * app davanti, non a ogni evento delle finestre (sulla SWI132 sono tre finestre da seguire).
     */
    static boolean blocked(Context c) {
        if (SafetyPause.reverse()) return true;
        String fg = lastFg;
        if (c == null || fg == null || fg.isEmpty()) return false;
        if (!fg.equals(camPkg)) {
            camIs = OrigCamera.isAnyCamera(c, fg);
            camPkg = fg;
        }
        return camIs;
    }

    // ---- comando al volante (SWC_FUNCTION_CHANGE_SWA) ---------------------------------------------------------------

    private static int lastSwcVal = Integer.MIN_VALUE;
    private static final Runnable SWC_POLL = new Runnable() {
        @Override
        public void run() {
            Context c = app;
            Handler hh = h;
            if (c == null || hh == null || !active(c)) return;
            if (!blocked(c)) {
                CarProps p = props();
                if (p != null && p.ready()) {
                    long t0 = SystemClock.uptimeMillis();
                    int v = p.getIntQuiet(SWC_FUNCTION);
                    long d = SystemClock.uptimeMillis() - t0;
                    if (v != Integer.MIN_VALUE && v != lastSwcVal) {
                        int before = lastSwcVal;
                        lastSwcVal = v;
                        if (before != Integer.MIN_VALUE) {
                            lastSwc = "comando al volante " + swcText(before) + " → " + swcText(v);
                            lastSwcAt = now();
                            afterEvent(lastSwc + " (0x21407b14, lettura ogni 1 s" + (d > SLOW_MS ? ", lenta " + d + " ms" : "") + ")", false);
                        } else {
                            sysuiLine("comando al volante · 0x21407b14 = " + swcText(v) + " · prima lettura");
                        }
                    }
                }
            }
            hh.postDelayed(this, 1000);
        }
    };

    static String swcText(int v) {
        return v >= 0 && v < SWC_TEXT.length ? SWC_TEXT[v] : String.valueOf(v);
    }

    // ---- dialoghi del clima e pannello rapido ------------------------------------------------------------------------

    private static long lastAfterAt;
    private static volatile long ignitionAt, largeOpenAt, smallOpenAt, qsOpenAt;
    private static volatile boolean climaReported, largeShown, smallShown, qsShown;

    /**
     * Dopo un evento (comando al volante, tasto, tocco sulla SystemUI): finestre del clima a 200, 500, 1000, 2000 ms.
     * Al massimo una serie ogni 2 s (gli eventi ravvicinati si uniscono); niente in retromarcia o con una telecamera.
     * Con {@code onlyIfSeen} la riga si scrive solo se a uno dei quattro momenti un dialogo del clima c'è.
     */
    static void afterEvent(String what, boolean onlyIfSeen) {
        Context c = app;
        Handler hh = h;
        if (c == null || hh == null || !active(c)) return;
        long t = now();
        if (blocked(c)) return;
        if (within(t - lastAfterAt, 2000)) return;
        lastAfterAt = t;
        String fg = lastFg + (lastFgCls.isEmpty() ? "" : "/" + shortCls(lastFgCls));
        int[] at = {200, 500, 1000, 2000};
        StringBuilder sb = new StringBuilder();
        boolean[] seen = {false};
        for (int i = 0; i < at.length; i++) {
            final int k = i;
            hh.postDelayed(() -> {
                String[] w = windows(HVAC_LARGE, HVAC_SMALL);
                if (!w[0].equals("no") || !w[1].equals("no")) seen[0] = true;
                sb.append(sb.length() == 0 ? "" : " · ").append(at[k]).append(" ms grande ").append(w[0]).append(", piccolo ").append(w[1]);
                if (k == at.length - 1 && (seen[0] || !onlyIfSeen)) sysuiLine(what + " alle " + ms(t) + " · davanti " + fg + " · " + sb);
            }, at[i]);
        }
    }

    static String shortCls(String cls) {
        int i = cls.lastIndexOf('.');
        return i >= 0 ? cls.substring(i + 1) : cls;
    }

    /** Finestra della SystemUI con quel titolo: "visibile L×A a y N", "presente, altezza 0" o "no" (solo lettura). */
    static String windowState(String title) {
        return windows(title)[0];
    }

    /**
     * Stato delle finestre con questi titoli, con UNA sola lettura dell'elenco delle finestre (accessibilità, locale).
     * Oltre 300 ms: "lenta (N ms)" per tutte (lettura saltata).
     */
    static String[] windows(String... titles) {
        String[] r = new String[titles.length];
        AccessibilityService s = svcRef == null ? null : svcRef.get();
        if (s == null) {
            java.util.Arrays.fill(r, "non leggibile");
            return r;
        }
        java.util.Arrays.fill(r, "no");
        long t0 = SystemClock.uptimeMillis();
        try {
            List<AccessibilityWindowInfo> ws = s.getWindows();
            if (ws != null) for (AccessibilityWindowInfo w : ws) {
                CharSequence tt = w == null ? null : w.getTitle();
                if (tt == null) continue;
                String low = tt.toString().toLowerCase(Locale.ROOT);
                for (int i = 0; i < titles.length; i++) {
                    if (!low.equals(titles[i]) || r[i].startsWith("visibile")) continue;
                    android.graphics.Rect b = new android.graphics.Rect();
                    w.getBoundsInScreen(b);
                    r[i] = b.height() > 0 ? "visibile " + b.width() + "×" + b.height() + " a y " + b.top : "presente, altezza 0";
                }
            }
            long d = SystemClock.uptimeMillis() - t0;
            if (d > SLOW_MS) java.util.Arrays.fill(r, "lenta (" + d + " ms)");
        } catch (Throwable e) {
            java.util.Arrays.fill(r, "errore " + e.getClass().getSimpleName());
        }
        return r;
    }

    /**
     * Dal servizio di accessibilità: finestre cambiate. Dialoghi del clima e pannello rapido aperti/chiusi. Gli eventi
     * ravvicinati (le animazioni ne mandano molti) si uniscono: una lettura 150 ms dopo l'ultimo.
     */
    public static void onWindows() {
        Handler hh = h;
        if (app == null || hh == null || off) return;
        hh.removeCallbacks(WINDOWS);
        hh.postDelayed(WINDOWS, 150);
    }

    private static final Runnable WINDOWS = () -> {
        Context c = app;
        if (c == null || !active(c) || blocked(c)) return;
        {
            long t = now();
            String[] w = windows(QS, HVAC_LARGE, HVAC_SMALL);
            if (w[0].startsWith("lenta") || w[0].startsWith("errore") || w[0].startsWith("non")) {
                if (!w[0].startsWith("non")) sysuiLine("finestre · lettura saltata: " + w[0]);
                return;
            }
            boolean qs = w[0].startsWith("visibile");
            if (qs != qsShown) {
                qsShown = qs;
                if (qs) qsOpenAt = t;
                sysuiLine("pannello rapido «QSPanel» " + (qs ? "aperto" : "chiuso dopo " + dur(t - qsOpenAt)) + " · prima: " + recent());
            }
            boolean lg = w[1].startsWith("visibile");
            if (lg != largeShown) {
                largeShown = lg;
                if (lg) {
                    largeOpenAt = t;
                    climaShown(c, "dialogo grande «HvacLargeDialogImplEH32»");
                } else {
                    sysuiLine("dialogo grande del clima chiuso dopo " + dur(t - largeOpenAt) + " · prima: " + recent());
                }
            }
            boolean sm = w[2].startsWith("visibile");
            if (sm != smallShown) {
                smallShown = sm;
                if (sm) smallOpenAt = t;
                sysuiLine("dialogo piccolo del clima «HvacDialogImpl» " + (sm ? "aperto" : "chiuso dopo " + dur(t - smallOpenAt)) + " · prima: " + recent());
            }
        }
    };

    static String dur(long d) {
        return d < 0 ? "?" : d < 10_000 ? d + " ms" : (d / 1000) + " s";
    }

    /** Intervallo tra 0 e max (un orologio che torna indietro non deve far sembrare recente un evento vecchio). */
    static boolean within(long d, long max) {
        return d >= 0 && d < max;
    }

    /** Eventi negli ultimi 3 s prima di adesso. */
    static String recent() {
        long t = now();
        StringBuilder sb = new StringBuilder();
        if (within(t - lastSwcAt, 3000)) sb.append(lastSwc).append(" ").append(t - lastSwcAt).append(" ms prima; ");
        if (within(t - lastMenuAt, 3000)) sb.append("broadcast ").append(lastMenu).append(" ").append(t - lastMenuAt).append(" ms prima; ");
        if (within(t - lastAudioAt, 3000)) sb.append("sorgente audio ").append(lastAudio).append(" ").append(t - lastAudioAt).append(" ms prima; ");
        if (within(t - lastProjAt, 3000)) sb.append(lastProj).append(" ").append(t - lastProjAt).append(" ms prima; ");
        if (within(t - lastReverseAt, 3000)) sb.append("retromarcia ").append(t - lastReverseAt).append(" ms prima; ");
        if (within(t - lastSysClickAt, 3000)) sb.append("tocco sulla SystemUI ").append(t - lastSysClickAt).append(" ms prima; ");
        if (within(t - lastKeyAt, 3000)) sb.append("tasto ").append(lastKey).append(" ").append(t - lastKeyAt).append(" ms prima; ");
        if (within(t - lastFgAt, 3000)) sb.append("app davanti cambiata in ").append(lastFg).append(" ").append(t - lastFgAt).append(" ms prima; ");
        String fg = lastFg + (lastFgCls.isEmpty() ? "" : "/" + shortCls(lastFgCls));
        return sb.length() == 0 ? "niente negli ultimi 3 s · davanti " + fg : sb.toString().trim() + " davanti " + fg;
    }

    /** 8B: un dialogo del clima compare. Nei primi 60 s dopo l'accensione una riga studio.climaAvvio. */
    static void climaShown(Context c, String which) {
        long t = now();
        String why = within(t - lastSwcAt, 2500) && lastSwc.endsWith("2 clima") ? "dal comando al volante passato a clima"
                : within(t - lastSysClickAt, 1500) ? "dopo un tocco sulla SystemUI"
                : within(t - lastKeyAt, 1500) ? "dopo il tasto " + lastKey : "da sola (nessun tasto, comando al volante fermo)";
        sysuiLine(which + " aperto alle " + ms(t) + " · " + why + " · prima: " + recent());
        long since = ignitionAt == 0 ? -1 : (t - ignitionAt) / 1000;
        if (!climaReported && ignitionAt > 0 && since >= 0 && since <= 60) {
            climaReported = true;
            Diag.put("studio.climaAvvio", ms(t) + " · schermata clima comparsa sì, dopo " + since + " s dall'accensione · " + why
                    + " · servizi: StartActivityService " + (familyA(c) ? "sì" : "no") + " · IPageService no · davanti " + lastFg);
        }
    }

    // ---- auto: accensione, READY, leva (8A e 8B) ----------------------------------------------------------------------

    private static int lastIgn = Integer.MIN_VALUE, lastReady = Integer.MIN_VALUE, lastGear = Integer.MIN_VALUE;
    private static boolean windowsReadThisIgnition;

    /**
     * Da SafetyPause a ogni lettura dell'auto (marcia 1 P, 2 R, 3 N, 4 D). SWI132: accensione = IGNITION_STATE di
     * Android (4 accesa, 5 avviamento; 1–3 spenta o accessori).
     */
    static void vehicle(int gear, float speed, int ready, int ignition) {
        int ig0 = lastIgn, rd0 = lastReady;
        lastIgn = ignition;
        lastReady = ready;
        lastGear = gear;
        if (gear == 2) lastReverseAt = now();
        Context c = app;
        Handler hh = h;
        if (c == null || hh == null || off) return;
        boolean on = ignition >= 4 || ready == 1;
        boolean was = ig0 >= 4 || rd0 == 1;
        if (on && !was) {
            ignitionAt = now();
            climaReported = false;
            windowsReadThisIgnition = false;
            hh.removeCallbacks(CLIMA_TIMEOUT);
            hh.postDelayed(CLIMA_TIMEOUT, 61_000);
        }
        boolean parked = gear == 1 && !Float.isNaN(speed) && Math.abs(speed) < 1f;
        if (on && parked && !windowsReadThisIgnition) {
            windowsReadThisIgnition = true;
            hh.postDelayed(() -> readWindows("accensione, auto ferma in P"), 3000);
        }
        if (rd0 == 1 && ready == 0) {
            if (!active(c)) return;
            String ev = ms(now()) + " · READY 1 → 0 · leva " + SafetyPause.gearName(gear) + " · velocità "
                    + (Float.isNaN(speed) ? "?" : Math.round(speed) + " km/h") + " · accensione " + ignition;
            Diag.put("studio.finestrini", ev + (gear == 1 ? " · letture a 5, 20, 40, 60 s" : " · leva non in P: nessuna lettura"));
            if (gear == 1) for (int s : new int[]{5, 20, 40, 60}) hh.postDelayed(() -> readWindows(s + " s dopo l'uscita da READY"), s * 1000L);
        }
    }

    private static final Runnable CLIMA_TIMEOUT = () -> {
        Context c = app;
        if (c == null || climaReported || !active(c)) return;
        climaReported = true;
        Diag.put("studio.climaAvvio", ms(now()) + " · schermata clima comparsa no nei primi 60 s dall'accensione · servizi: StartActivityService "
                + (familyA(c) ? "sì" : "no") + " · IPageService no · comando al volante " + (lastSwcVal == Integer.MIN_VALUE ? "non letto" : swcText(lastSwcVal)));
    };

    static CarProps props() {
        VehicleClient v = SelfCheck.vehicle();
        return v == null ? null : v.propsForStudy();
    }

    /** 8A: finestrini dal CarService. Solo letture (getIntProperty), nessun set. */
    static void readWindows(String when) {
        Context c = app;
        if (c == null || !active(c)) return;
        if (SafetyPause.reverse() || lastGear != 1) {
            Diag.put("studio.finestrini", ms(now()) + " · " + when + " · leva non in P: lettura saltata");
            return;
        }
        CarProps p = props();
        if (p == null || !p.ready()) {
            Diag.put("studio.finestrini", ms(now()) + " · " + when + " · servizio dell'auto non collegato");
            return;
        }
        long t0 = SystemClock.uptimeMillis();
        StringBuilder sb = new StringBuilder();
        Boolean posThere = p.available(WINDOW_POS);
        sb.append("WINDOW_POS 322964416 ").append(Boolean.TRUE.equals(posThere) ? "sì" : "no");
        if (Boolean.TRUE.equals(posThere)) {
            Map<Integer, Integer> pos = p.intsAllAreas(WINDOW_POS);
            for (int i = 0; i < WIN_AREAS.length; i++) {
                Integer v = pos.get(WIN_AREAS[i]);
                sb.append(" · ").append(WIN_NAMES[i]).append(" (area ").append(WIN_AREAS[i]).append(") = ").append(v == null ? "—" : v);
            }
            if (pos.size() > 0 && !pos.keySet().containsAll(java.util.Arrays.asList(16, 64, 256, 1024))) sb.append(" · aree dell'auto ").append(pos.keySet());
        }
        for (int i = 0; i < WIN_REQ.length; i++) {
            int v = p.getIntQuiet(WIN_REQ[i]);
            sb.append(" · richiesta ").append(WIN_NAMES[i]).append(" ").append(WIN_REQ[i]).append(" = ").append(v == Integer.MIN_VALUE ? "—" : String.valueOf(v));
        }
        int op = p.getIntQuiet(DRIVER_WIN_OPERATING);
        sb.append(" · CAL_DRIVER_WINDOW_OPERATING ").append(op == Integer.MIN_VALUE ? "—" : String.valueOf(op));
        long d = SystemClock.uptimeMillis() - t0;
        Diag.put("studio.finestrini", ms(now()) + " · " + when + " · READY " + lastReady + " · accensione " + lastIgn + " · " + sb
                + " · letture " + d + " ms" + (d > SLOW_MS ? " (lente)" : ""));
    }

    // ---- ricarica wireless (9) ------------------------------------------------------------------------------------------

    /** All'avvio: ICarConfigService.getWirelessChargingConfig (57): 1, 2, 3 = caricatore presente; 0 o -1 = assente. */
    static void wirelessConfig() {
        VehicleClient v = SelfCheck.vehicle();
        IBinder b = v == null ? null : v.subService(BIND_CONFIG);
        if (b == null) {
            wirelessCfg = "servizio config non raggiungibile";
            sysuiLine("ricarica wireless · configurazione: " + wirelessCfg);
            return;
        }
        long t0 = SystemClock.uptimeMillis();
        try {
            int cfg = Rpc.callInt(b, CONFIG, CFG_WIRELESS);
            long d = SystemClock.uptimeMillis() - t0;
            wirelessCfg = cfg + (cfg >= 1 && cfg <= 3 ? " (caricatore presente)" : " (assente)");
            sysuiLine("ricarica wireless · getWirelessChargingConfig (57) = " + wirelessCfg + (d > SLOW_MS ? " · lenta " + d + " ms" : ""));
        } catch (Throwable e) {
            wirelessCfg = "errore " + e.getClass().getSimpleName();
            sysuiLine("ricarica wireless · configurazione non letta (" + e.getClass().getSimpleName() + ")");
        }
    }

    private static String lastWireless = null;
    private static final Runnable WIRELESS_POLL = new Runnable() {
        @Override
        public void run() {
            Context c = app;
            Handler hh = h;
            if (c == null || hh == null || !active(c)) return;
            if (!blocked(c)) {
                long t0 = SystemClock.uptimeMillis();
                CarProps p = props();
                int prop = p != null && p.ready() ? p.getIntQuiet(WIRELESS_STATE) : Integer.MIN_VALUE;
                long d = SystemClock.uptimeMillis() - t0;
                String now = "proprietà 0x2140f445 = " + (prop == Integer.MIN_VALUE ? "—" : wirelessText(prop));
                if (!now.equals(lastWireless)) {
                    String before = lastWireless == null ? "prima lettura" : "prima: " + lastWireless;
                    lastWireless = now;
                    sysuiLine("ricarica wireless · " + now + " · " + before + (d > SLOW_MS ? " · lenta " + d + " ms" : ""));
                }
            }
            hh.postDelayed(this, 10_000);
        }
    };

    static String wirelessText(int w) {
        return w >= 0 && w < WIRELESS_TEXT.length ? WIRELESS_TEXT[w] : String.valueOf(w) + " (sconosciuto)";
    }

    // ---- Controllo funzioni ---------------------------------------------------------------------------------------------

    /** verifica.systemui: [ok, testo]. */
    public static Object[] check(Context c) {
        if (!active(c)) return new Object[]{false, offWhy.isEmpty() ? "spento" : offWhy};
        if (h == null) return new Object[]{false, "servizio di accessibilità non ancora attivo"};
        return new Object[]{true, "letture attive · SystemUI " + (sysuiVer.isEmpty() ? "non ancora letta" : sysuiVer) + " · famiglia "
                + (family.isEmpty() ? "?" : family) + " · righe oggi " + linesToday() + "/" + SYSUI_MAX_PER_DAY + " · comando al volante "
                + (lastSwcVal == Integer.MIN_VALUE ? "non letto" : swcText(lastSwcVal)) + " · ricarica wireless "
                + (wirelessCfg.isEmpty() ? "non ancora letta" : "config " + wirelessCfg) + (lastWireless == null ? "" : " · " + lastWireless)};
    }

    /** Per le prove. */
    static synchronized void resetForTest(Context c) {
        app = c;
        off = false;
        offWhy = "";
        lastIgn = lastReady = lastGear = Integer.MIN_VALUE;
        ignitionAt = 0;
        climaReported = largeShown = smallShown = qsShown = false;
        windowsReadThisIgnition = false;
        lastWireless = null;
        lastSwcVal = Integer.MIN_VALUE;
        lastAfterAt = 0;
        camPkg = null;
        lastFg = lastFgCls = "";
        lastSwcAt = lastKeyAt = lastSysClickAt = lastMenuAt = lastAudioAt = lastProjAt = lastReverseAt = lastFgAt = 0;
        family = wirelessCfg = sysuiVer = "";
        if (c != null) sp(c).edit().clear().apply();
    }

    static void setHandlerForTest(Handler hh) {
        h = hh;
    }

    static void setServiceForTest(AccessibilityService s) {
        svcRef = new java.lang.ref.WeakReference<>(s);
    }
}
