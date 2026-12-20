// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import com.mg4.launcher.L;
import com.mg4.launcher.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Aggiornamenti dal repository GitHub: legge l'ultima release, scarica l'APK allegato e lo installa
 * con PackageInstaller (il launcher è firmato con la chiave platform, quindi non serve conferma).
 */
public final class Updater {
    private static final String ACTION_RESULT = "com.mg4.launcher.INSTALL_RESULT";

    public static final class Release {
        public String tag = "";
        public String name = "";
        public String notes = "";
        public String apkUrl;       // URL API dell'allegato
        public String apkName = "";
        public long apkSize;
        /** 1.4.1 (punto 10b): sha256 dell'APK da latest.json (o dal «digest» dell'allegato), minuscolo; "" = assente. */
        public String sha256 = "";
        public boolean newer;
        boolean raw;                // file del repository (API contents) invece di allegato di release
        String repo = "", path = "";  // per il download di riserva da raw.githubusercontent.com
        /** 0.3.1: versione minima (latest.json, campo facoltativo): sotto questa l'aggiornamento è forzato. */
        public String minima = "";
    }

    public interface Listener {
        /** Messaggio di stato da mostrare (sul thread principale). */
        void onUpdateStatus(String text, Release r, boolean busy);
    }

    private final Context ctx;
    private final HandlerThread thread = new HandlerThread("mg4-update");
    private final Handler bg;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private volatile boolean busy;

