// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.0.3 (aggiunta, punto 4, come la SWI68 2.0.3): «Crash recenti» nei log. Ogni arresto si confronta con l'ora
 * dell'ultimo aggiornamento del launcher (PackageInfo.lastUpdateTime): quelli di prima vanno in fondo, raggruppati con un
 * conteggio e il titolo «prima dell'aggiornamento a <versione>». Se l'ora non è affidabile (orologio non sincronizzato
 * all'accensione) lo si scrive e non si divide niente. Senza Android (per le prove): le ore delle righe le dà chi chiama.
 */
public final class CrashAge {
    private CrashAge() {}

    /** Riga che apre un arresto nel buffer crash di logcat. */
    public static boolean starts(String line) {
        return line.contains("FATAL EXCEPTION") || line.contains("Fatal signal") || line.contains("*** *** *** *** *** ***")
                || line.contains("ANR in ");
    }

    /** Ora delle righe: interfaccia per non dipendere da CrashLog nelle prove. */
    public interface Clock {
        /** Istante della riga; -1 se l'orologio non era impostato (data 01-01), 0 se la riga non ha ora. */
        long at(String line);
    }

    public static final class Result {
        public String text = "";
        public int recent, old, unknown, ours;
        public String line = "";
    }

    /**
     * @param text testo del buffer crash (righe con «MM-dd HH:mm:ss.SSS» davanti)
     * @param updatedAt PackageInfo.lastUpdateTime del launcher (ms)
     * @param nowMs ora attuale
     * @param clockOk l'orologio è già sincronizzato (vedi CheckGate.clockOk)
     */
    public static Result split(String text, Clock clock, long updatedAt, long nowMs, boolean clockOk, String version, String ownPkg) {
        Result r = new Result();
        if (text == null || text.trim().isEmpty() || text.trim().equals("nessuno")) {
            r.text = "nessuno\n";
            r.line = "✓ nessun arresto";
            return r;
        }
        String[] lines = text.split("\n", -1);
        List<StringBuilder> blocks = new ArrayList<>();
        List<Long> times = new ArrayList<>();
        StringBuilder head = new StringBuilder();
        StringBuilder cur = null;
        for (String l : lines) {
            if (l.isEmpty() && cur == null) continue;
            if (starts(l)) {
                cur = new StringBuilder();
                blocks.add(cur);
                times.add(clock.at(l));
            }
            (cur == null ? head : cur).append(l).append('\n');
        }
        boolean reliable = clockOk && updatedAt > 0 && updatedAt <= nowMs + 60_000L;
        StringBuilder recentTxt = new StringBuilder(head), oldTxt = new StringBuilder();
        long oldFirst = Long.MAX_VALUE, oldLast = 0;
        for (int i = 0; i < blocks.size(); i++) {
            String b = blocks.get(i).toString();
            long t = times.get(i);
            boolean ours = ownPkg != null && b.contains(ownPkg);
            if (!reliable || t <= 0) {
                if (t <= 0) r.unknown++;
                else r.recent++;
                if (ours) r.ours++;
                recentTxt.append(b);
            } else if (t < updatedAt) {
                r.old++;
                oldFirst = Math.min(oldFirst, t);
                oldLast = Math.max(oldLast, t);
                oldTxt.append(b);
            } else {
                r.recent++;
                if (ours) r.ours++;
                recentTxt.append(b);
            }
        }
        StringBuilder out = new StringBuilder();
        if (!reliable)
            out.append("(ora non affidabile: orologio non ancora sincronizzato o data dell'aggiornamento non valida; arresti non divisi)\n");
        out.append(recentTxt);
        if (r.old > 0) {
            out.append("----- prima dell'aggiornamento a ").append(version).append(": ").append(r.old).append(r.old == 1 ? " arresto" : " arresti")
                    .append(" -----\n").append(oldTxt);
        }
        r.text = out.toString();
        r.line = (r.ours > 0 ? "✗ " : "✓ ") + r.recent + " arresti dopo l'aggiornamento a " + version
                + (r.ours > 0 ? " (" + r.ours + " del launcher)" : "") + " · " + r.old + " prima (raggruppati in fondo)"
                + (r.unknown > 0 ? " · " + r.unknown + " senza ora (orologio non impostato)" : "")
                + (reliable ? "" : " · ora non affidabile: non divisi");
        return r;
    }
}
