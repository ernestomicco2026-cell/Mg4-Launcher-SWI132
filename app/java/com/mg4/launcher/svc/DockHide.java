// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

/**
 * SWI68 1.3.4 (issue #57, decisione di Ernesto): opzione «Nascondi sempre il dock di sistema», SPENTA di serie.
 * <p>
 * Accesa: Settings.Global "policy_control" = "immersive.navigation=*", così Android tiene nascosta la barra di
 * navigazione (il dock SAIC a sinistra) su tutte le app; Indietro e Home restano con i gesti del launcher. Il launcher
 * ha la firma platform (WRITE_SECURE_SETTINGS). È l'unico punto del launcher che tocca policy_control.
 * <p>
 * Mai lasciare il sistema cambiato: al momento dell'accensione si salva il valore che c'era (anche "assente") e lo si
 * rimette quando l'opzione si spegne, prima della disinstallazione (pulsante Disinstalla), prima di un aggiornamento
 * installato dal launcher e a ogni avvio se l'opzione risulta spenta. Ogni errore: riga dock.sistema e nient'altro
 * (il launcher fa quello che faceva prima).
 * <p>
 * 1.4.1 (punto 4, SWI133 #3): il dock va tolto nelle altre app ma deve restare nel launcher originale SAIC
 * (com.saicmotor.hmi.launcher, letto dal firmware R69). Il launcher scrive solo le SUE parti nella voce
 * «immersive.navigation» («*» e l'eccezione «-com.saicmotor.hmi.launcher») e conserva tutto il resto scritto da altre app
 * (MG4 Control, MG4 Camera Mod…); spegnendo l'opzione toglie solo le parti che aveva aggiunto lui. Dopo ogni scrittura
 * il valore si rilegge e va nel log dock.sistema.
 * <p>
 * SWI132 (0.6.2): il launcher originale qui è com.saicmotor.launcher (MgApps.HOME_PKG, A9_Launcher del firmware R43,
 * lo stesso che i log chiamano «home MG»): l'eccezione scritta è «-com.saicmotor.launcher».
 * <p>
 * 1.0.1 (punto 3b, issue MG4-Energy #3): la barra laterale SAIC si nasconde solo nelle app esterne. Nelle app SAIC
 * originali (tutti i pacchetti com.saicmotor.* installati, per esempio le impostazioni dell'auto) resta: ognuna ha la
 * sua eccezione «-pacchetto». Si tolgono solo le eccezioni aggiunte dal launcher.
 */
public final class DockHide {
    public static final String KEY = "policy_control";
    /** Valore scritto dalla 1.3.4 alla 1.4.0 (tutto il valore, senza eccezioni). */
    public static final String VALUE = "immersive.navigation=*";
    static final String NAV = "immersive.navigation";
    /** 1.4.1: eccezione per il launcher originale SAIC. */
    public static final String OUR_EXC = "-" + BootWatcher.MG_HOME;
    private static final String FILE = "mg4_dock";
    private static final String APPLIED = "applicato", PREV = "prima", PREV_NULL = "prima_assente";
    /** 1.4.1: parti aggiunte dal launcher («*» e l'eccezione); assenti = scritto da una versione vecchia (tutto il valore). */
    private static final String ADDED_STAR = "aggiunto_tutte", ADDED_EXC = "aggiunta_eccezione";
    /** 1.0.1: eccezioni delle app SAIC aggiunte dal launcher. */
    private static final String ADDED_SAIC = "aggiunte_app_saic";
    /** 1.0.1: ultima decisione (per verifica.energia e il Controllo funzioni). */
    private static volatile String last = "non ancora decisa";

    /** 1.0.1: testo breve dell'ultima decisione sulla barra laterale SAIC. */
    public static String lastDecision() {
        return last;
    }

    /** 1.0.1: eccezioni per le app SAIC originali installate (launcher originale compreso), in ordine. */
    public static java.util.List<String> saicExceptions(Context c) {
        java.util.TreeSet<String> out = new java.util.TreeSet<>();
        out.add(OUR_EXC);
        try {
            for (android.content.pm.ApplicationInfo ai : c.getPackageManager().getInstalledApplications(0))
                if (ai.packageName != null && ai.packageName.startsWith("com.saicmotor")) out.add("-" + ai.packageName);
        } catch (Throwable ignored) {
        }
        return new java.util.ArrayList<>(out);
    }

    /** 1.0.1: il valore ha «*» e tutte le eccezioni indicate. */
    public static boolean ourPartsIn(String v, java.util.List<String> exc) {
        java.util.List<String> n = navItems(v);
        return n.contains("*") && n.containsAll(exc);
    }