    public Updater(Context c) {
        ctx = c.getApplicationContext();
        thread.start();
        bg = new Handler(thread.getLooper());
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public boolean isBusy() {
        return busy;
    }

    public String currentVersion() {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    private void status(String s, Release r, boolean b) {
        busy = b;
        Diag.put("aggiornamenti", s);
        main.post(() -> {
            if (listener != null) listener.onUpdateStatus(s, r, b);
        });
    }

    /** Controlla l'ultima release del repository. */
    public void check(String repo, String token) {
        if (busy) return;
        status(L.s(R.string.upd_checking), null, true);
        bg.post(() -> {
            try {
                Release r = latest(repo, token);
                if (r.apkUrl == null) {
                    status(L.f(R.string.upd_no_apk, r.tag), r, false);
                } else if (r.newer) {
                    status(L.f(R.string.upd_available, r.tag), r, false);
                } else {
                    status(L.f(R.string.upd_latest, currentVersion(), r.tag), r, false);
                }
            } catch (HttpError e) {
                status(e.getMessage(), null, false);
            } catch (Exception e) {
                status(L.f(R.string.upd_no_connection, e.getClass().getSimpleName()), null, false);
                if (!Offline.failed("aggiornamenti", e)) Diag.error("aggiornamenti", e.toString());
            }
        });
    }

    public interface Found {
        void found(Release r);
    }

    /**
     * Controllo silenzioso in background (per il popup): non tocca lo stato mostrato nelle impostazioni e
     * chiama {@code cb} sul thread principale solo se c'è una versione più nuova con l'APK.
     */
    public void checkQuiet(String repo, String token, Found cb) {
        if (busy) return;
        if (!Offline.canTry()) {
            Diag.put("aggiornamenti.auto", "offline: rimandato");
            return;
        }
        bg.post(() -> {
            try {
                Release r = latest(repo, token);
                Offline.ok();
                Diag.put("aggiornamenti.auto", "ultima " + r.tag + (r.newer ? " (nuova)" : ""));
                if (r.newer && r.apkUrl != null) main.post(() -> cb.found(r));
            } catch (Exception e) {
                if (Offline.failed("aggiornamenti", e)) Diag.put("aggiornamenti.auto", "offline: rimandato");
                else Diag.put("aggiornamenti.auto", "non riuscito: " + e.getClass().getSimpleName() + " (" + Diag.netError(e) + ")");
            }
        });
    }

    /** Controllo silenzioso per le impostazioni: restituisce sempre l'ultima release trovata (anche se non è nuova). */
    public void checkSilent(String repo, String token, Found cb) {
        if (busy) return;
        if (!Offline.canTry()) {
            Diag.put("aggiornamenti.controllo", "offline: rimandato");
            return;
        }
        bg.post(() -> {
            try {
                Release r = latest(repo, token);
                Offline.ok();
                Diag.put("aggiornamenti.controllo", "ultima " + r.tag + (r.newer ? " (nuova)" : ""));
                main.post(() -> cb.found(r));
            } catch (Exception e) {
                if (Offline.failed("aggiornamenti", e)) Diag.put("aggiornamenti.controllo", "offline: rimandato");
                else Diag.put("aggiornamenti.controllo", "non riuscito: " + e.getClass().getSimpleName() + " (" + Diag.netError(e) + ")");
            }
        });
    }

    /**
     * Scarica l'APK della release e lo installa. L'APK resta in memoria e va direttamente nella sessione
     * di installazione: nessun file temporaneo da salvare (era il punto che non riusciva sull'auto).
     */
    public void install(Release r, String token) {
        if (busy || r == null || r.apkUrl == null) return;
        if (HomeMode.officina(ctx)) return;   // aggiornamenti sospesi durante la modalità officina
        // 0.5.2 (SWI68 1.3.2): in Wi-Fi subito; con i dati dell'auto si chiede (pulsante: si chiede sempre)
        if (!NetGate.allowed(ctx, key(r), what(r), r.apkSize, false, true, () -> install(r, token))) {
            status(L.s(R.string.net_waiting), r, false);
            return;
        }
        status(L.f(R.string.upd_downloading, r.apkName), r, true);
        bg.post(() -> {
            byte[] apk;
            try {
                apk = downloadWithFallback(r, token);
            } catch (HttpError e) {
                status(e.getMessage(), r, false);
                Diag.error("aggiornamenti.download", e.getMessage());
                return;
            } catch (Exception e) {
                status(L.f(R.string.upd_download_failed, describe(e)), r, false);
                Diag.error("aggiornamenti.download", Diag.trace(e));
                return;
            } finally {
                NetGate.done(key(r));
            }
            if (!isApk(apk)) {
                status(L.f(R.string.upd_invalid_apk, apk.length), r, false);
                Diag.error("aggiornamenti.download", "file non valido, " + apk.length + " byte");
                return;
            }
            if (shaCheck(apk, r) != null) {   // 1.4.1 (punto 10b)
                status(L.f(R.string.upd_invalid_apk, apk.length), r, false);
                return;
            }
            String version = checkPackage(apk);
            if (version == null) {
                status(L.s(R.string.upd_wrong_package), r, false);
                return;
            }
            status(L.f(R.string.upd_installing, version), r, true);
            try {
                installApk(apk);
            } catch (Exception e) {
                status(L.f(R.string.upd_install_failed, describe(e)), r, false);
                Diag.error("aggiornamenti.installazione", Diag.trace(e));
            }
        });
    }

    // =============================================================================================
    // 0.3.1 (punto 11): controllo automatico, aggiornamento forzato ("minima") e avvisi da remoto
    // Solo indirizzi HTTPS del repository del launcher (raw.githubusercontent.com/<repo SWI132>/main/releases/...).
    // =============================================================================================

    /** 0.3.3: pubblico anche per animazioni.json e i pacchetti dell'animazione di ricarica. */
    public static final String OWN_RAW = "https://raw.githubusercontent.com/" + com.mg4.launcher.ui.Prefs.DEFAULT_REPO + "/main/";
    private static final int MAX_FORCED_ATTEMPTS = 3;

    /** Un avviso di releases/avvisi.json. */
    public static final class Notice {
        public String id = "", text = "";
        public boolean important, updateButton;
    }

    public interface AutoResult {
        /** Sul thread principale. r = null se latest.json non si legge; notices vuoto se avvisi.json manca. */
        void onAuto(Release r, java.util.List<Notice> notices);
    }

    private android.content.SharedPreferences sp() {
        return ctx.getSharedPreferences("aggiornamenti", Context.MODE_PRIVATE);
    }

    private String lastAuto = "—";

    /** Controllo automatico (all'accensione dopo 2 minuti e ogni 6 ore): latest.json e avvisi.json, in background. */
    public void checkAuto(String lang, AutoResult cb) {
        if (!Offline.canTry()) {
            status("aggiornamento.stato", "offline: rimandato");
            return;
        }
        bg.post(() -> {
            Release r = null;
            String err = "";
            try {
                HttpURLConnection c = open(OWN_RAW + "releases/latest.json", "", "*/*");
                if (c.getResponseCode() == 200) {
                    JSONObject o = new JSONObject(readAll(c.getInputStream()));
                    r = new Release();
                    r.tag = o.optString("version", "");
                    r.name = "MG4 Launcher " + r.tag;
                    r.notes = o.optString("notes", "");
                    r.minima = o.optString("minima", "");
                    String apk = o.optString("apk", "");
                    if (apk.matches("releases/[A-Za-z0-9._-]+\\.apk")) {
                        r.apkUrl = "https://api.github.com/repos/" + com.mg4.launcher.ui.Prefs.DEFAULT_REPO + "/contents/" + apk;
                        r.apkName = apk.substring(apk.lastIndexOf('/') + 1);
                        r.apkSize = o.optLong("size");
                        r.sha256 = o.optString("sha256", "").trim().toLowerCase(java.util.Locale.ROOT);   // 0.6.2 (punto 10b)
                        r.raw = true;
                        r.repo = com.mg4.launcher.ui.Prefs.DEFAULT_REPO;
                        r.path = apk;
                    }
                    r.newer = compare(r.tag, currentVersion()) > 0;
                    lastOkAt = System.currentTimeMillis();   // 0.6.1 (SWI68 1.4.0, punto 6): per controllo.aggiornamento
                    lastOkVersion = r.tag;
                } else {
                    err = "latest.json HTTP " + c.getResponseCode();
                }
                c.disconnect();
                Offline.ok();
            } catch (Exception e) {
                err = e.getClass().getSimpleName();
                Offline.failed("aggiornamenti", e);
            }
            java.util.List<Notice> notices = readNotices(lang);
            // 0.6.1 (SWI68 1.4.0, punto 2c): regolazioni del riquadro mappe (pochi byte, stessa regola di latest.json); cache se manca
            try {
                TileConfig.store(ctx, getSmall(OWN_RAW + "releases/riquadro.json"));
            } catch (Exception e) {
                Diag.put("riquadro.json", "non letto (" + e.getClass().getSimpleName() + "): restano i valori salvati o quelli di serie");
            }
            lastAuto = new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.US).format(new java.util.Date());
            Release fr = r;
            if (r == null) statusLine("non letto (" + err + ")", null);
            else statusLine(r.newer ? "versione nuova" : "già aggiornato", r);
            main.post(() -> cb.onAuto(fr, notices));
        });
    }

    private void status(String key, String v) {
        Diag.put(key, v);
    }

    /** aggiornamento.stato: ultimo controllo, versione trovata, minima, esito, tentativi. */
    public void statusLine(String esito, Release r) {
        String v = r == null ? "?" : r.tag;
        String min = r == null || r.minima.isEmpty() ? "nessuna" : r.minima;
        int tries = r == null || r.minima.isEmpty() ? 0 : sp().getInt("forzato." + r.tag, 0);
        Diag.put("aggiornamento.stato", "ultimo controllo " + lastAuto + " · installata " + currentVersion() + " · trovata " + v
                + " · minima " + min + " · " + esito + " · tentativi forzati " + tries + "/" + MAX_FORCED_ATTEMPTS);
    }

    /** True se la versione installata è più vecchia della minima di questa release. */
    public boolean belowMinimum(Release r) {
        return r != null && !r.minima.isEmpty() && compare(currentVersion(), r.minima) < 0 && r.apkUrl != null;
    }

    /** Tentativi di installazione forzata ancora possibili per questa versione. */
    public boolean forcedAttemptsLeft(Release r) {
        return r != null && sp().getInt("forzato." + r.tag, 0) < MAX_FORCED_ATTEMPTS;
    }

    /**
     * Aggiornamento forzato, solo ad auto ferma (lo controlla chi chiama). Scarica l'APK dal repository, controlla che la
     * dimensione sia quella di latest.json e che sia firmato con la stessa chiave del launcher installato, poi installa.
     * Al massimo 3 tentativi per versione.
     */
    public void installForced(Release r) {
        installForced(r, () -> installForced(r));
    }

    /**
     * 0.5.2 (SWI68 1.3.2): retry = cosa rifare quando si può scaricare (dopo "Scarica ora" o all'arrivo del Wi-Fi): per
     * MainActivity è di nuovo il controllo "auto ferma", non l'installazione diretta.
     */
    public void installForced(Release r, Runnable retry) {
        if (busy || r == null || r.apkUrl == null) return;
        if (HomeMode.officina(ctx)) {
            statusLine("forzato sospeso (modalità officina)", r);
            return;
        }
        int tries = sp().getInt("forzato." + r.tag, 0);
        if (tries >= MAX_FORCED_ATTEMPTS) {
            statusLine("forzato: " + MAX_FORCED_ATTEMPTS + " tentativi falliti, mi fermo", r);
            return;
        }
        // 0.5.2 (SWI68 1.3.2): con i dati dell'auto si chiede prima anche per l'aggiornamento obbligatorio, con l'avviso
        // più forte; il tentativo si conta solo quando lo scaricamento parte davvero
        if (!NetGate.allowed(ctx, key(r), what(r), r.apkSize, true, false, retry)) {
            status(L.s(R.string.net_waiting), r, false);
            statusLine("forzato: " + Diag.value("aggiornamenti.rete"), r);
            return;
        }
        sp().edit().putInt("forzato." + r.tag, tries + 1).apply();
        statusLine("forzato: scaricamento (tentativo " + (tries + 1) + ")", r);
        status(L.f(R.string.upd_downloading, r.apkName), r, true);
        bg.post(() -> {
            try {
                // solo raw.githubusercontent.com del repository del launcher (percorso già controllato: releases/*.apk)
                byte[] apk = download(OWN_RAW + r.path, r, "", "application/octet-stream");
                if (!isApk(apk)) throw new IOException("file non valido (" + apk.length + " byte)");
                if (r.apkSize > 0 && apk.length != r.apkSize) throw new IOException("dimensione " + apk.length + " invece di " + r.apkSize);
                String sha = shaCheck(apk, r);   // 0.6.2 (SWI68 1.4.1, punto 10b)
                if (sha != null) throw new IOException(sha);
                String sig = sameSignature(apk);
                if (sig != null) throw new IOException(sig);
                statusLine("forzato: installazione (tentativo " + (tries + 1) + ")", r);
                status(L.f(R.string.upd_installing, r.tag), r, true);
                installApk(apk);
            } catch (Exception e) {
                status(L.f(R.string.upd_install_failed, describe(e)), r, false);
                statusLine("forzato NON riuscito: " + describe(e), r);
            } finally {
                NetGate.done(key(r));
            }
        });
    }

    /** null se l'APK è firmato con la stessa chiave del launcher installato, altrimenti il motivo. */
    @SuppressWarnings("deprecation")
    private String sameSignature(byte[] apk) {
        File f = new File(ctx.getCacheDir(), "update-forced.apk");
        try {
            try (OutputStream os = new FileOutputStream(f)) {
                os.write(apk);
            }
            PackageManager pm = ctx.getPackageManager();
            PackageInfo theirs = pm.getPackageArchiveInfo(f.getPath(), PackageManager.GET_SIGNATURES);
            PackageInfo mine = pm.getPackageInfo(ctx.getPackageName(), PackageManager.GET_SIGNATURES);
            if (theirs == null || theirs.signatures == null || theirs.signatures.length == 0) return "firma non leggibile";
            if (!ctx.getPackageName().equals(theirs.packageName)) return "pacchetto diverso (" + theirs.packageName + ")";
            if (mine.signatures == null || mine.signatures.length != theirs.signatures.length) return "firma diversa";
            for (int i = 0; i < mine.signatures.length; i++) {
                if (!mine.signatures[i].equals(theirs.signatures[i])) return "firma diversa";
            }
            return null;
        } catch (Exception e) {
            return "controllo firma non riuscito: " + e.getClass().getSimpleName();
        } finally {
            f.delete();
        }
    }

    /** releases/avvisi.json del repository; avvisi per questa versione, testo nella lingua del launcher (riserva inglese). */
    private java.util.List<Notice> readNotices(String lang) {
        java.util.List<Notice> out = new java.util.ArrayList<>();
        StringBuilder ids = new StringBuilder();
        try {
            HttpURLConnection c = open(OWN_RAW + "releases/avvisi.json", "", "*/*");
            if (c.getResponseCode() != 200) {
                c.disconnect();
                noticeStatus("file assente (HTTP " + c.getResponseCode() + ")");
                return out;
            }
            JSONObject o = new JSONObject(readAll(c.getInputStream()));
            c.disconnect();
            JSONArray arr = o.optJSONArray("avvisi");
            lastNoticesOkAt = System.currentTimeMillis();   // 0.6.1 (SWI68 1.4.0, punto 6)
            lastNoticesN = arr == null ? 0 : arr.length();
            String mine = currentVersion();
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject a = arr.optJSONObject(i);
                if (a == null) continue;
                String id = a.optString("id", "");
                if (id.isEmpty()) continue;
                JSONArray vers = a.optJSONArray("versioni");
                boolean match = vers == null || vers.length() == 0;
                for (int k = 0; vers != null && k < vers.length(); k++) if (mine.equals(vers.optString(k))) match = true;
                ids.append(ids.length() == 0 ? "" : ", ").append(id).append(match ? "" : " (non per " + mine + ")");
                if (!match) continue;
                JSONObject tx = a.optJSONObject("testo");
                String text = tx == null ? "" : tx.optString(lang, tx.optString("en", ""));
                if (text.isEmpty()) continue;
                Notice n = new Notice();
                n.id = id;
                n.text = text;
                n.important = a.optBoolean("importante", false);
                n.updateButton = "aggiorna".equals(a.optString("pulsante", ""));
                out.add(n);
            }
            noticeStatus("letti: " + (ids.length() == 0 ? "nessuno" : ids));
        } catch (Exception e) {
            noticeStatus("non letto (" + e.getClass().getSimpleName() + ")");
        }
        return out;
    }

