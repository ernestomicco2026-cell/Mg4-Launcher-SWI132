// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.view.KeyEvent;

/**
 * Tasti al volante (0.3.2, da SWI68 1.0.3 adattato; 0.3.3 rifatto per la SWI132).
 * <p>
 * Sulla SWI132 il servizio dei tasti (com.saicmotor.hardkey) avvisa con il broadcast com.saic.keyevent.hardkey.report
 * solo alcuni tasti (volume, muto, telefono, voce e i codici SAIC 288–304: lo si vede nella home originale, SwcManager).
 * Avanti/indietro della levetta invece arrivano come tasti multimediali di Android (KEYCODE_MEDIA_NEXT 87 /
 * KEYCODE_MEDIA_PREVIOUS 88), che il sistema manda alla sessione media "dei tasti": per questo il Controllo funzioni
 * della 0.3.2 vedeva tasti ma mai avanti/indietro.
 * <p>
 * 0.3.3: il launcher si mette in ascolto dei tasti multimediali con MediaSessionManager.setOnMediaKeyListener
 * (permesso di sistema SET_MEDIA_KEY_LISTENER, firma platform). Il listener vede ogni tasto multimediale prima della
 * consegna: lo lascia passare (false), tranne avanti/indietro quando suona la USB 2, che manda subito alla sessione
 * della USB 2 (sul sistema finirebbe alla USB 1). Restano il broadcast (log dei codici grezzi) e l'avviso della SWI68.
 * Log media.tastiVolante con i codici grezzi visti (mai dati personali).
 * <p>
 * 0.3.5 (punto 15): sulla SWI69 dall'avviso SAIC arrivano altri codici grezzi (1.0.4: 297/298 sono il volume). Il Controllo
 * funzioni ha un passo guidato ("premi AVANTI", poi "premi INDIETRO") che registra i codici grezzi visti e li associa:
 * da lì quei codici valgono avanti/indietro (anche per la USB 2). Log tasti.volante con i codici di ogni auto.
 */
public final class WheelKeys {
    public static final String ACTION = "com.saic.keyevent.hardkey.report";
    public static final String ACTION_SWI68 = "com.android.systemui.ACTION_HARD_KEY_EVENT";
    /** Codici normalizzati usati dal Controllo funzioni. */
    public static final int PREV = 4, NEXT = 5;

    public interface Listener {
        void onKey(int code, boolean down, boolean longPress);
    }

    private static boolean registered;
    private static volatile Listener probe;

    /** 0.3.5: ascolto dei codici grezzi (passo guidato del Controllo funzioni). */
    public interface RawListener {
        void onRaw(String via, int raw, boolean down, boolean longPress);
    }

    private static volatile RawListener rawProbe;
    /** Codici grezzi associati dal passo guidato (Integer.MIN_VALUE = nessuno). */
    private static volatile int learnedNext = Integer.MIN_VALUE, learnedPrev = Integer.MIN_VALUE;
    private static volatile String learnedNextVia = "", learnedPrevVia = "";
    private static android.content.SharedPreferences sp;
    private static volatile MediaClient media;
    private static volatile boolean keyListenerOn;
    private static int count;
    private static final java.util.TreeMap<String, Integer> perCode = new java.util.TreeMap<>();

    private WheelKeys() {}

    /**
     * 0.5.6 (SWI69 0.6.6): codici grezzi che non possono mai essere AVANTI o INDIETRO. Sono tasti di sistema e di
     * navigazione, o codici che Android usa già per altro. Il passo guidato li rifiuta; se erano già stati imparati
     * (fino alla 0.5.5 il passo salvava il primo tasto premuto, anche Home, che sulla SWI132 arriva dall'avviso SAIC con
     * codice 3), all'avvio si cancellano; e non diventano mai avanti/indietro.
     */
    private static final android.util.SparseArray<String> EXCLUDED = new android.util.SparseArray<>();

