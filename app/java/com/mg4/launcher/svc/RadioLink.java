// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * 1.0.3 (punto 3): collegamento con MG4 Radio (contratto versione 1, ALLEGATO 3 del prompt). MG4 Radio è la fonte: il
 * launcher legge stazione, nome già pulito, testo RDS/DLS, preferite e loghi dal suo provider (sola lettura) e le manda
 * i comandi con un broadcast esplicito. Niente giro di letture continuo: ContentObserver su /stato e /preferite, più una
 * rilettura ogni 30 s solo con la radio a schermo (scelta di Ernesto del 28/12). Se il provider non risponde entro 5 s
 * il launcher torna a fare da solo e riprova al prossimo cambio di sorgente. Regole in {@link RadioLinkLogic}.
 */
public final class RadioLink {
    /** Stato letto da /stato. */
    public static final class Snapshot {
        public String banda = "";
        public int frequenza;
        public long sid, eid;
        public int indice, canale;
        public String nome = "", testo = "", logo = "", genere = "";
        public boolean playing, preferita, pronta;
        public int pty;
        public Bitmap logoBmp;
    }

    /** Preferita letta da /preferite. */
    public static final class Fav {
        public int posizione;
        public String nome = "", banda = "", logo = "";
        public int frequenza;
        public long sid, eid;
        public int indice, canale;
        public Bitmap logoBmp;
    }

