// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * "Usa come home predefinita" e "Modalità officina".
 * <ul>
 *   <li>Interruttore spento (permanente): home predefinita = home MG, niente avvio all'accensione, niente
 *       riconferma della home. Il launcher resta usabile come app normale.</li>
 *   <li>Officina comune (1.0.3, ALLEGATO 1): una sola officina per tutte le app MG4 (Settings.Global
 *       mg4_officina_fino). Home MG predefinita, il launcher non viene davanti da solo, aggiornamenti e popup sospesi;
 *       alla fine l'interruttore vale di nuovo com'era e il launcher torna.</li>
 * </ul>
 */
public final class HomeMode {
    private static final String K_ENABLED = "homePredefinita", K_UNTIL = "officinaFinoA", K_PREV = "officinaHomePrima";

    private HomeMode() {}

    /** 1.0.3: letture delle preferenze fatte con l'utente bloccato (deve restare 0: lo controllano le prove). */
    static volatile int lockedReads;

    private static SharedPreferences sp(Context c) {
        if (!StartGuard.unlocked(c)) {
            lockedReads++;
            Diag.error("avvio.bloccato", "preferenze del launcher chieste prima dello sblocco (HomeMode)");
        }
        return c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
    }

    /** Valore dell'interruttore (spento anche durante l'officina). */
    public static boolean enabled(Context c) {
        // 1.0.3: prima dello sblocco niente preferenze (memoria CE): valore di serie, salvo la chiave comune «officina»
        if (!StartGuard.unlocked(c)) return !officina(c);
        return sp(c).getBoolean(K_ENABLED, true) && !officina(c);
    }

    /** Logica di avvio e riconferma della home attive? */
    public static boolean active(Context c) {
        if (!StartGuard.unlocked(c)) return enabled(c);   // 1.0.3: niente preferenze prima dello sblocco
        return enabled(c) && !HomeLock.uninstalling(c);   // 1.0.4: durante la disinstallazione comanda la home MG
    }

    public static String reason(Context c) {
        if (!StartGuard.unlocked(c)) return officina(c) ? "officina" : "attiva (valore di serie, utente non ancora sbloccato)";
        if (HomeLock.uninstalling(c)) return "disinstallazione in corso";
        if (officina(c)) return "officina";
        return sp(c).getBoolean(K_ENABLED, true) ? "attiva" : "interruttore spento";
    }

    /**
     * 1.0.3 (punto 4, ALLEGATO 1): c'è solo l'officina comune a tutte le app MG4 (Settings.Global «mg4_officina_fino»,
     * regole in OfficinaLogic). L'officina propria del launcher non esiste più: se era attiva all'aggiornamento passa
     * nella chiave comune (vedi migrate). Qualunque app MG4, Store compreso, la accende e la spegne per tutte.
     */
    public static boolean officina(Context c) {
        return commonActive(c);
    }

    public static final String COMMON_KEY = OfficinaLogic.KEY_UNTIL;
    private static volatile Boolean lastCommon;
    private static volatile long lastCommonUntil;
    private static volatile String lastDone = "nessuna azione";

    /** Fine dell'officina in ms (UTC), 0 se vuota, «0», non valida o già passata. */
    public static long commonUntil(Context c) {
        try {
            return OfficinaLogic.until(android.provider.Settings.Global.getString(c.getContentResolver(), COMMON_KEY), System.currentTimeMillis());
        } catch (Throwable e) {
            return 0;
        }
    }

    public static boolean commonActive(Context c) {
        return commonUntil(c) > 0;
    }

    /** App che ha acceso l'officina (solo per i log), vuota se non si sa. */
    public static String from(Context c) {
        try {
            String v = android.provider.Settings.Global.getString(c.getContentResolver(), OfficinaLogic.KEY_FROM);
            return v == null ? "" : v;
        } catch (Throwable e) {
            return "";
        }
    }