    static {
        EXCLUDED.put(3, "Home");                 // KEYCODE_HOME
        EXCLUDED.put(4, "Indietro");             // KEYCODE_BACK
        EXCLUDED.put(5, "Chiamata");             // KEYCODE_CALL
        EXCLUDED.put(6, "Riaggancia");           // KEYCODE_ENDCALL
        EXCLUDED.put(24, "Volume +");            // KEYCODE_VOLUME_UP
        EXCLUDED.put(25, "Volume −");            // KEYCODE_VOLUME_DOWN
        EXCLUDED.put(26, "Accensione");          // KEYCODE_POWER
        EXCLUDED.put(82, "Menu");                // KEYCODE_MENU
        EXCLUDED.put(84, "Cerca");               // KEYCODE_SEARCH
        EXCLUDED.put(85, "Play/pausa");          // KEYCODE_MEDIA_PLAY_PAUSE
        EXCLUDED.put(86, "Stop");                // KEYCODE_MEDIA_STOP
        EXCLUDED.put(91, "Microfono muto");      // KEYCODE_MUTE
        EXCLUDED.put(126, "Play");               // KEYCODE_MEDIA_PLAY
        EXCLUDED.put(127, "Pausa");              // KEYCODE_MEDIA_PAUSE
        EXCLUDED.put(164, "Muto");               // KEYCODE_VOLUME_MUTE
        EXCLUDED.put(187, "App recenti");        // KEYCODE_APP_SWITCH
        EXCLUDED.put(219, "Assistente");         // KEYCODE_ASSIST
        EXCLUDED.put(220, "Luminosità −");       // KEYCODE_BRIGHTNESS_DOWN
        EXCLUDED.put(221, "Luminosità +");       // KEYCODE_BRIGHTNESS_UP
        EXCLUDED.put(223, "Spegni schermo");     // KEYCODE_SLEEP
        EXCLUDED.put(224, "Accendi schermo");    // KEYCODE_WAKEUP
        EXCLUDED.put(231, "Assistente vocale");  // KEYCODE_VOICE_ASSIST
        // 1.0.4 (punto 1b): rotella del volume dell'avviso SAIC. Non si può imparare come avanti/indietro; se era già
        // salvata, repair() la cancella all'avvio (dopo lo sblocco: start() parte dalla home) e si torna ai codici di serie
        EXCLUDED.put(LeverRoute.SAIC_VOL_UP, "Volume + (avviso SAIC)");
        EXCLUDED.put(LeverRoute.SAIC_VOL_DOWN, "Volume − (avviso SAIC)");
    }

    /** 0.5.6: nome del tasto escluso (Home, Indietro, …) oppure null se il codice grezzo può essere avanti/indietro. */
    public static String excluded(int raw) {
        return raw < 0 ? null : EXCLUDED.get(raw);
    }

