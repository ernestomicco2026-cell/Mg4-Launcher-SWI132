// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 1.0.5 (studio dei dati 4G, punto 4): byte passati da ogni interfaccia di rete dello schermo, per giorno. Senza Android.
 * <p>
 * I contatori del sistema ripartono da zero a ogni avvio di Android e quando un'interfaccia sparisce e torna: in quei casi
 * (o se il valore è più basso di prima) si conta tutto il valore nuovo, senza sottrarre. Se è ripartito solo il launcher si
 * conta la differenza. Con l'orologio dell'auto non ancora a posto non si assegna niente a nessun giorno: lo si fa alla
 * prima lettura buona. Restano gli ultimi 40 giorni. Nessun indirizzo: solo nome dell'interfaccia e byte.
 * <p>
 * iSmart e le chiamate di emergenza passano direttamente dalla T-Box: da qui non si vedono.
 */
public final class TrafficoRete {
    public static final int GIORNI = 40;

    private int avvio = -1;
    private final TreeMap<String, Long> prima = new TreeMap<>();                  // ultimo valore letto, per interfaccia
    private final TreeMap<String, TreeMap<String, Long>> giorni = new TreeMap<>();   // giorno → interfaccia → byte

    /**
     * Lettura nuova. avvioOra = numero dell'accensione di Android (-1 non si sa), giorno = aaaa-mm-gg o null se l'orologio
     * non è a posto. true se i totali sono cambiati (da salvare).
     */
    public boolean lettura(int avvioOra, String giorno, Map<String, Long> ora) {
        if (giorno == null) return false;
        if (avvioOra != -1 && avvioOra != avvio) {
            if (avvio != -1) prima.clear();
            avvio = avvioOra;
        }
        prima.keySet().retainAll(ora.keySet());   // sparita: quando torna riparte da zero
        boolean nuovo = false;
        for (Map.Entry<String, Long> e : ora.entrySet()) {
            long v = e.getValue();
            if (v < 0) continue;   // c'è ma non si è letta: resta il valore di prima
            Long p = prima.put(e.getKey(), v);
            long piu = p == null || v < p ? v : v - p;
            if (piu == 0) continue;
            TreeMap<String, Long> g = giorni.get(giorno);
            if (g == null) giorni.put(giorno, g = new TreeMap<>());
            Long old = g.get(e.getKey());
            g.put(e.getKey(), (old == null ? 0 : old) + piu);
            nuovo = true;
        }
        while (giorni.size() > GIORNI) giorni.remove(giorni.firstKey());
        return nuovo;
    }

    public long byteDel(String giorno, String nome) {
        TreeMap<String, Long> g = giorni.get(giorno);
        Long v = g == null ? null : g.get(nome);
        return v == null ? 0 : v;
    }

    public int giorni() {
        return giorni.size();
    }

    /** «eth0 12.3 MB, wlan0 0.4 MB» (MB da un milione di byte), senza quelle ferme a zero. */
    public static String testo(Map<String, Long> m) {
        StringBuilder sb = new StringBuilder();
        if (m != null) for (Map.Entry<String, Long> e : m.entrySet())
            if (e.getValue() > 0) sb.append(sb.length() == 0 ? "" : ", ").append(e.getKey()).append(' ')
                    .append(String.format(Locale.US, "%.1f MB", e.getValue() / 1e6));
        return sb.length() == 0 ? "niente" : sb.toString();
    }

    public String testoDel(String giorno) {
        return testo(giorno == null ? null : giorni.get(giorno));
    }

    /** L'ultimo giorno prima di quello dato («» se non c'è). */
    public String giornoPrima(String giorno) {
        String k = giorno == null ? null : giorni.lowerKey(giorno);
        return k == null ? "" : k;
    }

    /** Nome da scrivere nel log: un nome che contiene un indirizzo MAC (es. enx00e04c…) non si usa. */
    public static String nome(String n) {
        return n != null && n.matches("[A-Za-z][A-Za-z0-9_.:-]{0,15}") && !n.matches(".*[0-9a-fA-F]{6,}.*") ? n : "altra";
    }

    // ---- salvataggio: righe «avvio N», «prima nome byte», «giorno aaaa-mm-gg nome byte» --------------------------------

    public String salva() {
        StringBuilder sb = new StringBuilder("avvio ").append(avvio).append('\n');
        for (Map.Entry<String, Long> e : prima.entrySet()) sb.append("prima ").append(e.getKey()).append(' ').append(e.getValue()).append('\n');
        for (Map.Entry<String, TreeMap<String, Long>> g : giorni.entrySet())
            for (Map.Entry<String, Long> e : g.getValue().entrySet())
                sb.append("giorno ").append(g.getKey()).append(' ').append(e.getKey()).append(' ').append(e.getValue()).append('\n');
        return sb.toString();
    }

    /** Righe rotte ignorate. */
    public static TrafficoRete leggi(String s) {
        TrafficoRete t = new TrafficoRete();
        for (String l : (s == null ? "" : s).split("\n")) {
            String[] p = l.split(" ");
            try {
                if (p.length == 2 && p[0].equals("avvio")) t.avvio = Integer.parseInt(p[1]);
                else if (p.length == 3 && p[0].equals("prima")) t.prima.put(p[1], Long.parseLong(p[2]));
                else if (p.length == 4 && p[0].equals("giorno") && p[1].matches("\\d{4}-\\d\\d-\\d\\d")) {
                    TreeMap<String, Long> g = t.giorni.get(p[1]);
                    if (g == null) t.giorni.put(p[1], g = new TreeMap<>());
                    g.put(p[2], Long.parseLong(p[3]));
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return t;
    }
}
