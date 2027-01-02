// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 1.0.5 (punto 2, sul modello di LevaFrecce della SWI68): posizione della leva delle frecce come AVVISO dell'auto. Fonte:
 * gestore «lamp» del CarService (CarLampManager, c'è nel firmware R43), proprietà DIRCN_IND_LAMP 0x21409326, la stessa che
 * il launcher legge già in P. Valori come {@link TurnSignal}: 0 spenta, 1 sinistra, 2 destra, 3 quattro frecce.
 * <p>
 * Possono ascoltare in più (figura dell'auto, telecamera delle frecce): il collegamento è uno solo, si apre con il primo
 * e si lascia quando smette l'ultimo. Tutto il dialogo con il CarService passa da un filo suo («mg4-leva»); chi ascolta
 * riceve sul filo della schermata. Ogni apertura ha un numero («giro»): una risposta arrivata tardi si scarta.
 */
public final class LevaFrecce {
    public static final int PROPRIETA_LEVA = VehicleClient.DIRCN_IND_LAMP;

    /** Chi vuole sapere della leva (filo della schermata). */
    public interface Ascolto {
        void leva(int stato);

        /** Collegamento perso: la posizione della leva non si sa più. */
        void persa();
    }

    private static final Handler SCHERMO = new Handler(Looper.getMainLooper());
    private static Handler lavoro;
    private static final Set<Ascolto> chi = new LinkedHashSet<>();   // toccato solo con il lucchetto su «chi»
    private static volatile int giro;
    private static volatile boolean collegata;
    // solo sul filo «mg4-leva»
    private static Object auto, gestore, richiamo;
    private static Class<?> tipoRichiamo;

    private LevaFrecce() {}

    private static synchronized Handler lavoro() {
        if (lavoro == null) {
            HandlerThread t = new HandlerThread("mg4-leva");
            t.setDaemon(true);
            t.start();
            lavoro = new Handler(t.getLooper());
        }
        return lavoro;
    }

    /** Inizia ad ascoltare. Chi ascolta già non si aggiunge due volte; il collegamento resta uno. */
    public static void ascolta(Context c, Ascolto a) {
        Context app = c.getApplicationContext();
        synchronized (chi) {
            chi.add(a);
        }
        lavoro().post(() -> {
            if (auto != null || ascoltatori() == 0) return;
            apri(app, ++giro);
        });
    }

    /** Questo ascoltatore smette; il CarService si lascia solo se non ascolta più nessuno. */
    public static void smetti(Ascolto a) {
        synchronized (chi) {
            if (!chi.remove(a)) return;
        }
        lavoro().post(() -> {
            if (ascoltatori() > 0) return;   // un altro ascolta ancora (o ha ricominciato nel frattempo)
            giro++;
            chiudi();
        });
    }

    /** true se gli avvisi della leva sono registrati. */
    public static boolean inAscolto() {
        return collegata;
    }

    static int ascoltatori() {
        synchronized (chi) {
            return chi.size();
        }
    }

    private static void avvisa(int mio, Integer stato) {
        SCHERMO.post(() -> {
            if (mio != giro) return;
            Ascolto[] tutti;
            synchronized (chi) {
                tutti = chi.toArray(new Ascolto[0]);
            }
            for (Ascolto a : tutti) {
                if (stato == null) a.persa();
                else a.leva(stato);
            }
        });
    }

    // ---- filo «mg4-leva» --------------------------------------------------------------------------------------------

    private static void apri(Context app, int mio) {
        try {
            Class<?> tipoAuto = Class.forName("android.car.Car");
            ServiceConnection sc = new ServiceConnection() {
                @Override
                public void onServiceConnected(ComponentName n, IBinder b) {
                    lavoro().post(() -> {
                        if (mio == giro) registra(mio);
                    });
                }

                @Override
                public void onServiceDisconnected(ComponentName n) {
                    lavoro().post(() -> {
                        if (mio != giro) return;
                        collegata = false;
                        gestore = richiamo = null;
                        Diag.put("indicatore.eventi", "CarService perso: avvisi della leva fermi finché non torna");
                        avvisa(mio, null);
                    });
                }
            };
            Object a = metodo(tipoAuto, "createCar", Context.class, ServiceConnection.class).invoke(null, app, sc);
            if (a == null) throw new IllegalStateException("CarService assente");
            auto = a;
            metodo(tipoAuto, "connect").invoke(a);
        } catch (Throwable e) {
            auto = null;
            Diag.put("indicatore.eventi", "avvisi della leva non disponibili (" + motivo(e) + ")");
        }
    }

    private static void registra(int mio) {
        if (auto == null || collegata) return;
        try {
            Object g = metodo(auto.getClass(), "getCarManager", String.class).invoke(auto, "lamp");
            if (g == null) throw new IllegalStateException("gestore lamp assente");
            Class<?> tipo = Class.forName("android.car.hardware.CarLampManager$CarLampEventCallback");
            Object r = Proxy.newProxyInstance(tipo.getClassLoader(), new Class<?>[]{tipo}, (self, m, args) -> {
                switch (m.getName()) {
                    case "onChangeEvent":
                        if (args != null && args.length > 0) leggiEvento(mio, args[0]);
                        return null;
                    case "hashCode":
                        return System.identityHashCode(self);
                    case "equals":
                        return args != null && args.length == 1 && args[0] == self;
                    case "toString":
                        return "leva frecce MG4";
                    default:
                        return null;
                }
            });
            // prima della registrazione: il CarService può mandare subito il valore di adesso
            collegata = true;
            metodo(g.getClass(), "registerCallback", tipo).invoke(g, r);
            gestore = g;
            richiamo = r;
            tipoRichiamo = tipo;
            Diag.put("indicatore.eventi", "avvisi della leva attivi (CarLampManager, proprietà 0x" + Integer.toHexString(PROPRIETA_LEVA) + ")");
        } catch (Throwable e) {
            collegata = false;
            Diag.put("indicatore.eventi", "registrazione non riuscita (" + motivo(e) + ")");
        }
    }

    /** Avviso del CarService (CarPropertyValue): si tiene solo la leva, e solo un numero da 0 a 3. */
    private static void leggiEvento(int mio, Object valore) {
        if (valore == null || mio != giro) return;
        try {
            Object id = metodo(valore.getClass(), "getPropertyId").invoke(valore);
            if (!(id instanceof Integer) || (Integer) id != PROPRIETA_LEVA) return;
            Object v = metodo(valore.getClass(), "getValue").invoke(valore);
            if (v instanceof Integer && (Integer) v >= TurnSignal.OFF && (Integer) v <= TurnSignal.HAZARD) avvisa(mio, (Integer) v);
        } catch (Throwable ignored) {
            // avviso illeggibile: si aspetta il prossimo
        }
    }

    private static void chiudi() {
        collegata = false;
        if (gestore != null && richiamo != null && tipoRichiamo != null) {
            try {
                metodo(gestore.getClass(), "unregisterCallback", tipoRichiamo).invoke(gestore, richiamo);
            } catch (Throwable ignored) {
            }
        }
        if (auto != null) {
            try {
                metodo(auto.getClass(), "disconnect").invoke(auto);
            } catch (Throwable ignored) {
            }
        }
        auto = gestore = richiamo = null;
        tipoRichiamo = null;
    }

    private static Method metodo(Class<?> c, String nome, Class<?>... tipi) throws NoSuchMethodException {
        return c.getMethod(nome, tipi);
    }

    private static String motivo(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && t instanceof java.lang.reflect.InvocationTargetException) t = t.getCause();
        String m = t.getMessage();
        if (m != null && m.length() > 60) m = m.substring(0, 60);
        return t.getClass().getSimpleName() + (m == null ? "" : ": " + m);
    }
}