    public static synchronized void start(Context c, MediaClient m) {
        if (m != null) media = m;
        if (registered) return;
        registered = true;
        Context app = c.getApplicationContext();
        sp = app.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        learnedNext = sp.getInt("tastoAvanti", Integer.MIN_VALUE);
        learnedPrev = sp.getInt("tastoIndietro", Integer.MIN_VALUE);
        learnedNextVia = sp.getString("tastoAvantiVia", "");
        learnedPrevVia = sp.getString("tastoIndietroVia", "");
        repair();   // 0.5.6: prima di usarli
        if (learnedNext != Integer.MIN_VALUE || learnedPrev != Integer.MIN_VALUE) Diag.put("tasti.volante", learnedText());
        try {
            IntentFilter f = new IntentFilter(ACTION);
            f.addAction(ACTION_SWI68);
            app.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent i) {
                    int code, raw;
                    boolean down, lp;
                    String via;
                    if (ACTION.equals(i.getAction())) {
                        raw = i.getIntExtra("android.intent.extra.hardkey.keycode", -1);
                        down = i.getBooleanExtra("android.intent.extra.hardkey.down", false);
                        lp = i.getBooleanExtra("android.intent.extra.hardkey.longpress", false);
                        code = learned(normalize(raw), raw, "avviso SAIC");
                        via = "avviso SAIC";
                    } else {
                        raw = i.getIntExtra("KEY_CODE", -1);
                        code = raw;
                        down = i.getBooleanExtra("DOWN", false);
                        lp = i.getBooleanExtra("LONG_PRESS", false);
                        via = "avviso SWI68";
                    }
                    note(via, raw, code, down, lp);
                    RawListener rl = rawProbe;
                    if (rl != null) rl.onRaw(via, raw, down, lp);
                    // 0.3.9 (punto 14): tasti ★ del volante (solo se associati e con un'azione scelta nel launcher)
                    if (ACTION.equals(i.getAction()) && StarKeys.onKey(ctx, raw, down, lp)) return;
                    // 1.0.4 (punto 1): rotella del volume (297/298): solo contata, nessuna azione
                    if (ACTION.equals(i.getAction()) && LeverRoute.volume(raw) && down) volumeIgnored++;
                    // 1.0.3 (punto 1), tabella 1.0.4: avanti 300 / indietro 299 / pressione 301 dall'avviso SAIC. L'auto NON
                    // cambia stazione né brano da sola: il launcher aspetta fino a 500 ms e, se non è cambiato niente, esegue
                    // lui il comando (MediaClient.onLever, regola in LeverRoute). Pressione lunga: un solo salto
                    MediaClient mc = media;
                    int lever = ACTION.equals(i.getAction()) ? leverKey(true, raw, "avviso SAIC") : LeverRoute.NONE;
                    Listener l = probe;
                    if (l != null) l.onKey(code, down, lp);
                    if (lever != LeverRoute.NONE) {
                        if (LeverRoute.volume(raw)) volumeLeaks++;   // non deve succedere mai (verifica.levetta ✗)
                        if (down && !lp && mc != null) mc.onLever(lever, "avviso SAIC " + raw);
                        return;
                    }
                }
            }, f);
        } catch (Throwable e) {
            Diag.error("media.tastiVolante", e.toString());
        }
        startMediaKeyListener(app);
        Diag.put("verifica.levetta", "✓ nessun tasto della levetta in questo avvio · codici " + LeverRoute.codes());   // 1.0.3/1.0.4 (punto 1)
        Diag.put("media.tastiVolante", "in ascolto (avviso " + ACTION + (keyListenerOn ? " e tasti multimediali" : "") + ") · nessun tasto visto finora");
    }

    private static int normalize(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_NEXT:
            case LeverRoute.SAIC_NEXT: return NEXT;       // 1.0.4: 300 avanti dall'avviso SAIC
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
            case LeverRoute.SAIC_PREV: return PREV;       // 1.0.4: 299 indietro
            case KeyEvent.KEYCODE_VOLUME_UP:
            case LeverRoute.SAIC_VOL_UP: return 1;        // 1.0.4: 297 = volume + (nella 1.0.3 letto per errore come avanti)
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case LeverRoute.SAIC_VOL_DOWN: return 2;      // 1.0.4: 298 = volume −
            case KeyEvent.KEYCODE_VOLUME_MUTE: return 3;
            default: return 1000 + keyCode;
        }
    }

    /** Listener di sistema dei tasti multimediali (API nascosta, via reflection). */
    private static void startMediaKeyListener(Context app) {
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) app.getSystemService(Context.MEDIA_SESSION_SERVICE);
            Class<?> lc = Class.forName("android.media.session.MediaSessionManager$OnMediaKeyListener");
            Object proxy = java.lang.reflect.Proxy.newProxyInstance(lc.getClassLoader(), new Class<?>[]{lc}, (o, method, args) -> {
                String n = method.getName();
                if ("onMediaKey".equals(n) && args != null && args.length == 1 && args[0] instanceof KeyEvent) return onMediaKey((KeyEvent) args[0]);
                if ("hashCode".equals(n)) return System.identityHashCode(o);
                if ("equals".equals(n)) return args != null && args.length == 1 && o == args[0];
                if ("toString".equals(n)) return "MG4Launcher.WheelKeys";
                return null;
            });
            msm.getClass().getMethod("setOnMediaKeyListener", lc, android.os.Handler.class)
                    .invoke(msm, proxy, new android.os.Handler(android.os.Looper.getMainLooper()));
            keyListenerOn = true;
            Diag.put("media.tastiVolante.listener", "attivo (setOnMediaKeyListener)");
        } catch (Throwable e) {
            Throwable c = e instanceof java.lang.reflect.InvocationTargetException && e.getCause() != null ? e.getCause() : e;
            keyListenerOn = false;
            Diag.put("media.tastiVolante.listener", "non disponibile: " + c.getClass().getSimpleName()
                    + (c.getMessage() == null ? "" : " (" + c.getMessage() + ")"));
        }
    }

    /** Un tasto multimediale prima della consegna: true = lo gestisce il launcher (non va alla sessione del sistema). */
    private static boolean onMediaKey(KeyEvent ev) {
        try {
            int raw = ev.getKeyCode();
            boolean down = ev.getAction() == KeyEvent.ACTION_DOWN;
            boolean lp = ev.isLongPress() || ev.getRepeatCount() > 0;
            int code = learned(normalize(raw), raw, "tasto multimediale");
            note("tasto multimediale", raw, code, down, lp);
            RawListener rl = rawProbe;
            if (rl != null) rl.onRaw("tasto multimediale", raw, down, lp);
            Listener l = probe;
            if (l != null) l.onKey(code, down, lp);
            MediaClient mc = media;
            int lever = leverKey(false, raw, "tasto multimediale");
            // 1.0.2 (aggiunta E): play/pausa dei tasti multimediali; con la USB 2 del launcher li tiene il launcher
            if (isPlayKey(raw) && mc != null && mc.usb2Active()) {
                if (down && ev.getRepeatCount() == 0) mc.onWheelPress("tasto multimediale " + raw);
                return true;
            }
            if (code == NEXT || code == PREV) noteLauncherKeys();
            if ((code == NEXT || code == PREV) && mc != null && sp != null && sp.getBoolean("levettaPreferite", false)
                    && mc.onWheelFav(code == NEXT, true)) {
                // 1.0.2 (aggiunta F): il tasto è arrivato al launcher e non va alla radio dell'auto: un solo cambio
                return true;
            }
            if ((code == NEXT || code == PREV) && mc != null && mc.usb2Playing()) {
                // suona la USB 2: avanti/indietro alla sua sessione (sia la pressione sia il rilascio restano al launcher)
                if (down && ev.getRepeatCount() == 0) mc.skipUsb2(code == NEXT);
                return true;
            }
            // 1.0.3 (punto 1): il tasto resta al sistema (il launcher non «mangia» i tasti che non usa); se entro 500 ms
            // non cambia niente, il launcher esegue il comando sulla sorgente in onda
            if (lever != LeverRoute.NONE && mc != null && down && ev.getRepeatCount() == 0 && !ev.isLongPress())
                mc.onLever(lever, "tasto multimediale " + raw);
        } catch (Throwable e) {
            Diag.error("media.tastiVolante", e.toString());
        }
        return false;
    }

    /** 1.0.3 (punto 1): tasto della levetta (LeverRoute) con i codici imparati sulla stessa via. */
    private static int leverKey(boolean saic, int raw, String via) {
        if (excluded(raw) != null && !isPlayKey(raw)) return LeverRoute.NONE;   // Home, Indietro, Menu… mai levetta
        int n = via.equals(learnedNextVia) ? learnedNext : Integer.MIN_VALUE;
        int p = via.equals(learnedPrevVia) ? learnedPrev : Integer.MIN_VALUE;
        return LeverRoute.key(saic, raw, n, p);
    }

    /** Codice normalizzato tenendo conto dei codici associati dal passo guidato (solo sulla stessa via). */
    private static int learned(int code, int raw, String via) {
        if (excluded(raw) != null) return code;   // 0.5.6: Home, Indietro, Menu… non sono mai avanti/indietro, anche se imparati
        if (raw == learnedNext && via.equals(learnedNextVia)) return NEXT;
        if (raw == learnedPrev && via.equals(learnedPrevVia)) return PREV;
        return code;
    }

    public static void setRawProbe(RawListener l) {
        rawProbe = l;
    }

    /** 0.3.5 (punto 15): associa i codici grezzi visti nel passo guidato; next/prev = MIN_VALUE se non visti. */
    public static void learn(int next, String nextVia, int prev, String prevVia) {
        // 0.5.6: un codice escluso non si salva mai (il passo guidato li rifiuta già; questo è il ripiego)
        if (excluded(next) != null) next = Integer.MIN_VALUE;
        if (excluded(prev) != null) prev = Integer.MIN_VALUE;
        // solo una coppia valida: tutti e due visti e diversi (stesso tasto premuto due volte = non si associa niente)
        if (next == Integer.MIN_VALUE || prev == Integer.MIN_VALUE || next == prev && nextVia.equals(prevVia)) {
            Diag.put("tasti.volante", "passo guidato non valido, associazione non cambiata · " + learnedText());
            return;
        }
        if (next != Integer.MIN_VALUE) {
            learnedNext = next;
            learnedNextVia = nextVia;
        }
        if (prev != Integer.MIN_VALUE) {
            learnedPrev = prev;
            learnedPrevVia = prevVia;
        }
        if (sp != null) sp.edit().putInt("tastoAvanti", learnedNext).putInt("tastoIndietro", learnedPrev)
                .putString("tastoAvantiVia", learnedNextVia).putString("tastoIndietroVia", learnedPrevVia).apply();
        Diag.put("tasti.volante", learnedText());
    }

    /**
     * 0.5.6 (SWI69 0.6.6): riparazione delle auto già sbagliate. Un codice escluso salvato come avanti o indietro si
     * cancella (con la sua via): si torna ai tasti di serie. Log tasti.volante.riparati, solo quando cancella qualcosa
     * (poi il codice non c'è più, quindi una volta).
     */
    private static void repair() {
        if (sp == null) return;
        StringBuilder sb = new StringBuilder();
        android.content.SharedPreferences.Editor e = sp.edit();
        String n = learnedNext == Integer.MIN_VALUE ? null : excluded(learnedNext);
        String p = learnedPrev == Integer.MIN_VALUE ? null : excluded(learnedPrev);
        if (n != null) {
            sb.append("avanti ").append(learnedNext).append(" (").append(n).append(")");
            e.remove("tastoAvanti").remove("tastoAvantiVia");
            learnedNext = Integer.MIN_VALUE;
            learnedNextVia = "";
        }
        if (p != null) {
            sb.append(sb.length() == 0 ? "" : " · ").append("indietro ").append(learnedPrev).append(" (").append(p).append(")");
            e.remove("tastoIndietro").remove("tastoIndietroVia");
            learnedPrev = Integer.MIN_VALUE;
            learnedPrevVia = "";
        }
        if (sb.length() == 0) return;
        e.apply();
        Diag.put("tasti.volante.riparati", "tolto " + sb + ": tasto di sistema, non può essere avanti/indietro · ora in uso: " + learnedText());
    }

    /** 0.5.6: Impostazioni → Media «Azzera»: si torna ai tasti di serie. */
    public static void reset() {
        String was = learnedText();
        learnedNext = Integer.MIN_VALUE;
        learnedPrev = Integer.MIN_VALUE;
        learnedNextVia = "";
        learnedPrevVia = "";
        if (sp != null) sp.edit().remove("tastoAvanti").remove("tastoIndietro").remove("tastoAvantiVia").remove("tastoIndietroVia").apply();
        Diag.put("tasti.volante", "azzerati dalle impostazioni (prima: " + was + ") · ora in uso: " + learnedText());
    }

    /** 0.5.6: codici grezzi imparati (Integer.MIN_VALUE = nessuno): avanti, indietro. */
    public static int[] learnedCodes() {
        return new int[]{learnedNext, learnedPrev};
    }

    public static String learnedText() {
        return "avanti = " + (learnedNext == Integer.MIN_VALUE ? "non visto" : "codice " + learnedNext + " (" + learnedNextVia + ")")
                + " · indietro = " + (learnedPrev == Integer.MIN_VALUE ? "non visto" : "codice " + learnedPrev + " (" + learnedPrevVia + ")");
    }

    /** Prova del Controllo funzioni: riceve i tasti finché non si rimette null. */
    public static void setProbe(Listener l) {
        probe = l;
    }

    public static String name(int code) {
        switch (code) {
            case 1: return "volume +";
            case 2: return "volume −";
            case 3: return "muto";
            case PREV: return "indietro";
            case NEXT: return "avanti";
            default: return code >= 1000 ? "tasto " + (code - 1000) : "codice " + code;
        }
    }

    /** 1.0.2 (aggiunta F): avanti/indietro della levetta sono arrivati almeno una volta come tasti multimediali al launcher. */
    static final String K_LAUNCHER_KEYS = "tastiAlLauncher";

    private static void noteLauncherKeys() {
        if (sp != null && !sp.getBoolean(K_LAUNCHER_KEYS, false)) {
            sp.edit().putBoolean(K_LAUNCHER_KEYS, true).apply();
            Diag.put("verifica.levettaPreferite", favAvailability());
        }
    }

    /**
     * 1.0.2 (aggiunta F, decisione di Ernesto): l'opzione «Levetta: solo stazioni preferite» c'è solo se il launcher
     * riceve davvero avanti/indietro (tasti multimediali, che il launcher può tenere per sé) e la radio dell'auto non
     * cambia stazione da sola con lo stesso tasto. Se i tasti arrivano solo con l'avviso SAIC (li gestiscono i servizi
     * dell'auto, come sulla SWI132 nei log) la voce resta nascosta.
     */
    public static boolean favAvailable() {
        return keyListenerOn && sp != null && sp.getBoolean(K_LAUNCHER_KEYS, false);
    }

    /** verifica.levettaPreferite: disponibile sì/no e perché. */
    public static String favAvailability() {
        if (favAvailable()) return "✓ opzione disponibile: avanti/indietro arrivano al launcher come tasti multimediali · "
                + (sp.getBoolean("levettaPreferite", false) ? "accesa" : "spenta");
        // 1.0.3 (punto 1): non si dice più «la stazione la cambia l'auto»: sulla SWI132 l'auto non lo fa
        return "✓ voce nascosta: avanti/indietro arrivano con l'avviso SAIC, non come tasti multimediali; con la radio il launcher"
                + " passa già tra le preferite quando ci sono (regola della levetta 1.0.3) · " + keysOwner();
    }

    /** 1.0.2 (regia, punto E): chi gestisce i tasti del volante su questa auto, dai tasti visti. */
    public static String keysOwner() {
        boolean media = sp != null && sp.getBoolean(K_LAUNCHER_KEYS, false);
        return media ? "tasti multimediali al launcher (se l'auto non risponde entro 500 ms interviene il launcher)"
                : "tasti con l'avviso SAIC (se l'auto non risponde entro 500 ms interviene il launcher)";
    }

    /** 1.0.2 (aggiunta E): codice grezzo della pressione della levetta destra (log SWI132: 301 accanto a 299/300 avanti/indietro). */
    static final int PRESS_RAW = 301;

    /** Tasti multimediali di play/pausa: MEDIA_PLAY_PAUSE 85, HEADSETHOOK 79, MEDIA_PLAY 126, MEDIA_PAUSE 127. */
    static boolean isPlayKey(int raw) {
        return raw == 85 || raw == 79 || raw == 126 || raw == 127;
    }

    /** 1.0.4: pressioni della rotella del volume ignorate e comandi della levetta partiti da un volume (deve restare 0). */
    private static volatile int volumeIgnored, volumeLeaks;

    public static int volumeIgnored() {
        return volumeIgnored;
    }

    public static int volumeLeaks() {
        return volumeLeaks;
    }

    /** Per verifica.tasti. */
    public static String pressText() {
        return "levetta: avanti " + LeverRoute.SAIC_NEXT + " / indietro " + LeverRoute.SAIC_PREV + " / pressione " + PRESS_RAW
                + " (avviso SAIC) e tasti multimediali 87/88/85/79/126/127 · " + keysOwner();
    }

    private static final java.util.Map<String, String> unhandledDay = new java.util.HashMap<>();

    /** 1.0.2 (aggiunta E): una riga tasti.volante per codice non gestito al giorno. */
    private static void unhandled(String via, int raw, int code) {
        if (code == NEXT || code == PREV || code == 1 || code == 2 || code == 3 || raw == 3 || raw == PRESS_RAW || isPlayKey(raw)) return;
        String day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        String k = via + " " + raw;
        if (day.equals(unhandledDay.get(k))) return;
        unhandledDay.put(k, day);
        Diag.put("tasti.volante", "tasto non gestito: codice " + raw + " (" + via + ") · lasciato a quello che decide l'auto");
    }

    private static synchronized void note(String via, int raw, int code, boolean down, boolean lp) {
        if (down) unhandled(via, raw, code);
        Studio.key(raw);   // 0.5.8 (SWI68 1.3.7): studio della SystemUI (solo l'ora del tasto)
        StudioTasti.onKey(via, raw, code, down);   // 1.0.2 (punto 9): studio tasti ★ e salvavita
        count++;
        String k = name(code) + " [" + via + " " + raw + "]";
        Integer n = perCode.get(k);
        perCode.put(k, n == null ? 1 : n + 1);
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, Integer> e : perCode.entrySet()) {
            if (sb.length() > 600) break;
            sb.append(sb.length() == 0 ? "" : ", ").append(e.getKey()).append(" ×").append(e.getValue());
        }
        Diag.put("media.tastiVolante", "ultimo " + name(code) + " (codice grezzo " + raw + ", " + via + ") DOWN " + down + " LONG_PRESS " + lp
                + " · sorgente " + MediaClient.currentSourceName() + " · visti " + count + " eventi: " + sb
                + " · instradamento " + Diag.value("media.tastiVolante.instradamento"));
    }
}