    private final Context ctx;
    private final Runnable onChange;
    private final Handler h;
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> new Thread(r, "mg4-radiolink-io"));
    private volatile Snapshot state;
    private volatile List<Fav> favs = new ArrayList<>();
    private volatile String source = "";
    private volatile long failedAt, lastReadAt;
    private volatile boolean retry = true, observing, receiver;
    private final java.util.Map<String, Bitmap> logoCache = new java.util.LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(java.util.Map.Entry<String, Bitmap> e) {
            return size() > 40;
        }
    };
    private int cmdCount, cmdOk;
    private String lastCmd = "", lastResult = "";
    private long readCount;

    public RadioLink(Context c, Runnable onChange) {
        ctx = c.getApplicationContext();
        this.onChange = onChange;
        HandlerThread t = new HandlerThread("mg4-radiolink");
        t.start();
        h = new Handler(t.getLooper());
    }

    // ---- presenza e fonte -----------------------------------------------------------------------

    private int metaVersion() {
        try {
            android.content.pm.ApplicationInfo ai = ctx.getPackageManager().getApplicationInfo(RadioLinkLogic.PKG,
                    android.content.pm.PackageManager.GET_META_DATA);
            return ai.metaData == null ? 0 : ai.metaData.getInt(RadioLinkLogic.META, 0);
        } catch (Throwable e) {
            return -1;   // non installata
        }
    }

    private boolean permission() {
        return ctx.checkSelfPermission(RadioLinkLogic.PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    /** Ricalcola la fonte e la scrive nel log quando cambia. */
    private synchronized String evaluate() {
        int meta = metaVersion();
        boolean installed = meta >= 0;
        String src = RadioLinkLogic.source(installed, Math.max(0, meta), installed && permission(), failedAt, retry);
        if (!src.equals(source)) {
            source = src;
            Diag.put("radio.fonte", src);
            if (!RadioLinkLogic.linked(src)) {
                state = null;
                favs = new ArrayList<>();
            }
            verifica();
        }
        return src;
    }

    /** true se il launcher prende la radio da MG4 Radio (e ha già letto lo stato). */
    public boolean active() {
        return RadioLinkLogic.linked(source) && state != null;
    }

    public boolean linked() {
        return RadioLinkLogic.linked(source);
    }

    public Snapshot state() {
        return state;
    }

    public List<Fav> favorites() {
        return favs;
    }

    /** Al cambio di sorgente: se il provider non aveva risposto, si riprova. */
    public void sourceChanged() {
        if (failedAt > 0) {
            retry = true;
            h.post(() -> {
                evaluate();
                if (linked()) read("cambio di sorgente");
            });
        }
    }

    /**
     * Ogni giro della radio nel launcher. radioOnScreen = home visibile con la radio nel riquadro o nella barra: solo allora
     * si rilegge ogni 30 s; con un'altra app davanti o la home non visibile, niente letture.
     */
    public void tick(boolean radioOnScreen) {
        long now = SystemClock.uptimeMillis();
        if (!radioOnScreen || !RadioLinkLogic.refreshDue(true, lastReadAt, now)) return;
        lastReadAt = now;   // anche se la lettura fallisce: niente raffica di tentativi
        h.post(() -> {
            evaluate();
            if (linked()) {
                observe();
                read("rilettura ogni 30 s con la radio a schermo");
            }
        });
    }

    /** Avvio: fonte e, se collegata, prima lettura. */
    public void start() {
        h.post(() -> {
            evaluate();
            if (linked()) {
                observe();
                read("avvio");
            }
        });
    }

    private void observe() {
        if (observing) return;
        try {
            ContentObserver o = new ContentObserver(h) {
                @Override
                public void onChange(boolean self) {
                    read("avviso di MG4 Radio");
                }
            };
            ctx.getContentResolver().registerContentObserver(Uri.parse("content://" + RadioLinkLogic.AUTHORITY + "/stato"), false, o);
            ctx.getContentResolver().registerContentObserver(Uri.parse("content://" + RadioLinkLogic.AUTHORITY + "/preferite"), false, o);
            observing = true;
        } catch (Throwable e) {
            Diag.error("radio.collegamento", "osservatore non registrato: " + e.getClass().getSimpleName());
        }
        if (!receiver) {
            try {
                ctx.registerReceiver(new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context c, Intent i) {
                        onResult(i);
                    }
                }, new IntentFilter(RadioLinkLogic.ACTION_RESULT), RadioLinkLogic.PERMISSION, h);
                receiver = true;
            } catch (Throwable e) {
                Diag.error("radio.collegamento", "ricevitore dell'esito non registrato: " + e.getClass().getSimpleName());
            }
        }
    }

    // ---- letture --------------------------------------------------------------------------------

    private long readPending;

    /** Legge /stato e /preferite (al più una volta ogni 250 ms), con il limite di 5 s. */
    private void read(String why) {
        long now = SystemClock.uptimeMillis();
        if (now - readPending < 250) {
            h.removeCallbacks(delayed);
            h.postDelayed(delayed, 260);
            return;
        }
        readPending = now;
        Future<Object[]> f = io.submit(this::query);
        Object[] r;
        try {
            r = f.get(RadioLinkLogic.TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (Throwable e) {
            f.cancel(true);
            fail(e instanceof java.util.concurrent.TimeoutException ? "nessuna risposta entro 5 s"
                    : (e.getCause() != null ? e.getCause() : e).getClass().getSimpleName());
            return;
        }
        if (r == null) {
            fail("il provider non ha dato righe");
            return;
        }
        state = (Snapshot) r[0];
        @SuppressWarnings("unchecked") List<Fav> fl = (List<Fav>) r[1];
        favs = fl;
        lastReadAt = SystemClock.uptimeMillis();
        readCount++;
        if (failedAt > 0) {   // ha risposto di nuovo (dopo un cambio di sorgente): collegamento ripreso
            failedAt = 0;
            retry = true;
            Diag.put("radio.collegamento", "MG4 Radio risponde di nuovo (" + why + ")");
            evaluate();
        }
        if (readCount == 1) Diag.put("radio.collegamento", "prima lettura riuscita (" + why + "): " + fl.size() + " preferite · "
                + (state.pronta ? "radio pronta" : "radio non ancora pronta"));
        verifica();
        Runnable r2 = onChange;
        if (r2 != null) r2.run();
    }

    private final Runnable delayed = () -> read("avvisi ravvicinati");

    private void fail(String why) {
        failedAt = System.currentTimeMillis();
        retry = false;
        Diag.put("radio.collegamento", "MG4 Radio non risponde (" + why + "): il launcher torna a fare da solo; si riprova al prossimo cambio di sorgente");
        evaluate();
        Runnable r2 = onChange;
        if (r2 != null) r2.run();
    }

    private Object[] query() {
        Snapshot s = null;
        try (Cursor c = ctx.getContentResolver().query(Uri.parse("content://" + RadioLinkLogic.AUTHORITY + "/stato"), null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                s = new Snapshot();
                s.banda = str(c, "banda");
                s.frequenza = (int) num(c, "frequenza");
                s.sid = num(c, "sid");
                s.eid = num(c, "eid");
                s.indice = (int) num(c, "indice");
                s.canale = (int) num(c, "canale");
                s.nome = str(c, "nome");
                s.testo = str(c, "testo");
                s.playing = num(c, "in_riproduzione") == 1;
                s.preferita = num(c, "preferita") == 1;
                s.logo = str(c, "logo");
                s.genere = str(c, "genere");
                s.pty = (int) num(c, "pty");
                s.pronta = num(c, "pronta") == 1;
                s.logoBmp = logo(s.logo);
            }
        }
        if (s == null) return null;
        List<Fav> out = new ArrayList<>();
        try (Cursor c = ctx.getContentResolver().query(Uri.parse("content://" + RadioLinkLogic.AUTHORITY + "/preferite"), null, null, null, null)) {
            while (c != null && c.moveToNext()) {
                Fav f = new Fav();
                f.posizione = (int) num(c, "posizione");
                f.nome = str(c, "nome");
                f.banda = str(c, "banda");
                f.frequenza = (int) num(c, "frequenza");
                f.sid = num(c, "sid");
                f.eid = num(c, "eid");
                f.indice = (int) num(c, "indice");
                f.canale = (int) num(c, "canale");
                f.logo = str(c, "logo");
                f.logoBmp = logo(f.logo);
                out.add(f);
            }
        }
        return new Object[]{s, out};
    }

    private static String str(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        if (i < 0 || c.isNull(i)) return "";
        String v = c.getString(i);
        return v == null ? "" : v;
    }

    private static long num(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        if (i < 0 || c.isNull(i)) return 0;
        try {
            return c.getLong(i);
        } catch (Throwable e) {
            return 0;
        }
    }

    /** Logo dall'uri del provider (solo lettura), con una piccola memoria. I loghi arrivano solo dopo lo sblocco. */
    private Bitmap logo(String uri) {
        if (!RadioLinkLogic.logoUri(uri)) return null;
        synchronized (logoCache) {
            if (logoCache.containsKey(uri)) return logoCache.get(uri);
        }
        Bitmap b = null;
        try (java.io.InputStream in = ctx.getContentResolver().openInputStream(Uri.parse(uri))) {
            if (in != null) b = BitmapFactory.decodeStream(in);
        } catch (Throwable ignored) {
        }
        if (b != null) synchronized (logoCache) {
            logoCache.put(uri, b);
        }
        return b;
    }

    // ---- comandi --------------------------------------------------------------------------------

    /**
     * Comando a MG4 Radio (broadcast esplicito al ricevitore com.mg4.radio.Comandi, protetto dal permesso). Si eseguono
     * come i tasti dell'app, con le stesse regole e protezioni. true se il comando è partito.
     */
    public boolean command(String cmd, String band, int khz, long sid, String from) {
        if (!linked() || !RadioLinkLogic.validCommand(cmd)) return false;
        try {
            Intent i = new Intent(RadioLinkLogic.ACTION_CMD).setClassName(RadioLinkLogic.PKG, RadioLinkLogic.RECEIVER);
            i.putExtra("cmd", cmd);
            if ("sintonizza".equals(cmd)) {
                i.putExtra("banda", band);
                if ("FM".equals(band)) i.putExtra("frequenza", khz);
                else i.putExtra("sid", sid);
            }
            i.putExtra("rispondi_a", ctx.getPackageName());
            i.putExtra("id", from + "-" + (++cmdCount));
            ctx.sendBroadcast(i);
            lastCmd = cmd + " (" + from + ")";
            verifica();
            return true;
        } catch (Throwable e) {
            Diag.error("radio.collegamento", "comando " + cmd + " non partito: " + e.getClass().getSimpleName());
            return false;
        }
    }

    private void onResult(Intent i) {
        String esito = i.getStringExtra("esito"), cmd = i.getStringExtra("cmd"), motivo = i.getStringExtra("motivo");
        if (RadioLinkLogic.resultOk(esito)) cmdOk++;
        lastResult = cmd + " → " + esito + (motivo == null || motivo.isEmpty() ? "" : " (" + motivo + ")");
        if (!RadioLinkLogic.resultOk(esito)) Diag.put("radio.collegamento.comando", lastResult);
        verifica();
    }

    private void verifica() {
        String src = source;
        boolean linked = RadioLinkLogic.linked(src);
        boolean bad = failedAt > 0;   // il provider non ha risposto: il launcher fa da solo finché non riprova
        Diag.put("verifica.collegamentoRadio", (bad ? "✗ " : "✓ ") + "fonte " + (src.isEmpty() ? "non ancora decisa" : src)
                + (linked ? " · osservatore " + (observing ? "registrato" : "no") + " · letture " + readCount
                + (state == null ? "" : " · radio " + (state.pronta ? "pronta" : "non pronta") + ", " + favs.size() + " preferite")
                + " · comandi " + cmdCount + " (riusciti " + cmdOk + ")" + (lastCmd.isEmpty() ? "" : " · ultimo " + lastCmd)
                + (lastResult.isEmpty() ? "" : " · esito " + lastResult) : ""));
    }
}