    private String noticeRead = "—";

    private void noticeStatus(String read) {
        noticeRead = read;
        noticeDiag();
    }

    /** Avviso da mostrare adesso? Una volta sola; quelli importanti a ogni accensione finché non si preme OK. */
    public boolean shouldShow(Notice n, boolean newBoot) {
        android.content.SharedPreferences p = sp();
        if (p.getBoolean("avviso.ok." + n.id, false)) return false;
        if (!p.getBoolean("avviso.visto." + n.id, false)) return true;
        return n.important && newBoot;
    }

    public void noticeShown(Notice n) {
        sp().edit().putBoolean("avviso.visto." + n.id, true).apply();
        appendNotice("mostrati", n.id);
    }

    public void noticeConfirmed(Notice n) {
        sp().edit().putBoolean("avviso.ok." + n.id, true).apply();
        appendNotice("confermati", n.id);
    }

    private void appendNotice(String key, String id) {
        android.content.SharedPreferences p = sp();
        String cur = p.getString("avvisi." + key, "");
        if (!(("," + cur + ",").contains("," + id + ","))) p.edit().putString("avvisi." + key, cur.isEmpty() ? id : cur + "," + id).apply();
        noticeDiag();
    }

    private void noticeDiag() {
        android.content.SharedPreferences p = sp();
        String shown = p.getString("avvisi.mostrati", ""), ok = p.getString("avvisi.confermati", "");
        Diag.put("avvisi.stato", "id " + noticeRead + " · mostrati " + (shown.isEmpty() ? "nessuno" : shown)
                + " · confermati " + (ok.isEmpty() ? "nessuno" : ok));
    }

