package com.mg4.launcher.svc;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.Looper;

import com.mg4.launcher.ui.Cam360;

/**
 * 0.3.7: la telecamera originale (sulla SWI132 l'app com.saicmotor.evs: 360 e retrocamera) resta sempre disponibile.
 * <p>
 * Un'altra app può averla spenta (setApplicationEnabledSetting / setComponentEnabledSetting). Si controlla all'avvio,
 * quando un'app viene tolta o cambiata (PACKAGE_REMOVED / PACKAGE_CHANGED) e prima di aprire la 360:
 * <ul>
 *   <li>MG4 360 NON installata: se l'app o una sua schermata/servizio è spenta si riaccende (stato DEFAULT). Si accende
 *   e basta: il launcher non spegne mai niente;</li>
 *   <li>MG4 360 installata: non si tocca niente (è lei a gestire le telecamere), solo il log. Se il tasto 360 apre
 *   MG4 360 e dopo 3 s non è davanti, si apre l'originale.</li>
 * </ul>
 * Log barra.tasto360 (stato vero, solo quando cambia o il launcher interviene), barra.tasto360.uso a ogni pressione,
 * retro.nessunaTelecamera se 3 s dopo la R davanti non c'è nessuna telecamera.
 */
public final class CameraGuard {
    public static final String ORIG = Cam360.ORIG_PKG;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile String lastLog = "";

    private CameraGuard() {}

    private static boolean disabled(int state) {
        return state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED;
    }

    private static String stateName(int s) {
        switch (s) {
            case PackageManager.COMPONENT_ENABLED_STATE_DEFAULT: return "predefinito";
            case PackageManager.COMPONENT_ENABLED_STATE_ENABLED: return "attivo";
            case PackageManager.COMPONENT_ENABLED_STATE_DISABLED: return "spento";
            case PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER: return "spento dall'utente";
            case PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED: return "spento fino all'uso";
            default: return "valore " + s;
        }
    }