    /** Il launcher può scrivere la chiave comune (WRITE_SECURE_SETTINGS con la firma platform)? */
    public static boolean canWrite(Context c) {
        return c.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private static boolean write(Context c, String value) {
        try {
            android.content.ContentResolver cr = c.getContentResolver();
            boolean ok = android.provider.Settings.Global.putString(cr, COMMON_KEY, value);
            android.provider.Settings.Global.putString(cr, OfficinaLogic.KEY_FROM, c.getPackageName());
            return ok;
        } catch (Throwable e) {
            Diag.put("officina.stato", "chiave comune non scritta (" + e.getClass().getSimpleName() + "): resta solo lo stato e il tasto «Apri MG4 Store»");
            return false;
        }
    }

    /**
     * Passaggio dalla vecchia officina del launcher (1/3/7 giorni, fino alla 1.0.2): se era attiva, la sua fine va nella
     * chiave comune solo se è più lontana di quella già scritta; poi il vecchio stato si cancella e l'interruttore
     * «Usa come home predefinita» torna com'era (l'officina comune lo tiene spento finché dura). Riga nel log.
     */
    private static void migrate(Context c) {
        SharedPreferences s = sp(c);
        long local = s.getLong(K_UNTIL, 0);
        if (local <= 0 && !s.contains(K_PREV)) return;
        String common = null;
        try {
            common = android.provider.Settings.Global.getString(c.getContentResolver(), COMMON_KEY);
        } catch (Throwable ignored) {
        }
        String w = OfficinaLogic.migrate(local, common, System.currentTimeMillis());
        boolean written = w != null && write(c, w);
        boolean prev = s.getBoolean(K_PREV, s.getBoolean(K_ENABLED, true));
        s.edit().remove(K_UNTIL).remove(K_PREV).putBoolean(K_ENABLED, prev).apply();
        Diag.put("officina.stato", "vecchia officina del launcher " + (local > System.currentTimeMillis()
                ? (written ? "passata nell'officina comune fino al " + dateTime(local) : w == null ? "già coperta dall'officina comune" : "NON passata (chiave non scritta)")
                : "scaduta") + "; vecchio stato cancellato");
    }

    static String dateTime(long t) {
        return new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(t));
    }

    /** 1.0.3: officina e utente bloccato (regole in LockedStart). */
    static final LockedStart LOCKED = new LockedStart();
    private static android.os.Handler watchHandler;

    /**
     * Segue la chiave dal vivo (ContentObserver) con un allarme alla scadenza. 1.0.3 (aggiunta «avvio prima dello
     * sblocco»): si può chiamare anche con l'utente bloccato (dal servizio di accessibilità appena collegato): allora
     * registra SOLO l'osservatore di Settings.Global; passaggio dalla vecchia officina e primo controllo partono allo
     * sblocco, una volta sola ({@link #onUnlocked}).
     */
    public static synchronized void startCommonWatch(Context c) {
        Context app = c.getApplicationContext();
        if (watchHandler == null) {
            android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
            watchHandler = h;
            try {
                app.getContentResolver().registerContentObserver(android.provider.Settings.Global.getUriFor(COMMON_KEY), false,
                        new android.database.ContentObserver(h) {
                            @Override
                            public void onChange(boolean self) {
                                boolean unlocked = StartGuard.unlocked(app);
                                if (LOCKED.observer(unlocked)) commonChanged(app, h);
                                else if (unlocked) onUnlocked(app);   // controllo completo non ancora fatto
                                // bloccato: niente letture, il controllo completo si fa allo sblocco
                            }
                        });
                observer = true;
            } catch (Throwable e) {
                Diag.error("officina.stato", e.toString());
            }
        }
        boolean unlocked = StartGuard.unlocked(app);
        if (LOCKED.connected(unlocked, android.os.SystemClock.elapsedRealtime())) onUnlocked(app);
        else if (!unlocked) Diag.put("verifica.avvioBloccato", LOCKED.report() + " (in attesa dello sblocco)");
    }

