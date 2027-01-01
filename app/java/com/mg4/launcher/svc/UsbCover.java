// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.4 (punto 7, issue SWI132 #7): regole della copertina della musica USB, senza Android (per le prove).
 * <p>
 * Fino alla 1.0.3 la copertina si leggeva solo per il Bluetooth. Ora per USB 1 e USB 2 si cerca, sulla sola sessione
 * media della USB, nello stesso ordine di CarPlay/Android Auto: ALBUM_ART, ART, DISPLAY_ICON, icona della descrizione,
 * indirizzi *_URI (solo locali: content://, file://, android.resource://, mai internet), poi l'immagine della voce in
 * onda nella coda. I file della chiavetta non si aprono mai. Si tiene solo l'immagine del brano in onda, ridotta.
 */
public final class UsbCover {
    private UsbCover() {}

    /** Lato massimo dell'immagine tenuta (il riquadro Media la mostra più piccola). */
    public static final int MAX_SIDE = 512;
    /** Oltre questo lato (o con misure non valide) l'immagine si scarta: resta l'icona. */
    public static final int HUGE_SIDE = 8192;

    /** Tipo di indirizzo, per il log (mai il percorso). */
    public static String uriKind(String u) {
        if (u == null || u.trim().isEmpty()) return "vuoto";
        String l = u.trim().toLowerCase(java.util.Locale.ROOT);
        if (l.startsWith("content://") || l.startsWith("file://") || l.startsWith("android.resource://")) return "locale";
        if (l.startsWith("http://") || l.startsWith("https://") || l.startsWith("ftp://")) return "internet";
        return "altro";
    }

    /** Si può provare a leggere l'indirizzo? Solo locale. */
    public static boolean readable(String u) {
        return "locale".equals(uriKind(u));
    }

    /** Immagine usabile: misure valide e non enorme. */
    public static boolean usable(int w, int h) {
        return w > 0 && h > 0 && w <= HUGE_SIDE && h <= HUGE_SIDE;
    }

    /** Misura ridotta (lato massimo MAX_SIDE, proporzioni mantenute). */
    public static int[] scaled(int w, int h) {
        if (w <= MAX_SIDE && h <= MAX_SIDE) return new int[]{w, h};
        float f = MAX_SIDE / (float) Math.max(w, h);
        return new int[]{Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f))};
    }

    /** Chiave del brano in onda: cambia al cambio di brano (così la copertina vecchia sparisce subito). */
    public static String trackKey(int source, long queueId, String title, String album, long durationMs) {
        return source + "|" + queueId + "|" + (title == null ? "" : title) + "|" + (album == null ? "" : album) + "|" + durationMs;
    }
}
