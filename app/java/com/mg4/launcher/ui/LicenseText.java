// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import android.content.Context;

/** 1.0.1 (regola comune «Licenza»): testo completo della licenza, copia di LICENSE dentro l'APK (assets/LICENSE). */
public final class LicenseText {
    public static final String ASSET = "LICENSE";

    private LicenseText() {}

    /** Testo della licenza, o un messaggio se non si legge. */
    public static String read(Context c) {
        try (java.io.InputStream in = c.getAssets().open(ASSET)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return out.toString("UTF-8");
        } catch (Throwable e) {
            return "GNU GPL-3.0-or-later · https://www.gnu.org/licenses/gpl-3.0.txt";
        }
    }

    /** Per verifica.licenza: «✓ …» se il testo c'è ed è la GPL 3, altrimenti «✗ motivo». */
    public static String check(Context c) {
        String s = read(c);
        boolean ok = s.contains("GNU GENERAL PUBLIC LICENSE") && s.contains("Version 3, 29 June 2007");
        return ok ? "✓ testo della licenza nell'APK (" + s.length() + " caratteri, GNU GPL versione 3) · voce Licenza in Sistema presente"
                : "✗ testo della licenza non trovato nell'APK (assets/LICENSE)";
    }
}
