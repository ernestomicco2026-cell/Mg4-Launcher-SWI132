// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.0.1 (punto 7a, log del 19/12): conteggio di controllo.retroAvvio per versione, senza Android (provabile a parte).
 * Ogni evento «launcher davanti sopra una telecamera in retromarcia» si salva come «ora|telecamera|versione» (prima
 * della 1.0.1 senza versione). Contano per il ✗ solo gli eventi dell'ultima settimana della versione in uso; quelli di
 * versioni precedenti si scrivono a parte come «prima di &lt;versione&gt;», senza ✗.
 */
public final class RetroAvvioCount {
    public static final long WEEK_MS = 7L * 24 * 3600 * 1000;

    private RetroAvvioCount() {}

    public static String line(long at, String cam, String version) {
        return at + "|" + cam.replace("|", "/").replace("\n", " ") + "|" + version;
    }

    /** Formatta l'ora (dd/MM HH:mm). */
    public interface Clock {
        String format(long at);
    }

    /**
     * @return {ok (Boolean), testo, eventi della versione in uso (Integer), eventi di prima (Integer)}
     */
    public static Object[] check(String saved, long now, String version, Clock clock) {
        List<String> mine = new ArrayList<>(), before = new ArrayList<>();
        for (String l : saved == null ? new String[0] : saved.split("\n")) {
            String[] p = l.split("\\|", -1);
            if (p.length < 2) continue;
            long at;
            try {
                at = Long.parseLong(p[0]);
            } catch (NumberFormatException e) {
                continue;
            }
            if (now - at > WEEK_MS || at > now + 60_000) continue;
            String txt = clock.format(at) + " " + p[1];
            if (p.length >= 3 && version.equals(p[2])) mine.add(txt);
            else before.add(txt);
        }
        String prima = before.isEmpty() ? "" : " · prima di " + version + ": " + before.size() + " (" + String.join(", ", before) + ")";
        if (mine.isEmpty())
            return new Object[]{true, "con la " + version + " il launcher non è mai venuto davanti sopra una telecamera" + prima, 0, before.size()};
        return new Object[]{false, mine.size() + " volte sopra una telecamera in retromarcia con la " + version + ": "
                + String.join(", ", mine) + prima, mine.size(), before.size()};
    }
}
