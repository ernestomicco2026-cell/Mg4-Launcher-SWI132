// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 1.0.1 (punto 4a, issue SWI68 #76): scelta dei tasti del menu Guida, senza Android (provabile a parte). In Impostazioni
 * → Guida l'utente sceglie quali voci vedere e in che ordine (la scelta c'è dalla 1.3.0 SWI68 / 0.5.0 SWI132: qui la
 * regola è raccolta in un posto solo, con le prove). Di serie tutte le voci, nell'ordine di sempre.
 */
public final class GuidaKeys {
    private GuidaKeys() {}

    /** Ordine da mostrare nelle impostazioni: prima le voci salvate (che l'auto ha), poi le altre che l'auto ha. */
    public static List<String> order(List<String> saved, Collection<String> avail) {
        List<String> out = new ArrayList<>();
        for (String id : saved) if (avail.contains(id) && !out.contains(id)) out.add(id);
        for (String id : avail) if (!out.contains(id)) out.add(id);
        return out;
    }

    /** Voci accese: quelle salvate che l'auto ha (il riscaldamento solo se il suo pulsante è acceso). */
    public static Set<String> on(List<String> saved, Collection<String> avail, String heatId, boolean heatOn) {
        Set<String> out = new LinkedHashSet<>();
        for (String id : saved) if (avail.contains(id) && (!id.equals(heatId) || heatOn)) out.add(id);
        return out;
    }

    /**
     * Voci da salvare dopo la scelta: quelle accese nell'ordine scelto, più quelle che l'auto adesso non riporta (es.
     * profili non ancora creati), che restano come erano.
     */
    public static List<String> toSave(List<String> chosen, List<String> saved, Collection<String> avail) {
        List<String> keep = new ArrayList<>(chosen);
        for (String id : saved) if (!avail.contains(id) && !keep.contains(id)) keep.add(id);
        return keep;
    }

    /**
     * 1.0.5 (issue SWI68 #92): come {@link #toSave}, ma la voce del riscaldamento, se adesso il suo stato non si legge,
     * resta anche al suo posto.
     */
    public static List<String> toSave(List<String> chosen, List<String> saved, Collection<String> avail, String heatId) {
        List<String> keep = new ArrayList<>(chosen);
        int at = saved.indexOf(heatId);
        if (at >= 0 && !avail.contains(heatId) && !keep.contains(heatId)) keep.add(Math.min(at, keep.size()), heatId);
        return toSave(keep, saved, avail);
    }

    /**
     * 1.0.5: pulsante del riscaldamento dopo un cambio nella lista. Si aggiorna solo se la voce era nella lista mostrata;
     * con lo stato non leggibile resta la scelta di prima (fino alla 1.0.4 si spegneva da solo).
     */
    public static boolean heatAfter(List<String> chosen, Collection<String> avail, String heatId, boolean before) {
        return avail.contains(heatId) ? chosen.contains(heatId) : before;
    }

    /** Tasti che il menu mostra davvero: voci salvate, nell'ordine salvato, che l'auto ha. */
    public static List<String> shown(List<String> saved, Collection<String> avail) {
        List<String> out = new ArrayList<>();
        for (String id : saved) if (avail.contains(id) && !out.contains(id)) out.add(id);
        return out;
    }
}