    /** 1.0.1: aggiunge «*» e le eccezioni mancanti: {valore nuovo, «*» aggiunto, eccezioni aggiunte (Set)}. */
    static Object[] merge(String v, java.util.List<String> exc) {
        java.util.List<String> n = navItems(v);
        boolean star = !n.contains("*");
        if (star) n.add(0, "*");
        java.util.Set<String> added = new java.util.TreeSet<>();
        for (String e : exc) if (!n.contains(e)) {
            n.add(e);
            added.add(e);
        }
        return new Object[]{withNav(v, n), star, added};
    }

    /** 1.0.1: toglie «*» (se nostro) e le eccezioni aggiunte dal launcher. */
    static String unmerge(String v, boolean star, java.util.Set<String> added) {
        java.util.List<String> n = navItems(v);
        if (star) n.remove("*");
        n.removeAll(added);
        return withNav(v, n);
    }

    private DockHide() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static String read(Context c) {
        return Settings.Global.getString(c.getContentResolver(), KEY);
    }

    static boolean write(Context c, String v) {
        return Settings.Global.putString(c.getContentResolver(), KEY, v);
    }

    /** Il launcher ha messo le sue parti e non le ha ancora tolte? */
    public static boolean applied(Context c) {
        return sp(c).getBoolean(APPLIED, false);
    }

    /** Mette il sistema d'accordo con l'opzione (all'avvio, dopo il cambio nelle impostazioni o di profilo). */
    public static synchronized void sync(Context c, String why) {
        boolean on = new com.mg4.launcher.ui.Prefs(c).hideDock();
        if (on) apply(c, why);
        else {
            restore(c, why);
            last = "opzione spenta: barra sempre visibile";
        }
    }

    // ---- 1.4.1 (punto 4): parti del valore -------------------------------------------------------------------------

