// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import com.mg4.launcher.ui.GuidaKeys;

import java.util.Arrays;
import java.util.List;

/**
 * 1.0.5: prove senza Android di levetta con la radio (preferita richiesta, pressioni ravvicinate, attese), frecce sulla
 * figura in marcia, tasto del riscaldamento nella Guida, arresti nel log con il nome dell'app.
 */
public final class V105Check {
    private static int errors;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) errors++;
        System.out.println((ok ? "ok   " : "NO   ") + what + (ok ? "" : ": " + got + " invece di " + want));
    }

    public static void main(String[] a) {
        // preferita richiesta (indici da 0)
        eq("5 preferite, in onda la 2, avanti = la 3", FavCycle.target(5, 1, true), 2);
        eq("5 preferite, in onda la 2, indietro = la 1", FavCycle.target(5, 1, false), 0);
        eq("in onda la 5, avanti = la 1", FavCycle.target(5, 4, true), 0);
        eq("in onda la 1, indietro = la 5", FavCycle.target(5, 0, false), 4);
        eq("in onda una non preferita, avanti = la prima", FavCycle.target(5, -1, true), 0);
        eq("in onda una non preferita, indietro = la prima", FavCycle.target(5, -1, false), 0);
        eq("una sola preferita già in onda = elenco", FavCycle.target(1, 0, true), -1);
        eq("una sola preferita non in onda = lei", FavCycle.target(1, -1, true), 0);
        eq("zero preferite = elenco", FavCycle.target(0, -1, true), -1);
        // riconoscimento FM e DAB
        eq("FM: stessa frequenza", FavCycle.same(false, 91700, 0, false, 91700, 0), true);
        eq("FM: altra frequenza", FavCycle.same(false, 91700, 0, false, 94800, 0), false);
        eq("DAB: stesso sid", FavCycle.same(true, 0, 0x5201, true, 0, 0x5201), true);
        eq("DAB: sid non noto = mai uguale", FavCycle.same(true, 0, 0, true, 0, 0), false);
        eq("FM e DAB mai uguali", FavCycle.same(false, 0, 0, true, 0, 0), false);
        // log: numeri, mai nomi
        eq("testo 2 → 3 di 5", FavCycle.text(5, 1, 2), "2 → 3 di 5");
        eq("testo da una non preferita", FavCycle.text(5, -1, 0), "non preferita → 1 di 5");
        eq("instradamento completo", LeverRoute.route(LeverRoute.A_FAV, FavCycle.text(5, 1, 2)), "launcher → radio (preferite) 2 → 3 di 5");
        // stazione in onda: il testo RDS non è un cambio
        eq("FM: il testo RDS non conta", LeverRoute.radioToken(false, 1, 91700, 0, "RADIO"), LeverRoute.radioToken(false, 1, 91700, 0, "MUSICA"));
        eq("FM: la frequenza conta", LeverRoute.radioToken(false, 1, 91700, 0, "").equals(LeverRoute.radioToken(false, 1, 94800, 0, "")), false);
        eq("DAB: il sid conta", LeverRoute.radioToken(true, 4, 0, 1, "X").equals(LeverRoute.radioToken(true, 4, 0, 2, "X")), false);
        eq("DAB senza sid: conta il nome", LeverRoute.radioToken(true, 4, 0, 0, "X").equals(LeverRoute.radioToken(true, 4, 0, 0, "Y")), false);
        // pressioni ravvicinate
        eq("cambio chiesto dal launcher un attimo prima", LeverRoute.ownChange("s1", 1200, "s1", 1000), true);
        eq("seconda pressione prima del comando della prima", LeverRoute.ownChange("s1", 900, "s1", 1000), true);
        eq("comando vecchio (oltre 4 s)", LeverRoute.ownChange("s1", 6000, "s1", 1000), false);
        eq("altra stazione di partenza", LeverRoute.ownChange("s2", 1200, "s1", 1000), false);
        eq("nessun comando finora", LeverRoute.ownChange("s1", 1200, "", 0), false);
        eq("attesa radio 4 s", LeverRoute.RADIO_ANSWER_MS, 4000L);
        eq("attesa altre sorgenti 1,5 s", LeverRoute.ANSWER_MS, 1500L);
        frecce();
        guida();
        arresti();
        System.out.println(errors == 0 ? "TUTTE OK" : errors + " ERRORI");
        if (errors > 0) System.exit(1);
    }

    private static final boolean P = true, D = false;

    private static void frecce() {
        FrecceRegola r = new FrecceRegola();
        r.event(1, 0);
        eq("frecce: voce spenta = niente", r.value(D, 0), 0);
        eq("frecce: voce spenta = AVM non letta", r.wantsAvm(D), false);
        r.active(true);
        eq("frecce: prima di qualsiasi avviso = niente", r.value(D, 0), 0);
        for (int v : new int[]{1, 2, 3, 0}) {
            r.event(v, 100);
            eq("frecce: in marcia, avviso " + v, r.value(D, 90_000), v);
        }
        eq("frecce: fonte avviso", r.source(), "avviso");
        eq("frecce: con gli avvisi l'AVM non si legge", r.wantsAvm(D), false);
        r.event(2, 200);
        r.lost();
        eq("frecce: collegamento perso con la freccia accesa = spenta", r.value(D, 300), 0);
        r.event(2, 400);
        r.active(false);
        eq("frecce: home non davanti = spenta", r.value(D, 500), 0);
        r.active(true);
        eq("frecce: al ritorno niente valore vecchio", r.value(D, 600), 0);
        // in P: il più recente tra avviso e lettura
        r.event(1, 1000);
        r.read(0, 900);
        eq("P: avviso più recente della lettura", r.value(P, 1100), 1);
        r.read(0, 1200);
        eq("P: lettura più recente dell'avviso", r.value(P, 1300), 0);
        r.read(-1, 1400);
        eq("P: lettura non riuscita = vale l'avviso", r.value(P, 1500), 1);
        FrecceRegola q = new FrecceRegola();
        q.active(true);
        q.read(2, 1000);
        eq("P: solo la lettura di sempre", q.value(P, 1100), 2);
        eq("P → D senza altre fonti: la freccia non resta accesa", q.value(D, 1200), 0);
        eq("P: lettura vecchia non conta", q.value(P, 9000), 0);
        // AVM
        FrecceRegola m = new FrecceRegola();
        m.active(true);
        eq("AVM: in P non si legge", m.wantsAvm(P), false);
        eq("AVM: in marcia senza avvisi si legge", m.wantsAvm(D), true);
        m.avm(1, 1000);
        eq("AVM: freccia a sinistra", m.value(D, 1100), 1);
        eq("AVM: fonte", m.source(), "AVM");
        eq("AVM: valore vecchio = spenta", m.value(D, 5000), 0);
        m.event(0, 1200);
        eq("AVM: arrivato un avviso, comanda lui", m.value(D, 1250), 0);
        FrecceRegola n = new FrecceRegola();
        n.active(true);
        n.avm(-1, 1000);
        eq("né avviso né AVM: niente", n.value(D, 1000), 0);
        eq("né avviso né AVM: fonte", n.source(), "nessuna");
        // log
        n.drawn(D, 0, 0, true);
        eq("log: nessuna freccia", n.mark(), "·");
        n.event(1, 2000);
        for (int i = 0; i < 20; i++) n.drawn(D, 1, 1, true);   // la stessa freccia, tanti giri
        eq("log: una freccia conta una volta", n.report(), "✓ fonte avviso · frecce arrivate in marcia 1 · disegnate 1");
        n.drawn(D, 0, 0, true);
        n.drawn(D, 2, 0, false);
        eq("log: figura nascosta non è un errore", n.mark(), "✓");
        n.drawn(D, 0, 0, true);
        n.drawn(D, 2, 0, true);
        eq("log: arrivata, visibile e non disegnata = ✗", n.mark(), "✗");
    }

    private static void guida() {
        String H = "riscaldamento";
        List<String> saved = Arrays.asList("lka", H, "opd", "acc");
        List<String> without = Arrays.asList("lka", "opd", "acc"), with = Arrays.asList("lka", "opd", "acc", H);
        List<String> moved = Arrays.asList("acc", "lka", "opd");
        eq("Guida: stato non leggibile, acceso resta acceso", GuidaKeys.heatAfter(moved, without, H, true), true);
        eq("Guida: stato non leggibile, spento resta spento", GuidaKeys.heatAfter(moved, without, H, false), false);
        eq("Guida: stessa posizione", GuidaKeys.toSave(moved, saved, without, H).toString(), "[acc, " + H + ", lka, opd]");
        eq("Guida: leggibile e tolta dall'utente = si spegne", GuidaKeys.heatAfter(moved, with, H, true), false);
        eq("Guida: leggibile e tolta = non salvata", GuidaKeys.toSave(moved, saved, with, H).toString(), "[acc, lka, opd]");
        eq("Guida: leggibile e messa = si accende", GuidaKeys.heatAfter(Arrays.asList("lka", H), with, H, false), true);
        eq("Guida: le altre non leggibili restano in fondo come prima",
                GuidaKeys.toSave(Arrays.asList("opd"), Arrays.asList("profili", "opd"), Arrays.asList("opd"), H).toString(), "[opd, profili]");
    }

    private static CrashAge.Result crash(String... blocks) {
        StringBuilder b = new StringBuilder();
        for (String x : blocks) b.append(x);
        return CrashAge.split(b.toString(), l -> 5000L, 1000L, 6000L, true, "1.0.5", "com.mg4.launcher");
    }

    private static void arresti() {
        String saic = "E FATAL EXCEPTION: main\nE Process: com.saicvehicleservice, PID: 1\nE at com.mg4.launcher.Finto\n";
        String meteo = "F libc: Fatal signal 11 (SIGSEGV), code 1 in tid 9 (x), pid 9 (motor.weathers)\n"
                + "F DEBUG: *** *** *** *** *** *** *** ***\nF DEBUG: pid: 9, tid: 9, name: x  >>> com.saicmotor.weathers <<<\n";
        String noi = "E FATAL EXCEPTION: main\nE Process: com.mg4.launcher, PID: 2\n";
        CrashAge.Result r = crash(saic, saic, saic, meteo);
        eq("arresti: solo altre app", r.line.startsWith("· 4 arresti di altre app: com.saicvehicleservice ×3, com.saicmotor.weathers ×1 · launcher 0"), true);
        r = crash(saic, noi);
        eq("arresti: launcher tra questi = ✗", r.line.startsWith("✗ 1 arresto di altre app: com.saicvehicleservice ×1 · launcher 1"), true);
        eq("arresti: nessuno = ✓", crash("").line.startsWith("✓"), true);
        eq("arresti: nome del processo senza «:»", CrashAge.pkg("Process: com.altra.app:remoto, PID: 3"), "com.altra.app");
        eq("arresti: ANR", CrashAge.pkg("ANR in com.altra.app (com.altra.app/.X)"), "com.altra.app");
    }
}
