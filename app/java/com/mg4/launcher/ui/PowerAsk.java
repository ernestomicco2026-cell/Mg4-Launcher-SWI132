// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

import com.mg4.launcher.svc.Diag;
import com.mg4.launcher.svc.EdgeGestures;
import com.mg4.launcher.svc.SelfCheck;
import com.mg4.launcher.svc.SystemPanels;
import com.mg4.launcher.svc.VehicleClient;

/**
 * 1.0.5 (punto 4): finestra per la conferma di «Spegni la vettura» chiesta dalla tendina, che può essere sopra un'altra
 * app. Dentro c'è la conferma di sempre ({@link PowerOff#ask}): qui non c'è nessun comando. Si toglie da sola quando la
 * conferma o l'avviso spariscono; subito con telecamera, retromarcia o chiamata (EdgeGestures).
 */
public final class PowerAsk {
    /** Dopo la conferma la finestra resta, vuota e senza prendere tocchi, per l'eventuale avviso «non riuscito». */
    private static final long LINGER_MS = 6_000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static FrameLayout root;
    private static AccessibilityService owner;
    private static final Runnable END = () -> close("finita");

    private PowerAsk() {}

    public static boolean isOpen() {
        return root != null;
    }

    static void open(AccessibilityService svc) {
        if (root != null) {
            if (root.getChildCount() > 0) return;   // conferma già sullo schermo: una sola
            close("nuova richiesta");
        }
        String no = EdgeGestures.blockedNow(svc);
        if (no != null) {
            Diag.put("tendina.riquadro", "spegni la vettura → conferma non mostrata: " + no);
            return;
        }
        VehicleClient v = SelfCheck.vehicle();
        if (v == null) {
            Diag.put("tendina.riquadro", "spegni la vettura → servizio dell'auto non collegato");
            return;
        }
        Context c = svc.getApplicationContext();
        Theme t = Theme.current(c, new Prefs(c));
        FrameLayout r = new FrameLayout(svc);
        r.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override
            public void onChildViewAdded(View parent, View child) {
                MAIN.removeCallbacks(END);
                if (root == r) touchable(true);
            }

            @Override
            public void onChildViewRemoved(View parent, View child) {
                if (root != r || r.getChildCount() > 0) return;
                touchable(false);
                MAIN.removeCallbacks(END);
                MAIN.postDelayed(END, LINGER_MS);
            }
        });
        r.setSystemUiVisibility(SystemPanels.IMMERSIVE);
        try {
            ((WindowManager) svc.getSystemService(Context.WINDOW_SERVICE)).addView(r, params(true));
        } catch (Throwable e) {
            Diag.put("tendina.riquadro", "spegni la vettura → finestra non aperta: " + e.getClass().getSimpleName());
            return;
        }
        root = r;
        owner = svc;
        boolean asked = PowerOff.ask(r, t, v);
        Diag.put("tendina.riquadro", "spegni la vettura → " + (asked ? "conferma mostrata" : "non in P"));
        EdgeGestures.refresh(c);   // ricontrollo di telecamera e chiamata finché è aperta
    }

    private static WindowManager.LayoutParams params(boolean touch) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | (touch ? 0 : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE), PixelFormat.TRANSLUCENT);
        lp.systemUiVisibility = SystemPanels.IMMERSIVE;   // come la tendina: le barre di sistema non ricompaiono
        return lp;
    }

    private static void touchable(boolean on) {
        try {
            ((WindowManager) owner.getSystemService(Context.WINDOW_SERVICE)).updateViewLayout(root, params(on));
        } catch (Throwable ignored) {
        }
    }

    /** Toglie la finestra (telecamera, chiamata, servizio riavviato, conferma finita). Annulla: nessun comando parte. */
    public static void close(String why) {
        FrameLayout r = root;
        AccessibilityService svc = owner;
        if (r == null) return;
        MAIN.removeCallbacks(END);
        boolean pending = r.getChildCount() > 0;
        root = null;
        owner = null;
        try {
            ((WindowManager) svc.getSystemService(Context.WINDOW_SERVICE)).removeView(r);
        } catch (Throwable ignored) {
        }
        if (pending) Diag.put("tendina.riquadro", "spegni la vettura → conferma tolta: " + why);
    }
}