    /** Elementi della voce immersive.navigation (vuota se non c'è). */
    static java.util.List<String> navItems(String v) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (v == null) return out;
        for (String part : v.split(":")) {
            String p = part.trim();
            if (!p.startsWith(NAV + "=")) continue;
            for (String it : p.substring(NAV.length() + 1).split(",")) if (!it.trim().isEmpty()) out.add(it.trim());
        }
        return out;
    }

    /** Il valore ha le parti del launcher: dock nascosto su tutte le app tranne il launcher originale. */
    public static boolean ourPartsIn(String v) {
        java.util.List<String> n = navItems(v);
        return n.contains("*") && n.contains(OUR_EXC);
    }

    /** Rifà il valore con la voce immersive.navigation nuova (null = togliere la voce), le altre voci come sono. */
    static String withNav(String v, java.util.List<String> nav) {
        StringBuilder b = new StringBuilder();
        boolean placed = false;
        if (v != null) for (String part : v.split(":")) {
            String p = part.trim();
            if (p.isEmpty()) continue;
            if (p.startsWith(NAV + "=")) {
                if (placed || nav == null || nav.isEmpty()) continue;
                p = NAV + "=" + android.text.TextUtils.join(",", nav);
                placed = true;
            }
            b.append(b.length() == 0 ? "" : ":").append(p);
        }
        if (!placed && nav != null && !nav.isEmpty()) b.append(b.length() == 0 ? "" : ":").append(NAV).append('=').append(android.text.TextUtils.join(",", nav));
        return b.length() == 0 ? null : b.toString();
    }

    /** Aggiunge le parti del launcher: {valore nuovo, «*» aggiunto (1/0), eccezione aggiunta (1/0)}. */
    static Object[] merge(String v) {
        java.util.List<String> n = navItems(v);
        boolean star = !n.contains("*"), exc = !n.contains(OUR_EXC);
        if (star) n.add(0, "*");
        if (exc) n.add(OUR_EXC);
        return new Object[]{withNav(v, n), star, exc};
    }

    /** Toglie solo le parti aggiunte dal launcher. */
    static String unmerge(String v, boolean star, boolean exc) {
        java.util.List<String> n = navItems(v);
        if (star) n.remove("*");
        if (exc) n.remove(OUR_EXC);
        return withNav(v, n);
    }

    private static void apply(Context c, String why) {
        try {
            SharedPreferences p = sp(c);
            String now = read(c);
            java.util.List<String> exc = saicExceptions(c);
            if (ourPartsIn(now, exc)) {
                if (!p.getBoolean(APPLIED, false)) p.edit().putBoolean(APPLIED, true).putBoolean(ADDED_STAR, false).putBoolean(ADDED_EXC, false).commit();
                last = "nascosta nelle app esterne, visibile in " + exc.size() + " app SAIC";
                Diag.putSettled("dock.sistema", "nascosto nelle app esterne, non nelle " + exc.size() + " app SAIC (già) · " + why + " · " + show(now));
                return;
            }
            boolean legacy = p.getBoolean(APPLIED, false) && !p.contains(ADDED_STAR);
            if (!p.getBoolean(APPLIED, false)) {
                // valore di prima salvato PRIMA di scrivere (commit: sul disco subito)
                p.edit().putString(PREV, now).putBoolean(PREV_NULL, now == null).putBoolean(APPLIED, true).commit();
            }
            Object[] m = merge(now, exc);
            @SuppressWarnings("unchecked") java.util.Set<String> added = (java.util.Set<String>) m[2];
            boolean star = (Boolean) m[1] || legacy && VALUE.equals(now);
            // con un valore della 1.4.0 il «*» era nostro: resta nostro
            boolean ok = write(c, (String) m[0]);
            String back = read(c);
            ok = ok && ourPartsIn(back, exc);
            if (ok) {
                java.util.Set<String> all = new java.util.TreeSet<>(p.getStringSet(ADDED_SAIC, new java.util.TreeSet<>()));
                all.addAll(added);
                p.edit().putBoolean(ADDED_STAR, star || p.getBoolean(ADDED_STAR, false)).putStringSet(ADDED_SAIC, all).commit();
            }
            last = ok ? "nascosta nelle app esterne, visibile in " + exc.size() + " app SAIC" : "scrittura non riuscita";
            Diag.put("dock.sistema", (ok ? "nascosto nelle app esterne, visibile nelle " + exc.size() + " app SAIC" : "scrittura non riuscita") + " · " + why
                    + " · riletto: " + show(back) + " · parti nostre: " + (star ? "«*» " : "") + (added.isEmpty() ? "" : added.size() + " eccezioni nuove")
                    + (star || !added.isEmpty() ? "" : "nessuna nuova") + (legacy ? " · aggiornato dal valore della 1.4.0" : ""));
            if (!ok) restore(c, "scrittura non riuscita");
        } catch (Throwable e) {
            Diag.put("dock.sistema", "errore all'accensione (" + e.getClass().getSimpleName() + "): " + why);
            try {
                restore(c, "errore all'accensione");
            } catch (Throwable ignored) {
            }
        }
    }

    /** Toglie le parti del launcher (o rimette il valore di prima, se scritto dalla 1.4.0). Sicura da chiamare sempre. */
    public static synchronized void restore(Context c, String why) {
        try {
            SharedPreferences p = sp(c);
            if (!p.getBoolean(APPLIED, false)) return;
            String prev = p.getBoolean(PREV_NULL, true) ? null : p.getString(PREV, null);
            String now = read(c);
            boolean ok = true;
            String note;
            if (!p.contains(ADDED_STAR)) {
                // valore della 1.4.0: si rimette quello di prima solo se nessuno l'ha cambiato
                if (VALUE.equals(now)) ok = write(c, prev);
                note = VALUE.equals(now) ? "valore di prima: " + show(prev) : "cambiato da altri: lasciato";
            } else {
                java.util.Set<String> added = new java.util.TreeSet<>(p.getStringSet(ADDED_SAIC, new java.util.TreeSet<>()));
                if (p.getBoolean(ADDED_EXC, false)) added.add(OUR_EXC);   // eccezione scritta da una versione prima della 1.0.1
                String want = unmerge(now, p.getBoolean(ADDED_STAR, false), added);
                boolean same = want == null ? now == null : want.equals(now);
                if (!same) ok = write(c, want);
                note = "tolte solo le parti nostre";
            }
            if (ok) p.edit().putBoolean(APPLIED, false).remove(PREV).remove(PREV_NULL).remove(ADDED_STAR).remove(ADDED_EXC).remove(ADDED_SAIC).commit();
            if (ok) last = "opzione spenta: barra sempre visibile";
            Diag.put("dock.sistema", (ok ? "rimesso com'era" : "ripristino non riuscito (si riprova al prossimo avvio)")
                    + " · " + why + " · " + note + " · riletto: " + show(read(c)));
        } catch (Throwable e) {
            Diag.put("dock.sistema", "errore nel ripristino (" + e.getClass().getSimpleName() + "): " + why);
        }
    }

    private static String show(String v) {
        return v == null ? "assente" : v.isEmpty() ? "vuoto" : v;
    }

    /** Testo per il Controllo funzioni / diagnostica. */
    public static String checkText(Context c) {
        boolean on = new com.mg4.launcher.ui.Prefs(c).hideDock();
        String now;
        try {
            now = read(c);
        } catch (Throwable e) {
            now = "non leggibile";
        }
        // 1.4.1 (punto 4): si guardano solo le parti del launcher
        java.util.List<String> exc = saicExceptions(c);
        return "opzione " + (on ? "accesa" : "spenta") + " · parti nostre (" + NAV + "=* e " + exc.size() + " eccezioni delle app SAIC) "
                + (ourPartsIn(now, exc) ? "presenti" : "assenti") + " · " + KEY + " = " + show(now)
                + (applied(c) ? "" : " · nessuna parte scritta dal launcher");
    }
}
