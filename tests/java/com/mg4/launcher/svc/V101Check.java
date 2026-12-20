// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import com.mg4.launcher.ui.GuidaKeys;
import com.mg4.launcher.ui.HomeMargins;

import java.util.Arrays;
import java.util.List;

/** 1.0.1: prove senza Android di tasti Guida, margini, conteggio retroAvvio per versione e confronto delle stazioni. */
public final class V101Check {
    private static int errors;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want.equals(got);
        if (!ok) errors++;
        System.out.println((ok ? "ok   " : "NO   ") + what + (ok ? "" : ": " + got + " invece di " + want));
    }

    public static void main(String[] a) {
        // --- tasti del menu Guida (punto 4a)
        List<String> all = Arrays.asList("lka", "opd", "acc", "riscaldamento", "profili", "modalita", "recupero", "pedale");
        List<String> avail = Arrays.asList("lka", "acc", "riscaldamento", "modalita", "recupero");
        eq("di serie: tutte le voci che l'auto ha, ordine di sempre", GuidaKeys.shown(all, avail), Arrays.asList("lka", "acc", "riscaldamento", "modalita", "recupero"));
        List<String> saved = Arrays.asList("acc", "lka");
        eq("ordine scelto dall'utente", GuidaKeys.shown(saved, avail), Arrays.asList("acc", "lka"));
        eq("impostazioni: prima le scelte, poi le altre", GuidaKeys.order(saved, avail), Arrays.asList("acc", "lka", "riscaldamento", "modalita", "recupero"));
        eq("riscaldamento acceso solo col suo pulsante", GuidaKeys.on(Arrays.asList("riscaldamento", "lka"), avail, "riscaldamento", false).contains("riscaldamento"), false);
        eq("voce che l'auto non riporta adesso resta salvata", GuidaKeys.toSave(Arrays.asList("lka"), Arrays.asList("profili", "lka"), avail), Arrays.asList("lka", "profili"));
        eq("voce che l'auto non ha non si mostra", GuidaKeys.shown(Arrays.asList("opd", "lka"), avail), Arrays.asList("lka"));

        // --- margini (punto 1d): 8 · 10 · 8 ridotti, 20 · 16 · 14 normali
        eq("bordo normale", HomeMargins.edge(false), 20);
        eq("bordo ridotto", HomeMargins.edge(true), 8);
        eq("tra i riquadri ridotto", HomeMargins.between(true), 10);
        eq("sopra la barra ridotto", HomeMargins.aboveBar(true), 8);
        eq("pannello destro normale 1920", HomeMargins.rightWidth(1920, false), 1144);
        eq("pannello destro ridotto più largo", HomeMargins.rightWidth(1920, true), 1174);
        eq("riquadri più alti con i margini ridotti", HomeMargins.topHeight(720, 100, true) > HomeMargins.topHeight(720, 100, false), true);
        eq("nessun riquadro tagliato (barra grande)", HomeMargins.topHeight(720, 150, true) > 0 && HomeMargins.rightWidth(1920, true) > 0, true);

        // --- retroAvvio per versione (punto 7a)
        long now = 10L * 24 * 3600 * 1000;
        RetroAvvioCount.Clock clk = at -> "t" + at / 1000;
        String old = (now - 2 * 86400_000L) + "|com.saicmotor.evs\n" + (now - 86400_000L) + "|com.saicmotor.evs|1.0.0";
        Object[] r = RetroAvvioCount.check(old, now, "1.0.1", clk);
        eq("eventi delle versioni vecchie: niente ✗", r[0], true);
        eq("eventi di prima contati a parte", r[3], 2);
        eq("testo con «prima di 1.0.1»", String.valueOf(r[1]).contains("prima di 1.0.1"), true);
        r = RetroAvvioCount.check(old + "\n" + RetroAvvioCount.line(now - 1000, "com.saicmotor.evs", "1.0.1"), now, "1.0.1", clk);
        eq("evento con la versione in uso: ✗", r[0], false);
        eq("uno con la versione in uso", r[2], 1);
        r = RetroAvvioCount.check((now - 8 * 86400_000L) + "|x|1.0.1", now, "1.0.1", clk);
        eq("più vecchio di una settimana: non conta", r[0], true);

        // --- stazioni (punto 7b)
        String fm1 = StationCompare.token(1, 87600, 0, "87.60 FM"), fm2 = StationCompare.token(1, 87600, 0, "Easy Rock");
        eq("stessa frequenza, arriva il nome RDS: stessa stazione", StationCompare.same(fm1, fm2), true);
        eq("frequenza diversa: cambio vero", StationCompare.same(fm1, StationCompare.token(1, 101500, 0, "Easy Rock")), false);
        String d1 = StationCompare.token(4, 0, 0, "Radio 1"), d2 = StationCompare.token(4, 0, 0x5a01, "Radio 1");
        eq("DAB: arriva l'identificativo, stesso nome: stessa stazione", StationCompare.same(d1, d2), true);
        eq("DAB: stesso servizio, nome aggiornato", StationCompare.same(d2, StationCompare.token(4, 0, 0x5a01, "Radio 1 HD")), true);
        eq("DAB: servizio diverso: cambio vero", StationCompare.same(d2, StationCompare.token(4, 0, 0x5a02, "Radio 2")), false);
        eq("DAB: identificativo vuoto e nome vuoto: non è un cambio", StationCompare.same(StationCompare.token(4, 0, 0, ""), d2), true);
        eq("banda diversa: cambio vero", StationCompare.same(fm2, StationCompare.token(4, 0, 0x5a01, "Easy Rock")), false);

        System.out.println(errors == 0 ? "TUTTE OK" : errors + " ERRORI");
        if (errors > 0) System.exit(1);
    }
}