    /** Pacchetto con schermate e servizi, anche quelli spenti; null se l'app non c'è. */
    private static PackageInfo info(PackageManager pm) {
        try {
            return pm.getPackageInfo(ORIG, PackageManager.GET_ACTIVITIES | PackageManager.GET_SERVICES
                    | PackageManager.MATCH_DISABLED_COMPONENTS);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Stato vero per barra.tasto360 e per la diagnostica: "telecamera originale attiva" oppure "telecamera originale
     * SPENTA (<cosa>)", "non installata". Nessun dato personale.
     */
    public static String state(Context c) {
        return state(c, false);
    }

    /** full: anche l'elenco di TUTTI i componenti con il loro stato (diagnostica completa). */
    public static String state(Context c, boolean full) {
        PackageManager pm = c.getPackageManager();
        PackageInfo pi = info(pm);
        if (pi == null) return "telecamera originale non installata (" + ORIG + ")";
        StringBuilder off = new StringBuilder(), all = new StringBuilder();
        int app;
        try {
            app = pm.getApplicationEnabledSetting(ORIG);
        } catch (Exception e) {
            app = PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
        }
        if (disabled(app)) off.append("app ").append(stateName(app));
        java.util.List<String> names = new java.util.ArrayList<>();
        if (pi.activities != null) for (ActivityInfo a : pi.activities) names.add(a.name);
        if (pi.services != null) for (ServiceInfo si : pi.services) names.add(si.name);
        for (String n : names) {
            int st = componentState(pm, new ComponentName(ORIG, n));
            if (disabled(st)) off.append(off.length() == 0 ? "" : ", ").append(shortName(n)).append(' ').append(stateName(st));
            if (full) all.append(all.length() == 0 ? "" : ", ").append(shortName(n)).append('=').append(stateName(st));
        }
        String head = off.length() == 0 ? "telecamera originale attiva" : "telecamera originale SPENTA (" + off + ")";
        return head + (full ? " · app " + stateName(app) + " · componenti (" + names.size() + "): " + all : "");
    }

    private static String shortName(String cls) {
        int i = cls.lastIndexOf('.');
        return i >= 0 ? cls.substring(i + 1) : cls;
    }

    private static int componentState(PackageManager pm, ComponentName cn) {
        try {
            return pm.getComponentEnabledSetting(cn);
        } catch (Exception e) {
            return PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
        }
    }

    /**
     * Controllo (da un thread di lavoro): con MG4 360 assente riaccende app e componenti spenti. True se la telecamera
     * originale è installata e, dopo il controllo, accesa.
     */
    public static synchronized boolean check(Context ctx, String why) {
        Context c = ctx.getApplicationContext();
        PackageManager pm = c.getPackageManager();
        PackageInfo pi = info(pm);
        if (pi == null) {
            note("telecamera originale non installata · " + why);
            return false;
        }
        String mg4 = Cam360.mg4Package(c);
        StringBuilder fixed = new StringBuilder();
        boolean stillOff = false;
        try {
            if (disabled(pm.getApplicationEnabledSetting(ORIG))) {
                if (mg4 == null) {
                    pm.setApplicationEnabledSetting(ORIG, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, 0);
                    fixed.append("app");
                } else stillOff = true;
            }
        } catch (Exception e) {
            fixed.append(fixed.length() == 0 ? "" : ", ").append("app non riaccesa (").append(e.getClass().getSimpleName()).append(')');
        }
        java.util.List<String> names = new java.util.ArrayList<>();
        if (pi.activities != null) for (ActivityInfo a : pi.activities) names.add(a.name);
        if (pi.services != null) for (ServiceInfo si : pi.services) names.add(si.name);
        for (String n : names) {
            ComponentName cn = new ComponentName(ORIG, n);
            if (!disabled(componentState(pm, cn))) continue;
            if (mg4 != null) {
                stillOff = true;
                continue;
            }
            try {
                pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);
                fixed.append(fixed.length() == 0 ? "" : ", ").append(shortName(n));
            } catch (Exception e) {
                fixed.append(fixed.length() == 0 ? "" : ", ").append(shortName(n)).append(" non riacceso (").append(e.getClass().getSimpleName()).append(')');
            }
        }
        String before = fixed.length() > 0 || stillOff ? "telecamera originale SPENTA" : "telecamera originale attiva";
        String res;
        boolean error = fixed.indexOf("non riacces") >= 0;
        if (fixed.length() > 0 && !error) res = before + " (" + fixed + ") · riattivata dal launcher";
        else if (error) res = before + " · non riattivabile: " + fixed;
        else if (stillOff) res = before + " · lasciata così: MG4 360 è installata (" + mg4 + ")";
        else res = before;
        note(res + " · " + why + " · ora: " + state(c));
        return !stillOff && !error;
    }

    /** Riga barra.tasto360 solo quando lo stato cambia o il launcher ha fatto qualcosa (niente righe ripetute). */
    private static void note(String txt) {
        int i = txt.indexOf(" · ");
        String key = i > 0 ? txt.substring(0, i) : txt;
        boolean acted = txt.contains("riattivata dal launcher") || txt.contains("non riattivabile");
        if (key.equals(lastLog) && !acted) return;
        lastLog = key;
        Diag.put("barra.tasto360", txt);
    }

    /** Controllo in un thread a parte (avvio, app tolte o cambiate). */
    public static void checkAsync(Context c, String why) {
        Context app = c.getApplicationContext();
        new Thread(() -> check(app, why), "mg4-telecamera").start();
    }

    /** Tasto 360 premuto con MG4 360 come scelta: se dopo 3 s non è davanti, si apre l'originale (onFallback). */
    public static void watchMg4(Context c, String mg4Pkg, Runnable onFallback) {
        Context app = c.getApplicationContext();
        MAIN.postDelayed(() -> {
            String top = StartGuard.topPackage(app);
            if (top != null && top.equals(mg4Pkg)) return;
            Diag.put("barra.tasto360.uso", "MG4 360 non è davanti dopo 3 s (davanti " + (top == null ? "sconosciuto" : top)
                    + "): apro la telecamera originale");
            onFallback.run();
        }, 3000);
    }

    /** Marcia R inserita: dopo 3 s davanti deve esserci una telecamera, altrimenti una riga nel log. */
    public static void afterReverse(Context c) {
        Context app = c.getApplicationContext();
        MAIN.postDelayed(() -> new Thread(() -> {
            VehicleClient v = SelfCheck.vehicle();
            if (v != null && v.last().gear != VehicleClient.GEAR_R) return;   // già uscita dalla R
            String top = StartGuard.topPackage(app);
            String mg4 = Cam360.mg4Package(app);
            boolean cam = top != null && (ORIG.equals(top) || top.equals(mg4) || ReverseReturn.isCamera(top));
            if (cam) return;
            Diag.put("retro.nessunaTelecamera", "marcia R · 3 s dopo la R davanti c'è " + (top == null ? "sconosciuto" : top)
                    + " · MG4 360 " + (mg4 == null ? "assente" : "installata") + " · " + state(app));
            check(app, "nessuna telecamera dopo la R");
        }, "mg4-telecamera").start(), 3000);
    }
}