    /** Allo sblocco (ricevitore ACTION_USER_UNLOCKED del servizio, o avvio a utente già sbloccato): una volta sola. */
    public static synchronized void onUnlocked(Context c) {
        Context app = c.getApplicationContext();
        if (!StartGuard.unlocked(app)) return;
        if (watchHandler == null) {   // sblocco senza osservatore registrato prima: si registra adesso (e si torna qui)
            startCommonWatch(app);
            return;
        }
        if (!LOCKED.unlocked(android.os.SystemClock.elapsedRealtime())) return;
        lastCommon = false;
        migrate(app);
        commonChanged(app, watchHandler);
        Diag.put("verifica.avvioBloccato", LOCKED.report());
    }

    private static volatile boolean observer;
    private static String dayLogged = "";

    private static void commonChanged(Context app, android.os.Handler h) {
        if (!StartGuard.unlocked(app) || LOCKED.needFull()) return;   // 1.0.3: prima dello sblocco nessuna lettura
        long until = commonUntil(app);
        boolean on = until > 0;
        boolean was = Boolean.TRUE.equals(lastCommon);
        long wasUntil = lastCommonUntil;
        lastCommon = on;
        lastCommonUntil = until;
        if (on) {
            h.removeCallbacksAndMessages(COMMON_KEY);
            h.postAtTime(() -> commonChanged(app, h), COMMON_KEY,
                    android.os.SystemClock.uptimeMillis() + Math.max(1000, until - System.currentTimeMillis() + 1000));
        }
        String day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        if (on && (!was || until != wasUntil)) {
            Diag.put("officina.stato", OfficinaLogic.stateLine(true, until, from(app), false, dateTime(until)));
            dayLogged = day;
            if (!was) {
                lastDone = "home MG ridata, aggiornamenti e avvisi sospesi";
                apply(app, false);   // home MG di nuovo predefinita, il launcher non viene davanti da solo
                ThemeShare.write(app, "officina");   // 1.0.3 (ALLEGATO 2): il launcher smette di decidere il tema
            }
        } else if (on && !day.equals(dayLogged)) {   // mentre è attiva al massimo una riga al giorno
            dayLogged = day;
            Diag.put("officina.stato", OfficinaLogic.stateLine(true, until, from(app), false, dateTime(until)));
        } else if (!on && was) {
            boolean expired = wasUntil > 0 && System.currentTimeMillis() >= wasUntil;
            Diag.put("officina.stato", OfficinaLogic.stateLine(false, 0, from(app), expired, ""));
            boolean prev = sp(app).getBoolean(K_ENABLED, true);
            lastDone = prev ? "home del launcher rimessa com'era" : "fine officina: interruttore spento com'era";
            if (prev) {
                apply(app, true);
                openOurs(app);
            }
            DayNight.syncSystem(app, "fine officina");   // il tema torna a deciderlo il launcher (chiave mg4_tema)
        }
        verifica(app);
    }

    /** verifica.officina: chiave letta, permesso di scrivere, osservatore, stato, cosa ha fatto il launcher. */
    public static void verifica(Context c) {
        if (!StartGuard.unlocked(c)) return;
        long u = commonUntil(c);
        String raw;
        try {
            raw = android.provider.Settings.Global.getString(c.getContentResolver(), COMMON_KEY);
        } catch (Throwable e) {
            raw = "errore";
        }
        Diag.put("verifica.officina", "✓ chiave " + COMMON_KEY + " = " + (raw == null ? "assente" : "«" + raw + "»")
                + " · scrittura " + (canWrite(c) ? "permessa" : "non permessa (solo stato e «Apri MG4 Store»)")
                + " · osservatore " + (observer ? "registrato" : "no")
                + " · officina " + (u > 0 ? "attiva fino al " + dateTime(u) + (from(c).isEmpty() ? "" : " (accesa da " + from(c) + ")") : "spenta")
                + " · launcher: " + lastDone);
    }

