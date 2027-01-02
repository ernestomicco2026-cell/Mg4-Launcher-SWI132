// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 1, regola comune dei 4 launcher): levetta destra del volante, senza Android (per le prove).
 * <p>
 * Problema della 1.0.2 (SWI132 R25, log): i tasti della levetta (1.0.4: 300/299/301) arrivano al launcher con l'avviso SAIC ma l'auto non
 * cambia stazione né brano da sola, e il launcher non li inoltrava («instradamento —»). Regola nuova: il launcher
 * ricorda sorgente e stato, aspetta fino a 500 ms; se l'auto ha già fatto da sola non fa niente, altrimenti esegue lui
 * il comando sulla sorgente in onda. Mai in retromarcia, mai in chiamata, mai con Android Auto / CarPlay.
 * <p>
 * 1.0.4 (punto 1, issue SWI132 #6): nella 1.0.3 i codici 297 e 298 erano letti come avanti/indietro, ma sono la rotella
 * del VOLUME (+ e −): il volume non cambia brano, quindi dopo 500 ms il launcher mandava lui un salto. Tabella giusta,
 * uguale nei 4 launcher (avviso SAIC com.saic.keyevent.hardkey.report / KEY_CODE di SystemUI):
 * 297 / 1 volume + · 298 / 2 volume − (mai della levetta) · 299 / 4 indietro · 300 / 5 avanti · 301 / 3 pressione.
 */
public final class LeverRoute {
    private LeverRoute() {}

    /** Tasti normalizzati della levetta. */
    public static final int NONE = 0, NEXT = 1, PREV = 2, PRESS = 3;
    /** Attesa massima prima di intervenire (l'auto può fare da sola). */
    public static final long WAIT_MS = 500;
    /** Due avvisi dello stesso tasto entro questo tempo sono una sola pressione (avviso SAIC + tasto multimediale). */
    public static final long DUP_MS = 400;
    /** Dopo il comando del launcher, entro questo tempo deve cambiare qualcosa, altrimenti verifica.levetta = ✗. */
    public static final long ANSWER_MS = 1500;
    /** 1.0.5: con la radio si aspetta di più (il cambio di stazione DAB può richiedere più di 1,5 s). */
    public static final long RADIO_ANSWER_MS = 4000;
    /** 1.0.5: ogni quanto si controlla la risposta della radio. */
    public static final long RADIO_STEP_MS = 1000;

    /** 1.0.5: stazione in onda senza il nome: in FM il testo RDS può scorrere, e non è un cambio di stazione. */
    public static String radioToken(boolean dab, int band, int khz, long sid, String title) {
        if (!dab) return "radio:" + band + ":" + khz;
        return "radio:dab:" + (sid != 0 ? Long.toHexString(sid) : title == null ? "" : title);
    }

    /**
     * 1.0.5: la stazione è cambiata per il comando del launcher della pressione di prima, non per l'auto? Con due
     * pressioni ravvicinate il cambio chiesto dalla prima arrivava durante l'attesa della seconda, che si perdeva.
     *
     * @param tokenBefore stazione in onda quando è arrivato questo tasto
     * @param cmdToken stazione in onda quando il launcher ha mandato l'ultimo comando, cmdAt quando (0 = mai)
     */
    public static boolean ownChange(String tokenBefore, long pressedAt, String cmdToken, long cmdAt) {
        return cmdAt > 0 && tokenBefore.equals(cmdToken) && pressedAt - cmdAt < RADIO_ANSWER_MS;
    }

    /** Codici grezzi della levetta nell'avviso SAIC (com.saic.keyevent.hardkey.report), tabella della 1.0.4. */
    public static final int SAIC_NEXT = 300, SAIC_PREV = 299, SAIC_PRESS = 301;
    /** 1.0.4: rotella del volume nell'avviso SAIC. Non sono mai tasti della levetta. */
    public static final int SAIC_VOL_UP = 297, SAIC_VOL_DOWN = 298;

    /** 1.0.4: codice della rotella del volume (avviso SAIC): nessuna azione del launcher. */
    public static boolean volume(int raw) {
        return raw == SAIC_VOL_UP || raw == SAIC_VOL_DOWN;
    }

    /** 1.0.4: codici in uso, per verifica.levetta. */
    public static String codes() {
        return "avanti " + SAIC_NEXT + ", indietro " + SAIC_PREV + ", pressione " + SAIC_PRESS + " (volume " + SAIC_VOL_UP + "/" + SAIC_VOL_DOWN + " ignorati)";
    }

    /**
     * Tasto della levetta dal codice grezzo.
     *
     * @param saic true se è arrivato con l'avviso SAIC, false se come tasto multimediale di Android
     * @param learnedNext codice imparato dal passo guidato per AVANTI sulla stessa via (Integer.MIN_VALUE = nessuno)
     */
    public static int key(boolean saic, int raw, int learnedNext, int learnedPrev) {
        if (saic && volume(raw)) return NONE;   // 1.0.4: la rotella del volume non è mai avanti/indietro, anche se imparata
        if (raw != Integer.MIN_VALUE && raw == learnedNext) return NEXT;
        if (raw != Integer.MIN_VALUE && raw == learnedPrev) return PREV;
        if (saic) {
            if (raw == SAIC_NEXT) return NEXT;
            if (raw == SAIC_PREV) return PREV;
            if (raw == SAIC_PRESS) return PRESS;
            return NONE;
        }
        switch (raw) {
            case 87: return NEXT;     // KEYCODE_MEDIA_NEXT
            case 88: return PREV;     // KEYCODE_MEDIA_PREVIOUS
            case 85:                  // KEYCODE_MEDIA_PLAY_PAUSE
            case 79:                  // KEYCODE_HEADSETHOOK
            case 126:                 // KEYCODE_MEDIA_PLAY
            case 127: return PRESS;   // KEYCODE_MEDIA_PAUSE
            default: return NONE;
        }
    }

    public static String keyName(int k) {
        return k == NEXT ? "avanti" : k == PREV ? "indietro" : k == PRESS ? "pressione" : "nessuno";
    }

    /** Doppio avviso dello stesso tasto (stessa pressione arrivata da due strade). */
    public static boolean duplicate(int lastKey, long lastAt, int key, long now) {
        return key == lastKey && lastAt > 0 && now - lastAt >= 0 && now - lastAt < DUP_MS;
    }

    /** Tipo di sorgente in onda, per la regola. */
    public static final int S_RADIO = 1, S_SESSION = 2, S_PROJECTION = 3, S_NONE = 0;

    /** Motivo per non fare niente (null = si può procedere). Ordine: chiamata, retromarcia, AA/CarPlay. */
    public static String ignored(boolean call, boolean reverse, int sourceKind) {
        if (call) return "chiamata";
        if (reverse) return "R";
        if (sourceKind == S_PROJECTION) return "AA-CarPlay";
        if (sourceKind == S_NONE) return "nessuna sorgente";
        return null;
    }

    /**
     * L'auto ha già fatto da sola? Per avanti/indietro conta il cambio di stazione o di brano; per la pressione il
     * cambio di riproduzione (suona ↔ pausa).
     */
    public static boolean carDid(int key, String tokenBefore, boolean playingBefore, String tokenAfter, boolean playingAfter) {
        if (key == PRESS) return playingBefore != playingAfter;
        String a = tokenBefore == null ? "" : tokenBefore, b = tokenAfter == null ? "" : tokenAfter;
        return !a.equals(b);
    }

    /** Azioni del launcher. */
    public static final int A_NOTHING = 0, A_LINK = 1, A_FAV = 2, A_RADIO_SKIP = 3, A_RADIO_PLAY = 4, A_SESSION_SKIP = 5, A_SESSION_PLAY = 6;

    /**
     * Cosa fa il launcher quando l'auto non ha fatto niente.
     * RADIO: con MG4 Radio collegata il comando va a lei; altrimenti avanti/indietro = preferite se ci sono, altrimenti
     * elenco delle stazioni (salto della sessione radio, come i tasti della home); pressione = tasto play della home.
     * USB, Bluetooth, app in riproduzione: sessione media in onda.
     */
    public static int action(int key, int sourceKind, boolean radioLink, int favorites) {
        if (key == NONE) return A_NOTHING;
        if (sourceKind == S_RADIO) {
            if (radioLink) return A_LINK;
            if (key == PRESS) return A_RADIO_PLAY;
            return favorites > 0 ? A_FAV : A_RADIO_SKIP;
        }
        if (sourceKind == S_SESSION) return key == PRESS ? A_SESSION_PLAY : A_SESSION_SKIP;
        return A_NOTHING;
    }

    /** Comando del contratto MG4 Radio per il tasto (play/pausa secondo lo stato attuale). */
    public static String linkCommand(int key, boolean playing) {
        if (key == NEXT) return "avanti";
        if (key == PREV) return "indietro";
        if (key == PRESS) return playing ? "pausa" : "play";
        return "";
    }

    /** Testo dell'instradamento per il log (mai «—»). */
    public static String route(int action, String detail) {
        String d = detail == null || detail.isEmpty() ? "" : " " + detail;
        switch (action) {
            case A_LINK: return "launcher → MG4 Radio" + d;
            case A_FAV: return "launcher → radio (preferite)" + d;
            case A_RADIO_SKIP: return "launcher → radio (elenco stazioni)" + d;
            case A_RADIO_PLAY: return "launcher → radio (play/pausa)" + d;
            case A_SESSION_SKIP:
            case A_SESSION_PLAY: return "launcher → sessione" + d;
            default: return "ignorato" + d;
        }
    }
}
