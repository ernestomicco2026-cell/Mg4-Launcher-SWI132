// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * 0.3.9 (punto 14): tasti ★ del volante, sinistro e destro, con un'azione a scelta per la pressione breve e per quella
 * lunga (500 ms: l'azione lunga parte appena si arriva alla soglia).
 * <p>
 * Sulla SWI132 i tasti del volante arrivano con l'avviso com.saic.keyevent.hardkey.report (lo legge già WheelKeys).
 * Il codice dei tasti ★ non è scritto da nessuna parte nel firmware che abbiamo: si associa con un passo guidato
 * ("premi il tasto ★ adesso"), come avanti/indietro. La funzione che l'auto dà al tasto ★ (Settings.System
 * star_key_function / right_star_key_function: 4 recupero, 5 modalità, 6 sorgente…) il launcher la legge soltanto, non
 * la cambia mai. L'avviso non si può "consumare": se anche l'auto fa qualcosa con quel tasto, si vede nel log.
 * <p>
 * Regole: niente prende i tasti se nel launcher non c'è un'azione scelta; con MG4 Control installata i tasti ★ del
 * launcher sono spenti di serie (avviso nelle impostazioni). Ogni azione rilegge lo stato vero dell'auto. Log
 * tasti.volante: tasto, pressione, azione, esito (una riga per pressione con azione, mai per gli altri tasti).
 */
public final class StarKeys {
    private StarKeys() {}

    /**
     * 0.4.0 (decisione di Ernesto): tasti ★ ESCLUSI per ora. Il codice resta per quando si deciderà, ma è spento e non
     * raggiungibile: niente voce nelle impostazioni, niente riga nel Controllo funzioni, nessun tasto preso.
     */
    public static final boolean AVAILABLE = false;

    /**
     * 0.4.0: chi li aveva accesi nella 0.3.9 li ritrova spenti; il launcher non ha mai cambiato la funzione dei tasti
     * nell'auto (star_key_function), quindi i tasti tornano a fare quello che decide l'auto. Una riga tasti.volante,
     * una volta sola.
     */
    public static void retire(Context c) {
        SharedPreferences p = sp(c);
        if (p.getBoolean("stellaTolti040", false)) return;
        boolean had = false;
        SharedPreferences.Editor e = p.edit();
        for (String k : new String[]{"stellaAttivi", "stellaCodiceS", "stellaCodiceD", "stellaSBreve", "stellaSLunga", "stellaDBreve",
                "stellaDLunga", "stellaProfilo"}) {
            if (p.contains(k)) {
                had = true;
                e.remove(k);
            }
        }
        e.putBoolean("stellaTolti040", true).apply();
        Diag.put("tasti.volante", "0.4.0: tasti ★ del launcher tolti per ora · " + (had ? "erano impostati nella 0.3.9: ora spenti" : "non erano impostati")
                + " · nessun tasto preso, i tasti fanno quello che decide l'auto (" + carFunctions(c) + ")");
    }

    /** Controllo (solo log): i tasti ★ del launcher sono davvero spenti. */
    public static String offCheck(Context c) {
        boolean prefs = sp(c).contains("stellaCodiceS") || sp(c).contains("stellaCodiceD");
        return (!AVAILABLE && learning < 0 && !prefs ? "ok: " : "ATTENZIONE: ") + "funzione " + (AVAILABLE ? "attiva" : "esclusa")
                + " · passo guidato " + (learning < 0 ? "fermo" : "attivo") + " · tasti associati " + (prefs ? "sì" : "no");
    }

    public static final int LEFT = 0, RIGHT = 1;
    /** Azioni (salvate come testo). APP è seguita dal pacchetto: "app:com.esempio". */
    public static final String A_NONE = "", A_HOME = "home", A_BACK = "back", A_APP = "app:", A_CLIMA = "clima", A_CAM = "360",
            A_PROFILE = "profilo", A_DRIVE = "modalita", A_REGEN = "recupero", A_OPD = "onepedal", A_SOURCE = "sorgente",
            A_PROJ = "aacp", A_THEME = "tema", A_HEAT = "batteria";
    public static final String[] ACTIONS = {A_NONE, A_HOME, A_BACK, A_APP, A_CLIMA, A_CAM, A_PROFILE, A_DRIVE, A_REGEN, A_OPD,
            A_SOURCE, A_PROJ, A_THEME, A_HEAT};
    private static final long LONG_MS = 500, LEARN_MS = 10_000;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static volatile Context app;

