// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.HashMap;
import java.util.Map;

/**
 * 1.0.3: prove senza Android di levetta del volante, collegamento con MG4 Radio, loghi DAB e parole generiche, controlli
 * rimandati, officina comune, tema per le altre app, tocchi vicini nel menu Clima, barra in basso, grafico dei consumi.
 */
public final class V103Check {
    private static int errors;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) errors++;
        System.out.println((ok ? "ok   " : "NO   ") + what + (ok ? "" : ": " + got + " invece di " + want));
    }

    private static void yes(String what, boolean b) {
        eq(what, b, true);
    }

    private static String norm(String s) {
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    public static void main(String[] a) {
        // ---- punto 1: levetta ----
        int N = Integer.MIN_VALUE;
        eq("levetta: 300 avviso SAIC = avanti (tabella 1.0.4)", LeverRoute.key(true, 300, N, N), LeverRoute.NEXT);
        eq("levetta: 299 avviso SAIC = indietro (tabella 1.0.4)", LeverRoute.key(true, 299, N, N), LeverRoute.PREV);
        eq("levetta: 301 avviso SAIC = pressione", LeverRoute.key(true, 301, N, N), LeverRoute.PRESS);
        eq("levetta: 3 (Home) dall'avviso non è levetta", LeverRoute.key(true, 3, N, N), LeverRoute.NONE);
        eq("levetta: tasto multimediale 87 = avanti", LeverRoute.key(false, 87, N, N), LeverRoute.NEXT);
        eq("levetta: tasto multimediale 88 = indietro", LeverRoute.key(false, 88, N, N), LeverRoute.PREV);
        for (int k : new int[]{85, 79, 126, 127}) eq("levetta: tasto multimediale " + k + " = pressione", LeverRoute.key(false, k, N, N), LeverRoute.PRESS);
        eq("levetta: codice imparato 310 = avanti", LeverRoute.key(true, 310, 310, 311), LeverRoute.NEXT);
        eq("levetta: doppio avviso entro 400 ms = una pressione", LeverRoute.duplicate(LeverRoute.NEXT, 1000, LeverRoute.NEXT, 1300), true);
        eq("levetta: stesso tasto dopo 400 ms = nuova pressione", LeverRoute.duplicate(LeverRoute.NEXT, 1000, LeverRoute.NEXT, 1450), false);
        eq("levetta: tasto diverso = nuova pressione", LeverRoute.duplicate(LeverRoute.NEXT, 1000, LeverRoute.PREV, 1100), false);
        eq("levetta: in chiamata ignorato", LeverRoute.ignored(true, false, LeverRoute.S_RADIO), "chiamata");
        eq("levetta: in R ignorato", LeverRoute.ignored(false, true, LeverRoute.S_SESSION), "R");
        eq("levetta: con AA/CarPlay non si tocca", LeverRoute.ignored(false, false, LeverRoute.S_PROJECTION), "AA-CarPlay");
        eq("levetta: radio senza blocchi", LeverRoute.ignored(false, false, LeverRoute.S_RADIO), null);
        // auto che cambia entro 500 ms / auto che non cambia
        yes("levetta: l'auto ha cambiato stazione da sola", LeverRoute.carDid(LeverRoute.NEXT, "1:101500:0:fm_a", true, "1:102300:0:fm_b", true));
        eq("levetta: l'auto non ha cambiato niente", LeverRoute.carDid(LeverRoute.NEXT, "1:101500:0:fm_a", true, "1:101500:0:fm_a", true), false);
        yes("levetta: pressione, l'auto ha messo in pausa da sola", LeverRoute.carDid(LeverRoute.PRESS, "x", true, "x", false));
        eq("levetta: pressione, niente pausa", LeverRoute.carDid(LeverRoute.PRESS, "x", true, "x", true), false);
        // azioni
        eq("levetta: radio con preferite = preferite", LeverRoute.action(LeverRoute.NEXT, LeverRoute.S_RADIO, false, 5), LeverRoute.A_FAV);
        eq("levetta: radio senza preferite = elenco stazioni", LeverRoute.action(LeverRoute.PREV, LeverRoute.S_RADIO, false, 0), LeverRoute.A_RADIO_SKIP);
        eq("levetta: radio, pressione = tasto play", LeverRoute.action(LeverRoute.PRESS, LeverRoute.S_RADIO, false, 3), LeverRoute.A_RADIO_PLAY);
        eq("levetta: MG4 Radio presente = comando a lei", LeverRoute.action(LeverRoute.NEXT, LeverRoute.S_RADIO, true, 5), LeverRoute.A_LINK);
        eq("levetta: MG4 Radio assente = launcher", LeverRoute.action(LeverRoute.NEXT, LeverRoute.S_RADIO, false, 0), LeverRoute.A_RADIO_SKIP);
        eq("levetta: USB avanti = sessione", LeverRoute.action(LeverRoute.NEXT, LeverRoute.S_SESSION, true, 0), LeverRoute.A_SESSION_SKIP);
        eq("levetta: USB pressione = play/pausa della sessione", LeverRoute.action(LeverRoute.PRESS, LeverRoute.S_SESSION, false, 0), LeverRoute.A_SESSION_PLAY);
        eq("levetta: AA/CarPlay = niente", LeverRoute.action(LeverRoute.NEXT, LeverRoute.S_PROJECTION, false, 0), LeverRoute.A_NOTHING);
        eq("levetta: comando a MG4 Radio, suona → pausa", LeverRoute.linkCommand(LeverRoute.PRESS, true), "pausa");
        eq("levetta: comando a MG4 Radio, in pausa → play", LeverRoute.linkCommand(LeverRoute.PRESS, false), "play");
        eq("levetta: comando a MG4 Radio avanti", LeverRoute.linkCommand(LeverRoute.NEXT, true), "avanti");
        yes("levetta: instradamento mai «—»", !LeverRoute.route(LeverRoute.A_SESSION_SKIP, "com.saicmotor.media usb").contains("—"));

        // ---- punto 3: collegamento con MG4 Radio ----
        eq("radio: non installata", RadioLinkLogic.source(false, 0, false, 0, true), "launcher (MG4 Radio non installata)");
        yes("radio: senza contratto 1 = launcher", RadioLinkLogic.source(true, 0, true, 0, true).startsWith("launcher (MG4 Radio senza contratto"));
        yes("radio: senza permesso = launcher", RadioLinkLogic.source(true, 1, false, 0, true).startsWith("launcher (permesso"));
        eq("radio: contratto 1 e permesso = MG4 Radio", RadioLinkLogic.source(true, 1, true, 0, true), "MG4 Radio (contratto 1)");
        yes("radio: non ha risposto in 5 s = launcher", RadioLinkLogic.source(true, 1, true, 123, false).contains("5 s"));
        eq("radio: dopo il cambio di sorgente si riprova", RadioLinkLogic.source(true, 1, true, 123, true), "MG4 Radio (contratto 1)");
        yes("radio: linked", RadioLinkLogic.linked("MG4 Radio (contratto 1)"));
        eq("radio: rilettura con la radio a schermo dopo 30 s", RadioLinkLogic.refreshDue(true, 1000, 31_000), true);
        eq("radio: niente rilettura prima di 30 s", RadioLinkLogic.refreshDue(true, 1000, 20_000), false);
        eq("radio: niente rilettura con un'altra app davanti", RadioLinkLogic.refreshDue(false, 1000, 100_000), false);
        eq("radio: frequenza 101500 kHz", RadioLinkLogic.freqText(101500, ','), "101,5");
        eq("radio: frequenza 87600 kHz", RadioLinkLogic.freqText(87600, '.'), "87.6");
        yes("radio: uri del logo valido", RadioLinkLogic.logoUri("content://com.mg4.radio.collegamento/logo/rtl1025"));
        eq("radio: uri di un altro provider rifiutato", RadioLinkLogic.logoUri("content://altro/logo/x"), false);
        eq("radio: uri con .. rifiutato", RadioLinkLogic.logoUri("content://com.mg4.radio.collegamento/logo/../x"), false);
        yes("radio: comando sintonizza valido", RadioLinkLogic.validCommand("sintonizza"));
        eq("radio: comando sconosciuto", RadioLinkLogic.validCommand("cancella"), false);

        // ---- punto 2: logo DAB (doppia lettura, SId, stazione invariata) ----
        DabLogoGate g = new DabLogoGate();
        eq("dab: senza SId non si salva", g.offer("dab_x", 0, 77, 0), false);
        eq("dab: prima lettura", g.offer("dab_5a01", 0x5a01, 77, 1000), false);
        eq("dab: seconda lettura troppo vicina", g.offer("dab_5a01", 0x5a01, 77, 1500), false);
        eq("dab: seconda lettura uguale dopo 1 s = si salva", g.offer("dab_5a01", 0x5a01, 77, 2100), true);
        eq("dab: una volta sola", g.offer("dab_5a01", 0x5a01, 77, 4000), false);
        eq("dab: immagine di un'altra stazione del multiplex (stazione cambiata)", g.offer("dab_5a02", 0x5a02, 77, 5000), false);
        eq("dab: torna la stazione di prima, si riparte", g.offer("dab_5a01", 0x5a01, 88, 5200), false);
        eq("dab: immagine diversa alla lettura dopo = si riparte", g.offer("dab_5a01", 0x5a01, 99, 6500), false);

        // ---- punto 2: parole generiche e «#» davanti ----
        Map<String, Object> files = new HashMap<>();
        for (String f : new String[]{"radio", "rtl1025", "radio90s", "teddy"}) files.put(f, f);
        eq("loghi: «RADIO UNERHÖRT» non prende il logo radio", LogoMatch.prefix(files, norm("RADIO UNERHÖRT"), "RADIO UNERHÖRT"), null);
        eq("loghi: «Radio TEDDY Hits» non prende il logo radio", LogoMatch.prefix(files, norm("Radio TEDDY Hits"), "Radio TEDDY Hits") == null
                || !"radio".equals(LogoMatch.prefix(files, norm("Radio TEDDY Hits"), "Radio TEDDY Hits")), true);
        eq("loghi: «Radio 90s 90s» = radio90s (parola vera dopo radio)", LogoMatch.prefix(files, norm("Radio 90s 90s"), "Radio 90s 90s"), "radio90s");
        eq("loghi: «RTL 102.5 Traffic» = rtl1025", LogoMatch.prefix(files, norm("RTL 102.5 Traffic"), "RTL 102.5 Traffic"), "rtl1025");
        eq("loghi: «#RTL 102.5» pulito", LogoMatch.cleanName("#RTL 102.5"), "RTL 102.5");
        eq("loghi: «#RTL 102.5» = rtl1025 (nome esatto)", LogoMatch.exact(files, null, norm(LogoMatch.cleanName("#RTL 102.5"))), "rtl1025");
        yes("loghi: elenco delle parole generiche", LogoMatch.GENERIC.contains("radio") && LogoMatch.GENERIC.contains("fm")
                && LogoMatch.GENERIC.contains("dab") && LogoMatch.GENERIC.contains("das") && LogoMatch.GENERIC.contains("die")
                && LogoMatch.GENERIC.contains("der") && LogoMatch.GENERIC.contains("the") && LogoMatch.GENERIC.contains("la")
                && LogoMatch.GENERIC.contains("il") && LogoMatch.GENERIC.contains("rete") && LogoMatch.GENERIC.contains("network")
                && LogoMatch.GENERIC.contains("hits") && LogoMatch.GENERIC.contains("music") && LogoMatch.GENERIC.contains("musica"));

        // ---- punto 2: controlli rimandati ----
        eq("controlli: pronto = si controlla", CheckGate.decide(true, 5_000), CheckGate.CHECK);
        eq("controlli: non pronto = si aspetta", CheckGate.decide(false, 60_000), CheckGate.WAIT);
        eq("controlli: non pronto dopo 2 minuti = non controllato", CheckGate.decide(false, 120_000), CheckGate.SKIP);
        eq("controlli: orologio al 01/01/1970 non giusto", CheckGate.clockOk(0), false);
        eq("controlli: orologio del 2026 giusto", CheckGate.clockOk(1798000000000L), true);
        yes("controlli: «non controllato» non è un ✗", !CheckGate.notChecked("radio non in onda").contains("✗"));

        // ---- punto 4: officina comune ----
        long now = 1_800_000_000_000L;
        eq("officina: vuota", OfficinaLogic.until("", now), 0L);
        eq("officina: null", OfficinaLogic.until(null, now), 0L);
        eq("officina: 0", OfficinaLogic.until("0", now), 0L);
        eq("officina: testo", OfficinaLogic.until("domani", now), 0L);
        eq("officina: passata", OfficinaLogic.until(String.valueOf(now - 1), now), 0L);
        eq("officina: futura", OfficinaLogic.until(String.valueOf(now + 5000), now), now + 5000);
        eq("officina: futura con spazi", OfficinaLogic.until(" " + (now + 5000) + " ", now), now + 5000);
        eq("officina: 3 giorni", OfficinaLogic.startValue(now, 3), String.valueOf(now + 3 * 86_400_000L));
        eq("officina: passaggio dalla vecchia (più lontana)", OfficinaLogic.migrate(now + 10_000, String.valueOf(now + 5000), now), String.valueOf(now + 10_000));
        eq("officina: passaggio dalla vecchia (già coperta)", OfficinaLogic.migrate(now + 1000, String.valueOf(now + 5000), now), null);
        eq("officina: vecchia scaduta non passa", OfficinaLogic.migrate(now - 1, "", now), null);
        eq("officina: vecchia con chiave comune vuota", OfficinaLogic.migrate(now + 1000, null, now), String.valueOf(now + 1000));
        eq("officina: scadenza (un attimo dopo la fine)", OfficinaLogic.active(String.valueOf(now + 1000), now + 1001), false);
        eq("officina: riga del log, Termina", OfficinaLogic.stateLine(false, 0, "com.mg4.store", false, ""), "spenta (Termina da com.mg4.store)");
        eq("officina: riga del log, scaduta", OfficinaLogic.stateLine(false, 0, "", true, ""), "spenta (scaduta)");

        // ---- punto 4: tema per le altre app ----
        eq("tema: giorno", ThemeKey.value(true, Boolean.TRUE), "giorno");
        eq("tema: notte", ThemeKey.value(true, Boolean.FALSE), "notte");
        eq("tema: il launcher non decide (officina) = vuota", ThemeKey.value(false, Boolean.TRUE), "");
        eq("tema: non ancora deciso = vuota", ThemeKey.value(true, null), "");
        eq("tema: lettura giorno", ThemeKey.read("giorno"), Boolean.TRUE);
        eq("tema: lettura notte", ThemeKey.read("notte"), Boolean.FALSE);
        eq("tema: lettura vuota = launcher assente", ThemeKey.read(""), null);
        eq("tema: valore strano = launcher assente", ThemeKey.read("NOTTE"), null);
        eq("tema: chiave assente", ThemeKey.read(null), null);

        // ---- punto 8: tocchi vicini nel menu Clima ----
        TouchGuard tg = new TouchGuard();
        eq("clima: sedile passeggero", tg.accept("seatR", 1000), true);
        eq("clima: sedile passeggero di nuovo (stesso tasto)", tg.accept("seatR", 1200), true);
        eq("clima: volante entro 400 ms = ignorato", tg.accept("wheel", 1450), false);
        eq("clima: sedile ancora (stesso tasto)", tg.accept("seatR", 1500), true);
        eq("clima: volante dopo 400 ms = vale", tg.accept("wheel", 1950), true);

        // ---- punto 7: barra in basso ----
        eq("barra: Sempre = musica sempre", BarMusicRule.showMusic(BarMusicRule.ALWAYS, true, true), true);
        eq("barra: solo se non nella home, pannello Media aperto = niente musica", BarMusicRule.showMusic(BarMusicRule.NOT_IN_HOME, true, true), false);
        eq("barra: solo se non nella home, mappa aperta = musica", BarMusicRule.showMusic(BarMusicRule.NOT_IN_HOME, true, false), true);
        eq("barra: tasti del clima su tutta la larghezza", BarMusicRule.spreadClimate(BarMusicRule.NOT_IN_HOME, true, true), true);
        eq("barra: niente spazi elastici con Sempre", BarMusicRule.spreadClimate(BarMusicRule.ALWAYS, true, true), false);
        eq("barra: senza player non cambia niente", BarMusicRule.spreadClimate(BarMusicRule.NOT_IN_HOME, false, true), false);

        // ---- punto 5B: grafico dei consumi ----
        ConsumptionLog cl = new ConsumptionLog();
        cl.ignition(1);
        for (int i = 0; i < 20; i++) cl.sample(15f, 100f, 1.0);   // 15 kW a 100 km/h = 15 kWh/100 km
        eq("grafico: 10 punti in 20 s", cl.count(), 10);
        eq("grafico: valore 15 kWh/100 km", Math.round(cl.value(0) * 10) / 10f, 15f);
        for (int i = 0; i < 20; i++) cl.sample(-10f, 50f, 1.0);   // recupero in frenata
        yes("grafico: recupero sotto lo zero", cl.value(cl.count() - 1) < 0);
        eq("grafico: media dall'accensione", Math.round(cl.average() * 10) / 10f, Math.round((15f * 20 - 10f * 20) / (100f * 20 + 50f * 20) * 1000) / 10f);
        for (int i = 0; i < 4; i++) cl.sample(1f, 0f, 1.0);   // auto ferma
        yes("grafico: auto ferma = punto vuoto", Float.isNaN(cl.value(cl.count() - 1)));
        eq("grafico: stessa accensione non azzera", cl.ignition(1), false);
        eq("grafico: nuova accensione azzera", cl.ignition(2) && cl.count() == 0 && Float.isNaN(cl.average()), true);
        eq("grafico: scala fissa, 50 si disegna in cima", ConsumptionLog.y(50, 0, 400), 0f);
        eq("grafico: scala fissa, -30 si disegna in fondo", ConsumptionLog.y(-30, 0, 400), 400f);
        eq("grafico: zero al 75%", ConsumptionLog.y(0, 0, 400), 300f);
        for (int i = 0; i < 2 * ConsumptionLog.POINTS + 10; i++) cl.sample(10f, 60f, 1.0);
        eq("grafico: al massimo 10 minuti di punti", cl.count(), ConsumptionLog.POINTS);

        // ---- aggiunta: avvio prima dello sblocco (servizio connesso → osservatore scatta → sblocco) ----
        LockedStart ls = new LockedStart();
        int migr = 0, firstCheck = 0, normalChecks = 0, readsLocked = 0;
        boolean unlocked = false;
        if (ls.connected(unlocked, 1000)) {
            migr++;
            firstCheck++;
        }
        for (int i = 0; i < 3; i++) {   // l'osservatore scatta tre volte con l'utente bloccato
            if (ls.observer(unlocked)) normalChecks++;
        }
        readsLocked = migr + firstCheck + normalChecks;   // ogni controllo leggerebbe le preferenze
        eq("bloccato: zero accessi alle preferenze", readsLocked, 0);
        eq("bloccato: serve ancora il controllo completo", ls.needFull(), true);
        unlocked = true;
        if (ls.unlocked(6500)) {
            migr++;
            firstCheck++;
        }
        if (ls.unlocked(7000)) {   // secondo avviso di sblocco (ricevitore e start()): niente doppioni
            migr++;
            firstCheck++;
        }
        if (ls.connected(unlocked, 7100)) {
            migr++;
            firstCheck++;
        }
        eq("sblocco: passaggio dalla vecchia officina una sola volta", migr, 1);
        eq("sblocco: primo controllo una sola volta", firstCheck, 1);
        eq("dopo lo sblocco l'osservatore controlla normalmente", ls.observer(true), true);
        eq("accessi rimandati: 2 + 3 scatti dell'osservatore", ls.deferred(), 5);
        yes("verifica.avvioBloccato: sblocco dopo 5.5 s", ls.report().contains("sblocco dopo 5.5 s"));
        yes("verifica.avvioBloccato: 0 letture prima dello sblocco", ls.report().contains("prima dello sblocco: 0"));
        LockedStart ls2 = new LockedStart();
        eq("utente già sbloccato: controllo subito", ls2.connected(true, 0), true);
        eq("utente già sbloccato: una volta sola", ls2.unlocked(0) && !ls2.unlocked(1), true);
        yes("utente già sbloccato: niente da rimandare", ls2.report().contains("nessun accesso da rimandare"));

        // ---- aggiunta punto 4: crash recenti divisi dall'ultimo aggiornamento ----
        String crashTxt = "--------- beginning of crash\n"
                + "12-27 10:00:00.000 E/AndroidRuntime( 1): FATAL EXCEPTION: main\n12-27 10:00:00.001 E/AndroidRuntime( 1): Process: com.mg4.launcher\n"
                + "12-30 09:00:00.000 E/AndroidRuntime( 2): FATAL EXCEPTION: main\n12-30 09:00:00.001 E/AndroidRuntime( 2): Process: com.altra.app\n"
                + "01-01 00:00:05.000 E/AndroidRuntime( 3): FATAL EXCEPTION: main\n";
        CrashAge.Clock clk = l -> l.startsWith("12-27") ? 1000L : l.startsWith("12-30") ? 5000L : l.startsWith("01-01") ? -1L : 0L;
        CrashAge.Result cr = CrashAge.split(crashTxt, clk, 3000L, 6000L, true, "1.0.3", "com.mg4.launcher");
        eq("crash: uno prima dell'aggiornamento", cr.old, 1);
        eq("crash: uno dopo", cr.recent, 1);
        eq("crash: uno senza ora", cr.unknown, 1);
        yes("crash: quelli di prima in fondo con il titolo", cr.text.indexOf("prima dell'aggiornamento a 1.0.3: 1 arresto")
                > cr.text.indexOf("com.altra.app") && cr.text.endsWith("Process: com.mg4.launcher\n"));
        yes("crash: verifica senza ✗ (quello del launcher è di prima)", cr.line.startsWith("· ") && cr.line.contains("launcher 0"));
        CrashAge.Result cr2 = CrashAge.split(crashTxt, clk, 3000L, 6000L, false, "1.0.3", "com.mg4.launcher");
        yes("crash: orologio non sincronizzato = scritto, niente divisione", cr2.old == 0 && cr2.text.startsWith("(ora non affidabile"));
        yes("crash: launcher dopo l'aggiornamento = ✗", CrashAge.split(crashTxt, clk, 500L, 6000L, true, "1.0.3", "com.mg4.launcher").line.startsWith("✗"));
        eq("crash: nessuno", CrashAge.split("", clk, 1, 2, true, "1.0.3", "x").text, "nessuno\n");

        // ---- aggiunta finale punto 1: decorazioni delle feste ----
        eq("feste: raggio 0 non valido", com.mg4.launcher.ui.FestiveSafe.ok(0f), false);
        eq("feste: raggio negativo non valido", com.mg4.launcher.ui.FestiveSafe.ok(-3f), false);
        eq("feste: raggio NaN non valido", com.mg4.launcher.ui.FestiveSafe.ok(Float.NaN), false);
        eq("feste: raggio infinito non valido", com.mg4.launcher.ui.FestiveSafe.ok(Float.POSITIVE_INFINITY), false);
        eq("feste: raggio 57,2 valido", com.mg4.launcher.ui.FestiveSafe.ok(57.2f), true);
        eq("feste: densità 0 con raggio buono = non valido", com.mg4.launcher.ui.FestiveSafe.ok(26f, 0f), false);
        eq("feste: prova di Halloween con la home a misura zero", com.mg4.launcher.ui.FestiveSafe.skip(0, 0, 1f, 26f, 4), "home non ancora misurata");
        eq("feste: prova di Capodanno con la home a misura zero", com.mg4.launcher.ui.FestiveSafe.skip(1920, 0, 1f, 34f, 4), "home non ancora misurata");
        eq("feste: densità 0 (raggio dp a zero)", com.mg4.launcher.ui.FestiveSafe.skip(1920, 720, 0f, 0f, 4), "densità dello schermo non valida");
        eq("feste: raggio NaN", com.mg4.launcher.ui.FestiveSafe.skip(1920, 720, 1f, Float.NaN, 4), "raggio non valido");
        eq("feste: nessuna zona libera (nessun errore, niente pipistrelli)", com.mg4.launcher.ui.FestiveSafe.skip(1920, 720, 1f, 26f, 0), "nessuna zona libera");
        eq("feste: tutto buono = si disegna", com.mg4.launcher.ui.FestiveSafe.skip(1920, 720, 1f, 26f, 6), null);
        eq("feste: tema.errore una volta al giorno", com.mg4.launcher.ui.FestiveSafe.logToday("2026-12-31", "2026-12-31"), false);
        eq("feste: tema.errore il giorno dopo", com.mg4.launcher.ui.FestiveSafe.logToday("2026-12-31", "2027-01-01"), true);

        System.out.println(errors == 0 ? "TUTTE OK" : errors + " ERRORI");
        if (errors != 0) System.exit(1);
    }
}
