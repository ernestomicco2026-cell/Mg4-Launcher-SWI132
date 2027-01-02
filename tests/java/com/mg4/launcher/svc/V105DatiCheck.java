// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.TreeMap;

/** 1.0.5: protezione dei log, MB per interfaccia, letture della T-Box. Argomento: file con righe vere dei log. */
public final class V105DatiCheck {
    private static int errori;

    private static void ok(boolean b, String cosa) {
        if (!b) {
            errori++;
            System.out.println("✗ " + cosa);
        }
    }

    private static TreeMap<String, Long> m(Object... kv) {
        TreeMap<String, Long> r = new TreeMap<>();
        for (int i = 0; i < kv.length; i += 2) r.put((String) kv[i], ((Number) kv[i + 1]).longValue());
        return r;
    }

    public static void main(String[] a) throws Exception {
        protezione(a[0]);
        traffico();
        regola();
        System.out.println(errori == 0 ? "TUTTE OK" : errori + " errori");
        if (errori > 0) System.exit(1);
    }

    private static void protezione(String file) throws Exception {
        List<String> vere = Files.readAllLines(Paths.get(file), StandardCharsets.UTF_8);
        ok(vere.size() >= 20, "servono almeno 20 righe vere");
        for (String l : vere) ok(Riservati.pulisci(l).equals(l), "riga vera cambiata: " + Riservati.pulisci(l));
        long prima = Riservati.nascosti();
        String S = "SEGRETO7";
        String[] finte = {
                "D/Vehicle( 1): request avnid=" + S + ", stato 2",
                "{\"avn_id\":\"" + S + "\",\"code\":0}",
                "errore: {\\\"token\\\":\\\"" + S + "\\\",\\\"x\\\":1}",
                "https://mg.example/api?uid=" + S + "&sign=" + S + "&v=1",
                "Authorization token: Bearer " + S,
                "accessToken = '" + S + " con spazi'",
                "aesKey: " + S,
                "imsi=" + S + ";iccid=" + S,
                "IMEI: 353456789012345",
                "mVin = " + S + ")",
                "chiamata 222101234567890 finita",
                "ICCID8939100000000000000 letto",
                "java.lang.Exception: token={a:" + S + ", b:" + S + "}",
                "uid=12345678",
                "user_uid: 4711",
                "token: \"" + S,
        };
        for (String l : finte) {
            String p = Riservati.pulisci(l);
            ok(!p.contains(S) && !p.matches(".*[0-9]{15,}.*") && p.contains(Riservati.NASCOSTO), "non nascosta: " + p);
            ok(Riservati.pulisci(p).equals(p), "due passaggi danno risultati diversi: " + p);
        }
        ok(!Riservati.pulisci("uid=12345678").contains("1234"), "uid di un servizio");
        ok(Riservati.pulisci("{\"avn_id\":\"" + S + "\",\"code\":0}").endsWith(",\"code\":0}"), "il resto della riga resta");
        ok(Riservati.nascosti() > prima, "conteggio");
        for (String l : new String[]{"assign=3", "Vincolo: sì", "design: 2", "guida = ACC", "token=null", "uid=1010099", "", "val 87.123456789012345678"})
            ok(Riservati.pulisci(l).equals(l), "parola nostra cambiata: " + l);
        ok(Riservati.pulisci((String) null) == null, "null");
        byte[] b = "àè riga normale".getBytes(StandardCharsets.UTF_8);
        ok(Riservati.pulisci(b) == b, "byte invariati");
        ok(!new String(Riservati.pulisci(("à token=" + S).getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8).contains(S), "byte nascosti");
    }

    private static void traffico() {
        TrafficoRete t = new TrafficoRete();
        String g1 = "2027-01-02", g2 = "2027-01-03";
        ok(t.lettura(5, g1, m("eth0", 1000, "wlan0", 0)), "prima lettura");
        ok(t.byteDel(g1, "eth0") == 1000, "byte dall'accensione");
        ok(!t.lettura(5, g1, m("eth0", 1000, "wlan0", 0)), "niente di nuovo, niente da salvare");
        t.lettura(5, g1, m("eth0", 1500, "wlan0", 200));
        ok(t.byteDel(g1, "eth0") == 1500 && t.byteDel(g1, "wlan0") == 200, "differenza");
        // riparte solo il launcher: stesso avvio, niente doppioni
        t = TrafficoRete.leggi(t.salva());
        t.lettura(5, g1, m("eth0", 1600, "wlan0", 200));
        ok(t.byteDel(g1, "eth0") == 1600, "riavvio del launcher");
        // contatore più basso: si riparte senza sottrarre
        t.lettura(5, g1, m("eth0", 50, "wlan0", 200));
        ok(t.byteDel(g1, "eth0") == 1650, "contatore ripartito");
        // avvio nuovo di Android con un valore già PIÙ ALTO di prima: si conta tutto
        t.lettura(6, g1, m("eth0", 300, "wlan0", 200));
        ok(t.byteDel(g1, "eth0") == 1950 && t.byteDel(g1, "wlan0") == 400, "avvio nuovo");
        // numero dell'avvio non letto: non cambia niente
        t.lettura(-1, g1, m("eth0", 310, "wlan0", 200));
        t.lettura(6, g1, m("eth0", 320, "wlan0", 200));
        ok(t.byteDel(g1, "eth0") == 1970, "avvio non letto");
        // sparisce e torna
        t.lettura(6, g1, m("eth0", 320));
        t.lettura(6, g1, m("eth0", 320, "wlan0", 250));
        ok(t.byteDel(g1, "wlan0") == 650, "interfaccia tornata");
        // letta male: resta il valore di prima
        t.lettura(6, g1, m("eth0", -1, "wlan0", 250));
        t.lettura(6, g1, m("eth0", 330, "wlan0", 250));
        ok(t.byteDel(g1, "eth0") == 1980, "lettura fallita");
        // mezzanotte
        t.lettura(6, g2, m("eth0", 430, "wlan0", 250));
        ok(t.byteDel(g1, "eth0") == 1980 && t.byteDel(g2, "eth0") == 100, "mezzanotte");
        ok(t.giornoPrima(g2).equals(g1) && t.giornoPrima(g1).isEmpty(), "giorno prima");
        // orologio non a posto: si recupera dopo
        ok(!t.lettura(7, null, m("eth0", 70)), "orologio non a posto");
        t.lettura(7, g2, m("eth0", 90));
        ok(t.byteDel(g2, "eth0") == 190, "recuperato");
        // orologio indietro: si somma al giorno che l'auto crede, niente si perde
        t.lettura(7, g1, m("eth0", 100));
        ok(t.byteDel(g1, "eth0") == 1990, "orologio indietro");
        for (int i = 10; i < 70; i++) t.lettura(7, String.format("2028-%02d-%02d", 1 + i / 28, 1 + i % 28), m("eth0", 100 + i));
        ok(t.giorni() == TrafficoRete.GIORNI, "40 giorni: " + t.giorni());
        ok(TrafficoRete.leggi("rotto\nprima eth0 x\ngiorno ieri eth0 3\n").giorni() == 0, "righe rotte");
        ok(TrafficoRete.leggi(null).giorni() == 0, "vuoto");
        ok(TrafficoRete.leggi(t.salva()).salva().equals(t.salva()), "andata e ritorno");
        ok(TrafficoRete.testo(m("eth0", 12_340_000, "wlan0", 0)).equals("eth0 12.3 MB"), "testo");
        ok(TrafficoRete.nome("eth0.100").equals("eth0.100") && TrafficoRete.nome("rmnet_data0").equals("rmnet_data0"), "nomi");
        ok(TrafficoRete.nome("enx00e04c68a1b2").equals("altra") && TrafficoRete.nome("a b").equals("altra"), "indirizzo MAC nel nome");
    }

    private static void regola() {
        for (int c = 0; c < 100; c++) ok(StudioDatiRegola.permesso(c) == (c == 3 || c == 4 || c == 8 || c == 9), "codice " + c);
        StudioDatiRegola r = new StudioDatiRegola();
        ok(!r.tocca(20_000, false), "home non davanti");
        ok(r.tocca(50_000, true) && r.letto(50_000, 0, 0) == null, "prima lettura");
        ok(!r.tocca(80_000, true), "troppo presto");
        ok(r.tocca(121_000, true) && r.letto(121_000, 0, 0) == null, "2 minuti");
        ok(!r.tocca(301_000, false), "5 minuti ma home non davanti");
        ok(r.tocca(330_000, true) && r.letto(330_000, 0, 0) == null, "5 minuti, appena torna la home");
        ok(r.tocca(601_000, true), "10 minuti");
        ok("2 min 0/0, 5 min 0/0, 10 min 12/4".equals(r.letto(601_000, 12, 4)), "riletture");
        ok(!r.tocca(700_000, true) && r.tocca(901_000, true) && r.letto(901_000, 1, 1) == null, "poi ogni 5 minuti");
        StudioDatiRegola tardi = new StudioDatiRegola();   // launcher ripartito dopo i 10 minuti: una lettura sola
        ok(tardi.tocca(3_600_000, true) && !tardi.tocca(3_630_000, true), "ripartito tardi");
        ok(StudioDatiRegola.segnale(5).equals("debole") && StudioDatiRegola.segnale(10).equals("medio")
                && StudioDatiRegola.segnale(31).equals("buono") && StudioDatiRegola.segnale(99).equals("non noto")
                && StudioDatiRegola.segnale(-1).equals("non noto"), "fasce");
        ok(StudioDatiRegola.rete(4).equals("4G") && StudioDatiRegola.rete(0).contains("non fornita"), "rete");
    }
}
