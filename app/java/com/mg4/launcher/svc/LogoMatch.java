// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.Map;

/**
 * 1.0.2 (punto 1a): abbinamento del nome di una stazione al file del logo, senza Android (per le prove).
 * Solo tre strade, tutte sicure: nome esatto normalizzato (anche con o senza «radio» davanti), alias.txt scritto a mano,
 * inizio del nome («RTL 102.5 Traffic» → rtl1025, almeno 4 caratteri, su un confine di parola, un solo candidato). Nessuna somiglianza
 * automatica (sigle senza vocali, nomi simili): per le sigle RDS tagliate servono gli alias.
 */
public final class LogoMatch {
    private LogoMatch() {}

    /** Nome esatto o alias: la chiave del file, oppure null. */
    public static <T> String exact(Map<String, T> files, Map<String, String> alias, String norm) {
        if (norm == null || norm.isEmpty()) return null;
        if (files.containsKey(norm)) return norm;
        String a = alias == null ? null : alias.get(norm);
        if (a != null && files.containsKey(a)) return a;
        if (norm.startsWith("radio") && files.containsKey(norm.substring(5))) return norm.substring(5);
        if (files.containsKey("radio" + norm)) return "radio" + norm;
        return null;
    }

    /**
     * Inizio del nome, 1.0.2 (aggiunta J, issue SWI68 #81): vale solo se il nome del logo è lungo almeno 4 caratteri,
     * finisce su un confine di parola del nome trasmesso («RTL 102.5 Traffic» → rtl1025) e c'è UN solo candidato; con
     * più candidati, o senza nome trasmesso, nessun logo per inizio parola.
     *
     * @param raw nome della stazione com'è arrivato (per i confini di parola)
     */
    public static <T> String prefix(Map<String, T> files, String norm, String raw) {
        if (norm == null || norm.isEmpty() || raw == null) return null;
        java.util.Set<String> bounds = boundaries(raw);
        String found = null;
        int n = 0;
        for (String k : files.keySet()) {
            if (k.length() < 4 || k.length() >= norm.length() || !norm.startsWith(k) || !bounds.contains(k)) continue;
            found = k;
            n++;
        }
        return n == 1 ? found : null;
    }

    /** Nomi normalizzati che finiscono su un confine di parola: «Radio 90s 90s» → radio, radio90s (il nome intero escluso). */
    public static java.util.Set<String> boundaries(String raw) {
        java.util.Set<String> out = new java.util.HashSet<>();
        String[] words = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT).split("[^a-z0-9]+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length - 1; i++) {
            sb.append(words[i]);
            if (sb.length() > 0) out.add(sb.toString());
        }
        return out;
    }

    /**
     * 1.0.2 (aggiunta J): logo ereditato = la stessa immagine (artId uguale, non 0) arriva con una stazione diversa da
     * quella con cui è arrivata la prima volta.
     */
    public static boolean inherited(String prevKey, int prevArtId, String key, int artId) {
        return artId != 0 && prevArtId == artId && prevKey != null && !prevKey.isEmpty() && !prevKey.equals(key);
    }
}