    /** 0.6.1 (SWI68 1.4.0, punto 6): esito dell'ULTIMO controllo da remoto riuscito (ora, versione / numero di avvisi). */
    public static volatile long lastOkAt, lastNoticesOkAt;
    public static volatile String lastOkVersion = "";
    public static volatile int lastNoticesN;

    /** 0.3.2 (Controllo funzioni): legge latest.json e avvisi.json senza toccare lo stato degli aggiornamenti. */
    public static String[] probeRemote() {
        String[] out = new String[2];
        try {
            out[0] = new JSONObject(getSmall(OWN_RAW + "releases/latest.json")).optString("version", "?");
        } catch (Exception e) {
            out[0] = null;
        }
        try {
            JSONArray a = new JSONObject(getSmall(OWN_RAW + "releases/avvisi.json")).optJSONArray("avvisi");
            out[1] = String.valueOf(a == null ? 0 : a.length());
        } catch (Exception e) {
            out[1] = null;
        }
        return out;
    }

    /** GET di un file piccolo (JSON) dal proprio repository. */
    /** 0.3.3: GET di un file piccolo di testo del proprio repository (animazioni.json). */
    public static String getText(String url) throws IOException {
        return getSmall(url);
    }

    private static String getSmall(String url) throws IOException {
        if (!url.startsWith(OWN_RAW)) throw new IOException("indirizzo non ammesso");
        HttpURLConnection c = (HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(15_000);
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            return readAll(c.getInputStream());
        } finally {
            c.disconnect();
        }
    }