    public static long officinaUntil(Context c) {
        return commonUntil(c);
    }

    public static String officinaDate(Context c) {
        return new SimpleDateFormat("dd/MM", Locale.US).format(new Date(officinaUntil(c)));
    }

    /** Controllo all'accensione (oltre all'osservatore e all'allarme). */
    public static void checkExpiry(Context c) {
        if (!StartGuard.unlocked(c)) return;   // 1.0.3: il controllo completo si fa allo sblocco
        Boolean was = lastCommon;
        if (was != null && was != commonActive(c)) commonChanged(c.getApplicationContext(), new android.os.Handler(android.os.Looper.getMainLooper()));
    }

    /** Interruttore "Usa come home predefinita". Durante l'officina comune resta spento finché non finisce. */
    public static void setEnabled(Context c, boolean on) {
        if (on) HomeDefault.request(c);   // 1.0.0: solo un gesto dell'utente toglie la home a un altro launcher
        sp(c).edit().putBoolean(K_ENABLED, on).apply();
        if (officina(c)) {
            diag(c);
            return;   // 1.0.3: l'officina comune comanda finché dura; alla fine vale l'interruttore
        }
        apply(c, on);
        ThemeShare.write(c, on ? "interruttore acceso" : "interruttore spento");
        if (on) openOurs(c);
        else openMg(c);
    }

    /** 1.0.3: accende l'officina comune per alcuni giorni (per tutte le app MG4). false se la chiave non si scrive. */
    public static boolean startOfficina(Context c, int days) {
        if (!write(c, OfficinaLogic.startValue(System.currentTimeMillis(), days))) return false;
        openMg(c);   // chi la accende dal launcher torna subito alla home MG
        return true;
    }

    /** 1.0.3: «Termina» (scrive «0» nella chiave comune: finisce per tutte le app MG4). */
    public static void end(Context c, String why) {
        if (write(c, OfficinaLogic.END_VALUE)) Diag.putQuiet("officina.termina", "Termina dal launcher (" + why + ")");
    }

    /** Effetto dell'interruttore sulla home predefinita. */
    private static void apply(Context c, boolean on) {
        new Thread(() -> {
            if (on) {
                HomeLock.apply(c, "interruttore acceso");
            } else {
                HomeLock.release(c, officina(c) ? "officina" : "interruttore spento");
                HomeDefault.setMg(c);
            }
            diag(c);
        }, "mg4-home").start();
    }

    public static void diag(Context c) {
        if (!StartGuard.unlocked(c)) {   // 1.0.3: riga ridotta, senza leggere le preferenze
            Diag.put("home.impostazione", officina(c) ? "MG (officina comune)" : "non ancora letta (utente non sbloccato)");
            return;
        }
        String v = active(c) ? "nostra" : "MG (" + (officina(c) ? "officina" : "interruttore spento") + ")";
        Diag.put("home.impostazione", v);
    }

    private static void openMg(Context c) {
        HomeLock.release(c, "home MG aperta");
        try {
            c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(HomeDefault.MG)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable e) {
            Diag.error("home MG", e.toString());
        }
    }

    public static void openOurs(Context c) {
        long hold = MenuRapido.holdMs("launcher davanti (avvio/sostituzione della home)");   // 0.5.8 (SWI69 0.6.9, punto 11C)
        if (hold > 0) {
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> openOurs(c), hold);
            return;
        }
        // 0.6.1 (punto 1, SWI132): chi chiama controlla la regola prima, ma dopo l'attesa del menu rapido la R può essere
        // già inserita: si ricontrolla qui, subito prima di aprire
        if (!Front.canTakeFront(c, "launcher davanti (avvio/sostituzione della home)", false)) return;
        try {
            c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(HomeDefault.ours(c))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } catch (Throwable e) {
            Diag.error("avvio launcher", e.toString());
        }
    }
}
