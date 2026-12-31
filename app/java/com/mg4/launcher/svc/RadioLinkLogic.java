// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 3): regole del collegamento con MG4 Radio (contratto versione 1), senza Android (per le prove).
 * MG4 Radio è la fonte: con il collegamento attivo il launcher prende da lei stazione, nome, testo, preferite e loghi e
 * le manda i comandi. Senza MG4 Radio, o con il contratto che non risponde, il launcher fa da solo come prima.
 */
public final class RadioLinkLogic {
    private RadioLinkLogic() {}

    public static final String PKG = "com.mg4.radio";
    public static final String META = "mg4.radio_collegamento";
    public static final int CONTRACT = 1;
    public static final String AUTHORITY = "com.mg4.radio.collegamento";
    public static final String PERMISSION = "com.mg4.radio.permission.COLLEGAMENTO";
    public static final String ACTION_CMD = "com.mg4.radio.action.COMANDO";
    public static final String ACTION_RESULT = "com.mg4.radio.action.ESITO";
    public static final String RECEIVER = "com.mg4.radio.Comandi";
    /** Se il provider non risponde entro questo tempo il launcher torna a fare da solo. */
    public static final long TIMEOUT_MS = 5000;
    /**
     * Scelta di Ernesto (28/12): rilettura ogni 30 s (MG4 Radio legge in sottofondo per i 60 s dopo ogni lettura), solo
     * quando la home o la barra mostrano la radio; con un'altra app davanti o la home non visibile, niente letture.
     */
    public static final long REFRESH_MS = 30_000;

    /** Comandi del contratto. */
    public static final String[] COMMANDS = {"play", "pausa", "avanti", "indietro", "cerca_su", "cerca_giu",
            "preferita_succ", "preferita_prec", "sintonizza"};

    public static boolean validCommand(String c) {
        for (String s : COMMANDS) if (s.equals(c)) return true;
        return false;
    }

    /** MG4 Radio dichiara il contratto che il launcher conosce? (meta-data mg4.radio_collegamento) */
    public static boolean contractOk(boolean installed, int meta) {
        return installed && meta == CONTRACT;
    }

    /**
     * Fonte della radio: «MG4 Radio (contratto 1)» oppure «launcher (motivo)».
     *
     * @param failedAt ultima volta in cui il provider non ha risposto (0 = mai), in ms dell'orologio di sistema
     * @param retryAllowed true dopo un cambio di sorgente: si riprova il collegamento
     */
    public static String source(boolean installed, int meta, boolean permission, long failedAt, boolean retryAllowed) {
        if (!installed) return "launcher (MG4 Radio non installata)";
        if (meta != CONTRACT) return "launcher (MG4 Radio senza contratto " + CONTRACT + (meta > 0 ? ", ha il " + meta : "") + ")";
        if (!permission) return "launcher (permesso del collegamento non concesso)";
        if (failedAt > 0 && !retryAllowed) return "launcher (MG4 Radio non ha risposto entro 5 s; si riprova al prossimo cambio di sorgente)";
        return "MG4 Radio (contratto " + CONTRACT + ")";
    }

    public static boolean linked(String source) {
        return source != null && source.startsWith("MG4 Radio");
    }

    /**
     * Rilettura periodica: solo se la radio è a schermo (home visibile con la radio nel riquadro o nella barra) e sono
     * passati 30 s dall'ultima lettura. I cambi arrivano comunque con il ContentObserver.
     */
    public static boolean refreshDue(boolean radioOnScreen, long lastReadAt, long now) {
        return radioOnScreen && (lastReadAt <= 0 || now - lastReadAt >= REFRESH_MS);
    }

    /** Frequenza FM in kHz (es. 101500) → «101,5» come la mostra il launcher (separatore della lingua). */
    public static String freqText(int khz, char decimal) {
        if (khz <= 0) return "";
        int tenth = Math.round(khz / 100f);
        return (tenth / 10) + String.valueOf(decimal) + (tenth % 10);
    }

    /** Il valore della colonna logo è un uri del provider valido? (solo content://com.mg4.radio.collegamento/logo/…) */
    public static boolean logoUri(String u) {
        return u != null && u.startsWith("content://" + AUTHORITY + "/logo/") && u.length() > ("content://" + AUTHORITY + "/logo/").length()
                && !u.contains("..");
    }

    /** Esito di un comando (riuscito / rifiutato / non_pronta) per verifica.collegamentoRadio. */
    public static boolean resultOk(String esito) {
        return "riuscito".equals(esito);
    }
}
