// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.4: prove senza Android della versione correttiva: tabella della levetta e del volume, punti del grafico a bassa
 * velocità, titoli turchi della USB, temperature delle gomme in marcia.
 */
public final class V104Check {
    private static int errors;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) errors++;
        System.out.println((ok ? "ok   " : "NO   ") + what + (ok ? "" : ": " + got + " invece di " + want));
    }

    private static void yes(String what, boolean b) {
        eq(what, b, true);
    }

    public static void main(String[] a) {
        int N = Integer.MIN_VALUE;
        // ---- punto 1: tabella della levetta (uguale nei 4 launcher) ----
        eq("levetta: 300 = avanti", LeverRoute.key(true, 300, N, N), LeverRoute.NEXT);
        eq("levetta: 299 = indietro", LeverRoute.key(true, 299, N, N), LeverRoute.PREV);
        eq("levetta: 301 = pressione", LeverRoute.key(true, 301, N, N), LeverRoute.PRESS);
        eq("volume: 297 (volume +) = nessuna azione", LeverRoute.key(true, 297, N, N), LeverRoute.NONE);
        eq("volume: 298 (volume −) = nessuna azione", LeverRoute.key(true, 298, N, N), LeverRoute.NONE);
        eq("volume: 297 imparato come avanti = comunque nessuna azione", LeverRoute.key(true, 297, 297, 298), LeverRoute.NONE);
        eq("volume: 298 imparato come indietro = comunque nessuna azione", LeverRoute.key(true, 298, 297, 298), LeverRoute.NONE);
        yes("volume: 297 riconosciuto come volume", LeverRoute.volume(297));
        yes("volume: 298 riconosciuto come volume", LeverRoute.volume(298));
        eq("volume: 300 non è volume", LeverRoute.volume(300), false);
        // con qualunque sorgente il volume non arriva mai a un'azione (nessun comando, premuto o tenuto premuto)
        int[] kinds = {LeverRoute.S_RADIO, LeverRoute.S_SESSION};
        String[] kn = {"radio", "USB/Bluetooth"};
        for (int k = 0; k < kinds.length; k++)
            for (boolean link : new boolean[]{false, true})
                for (int raw : new int[]{297, 298})
                    eq("volume " + raw + " con " + kn[k] + (link ? " e MG4 Radio" : "") + ": nessun comando",
                            LeverRoute.action(LeverRoute.key(true, raw, N, N), kinds[k], link, 5), LeverRoute.A_NOTHING);
        // 300, 299, 301: un comando ciascuno, sulla sorgente giusta
        eq("300 con la radio e preferite = preferite", LeverRoute.action(LeverRoute.key(true, 300, N, N), LeverRoute.S_RADIO, false, 4), LeverRoute.A_FAV);
        eq("299 con MG4 Radio = comando a lei", LeverRoute.action(LeverRoute.key(true, 299, N, N), LeverRoute.S_RADIO, true, 4), LeverRoute.A_LINK);
        eq("300 con la USB = salto della sessione", LeverRoute.action(LeverRoute.key(true, 300, N, N), LeverRoute.S_SESSION, false, 0), LeverRoute.A_SESSION_SKIP);
        eq("301 con la USB = play/pausa della sessione", LeverRoute.action(LeverRoute.key(true, 301, N, N), LeverRoute.S_SESSION, false, 0), LeverRoute.A_SESSION_PLAY);
        eq("300 arrivato due volte entro 400 ms = un solo comando", LeverRoute.duplicate(LeverRoute.NEXT, 1000, LeverRoute.NEXT, 1200), true);
        yes("300 e l'auto ha già cambiato brano = il launcher non fa niente", LeverRoute.carDid(LeverRoute.NEXT, "usb:a", true, "usb:b", true));
        eq("codici in uso", LeverRoute.codes(), "avanti 300, indietro 299, pressione 301 (volume 297/298 ignorati)");

        // ---- punto 2: grafico dei consumi a bassa velocità ----
        for (float v : new float[]{2f, 5f, 10f, 17f, 50f}) {
            ConsumptionLog l = new ConsumptionLog();
            for (int i = 0; i < 40; i++) l.sample(8f, v, 1.0);
            int empty = 0;
            for (int i = 0; i < l.count(); i++) if (Float.isNaN(l.value(i))) empty++;
            eq("grafico: " + (int) v + " km/h costanti, punti vuoti", empty, 0);
            eq("grafico: " + (int) v + " km/h, punti vuoti in marcia nel log", l.emptyMoving(), 0);
        }
        ConsumptionLog st = new ConsumptionLog();
        for (int i = 0; i < 10; i++) st.sample(1.5f, 0f, 1.0);
        int stEmpty = 0;
        for (int i = 0; i < st.count(); i++) if (Float.isNaN(st.value(i))) stEmpty++;
        eq("grafico: da fermo punti vuoti", stEmpty, st.count());
        eq("grafico: da fermo non conta come vuoto in marcia", st.emptyMoving(), 0);
        ConsumptionLog go = new ConsumptionLog();
        go.sample(30f, 0f, 1.0);
        go.sample(30f, 2f, 1.0);   // partenza nello stesso punto
        go.sample(-20f, 1f, 1.0);
        go.sample(5f, 0f, 1.0);    // fermata nello stesso punto
        boolean inScale = true;
        for (int i = 0; i < go.count(); i++) {
            float v = go.value(i);
            if (!Float.isNaN(v)) {
                float c = ConsumptionLog.clamp(v);
                if (c < ConsumptionLog.SCALE_MIN || c > ConsumptionLog.SCALE_MAX) inScale = false;
            }
        }
        yes("grafico: partenza e fermata nello stesso punto, disegno dentro la scala", inScale);
        eq("grafico: sopra 3 km/h con dati letti nessun punto vuoto (✗)", go.emptyAlarm(), 0);
        // media dall'accensione: soglia separata, come prima (0,01 km)
        eq("media: soglia separata 0,01 km", ConsumptionLog.MIN_KM_AVG, 0.01f);
        ConsumptionLog avg = new ConsumptionLog();
        for (int i = 0; i < 10; i++) avg.sample(5f, 2f, 1.0);   // 10 s a 2 km/h = 0,0056 km: meno di 0,01
        yes("media: sotto 0,01 km resta «—» come prima", Float.isNaN(avg.average()));
        ConsumptionLog avg2 = new ConsumptionLog();
        for (int i = 0; i < 60; i++) avg2.sample(12f, 60f, 1.0);
        eq("media: 12 kW a 60 km/h = 20 kWh/100 km", Math.round(avg2.average() * 10) / 10f, 20.0f);

        // ---- punto 3: titoli turchi della USB ----
        eq("turco: «Çakýl Taþlarý»", TurkishFix.show("Çakýl Taþlarý", "tr", true), "Çakıl Taşları");
        eq("turco: tutte e sei le lettere", TurkishFix.fix("ýþðÝÞÐ"), "ışğİŞĞ");
        eq("turco: titolo già giusto resta uguale", TurkishFix.show("Çakıl Taşları", "tr", true), "Çakıl Taşları");
        eq("italiano: non cambia niente", TurkishFix.show("Çakýl Taþlarý", "it", true), "Çakýl Taþlarý");
        eq("ceco: non cambia niente", TurkishFix.show("Dobrý den", "cs", true), "Dobrý den");
        eq("islandese: non cambia niente", TurkishFix.show("Þórður", "is", true), "Þórður");
        eq("turco ma sorgente non USB: non cambia", TurkishFix.show("Çakýl", "tr", false), "Çakýl");
        eq("testo vuoto", TurkishFix.show("", "tr", true), "");
        eq("testo nullo", TurkishFix.show(null, "tr", true), null);
        String same = "Nessuna lettera";
        yes("testo senza lettere da cambiare: stesso oggetto", TurkishFix.fix(same) == same);

        // ---- punto 5: temperature delle gomme in marcia ----
        TyreTempPoll p = new TyreTempPoll();
        TyreTempHold h = new TyreTempHold();
        float[] out = new float[4];
        long t = 0;
        int reads = 0, visible = 0, rounds = 0;
        float last = Float.NaN;
        boolean updated = true;
        for (t = 0; t <= 30 * 60_000L; t += 1000) {   // 30 minuti di marcia, un giro al secondo
            rounds++;
            float[] got = null;
            if (p.skip(t, true, true, true, false, false) == null) {
                reads++;
                float[] r = {20 + t / 60_000f, 21, 22, 23};
                if (p.done(t, false, true, 20)) got = r;
            }
            String s = h.update(got, t, out);
            if (!TyreTempHold.NONE.equals(s)) visible++;
            if (got != null) {
                if (!Float.isNaN(last) && out[0] == last) updated = false;
                last = out[0];
            }
        }
        eq("gomme: 30 minuti in marcia, valori sempre visibili", visible, rounds);
        yes("gomme: valori aggiornati a ogni lettura", updated);
        eq("gomme: in marcia una lettura ogni 10 s", reads, 181);
        eq("gomme: nessun ✗ con letture riuscite", p.alarm(), false);
        // letture non valide in marcia: ultimo valore fino a 10 minuti, poi niente
        TyreTempHold h2 = new TyreTempHold();
        h2.update(new float[]{30, 30, 30, 30}, 0, out);
        eq("gomme: non valide per 9 minuti = ultimo valido", h2.update(new float[]{Float.NaN, Float.NaN, Float.NaN, Float.NaN}, 9 * 60_000L, out), TyreTempHold.LAST);
        eq("gomme: dopo 10 minuti = niente", h2.update(null, 10 * 60_000L + 1000, out), TyreTempHold.NONE);
        // R, telecamera, interruttore spento
        TyreTempPoll p2 = new TyreTempPoll();
        eq("gomme: in R nessuna lettura", p2.skip(60_000, true, true, true, true, false), "R");
        eq("gomme: telecamera davanti (home non davanti) nessuna lettura", p2.skip(60_000, true, true, false, false, false), "home non davanti");
        int zero = 0;
        for (long x = 0; x < 600_000; x += 1000) if (p2.skip(x, false, true, true, false, true) == null) zero++;
        eq("gomme: interruttore spento, zero letture", zero, 0);
        eq("gomme: in P ogni 5 s", p2.skip(0, true, true, true, false, true), null);
        p2.done(0, true, true, 10);
        eq("gomme: in P dopo 4 s si aspetta", p2.skip(4000, true, true, true, false, true), "attesa");
        eq("gomme: in P dopo 5 s si legge", p2.skip(5000, true, true, true, false, true), null);
        // 5 giri falliti di fila: pausa di 1 minuto
        TyreTempPoll p3 = new TyreTempPoll();
        long x = 0;
        for (int i = 0; i < 5; i++) {
            x += 10_000;
            p3.skip(x, true, true, true, false, false);
            p3.done(x, false, false, 10);
        }
        eq("gomme: dopo 5 giri falliti pausa", p3.skip(x + 30_000, true, true, true, false, false), "pausa dopo 5 letture fallite");
        eq("gomme: dopo 1 minuto si riprova", p3.skip(x + 60_000, true, true, true, false, false), null);
        TyreTempPoll p4 = new TyreTempPoll();
        eq("gomme: lettura lenta = giro saltato", p4.done(0, false, true, 2000), false);
        for (int i = 1; i <= 10; i++) p4.done(i * 10_000L, false, false, 10);
        yes("gomme: nessuna riuscita su 10 giri in marcia = ✗", p4.alarm());
        eq("gomme.temp: testo in marcia", TyreTempPoll.stateText(false, TyreTempHold.SHOWN, 0), "in marcia: lettura nuova");
        eq("gomme.temp: ultimo valido", TyreTempPoll.stateText(false, TyreTempHold.LAST, 42_000), "in marcia: ultimo valido da 42 s");
        eq("gomme.temp: non disponibili", TyreTempPoll.stateText(false, TyreTempHold.NONE, 0), "non disponibili");

        // ---- punto 6: fari sulla figura ----
        eq("fari: posizione 3 (=1), anabbaglianti 0, leva 0 = fari disegnati", com.mg4.launcher.ui.LuciFigura.beam(true, 0, 1, 0, 0), 2);
        eq("fari: posizione 0 = niente", com.mg4.launcher.ui.LuciFigura.beam(true, 0, 0, 0, 0), 0);
        eq("fari: abbaglianti 1 = livello 3", com.mg4.launcher.ui.LuciFigura.beam(true, 0, 1, 1, 0), 3);
        eq("fari: valori non letti = niente", com.mg4.launcher.ui.LuciFigura.beam(true, -1, -1, -1, -1), 0);
        for (int[] v : new int[][]{{0, 1, 0, 0}, {1, 1, 1, 1}, {0, 0, 0, 0}, {-1, -1, -1, -1}})
            eq("fari: voce spenta = niente " + java.util.Arrays.toString(v), com.mg4.launcher.ui.LuciFigura.beam(false, v[0], v[1], v[2], v[3]), com.mg4.launcher.ui.LuciFigura.HIDDEN);
        for (int lb = -1; lb <= 1; lb++) for (int pl = -1; pl <= 1; pl++) for (int hl = -1; hl <= 1; hl++)
            if (com.mg4.launcher.ui.LuciFigura.beam(true, lb, pl, 0, hl) == 1) eq("fari: livello 1 mai usato", 1, 0);

        // ---- punto 7: copertine USB (regole) ----
        eq("copertina: indirizzo content:// = locale", UsbCover.uriKind("content://media/external/audio/albumart/4"), "locale");
        eq("copertina: file:// = locale", UsbCover.uriKind("file:///storage/usb0/x.jpg"), "locale");
        eq("copertina: android.resource:// = locale", UsbCover.uriKind("android.resource://com.saicmotor.media/2131"), "locale");
        eq("copertina: internet ignorato", UsbCover.readable("https://example.org/a.jpg"), false);
        eq("copertina: vuoto", UsbCover.uriKind(""), "vuoto");
        eq("copertina: nullo", UsbCover.uriKind(null), "vuoto");
        eq("copertina: immagine rotta (0×0) non usabile", UsbCover.usable(0, 0), false);
        eq("copertina: immagine enorme non usabile", UsbCover.usable(20000, 20000), false);
        yes("copertina: 500×500 usabile", UsbCover.usable(500, 500));
        eq("copertina: 3000×1500 ridotta", java.util.Arrays.toString(UsbCover.scaled(3000, 1500)), "[512, 256]");
        eq("copertina: 300×300 resta", java.util.Arrays.toString(UsbCover.scaled(300, 300)), "[300, 300]");
        String k1 = UsbCover.trackKey(2, 5, "a", "b", 1000), k2 = UsbCover.trackKey(2, 6, "a", "b", 1000);
        yes("copertina: cambio di brano = chiave diversa (copertina vecchia tolta)", !k1.equals(k2));

        System.out.println(errors == 0 ? "TUTTE OK" : errors + " ERRORI");
        if (errors > 0) System.exit(1);
    }
}