    private static boolean isApk(byte[] b) {
        return b != null && b.length >= 1024 && b[0] == 'P' && b[1] == 'K';
    }

    private static String describe(Exception e) {
        String m = e.getMessage();
        return e.getClass().getSimpleName() + (m == null || m.isEmpty() ? "" : " – " + m);
    }

    /**
     * File del repository: prima raw.githubusercontent.com (nessun limite di richieste, come nella SWI69 0.2.x),
     * poi l'API di GitHub. Allegati delle release: solo l'API.
     */
    private byte[] downloadWithFallback(Release r, String token) throws Exception {
        if (r.raw && !r.repo.isEmpty()) {
            try {
                byte[] b = download("https://raw.githubusercontent.com/" + r.repo + "/main/" + r.path, r, "", "application/octet-stream");
                if (isApk(b)) return b;
            } catch (Exception e) {
                Diag.error("aggiornamenti.download", "raw.githubusercontent.com: " + describe(e) + " → provo l'API di GitHub");
            }
        }
        Exception first;
        try {
            byte[] b = download(r.apkUrl, r, token, r.raw ? "application/vnd.github.raw" : "application/octet-stream");
            if (!r.raw || isApk(b)) return b;
            first = new IOException("non è un APK (" + b.length + " byte)");
        } catch (Exception e) {
            first = e;
        }
        if (!r.raw || r.repo.isEmpty()) throw first;
        Diag.error("aggiornamenti.download", "API GitHub: " + describe(first) + " → provo raw.githubusercontent.com");
        return download("https://raw.githubusercontent.com/" + r.repo + "/main/" + r.path, r, "", "application/octet-stream");
    }

