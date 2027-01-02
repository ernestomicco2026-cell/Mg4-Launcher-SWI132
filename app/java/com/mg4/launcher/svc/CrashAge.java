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

    private static final java.util.regex.Pattern[] WHO = {
            java.util.regex.Pattern.compile("Process: ([A-Za-z0-9_.]+)"),          // arresto Java
            java.util.regex.Pattern.compile(">>> ([^ ]+) <<<"),                    // arresto nativo (tombstone)
            java.util.regex.Pattern.compile("ANR in ([A-Za-z0-9_.]+)"),
            java.util.regex.Pattern.compile("pid \\d+ \\(([^)]+)\\)")};             // «Fatal signal … pid 123 (nome)»

    /** 1.0.5: pacchetto (senza il nome del processo dopo «:») dell'arresto, "non riconosciuta" se le righe non lo dicono. */
    static String pkg(String block) {
        for (java.util.regex.Pattern p : WHO) {
            java.util.regex.Matcher m = p.matcher(block);
            if (!m.find()) continue;
            String s = m.group(1);
            int i = s.indexOf(':');
            if (i > 0) s = s.substring(0, i);
            return s.substring(s.lastIndexOf('/') + 1);
        }
        return "non riconosciuta";
    }

    /** Ora delle righe: interfaccia per non dipendere da CrashLog nelle prove. */
    public interface Clock {
        /** Istante della riga; -1 se l'orologio non era impostato (data 01-01), 0 se la riga non ha ora. */
        long at(String line);
    }

    public static final class Result {
        public String text = "";
        public int recent, old, unknown, ours;
        /** 1.0.5: arresti della versione attuale per pacchetto (con quelli senza ora), dal più frequente. */
        public java.util.Map<String, Integer> byPkg = new java.util.LinkedHashMap<>();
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
        boolean signal = false;   // «Fatal signal» e il tombstone che lo segue sono lo stesso arresto
        for (String l : lines) {
            if (l.isEmpty() && cur == null) continue;
            boolean tomb = l.contains("*** *** *** *** *** ***");
            if (starts(l) && !(tomb && signal)) {
                signal = l.contains("Fatal signal");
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
            String who = pkg(b);
            boolean ours = who.equals(ownPkg);
            if (!reliable || t <= 0 || t >= updatedAt) r.byPkg.put(who, (r.byPkg.containsKey(who) ? r.byPkg.get(who) : 0) + 1);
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
        // 1.0.5: di chi sono. ✗ solo se tra quelli della versione attuale c'è il launcher
        int others = r.recent + r.unknown - r.ours;
        List<java.util.Map.Entry<String, Integer>> l = new ArrayList<>(r.byPkg.entrySet());
        java.util.Collections.sort(l, (x, y) -> y.getValue() - x.getValue());
        StringBuilder who = new StringBuilder();
        for (java.util.Map.Entry<String, Integer> e : l)
            if (!e.getKey().equals(ownPkg)) who.append(who.length() == 0 ? "" : ", ").append(e.getKey()).append(" ×").append(e.getValue());
        r.line = (r.ours > 0 ? "✗ " : others > 0 ? "· " : "✓ ")
                + (others == 0 ? "nessun arresto di altre app" : others + (others == 1 ? " arresto" : " arresti") + " di altre app: " + who)
                + " · launcher " + r.ours + " · versione " + version + " · " + r.old + " prima dell'aggiornamento (in fondo)"
                + (r.unknown > 0 ? " · " + r.unknown + " senza ora (orologio non impostato)" : "")
                + (reliable ? "" : " · ora non affidabile: non divisi");
        return r;
    }
}
