// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;

import com.mg4.launcher.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Sorgenti audio dell'auto, versione SWI69 (EH32 Color Radio), come la home originale SWI69:
 *  - USB e musica online: MediaBrowserService dell'app com.saicmotor.media
 *  - Bluetooth: A2dpMediaBrowserService di com.android.bluetooth
 *  - Radio FM/DAB: RadioMBService (sessione: titolo, testo, logo, play/pausa, ricerca) +
 *    IRadioManager di com.saicmotor.radio (frequenza, sintonia diretta, stazioni DAB)
 *  - CarPlay / Android Auto (allgo): com.allgo.rui + MediaBrowser per i metadati, come sulla SWI68
 * I preferiti radio li tiene il launcher (l'app Radio li salva in un database privato).
 */
public final class MediaClient {
    // --- sorgenti del launcher -------------------------------------------------------------
    public static final int SRC_RADIO = 1, SRC_USB = 2, SRC_ONLINE = 3, SRC_BT = 4, SRC_CARPLAY = 5, SRC_AAUTO = 6;
    /** 0.3.2 (punto 6): seconda porta USB (tipo C), servizio Usb2MediaBrowserService dell'app Media. */
    public static final int SRC_USB2 = 7;
    /** 0.3.7 (SWI68 1.0.8 punto 12): app installata che suona (Spotify, YouTube Music…), dalle sessioni media attive. */
    public static final int SRC_APP = 8;
    /** True quando la USB 2 è tra le sorgenti: allora la prima si chiama "USB 1". */
    public static volatile boolean usb2Listed;
    /** 0.3.2 (punto 4): da dove arrivano titolo/artista/copertina del Bluetooth (per il log e il Controllo funzioni). */
    public static volatile String btMetaSource = "";
    private static volatile int currentSource;

    /** Nome della sorgente mostrata adesso (per i log dei tasti al volante). */
    public static String currentSourceName() {
        return sourceName(currentSource);
    }

    public static String sourceName(Context c, int s) {
        return sourceName(s);
    }

    public static String sourceName(int s) {
        switch (s) {
            case SRC_RADIO: return "RADIO";
            case SRC_USB: return usb2Listed ? "MUSICA USB 1" : "MUSICA USB";
            case SRC_USB2: return "MUSICA USB 2";
            case SRC_ONLINE: return "MUSICA ONLINE";
            case SRC_BT: return "BLUETOOTH";
            case SRC_CARPLAY: return "CARPLAY";
            case SRC_AAUTO: return "ANDROID AUTO";
            case SRC_APP: return "APP";
            default: return "MEDIA";
        }
    }

    // --- MediaBrowserService (SWI69) ----------------------------------------------------------
    private static final String MEDIA_PKG = "com.saicmotor.media";
    private static final String RADIO_PKG = "com.saicmotor.radio";

    // --- radio: IRadioManager (com.android.car.radio.service) ----------------------------------
    private static final String RADIO_ACTION = "com.saicmotor.IRadioService";
    private static final String RAD = "com.android.car.radio.service.IRadioManager";
    private static final int RAD_TUNE = 1, RAD_SEEK_FWD = 2, RAD_SEEK_BACK = 3, RAD_SCAN = 8, RAD_ADD_CB = 14, RAD_CURRENT = 16, RAD_ADD_DAB_CB = 37,
            RAD_DAB_TUNE = 41, RAD_DAB_QUERY_LIST = 46;
    private static final String RAD_CB = "com.android.car.radio.service.IRadioCallback";
    private static final String DAB_CB = "com.android.car.radio.service.IDabCallback";
    private static final String ACTION_NEXT_BAND = "__ACTION_NEXT_SOURCE__";
    private static final String ACTION_PREV_BAND = "__ACTION_PREV_SOURCE__";
    /** Bande dell'app Radio SWI69 (ordine di FeatureUtil.getRadioBands: DAB, FM, AM). */
    public static final int BAND_AM = 0, BAND_FM = 1, BAND_DAB = 4;

    // --- CarPlay / Android Auto ---------------------------------------------------------------
    private static final String RUI = "com.allgo.rui.IRemoteUIService";
    private static final int RUI_LAUNCH_APP = 8, RUI_ACTIVE_DEVICE = 15, RUI_GET_STATUS = 17, RUI_MEDIA_KEY = 18;
    public static final int DEV_CARPLAY = 1, DEV_AAUTO = 2;

    /** Stazione radio (preferiti FM / DAB). Per il DAB servono tutti i campi di RadioDabStation. */
    public static final class Station {
        public int band, khz, eid, index, pty, type, channel;
        public long sid;
        public String name = "", ensemble = "";
        public String key = "";
        public Bitmap logo;

        /** Nome breve da mostrare: nome RDS/DAB o frequenza. */
        public String label() {
            if (!name.isEmpty()) return name;
            if (band == BAND_AM) return khz + " kHz";
            return String.format(com.mg4.launcher.L.locale(), "%.1f", khz / 1000f);
        }

        /** Seconda riga nell'elenco: frequenza (FM) o multiplex (DAB). */
        public String detail() {
            if (band == BAND_DAB) return ensemble.isEmpty() ? "DAB+" : "DAB+ · " + ensemble;
            if (band == BAND_AM) return khz + " kHz";
            return String.format(com.mg4.launcher.L.locale(), "%.1f MHz", khz / 1000f);
        }

        JSONObject toJson() throws Exception {
            return new JSONObject().put("band", band).put("khz", khz).put("sid", sid).put("eid", eid)
                    .put("index", index).put("pty", pty).put("type", type).put("channel", channel)
                    .put("name", name).put("ensemble", ensemble);
        }

        static Station fromJson(JSONObject o) {
            Station s = new Station();
            s.band = o.optInt("band", BAND_FM);
            s.khz = o.optInt("khz");
            s.sid = o.optLong("sid");
            s.eid = o.optInt("eid");
            s.index = o.optInt("index");
            s.pty = o.optInt("pty");
            s.type = o.optInt("type");
            s.channel = o.optInt("channel");
            s.name = o.optString("name", "");
            s.ensemble = o.optString("ensemble", "");
            return s;
        }
    }

    /** 1.0.3 (punto 6): brano della chiavetta (titolo e artista se ci sono, altrimenti il nome del file). */
    public static final class Track {
        public long id;
        public String title = "", artist = "";
    }

    public static final int USB_LIST_MAX = 500;
    private String usbListNote = "";

    /** Coda della sessione USB in onda: la stessa fonte che il launcher usa già per la USB. */
    private void fillUsbTracks(State s, MediaController c, PlaybackState ps) {
        List<android.media.session.MediaSession.QueueItem> q = null;
        try {
            q = c.getQueue();
        } catch (Throwable ignored) {
        }
        List<Track> out = new ArrayList<>();
        if (q != null) for (android.media.session.MediaSession.QueueItem it : q) {
            if (out.size() >= USB_LIST_MAX) break;
            android.media.MediaDescription d = it.getDescription();
            Track tr = new Track();
            tr.id = it.getQueueId();
            tr.title = d == null || d.getTitle() == null ? "" : d.getTitle().toString().trim();
            tr.artist = d == null || d.getSubtitle() == null ? "" : d.getSubtitle().toString().trim();
            // 1.0.4 (punto 3): titoli turchi, solo per quello che si mostra (il brano si avvia con tr.id, mai col titolo)
            tr.title = turkish(tr.title);
            tr.artist = turkish(tr.artist);
            if (tr.title.isEmpty() && d != null && d.getMediaUri() != null) tr.title = nz(d.getMediaUri().getLastPathSegment());
            if (tr.title.isEmpty() && d != null && d.getMediaId() != null) {
                String mid = d.getMediaId();
                int sl = mid.lastIndexOf('/');
                tr.title = sl >= 0 ? mid.substring(sl + 1) : mid;
            }
            out.add(tr);
        }
        s.usbTracks = out;
        s.usbActiveId = ps != null ? ps.getActiveQueueItemId() : -1;
        String note = out.size() + " voci · fonte " + (q == null ? "coda della sessione non disponibile: pannello come prima" : "coda della sessione media USB"
                + (q.size() > USB_LIST_MAX ? " (prime " + USB_LIST_MAX + " di " + q.size() + ")" : ""));
        if (!note.equals(usbListNote)) {
            usbListNote = note;
            Diag.put("media.usbElenco", note);
        }
    }

    /** 1.0.4 (punto 3): titoli turchi corretti in questo avvio (solo il numero; mai i titoli nel log). */
    private static final java.util.Set<Integer> TR_FIXED = java.util.Collections.synchronizedSet(new java.util.HashSet<Integer>());

    /** Testo USB da mostrare: con la lingua turca le sei lettere Latin-1 tornano turche (TurkishFix). */
    private static String turkish(String s) {
        String lang = com.mg4.launcher.L.locale() == null ? "" : com.mg4.launcher.L.locale().getLanguage();
        if (!TurkishFix.active(lang)) return s;
        String f = TurkishFix.fix(s);
        if (f != s && TR_FIXED.size() < 10000) TR_FIXED.add(s.hashCode());
        return f;
    }

    /** verifica.titoliUsb: correzione attiva sì/no, motivo, titoli corretti in questo avvio. */
    public static String turkishReport(boolean autoLanguage, int source) {
        String lang = com.mg4.launcher.L.locale() == null ? "?" : com.mg4.launcher.L.locale().getLanguage();
        boolean on = TurkishFix.active(lang);
        boolean usb = source == SRC_USB || source == SRC_USB2;
        return "✓ correzione " + (on ? "attiva" : "non attiva") + " · lingua " + lang + (autoLanguage ? " (di Android, launcher su automatico)" : " (del launcher)")
                + " · sorgente " + (usb ? "USB" : "non USB (non si tocca)") + " · titoli corretti in questo avvio " + TR_FIXED.size();
    }

    /** 1.0.3 (punto 6): tocco su un brano dell'elenco USB = suona quel brano. */
    public void playUsbTrack(long id) {
        post(() -> {
            State s = last;
            Browser b = browserFor(s.source);
            MediaController.TransportControls tc = b == null ? null : b.controls();
            if (tc == null || s.source != SRC_USB && s.source != SRC_USB2) return;
            tc.skipToQueueItem(id);
            Diag.putQuiet("media.usbElenco.tocco", "brano scelto dall'elenco (posizione nella coda " + id + ")");
            bg.postDelayed(this::poll, 600);
        });
    }

    /** Stato media mostrato dal launcher. */
    public static final class State {
        public int source;                 // sorgente attiva o scelta
        public boolean playing;
        public String title = "";
        public String subtitle = "";
        public long positionMs = -1, durationMs = -1;
        public int radioBand = BAND_FM;
        public String radioFreq = "";      // es. "101,5"
        public String radioUnit = "MHz";
        public String stationKey = "";     // stazione in onda (per evidenziarla tra i preferiti)
        public boolean stationIsFavorite;
        public Bitmap logo;                // logo della stazione in onda, se disponibile
        public List<Station> favorites = new ArrayList<>();
        public List<Station> stations = new ArrayList<>();   // elenco della banda in onda (FM o DAB)
        public boolean scanning;                              // ricerca stazioni in corso
        /** 0.5.7 (SWI69 0.6.7): ricerche non riuscite da quando il launcher è partito (la home mostra un avviso quando cresce). */
        public int scanFailures;
        public int radioKhz;                                  // frequenza FM in onda (per evidenziarla)
        public long radioSid;                                 // 1.0.1: identificativo del servizio DAB in onda (0 = non noto)
        public int deviceType;             // 0 nessuno, 1 CarPlay, 2 Android Auto
        public String deviceName = "";
        /** 0.3.7: app che suona (sorgente "App in riproduzione"): pacchetto e nome dell'app, vuoti se nessuna. */
        public String appPkg = "", appLabel = "";
        /** 1.0.3 (punto 6): brani della chiavetta in onda (coda della sessione USB), al massimo 500; vuoto = pannello come prima. */
        public List<Track> usbTracks = new ArrayList<>();
        public long usbActiveId = -1;
        public final List<Integer> sources = new ArrayList<>();
        // indicazioni di navigazione da CarPlay/AA
        public boolean tbtActive;
        public String tbtDistance = "", tbtRoad = "";
    }

    public interface Listener {
        void onMediaState(State s);
    }

    /** Un MediaBrowserService con il suo controller e riconnessione automatica. */
    private final class Browser {
        final String name;
        final ComponentName cn;
        volatile MediaBrowser browser;
        volatile MediaController controller;
        final MediaController.Callback callback;

        Browser(String name, String pkg, String cls, MediaController.Callback cb) {
            this.name = name;
            this.cn = new ComponentName(pkg, cls);
            this.callback = cb;
        }

        void connect() {
            main.post(() -> {
                if (browser != null) return;
                browser = new MediaBrowser(ctx, cn, new MediaBrowser.ConnectionCallback() {
                    @Override
                    public void onConnected() {
                        try {
                            MediaController c = new MediaController(ctx, browser.getSessionToken());
                            c.registerCallback(callback != null ? callback : refresh, main);
                            controller = c;
                            Diag.put("media." + name, "collegato");
                            post(MediaClient.this::poll);
                        } catch (Exception e) {
                            Diag.error("media." + name, e.toString());
                        }
                    }

                    @Override
                    public void onConnectionSuspended() {
                        controller = null;
                        Diag.put("media." + name, "sospeso");
                        retry(5000);
                    }

                    @Override
                    public void onConnectionFailed() {
                        controller = null;
                        Diag.put("media." + name, "non disponibile");
                        retry(15000);
                    }
                }, null);
                try {
                    browser.connect();
                } catch (Exception e) {
                    Diag.error("media." + name, e.toString());
                    retry(15000);
                }
            });
        }

        void retry(long ms) {
            main.post(() -> {
                MediaBrowser b = browser;
                browser = null;
                if (b != null) {
                    try {
                        b.disconnect();
                    } catch (Exception ignored) {
                    }
                }
                if (started) main.postDelayed(this::connect, ms);
            });
        }

        void disconnect() {
            main.post(() -> {
                MediaBrowser b = browser;
                browser = null;
                controller = null;
                if (b != null) {
                    try {
                        b.disconnect();
                    } catch (Exception ignored) {
                    }
                }
            });
        }

        boolean ready() {
            return controller != null;
        }

        boolean isPlaying() {
            MediaController c = controller;
            PlaybackState ps = c == null ? null : c.getPlaybackState();
            return ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
        }

        /** Stato della sessione per i log: "in riproduzione", "in pausa", "fermo"… */
        String stateName() {
            MediaController c = controller;
            PlaybackState ps = c == null ? null : c.getPlaybackState();
            if (c == null) return "sessione non collegata";
            if (ps == null) return "nessuno stato";
            switch (ps.getState()) {
                case PlaybackState.STATE_PLAYING: return "in riproduzione";
                case PlaybackState.STATE_PAUSED: return "in pausa";
                case PlaybackState.STATE_STOPPED: return "fermo";
                case PlaybackState.STATE_BUFFERING: return "in caricamento";
                case PlaybackState.STATE_NONE: return "nessuno";
                default: return "stato " + ps.getState();
            }
        }

        boolean isPaused() {
            MediaController c = controller;
            PlaybackState ps = c == null ? null : c.getPlaybackState();
            return ps != null && ps.getState() == PlaybackState.STATE_PAUSED;
        }

        MediaController.TransportControls controls() {
            MediaController c = controller;
            return c == null ? null : c.getTransportControls();
        }
    }

    private final Context ctx;
    private final ServiceLink radio, rui;
    private final Browser usb, usb2, online, bt, radioMbs, remote;
    private final HandlerThread thread = new HandlerThread("mg4-media");
    private Handler bg;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SharedPreferences sp;
    private Listener listener;
    private volatile State last = new State();
    private volatile int chosen;               // sorgente scelta dall'utente
    private volatile Bundle tbt;
    private final StationLogos logos;
    /** 1.0.2 (aggiunta J): stazione e immagine DAB dell'ultima volta, per non ereditare il logo. */
    private String artKey = "", artInheritedLogged = "";
    private int artIdLast;

    /**
     * 1.0.2 (aggiunta J): impronta dell'immagine (misura e 64 punti), per riconoscere la stessa immagine anche quando la
     * sessione radio la rimanda come oggetto nuovo. 0 = nessuna immagine.
     */
    static int artHash(Bitmap b) {
        if (b == null) return 0;
        try {
            int w = b.getWidth(), h = b.getHeight(), x = 31 * w + h;
            if (w <= 0 || h <= 0) return 0;
            for (int i = 0; i < 8; i++)
                for (int j = 0; j < 8; j++) x = 31 * x + b.getPixel((2 * i + 1) * w / 16, (2 * j + 1) * h / 16);
            return x == 0 ? 1 : x;
        } catch (Throwable e) {
            return System.identityHashCode(b);
        }
    }
    private volatile List<Station> favorites = new ArrayList<>();
    // radio: dati dai callback di IRadioManager
    private volatile Station fmCurrent, dabCurrent;
    private volatile int bandFromCallback = -1;
    private volatile List<Station> dabList = new ArrayList<>();
    private volatile List<Station> fmList = new ArrayList<>();
    private volatile boolean scanning;
    private volatile long scanUntil;
    private volatile String dabText = "";
    private boolean started, running;

    public MediaClient(Context c) {
        ctx = c.getApplicationContext();
        instanceNow = this;
        sp = ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        radio = new ServiceLink(ctx, "radio", ServiceLink.byAction(RADIO_PKG, RADIO_ACTION));
        radio.setOnConnected(() -> post(this::registerRadioCallbacks));
        rui = new ServiceLink(ctx, "carplay", ServiceLink.byComponent("com.allgo.rui", "com.allgo.rui.RemoteUIService", null));
        usb = new Browser("usb", MEDIA_PKG, "com.saicmotor.media.mbs.Usb1MediaBrowserService", null);
        usb2 = new Browser("usb2", MEDIA_PKG, "com.saicmotor.media.mbs.Usb2MediaBrowserService", null);
        online = new Browser("online", MEDIA_PKG, "com.saicmotor.media.mbs.OnlineMediaBrowserService", null);
        bt = new Browser("bt", "com.android.bluetooth", "com.android.bluetooth.a2dpsink.mbs.A2dpMediaBrowserService", null);
        radioMbs = new Browser("radio.sessione", RADIO_PKG, "com.saicmotor.radio.service.RadioMBService", null);
        remote = new Browser("carplay.media", "com.allgo.remoteui.mediabrowserservice",
                "com.allgo.remoteui.mediabrowserservice.RemoteUIMediaBrowserService", remoteCallback);
        logos = new StationLogos(ctx);
        logos.setOnUpdate(this::refreshLogosSoon);
        link = new RadioLink(ctx, this::refreshLogosSoon);   // 1.0.3 (punto 3): MG4 Radio è la fonte, se c'è
        loadFavorites();
        fmList = loadList("radio_fm_elenco");
        dabList = loadList("radio_dab_elenco");
    }

    public void setListener(Listener l) {
        listener = l;
    }

    /** Chiamata in corso su CarPlay/Android Auto (stato di Allgo: com.allgo.extra.CallStatus diverso da 0). */
    public boolean remoteCallActive() {
        IBinder r = rui.binder();
        if (r == null) return false;
        try {
            android.os.Bundle b = Rpc.call(r, RUI, RUI_GET_STATUS, Rpc.NONE,
                    p -> Rpc.readNullable(p, q -> android.os.Bundle.CREATOR.createFromParcel(q)));
            return b != null && b.getInt("com.allgo.extra.CallStatus", 0) != 0;
        } catch (Exception e) {
            return false;
        }
    }

    public State last() {
        return last;
    }

    public void start() {
        if (started) return;
        started = true;
        running = true;
        if (bg == null) {
            thread.start();
            bg = new Handler(thread.getLooper());
        }
        // 0.5.3 (SWI68 1.3.3, blocco 1): preferiti ed elenco DAB nella cartella comune MG4 (spostamento una tantum)
        bg.post(this::setupShared);
        bg.post(() -> setResuming(false));   // 0.5.3 (SWI68 1.3.3, blocco 4): nessuna ripresa in corso all'avvio del launcher
        radio.start();
        rui.start();
        usb.connect();
        usb2.connect();
        online.connect();
        bt.connect();
        radioMbs.connect();
        remote.connect();
        link.start();   // 1.0.3 (punto 3)
        bg.post(loop);
        // 0.3.1 (punto 10): all'accensione si riprende l'ultima sorgente usata davvero, se nel frattempo non suona nulla.
        // Solo all'avvio dell'auto (non quando il launcher si riavvia da solo, es. dopo un aggiornamento) e al risveglio.
        // 0.3.5 (SWI68 1.0.6, issue #43): ripresa a OGNI accensione, qualunque strada prenda l'avvio
        String sys = takeSystemPowerOn();
        String pw = pendingPowerOn != null ? pendingPowerOn : sys;
        pendingPowerOn = null;
        if (pw != null) onPowerOn(pw);
        else if (android.os.SystemClock.elapsedRealtime() < 5 * 60_000L) onPowerOn("avvio del launcher all'accensione");
        else powerOnSkipped("launcher avviato " + android.os.SystemClock.elapsedRealtime() / 60_000
                + " min dopo l'accensione (aggiornamento o riavvio a metà viaggio)");
        // 0.3.9 (SWI68 1.2.0, issue #55): il controllo del viaggio gira sempre; la ripresa la decide lui (auto accesa)
        if (pw == null && android.os.SystemClock.elapsedRealtime() >= 5 * 60_000L) {
            bg.removeCallbacks(powerWatch);
            bg.postDelayed(powerWatch, 1000);
        }
        try {
            IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_SCREEN_OFF);
            ctx.registerReceiver(screen, f);
        } catch (Exception ignored) {
        }
    }

    private long screenOffAt;
    private final android.content.BroadcastReceiver screen = new android.content.BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                screenOffAt = android.os.SystemClock.elapsedRealtime();
                return;
            }
            // risveglio dopo almeno 2 minuti di schermo spento = nuova accensione dell'auto
            if (screenOffAt > 0 && android.os.SystemClock.elapsedRealtime() - screenOffAt > 120_000L && bg != null) {
                long off = android.os.SystemClock.elapsedRealtime() - screenOffAt;
                chosen = 0;
                BootLog.powerOn("risveglio dello schermo dopo " + (off / 60_000) + " min");
                DeepCheck.onPowerOn(ctx, "risveglio dello schermo");   // 0.3.6: diagnostica automatica (una volta per versione)
                onPowerOn("risveglio dello schermo dopo " + (off / 60_000) + " min");
            }
        }
    };

    /** Sospende le letture (launcher non visibile) senza scollegarsi dai servizi. */
    public void pause() {
        running = false;
        if (bg != null) bg.removeCallbacks(loop);
    }

    public void resume() {
        if (bg == null || running) return;
        running = true;
        bg.post(loop);
    }

    public void stop() {
        running = false;
        started = false;
        if (instanceNow == this) instanceNow = null;   // 0.3.6 (come SWI68 1.0.7): un'accensione dopo lo stop aspetta il prossimo client
        try {
            ctx.unregisterReceiver(screen);
        } catch (Exception ignored) {
        }
        if (bg != null) {
            bg.removeCallbacks(loop);
            bg.removeCallbacks(powerWatch);
        }
        radio.stop();
        rui.stop();
        usb.disconnect();
        usb2.disconnect();
        online.disconnect();
        bt.disconnect();
        radioMbs.disconnect();
        remote.disconnect();
    }

    private void post(Runnable r) {
        if (bg != null) bg.post(r);
    }

    private boolean radioMarked;

    /** 0.5.4 (SWI68 1.3.4): lettura della stazione corrente (codice 16) al massimo una volta al secondo. */
    static final long RADIO_CURRENT_MIN_MS = 1000;
    private long radioCurrentReadAt;
    /** 0.5.4 (SWI68 1.3.4): a schermo spento niente letture a ripetizione; si ricontrolla ogni 5 s se si è riacceso. */
    static final long SCREEN_OFF_CHECK_MS = 5_000;

    /** 0.5.4 (SWI68 1.3.4): schermo acceso? In dubbio (errore) sì, come prima. */
    private boolean screenOn() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isInteractive();
        } catch (Throwable e) {
            return true;
        }
    }

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            // 0.5.4 (SWI68 1.3.4): schermo spento = nessuna lettura (solo gli eventi del servizio); si riprende appena si
            // riaccende
            if (!screenOn()) {
                bg.postDelayed(this, SCREEN_OFF_CHECK_MS);
                return;
            }
            poll();
            if (!radioMarked && radio.binder() != null) {
                radioMarked = true;
                BootLog.mark(ctx, "radio", null);
            }
            bg.postDelayed(this, 1000);
        }
    };

    /** Callback generico: ogni cambio di stato/metadati aggiorna subito la UI. */
    private final MediaController.Callback refresh = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            post(MediaClient.this::poll);
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            post(MediaClient.this::poll);
        }
    };

    // ------------------------------------------------------------------------------------------
    // Lettura stato
    // ------------------------------------------------------------------------------------------

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    private static String join(String a, String b) {
        a = nz(a);
        b = nz(b);
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        return a + " · " + b;
    }

    private Browser browserFor(int src) {
        switch (src) {
            case SRC_USB: return usb;
            case SRC_USB2: return usb2;
            case SRC_ONLINE: return online;
            case SRC_BT: return bt;
            case SRC_RADIO: return radioMbs;
            case SRC_CARPLAY:
            case SRC_AAUTO: return remote;
            default: return null;
        }
    }

    /** Riserva: CarPlay / Android Auto dalla sessione media attiva delle app AllGo (0 se nessuna). */
    private int projectionFromSessions() {
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            for (MediaController mc : msm.getActiveSessions(null)) {
                String p = mc.getPackageName();
                if ("com.allgo.app.androidauto".equals(p)) return DEV_AAUTO;
                if ("com.allgo.carplay.service".equals(p)) return DEV_CARPLAY;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private void poll() {
        syncShared();
        State s = new State();

        // CarPlay / Android Auto collegato? 0.3.3 (SWI68 1.0.4 punto E5): fonte principale il servizio AllGo
        // (codice 15); se non risponde, le sessioni media delle app AllGo
        IBinder r = rui.binder();
        String projSrc = "AllGo (codice 15)";
        boolean ruiOk = false;
        if (r != null) {
            try {
                int[] dev = Rpc.call(r, RUI, RUI_ACTIVE_DEVICE, Rpc.NONE, p -> Rpc.readNullable(p, q -> {
                    int session = q.readInt();
                    String name = q.readString();
                    q.readString();
                    q.readString();
                    int type = q.readInt();
                    s.deviceName = nz(name);
                    return new int[]{type, session};
                }));
                s.deviceType = dev == null ? 0 : dev[0];
                ruiOk = true;
                // nel log niente nome del telefono (dato personale)
                Diag.put("carplay.dispositivo", dev == null ? "nessuno" : ("tipo " + dev[0] + ", sessione " + dev[1]));
            } catch (Exception e) {
                Diag.error("carplay", e.toString());
            }
        }
        if (!ruiOk) {
            projSrc = "sessioni media AllGo (servizio AllGo non risponde)";
            s.deviceType = projectionFromSessions();
        }
        Diag.putQuiet("proiezione", "fonte " + projSrc + " · " + (s.deviceType == DEV_AAUTO ? "AA" : s.deviceType == DEV_CARPLAY ? "CarPlay" : "nessuna"));

        // sorgenti disponibili
        s.sources.add(SRC_RADIO);
        s.sources.add(SRC_USB);
        boolean u2 = usb2.isPlaying() || usbPortAvailable("usb2AvailableStatus");
        if (u2) s.sources.add(SRC_USB2);
        if (u2 != usb2Listed) {
            usb2Listed = u2;
            Diag.put("media.usb2", u2 ? "chiavetta nella USB 2: sorgenti separate USB 1 / USB 2" : "nessuna chiavetta nella USB 2");
        }
        s.sources.add(SRC_BT);
        if (online.ready() && onlineAvailable()) s.sources.add(SRC_ONLINE);
        onlinePossible = s.sources.contains(SRC_ONLINE);
        if (s.deviceType == DEV_CARPLAY) s.sources.add(SRC_CARPLAY);
        if (s.deviceType == DEV_AAUTO) s.sources.add(SRC_AAUTO);
        if (radioInsteadOfPhoneAt != 0 && s.deviceType != 0) phoneArrivedLate(s);
        AaConnect.onDevice(ctx, s.deviceType);   // 0.5.8 (SWI68 1.3.7 punto 8C): collegamento del telefono
        // 0.3.7 (SWI68 1.0.8 punto 12): "App in riproduzione", solo con una sessione attiva di un'app non di sistema
        MediaController app = appSession();
        appController = app;
        if (app != null) {
            s.appPkg = app.getPackageName();
            s.appLabel = appLabel(s.appPkg);
            s.sources.add(SRC_APP);
        }
        noteApp(app);

        // sorgente in riproduzione (quella con la sessione in PLAYING)
        int active = 0;
        if (radioMbs.isPlaying()) active = SRC_RADIO;
        else if (usb.isPlaying()) active = SRC_USB;
        else if (usb2.isPlaying()) active = SRC_USB2;
        else if (bt.isPlaying()) active = SRC_BT;
        else if (online.isPlaying()) active = SRC_ONLINE;
        else if (remote.isPlaying() && s.deviceType != 0) active = s.deviceType == DEV_AAUTO ? SRC_AAUTO : SRC_CARPLAY;
        boolean appPlaying = active == 0 && app != null && isPlaying(app);
        if (appPlaying) {
            if (!appWasPlaying && chosen != SRC_APP) chosen = 0;   // l'app ha appena iniziato a suonare: si mostra lei
            active = SRC_APP;
        }
        appWasPlaying = appPlaying;
        Diag.put("media.attiva", sourceName(ctx, active));
        rememberSource(active);
        if (active != studyActive) {   // 0.5.8 (SWI68 1.3.7 punto 9): ora del cambio di sorgente per lo studio della SystemUI
            Studio.audioSource(sourceName(ctx, active));
            MenuRapido.audioSource(sourceName(ctx, active));   // 0.5.8 (SWI69 0.6.9, punto 11C): per dire cosa ha chiuso il pannello rapido
            studyActive = active;
        }
        if (s.deviceType != 0) Diag.put("carplay.riproduzione", remote.stateName());
        // quando il telefono (CarPlay / Android Auto) inizia a suonare diventa la sorgente attiva: i tasti comandano lui
        if ((active == SRC_CARPLAY || active == SRC_AAUTO) && prevActive != active && chosen != active) {
            chosen = active;
            Diag.put("carplay.sorgente", sourceName(ctx, active) + " in riproduzione: diventa la sorgente attiva");
        }
        checkHijack(active);
        if (active != linkSrcLast) {   // 1.0.3 (punto 3): se MG4 Radio non aveva risposto, al cambio di sorgente si riprova
            linkSrcLast = active;
            link.sourceChanged();
        }

        // di default si vede la sorgente in riproduzione, altrimenti la radio
        int shown = chosen != 0 ? chosen : (active != 0 ? active : SRC_RADIO);
        if (!s.sources.contains(shown)) shown = active != 0 && s.sources.contains(active) ? active : SRC_RADIO;
        s.source = shown;
        currentSource = shown;

        try {
            if (shown == SRC_RADIO) fillRadio(s);
            else if (shown == SRC_APP) fillApp(s);
            else fillSession(s, shown);
        } catch (Exception e) {
            Diag.error("media." + sourceName(ctx, shown), e.toString());
        }

        Bundle t = tbt;
        if (t != null && s.deviceType != 0) {
            s.tbtActive = t.getBoolean("IS_TBT_ACTIVE", false);
            s.tbtDistance = (nz(String.valueOf(t.get("DIST_TO_NEXT_JUNCTION"))) + " "
                    + nz(String.valueOf(t.get("DIST_TO_NEXT_JUNCTION_UNIT")))).replace("null", "").trim();
            s.tbtRoad = nz(t.getString("ROAD_AFTER_JUNCTION"));
        }

        last = s;
        if (firstListPending && s.source != 0 && s.source != SRC_RADIO) firstDabList("sorgente diversa dalla radio");   // 0.5.5
        main.post(() -> {
            if (listener != null) listener.onMediaState(s);
        });
    }

    /** USB, Bluetooth, online, CarPlay/AA: tutto dalla sessione media. */
    private void fillSession(State s, int src) {
        Browser b = browserFor(src);
        MediaController c = b == null ? null : b.controller;
        if (c != null) {
            MediaMetadata m = c.getMetadata();
            PlaybackState ps = c.getPlaybackState();
            if (m != null) {
                s.title = nz(m.getString(MediaMetadata.METADATA_KEY_TITLE));
                s.subtitle = join(m.getString(MediaMetadata.METADATA_KEY_ARTIST), m.getString(MediaMetadata.METADATA_KEY_ALBUM));
                if (src == SRC_USB || src == SRC_USB2) {   // 1.0.4 (punto 3): titoli turchi della USB (titolo, artista, album)
                    s.title = turkish(s.title);
                    s.subtitle = turkish(s.subtitle);
                }
                s.durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
                if (src == SRC_BT) {
                    Bitmap art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                    String artFrom = art != null ? "ALBUM_ART" : "";
                    if (art == null) {
                        art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
                        if (art != null) artFrom = "ART";
                    }
                    if (art == null) {
                        art = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                        if (art != null) artFrom = "DISPLAY_ICON";
                    }
                    s.logo = art;
                    btMetaSource = "sessione A2DP/AVRCP del telefono (titolo " + (s.title.isEmpty() ? "assente" : "TITLE")
                            + ", artista " + (nz(m.getString(MediaMetadata.METADATA_KEY_ARTIST)).isEmpty() ? "assente" : "ARTIST")
                            + ", copertina " + (artFrom.isEmpty() ? "assente" : artFrom) + ")";
                }
            }
            if (src == SRC_USB || src == SRC_USB2) usbCover(s, src, c, m, ps);   // 1.0.4 (punto 7)
            if (src == SRC_BT) {
                if (m == null) btMetaSource = "nessun metadato dal telefono";
                Diag.put("media.bt.info", "titolo " + (s.title.isEmpty() ? "no" : "sì") + " · artista "
                        + (m != null && !nz(m.getString(MediaMetadata.METADATA_KEY_ARTIST)).isEmpty() ? "sì" : "no")
                        + " · copertina " + (s.logo != null ? "sì" : "no") + " · fonte " + btMetaSource);
            }
            if (ps != null) {
                s.playing = ps.getState() == PlaybackState.STATE_PLAYING;
                // 0.3.7 (SWI68 1.0.8, issue #46): AA manda la posizione di rado (e a volte velocità 0): avanza da sola
                // 0.6.1 (SWI68 1.4.0, punto 5): e per CarPlay/AA non torna indietro per sbaglio (Spotify su CarPlay tornava a zero)
                long rawPos = position(ps, s.durationMs);
                s.positionMs = (src == SRC_CARPLAY || src == SRC_AAUTO)
                        ? POS.next(src == SRC_CARPLAY ? "CarPlay" : "Android Auto", s.title, s.durationMs, ps, rawPos) : rawPos;
                Diag.put("media." + b.name + ".stato", ps.getState());
            }
        } else if (b != null) {
            Diag.put("media." + b.name + ".stato", "non collegato");
        }
        if ((src == SRC_USB || src == SRC_USB2) && c != null) fillUsbTracks(s, c, c.getPlaybackState());
        switch (src) {
            case SRC_USB:
            case SRC_USB2:
                if (s.title.isEmpty()) s.title = com.mg4.launcher.L.s(R.string.no_track);
                if (s.subtitle.isEmpty()) s.subtitle = com.mg4.launcher.L.s(R.string.plug_usb);
                break;
            case SRC_BT:
                if (s.title.isEmpty()) s.title = com.mg4.launcher.L.s(R.string.bt_music);
                if (s.subtitle.isEmpty()) s.subtitle = com.mg4.launcher.L.s(R.string.bt_start);
                break;
            case SRC_ONLINE:
                if (s.title.isEmpty()) s.title = com.mg4.launcher.L.s(R.string.online_music);
                break;
            case SRC_CARPLAY:
            case SRC_AAUTO:
                fillProjection(s, c);
                if (s.title.isEmpty()) s.title = src == SRC_CARPLAY ? "CarPlay" : "Android Auto";
                if (s.subtitle.isEmpty()) s.subtitle = s.deviceName.isEmpty() ? com.mg4.launcher.L.s(R.string.from_phone) : s.deviceName;
                break;
            default:
                break;
        }
    }

    // ---- 0.3.5 (SWI68 1.0.6, issue #28 e #30): Android Auto / CarPlay tra le sorgenti, titolo, artista, copertina ----

    /**
     * 0.3.7 (SWI68 1.0.8, issue #46): posizione attuale dallo stato della sessione: quella inviata più il tempo passato da
     * allora (se suona), come fa Android. Mai oltre la durata. -1 se non c'è.
     */
    private static long position(PlaybackState ps, long durationMs) {
        long pos = ps.getPosition();
        if (pos < 0) return -1;
        long at = ps.getLastPositionUpdateTime();
        if (ps.getState() == PlaybackState.STATE_PLAYING && at > 0) {
            long el = SystemClock.elapsedRealtime() - at;
            if (el > 0) pos += (long) (el * (ps.getPlaybackSpeed() > 0 ? ps.getPlaybackSpeed() : 1f));
        }
        return durationMs > 0 ? Math.min(pos, durationMs) : pos;
    }

    static final PosGuard POS = new PosGuard();

    /**
     * 0.6.1 (SWI68 1.4.0, punto 5, SWI68 #59 W4DDA): posizione del brano di CarPlay / Android Auto. La barra avanza da sola
     * dall'ultima posizione valida; torna indietro solo se cambia il brano, oppure se la posizione nuova è aggiornata
     * davvero (lastPositionUpdateTime più recente) e diversa di oltre 3 s. Una posizione rimandata a 0 con lo stesso brano
     * in riproduzione non conta (è il ritorno a zero segnalato). Log media.posizione: una riga per brano e una a ogni
     * posizione che torna indietro (sorgente, posizione, durata, velocità, età dell'aggiornamento, stato; nessun titolo).
     */
    static final class PosGuard {
        /** 1.4.3 (punto 4): le regole stanno in {@link TrackClock} (senza Android, provate in tests/). */
        private final TrackClock clock = new TrackClock();
        /** Per le prove: ora finta (elapsedRealtime). */
        java.util.function.LongSupplier testNow;

        private long now() {
            java.util.function.LongSupplier t = testNow;
            return t != null ? t.getAsLong() : android.os.SystemClock.elapsedRealtime();
        }

        synchronized long next(String src, String title, long dur, PlaybackState ps, long raw) {
            float sp = ps.getPlaybackSpeed() > 0 ? ps.getPlaybackSpeed() : 1f;
            boolean play = ps.getState() == PlaybackState.STATE_PLAYING;
            long r = clock.next(src, title, dur, ps.getPosition(), raw, ps.getLastPositionUpdateTime(), sp, play, now(), ps.getState());
            if (clock.log != null) Diag.put("media.posizione", clock.log);
            return r;
        }
    }

    // ---- 0.3.7 (SWI68 1.0.8 punto 12): sorgente "App in riproduzione" ------------------------------------------
    private volatile MediaController appController;
    private int studyActive;   // 0.5.8: sorgente in riproduzione vista l'ultima volta (solo per Studio)
    private boolean appWasPlaying;
    private String appLog = "";
    private final java.util.Map<String, String> appLabels = new java.util.HashMap<>();

    private static boolean isPlaying(MediaController c) {
        try {
            PlaybackState ps = c.getPlaybackState();
            return ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Sessione media attiva di un'app installata dall'utente (non di sistema, non AllGo/SAIC, non nostra): prima quella che suona. */
    private MediaController appSession() {
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            MediaController paused = null;
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            for (MediaController mc : msm.getActiveSessions(null)) {
                String p = mc.getPackageName();
                if (p == null || p.startsWith("com.allgo.") || p.startsWith("com.saicmotor.") || p.startsWith("com.mg4.")) continue;
                android.content.pm.ApplicationInfo ai;
                try {
                    ai = pm.getApplicationInfo(p, 0);
                } catch (Exception e) {
                    continue;
                }
                if ((ai.flags & (android.content.pm.ApplicationInfo.FLAG_SYSTEM | android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0) continue;
                PlaybackState ps = mc.getPlaybackState();
                int st = ps == null ? PlaybackState.STATE_NONE : ps.getState();
                if (st == PlaybackState.STATE_PLAYING) return mc;
                if (paused == null && (st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING) && mc.getMetadata() != null) paused = mc;
            }
            return paused;
        } catch (Throwable e) {
            return null;
        }
    }

    private String appLabel(String pkg) {
        String l = appLabels.get(pkg);
        if (l != null) return l;
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            l = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Exception e) {
            l = pkg;
        }
        appLabels.put(pkg, l);
        return l;
    }

    /** Log media.app: pacchetto e stato della sessione quando cambiano (mai i titoli). */
    private void noteApp(MediaController app) {
        String txt;
        if (app == null) txt = "nessuna app in riproduzione";
        else {
            PlaybackState ps = app.getPlaybackState();
            txt = app.getPackageName() + " · stato " + (ps == null ? "?" : String.valueOf(ps.getState()));
        }
        if (txt.equals(appLog)) return;
        appLog = txt;
        Diag.put("media.app", txt);
    }

    /** Titolo, artista, copertina e posizione dell'app che suona. */
    private void fillApp(State s) {
        MediaController c = appController;
        if (c != null) {
            MediaMetadata m = c.getMetadata();
            PlaybackState ps = c.getPlaybackState();
            if (m != null) {
                s.title = nz(m.getString(MediaMetadata.METADATA_KEY_TITLE));
                s.subtitle = join(m.getString(MediaMetadata.METADATA_KEY_ARTIST), m.getString(MediaMetadata.METADATA_KEY_ALBUM));
                s.durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
                Bitmap a = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (a == null) a = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
                s.logo = a;
            }
            if (ps != null) {
                s.playing = ps.getState() == PlaybackState.STATE_PLAYING;
                s.positionMs = position(ps, s.durationMs);
            }
        }
        if (s.title.isEmpty()) s.title = s.appLabel;
    }

    /** Apre l'app che suona (tocco sulla copertina). */
    public boolean openApp() {
        String pkg = last.appPkg;
        if (pkg.isEmpty()) return false;
        if (!Front.canTakeFront(ctx, "app che suona (tocco)", true)) return false;   // 0.6.1 (SWI68 1.4.0): in R o subito dopo no
        // 0.5.3 (SWI68 1.3.3, blocco 3): con la radio in onda il tocco apre MG4 Radio quando è attiva, altrimenti l'originale
        if (RadioApp.ORIG_PKG.equals(pkg)) {
            RadioApp.open(ctx, () -> {
                try {
                    Intent o = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
                    if (o != null) ctx.startActivity(o.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
                } catch (Exception ignored) {
                }
            });
            return true;
        }
        try {
            Intent i = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ctx.startActivity(i);
            return true;
        } catch (Exception e) {
            Diag.error("media.app", "apertura: " + e.getClass().getSimpleName());
            return false;
        }
    }

    private MediaController.TransportControls appControls() throws RemoteException {
        MediaController c = appController;
        if (c == null) throw new RemoteException("nessuna app in riproduzione");
        return c.getTransportControls();
    }

    /** 0.3.7: schermata di AllGo per CarPlay o Android Auto (stessa dell'apertura a schermo intero). */
    public static android.content.ComponentName projectionComponent(int deviceType) {
        return deviceType == DEV_AAUTO ? new android.content.ComponentName("com.allgo.app.androidauto", "com.allgo.app.androidauto.ProjectionActivity")
                : new android.content.ComponentName("com.allgo.carplay.service", "com.allgo.carplay.service.CarPlayActivity");
    }

    /** Sessione media dell'app AllGo (com.allgo.app.androidauto o com.allgo.carplay.service), null se non c'è. */
    private MediaController allgoSession() {
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            for (MediaController mc : msm.getActiveSessions(null)) {
                String p = mc.getPackageName();
                if ("com.allgo.app.androidauto".equals(p) || "com.allgo.carplay.service".equals(p)) return mc;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * 0.3.9 (SWI68 1.2.0, issue #28): chip AA/CarPlay tra le sorgenti = solo l'audio, nessuna schermata a tutto schermo.
     * Play alla sessione AllGo (o tasto del servizio RemoteUI); dopo 3 s, se non suona, un secondo tentativo con il tasto
     * del servizio. Log media.sorgente con chip ed esito.
     */
    public void projectionAudio(int src) {
        chosen = src;
        String name = sourceName(ctx, src);
        post(() -> {
            String how;
            try {
                MediaController a = allgoSession();
                if (a != null) {
                    a.getTransportControls().play();
                    how = "play alla sessione " + a.getPackageName();
                } else {
                    remotePlay(true);
                    how = "comando remoto play";
                }
            } catch (Exception e) {
                how = "errore " + e.getClass().getSimpleName();
            }
            final String h = how;
            if (bg != null) bg.postDelayed(() -> {
                poll();
                MediaController ag = allgoSession();
                boolean ok = remote.isPlaying() || (ag != null && isPlaying(ag));
                String extra = "";
                if (!ok) {
                    try {
                        remotePlay(true);
                        extra = " · secondo tentativo con il comando remoto";
                    } catch (Exception e) {
                        extra = " · secondo tentativo non riuscito: " + e.getClass().getSimpleName();
                    }
                }
                Diag.put("media.sorgente", "chip " + name + " toccato · solo audio (nessuna schermata aperta) · " + h + " · "
                        + (ok ? "suona dopo 3 s" : "non suona dopo 3 s") + extra);
            }, 3000);
        });
    }

    private String coverUri;
    private Bitmap coverUriBmp;
    private String lastProjStudy;

    /**
     * Titolo e artista: sessione RemoteUI del servizio media; se vuota, la sessione dell'app AllGo. Copertina: si
     * provano tutte le fonti (immagini ALBUM_ART/ART/DISPLAY_ICON, indirizzi *_URI, immagine della voce in coda) delle
     * due sessioni; la prima trovata va in s.logo. Riga media.proiezione per ogni fonte: sì/no e dimensioni, MAI testi.
     */
    private void fillProjection(State s, MediaController remoteC) {
        MediaController a = allgoSession();
        if (s.title.isEmpty() && a != null && a.getMetadata() != null) {
            MediaMetadata m = a.getMetadata();
            s.title = nz(m.getString(MediaMetadata.METADATA_KEY_TITLE));
            s.subtitle = join(m.getString(MediaMetadata.METADATA_KEY_ARTIST), m.getString(MediaMetadata.METADATA_KEY_ALBUM));
            if (s.durationMs <= 0) s.durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
        }
        // 0.3.7 (SWI68 1.0.8, issue #46): senza posizione da RemoteUI si prende quella della sessione AllGo
        if (s.positionMs < 0 && a != null) {
            PlaybackState aps = a.getPlaybackState();
            if (aps != null) s.positionMs = position(aps, s.durationMs);
        }
        StringBuilder st = new StringBuilder(s.deviceType == DEV_AAUTO ? "AA" : "CarPlay");
        st.append(" · titolo ").append(s.title.isEmpty() ? "no" : "sì").append(" · artista ").append(s.subtitle.isEmpty() ? "no" : "sì");
        Bitmap found = null;
        String foundFrom = "";
        // 0.3.6 (issue SWI68 #30, CarPlay senza copertina): oltre a RemoteUI e alla sessione AllGo scelta, tutte le
        // sessioni attive delle app AllGo (CarPlay e Android Auto hanno sessioni diverse). Solo letture.
        java.util.List<Object[]> srcList = new ArrayList<>();
        srcList.add(new Object[]{"RemoteUI", remoteC});
        srcList.add(new Object[]{a == null ? "AllGo" : a.getPackageName(), a});
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            for (MediaController mc : msm.getActiveSessions(null)) {
                String p = mc.getPackageName();
                if (!p.startsWith("com.allgo.")) continue;
                boolean dup = (a != null && mc.getSessionToken().equals(a.getSessionToken()))
                        || (remoteC != null && mc.getSessionToken().equals(remoteC.getSessionToken()));
                if (!dup) srcList.add(new Object[]{p, mc});
            }
        } catch (Throwable ignored) {
        }
        StringBuilder keys = new StringBuilder();
        for (Object[] sc : srcList) {
            String name = (String) sc[0];
            MediaController mc = (MediaController) sc[1];
            if (mc == null) {
                st.append(" | ").append(name).append(": sessione assente");
                continue;
            }
            MediaMetadata m = mc.getMetadata();
            st.append(" | ").append(name).append(':');
            String[] bk = {MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON};
            String[] bn = {"ALBUM_ART", "ART", "DISPLAY_ICON"};
            for (int i = 0; i < bk.length; i++) {
                Bitmap bm = m == null ? null : m.getBitmap(bk[i]);
                st.append(' ').append(bn[i]).append(bm == null ? " no" : " " + bm.getWidth() + "×" + bm.getHeight());
                if (bm != null) keys.append(' ').append(name.replace("com.allgo.", "")).append(':').append(bn[i]).append(' ').append(bm.getWidth()).append('×').append(bm.getHeight());
                if (bm != null && found == null) {
                    found = bm;
                    foundFrom = name + " " + bn[i];
                }
            }
            String[] uk = {MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI};
            String[] un = {"ALBUM_ART_URI", "ART_URI", "DISPLAY_ICON_URI"};
            for (int i = 0; i < uk.length; i++) {
                String u = m == null ? null : m.getString(uk[i]);
                if (u == null || u.isEmpty()) {
                    st.append(' ').append(un[i]).append(" no");
                    continue;
                }
                Bitmap bm = loadUri(u);
                String scheme = u.contains(":") ? u.substring(0, u.indexOf(':')) : "?";
                keys.append(' ').append(name.replace("com.allgo.", "")).append(':').append(un[i]).append('(').append(scheme).append(bm == null ? ", non leggibile)" : ")");
                st.append(' ').append(un[i]).append(" sì (").append(scheme).append(bm == null ? ", non leggibile)" : ", " + bm.getWidth() + "×" + bm.getHeight() + ")");
                if (bm != null && found == null) {
                    found = bm;
                    foundFrom = name + " " + un[i];
                }
            }
            // icona della descrizione dei metadati (alcune sessioni mettono lì la copertina)
            android.media.MediaDescription md = m == null ? null : m.getDescription();
            Bitmap dib = md == null ? null : md.getIconBitmap();
            if (dib == null && md != null && md.getIconUri() != null) dib = loadUri(md.getIconUri().toString());
            st.append(" descrizione ").append(dib == null ? "no" : dib.getWidth() + "×" + dib.getHeight());
            if (dib != null) keys.append(' ').append(name.replace("com.allgo.", "")).append(":descrizione ").append(dib.getWidth()).append('×').append(dib.getHeight());
            if (dib != null && found == null) {
                found = dib;
                foundFrom = name + " descrizione";
            }
            try {
                java.util.List<android.media.session.MediaSession.QueueItem> q = mc.getQueue();
                PlaybackState ps = mc.getPlaybackState();
                long activeId = ps == null ? -1 : ps.getActiveQueueItemId();
                android.media.MediaDescription d = null;
                if (q != null) for (android.media.session.MediaSession.QueueItem it : q) if (it.getQueueId() == activeId) d = it.getDescription();
                if (d == null && q != null && !q.isEmpty()) d = q.get(0).getDescription();
                Bitmap ib = d == null ? null : d.getIconBitmap();
                if (ib == null && d != null && d.getIconUri() != null) ib = loadUri(d.getIconUri().toString());
                st.append(" coda ").append(q == null ? "assente" : q.size() + " voci").append(" immagine ").append(ib == null ? "no" : ib.getWidth() + "×" + ib.getHeight());
                if (ib != null && found == null) {
                    found = ib;
                    foundFrom = name + " coda";
                }
            } catch (Throwable e) {
                st.append(" coda non leggibile");
            }
        }
        s.logo = found;
        st.append(" · copertina mostrata ").append(found == null ? "no (icona AA/CarPlay)" : "sì da " + foundFrom);
        String txt = st.toString();
        if (!txt.equals(lastProjStudy)) {
            lastProjStudy = txt;
            Diag.put("media.proiezione", txt);
        }
        // 0.3.6 (punto 8): media.copertina: sorgente, chiavi arrivate (nomi e misure, mai titoli), esito; solo se cambia
        String cov = (s.deviceType == DEV_AAUTO ? "Android Auto" : "CarPlay") + " · sessioni " + srcList.size() + " · chiavi"
                + (keys.length() == 0 ? " nessuna" : keys) + " · esito " + (found == null ? "nessuna copertina (resta l'icona)" : "mostrata da " + foundFrom);
        if (!cov.equals(lastCover)) {
            lastCover = cov;
            Diag.put("media.copertina", cov);
        }
    }

    // ---- 1.0.4 (punto 7, issue SWI132 #7): copertine della musica USB ------------------------------------------------

    private String usbCoverKey = "", usbCoverFrom = "", usbCoverLog = "";
    private Bitmap usbCoverBmp;
    private final java.util.Set<String> usbWith = new java.util.HashSet<>(), usbWithout = new java.util.HashSet<>();
    private final java.util.Map<String, Integer> usbFromCount = new java.util.TreeMap<>();

    /**
     * Copertina del brano USB in onda, dalla sola sessione media della USB (regole in UsbCover). Gira sul filo di
     * poll(), mai su quello della schermata. Si cerca di nuovo solo al cambio di brano; al cambio la copertina vecchia
     * si toglie subito. Log media.copertina (chiavi, misure, tipo di indirizzo, esito; mai titoli, nomi o percorsi).
     */
    private void usbCover(State s, int src, MediaController c, MediaMetadata m, PlaybackState ps) {
        long qid = ps == null ? -1 : ps.getActiveQueueItemId();
        String key = UsbCover.trackKey(src, qid, m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_TITLE)),
                m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_ALBUM)), m == null ? -1 : m.getLong(MediaMetadata.METADATA_KEY_DURATION))
                + "|" + artSignature(m);   // la copertina può arrivare dopo il titolo: se arriva, si cerca di nuovo
        if (!key.equals(usbCoverKey)) {
            usbCoverKey = key;
            usbCoverBmp = null;   // mai la copertina del brano di prima
            usbCoverFrom = "";
            StringBuilder keys = new StringBuilder();
            Bitmap found = null;
            try {
                String[] bk = {MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON};
                String[] bn = {"ALBUM_ART", "ART", "DISPLAY_ICON"};
                for (int i = 0; i < bk.length && m != null; i++) {
                    Bitmap bm = null;
                    try {
                        bm = m.getBitmap(bk[i]);
                    } catch (Throwable ignored) {
                    }
                    if (bm == null) continue;
                    keys.append(' ').append(bn[i]).append(' ').append(bm.getWidth()).append('×').append(bm.getHeight());
                    if (found == null && (found = fitCover(bm)) != null) usbCoverFrom = bn[i];
                }
                android.media.MediaDescription md = m == null ? null : m.getDescription();
                Bitmap dib = md == null ? null : md.getIconBitmap();
                if (dib != null) {
                    keys.append(" descrizione ").append(dib.getWidth()).append('×').append(dib.getHeight());
                    if (found == null && (found = fitCover(dib)) != null) usbCoverFrom = "descrizione";
                }
                String[] uk = {MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI};
                String[] un = {"ALBUM_ART_URI", "ART_URI", "DISPLAY_ICON_URI"};
                java.util.List<String[]> uris = new java.util.ArrayList<>();
                for (int i = 0; i < uk.length && m != null; i++) uris.add(new String[]{un[i], m.getString(uk[i])});
                if (md != null && md.getIconUri() != null) uris.add(new String[]{"descrizione_URI", md.getIconUri().toString()});
                for (String[] u : uris) {
                    if (u[1] == null || u[1].isEmpty()) continue;
                    String kind = UsbCover.uriKind(u[1]);
                    Bitmap bm = UsbCover.readable(u[1]) ? fitCover(loadUri(u[1])) : null;
                    keys.append(' ').append(u[0]).append(" (").append(kind).append(UsbCover.readable(u[1]) ? bm == null ? ", non leggibile)" : ", leggibile)" : ")");
                    if (found == null && bm != null) {
                        found = bm;
                        usbCoverFrom = u[0];
                    }
                }
                // immagine della voce in onda nella coda della stessa sessione (già letta per l'elenco dei brani)
                if (found == null) {
                    java.util.List<android.media.session.MediaSession.QueueItem> q = null;
                    try {
                        q = c.getQueue();
                    } catch (Throwable ignored) {
                    }
                    android.media.MediaDescription d = null;
                    if (q != null) for (android.media.session.MediaSession.QueueItem it : q) if (it.getQueueId() == qid) d = it.getDescription();
                    Bitmap ib = d == null ? null : d.getIconBitmap();
                    String via = "coda";
                    if (ib == null && d != null && d.getIconUri() != null) {
                        String u = d.getIconUri().toString();
                        keys.append(" coda_URI (").append(UsbCover.uriKind(u)).append(')');
                        ib = UsbCover.readable(u) ? loadUri(u) : null;
                        via = "coda_URI";
                    } else if (ib != null) {
                        keys.append(" coda ").append(ib.getWidth()).append('×').append(ib.getHeight());
                    }
                    if ((found = fitCover(ib)) != null) usbCoverFrom = via;
                }
            } catch (Throwable e) {
                found = null;
                keys.append(" errore ").append(e.getClass().getSimpleName());
            }
            usbCoverBmp = found;
            String n = usbCoverFrom.isEmpty() ? "nessuna" : usbCoverFrom;
            String base = key.substring(0, key.lastIndexOf('|'));   // stesso brano, senza la firma delle chiavi
            if (found != null) {
                usbWithout.remove(base);
                if (usbWith.add(base)) usbFromCount.put(n, usbFromCount.containsKey(n) ? usbFromCount.get(n) + 1 : 1);
            } else if (!usbWith.contains(base)) usbWithout.add(base);
            usbCoverSummary = "✓ brani USB con copertina " + usbWith.size() + " · senza " + usbWithout.size()
                    + (usbFromCount.isEmpty() ? "" : " · fonti " + usbFromCount) + " · ora " + (found != null ? "copertina da " + usbCoverFrom : "icona generica");
            String line = (src == SRC_USB2 ? "USB 2" : "USB") + " · chiavi" + (keys.length() == 0 ? " nessuna" : keys)
                    + " · esito " + (found == null ? "nessuna copertina (resta l'icona; i file della chiavetta non si aprono)"
                    : "mostrata da " + usbCoverFrom + " " + found.getWidth() + "×" + found.getHeight());
            String cmp = line.replaceAll("[0-9]+×[0-9]+", "");   // solo quando cambia l'esito, non le misure
            if (!cmp.equals(usbCoverLog)) {
                usbCoverLog = cmp;
                Diag.put("media.copertina", line);
            }
        }
        s.logo = usbCoverBmp;
    }

    /** Quali chiavi della copertina ci sono nei metadati (solo sì/no), per accorgersi se arrivano dopo il titolo. */
    private static String artSignature(MediaMetadata m) {
        if (m == null) return "";
        StringBuilder b = new StringBuilder();
        try {
            for (String k : new String[]{MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON})
                b.append(m.getBitmap(k) != null ? '1' : '0');
            for (String k : new String[]{MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI})
                b.append(nz(m.getString(k)).isEmpty() ? '0' : '1');
        } catch (Throwable ignored) {
        }
        return b.toString();
    }

    /** Immagine ridotta alla misura in cui si mostra; rotta o enorme = null (resta l'icona), mai un arresto. */
    private static Bitmap fitCover(Bitmap bm) {
        try {
            if (bm == null || bm.isRecycled() || !UsbCover.usable(bm.getWidth(), bm.getHeight())) return null;
            int[] wh = UsbCover.scaled(bm.getWidth(), bm.getHeight());
            return wh[0] == bm.getWidth() && wh[1] == bm.getHeight() ? bm : Bitmap.createScaledBitmap(bm, wh[0], wh[1], true);
        } catch (Throwable e) {
            return null;
        }
    }

    /** verifica.copertinaUsb: brani con e senza copertina in questo avvio, con la fonte usata. */
    public String usbCoverReport() {
        return usbCoverSummary;   // scritta dal filo di poll() (niente letture di insiemi da un altro filo)
    }

    private volatile String usbCoverSummary = "✓ brani USB con copertina 0 · senza 0 · ora nessun brano USB";

    /** Immagine da un indirizzo content://, file:// o android.resource:// (la stessa si tiene in memoria). */
    private String lastCover = "";

    private Bitmap loadUri(String u) {
        if (u.equals(coverUri)) return coverUriBmp;
        Bitmap bm = null;
        // solo indirizzi locali (mai internet); immagine ridotta a circa 512 px per non pesare sulla RAM
        if (u.startsWith("content://") || u.startsWith("file://") || u.startsWith("android.resource://")) {
            android.net.Uri uri = android.net.Uri.parse(u);
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            try (java.io.InputStream in = ctx.getContentResolver().openInputStream(uri)) {
                o.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeStream(in, null, o);
            } catch (Throwable ignored) {
            }
            int sample = 1;
            while (o.outWidth / (sample * 2) >= 512 && o.outHeight / (sample * 2) >= 512) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            try (java.io.InputStream in = ctx.getContentResolver().openInputStream(uri)) {
                bm = android.graphics.BitmapFactory.decodeStream(in, null, o);
            } catch (Throwable ignored) {
            }
        }
        coverUri = u;
        coverUriBmp = bm;
        return bm;
    }

    private final DabLogoGate dabGate = new DabLogoGate();
    private String dabGateLogged = "";

    /** Radio: sessione RadioMBService (nome, testo, logo DAB, stato) + frequenza da IRadioManager. */
    private void fillRadio(State s) {
        MediaController c = radioMbs.controller;
        MediaMetadata m = c == null ? null : c.getMetadata();
        PlaybackState ps = c == null ? null : c.getPlaybackState();
        String author = m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_AUTHOR));
        String title = m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_TITLE));
        String artist = m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_ARTIST));
        Bitmap art = m == null ? null : m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        s.playing = ps != null && ps.getState() == PlaybackState.STATE_PLAYING;

        // stazione FM/AM corrente (frequenza) dal servizio radio.
        // 0.5.4 (SWI68 1.3.4, meno chiamate alla radio): poll() gira ogni secondo e in più a ogni avviso del servizio e
        // della sessione, quindi la lettura (codice 16) partiva anche più volte al secondo. Ora al massimo una al secondo,
        // solo con il launcher in uso (running) e lo schermo acceso; altrimenti si tiene l'ultima letta.
        IBinder b = radio.binder();
        long nowCur = SystemClock.uptimeMillis();
        // 1.0.5: per la levetta si legge subito (leverRead), anche con un'altra app davanti: serve la stazione di adesso
        boolean force = leverRead;
        leverRead = false;
        if (b != null && (force || running && nowCur - radioCurrentReadAt >= RADIO_CURRENT_MIN_MS && screenOn())) {
            radioCurrentReadAt = nowCur;
            try {
                Station cur = Rpc.call(b, RAD, RAD_CURRENT, Rpc.NONE, p -> Rpc.readNullable(p, MediaClient::readRadioStation));
                if (cur != null) fmCurrent = cur;
            } catch (Exception e) {
                Diag.error("radio.corrente", e.toString());
            }
        }

        // la sessione radio mette "DAB" come autore per il DAB; per FM/AM nessun autore
        int band;
        if ("DAB".equalsIgnoreCase(author)) band = BAND_DAB;
        else if (m != null) band = fmCurrent != null && fmCurrent.band == BAND_AM ? BAND_AM : BAND_FM;
        else band = bandFromCallback >= 0 ? bandFromCallback : BAND_FM;
        s.radioBand = band;

        if (band == BAND_DAB) {
            Station d = currentDab(title);
            String name = !title.isEmpty() ? title : d != null ? d.name : "";
            s.title = name;
            s.radioFreq = "DAB";
            s.radioUnit = d != null ? d.ensemble : "";
            s.subtitle = !artist.isEmpty() ? artist : nz(dabText);
            s.stationKey = StationLogos.key(BAND_DAB, d != null ? d.sid : 0, 0, name);
            s.radioSid = d != null ? d.sid : 0;
            // 1.0.2 (aggiunta J): niente loghi ereditati. Al cambio di stazione la sessione radio può tenere per un po'
            // l'immagine della stazione di prima: la stessa immagine con un'altra stazione non si usa e non si salva.
            int artId = artHash(art);
            if (LogoMatch.inherited(artKey, artIdLast, s.stationKey, artId)) {
                if (!s.stationKey.equals(artInheritedLogged)) {
                    artInheritedLogged = s.stationKey;
                    Diag.put("loghi.ereditato", "immagine della stazione precedente ignorata per " + name);
                }
                art = null;
            } else if (art != null) {
                artKey = s.stationKey;
                artIdLast = artId;
            }
            // 1.0.3 (punto 2, SWI68 #81): si salva solo se sicuro: stazione con SId, non cambiata mentre arrivava e stessa
            // immagine letta due volte di fila (al posto del «segnale buono», che il servizio radio non dà). L'immagine si
            // mostra comunque; si scarta solo il salvataggio
            if (art != null) {
                if (dabGate.offer(s.stationKey, s.radioSid, artId, SystemClock.uptimeMillis())) {
                    logos.put(s.stationKey, name, art);   // 0.5.3: anche in MG4/loghi/_stazioni se il pacchetto non ha il logo
                    Diag.putQuiet("loghi.dab", "salvato il logo trasmesso da " + name + " (due letture uguali, SId noto)");
                } else if (!dabGate.lastReason.isEmpty() && !dabGate.lastReason.equals(dabGateLogged)) {
                    dabGateLogged = dabGate.lastReason;
                    Diag.putQuiet("loghi.dab", "logo trasmesso non salvato (" + dabGate.lastReason + ")");
                }
            }
            s.logo = art != null ? art : logos.get(s.stationKey, name);
        } else {
            Station f = fmCurrent;
            int khz = f != null ? f.khz : 0;
            String name = !title.isEmpty() ? title : f != null ? f.name : "";
            if (band == BAND_AM) {
                s.radioFreq = khz > 0 ? String.valueOf(khz) : "";
                s.radioUnit = "kHz";
            } else {
                s.radioFreq = khz > 0 ? String.format(com.mg4.launcher.L.locale(), "%.1f", khz / 1000f) : "";
                s.radioUnit = "MHz";
            }
            // per l'FM la sessione usa il nome RDS come titolo; se è solo la frequenza non è un nome
            s.title = name.matches("[0-9.,\\s]*(MHz|kHz)?") ? "" : name;
            s.subtitle = artist;
            s.stationKey = StationLogos.key(band, 0, khz, s.title);
            s.logo = logos.get(s.stationKey, s.title);
            s.radioKhz = khz;
            if (band == BAND_FM && khz > 0) rememberFm(khz, s.title);
        }
        // elenco delle stazioni della banda in onda
        List<Station> list = band == BAND_DAB ? dabList : fmList;
        String from = band == BAND_DAB ? dabListFrom : fmListFrom;
        // 0.3.2 (punto 7): elenco vuoto → preferiti della stessa banda. 0.3.5 (punto 17): fonti a confronto (elenco del
        // servizio/salvato, stazioni DAB ascoltate come la SWI69 EH32, preferiti): si usa quella che dà più stazioni
        List<Station> fb = new ArrayList<>();
        for (Station st : favorites) if ((st.band == BAND_DAB) == (band == BAND_DAB)) fb.add(st);
        int nList = list.size();
        if (fb.size() > nList) {
            list = fb;
            from = nList == 0 ? "preferiti (elenco vuoto)" : "preferiti (più stazioni dell'elenco: " + fb.size() + " contro " + nList + ")";
        }
        String cmp = (band == BAND_DAB ? "DAB" : "FM") + " · " + (band == BAND_DAB ? dabListFrom : fmListFrom) + " " + nList
                + " · preferiti " + fb.size() + " → scelta " + from;
        if (!cmp.equals(sourcesNote)) {
            sourcesNote = cmp;
            Diag.put("radio.elenco.fonti", cmp);
        }
        for (Station st : list) {
            if (st.key.isEmpty()) st.key = StationLogos.key(st.band, st.sid, st.khz, st.name);
            if (st.logo == null) st.logo = logos.get(st.key, st.name);
        }
        s.stations = list;
        noteList(band, from, list.size());
        scanTimeouts();
        s.scanning = scanning;
        s.scanFailures = scanFailures;
        Diag.put("radio.corrente", "banda " + band + ", " + s.radioFreq + " " + s.radioUnit + ", " + s.title
                + (ps != null ? " (stato " + ps.getState() + ")" : ""));

        List<Station> fav = favorites;
        for (Station st : fav) {
            if (st.logo == null) st.logo = logos.get(st.key, st.name);
            if (st.key.equals(s.stationKey)) s.stationIsFavorite = true;
        }
        s.favorites = fav;
        // 1.0.3 (punto 3): con MG4 Radio collegata stazione, nome, testo, preferite e loghi arrivano da lei (rilettura ogni
        // 30 s solo con la radio a schermo: launcher in uso e schermo acceso)
        link.tick(running && screenOn());
        if (link.active()) applyLink(s);
        if (s.title.isEmpty()) s.title = s.radioFreq.isEmpty() ? com.mg4.launcher.L.s(R.string.src_radio) : s.radioFreq + " " + s.radioUnit;
    }

    // ---- 1.0.3 (punto 3): collegamento con MG4 Radio ----------------------------------------------------------------
    private final RadioLink link;
    private int linkSrcLast = -1;

    /** true se la radio del launcher arriva da MG4 Radio (contratto 1). */
    public boolean radioLinkActive() {
        return link.active();
    }

    /** Stato di MG4 Radio sopra quello letto dal servizio radio (la fonte è lei). */
    private void applyLink(State s) {
        RadioLink.Snapshot r = link.state();
        if (r == null) return;
        boolean dab = "DAB".equalsIgnoreCase(r.banda);
        if (!r.banda.isEmpty()) {
            s.radioBand = dab ? BAND_DAB : BAND_FM;
            if (dab) {
                s.radioFreq = "DAB";
                s.radioSid = r.sid;
                s.radioKhz = 0;
            } else {
                s.radioKhz = r.frequenza;
                s.radioFreq = RadioLinkLogic.freqText(r.frequenza, new java.text.DecimalFormatSymbols(com.mg4.launcher.L.locale()).getDecimalSeparator());
                s.radioUnit = "MHz";
                s.radioSid = 0;
            }
            s.title = r.nome;
            s.subtitle = r.testo;
            s.stationKey = StationLogos.key(s.radioBand, dab ? r.sid : 0, dab ? 0 : r.frequenza, r.nome);
            s.logo = r.logoBmp != null ? r.logoBmp : s.logo;
        }
        s.playing = r.playing;
        java.util.List<Station> fav = new ArrayList<>();
        boolean curFav = false;
        for (RadioLink.Fav f : link.favorites()) {
            Station st = new Station();
            boolean fd = "DAB".equalsIgnoreCase(f.banda);
            st.band = fd ? BAND_DAB : BAND_FM;
            st.khz = fd ? 0 : f.frequenza;
            st.sid = f.sid;
            st.eid = (int) f.eid;
            st.index = f.indice;
            st.channel = f.canale;
            st.name = f.nome;
            st.key = StationLogos.key(st.band, fd ? f.sid : 0, st.khz, f.nome);
            st.logo = f.logoBmp != null ? f.logoBmp : logos.get(st.key, st.name);
            if (st.key.equals(s.stationKey)) curFav = true;
            fav.add(st);
        }
        s.favorites = fav;
        s.stationIsFavorite = r.preferita || curFav;
    }

    /** Comando a MG4 Radio se la radio è collegata e in onda nel launcher. true = mandato a lei. */
    private boolean toLink(String cmd, Station st, String from) {
        if (!link.active() || last.source != SRC_RADIO) return false;
        boolean ok;
        if (st != null) ok = link.command("sintonizza", st.band == BAND_DAB ? "DAB" : "FM", st.khz, st.sid, from);
        else ok = link.command(cmd, null, 0, 0, from);
        if (ok) {
            markRadioByUser();
            Handler h = bg;
            if (h != null) h.postDelayed(this::poll, 600);
        }
        return ok;
    }

    /** Stazione DAB in onda: dal callback, oppure cercata per nome nell'elenco DAB. */
    private Station currentDab(String name) {
        Station d = dabCurrent;
        if (d != null && (name.isEmpty() || d.name.equalsIgnoreCase(name))) return d;
        for (Station x : dabList) if (x.name.equalsIgnoreCase(name)) return x;
        return d;
    }

    /** RadioStation: canale (kHz), sottocanale, banda, RadioRds (Parcelable o null). */
    private static Station readRadioStation(Parcel p) {
        Station st = new Station();
        st.khz = p.readInt();
        p.readInt();                               // sottocanale
        st.band = p.readInt();
        String cls = p.readString();               // writeParcelable: nome della classe, null se assente
        if (cls != null) {
            st.name = rdsName(nz(p.readString()));   // programService (nome RDS); 0.3.7: byte RDS letti come UTF-16

            p.readString();                        // artista
            p.readString();                        // titolo
        }
        return st;
    }

    /**
     * 0.3.7 (SWI68 1.0.8 punto 16): nomi RDS illeggibili come "〱‶䵋䱅": il servizio radio ha letto i byte RDS come UTF-16.
     * Si ricostruiscono i byte (prima il byte basso, poi l'alto: "〱‶䵋䱅" → "106 KMEL") e si leggono come Latin-1. Se il
     * risultato non è testo leggibile il nome resta vuoto: si mostra la frequenza e non si cerca il logo con quel nome.
     */
    static String rdsName(String name) {
        if (name == null || name.isEmpty()) return "";
        boolean wide = false;
        for (int i = 0; i < name.length(); i++) if (name.charAt(i) >= 0x2000) wide = true;
        if (!wide) return name;
        StringBuilder sb = new StringBuilder(name.length() * 2);
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (ch < 0x2000 && ch >= 0x20) {   // carattere già normale in mezzo al nome
                sb.append(ch);
                continue;
            }
            int lo = ch & 0xFF, hi = (ch >> 8) & 0xFF;
            if (lo != 0) sb.append((char) lo);
            if (hi != 0) sb.append((char) hi);
        }
        String out = sb.toString().replaceAll("^ +| +$", "");
        if (out.isEmpty()) return "";
        for (int i = 0; i < out.length(); i++) {
            char ch = out.charAt(i);
            boolean ok = ch >= 0x20 && ch <= 0x7E || ch >= 0xC0 && ch <= 0xFF;
            if (!ok) return "";
        }
        return out;
    }

    /** RadioDabStation (ordine di writeToParcel). */
    private static Station readDabStation(Parcel p) {
        Station st = new Station();
        st.band = BAND_DAB;
        st.pty = p.readInt();
        st.name = nz(p.readString());
        st.sid = p.readLong();
        st.ensemble = nz(p.readString());
        st.eid = p.readInt();
        st.index = p.readInt();
        st.type = p.readInt();
        st.channel = p.readInt();
        return st;
    }

    private static void writeDabStation(Parcel p, Station st) {
        p.writeInt(1);                             // non null
        p.writeInt(st.pty);
        p.writeString(st.name);
        p.writeLong(st.sid);
        p.writeString(st.ensemble);
        p.writeInt(st.eid);
        p.writeInt(st.index);
        p.writeInt(st.type);
        p.writeInt(st.channel);
    }

    // ---- callback dal servizio radio (stazione, banda, DAB) ---------------------------------

    private final Binder radioCallback = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(RAD_CB);
                return true;
            }
            try {
                data.enforceInterface(RAD_CB);
                if (code == 1) {                   // onRadioStationChanged(RadioStation)
                    if (data.readInt() != 0) {
                        fmCurrent = readRadioStation(data);
                        radioCurrentAt = SystemClock.uptimeMillis();
                    }
                } else if (code == 4) {            // onScanStarted(int banda)
                    // 0.5.7: la risposta arriva; i tempi restano quelli della richiesta (prima 120 s da qui)
                    int band = data.readInt();
                    scanStartedSeen = true;
                    Station fc = fmCurrent;
                    scanStartKhz = fc != null && fc.khz > 0 ? fc.khz : walkOrig;   // stazione di partenza (letta alla richiesta)
                    scanStartedAt = SystemClock.uptimeMillis();
                    // ricerca avviata da altri (app Radio di serie): sulla R43 con DAB l'elenco non arriva mai, quindi la
                    // home non mostra "Ricerca…" né l'avviso; solo la riga nel log
                    Diag.put("radio.ricerca", "avviata (callback del servizio), banda " + band + (scanning ? "" : " · non chiesta dal launcher"));
                } else if (code == 5) {            // onScanFinished(int banda, List<RadioStation>)
                    int band = data.readInt();
                    int n = data.readInt();
                    List<Station> found = new ArrayList<>();
                    for (int i = 0; i < n && i < 200; i++) if (data.readInt() != 0) found.add(readRadioStation(data));
                    boolean wasOurs = scanning;
                    if (!found.isEmpty() && band != BAND_DAB) {
                        mergeFm(found, true);
                        fmListFrom = "servizio radio (ricerca)";
                    }
                    // 0.5.7: sulla R43 il servizio manda l'elenco solo con la ricerca "esterna" (auto senza DAB, isOuterRadio);
                    // se la ricerca si interrompe (una sintonia, un'altra sorgente) manda null (n = -1)
                    if (n < 0) {
                        boolean byTune = SystemClock.uptimeMillis() - tuneAt < 3000;
                        scanEnd(!byTune && wasOurs ? 0 : -1, "interrotta: il servizio non ha mandato l'elenco"
                                + (byTune ? " (una stazione sintonizzata durante la ricerca)" : ""), wasOurs && !byTune);
                    } else {
                        scanEnd(found.isEmpty() ? 0 : 1, "finita con " + found.size() + " stazioni, banda " + band
                                + " (elenco mandato dal servizio)", wasOurs && found.isEmpty());
                    }
                    radioListWhy = "evento del servizio: ricerca finita" + askedBy();   // 0.5.5
                    if (band != BAND_DAB) LogoPacks.noteStations(BAND_FM, found);
                } else if (code == 3) {            // onRadioBandChanged(int)
                    bandFromCallback = data.readInt();
                    Diag.put("radio.banda", bandFromCallback);
                } else if (code == 9) {            // onSearchFinished(int frequenza): stazione trovata con la ricerca avanti/indietro
                    int khz = data.readInt();
                    if (khz > 60000 && khz < 120000) {
                        rememberFm(khz, "", true);
                        fmListFrom = "stazioni trovate e ascoltate";
                    }
                } else if (code == 19) {           // onRdsMainInfoChanged(char[] nome, int frequenza)
                    char[] ps = data.createCharArray();
                    int khz = data.readInt();
                    String name = ps == null ? "" : new String(ps).trim();
                    if (khz > 60000 && khz < 120000 && !name.isEmpty()) {
                        rememberFm(khz, name, false);
                        fmListFrom = "stazioni trovate e ascoltate";
                    }
                } else if (code == 7) {            // onInnerScanFinished(int banda): l'app Radio ha aggiornato il suo elenco
                    Diag.put("radio.ricerca", "ricerca interna finita, banda " + data.readInt() + " (l'elenco resta dentro l'app Radio)");
                }
            } catch (Exception e) {
                Diag.error("radio.callback", e.toString());
            }
            if (reply != null) reply.writeNoException();
            if (code == 1 || code == 3 || code == 4 || code == 5 || code == 9 || code == 19) post(MediaClient.this::poll);   // non per segnale, RDS…
            return true;
        }
    };

    private final Binder dabCallback = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(DAB_CB);
                return true;
            }
            try {
                data.enforceInterface(DAB_CB);
                if (code == 2) {                   // notifyDabStationListInfoChanged(List<RadioDabStation>)
                    int n = data.readInt();
                    List<Station> out = new ArrayList<>();
                    for (int i = 0; i < n && i < 300; i++) if (data.readInt() != 0) out.add(readDabStation(data));
                    if (!out.isEmpty()) {
                        java.util.Collections.sort(out, (x, y) -> x.name.compareToIgnoreCase(y.name));
                        dabList = out;
                        dabListFrom = "servizio radio (elenco DAB)";
                        saveDab(out);
                    }
                    Diag.put("radio.dab.elenco", out.size() + " stazioni");
                    radioListWhy = "evento del servizio: elenco DAB" + askedBy();   // 0.5.5
                    if (scanning && scanBand == BAND_DAB) scanEnd(out.isEmpty() ? 0 : 1, "finita con " + out.size() + " stazioni DAB (elenco del servizio)", out.isEmpty());
                    // paese RDS dalle stazioni DAB (conferma o corregge il paese automatico dei loghi)
                    LogoPacks.noteStations(BAND_DAB, out);
                } else if (code == 3) {            // notifyDabMainInfoChanged(RadioDabStation)
                    if (data.readInt() != 0) {
                        dabCurrent = readDabStation(data);
                        rememberDab(dabCurrent);
                        bandFromCallback = BAND_DAB;
                    }
                } else if (code == 4) {            // notifyDabDLSChanged(char[])
                    char[] t = data.createCharArray();
                    dabText = t == null ? "" : new String(t).trim();
                }
            } catch (Exception e) {
                Diag.error("radio.dab.callback", e.toString());
            }
            if (reply != null) reply.writeNoException();
            if (code == 2 || code == 3) {
                dabEventAt = SystemClock.uptimeMillis();   // 0.4.9: il servizio radio ha dati DAB veri (sintonizzatore attivo)
                post(MediaClient.this::poll);
            }
            return true;
        }
    };

    private volatile IBinder callbacksFor;

    private void registerRadioCallbacks() {
        IBinder b = radio.binder();
        if (b == null) return;
        radioLinkedAt = SystemClock.uptimeMillis();   // 0.4.9: da qui contano le risposte del sintonizzatore
        try {
            Rpc.call(b, RAD, RAD_ADD_CB, p -> p.writeStrongBinder(radioCallback));
            callbacksFor = b;
            Diag.put("radio.callback", "registrato");
        } catch (Exception e) {
            Diag.error("radio.callback.registra", e.toString());
        }
        try {
            Rpc.call(b, RAD, RAD_ADD_DAB_CB, p -> p.writeStrongBinder(dabCallback));
        } catch (Exception e) {
            Diag.error("radio.dab.registra", e.toString());
        }
        // 0.5.5 (SWI69 0.6.5): niente più richiesta dell'elenco DAB a ogni collegamento. Sulla R43 queryDabStationList
        // (codice 46) è la ricerca del sintonizzatore (RadioService -> DabRadioStationManager -> DabTuner; nell'app Radio di
        // serie la chiamano solo openDab e il tasto btn_dab_scan) e con la radio in onda passa per le altre stazioni
        // dell'ensemble. Si chiede solo se il launcher non ha nessun elenco e la radio non è in onda (firstDabList).
        firstDabList("collegamento al servizio radio");
    }

    /** 0.5.5 (SWI69 0.6.5): chi ha chiesto l'ultimo elenco/ricerca al servizio ("" = nessuno: evento arrivato da solo). */
    private volatile String lastAsk = "";

    private String askedBy() {
        String a = lastAsk;
        lastAsk = "";
        return a.isEmpty() ? " (non chiesto dal launcher)" : " (chiesto da: " + a + ")";
    }

    /** 0.5.5: in attesa del primo elenco DAB finché la radio non è sorgente in onda. */
    private volatile boolean firstListPending;

    /**
     * 0.5.5 (SWI69 0.6.5): primo elenco DAB (launcher senza elenco DAB, neanche nella cartella comune). Si chiede al
     * servizio solo con una sorgente diversa dalla radio in onda; con la radio in onda (o sorgente non ancora letta) si
     * aspetta, e lo si chiede da poll appena la sorgente non è la radio. Una volta sola.
     */
    private void firstDabList(String why) {
        if (!dabList.isEmpty()) {
            firstListPending = false;
            Diag.put("radio.elenco.primo", "non serve: " + dabList.size() + " stazioni DAB già note (" + (sharedOn ? "cartella comune" : "launcher") + ")");
            return;
        }
        State st = last;
        if (st.source == 0 || st.source == SRC_RADIO) {
            firstListPending = true;
            Diag.put("radio.elenco.primo", "rimandato: " + (st.source == 0 ? "sorgente non ancora letta" : "radio in onda") + " (" + why + ")");
            return;
        }
        firstListPending = false;
        IBinder b = radio.binder();
        if (b == null) return;
        try {
            radioListWhy = "primo elenco (radio non in onda)";
            lastAsk = "primo elenco, radio non in onda";
            Rpc.call(b, RAD, RAD_DAB_QUERY_LIST, Rpc.NONE);
            Diag.put("radio.elenco.primo", "chiesto al servizio: nessun elenco DAB e radio non in onda (" + why + ")");
        } catch (Exception e) {
            Diag.error("radio.elenco.primo", e.getClass().getSimpleName());
        }
    }

    // ------------------------------------------------------------------------------------------
    // Comandi
    // ------------------------------------------------------------------------------------------

    /** Passa alla sorgente precedente/successiva e la avvia. */
    public void cycleSource(int dir) {
        State s = last;
        List<Integer> list = s.sources;
        if (list.isEmpty()) return;
        int i = list.indexOf(s.source);
        int next = list.get(((i < 0 ? 0 : i) + dir + list.size()) % list.size());
        selectSource(next);
    }

    /** Mostra la sorgente e la avvia (play sulla sua sessione, come fa la home originale). */
    // --- musica online: funziona solo se l'auto ha la funzione attiva (come l'app Media originale) ---
    private static final String FEATURE_URI = "content://com.saicmotor.caradapter.featureprovider/feature/key/";
    private static final String FEATURE_ONLINE = "media_Onlinemusic___";
    private volatile String onlineFeature;      // valore della configurazione, null = non ancora letto / non leggibile
    private volatile boolean onlineFeatureRead;
    private volatile boolean onlineFailed;      // toccata ma non è partita: nascosta fino al riavvio del launcher

    /** "0" = funzione assente sull'auto: il servizio esiste ma non riproduce nulla, quindi il pulsante non si mostra. */
    /** 0.3.3: la musica Online di solito non c'è: l'opzione si mostra solo se la sorgente è comparsa. */
    public static volatile boolean onlinePossible;

    private boolean onlineAvailable() {
        if (!onlineFeatureRead) {
            onlineFeatureRead = true;
            try (android.database.Cursor q = ctx.getContentResolver().query(
                    android.net.Uri.parse(FEATURE_URI + FEATURE_ONLINE), null, null, null, null)) {
                if (q != null && q.moveToNext()) onlineFeature = q.getString(0);
            } catch (Throwable e) {
                Diag.error("media.online.funzione", e.toString());
            }
            Diag.put("media.online.funzione", onlineFeature == null ? "non leggibile" : onlineFeature + (("0".equals(onlineFeature)) ? " (assente)" : ""));
        }
        if (onlineFailed) return false;
        return !"0".equals(onlineFeature);
    }

    public void selectSource(int src) {
        chosen = src;
        if (src == SRC_RADIO) markRadioByUser();
        post(() -> {
            try {
                if (src == SRC_RADIO) {
                    // 0.3.1 (punti 4 e 10): la radio si avvia davvero (sessione radio dell'auto, ultima stazione), con nuovi
                    // tentativi a 1, 2 e 4 s se il servizio non è ancora pronto
                    startRadio("scelta Radio", 0);
                } else if (src == SRC_CARPLAY || src == SRC_AAUTO) {
                    remotePlay(true);
                } else if (src == SRC_APP) {
                    appControls().play();
                } else {
                    Browser b = browserFor(src);
                    MediaController.TransportControls tc = b == null ? null : b.controls();
                    // Bluetooth: come l'app Media originale, prima si chiede all'auto la sorgente audio Bluetooth
                    // (fuoco audio con key_car_source_type = 5), altrimenti l'auto resta sulla radio
                    if (src == SRC_BT) requestBtSource();
                    if (tc != null) tc.play();
                    else Diag.put("media.avvio", sourceName(ctx, src) + ": sessione non collegata");
                    if (src == SRC_BT) checkBtStarted(tc != null, 1);
                    if (src == SRC_ONLINE) {
                        // se dopo qualche secondo non è partita, la funzione non c'è: si torna alla radio e si nasconde
                        bg.postDelayed(() -> {
                            if (!online.isPlaying()) {
                                onlineFailed = true;
                                Diag.put("media.online", "non parte: nascosta");
                                if (chosen == SRC_ONLINE) chosen = SRC_RADIO;
                                poll();
                            }
                        }, 6000);
                    }
                }
            } catch (Exception e) {
                Diag.error("media.avvio " + sourceName(ctx, src), e.toString());
            }
            poll();
        });
    }

    // --- Bluetooth: sorgente audio dell'auto, come l'app Media originale (com.saicmotor.media) ------------

    private android.media.AudioFocusRequest btFocus;

    /** Fuoco audio con la sorgente Bluetooth (AudioAttributes con bundle key_car_source_type = 5). */
    private void requestBtSource() {
        try {
            android.media.AudioManager am = (android.media.AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            android.os.Bundle b = new android.os.Bundle();
            b.putInt("key_car_source_type", 5);
            android.media.AudioAttributes.Builder ab = new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA);
            // addBundle è un'API di sistema (firma platform): si chiama per riflessione
            ab.getClass().getMethod("addBundle", android.os.Bundle.class).invoke(ab, b);
            if (btFocus != null) am.abandonAudioFocusRequest(btFocus);
            btFocus = new android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(ab.build())
                    .setWillPauseWhenDucked(false)
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener(fc -> {
                        if (fc == android.media.AudioManager.AUDIOFOCUS_LOSS && btFocus != null) {
                            try {
                                am.abandonAudioFocusRequest(btFocus);
                            } catch (Exception ignored) {
                            }
                            btFocus = null;
                        }
                    })
                    .build();
            int r = am.requestAudioFocus(btFocus);
            Diag.put("media.bt.sorgente", "richiesta sorgente Bluetooth: " + (r == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED ? "concessa"
                    : r == android.media.AudioManager.AUDIOFOCUS_REQUEST_DELAYED ? "in attesa" : "rifiutata"));
        } catch (Throwable e) {
            Diag.put("media.bt.sorgente", "errore " + e.getClass().getSimpleName());
        }
    }

    /**
     * Esito dopo 3 secondi: se il Bluetooth non è partito si ripiega sull'app Media originale (pagina Bluetooth),
     * che fa partire la musica come quando si sceglie la sorgente lì.
     */
    private void checkBtStarted(boolean sent, int attempt) {
        bg.postDelayed(() -> {
            boolean playing = bt.isPlaying();
            if (playing) {
                Diag.put("media.bt.esito", "partito (tentativo " + attempt + ")");
                return;
            }
            if (chosen != SRC_BT) return;   // nel frattempo l'utente ha scelto un'altra sorgente
            // 0.3.1 (punto 10c): spesso al primo colpo la richiesta della sorgente arriva prima che il Bluetooth sia pronto:
            // si riprova (sorgente + play, sessione ricollegata se serve) prima di aprire la pagina Bluetooth dell'app Media
            if (attempt < 3) {
                if (!bt.ready()) bt.retry(200);
                requestBtSource();
                MediaController.TransportControls tc = bt.controls();
                if (tc != null) tc.play();
                Diag.put("media.bt.esito", "non partito al tentativo " + attempt + ": riprovo" + (tc == null ? " (sessione non collegata)" : ""));
                checkBtStarted(tc != null, attempt + 1);
                return;
            }
            Diag.put("media.bt.esito", "non partito dopo " + attempt + " tentativi" + (sent ? "" : " (sessione non collegata)") + ": apro la pagina Bluetooth dell'app Media");
            if (!Front.canTakeFront(ctx, "pagina Bluetooth dell'app Media (Bluetooth non partito)", false)) {   // 0.6.1 (SWI68 1.4.0)
                poll();
                return;
            }
            try {
                Intent i = new Intent(Intent.ACTION_MAIN)
                        .setComponent(new android.content.ComponentName(com.mg4.launcher.apps.MgApps.MEDIA_PKG, com.mg4.launcher.apps.MgApps.MEDIA_CLS))
                        .putExtra("type", 2)   // MainActivity dell'app Media: type 2 = pagina Bluetooth
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
            } catch (Exception e) {
                Diag.error("media.bt.app", e.toString());
            }
            poll();
        }, attempt == 1 ? 1500 : 2000);
    }

    // ---- 0.3.1: avvio vero della radio, con nuovi tentativi (punti 4 e 10b) --------------------------

    private static final long[] RADIO_RETRY_MS = {1000, 2000, 4000};
    /** 0.3.3 (SWI68 1.0.4 punto C1): all'accensione controlli per circa 49 s (1+2+3+5+8+10+10+10). */
    /**
     * 0.3.7 (SWI68 1.0.8 punto 10): invece di 8 controlli a tempo fisso, 2 vicini e poi si aspetta che la radio sia
     * pronta (servizio collegato, sessione pronta e stazione corrente o elenco delle stazioni arrivato), fino a 4 giri.
     */
    private static final long[] RADIO_RESUME_MS = {2000, 3000};
    private static final long RADIO_READY_MAX_MS = 60_000;
    private volatile int radioRun;   // il tentativo più recente vince sui precedenti
    private volatile boolean radioPowerOn;
    private long[] radioWaits = RADIO_RETRY_MS;
    private long radioStartAt, radioReadyWaited;

    /**
     * 0.3.3: all'accensione il sintonizzatore può non essere ancora pronto. Prima si aspetta che il servizio radio sia
     * collegato e la sua sessione pronta (fino a 20 s, controllo ogni secondo), poi si avvia con i controlli lunghi.
     * Se nel frattempo l'utente sceglie un'altra sorgente la ripresa si ferma. Log radio.pronta e radio.tentativi.
     */
    private static final int RADIO_EXTRA_ROUNDS = 4;
    private static final long RADIO_ROUND_MAX_WAIT_MS = 60_000;
    private int radioRound;

    /** 0.3.5: attesa tra due giri: si riparte appena il servizio radio e la sua sessione sono pronti, al massimo dopo 60 s. */
    private void waitRadioRound(long since, int run, String why) {
        if (run != radioRun || chosen != SRC_RADIO) {
            Diag.put("radio.tentativi", "avvio RADIO: giro annullato, l'utente ha scelto un'altra sorgente");
            radioRound = 0;
            return;
        }
        long waited = SystemClock.uptimeMillis() - since;
        boolean ready = waited >= 3000 && radioReady();   // almeno 3 s tra due giri
        if (ready || waited >= RADIO_ROUND_MAX_WAIT_MS) {
            radioWaits = RADIO_RESUME_MS;
            startRadio(why, 0, true);
            return;
        }
        bg.postDelayed(() -> waitRadioRound(since, run, why), 2000);
    }

    /**
     * 0.3.7: radio pronta = servizio collegato, sessione pronta e una stazione.
     * 0.3.8 (SWI69 0.4.9 / SWI68 1.1.0, radio NOT_INITIALIZED): conta solo una risposta del sintonizzatore arrivata DOPO
     * l'ultimo collegamento al servizio radio (stazione corrente da IRadioManager o dal callback, oppure dati DAB dal
     * callback). L'elenco salvato e la sessione non bastano più: restano anche col sintonizzatore non ancora aperto.
     */
    private boolean radioReady() {
        return radio.binder() != null && radioMbs.ready() && radioReadyWhy() != null;
    }

    /** Da dove viene la prontezza (per il log), null se il sintonizzatore non ha ancora risposto dopo il collegamento. */
    private String radioReadyWhy() {
        IBinder b = radio.binder();
        if (b != null && radioCurrentAt <= radioLinkedAt) {
            try {
                Station cur = Rpc.call(b, RAD, RAD_CURRENT, Rpc.NONE, p -> Rpc.readNullable(p, MediaClient::readRadioStation));
                if (cur != null) {
                    fmCurrent = cur;
                    radioCurrentAt = SystemClock.uptimeMillis();
                }
            } catch (Exception ignored) {
                // non ancora pronto: si riprova al giro dopo
            }
        }
        if (radioCurrentAt > radioLinkedAt) return "stazione corrente dal sintonizzatore";
        if (dabEventAt > radioLinkedAt) return "stazione DAB dal servizio radio";
        // ripiego: sessione con una stazione da 10 s dopo il collegamento → si prova lo stesso invece di aspettare 60 s
        MediaController c = radioMbs.controller;
        if (c != null && c.getMetadata() != null && SystemClock.uptimeMillis() - radioLinkedAt > 10_000)
            return "stazione nella sessione, sintonizzatore muto da 10 s";
        return null;
    }

    /** 0.3.8: ultima stazione corrente dal servizio radio, ultimo collegamento ai callback, ultimo callback DAB con dati. */
    private volatile long radioCurrentAt = -100_000, radioLinkedAt = -50_000, dabEventAt = -100_000;

    private void waitRadioReady(String why, int run) {
        if (run != radioRun || chosen != SRC_RADIO) {
            Diag.put("radio.tentativi", "avvio RADIO: annullato, l'utente ha scelto un'altra sorgente");
            return;
        }
        long waited = SystemClock.uptimeMillis() - radioStartAt;
        boolean ready = radioReady();
        if (ready || waited >= RADIO_READY_MAX_MS) {
            radioReadyWaited = waited;
            Diag.put("radio.pronta", (ready ? "pronta (" + radioReadyWhy() + ")" : "non ancora pronta, provo lo stesso") + " dopo " + Math.round(waited / 1000.0)
                    + " s (servizio " + (radio.binder() != null ? "collegato" : "non collegato") + ", sessione " + (radioMbs.ready() ? "pronta" : "non pronta") + ")");
            radioWaits = RADIO_RESUME_MS;
            startRadio(why, 0, true);
            return;
        }
        bg.postDelayed(() -> waitRadioReady(why, run), 1000);
    }

    /**
     * Avvia la sessione radio dell'auto (focus audio e ultima stazione, come il play dell'app Radio). Se il servizio o la
     * sessione non sono ancora pronti, o la radio non suona, riprova dopo 1, 2 e 4 s; se un tentativo riesce non compare
     * nessun errore. I tentativi vanno nella diagnostica (radio.avvio).
     */
    private void startRadio(String why, int attempt) {
        if (attempt == 0 && radioPowerOn) {
            // ripresa all'accensione: prima si aspetta il sintonizzatore
            radioPowerOn = false;
            radioRound = 0;
            radioRun++;
            radioStartAt = SystemClock.uptimeMillis();
            waitRadioReady(why + " (accensione)", radioRun);
            return;
        }
        if (attempt == 0) radioWaits = RADIO_RETRY_MS;
        startRadio(why, attempt, false);
    }

    private void startRadio(String why, int attempt, boolean keepRun) {
        if (attempt > 0) {
            long hold = MenuRapido.holdMs("nuovo tentativo di avvio della radio");   // 0.5.8 (SWI69 0.6.9, punto 11C)
            if (hold > 0) {
                bg.postDelayed(() -> startRadio(why, attempt, keepRun), hold);
                return;
            }
        }
        if (attempt == 0 && !keepRun) radioRun++;
        final int run = radioRun;
        final long[] waits = radioWaits;
        final boolean power = waits == RADIO_RESUME_MS;
        MediaController.TransportControls tc = radioMbs.controls();
        boolean service = radio.binder() != null;
        if (tc != null) {
            tc.play();
            if (fmCurrent == null && dabCurrent == null) registerRadioCallbacks();
        } else {
            radioMbs.retry(200);
        }
        String state = (service ? "servizio pronto" : "servizio non pronto") + ", " + (tc != null ? "play inviato" : "sessione non collegata");
        if (attempt >= waits.length) {
            Diag.put("radio.avvio", why + " · tentativo " + (attempt + 1) + ": " + state + " · " + (radioMbs.isPlaying() ? "in onda" : "non partita, smetto"));
            boolean on = radioMbs.isPlaying();
            if (power) Diag.put("radio.tentativi", "avvio RADIO: " + (on ? "riuscito" : "non riuscito") + " · giro " + (radioRound + 1)
                    + " · attesa servizio " + Math.round(radioReadyWaited / 1000.0) + " s · tentativi " + (attempt + 1) + " · totale "
                    + Math.round((SystemClock.uptimeMillis() - radioStartAt) / 1000.0) + " s · " + clock());
            // 0.3.5 (SWI68 1.0.6): un altro giro quando il servizio radio è pronto, o comunque dopo 60 s (al massimo 2 giri)
            if (power && !on && radioRound < RADIO_EXTRA_ROUNDS && chosen == SRC_RADIO && run == radioRun) {
                radioRound++;
                Diag.put("radio.tentativi", "avvio RADIO: nuovo giro " + (radioRound + 1) + " quando la radio è pronta (al massimo 60 s) · " + clock());
                waitRadioRound(SystemClock.uptimeMillis(), run, why);
            } else if (power) radioRound = 0;
            return;
        }
        Diag.put("radio.avvio", why + " · tentativo " + (attempt + 1) + ": " + state);
        bg.postDelayed(() -> {
            if (run != radioRun || chosen != SRC_RADIO) {
                if (power) Diag.put("radio.tentativi", "avvio RADIO: annullato, l'utente ha scelto un'altra sorgente · tentativi " + (attempt + 1));
                return;
            }
            if (radioMbs.isPlaying()) {
                Diag.put("radio.avvio", why + " · in onda al tentativo " + (attempt + 1));
                if (power) Diag.put("radio.tentativi", "avvio RADIO: riuscito · attesa servizio " + Math.round(radioReadyWaited / 1000.0)
                        + " s · tentativi " + (attempt + 1) + " · totale " + Math.round((SystemClock.uptimeMillis() - radioStartAt) / 1000.0) + " s");
                poll();
                return;
            }
            startRadio(why, attempt + 1, true);
        }, waits[attempt]);
    }

    // ---- 0.3.1: ultima sorgente usata davvero e ripresa all'accensione (punto 10a) ---------------------

    private int rememberCandidate;
    private long rememberSince;

    /** Una sorgente che suona per almeno 5 s diventa "l'ultima usata" (salvata, vale anche dopo lo spegnimento). */
    private void rememberSource(int active) {
        if (active == SRC_APP) return;   // 0.3.7: l'app che suona non si riprende all'accensione (la apre l'utente)
        long now = android.os.SystemClock.uptimeMillis();
        if (active == 0) {
            rememberCandidate = 0;
            return;
        }
        if (active != rememberCandidate) {
            rememberCandidate = active;
            rememberSince = now;
            return;
        }
        if (now - rememberSince >= 5000 && sp.getInt("mediaUltimaSorgente", 0) != active) {
            sp.edit().putInt("mediaUltimaSorgente", active).apply();
            Diag.put("media.ultimaSorgente", sourceName(ctx, active));
        }
    }

    /** Telefono collegato in Bluetooth per l'audio (profilo A2DP sink) o sessione Bluetooth già pronta. */
    private boolean btAudioConnected() {
        try {
            android.bluetooth.BluetoothAdapter a = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
            if (a != null && a.isEnabled() && a.getProfileConnectionState(11 /* A2DP_SINK */) == android.bluetooth.BluetoothProfile.STATE_CONNECTED) return true;
        } catch (Throwable ignored) {
        }
        MediaController c = bt.controller;
        return c != null && c.getMetadata() != null;
    }

    /**
     * Riprende l'ultima sorgente usata davvero, come l'app Media originale: solo se non suona già nulla (se l'auto ha
     * ripreso da sola, la si lascia). Se la sorgente non è disponibile (telefono non collegato, chiavetta assente) si
     * passa alla radio. Per CarPlay/Android Auto si aspetta il collegamento del telefono fino a 30 s.
     */
    // ---- 0.3.5 (SWI68 1.0.6, issue #43): ripresa a OGNI accensione, media.avvio sempre scritto ----------------------
    private static volatile MediaClient instanceNow;
    private static volatile String systemPowerOn;
    private static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());
    private static final long SYSTEM_WAIT_MS = 4 * 60_000L;
    private volatile String pendingPowerOn;
    private long lastPowerOn = Long.MIN_VALUE / 2;
    private String lastPowerOnWhy = "";

    private static String clock() {
        return new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(new java.util.Date());
    }

    /**
     * Accensione vista dal sistema (BOOT_COMPLETED o servizio di accessibilità), anche se la schermata del launcher non
     * è ancora stata creata: la ripresa parte appena i servizi media sono avviati. Se in 4 minuti non partono,
     * media.avvio lo scrive comunque ("non eseguita").
     */
    public static void powerOnFromSystem(String why) {
        MediaClient m = instanceNow;
        if (m != null && m.bg != null) {
            m.onPowerOn(why);
            return;
        }
        if (systemPowerOn != null) return;
        systemPowerOn = why;
        MAIN.postDelayed(() -> {
            String w = systemPowerOn;
            if (w == null) return;
            systemPowerOn = null;
            Diag.put("media.avvio", "ripresa non eseguita: servizi media del launcher non partiti entro 4 min (" + w + ") · " + clock());
        }, SYSTEM_WAIT_MS);
    }

    private static String takeSystemPowerOn() {
        String w = systemPowerOn;
        systemPowerOn = null;
        return w;
    }

    /** Accensione in cui la ripresa non si fa: media.avvio lo dice lo stesso, con il motivo. */
    public static void powerOnSkipped(String why) {
        if (systemPowerOn != null) return;
        MediaClient m = instanceNow;
        if (m != null && android.os.SystemClock.uptimeMillis() - m.lastPowerOn < 5 * 60_000L) return;
        Diag.put("media.avvio", "ripresa non eseguita: " + why + " · " + clock());
    }

    /** Accensione (avvio del launcher, del sistema o risveglio): dopo 9 s si riprende l'ultima sorgente. */
    public void onPowerOn(String why) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastPowerOn < 30_000) {
            Diag.putQuiet("media.avvioDoppio", "\"" + why + "\" ignorata: ripresa già avviata " + (now - lastPowerOn) / 1000 + " s fa (" + lastPowerOnWhy + ")");
            return;
        }
        lastPowerOn = now;
        lastPowerOnWhy = why;
        if (bg == null) {
            pendingPowerOn = why;
            return;
        }
        // 0.3.9 (SWI68 1.2.0, issue #55): si segna l'accensione; la ripresa parte solo se l'auto è davvero accesa
        String w = why;
        bg.post(() -> wakeWhy = w);
        bg.removeCallbacks(powerWatch);
        bg.postDelayed(powerWatch, 9000);
    }

    // ---- 0.3.9 (SWI68 1.2.0, issue #55, SWI69 #7/#8, #43): ripresa solo ad auto accesa, una volta per viaggio ---------

    private volatile VehicleClient vehicle;
    /** Accensione vista (avvio di Android, del launcher, risveglio dello schermo) in attesa dell'auto accesa. Solo su bg. */
    private String wakeWhy;
    /** Stato del viaggio, solo sul thread bg: -1 non ancora letto, 0 auto spenta, 1 auto accesa. */
    private int tripState = -1;
    private int tripNo, tripResumes;
    private boolean offLogged;
    /** Sorgente avviata dal launcher in questo viaggio (0 = nessuna): allo spegnimento dell'auto si ferma. */
    private volatile int launcherStartedSrc;
    /** Per il Controllo funzioni: riprese nel viaggio in corso (più di 1 = errore) e ultima riga. */
    private static volatile int tripResumesNow;
    private static volatile String tripLast = "";
    private static final String K_TRIP = "viaggioNumero";
    public static final String K_RESUME_AUDIO = "riprendiAudio";
    /** 1.0.2 (aggiunta K): la sorgente era in pausa allo spegnimento → alla riaccensione si riprende in pausa. */
    static final String K_PAUSED_OFF = "mediaPausaSpegnimento";
    private volatile boolean onTickPlaying = true;
    private static volatile String mediaVer = "";

    /** verifica.media (Controllo funzioni): ultima ripresa e se è stata in pausa. */
    public static String mediaVerifica() {
        return mediaVer;
    }

    private String pausedText() {
        return " · in pausa allo spegnimento: " + (sp.getBoolean(K_PAUSED_OFF, false) ? "sì" : "no");
    }

    /**
     * 1.0.2 (aggiunta K): dopo la ripresa di una sorgente che era in pausa allo spegnimento, la si rimette in pausa (la
     * sorgente torna quella giusta ma non suona). Niente se intanto l'utente ha scelto altro.
     */
    private void pauseAfterResume(int target, String why) {
        if (!sp.getBoolean(K_PAUSED_OFF, false)) {
            mediaVer = "✓ " + sourceName(ctx, target) + " ripresa in riproduzione (suonava allo spegnimento)";
            Diag.put("verifica.media", mediaVer);
            return;
        }
        bg.postDelayed(() -> {
            if (chosen != 0 && chosen != target) {
                mediaVer = "✓ " + sourceName(ctx, target) + ": in pausa allo spegnimento, ma l'utente ha scelto " + sourceName(ctx, chosen);
                Diag.put("verifica.media", mediaVer);
                return;
            }
            String res = pauseSrc(target);
            launcherStartedSrc = 0;
            mediaVer = (res.equals("fermata") ? "✓ " : "✗ ") + sourceName(ctx, target) + " ripresa in pausa (era in pausa allo spegnimento): " + res;
            Diag.put("verifica.media", mediaVer);
            Diag.put("media.avvio.pausa", why + " · " + sourceName(ctx, target) + " rimessa in pausa: " + res + " · " + clock());
        }, 3000);
    }

    /** Mette in pausa la sorgente (radio, chiavette, app, telefono). */
    private String pauseSrc(int src) {
        try {
            if (src == SRC_CARPLAY || src == SRC_AAUTO) {
                remotePlay(false);
                return "fermata";
            }
            if (src == SRC_RADIO) radioRun++;   // eventuali tentativi di avvio della radio ancora in corso si fermano
            Browser b = browserFor(src);
            MediaController.TransportControls tc = b == null ? null : b.controls();
            if (tc == null) return "non fermata (sessione non collegata)";
            tc.pause();
            return "fermata";
        } catch (Exception e) {
            return "non fermata: " + e.getClass().getSimpleName();
        }
    }
    private static final long POWER_EVERY_MS = 10_000;

    public void setVehicle(VehicleClient v) {
        vehicle = v;
    }

    /** Per il Controllo funzioni: riprese nel viaggio in corso. */
    public static int tripResumes() {
        return tripResumesNow;
    }

    public static String tripLast() {
        return tripLast;
    }

    private void tripLog(String line) {
        tripLast = line;
        Diag.put("media.ripresa", line + " · " + clock());
    }

    /**
     * Ogni 10 s, sul thread bg (anche con il launcher dietro): legge se l'auto è accesa e segue il viaggio.
     * spenta → accesa = nuovo viaggio (la ripresa può partire una volta); accesa → spenta = fine del viaggio (quello che
     * ha avviato il launcher si ferma). Alla prima lettura dopo l'avvio del processo, "accesa" conta come inizio del
     * viaggio solo se c'è un'accensione segnata (wakeWhy): un riavvio del launcher a metà viaggio non riprende niente.
     */
    private final Runnable powerWatch = new Runnable() {
        @Override
        public void run() {
            try {
                watchPower();
            } catch (Throwable e) {
                Diag.error("media.ripresa", e.getClass().getSimpleName());
            }
            if (bg != null && instanceNow == MediaClient.this) {
                bg.removeCallbacks(this);
                bg.postDelayed(this, POWER_EVERY_MS);
            }
        }
    };

    private void watchPower() {
        VehicleClient v = vehicle;
        int on = v == null ? -1 : v.carOnNow();
        if (on < 0) return;   // servizi non pronti: si riprova al giro dopo
        // 1.0.2 (aggiunta K, issue SWI68 #78): a ogni giro ad auto accesa si segna se la sorgente suona; allo spegnimento
        // vale l'ultimo giro ad auto ancora accesa (lo spegnimento stesso ferma l'audio e non deve contare come pausa)
        if (on == 1 && tripState == 1) onTickPlaying = prevActive != 0;
        if (on == 1 && tripState == 1 && wakeWhy != null) {
            // 0.4.0 (come la SWI69 0.5.0): "accensione" vista a viaggio già in corso (home ricreata, schermo riacceso):
            // niente ripresa, solo una riga
            tripLog("viaggio " + tripNo + " in corso · " + wakeWhy + " · saltata: ripresa già fatta in questo viaggio");
            wakeWhy = null;
            return;
        }
        if (on == 1 && tripState != 1) {
            boolean fresh = tripState == 0 || wakeWhy != null;
            tripState = 1;
            offLogged = false;
            if (fresh) {
                tripNo = sp.getInt(K_TRIP, 0) + 1;
                sp.edit().putInt(K_TRIP, tripNo).apply();
                notifyTrip(tripNo, true);
                tripResumes = 0;
                tripResumesNow = 0;
                launcherStartedSrc = 0;
                String why = wakeWhy != null ? wakeWhy : "auto riaccesa";
                wakeWhy = null;
                if (!sp.getBoolean(K_RESUME_AUDIO, true)) {
                    tripLog("viaggio " + tripNo + " · auto accesa (" + VehicleClient.powerText() + ") · " + why
                            + " · saltata: \"Riprendi l'audio all'accensione\" spento");
                    Diag.put("media.avvio", "auto accesa (" + VehicleClient.powerText() + ") · niente avviato: opzione spenta · " + clock());
                    return;
                }
                tripLog("viaggio " + tripNo + " · auto accesa (" + VehicleClient.powerText() + ") · " + why + " · ripresa");
                tripResumes++;
                tripResumesNow = tripResumes;
                resumeLastSource("viaggio " + tripNo + " · auto accesa (" + VehicleClient.powerText() + ") · " + why, 0);
            } else {
                // primo controllo dopo un riavvio del launcher a metà viaggio: niente ripresa
                tripNo = sp.getInt(K_TRIP, 0);
                notifyTrip(tripNo, false);
                tripLog("viaggio " + tripNo + " in corso (launcher riavviato) · saltata: ripresa già fatta all'accensione");
            }
        } else if (on == 0 && tripState != 0) {
            boolean wasOn = tripState == 1;
            tripState = 0;
            if (wakeWhy != null && !offLogged) {
                // accensione dell'infotainment con l'auto spenta (risveglio notturno, ricarica): non si avvia niente
                offLogged = true;
                Diag.put("media.avvio", "auto spenta (" + VehicleClient.powerText() + ") · niente avviato · " + wakeWhy + " · " + clock());
                BootLog.mark(ctx, "ripresa", "auto spenta: niente avviato");
            }
            if (wasOn) {
                boolean paused = !onTickPlaying;
                sp.edit().putBoolean(K_PAUSED_OFF, paused).apply();
                Diag.put("media.spegnimento", "sorgente " + sourceName(ctx, sp.getInt("mediaUltimaSorgente", 0))
                        + " · in pausa allo spegnimento: " + (paused ? "sì" : "no") + " · " + clock());
                stopLauncherAudio();
            }
        }
    }

    /** 0.3.9 (per i profili di guida): chi vuole sapere dell'accensione. fresh = viaggio nuovo, false = già in corso. */
    public interface TripHook {
        void trip(int tripNo, boolean fresh);
    }

    private static volatile TripHook tripHook;

    public static void setTripHook(TripHook h) {
        tripHook = h;
    }

    private static void notifyTrip(int no, boolean fresh) {
        TripHook h = tripHook;
        if (h == null) return;
        try {
            h.trip(no, fresh);
        } catch (Throwable e) {
            Diag.error("profilo.viaggio", e.getClass().getSimpleName());
        }
    }

    /** Fine del viaggio: se suona ancora la sorgente avviata dal launcher, la si ferma. */
    private void stopLauncherAudio() {
        int src = launcherStartedSrc;
        launcherStartedSrc = 0;
        if (src == 0) {
            tripLog("viaggio " + tripNo + " finito (auto spenta) · niente da fermare");
            return;
        }
        boolean playing;
        if (src == SRC_RADIO) playing = radioMbs.isPlaying();
        else if (src == SRC_CARPLAY || src == SRC_AAUTO) playing = remote.isPlaying();
        else {
            Browser b = browserFor(src);
            playing = b != null && b.isPlaying();
        }
        if (!playing) {
            tripLog("viaggio " + tripNo + " finito (auto spenta) · " + sourceName(ctx, src) + " già ferma");
            return;
        }
        String res = pauseSrc(src);
        tripLog("viaggio " + tripNo + " finito (auto spenta) · " + sourceName(ctx, src) + " avviata dal launcher " + res);
    }

    private void resumeLastSource(String why, int waited) {
        // 0.5.8 (SWI69 0.6.9, punto 11C): con il pannello rapido della SystemUI appena aperto il cambio di audio lo richiuderebbe: si aspetta
        long hold = MenuRapido.holdMs("ripresa dell'audio all'accensione");
        if (hold > 0) {
            bg.postDelayed(() -> resumeLastSource(why, waited), hold);
            return;
        }
        setResuming(true);   // 0.5.3 (SWI68 1.3.3, blocco 4): ripresa in corso (anche durante le attese del telefono)
        int saved = sp.getInt("mediaUltimaSorgente", 0);
        if (tripState == 0) {   // 0.3.9: l'auto si è spenta durante l'attesa del telefono
            Diag.put("media.avvio", why + " · salvata " + sourceName(ctx, saved) + " · auto spenta durante l'attesa: niente avviato · " + clock());
            setResuming(false);
            return;
        }
        int active = prevActive;
        if (active != 0) {
            if (chosen == 0) chosen = active;
            Diag.put("media.avvio", why + " · salvata " + sourceName(ctx, saved) + " · già in riproduzione " + sourceName(ctx, active) + ": lasciata · " + clock());
            BootLog.mark(ctx, "ripresa", "già in riproduzione");
            setResuming(false);
            return;
        }
        // 0.3.9 (SWI68 1.2.0, SWI69 #7/#8): mai sopra CarPlay / Android Auto già collegato, anche se in pausa
        if (last.deviceType != 0 && saved != SRC_CARPLAY && saved != SRC_AAUTO && saved != SRC_BT) {
            Diag.put("media.avvio", why + " · salvata " + sourceName(ctx, saved) + " · ripresa saltata: c'è già "
                    + (last.deviceType == DEV_AAUTO ? "Android Auto" : "CarPlay") + " · " + clock());
            BootLog.mark(ctx, "ripresa", "saltata: telefono già attivo");
            setResuming(false);
            return;
        }
        if (chosen != 0) {
            Diag.put("media.avvio", why + " · salvata " + sourceName(ctx, saved) + " · l'utente ha già scelto " + sourceName(ctx, chosen) + " · " + clock());
            BootLog.mark(ctx, "ripresa", "scelta dell'utente");
            setResuming(false);
            return;
        }
        int target;
        String note = "";
        switch (saved) {
            case SRC_BT:
                // 0.3.2 (punto 4): prima del play si aspetta il collegamento A2DP + AVRCP (eventi, al massimo 30 s)
                new BtWait(why).begin();
                return;
            case SRC_USB:
                target = usb.ready() ? SRC_USB : SRC_RADIO;
                if (target == SRC_RADIO) note = " (chiavetta non pronta)";
                break;
            case SRC_USB2:
                target = usb2.ready() && usbPortAvailable("usb2AvailableStatus") ? SRC_USB2 : SRC_RADIO;
                if (target == SRC_RADIO) note = " (chiavetta USB 2 non pronta)";
                break;
            case SRC_CARPLAY:
            case SRC_AAUTO:
                // 0.3.7 (SWI68 1.0.8 punto 10, issue #43): all'accensione il telefono non è ancora collegato. Si aspetta
                // fino a circa 90 s SENZA accendere la radio; la radio parte solo se il telefono non arriva (e se arriva
                // dopo, la radio si ferma: phoneArrivedLate). Se intanto l'utente sceglie o fa suonare altro, ci si ferma
                // (controllo all'inizio di resumeLastSource).
                if (last.deviceType != 0) {
                    target = last.deviceType == DEV_AAUTO ? SRC_AAUTO : SRC_CARPLAY;
                    if (waited > 0) note = " (telefono arrivato dopo " + waited / 1000 + " s)";
                } else if (waited < PHONE_WAIT_MS) {
                    bg.postDelayed(() -> resumeLastSource(why, waited + 2000), 2000);
                    return;
                } else {
                    target = SRC_RADIO;
                    note = " (scaduti i 90 s senza telefono)";
                    radioInsteadOfPhoneAt = android.os.SystemClock.uptimeMillis();
                }
                break;
            case SRC_ONLINE:
                target = SRC_RADIO;
                note = " (musica online: si riparte dalla radio)";
                break;
            default:
                target = SRC_RADIO;
                break;
        }
        Diag.put("media.avvio", why + " · salvata " + (saved == 0 ? "nessuna" : sourceName(ctx, saved)) + " · ripresa "
                + sourceName(ctx, target) + note + " · attesa " + (waited / 1000) + " s" + pausedText() + " · " + clock());
        BootLog.mark(ctx, "ripresa", sourceName(ctx, target));
        if (target == SRC_RADIO) radioPowerOn = true;
        launcherStartedSrc = target;
        // 0.6.1 (SWI68 1.4.0, punto 6, SWI133 e43336ec): se la radio è GIÀ in onda (anche su un'altra stazione) la ripresa
        // non la risintonizza: il cambio di stazione a 1–2 s dalla ripresa veniva da qui
        State nowSt = last;
        if (target == SRC_RADIO && nowSt != null && nowSt.source == SRC_RADIO && nowSt.playing && !stationId(nowSt).isEmpty()) {
            Diag.put("media.ripresa", "radio già in onda su " + stationId(nowSt) + ": nessun cambio di stazione · " + clock());
            pauseAfterResume(target, why);
            resumingDone(RESUME_SETTLE_MS);
            return;
        }
        boolean opened = radioOpenedFlag;
        selectSource(target);
        radioOpenedFlag = opened;   // la ripresa automatica non conta come "Radio aperta" (Controllo funzioni, punto 4)
        pauseAfterResume(target, why);
        resumingDone(RESUME_SETTLE_MS);
    }

    /**
     * 0.5.3 (SWI68 1.3.3, blocco 4): ripresa della sorgente all'accensione in corso. Si scrive anche in Settings.Global
     * "mg4_ripresa_sorgente" ("1" durante la ripresa, "0" alla fine), così MG4 Radio e MG4 Voice non fanno verifiche o
     * comandi automatici sulla radio mentre il launcher sta riprendendo la sorgente.
     * SWI132: la ripresa comprende le attese del telefono (fino a 90 s) e del Bluetooth (30 s); dopo il comando alla
     * sorgente si lascia "1" ancora per RESUME_SETTLE_MS (la radio impiega qualche secondo a partire). Sicurezza: mai più
     * di RESUME_MAX_MS di fila.
     */
    public static final String KEY_RESUMING = "mg4_ripresa_sorgente";
    static final long RESUME_SETTLE_MS = 15_000, RESUME_MAX_MS = 3 * 60_000L;
    private final Runnable resumeEnd = () -> setResuming(false);

    /** 0.6.1 (SWI68 1.4.0, punto 6): ripresa in corso e sua fine (uptime), per non contarla come «ritorno nella home». */
    private volatile boolean resumingNow;
    private volatile long resumeEndAt;

    private void setResuming(boolean on) {
        if (resumingNow && !on) resumeEndAt = android.os.SystemClock.uptimeMillis();
        resumingNow = on;
        if (bg != null) {
            bg.removeCallbacks(resumeEnd);
            if (on) bg.postDelayed(resumeEnd, RESUME_MAX_MS);
        }
        try {
            String v = on ? "1" : "0";
            if (!v.equals(android.provider.Settings.Global.getString(ctx.getContentResolver(), KEY_RESUMING))) {
                android.provider.Settings.Global.putString(ctx.getContentResolver(), KEY_RESUMING, v);
                Diag.putQuiet("media.ripresaInCorso", v);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Fine della ripresa tra ms (il tempo che la sorgente parta davvero). */
    private void resumingDone(long ms) {
        if (bg == null) {
            setResuming(false);
            return;
        }
        bg.removeCallbacks(resumeEnd);
        bg.postDelayed(resumeEnd, ms);
    }

    private static final long PHONE_WAIT_MS = 90_000, PHONE_LATE_MS = 5 * 60_000L;
    /** Radio partita perché il telefono (AA/CarPlay) non era arrivato: se arriva dopo, la radio si ferma (0 = no). */
    private volatile long radioInsteadOfPhoneAt;

    /** 0.3.7 (SWI68 1.0.8 punto 10): AA/CarPlay arrivato dopo che la radio è partita al suo posto → la radio si ferma. */
    private void phoneArrivedLate(State s) {
        long at = radioInsteadOfPhoneAt;
        if (at == 0 || s.deviceType == 0) return;
        radioInsteadOfPhoneAt = 0;
        long late = android.os.SystemClock.uptimeMillis() - at;
        if (late > PHONE_LATE_MS || chosen != SRC_RADIO) return;   // troppo tardi o l'utente ha già scelto altro
        try {
            radioRun++;   // eventuali tentativi di avvio della radio ancora in corso si fermano
            MediaController.TransportControls tc = radioMbs.controls();
            if (tc != null && radioMbs.isPlaying()) tc.pause();
            chosen = s.deviceType == DEV_AAUTO ? SRC_AAUTO : SRC_CARPLAY;
            remotePlay(true);
            Diag.put("media.avvio", "radio fermata perché " + (s.deviceType == DEV_AAUTO ? "Android Auto" : "CarPlay")
                    + " è arrivato dopo (" + late / 1000 + " s dopo la radio) · " + clock());
        } catch (Exception e) {
            Diag.error("media.avvio", "radio da fermare: " + e.getClass().getSimpleName());
        }
    }

    // ---- 0.3.2 (punto 4): attesa del Bluetooth all'accensione -------------------------------------

    private static final int PROFILE_A2DP_SINK = 11, PROFILE_AVRCP_CONTROLLER = 12;
    private static final long BT_WAIT_MAX_MS = 30_000;

    private static int profileState(int profile) {
        try {
            android.bluetooth.BluetoothAdapter a = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
            if (a == null || !a.isEnabled()) return -1;
            return a.getProfileConnectionState(profile);
        } catch (Throwable e) {
            return -1;
        }
    }

    /**
     * Aspetta che il telefono sia collegato per l'audio (A2DP sink) e per i comandi/metadati (AVRCP controller), poi fa
     * partire il Bluetooth. Si sveglia a ogni cambio di collegamento (avviso di sistema) e comunque ogni secondo. Dopo
     * 30 s: con il solo A2DP prova lo stesso il Bluetooth, senza nessuno dei due passa alla radio. Log media.bt.attesa.
     */
    private final class BtWait extends android.content.BroadcastReceiver implements Runnable {
        final String why;
        final long t0 = SystemClock.elapsedRealtime();
        long a2dpAt = -1, avrcpAt = -1;
        int events;
        boolean done, registered;

        BtWait(String why) {
            this.why = why;
        }

        void begin() {
            try {
                IntentFilter f = new IntentFilter("android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED");
                f.addAction("android.bluetooth.avrcp-controller.profile.action.CONNECTION_STATE_CHANGED");
                f.addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED);
                ctx.registerReceiver(this, f, null, bg);
                registered = true;
            } catch (Throwable e) {
                Diag.error("media.bt.attesa", "avvisi non disponibili: " + e.getClass().getSimpleName());
            }
            Diag.put("media.bt.attesa", why + " · in attesa di A2DP e AVRCP (al massimo 30 s)");
            bg.post(this);
        }

        @Override
        public void onReceive(Context c, Intent i) {
            events++;
            run();
        }

        @Override
        public void run() {
            if (done) return;
            long el = SystemClock.elapsedRealtime() - t0;
            if (chosen != 0 || prevActive != 0) {
                finish("l'utente ha scelto " + sourceName(ctx, chosen != 0 ? chosen : prevActive) + " o suona già qualcosa: niente play", 0);
                return;
            }
            if (a2dpAt < 0 && profileState(PROFILE_A2DP_SINK) == android.bluetooth.BluetoothProfile.STATE_CONNECTED) a2dpAt = el;
            if (avrcpAt < 0 && profileState(PROFILE_AVRCP_CONTROLLER) == android.bluetooth.BluetoothProfile.STATE_CONNECTED) avrcpAt = el;
            if (a2dpAt >= 0 && avrcpAt >= 0) {
                if (!bt.ready()) bt.retry(100);   // sessione Bluetooth ricollegata ora che il telefono c'è
                finish("A2DP e AVRCP collegati: play Bluetooth", SRC_BT);
            } else if (el >= BT_WAIT_MAX_MS) {
                if (a2dpAt >= 0) finish("dopo 30 s solo A2DP (AVRCP assente): provo comunque il Bluetooth", SRC_BT);
                else finish("telefono non collegato in 30 s: radio", SRC_RADIO);
            } else {
                bg.removeCallbacks(this);
                bg.postDelayed(this, 1000);
            }
        }

        private void finish(String what, int target) {
            done = true;
            bg.removeCallbacks(this);
            if (registered) {
                try {
                    ctx.unregisterReceiver(this);
                } catch (Throwable ignored) {
                }
            }
            long el = SystemClock.elapsedRealtime() - t0;
            Diag.put("media.bt.attesa", why + " · attesa " + Math.round(el / 100.0) / 10.0 + " s · A2DP "
                    + (a2dpAt < 0 ? "no" : "dopo " + a2dpAt / 1000 + " s") + " · AVRCP " + (avrcpAt < 0 ? "no" : "dopo " + avrcpAt / 1000 + " s")
                    + " · " + events + " avvisi · " + what);
            resumingDone(target != 0 ? RESUME_SETTLE_MS + 1500 : 0);   // 0.5.3 (blocco 4): fine della ripresa
            if (target != 0) {
                Diag.put("media.avvio", why + " · salvata BLUETOOTH · ripresa " + sourceName(ctx, target) + pausedText());
                // il play dopo un attimo: la sessione Bluetooth appena ricollegata deve essere pronta
                bg.postDelayed(() -> {
                    if (chosen == 0 && prevActive == 0) {
                        if (target == SRC_RADIO) radioPowerOn = true;
                        launcherStartedSrc = target;
                        selectSource(target);
                        pauseAfterResume(target, why);
                    }
                }, target == SRC_BT && !bt.ready() ? 1500 : 0);
            }
        }
    }

    // ---- 0.3.2: USB 1 / USB 2, letture per il Controllo funzioni, elenco stazioni -----------------------

    /** Chiavetta presente nella porta: Settings.System usb1AvailableStatus / usb2AvailableStatus = 1 (app Media). */
    private boolean usbPortAvailable(String key) {
        try {
            return android.provider.Settings.System.getInt(ctx.getContentResolver(), key, 0) == 1;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Porte con una chiavetta ("usb1", "usb2"); null se il servizio media non risponde. */
    public List<String> usbPortsSeen() {
        if (!usb.ready() && !usb2.ready()) return null;
        List<String> out = new ArrayList<>();
        if (usbPortAvailable("usb1AvailableStatus") || usb.isPlaying()) out.add("usb1");
        if (usbPortAvailable("usb2AvailableStatus") || usb2.isPlaying()) out.add("usb2");
        return out;
    }

    /** 0.3.6 (diagnostica): c'è una sessione media attiva di un'app AllGo (CarPlay / Android Auto)? */
    public static boolean allgoSessionPresent(Context c) {
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
            for (MediaController mc : msm.getActiveSessions(null)) if (mc.getPackageName().startsWith("com.allgo.")) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    public boolean radioLinked() {
        return radio.binder() != null || radioMbs.ready();
    }

    public boolean mediaLinked() {
        return usb.ready() || usb2.ready() || online.ready();
    }

    public boolean btLinked() {
        return bt.ready();
    }

    /** Stato del collegamento Bluetooth audio: 2 collegato, 0 no, -1 Bluetooth spento. */
    public int btState() {
        return profileState(PROFILE_A2DP_SINK);
    }

    /** Servizio Allgo (CarPlay/Android Auto): null se non installato. */
    public Boolean projectionLinked() {
        try {
            ctx.getPackageManager().getPackageInfo("com.allgo.rui", 0);
        } catch (Exception e) {
            return null;
        }
        return rui.binder() != null;
    }

    private volatile String fmListFrom = "stazioni salvate", dabListFrom = "stazioni salvate";

    /**
     * 0.3.3 (da SWI69 0.4.4, EH32): il servizio radio non manda l'elenco DAB ai client esterni e l'elenco FM
     * pre-scansionato resta nel database privato dell'app Radio. Ogni stazione DAB sintonizzata entra nell'elenco e viene
     * ricordata, come per l'FM (nomi RDS e risultati delle ricerche).
     */
    private void rememberDab(Station d) {
        if (d == null || d.name.trim().isEmpty() || d.sid == 0) return;
        List<Station> cur = dabList;
        for (Station st : cur) if (st.sid == d.sid && st.name.equalsIgnoreCase(d.name)) return;
        List<Station> out = new ArrayList<>(cur);
        out.add(d);
        java.util.Collections.sort(out, (x, y) -> x.name.compareToIgnoreCase(y.name));
        if (out.size() > 300) return;
        dabList = out;
        saveDab(out);
        dabListFrom = "stazioni DAB ascoltate";
        radioListWhy = "nuova stazione DAB ascoltata";   // 0.5.5
    }
    private String listNote = "", sourcesNote = "";

    private void noteList(int band, String from, int n) {
        String txt = "fonte " + from + " · " + n + " stazioni (" + (band == BAND_DAB ? "DAB" : "FM") + ")";
        if (!txt.equals(listNote)) {
            listNote = txt;
            Diag.put("radio.elenco", txt + " · aggiornato: " + radioListWhy);   // 0.5.5: con il motivo
        }
    }

    /** 0.5.5 (SWI69 0.6.5): motivo dell'ultimo cambio dell'elenco (utente / evento del servizio / cartella comune). */
    private volatile String radioListWhy = "avvio";

    /**
     * 0.3.2 (punto 7): rilegge gli elenchi dal servizio radio (in onResume e quando si torna dall'app Radio): DAB dal
     * servizio, callback FM di nuovo registrate. L'elenco FM completo resta dentro l'app Radio (nessuna API per leggerlo):
     * arriva solo dal risultato di una ricerca, dalle stazioni trovate/ascoltate o, se vuoto, dai preferiti.
     */
    public void refreshRadioLists(String why) {
        post(() -> {
            IBinder b = radio.binder();
            if (b == null) {
                Diag.put("radio.elenco.aggiorna", why + " · servizio radio non collegato");
                return;
            }
            // 0.5.5 (SWI69 0.6.5, segnalazione SWI69 del 07/12): al ritorno nella home NON si chiede più al servizio di
            // rifare l'elenco DAB (codice 46): con la radio in onda il sintonizzatore passava per le altre stazioni
            // dell'ensemble e la stazione cambiava a ogni tasto Home. Si usa quello che il launcher ha già: eventi del
            // servizio, MG4/radio/dab-elenco.json (cartella comune), stazione corrente (codice 16, col giro normale).
            if (b != callbacksFor) registerRadioCallbacks();   // solo registrazione delle callback (14, 37), niente 46
            if (sharedOn) {
                sharedCheckAt = Long.MIN_VALUE / 2;   // rilettura subito del file comune, se è cambiato
                syncShared();
            }
            Diag.put("radio.elenco.aggiorna", why + " · FM " + fmList.size() + " · DAB " + dabList.size() + " · preferiti " + favorites.size()
                    + " · nessuna richiesta al servizio");
            poll();
            homeReturnCheck(why);
        });
    }

    // ---- 0.5.5 (SWI69 0.6.5): controllo "Home senza cambio stazione" (solo letture già fatte, nessuna chiamata in più) --

    private String homeStationBefore = "";
    private int homeReturns, homeChanges;
    private String homeChangeLast = "";

    /** 1.0.1 (punto 7b): «banda|kHz|sid|nome» per {@link StationCompare} (il nome RDS che arriva dopo non è un cambio). */
    private static String stationId(State st) {
        if (st == null || st.source != SRC_RADIO) return "";
        return StationCompare.token(st.radioBand, st.radioBand == BAND_DAB ? 0 : st.radioKhz, st.radioBand == BAND_DAB ? st.radioSid : 0, st.title);
    }

    /** 1.0.1 (punto 7b): ultimo comando del launcher che cambia stazione o sorgente (chi l'ha chiesto e quando). */
    private volatile String radioCmd = "";
    private volatile long radioCmdAt;

    void noteRadioCmd(String what) {
        radioCmd = what;
        radioCmdAt = android.os.SystemClock.uptimeMillis();
    }

    /** Chi ha chiesto un cambio di stazione arrivato adesso (comandi del launcher degli ultimi 6 s). */
    private String whoAsked() {
        long ago = android.os.SystemClock.uptimeMillis() - radioCmdAt;
        return radioCmdAt > 0 && ago < 6000 ? "launcher: " + radioCmd + " (" + ago / 1000 + " s prima)"
                : "nessun comando del launcher negli ultimi 6 s (servizio radio, tasti del volante o un'altra app)";
    }

    /** Al ritorno nella home: stazione di prima, poi la stessa dopo 3 s (quando il cambio, prima, arrivava a ~1,5 s). */
    private void homeReturnCheck(String why) {
        Handler h = bg;
        String before = stationId(last);
        if (h == null || before.isEmpty() || !"ritorno nel launcher".equals(why)) return;
        if (scanning) return;   // 0.5.7: durante la ricerca le stazioni cambiano apposta, non conta
        // 0.6.1 (SWI68 1.4.0, punto 6): la ripresa dell'accensione (e i 10 s dopo) non è un «ritorno nella home»
        if (resumingNow || resumeEndAt > 0 && android.os.SystemClock.uptimeMillis() - resumeEndAt < 10_000) {
            Diag.put("radio.ritornoHome", "non contato: ripresa della sorgente all'accensione in corso o appena finita");
            return;
        }
        homeStationBefore = before;
        h.postDelayed(() -> {
            String after = stationId(last);
            if (after.isEmpty() || homeStationBefore.isEmpty() || scanning) return;
            homeReturns++;
            if (!StationCompare.same(homeStationBefore, after)) {
                homeChanges++;
                homeChangeLast = homeStationBefore + " → " + after + " · chiesto da " + whoAsked();
            } else if (!after.equals(homeStationBefore)) {
                Diag.putQuiet("radio.ritornoHome.nome", "stessa stazione, aggiornato solo nome o identificativo: " + homeStationBefore + " → " + after);
            }
            Diag.put("radio.ritornoHome", homeReturns + " ritorni con la radio in onda · stazione cambiata " + homeChanges
                    + (homeChanges > 0 ? " (ultima: " + homeChangeLast + ")" : ""));
        }, 3000);
    }

    /** 0.5.5: per il Controllo funzioni: {ritorni con la radio in onda, volte in cui la stazione è cambiata, ultimo cambio}. */
    public Object[] homeReturnStats() {
        return new Object[]{homeReturns, homeChanges, homeChangeLast};
    }

    // ---- 0.3.2 (punto 6): tasti al volante con la USB 2 -----------------------------------------------


    /** 0.3.3: la USB 2 è la sorgente in riproduzione. */
    public boolean usb2Playing() {
        return prevActive == SRC_USB2 && usb2.isPlaying();
    }

    /**
     * 1.0.2 (aggiunta F): con «Levetta: solo stazioni preferite» accesa, la radio come sorgente e almeno una preferita,
     * avanti/indietro della levetta vanno alla preferita successiva/precedente. Solo per i tasti che arrivano al launcher
     * come tasti multimediali (WheelKeys.favAvailable): il launcher li tiene per sé, la radio dell'auto non cambia
     * stazione da sola. true se gestito (il tasto non va al sistema).
     */
    public boolean onWheelFav(boolean forward, boolean option) {
        List<Station> fav = favorites;
        State s = last;
        if (!option || !WheelKeys.favAvailable() || s.source != SRC_RADIO || fav.isEmpty()) return false;
        int cur = indexOnAir(fav, s);
        int idx = FavCycle.next(fav.size(), cur, forward);
        if (idx < 0) return false;
        Station st = fav.get(idx);
        final int from = cur;
        if (bg != null) bg.post(() -> {   // il tasto è del launcher: nessun salto dell'auto da aspettare
            tune(st);
            Diag.put("verifica.levettaPreferite", "✓ opzione accesa · " + fav.size() + " preferite · " + (forward ? "avanti" : "indietro")
                    + ": " + (from < 0 ? "stazione in onda non preferita → prima" : "preferita " + (from + 1) + " → " + (idx + 1))
                    + " (" + st.label() + ")");
        });
        return true;
    }


    /** Posizione nell'elenco della stazione in onda (FM dalla frequenza, DAB dal sid), -1 se non c'è. */
    private static int indexOnAir(List<Station> list, State s) {
        boolean dab = s.radioBand == BAND_DAB;
        for (int i = 0; i < list.size(); i++) {
            Station f = list.get(i);
            if (FavCycle.same(dab, s.radioKhz, s.radioSid, f.band == BAND_DAB, f.khz, f.sid)) return i;
        }
        return -1;
    }

    /**
     * 1.0.5: avanti/indietro della levetta con la radio, sul filo bg: preferita successiva/precedente (FavCycle), senza
     * guardare l'opzione «Levetta: solo stazioni preferite» né WheelKeys.favAvailable(), che valgono solo per i tasti
     * multimediali (nella 1.0.3 e 1.0.4 bloccavano sempre il comando). Se non c'è una preferita a cui passare, o la
     * sintonia non parte, si scorre l'elenco delle stazioni: un solo comando, mai tutti e due.
     *
     * @return testo per verifica.levetta, oppure null se non è partito nessun comando
     */
    private String leverRadio(boolean forward, State s, boolean favorite) {
        noteRadioCmd("levetta");
        if (favorite) {
            List<Station> fav = s.favorites;
            int cur = indexOnAir(fav, s);
            // pressione ravvicinata: la preferita chiesta un attimo fa non è ancora in onda, si riparte da quella
            int pend = leverFav;
            if (pend >= 0 && pend < fav.size() && LeverRoute.ownChange(leverToken(s), SystemClock.uptimeMillis(), leverCmdToken, leverCmdAt)) cur = pend;
            int idx = FavCycle.target(fav.size(), cur, forward);
            if (idx >= 0 && (fav.get(idx).band != BAND_DAB || withSid(fav.get(idx)).sid != 0)) {   // DAB senza sid: non si sintonizza
                Station st = fav.get(idx);
                tunePrepare(st);
                if (tuneNow(st)) {
                    leverFav = idx;
                    return LeverRoute.route(LeverRoute.A_FAV, FavCycle.text(fav.size(), cur, idx));
                }
            }
        }
        leverFav = -1;
        if (radioMbs.controls() != null) {
            skip(forward);
            return LeverRoute.route(LeverRoute.A_RADIO_SKIP, "");
        }
        // sessione dell'app Radio non collegata: la stazione accanto nell'elenco, dal servizio radio
        radioMbs.retry(200);
        int cur = indexOnAir(s.stations, s), idx = FavCycle.target(s.stations.size(), cur, forward);
        if (idx < 0) return null;
        tunePrepare(s.stations.get(idx));
        return tuneNow(s.stations.get(idx)) ? LeverRoute.route(LeverRoute.A_RADIO_SKIP, "") : null;
    }

    // ---- 1.0.3 (punto 1): levetta destra del volante --------------------------------------------------------------
    /** 1.0.5: la prossima poll() legge subito la stazione in onda. */
    private volatile boolean leverRead;
    /** 1.0.5: ultimo avanti/indietro mandato alla radio: stazione di partenza, ora, preferita chiesta (-1 = elenco). */
    private String leverCmdToken = "";
    private long leverCmdAt;
    private int leverFav = -1;
    private int leverLastKey;
    private long leverLastAt;
    private volatile String leverVerifica = "";

    /** Token della sorgente in onda: stazione o brano (per capire se l'auto ha già fatto da sola). */
    private String leverToken(State s) {
        if (s.source == SRC_RADIO) return LeverRoute.radioToken(s.radioBand == BAND_DAB, s.radioBand, s.radioKhz, s.radioSid, s.title);
        return s.source + ":" + s.title + ":" + s.subtitle;
    }

    private static int leverKind(int src) {
        switch (src) {
            case SRC_RADIO: return LeverRoute.S_RADIO;
            case SRC_USB:
            case SRC_USB2:
            case SRC_BT:
            case SRC_ONLINE:
            case SRC_APP: return LeverRoute.S_SESSION;
            case SRC_CARPLAY:
            case SRC_AAUTO: return LeverRoute.S_PROJECTION;
            default: return LeverRoute.S_NONE;
        }
    }

    /** Fornito da chi sa della retromarcia e delle chiamate (MainActivity): true = non toccare. */
    public interface LeverGuard {
        boolean reverse();

        boolean call();
    }

    private static volatile LeverGuard leverGuard;

    public static void setLeverGuard(LeverGuard g) {
        leverGuard = g;
    }

    /**
     * Un tasto della levetta (avviso SAIC 300/299/301 dalla 1.0.4 o tasti multimediali 87/88/85/79/126/127; 297/298 sono il volume). Si ricorda sorgente e stato,
     * si aspetta fino a 500 ms: se l'auto ha già cambiato stazione/brano o stato da sola il launcher non fa niente,
     * altrimenti esegue il comando sulla sorgente in onda. Pressione lunga: un solo salto (si chiama solo alla prima
     * pressione, mai sulle ripetizioni).
     */
    public void onLever(int key, String via) {
        if (key == LeverRoute.NONE) return;
        long now = SystemClock.uptimeMillis();
        synchronized (this) {
            if (LeverRoute.duplicate(leverLastKey, leverLastAt, key, now)) return;
            leverLastKey = key;
            leverLastAt = now;
        }
        post(() -> {
            State s0 = last;
            LeverGuard g = leverGuard;
            boolean call = remoteCallActive() || g != null && g.call();
            boolean rev = Front.reverse() || g != null && g.reverse();
            String why = LeverRoute.ignored(call, rev, leverKind(s0.source));
            String name = LeverRoute.keyName(key);
            if (why != null) {
                leverRoute(name, via, "ignorato (" + why + ")", true);
                return;
            }
            String tok0 = leverToken(s0);
            boolean play0 = s0.playing;
            int src0 = s0.source;
            bg.postDelayed(() -> leverCheck(key, via, src0, tok0, play0, now, false), LeverRoute.WAIT_MS / 2);
        });
    }

    private void leverCheck(int key, String via, int src0, String tok0, boolean play0, long t0, boolean second) {
        leverRead = src0 == SRC_RADIO;
        poll();
        State s = last;
        String name = LeverRoute.keyName(key);
        boolean own = key != LeverRoute.PRESS && src0 == SRC_RADIO && LeverRoute.ownChange(tok0, t0, leverCmdToken, leverCmdAt);
        if (s.source != src0 || !own && LeverRoute.carDid(key, tok0, play0, leverToken(s), s.playing)) {
            leverRoute(name, via, "auto (da sola in " + (SystemClock.uptimeMillis() - t0) + " ms)", true);
            return;
        }
        if (!second) {
            bg.postDelayed(() -> leverCheck(key, via, src0, tok0, play0, t0, true), LeverRoute.WAIT_MS / 2);
            return;
        }
        int kind = leverKind(s.source);
        int act = LeverRoute.action(key, kind, link.active(), s.favorites.size());
        String route;
        boolean sent = true;
        String tok1 = leverToken(s);
        switch (act) {
            case LeverRoute.A_LINK: {
                String cmd = LeverRoute.linkCommand(key, s.playing);
                sent = link.command(cmd, null, 0, 0, "levetta");
                route = LeverRoute.route(act, "(" + cmd + ")");
                break;
            }
            case LeverRoute.A_FAV:
            case LeverRoute.A_RADIO_SKIP: {
                String done = leverRadio(key == LeverRoute.NEXT, s, act == LeverRoute.A_FAV);
                sent = done != null;
                route = sent ? done : LeverRoute.route(act, "");
                if (sent) {
                    leverCmdToken = tok1;
                    leverCmdAt = SystemClock.uptimeMillis();
                }
                break;
            }
            case LeverRoute.A_RADIO_PLAY:
            case LeverRoute.A_SESSION_PLAY:
                playPause();
                route = act == LeverRoute.A_RADIO_PLAY ? LeverRoute.route(act, "")
                        : LeverRoute.route(act, leverSessionName(s.source) + " (" + (s.playing ? "pausa" : "play") + ")");
                break;
            case LeverRoute.A_SESSION_SKIP:
                skip(key == LeverRoute.NEXT);
                route = LeverRoute.route(act, leverSessionName(s.source) + " (" + name + ")");
                break;
            default:
                route = "ignorato (sorgente " + sourceName(ctx, s.source) + ")";
                sent = false;
        }
        leverRoute(name, via, sent ? route : route + " · NON mandato", sent || act == LeverRoute.A_NOTHING);
        if (!sent || act == LeverRoute.A_NOTHING) return;
        if (act == LeverRoute.A_LINK) return;   // con MG4 Radio l'esito arriva da lei (verifica.collegamentoRadio)
        // verifica.levetta: entro 1,5 s (4 s con la radio, 1.0.5) deve cambiare qualcosa, altrimenti il tasto è rimasto
        // senza risposta
        boolean radioSrc = kind == LeverRoute.S_RADIO;
        leverAnswer(key, name, via, route, s.source, tok1, s.playing, radioSrc, SystemClock.uptimeMillis(), t0);
    }

    private synchronized long leverPressed() {
        return leverLastAt;
    }

    /** Controllo della risposta: con la radio una volta al secondo fino a 4 s, per le altre sorgenti dopo 1,5 s. */
    private void leverAnswer(int key, String name, String via, String route, int src1, String tok1, boolean play1, boolean radioSrc, long at, long press) {
        bg.postDelayed(() -> {
            if (leverPressed() != press) return;   // è arrivato un altro tasto: conta quello
            leverRead = radioSrc;
            poll();
            State a = last;
            if (a.source != src1 || LeverRoute.carDid(key, tok1, play1, leverToken(a), a.playing)) return;
            if (radioSrc && SystemClock.uptimeMillis() - at < LeverRoute.RADIO_ANSWER_MS) {
                leverAnswer(key, name, via, route, src1, tok1, play1, true, at, press);
                return;
            }
            leverRoute(name, via, route + " · nessuna risposta entro " + (radioSrc ? "4 s" : "1,5 s"), false);
        }, radioSrc ? LeverRoute.RADIO_STEP_MS : LeverRoute.ANSWER_MS);
    }

    private String leverSessionName(int src) {
        if (src == SRC_APP && last.appPkg != null && !last.appPkg.isEmpty()) return last.appPkg;
        Browser b = browserFor(src);
        return b != null ? b.cn.getPackageName() + " " + b.name : sourceName(ctx, src);
    }

    private void leverRoute(String key, String via, String route, boolean ok) {
        Diag.put("media.tastiVolante.instradamento", key + " (" + via + ") · " + route);
        // 1.0.4 (punto 1): ✗ anche se un comando della levetta parte da un codice del volume (297/298): non deve succedere
        int leaks = WheelKeys.volumeLeaks();
        String line = (ok && leaks == 0 ? "✓ " : "✗ ") + "ultimo tasto " + key + " (" + via + ") · sorgente " + sourceName(ctx, last.source) + " · " + route
                + " · volume ignorati " + WheelKeys.volumeIgnored() + (leaks > 0 ? " · comandi partiti dal volume " + leaks : "")
                + " · codici " + LeverRoute.codes();
        // un ✗ resta finché non arriva un altro ✗ o finché un tasto nuovo va a buon fine
        leverVerifica = line;
        Diag.put("verifica.levetta", line);
    }

    /** 1.0.2 (aggiunta E): la sorgente attiva è la USB 2 del launcher (in riproduzione o in pausa). */
    public boolean usb2Active() {
        return prevActive == SRC_USB2;
    }

    private long pressAt;

    /**
     * 1.0.2 (aggiunta E, segnalazione SWI132 R25, risposta della regia): pressione della levetta destra = play/pausa.
     * Sulla SWI132 i tasti li gestiscono i servizi dell'auto (avviso SAIC; nei log nessun tasto multimediale arriva al
     * launcher), come avanti/indietro dalla 0.3.5: il launcher fa play/pausa solo per la sua USB 2, che l'auto non
     * conosce. Niente doppi comandi sulle sorgenti dell'auto e delle app, mai cambio di sorgente o stazione.
     */
    public void onWheelPress(String via) {
        long now = SystemClock.uptimeMillis();
        if (now - pressAt < 400) return;   // doppio avviso dello stesso tasto
        pressAt = now;
        post(() -> {
            int active = prevActive;
            String what;
            if (active == SRC_USB2) {
                MediaController.TransportControls tc = usb2.controls();
                boolean was = usb2.isPlaying();
                if (tc != null) {
                    if (was) tc.pause();
                    else tc.play();
                }
                what = tc == null ? "USB 2: sessione non collegata" : "USB 2: " + (was ? "pausa" : "play");
            } else {
                what = "sorgente " + sourceName(ctx, active) + ": gestito dal sistema";
            }
            Diag.put("media.tastiVolante.instradamento", "pressione (play/pausa, " + via + ") · " + what);
            bg.postDelayed(this::poll, 800);
        });
    }

    /** 0.3.3: avanti/indietro subito alla sessione della USB 2 (dal listener dei tasti multimediali). */
    public void skipUsb2(boolean forward) {
        post(() -> {
            MediaController.TransportControls tc = usb2.controls();
            if (tc == null) {
                Diag.put("media.tastiVolante.instradamento", (forward ? "avanti" : "indietro") + " · USB 2: sessione non collegata");
                return;
            }
            if (forward) tc.skipToNext();
            else tc.skipToPrevious();
            Diag.put("media.tastiVolante.instradamento", (forward ? "avanti" : "indietro") + " · USB 2: mandato alla sessione USB 2 (tasto multimediale)");
            bg.postDelayed(this::poll, 800);
        });
    }

    /**
     * Cambia banda (FM / DAB) come l'app Radio: azione "sorgente successiva/precedente" della sessione,
     * che riprende l'ultima stazione ascoltata su quella banda. Ordine delle bande: DAB, FM, AM.
     */
    // --- ripresa automatica: dopo una notifica il sistema a volte rimette la radio al posto della musica ---
    private static final long HIJACK_WINDOW_MS = 2500, RESUME_DELAY_MS = 2500, RADIO_USER_MS = 6000;
    private int prevActive;                    // sorgente in riproduzione al giro precedente
    private int lastMedia;                     // ultima sorgente musicale in riproduzione (BT, USB, Online)
    private long lastMediaAt;                  // quando era ancora in riproduzione
    private volatile long radioUserAt;         // ultimo comando radio dato dall'utente dal launcher
    private boolean resumePending;
    private final java.util.ArrayDeque<Long> resumes = new java.util.ArrayDeque<>();

    private Browser musicBrowser(int src) {
        return src == SRC_BT ? bt : src == SRC_USB ? usb : src == SRC_USB2 ? usb2 : src == SRC_ONLINE ? online : null;
    }

    /** L'utente ha scelto o comandato la radio dal launcher: in quel caso la radio non va mai "corretta". */
    private void markRadioByUser() {
        radioUserAt = android.os.SystemClock.uptimeMillis();
        radioOpenedFlag = true;
    }

    private static volatile boolean radioOpenedFlag;

    /** 0.3.5 (punto 4): la Radio è stata aperta dall'utente (sorgente Radio scelta nel launcher o app Radio davanti). */
    public static boolean radioOpened() {
        return radioOpenedFlag;
    }

    public static void noteRadioAppOpened() {
        radioOpenedFlag = true;
    }

    /** Chiamata a ogni giro di poll(), sul thread di lavoro. */
    private void checkHijack(int active) {
        long now = android.os.SystemClock.uptimeMillis();
        if (active == SRC_BT || active == SRC_USB || active == SRC_USB2 || active == SRC_ONLINE) {
            lastMedia = active;          // vale anche se la musica è partita dall'app di sistema
            lastMediaAt = now;
        }
        boolean radioJustStarted = active == SRC_RADIO && prevActive != SRC_RADIO;
        prevActive = active;
        if (!radioJustStarted || resumePending || lastMedia == 0) return;
        Browser b = musicBrowser(lastMedia);
        if (b == null) return;
        // la musica suonava fino a un attimo fa, ora è in pausa e la radio è partita senza un comando dal launcher
        if (now - lastMediaAt > HIJACK_WINDOW_MS) return;
        if (now - radioUserAt < RADIO_USER_MS) return;
        if (chosen == SRC_RADIO && now - radioUserAt < 60_000) return;
        final int src = lastMedia;
        resumePending = true;
        bg.postDelayed(() -> resumeIfStillHijacked(src), RESUME_DELAY_MS);
    }

    private void resumeIfStillHijacked(int src) {
        long hold = MenuRapido.holdMs("ripresa automatica di " + sourceName(ctx, src));   // 0.5.8 (SWI69 0.6.9) (punto 4C)
        if (hold > 0) {
            bg.postDelayed(() -> resumeIfStillHijacked(src), hold);
            return;
        }
        resumePending = false;
        Browser b = musicBrowser(src);
        String what = sourceName(ctx, src) + " dopo cambio a RADIO";
        if (b == null || !radioMbs.isPlaying() || !b.isPaused()) return;   // risolto da solo o cambiato dall'utente
        if (android.os.SystemClock.uptimeMillis() - radioUserAt < RADIO_USER_MS) return;
        long now = android.os.SystemClock.uptimeMillis();
        while (!resumes.isEmpty() && now - resumes.peekFirst() > 60_000) resumes.pollFirst();
        if (resumes.size() >= 2) {
            Diag.put("media.ripresaAuto", what + " (saltata: già 2 riprese nell'ultimo minuto)");
            return;
        }
        resumes.addLast(now);
        MediaController.TransportControls tc = b.controls();
        if (tc == null) {
            Diag.put("media.ripresaAuto", what + " (fallita: sessione non collegata)");
            return;
        }
        tc.play();   // stesso comando di selectSource(): a mano funziona
        chosen = src;
        Diag.put("media.ripresaAuto", what + " (inviata)");
        bg.postDelayed(() -> {
            Diag.put("media.ripresaAuto", what + (b.isPlaying() ? " (riuscita)" : " (fallita)"));
            poll();
        }, 3000);
    }

    public void switchBand(int band) {
        noteRadioCmd("cambio di banda");   // 1.0.1 (punto 7b)
        chosen = SRC_RADIO;
        markRadioByUser();
        post(() -> {
            try {
                int cur = last.radioBand;
                MediaController.TransportControls tc = radioMbs.controls();
                if (tc == null) throw new RemoteException("sessione radio non collegata");
                if (cur == band) {
                    tc.play();
                } else {
                    String action;
                    if (band == BAND_FM) action = cur == BAND_DAB ? ACTION_NEXT_BAND : ACTION_PREV_BAND;
                    else action = cur == BAND_FM ? ACTION_PREV_BAND : ACTION_NEXT_BAND;
                    tc.sendCustomAction(action, null);
                    bandFromCallback = band;
                }
                Diag.put("radio.banda.scelta", cur + " → " + band);
            } catch (Exception e) {
                Diag.error("radio.banda", e.toString());
            }
            poll();
        });
    }

    /** Sintonizza una stazione dei preferiti e passa alla radio. */
    public void tune(Station st) {
        noteRadioCmd("stazione scelta");   // 1.0.1 (punto 7b)
        if (st != null && toLink("sintonizza", st, "stazione scelta")) return;   // 1.0.3 (punto 3)
        tunePrepare(st);
        post(() -> {
            tuneNow(st);
            poll();
        });
    }

    /** Prima della sintonia: ferma la ricerca FM e segna la radio come scelta dell'utente. */
    private void tunePrepare(Station st) {
        tuneAt = SystemClock.uptimeMillis();
        if (scanning && scanBand != BAND_DAB) {   // 0.5.7: stazione toccata durante la ricerca FM: si ferma lì, senza tornare indietro
            walkSeq++;
            walkActive = false;
            scanEnd(-1, "interrotta: stazione toccata durante la ricerca (" + st.label() + ")", false);
        }
        chosen = SRC_RADIO;
        markRadioByUser();
    }

    /** Stazione DAB salvata senza sid: la stessa, per nome, dall'elenco DAB (se c'è). */
    private Station withSid(Station st) {
        if (st.sid == 0) for (Station x : dabList) if (x.name.equalsIgnoreCase(st.name)) return x;
        return st;
    }

    /** Comando di sintonia al servizio radio, sul filo bg. false = non partito (servizio non collegato o errore). */
    private boolean tuneNow(Station st) {
        try {
            IBinder b = radio.binder();
            if (b == null) throw new RemoteException("servizio radio non collegato");
            if (st.band == BAND_DAB) {
                Station d = withSid(st);
                Rpc.call(b, RAD, RAD_DAB_TUNE, p -> writeDabStation(p, d));
                bandFromCallback = BAND_DAB;
            } else {
                Rpc.call(b, RAD, RAD_TUNE, p -> {
                    p.writeInt(1);             // non null
                    p.writeInt(st.khz);
                    p.writeInt(0);
                    p.writeInt(st.band);
                    p.writeString(null);       // RadioRds assente
                });
                bandFromCallback = st.band;
            }
            Diag.put("radio.sintonia", st.label());
            return true;
        } catch (Exception e) {
            Diag.error("radio.sintonia", e.toString());
            return false;
        }
    }

    // ---- elenco stazioni ---------------------------------------------------------------------

    private List<Station> loadList(String key) {
        List<Station> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) {
                Station st = Station.fromJson(a.getJSONObject(i));
                st.key = StationLogos.key(st.band, st.sid, st.khz, st.name);
                out.add(st);
            }
        } catch (Exception e) {
            Diag.error("radio.elenco", e.toString());
        }
        return out;
    }

    private void saveList(String key, List<Station> list) {
        JSONArray a = new JSONArray();
        try {
            for (Station st : list) a.put(st.toJson());
        } catch (Exception e) {
            Diag.error("radio.elenco.salva", e.toString());
        }
        sp.edit().putString(key, a.toString()).apply();
    }

    /** Unisce stazioni FM all'elenco (stessa frequenza = stessa stazione); replace = risultato di una ricerca completa. */
    private void mergeFm(List<Station> found, boolean replace) {
        java.util.Map<Integer, Station> byKhz = new java.util.TreeMap<>();
        if (!replace) for (Station st : fmList) byKhz.put(st.khz, st);
        for (Station st : found) {
            if (st.khz <= 0 || st.band == BAND_DAB) continue;
            Station old = byKhz.get(st.khz);
            if (old != null && st.name.isEmpty()) st.name = old.name;
            if (replace && old == null) {
                for (Station prev : fmList) if (prev.khz == st.khz && st.name.isEmpty()) st.name = prev.name;
            }
            st.band = BAND_FM;
            st.key = StationLogos.key(BAND_FM, 0, st.khz, st.name);
            byKhz.put(st.khz, st);
        }
        List<Station> out = new ArrayList<>(byKhz.values());
        fmList = out;
        saveList("radio_fm_elenco", out);
        Diag.put("radio.fm.elenco", out.size() + " stazioni");
    }

    /** Ogni stazione FM ascoltata con il suo nome RDS entra nell'elenco (anche senza ricerca). */
    private void rememberFm(int khz, String name) {
        rememberFm(khz, name, false);
    }

    /** allowNoName: la stazione entra anche senza nome (trovata dalla ricerca avanti/indietro). */
    private void rememberFm(int khz, String name, boolean allowNoName) {
        for (Station st : fmList) {
            if (st.khz == khz) {
                if (st.name.isEmpty() && !name.isEmpty()) {
                    st.name = name;
                    st.key = StationLogos.key(BAND_FM, 0, khz, name);
                    saveList("radio_fm_elenco", fmList);
                }
                return;
            }
        }
        if (name.isEmpty() && !allowNoName) return;
        Station st = new Station();
        st.band = BAND_FM;
        st.khz = khz;
        st.name = name;
        List<Station> one = new ArrayList<>();
        one.add(st);
        mergeFm(one, false);
    }

    // ---- 0.5.7 (SWI69 0.6.7, issue #11): tocco sull'elenco e ricerca --------------------------------------------------

    /** La ricerca FM dura al massimo 150 s (prima 120 s senza esito); senza risposta del servizio in 10 s non è partita. */
    static final long SCAN_TIMEOUT_MS = 150_000, SCAN_START_MS = 10_000, TAP_CHECK_MS = 2000;
    /** Ricerca del launcher: attesa del cambio di stazione per ogni passo, pausa per il nome RDS, passi al massimo. */
    static final long WALK_STEP_MS = 6000, WALK_DWELL_MS = 1200, WALK_SCAN_WAIT_MS = 45_000;
    static final int WALK_MAX = 80;
    private volatile long tuneAt, scanRequestedAt, scanStartedAt;
    private volatile boolean scanStartedSeen, walkActive;
    private volatile int scanBand = -1, scanFailures, scanResult = -1, tapResult = -1, tapSeq, walkSeq, walkOrig, scanStartKhz;
    private volatile String scanLast = "", tapLast = "";
    private volatile long dabEventsAtScan;

    /**
     * 0.5.7: tocco su una riga dell'elenco stazioni. Si sintonizza esattamente quella stazione (stessa frequenza FM,
     * stesso servizio DAB); 2 s dopo si rilegge la stazione in onda: se non è quella, si riprova UNA volta con la stessa
     * sintonia diretta (RAD_TUNE / RAD_DAB_TUNE) e poi si lascia stare. Log radio.tocco.
     */
    public void tuneFromList(Station st, int row, int rows) {
        final int seq = ++tapSeq;
        final String asked = st.band == BAND_DAB ? "DAB " + st.label() + " (servizio " + st.sid + ")"
                : String.format(java.util.Locale.ROOT, "FM %s %.2f MHz (%d)", st.label(), st.khz / 1000f, st.khz);
        tapLast = asked + " · riga " + (row + 1) + " di " + rows;
        Diag.put("radio.tocco", "toccata " + tapLast + " · sintonia inviata");
        tune(st);
        Handler h = bg;
        if (h != null) h.postDelayed(() -> tapCheck(st, seq, asked, false), TAP_CHECK_MS);
    }

    /** Stazione in onda letta dal servizio (FM: frequenza; DAB: servizio) e uguale/diversa da quella toccata. */
    private void tapCheck(Station st, int seq, String asked, boolean retried) {
        if (seq != tapSeq) return;   // un altro tocco nel frattempo: vale l'ultimo
        String now;
        boolean same;
        if (st.band == BAND_DAB) {
            Station d = dabCurrent;
            same = d != null && (st.sid != 0 ? d.sid == st.sid : d.name.equalsIgnoreCase(st.name));
            now = d == null ? "nessuna stazione DAB" : "DAB " + d.name + " (servizio " + d.sid + ")";
        } else {
            Station cur = readCurrentFm();
            if (cur != null) fmCurrent = cur;
            Station f = fmCurrent;
            same = f != null && f.khz == st.khz;
            now = f == null ? "non letta" : String.format(java.util.Locale.ROOT, "FM %.2f MHz (%d)", f.khz / 1000f, f.khz);
        }
        String line = "toccata " + tapLast + " · in onda dopo 2 s: " + now + " · uguale " + (same ? "sì" : "no") + " · riprovato "
                + (retried ? "sì" : "no");
        if (!same && !retried) {
            Diag.put("radio.tocco", line + " → riprovo una volta con la sintonia diretta");
            tune(st);
            Handler h = bg;
            if (h != null) h.postDelayed(() -> tapCheck(st, seq, asked, true), TAP_CHECK_MS);
            return;
        }
        tapResult = same ? 1 : 0;
        Diag.put("radio.tocco", line);
        Diag.put("verifica.radio.tocco", (same ? "✓ uguale: " : "✗ diverso: ") + line);
        post(this::poll);
    }

    /** Stazione FM in onda letta adesso dal servizio (codice 16), null se non si legge. */
    private Station readCurrentFm() {
        IBinder b = radio.binder();
        try {
            if (b != null) return Rpc.call(b, RAD, RAD_CURRENT, Rpc.NONE, p -> Rpc.readNullable(p, MediaClient::readRadioStation));
        } catch (Exception e) {
            Diag.putQuiet("radio.tocco.lettura", e.getClass().getSimpleName());
        }
        return null;
    }

    /**
     * FM: ricerca completa. DAB: aggiorna l'elenco dal servizio (codice 46, solo a richiesta). 0.5.7: è un tocco
     * dell'utente, quindi si manda sempre al servizio, anche con la radio in onda (la regola della 0.5.5 vale per le
     * richieste automatiche).
     * <p>
     * FM sulla R43: il servizio fa la ricerca (scan, codice 8). Nelle auto senza DAB (isOuterRadio) manda l'elenco
     * (onScanFinished, codice 5) e basta. Nelle auto con DAB la ricerca è "interna": l'elenco resta all'app Radio
     * (RadioStorage, stazioni pre-ricercate), il servizio non lo manda a nessuno e sintonizza la prima stazione trovata.
     * Allora il launcher legge quell'elenco da solo: ricerca avanti (seekForward, codice 2), che sulla R43 salta alla
     * stazione successiva dell'elenco pre-ricercato (getNextValidStation, in fondo torna alla prima), una stazione alla
     * volta finché torna alla prima; poi rimette la stazione di prima. Log radio.ricerca a ogni fase.
     */
    public void searchStations() {
        noteRadioCmd("ricerca delle stazioni");   // 1.0.1 (punto 7b)
        markRadioByUser();
        int band = last.radioBand;
        scanBand = band;
        scanRequestedAt = SystemClock.uptimeMillis();
        scanUntil = scanRequestedAt + (band == BAND_DAB ? 30_000 : SCAN_TIMEOUT_MS);
        scanStartedSeen = false;
        dabEventsAtScan = dabEventAt;
        scanning = true;
        final int seq = ++walkSeq;
        walkActive = false;
        Station fc = fmCurrent;
        walkOrig = fc != null && fc.khz > 0 ? fc.khz : last.radioKhz;
        post(() -> {
            try {
                IBinder b = radio.binder();
                if (b == null) throw new RemoteException("servizio radio non collegato");
                radioListWhy = "utente: ricerca / Aggiorna elenco";   // 0.5.5: unica strada che chiede l'elenco con la radio in onda
                lastAsk = "utente";
                // la riga prima della chiamata: la risposta del servizio (onScanStarted) può arrivare già durante la chiamata
                if (band == BAND_DAB) {
                    Diag.put("radio.ricerca", "richiesta DAB (utente) · inviata al servizio (codice 46)");
                    Rpc.call(b, RAD, RAD_DAB_QUERY_LIST, Rpc.NONE);
                    Handler h = bg;
                    if (h != null) h.postDelayed(this::scanTimeouts, 31_000);   // chiusura a 30 s anche senza il giro normale
                } else {
                    if (walkOrig <= 0) {   // stazione di prima non ancora letta: si legge adesso (serve per rimetterla)
                        Station cur = readCurrentFm();
                        if (cur != null && cur.khz > 0) walkOrig = cur.khz;
                    }
                    Diag.put("radio.ricerca", "richiesta FM (utente) · inviata al servizio (codice 8) · stazione di prima "
                            + String.format(java.util.Locale.ROOT, "%.2f MHz", walkOrig / 1000f));
                    Rpc.call(b, RAD, RAD_SCAN, Rpc.NONE);
                    Handler h = bg;
                    if (h != null) h.postDelayed(() -> walkWaitScan(seq), 500);
                }
            } catch (Exception e) {
                scanEnd(0, "non inviata: " + e.getClass().getSimpleName(), true);
            }
            poll();
        });
    }

    /** Fase 1: aspetta che la ricerca del servizio parta (10 s) e finisca (cambio di stazione, al massimo 45 s). */
    private void walkWaitScan(int seq) {
        if (seq != walkSeq || !scanning) return;   // finita col codice 5, interrotta o un'altra ricerca
        Handler h = bg;
        if (h == null) return;
        long now = SystemClock.uptimeMillis();
        if (!scanStartedSeen) {
            if (now - scanRequestedAt > SCAN_START_MS) {
                scanEnd(0, "non partita: nessuna risposta del servizio in 10 s (ricerca già in corso o radio senza fuoco audio)", true);
                return;
            }
            h.postDelayed(() -> walkWaitScan(seq), 500);
            return;
        }
        Station f = fmCurrent;
        boolean moved = f != null && f.khz > 0 && f.khz != scanStartKhz && now - scanStartedAt > 1000;
        if (!moved && now - scanStartedAt < WALK_SCAN_WAIT_MS) {
            h.postDelayed(() -> walkWaitScan(seq), 500);
            return;
        }
        Diag.put("radio.ricerca", "ricerca del servizio finita senza elenco (R43 con DAB: elenco tenuto dall'app Radio) · "
                + (moved ? "radio sulla prima stazione trovata" : "nessun cambio di stazione in 45 s")
                + " · il launcher legge l'elenco con la ricerca avanti");
        walkActive = true;
        List<Station> found = new ArrayList<>();
        Station first = readCurrentFm();
        if (first == null) first = fmCurrent;
        if (first != null && first.khz > 0) found.add(copyFm(first));
        walkStep(seq, found, found.isEmpty() ? 0 : found.get(0).khz, 0);
    }

    /** Fase 2: un passo della ricerca avanti; si ferma quando torna a una stazione già vista (giro completo). */
    private void walkStep(int seq, List<Station> found, int prevKhz, int steps) {
        if (seq != walkSeq || !walkActive) return;
        if (steps >= WALK_MAX || SystemClock.uptimeMillis() > scanUntil - 5000) {
            walkFinish(seq, found, false, steps >= WALK_MAX ? "fermata dopo " + WALK_MAX + " passi" : "tempo massimo");
            return;
        }
        IBinder b = radio.binder();
        try {
            if (b == null) throw new RemoteException("servizio radio non collegato");
            Rpc.call(b, RAD, RAD_SEEK_FWD, Rpc.NONE);
        } catch (Exception e) {
            walkFinish(seq, found, false, "ricerca avanti non riuscita: " + e.getClass().getSimpleName());
            return;
        }
        walkWait(seq, found, prevKhz, steps, SystemClock.uptimeMillis());
    }

    /** Aspetta il cambio di stazione dopo la ricerca avanti (callback 1/9, o lettura diretta dopo 3 s). */
    private void walkWait(int seq, List<Station> found, int prevKhz, int steps, long since) {
        if (seq != walkSeq || !walkActive) return;
        Handler h = bg;
        if (h == null) return;
        long waited = SystemClock.uptimeMillis() - since;
        Station f = fmCurrent;
        if ((f == null || f.khz == prevKhz) && waited > 3000) {
            Station r = readCurrentFm();
            if (r != null) fmCurrent = f = r;
        }
        if (f != null && f.khz > 0 && f.khz != prevKhz) {
            int khz = f.khz;
            for (Station x : found) {
                if (x.khz == khz) {   // tornata a una stazione già vista: giro completo
                    walkFinish(seq, found, true, "giro completo");
                    return;
                }
            }
            found.add(copyFm(f));
            Diag.putQuiet("radio.ricerca.passo", found.size() + " stazioni · ultima " + String.format(java.util.Locale.ROOT, "%.2f MHz", khz / 1000f));
            // breve pausa sulla stazione: arriva il nome RDS (codice 19) e il giro normale lo ricorda
            h.postDelayed(() -> walkStep(seq, found, khz, steps + 1), WALK_DWELL_MS);
            return;
        }
        if (waited > WALK_STEP_MS) {
            walkFinish(seq, found, found.size() >= 2, "nessuna stazione nuova in 6 s");
            return;
        }
        h.postDelayed(() -> walkWait(seq, found, prevKhz, steps, since), 250);
    }

    private static Station copyFm(Station f) {
        Station st = new Station();
        st.band = BAND_FM;
        st.khz = f.khz;
        st.name = f.name == null ? "" : f.name;
        return st;
    }

    /** Fine della ricerca del launcher: elenco salvato, stazione di prima rimessa, esito nel log. */
    private void walkFinish(int seq, List<Station> found, boolean complete, String why) {
        if (seq != walkSeq) return;
        walkActive = false;
        // nomi RDS già ricordati durante il giro
        for (Station st : found) for (Station old : fmList) if (old.khz == st.khz && st.name.isEmpty()) st.name = old.name;
        if (found.size() >= 2) {
            mergeFm(found, complete);
            fmListFrom = "servizio radio (ricerca)";
            LogoPacks.noteStations(BAND_FM, found);
        }
        int back = walkOrig;
        boolean tunedBack = false;
        IBinder b = radio.binder();
        if (back > 0 && b != null) {
            try {
                Rpc.call(b, RAD, RAD_TUNE, p -> {
                    p.writeInt(1);             // non null
                    p.writeInt(back);
                    p.writeInt(0);
                    p.writeInt(BAND_FM);
                    p.writeString(null);       // RadioRds assente
                });
                tunedBack = true;
            } catch (Exception e) {
                Diag.error("radio.ricerca.ritorno", e.getClass().getSimpleName());
            }
        }
        String tail = " · " + why + (tunedBack ? String.format(java.util.Locale.ROOT, " · rimessa la stazione di prima (%.2f MHz)", back / 1000f) : "");
        if (found.size() >= 2) scanEnd(1, "finita con " + found.size() + " stazioni (lette con la ricerca avanti)" + tail, false);
        else scanEnd(0, "scaduta: " + found.size() + " stazioni lette" + tail, true);
    }

    /**
     * 0.5.7: scadenze, a ogni giro. DAB: la R43 non manda l'elenco ai client (nei log SWI132 nessuna risposta al codice
     * 46); si chiude a 30 s, riuscita se nel frattempo il sintonizzatore DAB ha dato segni di vita. FM: il tempo massimo
     * (la ricerca del launcher si chiude da sola prima; questo è il ripiego).
     */
    private void scanTimeouts() {
        if (!scanning) return;
        long now = SystemClock.uptimeMillis();
        if (scanBand == BAND_DAB) {
            if (now - scanRequestedAt > 30_000) {
                boolean alive = dabEventAt > dabEventsAtScan;
                scanEnd(alive ? 1 : 0, alive ? "finita: elenco non mandato dal servizio (R43), " + dabList.size()
                        + " stazioni DAB note (sintonizzate e ricordate)" : "scaduta: nessuna risposta del sintonizzatore DAB in 30 s", !alive);
            }
        } else if (now > scanUntil + 10_000) {
            walkSeq++;
            walkActive = false;
            scanEnd(0, "scaduta: tempo massimo della ricerca", true);
        }
    }

    /** 0.5.7: fine della ricerca (1 = finita, 0 = non riuscita, -1 = interrotta da una sintonia: non conta). */
    private void scanEnd(int result, String why, boolean warn) {
        scanning = false;
        scanUntil = 0;
        List<Station> list = scanBand == BAND_DAB ? dabList : fmList;
        String src = scanBand == BAND_DAB ? dabListFrom : fmListFrom;
        String line = why + " · elenco riletto: " + list.size() + " stazioni (fonte " + src + ")";
        if (warn) scanFailures++;
        if (result >= 0) {
            scanResult = result;
            scanLast = line;
            Diag.put("verifica.radio.ricerca", (result == 1 ? "✓ " : "✗ ") + line);
        }
        Diag.put("radio.ricerca", line + (warn ? " · avviso «Ricerca non riuscita»" : ""));
        listNote = "";   // la riga radio.elenco si riscrive al prossimo giro
        post(this::poll);
    }

    /** 0.5.7: per il Controllo funzioni: {esito ultimo tocco (-1/0/1), riga, esito ultima ricerca (-1/0/1), riga}. */
    public Object[] radioChecks() {
        return new Object[]{tapResult, Diag.value("radio.tocco"), scanResult, scanLast};
    }

    /** Aggiunge o toglie dai preferiti una stazione dell'elenco. @return true se ora è tra i preferiti */
    public boolean toggleFavorite(Station st) {
        List<Station> list = new ArrayList<>(favorites);
        for (int i = 0; i < list.size(); i++) {
            Station f = list.get(i);
            boolean same = st.band == BAND_DAB ? f.band == BAND_DAB && (f.sid == st.sid || f.key.equals(st.key))
                    : f.band != BAND_DAB && f.khz == st.khz;
            if (same) {
                list.remove(i);
                saveFavorites(list);
                post(this::poll);
                return false;
            }
        }
        Station c = new Station();
        c.band = st.band;
        c.khz = st.khz;
        c.sid = st.sid;
        c.eid = st.eid;
        c.index = st.index;
        c.pty = st.pty;
        c.type = st.type;
        c.channel = st.channel;
        c.name = st.name;
        c.ensemble = st.ensemble;
        c.key = st.key;
        c.logo = st.logo;
        list.add(c);
        saveFavorites(list);
        post(this::poll);
        return true;
    }

    /** true se la stazione dell'elenco è già tra i preferiti. */
    public boolean isFavorite(Station st) {
        for (Station f : favorites) {
            if (st.band == BAND_DAB ? f.band == BAND_DAB && (f.sid == st.sid || f.key.equals(st.key))
                    : f.band != BAND_DAB && f.khz == st.khz) return true;
        }
        return false;
    }

    // ---- preferiti radio del launcher ------------------------------------------------------

    private void loadFavorites() {
        List<Station> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("radio_preferiti", "[]"));
            for (int i = 0; i < a.length(); i++) {
                Station st = Station.fromJson(a.getJSONObject(i));
                st.key = StationLogos.key(st.band, st.sid, st.khz, st.name);
                out.add(st);
            }
        } catch (Exception e) {
            Diag.error("radio.preferiti", e.toString());
        }
        favorites = out;
    }

    private void saveFavorites(List<Station> list) {
        JSONArray a = new JSONArray();
        try {
            for (Station st : list) a.put(st.toJson());
        } catch (Exception e) {
            Diag.error("radio.preferiti.salva", e.toString());
        }
        sp.edit().putString("radio_preferiti", a.toString()).apply();
        List<Station> before = favorites;
        favorites = list;
        Diag.put("radio.preferiti", list.size() + " stazioni");
        // 0.5.3 (SWI68 1.3.3, blocco 1): unione nella cartella comune, con le stazioni tolte (spariscono per tutte e due
        // le app). Thread bg: file e blocco mai sul thread dello schermo.
        if (sharedOn) {
            java.util.Set<String> gone = new java.util.HashSet<>();
            for (Station x : before) gone.add(sharedKey(x));
            for (Station x : list) gone.remove(sharedKey(x));
            post(() -> writeShared(SharedMg4.radioFavorites(), list, gone, true));
        }
    }

    // ---- 0.5.3 (SWI68 1.3.3, blocco 1): cartella comune MG4/radio (solo SWI69/SWI132) ----------------------------
    //
    // MG4/radio/preferiti.json e MG4/radio/dab-elenco.json: {"formato":1,"stazioni":[{band,khz,sid,eid,index,pty,type,
    // channel,name,ensemble}]} (stessi campi di Station.toJson, gli stessi che il launcher usa per sintonizzare: band 1 FM,
    // 4 DAB; khz per l'FM; per il DAB sid, eid, index, type, channel, nome ed ensemble di RadioDabStation). Chiave di una
    // stazione: "fm:<khz>" oppure "dab:<sid>" (senza sid "dab:<nome>").

    /** Cartella comune in uso per preferiti ed elenco DAB (false = preferenze del launcher, come prima). */
    private volatile boolean sharedOn;
    private long sharedFavStamp = -1, sharedDabStamp = -1, sharedCheckAt;

    static String sharedKey(Station x) {
        if (x.band == BAND_DAB) return x.sid != 0 ? "dab:" + x.sid : "dab:" + x.name.trim().toLowerCase(java.util.Locale.ROOT);
        return "fm:" + x.khz;
    }

    private static String sharedKey(JSONObject o) {
        return sharedKey(Station.fromJson(o));
    }

    /** Spostamento una tantum delle liste delle preferenze e prima lettura dalla cartella comune. Thread bg. */
    private void setupShared() {
        if (!SharedMg4.usable(ctx)) {
            sharedOn = false;
            Diag.put("radio.condivisa.radio", "preferenze del launcher (cartella comune non usabile: " + SharedMg4.lastCheck() + ")");
            return;
        }
        if (!sp.getBoolean("spostamentoRadio053", false)) {
            try {
                int nf = favorites.size(), nd = dabList.size();
                int inF = SharedMg4.readStations(SharedMg4.radioFavorites()).length();
                int inD = SharedMg4.readStations(SharedMg4.radioDab()).length();
                JSONArray f = SharedMg4.updateStations(SharedMg4.radioFavorites(), toJson(favorites), null, MediaClient::sharedKey);
                JSONArray d = SharedMg4.updateStations(SharedMg4.radioDab(), toJson(dabList), null, MediaClient::sharedKey);
                sp.edit().putBoolean("spostamentoRadio053", true).apply();
                Diag.put("radio.condivisa.spostamento.radio", "fatto: preferiti " + nf + " dal launcher + " + inF + " già nella cartella comune = "
                        + f.length() + " · elenco DAB " + nd + " + " + inD + " = " + d.length());
            } catch (Exception e) {
                Diag.put("radio.condivisa.spostamento.radio", "non finito: " + e.getClass().getSimpleName() + " · si riprova al prossimo avvio; intanto preferenze del launcher");
                sharedOn = false;
                return;
            }
        }
        sharedOn = true;
        sharedFavStamp = sharedDabStamp = -1;
        syncShared();
        Diag.put("radio.condivisa.radio", "cartella comune " + SharedMg4.radio().getPath() + " · preferiti " + favorites.size() + " · elenco DAB " + dabList.size());
    }

    /** Rilegge i file della cartella comune se sono cambiati (per esempio li ha scritti MG4 Radio). Thread bg, ogni 5 s al massimo. */
    private void syncShared() {
        if (!sharedOn) return;
        long now = SystemClock.uptimeMillis();
        if (sharedFavStamp >= 0 && now - sharedCheckAt < 5000) return;
        sharedCheckAt = now;
        java.io.File ff = SharedMg4.radioFavorites(), fd = SharedMg4.radioDab();
        long mf = ff.lastModified(), md = fd.lastModified();
        if (mf != sharedFavStamp) {
            sharedFavStamp = mf;
            if (mf > 0) {
                List<Station> l = fromJson(SharedMg4.readStations(ff));
                if (!l.equals(favorites)) radioListWhy = "cartella comune (MG4 Radio)";   // 0.5.5
                favorites = l;
                mirror("radio_preferiti", l);
                Diag.putQuiet("radio.preferiti", l.size() + " stazioni (cartella comune)");
            }
        }
        if (md != sharedDabStamp) {
            sharedDabStamp = md;
            if (md > 0) {
                List<Station> l = fromJson(SharedMg4.readStations(fd));
                java.util.Collections.sort(l, (x, y) -> x.name.compareToIgnoreCase(y.name));
                if (!l.isEmpty()) {
                    if (l.size() != dabList.size()) radioListWhy = "cartella comune (MG4 Radio)";   // 0.5.5
                    dabList = l;
                    mirror("radio_dab_elenco", l);
                }
            }
        }
    }

    /** Elenco DAB: preferenze come prima e, con la cartella comune, unione (le stazioni sentite non si tolgono). */
    private void saveDab(List<Station> out) {
        saveList("radio_dab_elenco", out);
        if (sharedOn) post(() -> writeShared(SharedMg4.radioDab(), out, null, false));
    }

    /** Scrittura con unione nella cartella comune e rilettura del risultato. Thread bg. */
    private void writeShared(java.io.File f, List<Station> list, java.util.Collection<String> remove, boolean fav) {
        try {
            JSONArray merged = SharedMg4.updateStations(f, toJson(list), remove, MediaClient::sharedKey);
            List<Station> l = fromJson(merged);
            if (fav) {
                favorites = l;
                sharedFavStamp = f.lastModified();
                mirror("radio_preferiti", l);
            } else {
                java.util.Collections.sort(l, (x, y) -> x.name.compareToIgnoreCase(y.name));
                dabList = l;
                sharedDabStamp = f.lastModified();
                mirror("radio_dab_elenco", l);
            }
            post(this::poll);
        } catch (Exception e) {
            Diag.error("radio.condivisa.radio", (fav ? "preferiti" : "elenco DAB") + " non salvati nella cartella comune: " + e.getClass().getSimpleName());
        }
    }

    /** Copia nelle preferenze (resta pronta se un giorno la cartella comune non si potesse usare). */
    private void mirror(String key, List<Station> list) {
        JSONArray a = new JSONArray();
        try {
            for (Station st : list) a.put(st.toJson());
        } catch (Exception ignored) {
        }
        sp.edit().putString(key, a.toString()).apply();
    }

    private static List<JSONObject> toJson(List<Station> list) throws Exception {
        List<JSONObject> out = new ArrayList<>();
        for (Station st : list) out.add(st.toJson());
        return out;
    }

    private static List<Station> fromJson(JSONArray a) {
        List<Station> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Station st = Station.fromJson(o);
            st.key = StationLogos.key(st.band, st.sid, st.khz, st.name);
            out.add(st);
        }
        return out;
    }

    /**
     * Aggiunge ai preferiti la stazione in onda, o la toglie se c'è già.
     * @return true se ora è tra i preferiti, false se è stata tolta, null se non c'è una stazione valida
     */
    public Boolean toggleCurrentFavorite() {
        State s = last;
        if (s.source != SRC_RADIO || s.stationKey.isEmpty()) return null;
        List<Station> list = new ArrayList<>(favorites);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).key.equals(s.stationKey)) {
                list.remove(i);
                saveFavorites(list);
                post(this::poll);
                return false;
            }
        }
        Station st;
        if (s.radioBand == BAND_DAB) {
            Station d = currentDab(s.title);
            if (d == null || d.sid == 0) return null;
            st = new Station();
            st.band = BAND_DAB;
            st.pty = d.pty;
            st.name = d.name.isEmpty() ? s.title : d.name;
            st.sid = d.sid;
            st.ensemble = d.ensemble;
            st.eid = d.eid;
            st.index = d.index;
            st.type = d.type;
            st.channel = d.channel;
        } else {
            Station f = fmCurrent;
            if (f == null || f.khz <= 0) return null;
            st = new Station();
            st.band = f.band;
            st.khz = f.khz;
            st.name = s.title.equals(s.radioFreq + " " + s.radioUnit) ? "" : s.title;
        }
        st.key = s.stationKey;
        st.logo = s.logo;
        list.add(st);
        saveFavorites(list);
        post(this::poll);
        return true;
    }

    public void removeFavorite(Station st) {
        List<Station> list = new ArrayList<>(favorites);
        list.remove(st);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).key.equals(st.key)) list.remove(i);
        saveFavorites(list);
        post(this::poll);
    }

    private void refreshLogosSoon() {
        post(this::poll);
    }

    // ---- play / pausa / salto ------------------------------------------------------------------

    public void playPause() {
        if (toLink(last.playing ? "pausa" : "play", null, "tasto della home")) return;   // 1.0.3 (punto 3)
        if (last.source == SRC_RADIO) markRadioByUser();
        post(() -> {
            State s = last;
            try {
                if (s.source == SRC_CARPLAY || s.source == SRC_AAUTO) {
                    remotePlay(!remote.isPlaying());
                } else if (s.source == SRC_APP) {
                    if (s.playing) appControls().pause();
                    else appControls().play();
                } else if (s.source == SRC_RADIO && !s.playing) {
                    // 0.3.1: Play sulla radio = avvio vero della radio, come la scelta della sorgente
                    chosen = SRC_RADIO;
                    startRadio("tasto Play", 0);
                } else {
                    Browser b = browserFor(s.source);
                    MediaController.TransportControls tc = b == null ? null : b.controls();
                    if (s.source == SRC_BT && !s.playing) requestBtSource();
                    if (tc != null) {
                        if (s.playing) tc.pause();
                        else tc.play();
                    }
                    if (s.source == SRC_BT) btCommandResult(s.playing ? "pausa" : "play", tc != null, !s.playing);
                }
            } catch (Exception e) {
                Diag.error("media.play", e.toString());
            }
            poll();
        });
    }

    /** 0.3.1: esito dei comandi Bluetooth della card media (media.bt.comandi); wantPlaying null = salto brano. */
    private void btCommandResult(String what, boolean sent, Boolean wantPlaying) {
        if (!sent) {
            Diag.put("media.bt.comandi", what + " · NON inviato (sessione Bluetooth non collegata)");
            bt.retry(200);
            return;
        }
        String title = last.title;
        bg.postDelayed(() -> {
            String res;
            if (wantPlaying != null) res = bt.isPlaying() == wantPlaying ? "ok" : "nessun effetto (" + bt.stateName() + ")";
            else {
                MediaController c = bt.controller;
                MediaMetadata m = c == null ? null : c.getMetadata();
                String now = m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_TITLE));
                res = now.isEmpty() ? "inviato (il telefono non manda il titolo)" : !now.equals(title) ? "ok (brano cambiato)" : "inviato, brano uguale";
            }
            Diag.put("media.bt.comandi", what + " · " + res);
            poll();
        }, 1200);
    }

    public void skip(boolean forward) {
        noteRadioCmd("avanti/indietro");   // 1.0.1 (punto 7b)
        if (toLink(forward ? "avanti" : "indietro", null, "tasto della home")) return;   // 1.0.3 (punto 3)
        if (last.source == SRC_RADIO) markRadioByUser();
        post(() -> {
            State s = last;
            try {
                if (s.source == SRC_CARPLAY || s.source == SRC_AAUTO) {
                    // CarPlay / Android Auto: sempre i tasti del servizio RemoteUI, come la home originale
                    if (!remoteKey(forward ? "avanti" : "indietro", forward ? 7 : 8, forward ? 11 : 12)) {
                        MediaController.TransportControls tc = remote.controls();
                        if (tc != null) {
                            if (forward) tc.skipToNext();
                            else tc.skipToPrevious();
                            Diag.put("carplay.tasto", (forward ? "avanti" : "indietro") + " · RemoteUI non collegato: MediaController");
                        }
                    }
                } else if (s.source == SRC_APP) {
                    if (forward) appControls().skipToNext();
                    else appControls().skipToPrevious();
                } else {
                    // 1.0.2 (allineamento, punto comune 4): il tocco breve resta il salto di prima (sessione dell'app
                    // Radio); la ricerca FM si fa tenendo premuto ‹/› (seekHold)
                    if (s.source == SRC_RADIO && s.radioBand == BAND_FM)
                        Diag.put("verifica.radioRicerca", "· tasto " + (forward ? "›" : "‹") + " tocco breve · stazione "
                                + (forward ? "successiva" : "precedente") + " come prima; per la ricerca si tiene premuto");
                    Browser b = browserFor(s.source);
                    MediaController.TransportControls tc = b == null ? null : b.controls();
                    if (tc != null) {
                        if (forward) tc.skipToNext();
                        else tc.skipToPrevious();
                    }
                    if (s.source == SRC_BT) btCommandResult(forward ? "avanti" : "indietro", tc != null, null);
                }
            } catch (Exception e) {
                Diag.error("media.salto", e.toString());
            }
            poll();
        });
    }

    /**
     * 1.0.2 (punto 4, allineamento dei 4 launcher punto comune 4, regola della SWI68): ricerca FM tenendo premuto ‹/›
     * per 0,5 s. Sulla SWI132 il servizio radio originale (IRadioManager seekForward 2 / seekBackward 3, R43) cerca da
     * solo fino alla prima stazione valida e lì si ferma: al rilascio non c'è un comando di fine da mandare. Ripiego
     * (dalla SWI133, solo per la pressione lunga): se dopo 4 s la frequenza non è cambiata, stazione successiva o
     * precedente come il tocco breve. Solo FM, mai il DAB.
     */
    public void seekHold(boolean forward, boolean start, String why) {
        if (!start) {
            Diag.putQuiet("radio.ricercaRilascio", "tasto " + (forward ? "›" : "‹") + " " + why
                    + ": la ricerca della radio originale si ferma da sola sulla prima stazione valida");
            return;
        }
        if (toLink(forward ? "cerca_su" : "cerca_giu", null, "tasto tenuto premuto")) return;   // 1.0.3 (punto 3)
        post(() -> {
            State s = last;
            if (s.source != SRC_RADIO || s.radioBand != BAND_FM) {
                Diag.put("verifica.radioRicerca", "· tasto " + (forward ? "›" : "‹") + " tenuto premuto · non inviato: sorgente non FM");
                return;
            }
            noteRadioCmd("ricerca");
            markRadioByUser();
            seekFm(forward, s, why);
        });
    }

    /** Un passo di ricerca FM e verifica.radioRicerca (tasto, comando, esito dopo 4 s, ripiego). */
    private void seekFm(boolean forward, State s, String why) {
        String key = (forward ? "›" : "‹") + " " + why;
        int code = forward ? RAD_SEEK_FWD : RAD_SEEK_BACK;
        int before = s.radioKhz;
        IBinder b = radio.binder();
        if (b == null) {
            Diag.put("verifica.radioRicerca", "✗ tasto " + key + " · servizio radio non collegato: comando non inviato");
            return;
        }
        try {
            Rpc.call(b, RAD, code, Rpc.NONE);
        } catch (Exception e) {
            Diag.put("verifica.radioRicerca", "✗ tasto " + key + " · " + (forward ? "seekForward" : "seekBackward") + " (" + code
                    + ") non riuscito: " + e.getClass().getSimpleName());
            return;
        }
        final int seq = ++seekSeq;
        if (bg != null) bg.postDelayed(() -> {
            if (seq != seekSeq) return;   // un altro tasto nel frattempo: vale l'ultimo
            int after = last.radioKhz;
            boolean moved = after > 0 && after != before;
            String fb = "";
            if (!moved && last.source == SRC_RADIO && last.radioBand == BAND_FM) {
                // ripiego (solo pressione lunga): stazione successiva/precedente come il tocco breve
                try {
                    Browser br = browserFor(SRC_RADIO);
                    MediaController.TransportControls tc = br == null ? null : br.controls();
                    if (tc != null) {
                        if (forward) tc.skipToNext();
                        else tc.skipToPrevious();
                        fb = " · ripiego: stazione " + (forward ? "successiva" : "precedente");
                    } else fb = " · ripiego non possibile (sessione della radio non collegata)";
                } catch (Exception e) {
                    fb = " · ripiego non riuscito: " + e.getClass().getSimpleName();
                }
            }
            Diag.put("verifica.radioRicerca", (moved ? "✓ " : "✗ ") + "tasto " + key + " · " + (forward ? "seekForward" : "seekBackward")
                    + " (" + code + ") inviato al servizio radio · " + mhz(before) + " → " + mhz(after)
                    + (moved ? "" : " · frequenza non cambiata in 4 s") + fb);
        }, 4000);
    }

    private int seekSeq;

    private static String mhz(int khz) {
        return khz <= 0 ? "?" : String.format(java.util.Locale.ROOT, "%.2f MHz", khz / 1000f);
    }

    /**
     * Play o pausa per CarPlay / Android Auto. Come la home originale (CPAAModel.mediaControlCPAA) si manda sempre il
     * tasto del servizio RemoteUI: 20 premuto / 21 rilasciato, un tasto unico che commuta. Per questo si preme solo se
     * lo stato attuale della sessione è diverso da quello voluto (altrimenti scegliendo la sorgente CarPlay la musica
     * andrebbe in pausa). Il MediaController di Android si usa solo se il servizio RemoteUI non è collegato: molti
     * adattatori wireless (es. AutoKit) lo ignorano.
     */
    private void remotePlay(boolean play) throws RemoteException {
        boolean playingNow = remote.isPlaying();
        if (playingNow == play) {
            Diag.put("carplay.tasto", (play ? "play" : "pausa") + " · già " + remote.stateName() + ": nessun tasto");
            return;
        }
        if (remoteKey(play ? "play" : "pausa", 20, 21)) return;
        MediaController.TransportControls tc = remote.controls();
        if (tc != null) {
            if (play) tc.play();
            else tc.pause();
            Diag.put("carplay.tasto", (play ? "play" : "pausa") + " · RemoteUI non collegato: MediaController");
        } else {
            Diag.put("carplay.tasto", (play ? "play" : "pausa") + " · né RemoteUI né sessione collegati");
        }
    }

    /** Tasto media del servizio RemoteUI (sendMediaPlayControlKey, transazione 18): premuto e poi rilasciato. */
    private boolean remoteKey(String what, int down, int up) {
        IBinder r = rui.binder();
        if (r == null) return false;
        try {
            Integer a = Rpc.call(r, RUI, RUI_MEDIA_KEY, p -> p.writeInt(down), Parcel::readInt);
            Integer b = Rpc.call(r, RUI, RUI_MEDIA_KEY, p -> p.writeInt(up), Parcel::readInt);
            Diag.put("carplay.tasto", what + " · sendMediaPlayControlKey " + down + "/" + up + " → " + a + "/" + b);
            return true;
        } catch (Exception e) {
            Diag.error("carplay.tasto", what + ": " + e);
            return false;
        }
    }

    // ---- 0.3.9 (tasti ★ del volante, StarKeys) -----------------------------------------------------------------

    /** Tasto ★ "sorgente successiva": Radio → USB → USB 2 → Bluetooth → CarPlay/Android Auto, solo quelle disponibili. */
    public static String keyNextSource() {
        MediaClient m = instanceNow;
        if (m == null) return "servizi media non pronti";
        State s = m.last;
        java.util.List<Integer> av = new java.util.ArrayList<>();
        av.add(SRC_RADIO);
        if (m.usb.ready() && m.usbPortAvailable("usb1AvailableStatus")) av.add(SRC_USB);
        if (m.usb2.ready() && m.usbPortAvailable("usb2AvailableStatus")) av.add(SRC_USB2);
        if (m.btState() == android.bluetooth.BluetoothProfile.STATE_CONNECTED) av.add(SRC_BT);
        if (s.deviceType != 0) av.add(s.deviceType == DEV_AAUTO ? SRC_AAUTO : SRC_CARPLAY);
        int cur = m.chosen != 0 ? m.chosen : s.source;
        int i = av.indexOf(cur);
        int next = av.get((i + 1) % av.size());
        if (next == SRC_CARPLAY || next == SRC_AAUTO) m.projectionAudio(next);
        else m.selectSource(next);
        return sourceName(m.ctx, cur) + " → " + sourceName(m.ctx, next);
    }

    /** Tasto ★ "CarPlay / Android Auto": apre la proiezione se il telefono è collegato. */
    public static String keyProjection() {
        MediaClient m = instanceNow;
        if (m == null) return "servizi media non pronti";
        if (m.last.deviceType == 0) return "nessun telefono collegato";
        return m.openProjection() ? "aperto" : "non aperto";
    }

    /** Apre CarPlay o Android Auto a schermo intero. */
    public boolean openProjection() {
        if (!Front.canTakeFront(ctx, "CarPlay/Android Auto a tutto schermo", true)) return false;   // 0.6.1 (SWI68 1.4.0, punto 1)
        AaConnect.userOpened();   // 0.5.8 (SWI68 1.3.7): aperta dall'utente: niente riquadro automatico
        // 1.1.0: se AA/CarPlay è nel riquadro mappe (schermo virtuale) lo si chiude prima, così si apre davvero a tutto
        // schermo e non resta "agganciato" allo schermo del riquadro
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper())
            com.mg4.launcher.ui.NavWindow.releaseActive("AA/CarPlay aperto a tutto schermo");
        int type = last.deviceType;
        Intent i = new Intent(Intent.ACTION_MAIN);
        if (type == DEV_AAUTO) {
            i.setComponent(new ComponentName("com.allgo.app.androidauto", "com.allgo.app.androidauto.ProjectionActivity"));
        } else {
            i.setComponent(new ComponentName("com.allgo.carplay.service", "com.allgo.carplay.service.CarPlayActivity"));
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(i);
            return true;
        } catch (Exception e) {
            Diag.error("carplay.apri", e.toString());
            return false;
        }
    }

    /** Apre l'app di navigazione di CarPlay/AA (launchApp 2, tipo dispositivo). */
    public void openRemoteNavigation() {
        int type = last.deviceType;
        post(() -> {
            try {
                Rpc.call(rui.binder(), RUI, RUI_LAUNCH_APP, p -> {
                    p.writeInt(2);
                    p.writeInt(type);
                }, Parcel::readInt);
            } catch (Exception e) {
                Diag.error("carplay.navigazione", e.toString());
            }
        });
    }

    // ------------------------------------------------------------------------------------------
    // CarPlay / Android Auto: indicazioni di navigazione dalla sessione remota
    // ------------------------------------------------------------------------------------------

    private final MediaController.Callback remoteCallback = new MediaController.Callback() {
        @Override
        public void onSessionEvent(String event, Bundle extras) {
            if ("ACTION_CARPLAY_NAVI_METADATA".equals(event) && extras != null) {
                tbt = extras;
                Diag.put("carplay.navigazione", extras.toString());
            }
        }

        @Override
        public void onExtrasChanged(Bundle extras) {
            if (extras != null && extras.containsKey("IS_TBT_ACTIVE")) tbt = extras;
        }

        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            post(MediaClient.this::poll);
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            post(MediaClient.this::poll);
        }

        @Override
        public void onSessionDestroyed() {
            remote.retry(5000);
        }
    };
}