    /**
     * Controlla nome del pacchetto e versione dell'APK scaricato. Serve un file per leggerlo: se non si
     * riesce a scriverlo il controllo si salta (la sessione accetta comunque solo questo pacchetto).
     */
    private String checkPackage(byte[] apk) {
        File[] dirs = {ctx.getCacheDir(), ctx.getFilesDir(), ctx.getExternalCacheDir()};
        for (File dir : dirs) {
            if (dir == null) continue;
            File f = new File(dir, "update-check.apk");
            try {
                if (!dir.exists()) dir.mkdirs();
                try (OutputStream os = new FileOutputStream(f)) {
                    os.write(apk);
                }
                PackageInfo pi = ctx.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
                f.delete();
                if (pi == null) return null;
                if (!ctx.getPackageName().equals(pi.packageName)) return null;
                return pi.versionName;
            } catch (Exception e) {
                Diag.error("aggiornamenti.controllo", dir + ": " + describe(e));
                f.delete();
            }
        }
        return L.s(R.string.upd_new_version);
    }

    // ------------------------------------------------------------------------------------------

    /**
     * 0.6.2 (SWI68 1.4.1, punto 10b): l'APK scaricato deve avere lo sha256 scritto in latest.json (o nel «digest»
     * dell'allegato). Se manca o è diverso l'APK si rifiuta (scelta di Ernesto). null = va bene, altrimenti il motivo.
     * Riga aggiornamento.sha256. La firma da sola non protegge: la chiave di prova è pubblica.
     */
    static String shaCheck(byte[] apk, Release r) {
        String want = r == null ? "" : r.sha256;
        String got = sha256(apk);
        String res;
        if (want == null || !want.matches("[0-9a-f]{64}")) res = "sha256 mancante in latest.json";
        else if (!want.equals(got)) res = "sha256 diverso (atteso " + want.substring(0, 12) + "…, scaricato " + got.substring(0, Math.min(12, got.length())) + "…)";
        else res = null;
        Diag.put("aggiornamento.sha256", (r == null ? "?" : r.tag) + " · " + (res == null ? "corrisponde (" + got.substring(0, 12) + "…)" : res + ": APK rifiutato"));
        return res;
    }

    static String sha256(byte[] b) {
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(b);
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format(java.util.Locale.ROOT, "%02x", x));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static final class HttpError extends IOException {
        private static final long serialVersionUID = 1L;

        HttpError(String m) {
            super(m);
        }
    }

    /**
     * Prima la cartella releases/ del repository (latest.json + APK, caricati con un normale push),
     * poi le Release di GitHub.
     */
    private Release latest(String repo, String token) throws Exception {
        Release fromRepo = null;
        HttpError err = null;
        try {
            fromRepo = latestFromRepo(repo, token);
        } catch (HttpError e) {
            err = e;
        }
        Release fromReleases = null;
        try {
            fromReleases = latestRelease(repo, token);
        } catch (HttpError e) {
            if (err == null || fromRepo != null) err = e;
        }
        if (fromRepo != null && (fromReleases == null || fromReleases.apkUrl == null
                || compare(fromRepo.tag, fromReleases.tag) >= 0)) return fromRepo;
        if (fromReleases != null) return fromReleases;
        throw err != null ? err : new HttpError(L.f(R.string.upd_not_found, repo));
    }

    private Release latestFromRepo(String repo, String token) throws Exception {
        String base = "https://api.github.com/repos/" + repo + "/contents/";
        JSONObject o = null;
        // 1) raw.githubusercontent.com: nessun limite di richieste (le API di GitHub senza token ne hanno 60 all'ora)
        try {
            HttpURLConnection rc = open("https://raw.githubusercontent.com/" + repo + "/main/releases/latest.json", "", "*/*");
            if (rc.getResponseCode() == 200) o = new JSONObject(readAll(rc.getInputStream()));
            rc.disconnect();
        } catch (Exception e) {
            Diag.putQuiet("aggiornamenti.raw", describe(e));
        }
        // 2) API di GitHub
        if (o == null) {
            HttpURLConnection c = open(base + "releases/latest.json", token, "application/vnd.github.raw");
            int code = c.getResponseCode();
            if (code != 200) {
                c.disconnect();
                throw httpError(code, token, repo);
            }
            o = new JSONObject(readAll(c.getInputStream()));
            c.disconnect();
        }
        Release r = new Release();
        r.tag = o.optString("version", "");
        r.name = "MG4 Launcher " + r.tag;
        r.notes = o.optString("notes", "");
        r.minima = o.optString("minima", "");
        String apk = o.optString("apk", "");
        if (!apk.isEmpty()) {
            r.apkUrl = base + apk;
            r.apkName = apk.substring(apk.lastIndexOf('/') + 1);
            r.apkSize = o.optLong("size");
            r.sha256 = o.optString("sha256", "").trim().toLowerCase(java.util.Locale.ROOT);
            r.raw = true;
            r.repo = repo;
            r.path = apk;
        }
        r.newer = compare(r.tag, currentVersion()) > 0;
        return r;
    }

