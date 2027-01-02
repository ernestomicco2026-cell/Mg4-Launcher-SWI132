// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.TrafficStats;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;
import android.provider.Settings;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.net.NetworkInterface;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 1.0.5: STUDIO DEI DATI 4G, SOLA LETTURA. Chi usa il launcher non vede niente: si scrive solo nei log.
 * <p>
 * Sulla SWI132 (firmware R43):
 * <ul>
 *   <li><b>studio.dati4g</b>: T-Box, com.saicmotor.carapi.tbox.ITboxService nel servizio 16 di CarAdapterService:
 *   isServiceReady 3, isConnected 4, getCSQ 8, getWANStatus 9. Nel firmware R43 getCSQ e getWANStatus sono scritti per
 *   rispondere sempre 0 (CarTboxManager): lo 0 non dice che manca il segnale. Si rilegge lo stesso a 2, 5 e 10 minuti
 *   dall'accensione, perché un'altra versione del firmware può essere diversa.</li>
 *   <li><b>studio.dati4g.schermo</b>: MB passati dalle interfacce di rete dello schermo. Su quella che porta internet
 *   dalla T-Box può passare anche traffico tra centraline, che non consuma la SIM. iSmart e le chiamate di emergenza
 *   passano direttamente dalla T-Box e non si vedono da qui.</li>
 *   <li>GB dal server MG e operatore: nel firmware non c'è una strada sicura, non si cercano.</li>
 * </ul>
 * Mai indirizzi, nomi delle reti Wi-Fi, APN, codici della SIM. Nessun comando: i codici passano da
 * {@link StudioDatiRegola#permesso}. Niente prima dello sblocco dell'utente.
 */
public final class StudioDati {
    private static final long PRIMA_MS = 15_000, GIRO_MS = 30_000;
    private static final long RIGA_BYTE = 10_000_000;   // una riga nuova ogni 10 MB, non a ogni lettura
    private static final int HUB_TBOX = 16;
    static final String TBOX = "com.saicmotor.carapi.tbox.ITboxService";
    private static final String NO = "non previsto su questa variante";
    private static final String K_RETE = "studioDatiRete", K_GIORNO = "studioDatiGiorno";

    private static Handler h;
    private static Context app;
    private static final StudioDatiRegola REGOLA = new StudioDatiRegola();
    private static TrafficoRete traffico;
    private static boolean daSalvare, avviato;
    private static long ultimoSalvataggio = Long.MIN_VALUE / 2, ultimaRete = Long.MIN_VALUE / 2;
    private static String ultimoStato = "", ultimaFonte = "", ultimaVerifica = "";
    private static long rigaByte;
    private static int vietati;

    private StudioDati() {}

    static synchronized void start(Context c) {
        if (h != null || c == null) return;
        app = c.getApplicationContext();
        HandlerThread t = new HandlerThread("mg4-studio-dati");
        t.start();
        h = new Handler(t.getLooper());
        h.postDelayed(StudioDati::giro, PRIMA_MS);
    }

    private static void giro() {
        try {
            lavoro();
        } catch (Throwable e) {
            Diag.put("studio.dati4g", "lettura non riuscita: " + e.getClass().getSimpleName());
        }
        h.postDelayed(StudioDati::giro, GIRO_MS);
    }

    static void lavoro() {
        if (!StartGuard.unlocked(app)) return;
        long ms = SystemClock.elapsedRealtime();
        if (!avviato) avvia();
        if (ms - ultimaRete >= StudioDatiRegola.OGNI_MS) {
            ultimaRete = ms;
            schermo();
        }
        if (REGOLA.tocca(ms, com.mg4.launcher.MainActivity.launcherInFront())) tbox(ms);
        verifica();
    }

    /** Una volta, a utente sbloccato. */
    private static void avvia() {
        avviato = true;
        traffico = TrafficoRete.leggi(sp().getString(K_RETE, ""));
        Diag.put("studio.dati4g.traffico", NO);
        Diag.put("studio.dati4g.operatore", NO);
        try {   // schermo spento = auto spenta: ultima lettura dei contatori di questo avvio
            app.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent i) {
                    schermo();
                }
            }, new IntentFilter(Intent.ACTION_SCREEN_OFF), null, h);
        } catch (Throwable ignored) {
        }
    }

    private static SharedPreferences sp() {
        return app.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
    }

    /** aaaa-mm-gg, null se l'orologio dell'auto non è ancora a posto. */
    private static String giorno() {
        long now = System.currentTimeMillis();
        return CheckGate.clockOk(now) ? new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(now)) : null;
    }

    // ---- T-Box -------------------------------------------------------------------------------------------------------

    private static void tbox(long ms) {
        String s, grezzo = "", riletture = null;
        VehicleClient v = SelfCheck.vehicle();
        if (v == null || !v.last().connected) s = "fermo al passo 1: servizio dell'auto non collegato";
        else {
            IBinder b = v.subService(HUB_TBOX);
            if (b == null) s = "fermo al passo 2: servizio della T-Box assente";
            else {
                int[] out = new int[2];
                s = leggi(b, out);
                if (!s.startsWith("fermo")) {
                    if (primoDelGiorno()) grezzo = " · valori grezzi: segnale " + out[0] + ", rete " + out[1];
                    riletture = REGOLA.letto(ms, out[0], out[1]);
                }
            }
        }
        if (s.equals(ultimoStato) && riletture == null && grezzo.isEmpty()) return;
        ultimoStato = s;
        Diag.put("studio.dati4g", s + " · dati accesi: " + NO + grezzo + " · a " + ms / 60_000 + " min dall'accensione"
                + (riletture == null ? "" : " · riletture (segnale/rete): " + riletture));
    }

    /** true una volta al giorno (con l'orologio a posto): solo allora si scrivono i valori grezzi. */
    private static boolean primoDelGiorno() {
        String g = giorno();
        if (g == null || g.equals(sp().getString(K_GIORNO, ""))) return false;
        sp().edit().putString(K_GIORNO, g).apply();
        return true;
    }

    /** Sole letture. out = {segnale, rete}. */
    static String leggi(IBinder b, int[] out) {
        try {
            if (!TBOX.equals(b.getInterfaceDescriptor())) return "fermo al passo 3: descrittore diverso, nessuna chiamata";
            if (chiedi(b, StudioDatiRegola.PRONTO) == 0) return "fermo al passo 4: T-Box non pronta";
            boolean coll = chiedi(b, StudioDatiRegola.COLLEGATO) != 0;
            out[0] = chiedi(b, StudioDatiRegola.CSQ);
            out[1] = chiedi(b, StudioDatiRegola.WAN);
            return "T-Box pronta · " + (coll ? "collegata" : "non collegata") + " · segnale " + StudioDatiRegola.segnale(out[0])
                    + " · rete " + StudioDatiRegola.rete(out[1]);
        } catch (Throwable e) {
            return "fermo al passo 4: errore " + e.getClass().getSimpleName();
        }
    }

    /** Unico punto da cui si parla con la T-Box: un codice che non è una lettura permessa non parte. */
    static int chiedi(IBinder b, int codice) throws android.os.RemoteException {
        if (!StudioDatiRegola.permesso(codice)) {
            vietati++;
            throw new SecurityException("codice non permesso");
        }
        return Rpc.callInt(b, TBOX, codice);
    }

    // ---- MB dello schermo --------------------------------------------------------------------------------------------

    private static void schermo() {
        try {
            String[] fonte = new String[1];
            TreeMap<String, Long> ora = contatori(fonte);
            String g = giorno();
            if (traffico.lettura(avvio(), g, ora)) daSalvare = true;
            long ms = SystemClock.elapsedRealtime();
            if (daSalvare && ms - ultimoSalvataggio >= StudioDatiRegola.OGNI_MS) {
                ultimoSalvataggio = ms;
                daSalvare = false;
                sp().edit().putString(K_RETE, traffico.salva()).apply();
            }
            String rete = predefinita();
            String prima = traffico.giornoPrima(g);
            String riga = "rete predefinita " + rete + " · in questo avvio: " + TrafficoRete.testo(ora) + " · oggi: "
                    + (g == null ? "orologio non a posto" : traffico.testoDel(g))
                    + (prima.isEmpty() ? "" : " · il " + prima + ": " + traffico.testoDel(prima)) + " · fonte " + fonte[0];
            long tot = 0;
            for (long b : ora.values()) tot += Math.max(0, b);
            String chiave = rete + ora.keySet() + fonte[0];
            if (!chiave.equals(ultimaFonte) || Math.abs(tot - rigaByte) >= RIGA_BYTE) {
                ultimaFonte = chiave;
                rigaByte = tot;
                Diag.put("studio.dati4g.schermo", riga);
            } else Diag.putQuiet("studio.dati4g.schermo", riga);
        } catch (Throwable e) {
            Diag.put("studio.dati4g.schermo", "lettura non riuscita: " + e.getClass().getSimpleName());
        }
    }

    private static int avvio() {
        return Settings.Global.getInt(app.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
    }

    /** Byte ricevuti + mandati per interfaccia (-1 = c'è ma non si legge). Solo i nomi: mai indirizzi. */
    private static TreeMap<String, Long> contatori(String[] fonte) throws Exception {
        TreeMap<String, Long> m = new TreeMap<>();
        boolean sys = false, stats = false;
        for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            String vero = n.getName();
            if (vero == null || vero.equals("lo") || vero.startsWith("dummy")) continue;
            long b = sysfs(vero);
            if (b >= 0) sys = true;
            else if ((b = statistiche(vero)) >= 0) stats = true;
            String nome = TrafficoRete.nome(vero);
            Long gia = m.get(nome);
            m.put(nome, gia == null || gia < 0 ? b : b < 0 ? gia : gia + b);
        }
        fonte[0] = sys ? "sysfs" : stats ? "TrafficStats" : "nessuna per interfaccia";
        if (!sys && !stats) {   // almeno il totale di Android
            m.clear();
            long a = TrafficStats.getTotalRxBytes(), b = TrafficStats.getTotalTxBytes();
            if (a >= 0 && b >= 0) {
                m.put("tutte", a + b);
                fonte[0] = "totale di Android";
            }
        }
        return m;
    }

    private static long sysfs(String n) {
        long a = numero(n, "rx_bytes");
        long b = a < 0 ? -1 : numero(n, "tx_bytes");
        return b < 0 ? -1 : a + b;
    }

    private static long numero(String n, String file) {
        try (BufferedReader r = new BufferedReader(new FileReader(new File("/sys/class/net/" + n + "/statistics", file)))) {
            return Long.parseLong(r.readLine().trim());
        } catch (Throwable e) {
            return -1;
        }
    }

    /** TrafficStats.getRxBytes(interfaccia): c'è in Android 9 ma non è pubblica. */
    private static long statistiche(String n) {
        try {
            long a = (Long) TrafficStats.class.getMethod("getRxBytes", String.class).invoke(null, n);
            long b = (Long) TrafficStats.class.getMethod("getTxBytes", String.class).invoke(null, n);
            return a < 0 || b < 0 ? -1 : a + b;
        } catch (Throwable e) {
            return -1;
        }
    }

    /** «eth0 (ethernet)»: nome e tipo della rete predefinita, niente altro. */
    private static String predefinita() {
        ConnectivityManager cm = (ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network n = cm == null ? null : cm.getActiveNetwork();
        if (n == null) return "nessuna";
        LinkProperties lp = cm.getLinkProperties(n);
        NetworkCapabilities nc = cm.getNetworkCapabilities(n);
        String nome = lp == null || lp.getInterfaceName() == null ? "?" : TrafficoRete.nome(lp.getInterfaceName());
        String tipo = nc == null ? "?" : nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                : nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "ethernet"
                : nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? "cellulare"
                : nc.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) ? "Bluetooth" : "altro";
        return nome + " (" + tipo + ")";
    }

    // ---- verifica ----------------------------------------------------------------------------------------------------

    private static void verifica() {
        String esito = (vietati == 0 ? "✓ solo letture" : "✗ comandi vietati richiesti: " + vietati + " (non partiti)")
                + " · tentativi di oggi 0 su 1 al massimo (GB dal server: " + NO + ")";
        String riga = esito + " · valori nascosti " + Riservati.nascosti();
        if (esito.equals(ultimaVerifica)) Diag.putQuiet("verifica.studioDati", riga);
        else {
            ultimaVerifica = esito;
            Diag.put("verifica.studioDati", riga);
        }
    }
}
