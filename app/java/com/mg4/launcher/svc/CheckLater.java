// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * 1.0.3 (punto 2): righe di verifica che si scrivono solo quando la condizione è pronta (radio in onda, orologio giusto).
 * Se entro 2 minuti dall'avvio del launcher non lo diventa, la riga dice «non controllato» (regole in {@link CheckGate}).
 */
public final class CheckLater {
    private CheckLater() {}

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final java.util.Map<String, String> pending = new java.util.HashMap<>();
    private static final java.util.Set<String> written = new java.util.HashSet<>();

    private static long sinceStart() {
        try {
            return SystemClock.uptimeMillis() - android.os.Process.getStartUptimeMillis();
        } catch (Throwable e) {
            return CheckGate.LIMIT_MS;
        }
    }

    /**
     * @param ready la condizione è pronta (si scrive value)
     * @param whyNot cosa manca, per la riga «non controllato»
     */
    public static synchronized void put(String key, boolean ready, String value, String whyNot) {
        int d = CheckGate.decide(ready, sinceStart());
        if (d == CheckGate.CHECK) {
            written.add(key);
            pending.remove(key);
            Diag.put(key, value);
            return;
        }
        if (written.contains(key)) return;   // già controllato in questo avvio: la riga buona resta
        if (d == CheckGate.SKIP) {
            Diag.put(key, CheckGate.notChecked(whyNot));
            written.add(key);
            return;
        }
        boolean first = !pending.containsKey(key);
        pending.put(key, whyNot);
        if (first) H.postDelayed(() -> expire(key), Math.max(1000, CheckGate.LIMIT_MS - sinceStart() + 500));
    }

    private static synchronized void expire(String key) {
        String why = pending.remove(key);
        if (why == null || written.contains(key)) return;
        written.add(key);
        Diag.put(key, CheckGate.notChecked(why));
    }

    public static boolean clockOk() {
        return CheckGate.clockOk(System.currentTimeMillis());
    }
}
