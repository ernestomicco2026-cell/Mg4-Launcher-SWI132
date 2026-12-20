// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.view.Display;

/**
 * 0.6.2 (dalla SWI68 1.4.1, punto 7): sulla SWI132 non c'è il modulo nel quadro della SWI68 (finestra 260×260). Qui
 * restano solo le letture che servono allo studio del quadro (ClusterStudy): schermo 1, app del quadro, pagina mostrata.
 * Nessuna finestra, nessun comando, nessuna scrittura.
 * <p>La proprietà IPK_CLUSTER_TAB_BTN_STS è quella del firmware SWI68 R69: sulla SWI132 (R43) va verificata con lo
 * studio; se non si legge, il log lo dice («non leggibile»).
 */
public final class ClusterModule {
    public static final String CLUSTER_PKG = "com.saicmotor.hmi.clusterprojection";
    public static final int IPK_CLUSTER_TAB_BTN_STS = 557873944;
    private static volatile String tabHow = "";
    private static Object vendorMgr;
    private static boolean vendorTried;

    private ClusterModule() {}

    /** Schermo 1 presente (null se no). */
    static Display display(Context c) {
        try {
            android.hardware.display.DisplayManager dm = (android.hardware.display.DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE);
            return dm == null ? null : dm.getDisplay(1);
        } catch (Throwable e) {
            return null;
        }
    }

    static boolean clusterAppInstalled(Context c) {
        try {
            c.getPackageManager().getPackageInfo(CLUSTER_PKG, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Pagina del quadro adesso e come è stata letta, solo lettura. */
    static Object[] tabNow() {
        int t = readTab();
        return new Object[]{t, tabHow};
    }

    /** Pagina del quadro: CarService (proprietà), altrimenti CarVendorInstrumentClusterManager come l'app del quadro. */
    private static synchronized int readTab() {
        CarProps p = VehicleClient.carProps();
        if (p != null && p.ready()) {
            int v = p.getIntQuiet(IPK_CLUSTER_TAB_BTN_STS);
            if (v != Integer.MIN_VALUE) {
                tabHow = "proprietà del CarService";
                return v;
            }
            try {
                if (vendorMgr == null && !vendorTried) {
                    vendorTried = true;
                    vendorMgr = p.carManager("vendor_instrument_cluster");
                }
                if (vendorMgr != null) {
                    Object r = vendorMgr.getClass().getMethod("getGlobalProperty", Class.class, int.class).invoke(vendorMgr, Integer.class, IPK_CLUSTER_TAB_BTN_STS);
                    if (r instanceof Integer) {
                        tabHow = "CarVendorInstrumentClusterManager";
                        return (Integer) r;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        tabHow = "non leggibile";
        return Integer.MIN_VALUE;
    }

    static String tabName(int t) {
        switch (t) {
            case 0: return "computer di bordo";
            case 1: return "navigazione";
            case 2: return "media";
            case 3: return "telefono";
            case 4: return "avvisi";
            case 5: return "impostazioni";
            case 6: return "sicurezza attiva";
            default: return t == Integer.MIN_VALUE ? "non letta" : String.valueOf(t);
        }
    }
}
