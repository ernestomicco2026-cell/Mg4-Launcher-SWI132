// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import com.mg4.launcher.ui.LuciFigura;
import com.mg4.launcher.ui.RadioNome;
import com.mg4.launcher.ui.TileFit;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** 1.0.2: prove senza Android di paese della «Festa del Paese», abbinamento dei loghi e interruttore delle luci. */
public final class V102Check {
    private static int errors;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) errors++;
        System.out.println((ok ? "ok   " : "NO   ") + what + (ok ? "" : ": " + got + " invece di " + want));
    }

    /** Stessa normalizzazione di StationLogos.norm (minuscole, senza accenti, solo lettere e cifre). */
    static String norm(String s) {
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    static PaeseAuto.AutoInfo info(String tz, String lang, String regionTag, String regionCountry) {
        PaeseAuto.AutoInfo a = new PaeseAuto.AutoInfo();
        a.tz = tz;
        a.tzCountry = PaeseAuto.TZ_COUNTRY.get(tz);
        a.lang = lang;
        a.langCountry = PaeseAuto.LANG_COUNTRY.get(lang);
        a.region = regionTag;
        a.regionCountry = PaeseAuto.known(regionCountry) ? regionCountry : null;
        return a;
    }

    public static void main(String[] args) throws Exception {
        // --- punto 2: Festa del Paese con lo stesso paese dei loghi
        String auto = PaeseAuto.decide(info("Europe/Rome", "it", "it-CH", "CH"), (char) 0, null, 0).country;
        eq("it-CH + Europe/Rome + it, niente scelta a mano → IT", PaeseAuto.festa("auto", auto)[0], "IT");
        eq("fonte: automatico", PaeseAuto.festa("auto", auto)[1], "automatico");
        eq("scelta loghi a mano FR → FR", PaeseAuto.festa("FR", auto)[0], "FR");
        eq("scelta loghi a mano «PT,ES» → primo paese", PaeseAuto.festa("PT,ES", auto)[0], "PT");
        eq("fonte: scelta a mano", PaeseAuto.festa("FR", auto)[1], "scelta loghi a mano");
        eq("loghi mai partiti (null) → automatico", PaeseAuto.festa(null, "IT")[0], "IT");
        eq("pt-PT con fuso di Londra: decide l'accordo lingua e regione", PaeseAuto.decide(info("Europe/London", "pt", "pt-PT", "PT"), (char) 0, null, 0).country, "PT");

        // --- punto 1a: abbinamento esatto, inizio, alias (nessuna somiglianza automatica)
        Map<String, Integer> files = new HashMap<>();
        for (String f : new String[]{"rtl1025", "radioobservador", "rfm", "radiocomercial"}) files.put(f, 1);
        Map<String, String> alias = new HashMap<>();
        alias.put("obsrvdor", "radioobservador");
        eq("nome esatto", LogoMatch.exact(files, alias, "rfm"), "rfm");
        eq("con «radio» davanti", LogoMatch.exact(files, alias, "comercial"), "radiocomercial");
        eq("sigla RDS tagliata via alias", LogoMatch.exact(files, alias, "obsrvdor"), "radioobservador");
        eq("sigla senza alias: nessun logo (niente somiglianze)", LogoMatch.exact(files, alias, "obsrvdr"), null);
        // aggiunta J: almeno 4 caratteri, confine di parola, un solo candidato
        eq("inizio del nome", LogoMatch.prefix(files, "rtl1025traffic", "RTL 102.5 Traffic"), "rtl1025");
        eq("inizio troppo corto non vale", LogoMatch.prefix(files, "rfmplus", "RFM Plus"), null);
        eq("mai a metà parola", LogoMatch.prefix(files, "rtl10250", "RTL 102.50"), null);
        eq("a metà parola, anche lungo", LogoMatch.prefix(files, "radiocomercialx", "RadioComercialX"), null);
        eq("su un confine di parola", LogoMatch.prefix(files, "radiocomercialrock", "Rádio Comercial Rock"), "radiocomercial");
        eq("senza nome trasmesso: niente", LogoMatch.prefix(files, "rtl1025traffic", null), null);
        Map<String, Integer> two = new HashMap<>(files);
        // 1.0.3 (punto 2): «radio» da sola è una parola generica e non è più un candidato; due candidati veri restano ambigui
        two.put("radio", 1);
        two.put("radiocom", 1);
        eq("solo «radio» in più: non conta (parola generica)", LogoMatch.prefix(two, "radiocomercialrock", "Radio Comercial Rock"), "radiocomercial");
        two.put("radiocomercialrock", 1);
        eq("due candidati: nessun logo", LogoMatch.prefix(two, "radiocomercialrockhits", "Radio Comercial Rock Hits"), null);
        eq("logo ereditato: stessa immagine, altra stazione", String.valueOf(LogoMatch.inherited("dab_1", 77, "dab_2", 77)), "true");
        eq("stessa stazione: non ereditato", String.valueOf(LogoMatch.inherited("dab_1", 77, "dab_1", 77)), "false");
        eq("immagine nuova: non ereditato", String.valueOf(LogoMatch.inherited("dab_1", 77, "dab_2", 78)), "false");

        // --- punto 1b: alias del Portogallo dal pacchetto vero
        String zip = args.length > 0 ? args[0] : "loghi/PT.zip";
        Map<String, Integer> pt = new HashMap<>();
        Map<String, String> ptAlias = new HashMap<>();
        try (ZipFile z = new ZipFile(zip)) {
            java.util.Enumeration<? extends ZipEntry> en = z.entries();
            while (en.hasMoreElements()) {
                String n = en.nextElement().getName();
                if (!n.equals("alias.txt")) pt.put(norm(n.substring(0, n.lastIndexOf('.'))), 1);
            }
            try (BufferedReader r = new BufferedReader(new InputStreamReader(z.getInputStream(z.getEntry("alias.txt")), "UTF-8"))) {
                String line;
                while ((line = r.readLine()) != null) {
                    int eq = line.indexOf('=');
                    if (line.trim().isEmpty() || line.startsWith("#") || eq <= 0) continue;
                    ptAlias.put(norm(line.substring(0, eq)), norm(line.substring(eq + 1)));
                }
            }
        }
        eq("PT: «OBSRVDOR» → Observador", LogoMatch.exact(pt, ptAlias, norm("OBSRVDOR")), "radioobservador");
        eq("PT: «COMRCIAL» → Rádio Comercial", LogoMatch.exact(pt, ptAlias, norm("COMRCIAL")), "radiocomercial");
        eq("PT: «RUM» → Rádio Universitária do Minho", LogoMatch.exact(pt, ptAlias, norm("RUM")), "radiouniversitariauminho");
        eq("PT: «Antena 1» non va più a Beat FM", LogoMatch.exact(pt, ptAlias, norm("Antena 1")), "radioantena1");
        eq("PT: «Antena 3» senza logo (niente Beat FM)", LogoMatch.exact(pt, ptAlias, norm("Antena 3")), null);
        eq("PT: «Mega Hits» per nome", LogoMatch.exact(pt, ptAlias, norm("Mega Hits")), "megahits");
        int wrong = 0;
        for (String v : ptAlias.values()) if (v.equals("beatfm") || v.equals("4drivejazz") || v.equals("antenna2opera")) wrong++;
        eq("PT: nessun alias verso Beat FM, 4Drive Jazz o Antenna 2 Opera", wrong, 0);
        for (String v : ptAlias.values()) if (!pt.containsKey(v)) { eq("alias verso un file che esiste: " + v, false, true); }

        // --- punto 3: interruttore luci (accesa = visibili, spenta = nascoste)
        eq("opzione spenta: fari nascosti anche con i fari accesi", LuciFigura.beam(false, 1, 1, 1, 1), LuciFigura.HIDDEN);
        eq("opzione accesa: anabbaglianti", LuciFigura.beam(true, 1, 1, 0, 1), 2);
        eq("opzione accesa: abbaglianti", LuciFigura.beam(true, 1, 1, 1, 1), 3);
        eq("opzione accesa, fonti distinte non lette ma leva su acceso: fari (livello 2 dalla 1.0.4)", LuciFigura.beam(true, -1, -1, -1, 1), 2);
        eq("opzione accesa, tutto spento", LuciFigura.beam(true, 0, 0, 0, 0), 0);
        eq("frecce nascoste con l'opzione spenta", LuciFigura.lever(false, 3), 0);
        eq("frecce con l'opzione accesa", LuciFigura.lever(true, 1), 1);
        // allineamento punto comune 3: acceso sotto −2 kW, spento sopra −1 kW
        eq("stop: recupero oltre 2 kW", LuciFigura.stop(true, -3.2f, false), true);
        eq("stop: recupero di 1,5 kW da spento: resta spento", LuciFigura.stop(true, -1.5f, false), false);
        eq("stop: recupero di 1,5 kW da acceso: resta acceso (niente lampeggio)", LuciFigura.stop(true, -1.5f, true), true);
        eq("stop: sopra −1 kW si spegne", LuciFigura.stop(true, -0.8f, true), false);
        eq("stop: consumo positivo", LuciFigura.stop(true, 8f, true), false);
        eq("stop: opzione spenta", LuciFigura.stop(false, -5f, false), false);
        eq("stop: consumo non letto", LuciFigura.stop(true, Float.NaN, true), false);

        // --- aggiunta A: nome della stazione nel riquadro radio grande
        eq("FM con nome RDS", RadioNome.name(false, "DEEJAY", "", "FM", "101.5", "MHz")[0], "DEEJAY");
        eq("fonte RDS", RadioNome.name(false, "DEEJAY", "", "FM", "101.5", "MHz")[1], "RDS");
        eq("titolo «FM 87.50» e nome nella riga sotto", RadioNome.name(false, "FM 87.50", "Radio Frajer", "FM", "87.5", "MHz")[0], "Radio Frajer");
        eq("titolo «101.5 MHz» senza nome: frequenza", RadioNome.name(false, "101.5 MHz", "", "FM", "101.5", "MHz")[0], "FM 101.5 MHz");
        eq("fonte frequenza", RadioNome.name(false, "101.5 MHz", "", "FM", "101.5", "MHz")[1], "frequenza");
        eq("DAB con servizio", RadioNome.name(true, "Radio 24", "", "DAB+", "", "")[0], "Radio 24");
        eq("DAB senza nome", RadioNome.name(true, "", "", "DAB+", "", "")[0], "DAB+");
        eq("«87,5» è frequenza", RadioNome.isFreq("87,5"), true);
        eq("«105 DAB» è un nome", RadioNome.isFreq("105 DAB"), false);

        // --- aggiunta B: con «Un solo player» la striscia non c'è e la mappa prende tutto il pannello
        TileFit.Result conStriscia = TileFit.fit(1144, 516, 1920, 720, 0, 0, 1920, 720, 60);
        TileFit.Result unico = TileFit.fit(1144, 516, 1920, 720, 0, 0, 1920, 720, Integer.MAX_VALUE);
        eq("di serie: striscia sotto la mappa", conStriscia.stripH > 0, true);
        eq("un solo player: niente striscia", unico.stripH, 0);

        // --- aggiunta C: «Solo parabrezza» nel giro della direzione dell'aria
        eq("giro: piedi+parabrezza → solo parabrezza", com.mg4.launcher.ui.ClimaGiro.next(3, true), 4);
        eq("giro: solo parabrezza → viso", com.mg4.launcher.ui.ClimaGiro.next(4, true), 0);
        eq("giro: rifiutato dall'auto, si salta", com.mg4.launcher.ui.ClimaGiro.next(3, false), 0);

        // --- aggiunta F: levetta solo sulle stazioni preferite
        eq("preferite: avanti", FavCycle.next(3, 0, true), 1);
        eq("preferite: avanti dall'ultima torna alla prima", FavCycle.next(3, 2, true), 0);
        eq("preferite: indietro dalla prima va all'ultima", FavCycle.next(3, 0, false), 2);

        // --- aggiunta H: R all'accensione solo se confermata, tasto Home
        RetroLogic r = new RetroLogic();
        r.boot(0);
        r.gear(RetroLogic.REVERSE, 100);
        eq("R all'accensione: in attesa, non ancora retro", r.reverse(), false);
        r.gear(RetroLogic.PARK, 300);
        eq("R falsa scartata da una lettura P", r.reverse() || r.reversePending(), false);
        eq("R da confermare: il launcher resta da parte", r.blockReason(250, false, null, false, false) == null, false);
        eq("dopo la R non confermata: 3 s di prudenza", String.valueOf(r.blockReason(1000, false, null, false, false)).startsWith("uscita dalla R non confermata"), true);
        r.gear(RetroLogic.REVERSE, 1000);
        r.gear(RetroLogic.REVERSE, 1600);
        eq("R confermata dalla seconda lettura dopo 500 ms", r.reverse(), true);
        RetroLogic r2 = new RetroLogic();
        r2.boot(0);
        r2.gear(RetroLogic.REVERSE, 20_000);
        eq("dopo la finestra dell'accensione una R conta subito", r2.reverse(), true);
        eq("marcia vecchia da rileggere", r2.gearStale(20_000 + RetroLogic.STALE_MS + 1), true);
        eq("Home: R e telecamera visibile → resta", RetroLogic.homeBlock(RetroLogic.REVERSE, true) != null, true);
        eq("Home: R senza telecamera → torna il launcher", RetroLogic.homeBlock(RetroLogic.REVERSE, false), null);
        eq("Home: P con telecamera → torna il launcher", RetroLogic.homeBlock(RetroLogic.PARK, true), null);

        // --- aggiunta I: temperature delle gomme, ultimo valore valido fino a 10 minuti
        TyreTempHold th = new TyreTempHold();
        float[] out = new float[4];
        eq("prima lettura valida", th.update(new float[]{30, 31, 29, 30}, 0, out), TyreTempHold.SHOWN);
        eq("in marcia: ultimo valido", th.update(null, 60_000, out), TyreTempHold.LAST);
        eq("ultimo valido: valore tenuto", out[1], 31f);
        eq("lettura non valida: ultimo valido", th.update(new float[]{Float.NaN, Float.NaN, Float.NaN, Float.NaN}, 120_000, out), TyreTempHold.LAST);
        eq("oltre 10 minuti: non disponibili", th.update(null, TyreTempHold.MAX_AGE_MS + 1, out), TyreTempHold.NONE);
        eq("non disponibili: valori vuoti", Float.isNaN(out[0]), true);

        // --- aggiunta M: app nel riquadro bloccata in marcia
        eq("in marcia a 50 km/h", com.mg4.launcher.ui.TileFreeze.moving(50f), true);
        eq("fermo o velocità non letta: non in marcia", com.mg4.launcher.ui.TileFreeze.moving(Float.NaN) || com.mg4.launcher.ui.TileFreeze.moving(2f), false);
        eq("fermo da 25 s in marcia: ripresa", com.mg4.launcher.ui.TileFreeze.needsRevive(30_000, 5_000, 0, true, -1, 1), true);
        eq("fermo da 25 s ad auto ferma: niente", com.mg4.launcher.ui.TileFreeze.needsRevive(30_000, 5_000, 0, false, -1, 1), false);
        eq("fotogramma da 10 s: niente", com.mg4.launcher.ui.TileFreeze.needsRevive(30_000, 20_000, 0, true, -1, 1), false);
        eq("ripresa appena fatta: si aspetta", com.mg4.launcher.ui.TileFreeze.needsRevive(40_000, 5_000, 0, true, 30_000, 1), false);
        eq("terza ripresa di fila: si aspettano 80 s", com.mg4.launcher.ui.TileFreeze.needsRevive(100_000, 5_000, 0, true, 50_000, 3), false);
        eq("attesa massima 3 minuti", com.mg4.launcher.ui.TileFreeze.gap(9), 180_000L);
        eq("mai un fotogramma: conta dall'avvio", com.mg4.launcher.ui.TileFreeze.needsRevive(25_000, -1, 0, true, -1, 1), true);

        // --- aggiunta P: home di riserva com.android.provision
        eq("provision a configurazione finita: si spegne", HomeRule.provisionBlock("com.android.provision", true, true, true), null);
        eq("configurazione non finita: si lascia", HomeRule.provisionBlock("com.android.provision", false, true, true) != null, true);
        eq("senza home di riserva: si lascia", HomeRule.provisionBlock("com.android.provision", true, false, true) != null, true);
        eq("launcher non attivo (officina): si lascia", HomeRule.provisionBlock("com.android.provision", true, true, false) != null, true);
        eq("home MG: non è provision", HomeRule.provisionBlock("com.saicmotor.launcher", true, true, true) != null, true);

        // --- allineamento, punto comune 1: letture tenute con chiave servizio + codice
        HoldMap hm = new HoldMap(4000);
        String SET = "com.saicmotor.carapi.setting.ICarSettingService", HVAC = "com.saicmotor.carapi.hvac.ICarHvacService";
        hm.hold(SET, 77, 1, 0);   // tocco su «Riconoscimento cartelli» (codice 77 delle impostazioni)
        eq("cartelli tenuti", hm.held(SET, 77, 0, 1000), 1);
        eq("sedile del guidatore (77 del clima) non prende il valore dei cartelli", hm.held(HVAC, 77, 2, 1000), 2);
        eq("tasto del sedile: livello previsto dal sedile, non dai cartelli", hm.predicted(HVAC, 77, 3, 1000), 3);
        hm.hold(HVAC, 77, 0, 1000);   // tocco sul sedile
        eq("sedile tenuto", hm.held(HVAC, 77, 3, 2000), 0);
        eq("cartelli non toccati dal sedile", hm.held(SET, 77, 0, 2000), 1);
        hm.unhold(SET, 77);
        eq("togliere i cartelli non toglie il sedile", hm.predicted(HVAC, 77, 9, 2000), 0);
        eq("53: fari automatici e alimentazione del clima separati", HoldMap.key(SET, 53).equals(HoldMap.key(HVAC, 53)), false);
        eq("scadenza", hm.held(HVAC, 77, 3, 6000), 3);

        System.out.println(errors == 0 ? "TUTTE OK" : errors + " ERRORI");
        System.exit(errors == 0 ? 0 : 1);
    }
}