    // ---- impostazioni ----------------------------------------------------------------------------------------------

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
    }

    private static String side(int s) {
        return s == LEFT ? "S" : "D";
    }

    /** Tasti ★ del launcher accesi: di serie sì, ma spenti se c'è MG4 Control (che li usa anche lei). */
    public static boolean enabled(Context c) {
        SharedPreferences p = sp(c);
        if (p.contains("stellaAttivi")) return p.getBoolean("stellaAttivi", true);
        return !DriveProfiles.controlInstalled(c);
    }

    public static void setEnabled(Context c, boolean on) {
        sp(c).edit().putBoolean("stellaAttivi", on).apply();
    }

    /** Codice associato al tasto (Integer.MIN_VALUE = non associato). */
    public static int code(Context c, int s) {
        return sp(c).getInt("stellaCodice" + side(s), Integer.MIN_VALUE);
    }

    public static String action(Context c, int s, boolean longPress) {
        return sp(c).getString("stella" + side(s) + (longPress ? "Lunga" : "Breve"), A_NONE);
    }

    public static void setAction(Context c, int s, boolean longPress, String a) {
        sp(c).edit().putString("stella" + side(s) + (longPress ? "Lunga" : "Breve"), a == null ? A_NONE : a).apply();
        Diag.put("tasti.volante", "★ " + (s == LEFT ? "sinistro" : "destro") + " · " + (longPress ? "lunga" : "breve") + " → "
                + (a == null || a.isEmpty() ? "nessuna" : a));
    }

    /** Funzione che l'auto dà ai tasti ★ (sola lettura, Settings.System dell'auto). */
    public static String carFunctions(Context c) {
        try {
            int l = android.provider.Settings.System.getInt(c.getContentResolver(), "star_key_function", -1);
            int r = android.provider.Settings.System.getInt(c.getContentResolver(), "right_star_key_function", -1);
            return "funzione dell'auto: ★ sinistro " + l + " · ★ destro " + r;
        } catch (Throwable e) {
            return "funzione dell'auto non leggibile";
        }
    }

    // ---- passo guidato -------------------------------------------------------------------------------------------

    public interface Learned {
        /** code = Integer.MIN_VALUE se in 10 s non è arrivato nessun tasto. Sul thread principale. */
        void done(int code);
    }

    private static volatile int learning = -1;
    private static volatile Learned learnCb;
    private static final Runnable learnTimeout = () -> finishLearn(Integer.MIN_VALUE);

    public static void learn(Context c, int s, Learned cb) {
        if (!AVAILABLE) return;
        app = c.getApplicationContext();
        learning = s;
        learnCb = cb;
        H.removeCallbacks(learnTimeout);
        H.postDelayed(learnTimeout, LEARN_MS);
        Diag.put("tasti.volante", "associazione ★ " + (s == LEFT ? "sinistro" : "destro") + ": in attesa del tasto (10 s)");
    }

    private static void finishLearn(int raw) {
        int s = learning;
        Learned cb = learnCb;
        learning = -1;
        learnCb = null;
        H.removeCallbacks(learnTimeout);
        Context c = app;
        if (s >= 0 && c != null && raw != Integer.MIN_VALUE) {
            sp(c).edit().putInt("stellaCodice" + side(s), raw).apply();
            Diag.put("tasti.volante", "★ " + (s == LEFT ? "sinistro" : "destro") + " associato al codice " + raw + " · " + carFunctions(c));
        } else if (s >= 0) {
            Diag.put("tasti.volante", "associazione ★ " + (s == LEFT ? "sinistro" : "destro") + ": nessun tasto in 10 s");
        }
        if (cb != null) cb.done(raw);
    }

    // ---- pressioni (dall'avviso dei tasti, WheelKeys) ------------------------------------------------------------

    private static final long[] downAt = new long[2];
    private static final boolean[] longDone = new boolean[2];
    private static final Runnable[] longTimer = new Runnable[2];

    /**
     * Un tasto dall'avviso SAIC. Ritorna true se era un tasto ★ con un'azione del launcher (o un passo guidato). Sul
     * thread principale (ricevitore).
     */
    public static boolean onKey(Context c, int raw, boolean down, boolean lp) {
        if (!AVAILABLE) return false;   // 0.4.0: esclusi per ora, nessun tasto preso
        app = c.getApplicationContext();
        if (learning >= 0) {
            if (down && !lp) H.post(() -> finishLearn(raw));
            return true;
        }
        int s = raw == code(c, LEFT) ? LEFT : raw == code(c, RIGHT) ? RIGHT : -1;
        if (s < 0 || !enabled(c)) return false;
        String shortA = action(c, s, false), longA = action(c, s, true);
        if (shortA.isEmpty() && longA.isEmpty()) return false;
        final int side = s;
        if (down && !lp) {
            downAt[s] = SystemClock.uptimeMillis();
            longDone[s] = false;
            if (longTimer[s] != null) H.removeCallbacks(longTimer[s]);
            if (!longA.isEmpty()) {
                longTimer[s] = () -> {
                    if (longDone[side]) return;
                    longDone[side] = true;
                    run(c, side, true);
                };
                H.postDelayed(longTimer[s], LONG_MS);
            }
        } else if (lp) {
            if (!longDone[s] && !longA.isEmpty()) {
                if (longTimer[s] != null) H.removeCallbacks(longTimer[s]);
                longDone[s] = true;
                run(c, s, true);
            }
        } else {
            if (longTimer[s] != null) H.removeCallbacks(longTimer[s]);
            if (!longDone[s]) run(c, s, false);
            longDone[s] = false;
        }
        return true;
    }

    private static void run(Context c, int s, boolean longPress) {
        String a = action(c, s, longPress);
        String head = "★ " + (s == LEFT ? "sinistro" : "destro") + " · " + (longPress ? "lunga" : "breve") + " · ";
        if (a.isEmpty()) {
            Diag.put("tasti.volante", head + "nessuna azione");
            return;
        }
        new Thread(() -> {
            String res;
            try {
                res = exec(c.getApplicationContext(), a);
            } catch (Throwable e) {
                res = "errore " + e.getClass().getSimpleName();
            }
            Diag.put("tasti.volante", head + a + " · " + res);
        }, "mg4-stella").start();
    }

    // ---- azioni (thread di lavoro) --------------------------------------------------------------------------------

    private static String exec(Context c, String a) {
        // 0.6.1 (SWI68 1.4.0, punto 1): tasto premuto dall'utente, ma mai in R né nei 3 s dopo (tasti ★ esclusi per ora)
        // 0.6.3 (SWI68 1.4.2, punto 1): anche la telecamera del tasto ★ non si apre in R né nei 3 s dopo (in R risponde l'auto)
        if ((A_HOME.equals(a) || A_CLIMA.equals(a) || A_CAM.equals(a) || a.startsWith(A_APP)) && !Front.canTakeFront(c, "tasto ★ (" + a + ")", true)) return "fermato: regola «mai sopra una telecamera»";
        VehicleClient v = SelfCheck.vehicle();
        switch (a) {
            case A_HOME: {
                Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(c.getPackageName())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                c.startActivity(i);
                return "launcher davanti";
            }
            case A_BACK:
                return BottomSwipe.back();
            case A_CLIMA: {
                String pkg = installed(c, "com.mg4.clima") ? "com.mg4.clima" : com.mg4.launcher.apps.MgApps.HVAC_PKG;
                return open(c, pkg);
            }
            case A_CAM: {
                com.mg4.launcher.ui.Cam360.Target t = com.mg4.launcher.ui.Cam360.resolve(c, new com.mg4.launcher.ui.Prefs(c));
                if (t.kind == com.mg4.launcher.ui.Cam360.ORIGINAL) {
                    Front.noteUser360(com.mg4.launcher.ui.Cam360.ORIG_PKG);   // 0.6.3: aperta dall'utente, protetta dal tasto Home
                    Intent i = new Intent().setComponent(new ComponentName("com.saicmotor.evs", "com.saicmotor.evs.service.EvsService"))
                            .putExtra("state", 1);
                    return c.startService(i) != null ? "360 originale aperta" : "360 originale non aperta";
                }
                if (t.pkg == null) return "tasto 360 nascosto: niente da aprire";
                Front.noteUser360(t.pkg);
                return open(c, t.pkg);
            }
            case A_PROFILE: {
                int n = DriveProfiles.load(c).size();
                if (n == 0) return "nessun profilo salvato";
                SharedPreferences p = sp(c);
                int idx = (p.getInt("stellaProfilo", -1) + 1) % n;
                p.edit().putInt("stellaProfilo", idx).apply();
                DriveProfiles.apply(c, idx, DriveProfiles.WHY_MANUAL, null);
                return "profilo " + (idx + 1) + ": esito in profilo.applica";
            }
            case A_DRIVE:
            case A_REGEN: {
                if (v == null) return "servizio dell'auto non collegato";
                int kind = A_DRIVE.equals(a) ? VehicleClient.DRV_MODE : VehicleClient.DRV_REGEN;
                int next = v.nextDriveValue(kind);
                if (next < 0) return "valore attuale non leggibile: nessun comando";
                int[] r = v.setDriveSync(kind, next, "tasto ★");
                return "voluto " + next + " · riletto " + r[0] + " · " + (r[1] == VehicleClient.DRV_OK ? "ok" : "esito " + r[1]);
            }
            case A_OPD:
                if (v == null) return "servizio dell'auto non collegato";
                H.post(v::toggleOpd);
                return "esito in assistenza.comando";
            case A_SOURCE: {
                final String[] out = {""};
                final Object lock = new Object();
                H.post(() -> {
                    synchronized (lock) {
                        out[0] = MediaClient.keyNextSource();
                        lock.notifyAll();
                    }
                });
                synchronized (lock) {
                    try {
                        if (out[0].isEmpty()) lock.wait(2000);
                    } catch (InterruptedException ignored) {
                    }
                }
                return out[0].isEmpty() ? "nessuna risposta" : out[0];
            }
            case A_PROJ: {
                final String[] out = {""};
                final Object lock = new Object();
                H.post(() -> {
                    synchronized (lock) {
                        out[0] = MediaClient.keyProjection();
                        lock.notifyAll();
                    }
                });
                synchronized (lock) {
                    try {
                        if (out[0].isEmpty()) lock.wait(2000);
                    } catch (InterruptedException ignored) {
                    }
                }
                return out[0].isEmpty() ? "nessuna risposta" : out[0];
            }
            case A_THEME: {
                com.mg4.launcher.ui.Prefs p = new com.mg4.launcher.ui.Prefs(c);
                String now = p.themeMode();
                boolean night = com.mg4.launcher.ui.Prefs.THEME_NIGHT.equals(now)
                        || com.mg4.launcher.ui.Prefs.THEME_AUTO.equals(now) && !DayNight.isDay(c);
                String next = night ? com.mg4.launcher.ui.Prefs.THEME_DAY : com.mg4.launcher.ui.Prefs.THEME_NIGHT;
                p.setThemeMode(next);
                H.post(() -> {
                    DayNight.syncSystem(c, "tasto ★ " + next);
                    com.mg4.launcher.MainActivity.rebuildIfFront("tema dal tasto ★");
                });
                return now + " → " + next;
            }
            case A_HEAT: {
                if (v == null) return "servizio dell'auto non collegato";
                int b = v.batteryHeat();
                if (!VehicleClient.heatValid(b)) return "stato non leggibile: nessun comando";
                boolean want = !VehicleClient.heatOn(b);
                H.post(() -> v.setBatteryHeat(want, (val, changed, why) -> { }));
                return "richiesto " + (want ? "acceso" : "spento") + ": esito in ricarica.riscaldamento";
            }
            default:
                if (a.startsWith(A_APP)) return open(c, a.substring(A_APP.length()));
                return "azione sconosciuta";
        }
    }

    private static boolean installed(Context c, String pkg) {
        try {
            c.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Apre un'app riportando davanti quella già aperta (mai una nuova istanza). */
    private static String open(Context c, String pkg) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return pkg + " non apribile";
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        c.startActivity(i);
        return pkg + " aperta";
    }

    /** Controllo funzioni: riga di stato. */
    public static String state(Context c) {
        StringBuilder sb = new StringBuilder(enabled(c) ? "accesi" : "spenti");
        for (int s = 0; s < 2; s++) {
            int code = code(c, s);
            sb.append(" · ★ ").append(s == LEFT ? "sinistro" : "destro").append(' ')
                    .append(code == Integer.MIN_VALUE ? "non associato" : "codice " + code)
                    .append(" (breve ").append(action(c, s, false).isEmpty() ? "—" : action(c, s, false))
                    .append(", lunga ").append(action(c, s, true).isEmpty() ? "—" : action(c, s, true)).append(')');
        }
        return sb + " · " + carFunctions(c);
    }

    /** Almeno un tasto associato con un'azione. */
    public static boolean configured(Context c) {
        for (int s = 0; s < 2; s++)
            if (code(c, s) != Integer.MIN_VALUE && (!action(c, s, false).isEmpty() || !action(c, s, true).isEmpty())) return true;
        return false;
    }
}