    private static HttpError httpError(int code, String token, String repo) {
        if (code == 404) return new HttpError(L.f(R.string.upd_not_found, repo));
        if (code == 401) return new HttpError(L.s(R.string.upd_token_invalid));
        if (code == 403) return new HttpError(L.s(R.string.upd_refused));
        return new HttpError(L.f(R.string.upd_unexpected, code));
    }

    private Release latestRelease(String repo, String token) throws Exception {
        HttpURLConnection c = open("https://api.github.com/repos/" + repo + "/releases/latest", token, "application/vnd.github+json");
        int code = c.getResponseCode();
        if (code != 200) {
            c.disconnect();
            throw httpError(code, token, repo);
        }
        JSONObject o = new JSONObject(readAll(c.getInputStream()));
        c.disconnect();

        Release r = new Release();
        r.tag = o.optString("tag_name", "");
        r.name = o.optString("name", r.tag);
        r.notes = o.optString("body", "");
        JSONArray assets = o.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                if (a.optString("name").toLowerCase().endsWith(".apk")) {
                    r.apkUrl = a.optString("url");
                    r.apkName = a.optString("name");
                    r.apkSize = a.optLong("size");
                    String dg = a.optString("digest", "");
                    if (dg.startsWith("sha256:")) r.sha256 = dg.substring(7).trim().toLowerCase(java.util.Locale.ROOT);
                    break;
                }
            }
        }
        r.newer = compare(r.tag, currentVersion()) > 0;
        return r;
    }

    private byte[] download(String url, Release r, String token, String accept) throws Exception {
        // 1.3.2: lo scaricamento interrotto riprende da dove era (file parziale nella cache, richiesta Range); se il
        // server risponde 200 invece di 206 si riparte da zero
        File part = new File(ctx.getCacheDir(), "update-" + r.tag.replaceAll("[^0-9A-Za-z._-]", "_") + ".part");
        long have = part.isFile() ? part.length() : 0;
        if (r.apkSize > 0 && have > r.apkSize) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            have = 0;
        }
        if (r.apkSize > 0 && have == r.apkSize) return finish(part, have, 0);
        // l'allegato risponde con un redirect verso lo storage di GitHub: lo si segue senza il token
        HttpURLConnection c = open(url, token, accept);
        if (have > 0) c.setRequestProperty("Range", "bytes=" + have + "-");
        c.setInstanceFollowRedirects(false);
        int code = c.getResponseCode();
        for (int hops = 0; code / 100 == 3 && hops < 5; hops++) {
            String loc = c.getHeaderField("Location");
            c.disconnect();
            boolean api = loc != null && loc.startsWith("https://api.github.com/");
            c = open(loc, api ? token : "", api ? accept : "application/octet-stream");
            if (have > 0) c.setRequestProperty("Range", "bytes=" + have + "-");
            c.setInstanceFollowRedirects(false);
            code = c.getResponseCode();
        }
        if (code == 416 && have > 0) {
            c.disconnect();
            return finish(part, have, 0);
        }
        if (code != 200 && code != 206) {
            c.disconnect();
            throw new HttpError(L.f(R.string.upd_download_failed, L.f(R.string.upd_unexpected, code)));
        }
        boolean append = code == 206;
        long start = append ? have : 0;
        long total = r.apkSize > 0 ? r.apkSize : c.getContentLengthLong() > 0 ? start + c.getContentLengthLong() : 0;
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(part, append)) {
            byte[] buf = new byte[64 * 1024];
            long done = start, lastShown = start;
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                if (total > 0 && done - lastShown > total / 20) {
                    lastShown = done;
                    status(L.f(R.string.upd_download_pct, (int) Math.min(100, done * 100 / total)), r, true);
                }
            }
        } finally {
            c.disconnect();
        }
        return finish(part, part.length(), append ? have : 0);
    }

    /** File parziale completo: lo si legge e lo si toglie dalla cache. */
    private static byte[] finish(File part, long len, long resumedFrom) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream((int) Math.max(512 * 1024, len));
        try (InputStream in = new java.io.FileInputStream(part)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        }
        //noinspection ResultOfMethodCallIgnored
        part.delete();
        Diag.put("aggiornamenti.scaricati", bo.size() + " byte" + (resumedFrom > 0 ? " (ripreso da " + resumedFrom + ")" : ""));
        return bo.toByteArray();
    }

    /** 1.3.2: chiave e testo per la domanda Wi-Fi/dati. */
    private static String key(Release r) {
        return "launcher " + r.tag;
    }

    private static String what(Release r) {
        return "MG4 Launcher " + r.tag;
    }

    private void installApk(byte[] apk) throws Exception {
        PackageInstaller pi = ctx.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(ctx.getPackageName());
        p.setSize(apk.length);
        // memoria interna esplicita: il firmware MG blocca le app non di sistema sull'archivio interno "automatico"
        p.setInstallLocation(PackageInfo.INSTALL_LOCATION_INTERNAL_ONLY);
        // come "adb install -r -f": INSTALL_REPLACE_EXISTING (0x2) + INSTALL_INTERNAL (0x10)
        try {
            java.lang.reflect.Field f = PackageInstaller.SessionParams.class.getField("installFlags");
            f.setInt(p, f.getInt(p) | 0x2 | 0x10);
        } catch (Throwable t) {
            Diag.error("aggiornamenti.flag", t.toString());
        }
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (OutputStream os = s.openWrite("base.apk", 0, apk.length)) {
                os.write(apk);
                s.fsync(os);
            }
            try {
                ctx.registerReceiver(result, new IntentFilter(ACTION_RESULT));
            } catch (Exception ignored) {
            }
            PendingIntent cb = PendingIntent.getBroadcast(ctx, id,
                    new Intent(ACTION_RESULT).setPackage(ctx.getPackageName()), PendingIntent.FLAG_UPDATE_CURRENT);
            // SWI68 1.3.4: dock di sistema rimesso com'era prima di installare (anche una versione più vecchia, che non
            // conosce l'opzione, trova il sistema pulito); la versione nuova lo rinasconde all'avvio se l'opzione è accesa
            DockHide.restore(ctx, "prima dell'aggiornamento del launcher");
            s.commit(cb.getIntentSender());
        } catch (Exception e) {
            try {
                pi.abandonSession(id);
            } catch (Exception ignored) {
            }
            throw e;
        }
    }

    private final BroadcastReceiver result = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                // senza il permesso di sistema Android chiede conferma: si mostra la schermata standard
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                // 1.4.0 (punto 1): la conferma arriva da sola: mai sopra una telecamera, si riprova una volta dopo
                if (confirm != null) {
                    Intent ci = confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    Runnable show = () -> {
                        try {
                            ctx.startActivity(ci);
                        } catch (Throwable e) {
                            Diag.error("aggiornamento.conferma", e.getClass().getSimpleName());
                        }
                    };
                    if (Front.canTakeFront(ctx, "conferma dell'aggiornamento", false, show)) show.run();
                }
                status(L.s(R.string.upd_confirm), null, true);
                return;
            }
            try {
                ctx.unregisterReceiver(this);
            } catch (Exception ignored) {
            }
            if (st == PackageInstaller.STATUS_SUCCESS) {
                status(L.s(R.string.upd_installed), null, false);
            } else {
                String msg = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                Diag.error("aggiornamenti.installazione", "stato " + st + ": " + msg);
                new Thread(() -> DockHide.sync(ctx, "aggiornamento non riuscito"), "mg4-dock").start();   // SWI68 1.3.4
                status(L.f(R.string.upd_install_failed, msg == null ? L.f(R.string.upd_error_code, st) : msg), null, false);
            }
        }
    };

    private static HttpURLConnection open(String url, String token, String accept) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("Accept", accept);
        c.setRequestProperty("User-Agent", "MG4Launcher");
        if (token != null && !token.isEmpty()) c.setRequestProperty("Authorization", "token " + token);
        return c;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    /** Confronta versioni tipo "v0.3.0" e "0.2.0" numero per numero. */
    static int compare(String a, String b) {
        int[] x = nums(a), y = nums(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? x[i] : 0, q = i < y.length ? y[i] : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static int[] nums(String v) {
        String[] parts = v.replaceAll("[^0-9.]", "").split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                out[i] = 0;
            }
        }
        return out;
    }

    /** true se il launcher ha il permesso di installare senza conferma (firmato con la chiave platform). */
    public boolean canInstallSilently() {
        return ctx.checkSelfPermission("android.permission.INSTALL_PACKAGES") == PackageManager.PERMISSION_GRANTED;
    }
}
