// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.5 (punto 2): quale freccia disegnare sulla figura dell'auto, senza Android (per le prove). Un solo filo (schermata).
 * <p>
 * Fonti: l'avviso della leva ({@link LevaFrecce}); in P anche la lettura di sempre (ogni 2 s); in marcia, solo se
 * l'avviso non c'è o in questo collegamento non è mai arrivato, la proprietà di sistema dell'AVM (ogni 500 ms, auto con la
 * 360 originale). In P, se avviso e lettura non sono d'accordo, vale il più recente. Niente resta acceso: senza una fonte
 * viva, con la voce spenta o con la home non davanti il valore è 0.
 */
public final class FrecceRegola {
    /** In P: una lettura più vecchia di così non conta (il giro è ogni 2 s). */
    public static final long READ_MS = 5_000;
    /** In marcia: una lettura dell'AVM più vecchia di così non conta. */
    public static final long AVM_MS = 1_500, AVM_EVERY_MS = 500;

    private boolean active, linked;
    private int event = -1, read = -1, avm = -1;
    private long eventAt, readAt, avmAt;
    private int lastMoving;
    private int arrived, drawn, hidden, missed;
    private boolean avmUsed;

    /** Voce accesa e home davanti. Spegnendo si dimentica tutto: al ritorno si riparte dal valore giusto. */
    public void active(boolean on) {
        if (on == active) return;
        active = on;
        event = read = avm = -1;
        linked = avmUsed = false;
        lastMoving = 0;
    }

    public boolean isActive() {
        return active;
    }

    public void event(int v, long now) {
        if (!active || v < 0 || v > 3) return;
        linked = true;
        event = v;
        eventAt = now;
    }

    /** Collegamento perso: l'ultima posizione non vale più. */
    public void lost() {
        linked = false;
        event = -1;
    }

    /** Lettura di sempre, in P. at = ora in cui è cominciata; v = -1 non letta. */
    public void read(int v, long at) {
        if (!active) return;
        read = v;
        readAt = at;
    }

    /** L'AVM serve adesso? Solo in marcia, attiva e senza avvisi arrivati. */
    public boolean wantsAvm(boolean parked) {
        return active && !parked && !(linked && event >= 0);
    }

    /** Proprietà dell'AVM; v = -1 se l'auto non ce l'ha. */
    public void avm(int v, long now) {
        if (!active) return;
        avm = v;
        avmAt = now;
        if (v >= 0) avmUsed = true;
    }

    /** Freccia da disegnare: 0 niente, 1 sinistra, 2 destra, 3 quattro frecce. */
    public int value(boolean parked, long now) {
        if (!active) return 0;
        boolean ev = linked && event >= 0;
        if (parked) {
            boolean rd = read >= 0 && now - readAt <= READ_MS;
            if (ev && rd) return eventAt >= readAt ? event : read;
            return ev ? event : rd ? read : 0;
        }
        if (ev) return event;
        return avm > 0 && now - avmAt <= AVM_MS ? avm : 0;
    }

    public String source() {
        return linked && event >= 0 ? "avviso" : avmUsed ? "AVM" : "nessuna";
    }

    /**
     * Conteggi per verifica.frecceFigura, dopo ogni disegno. wanted = valore da disegnare, shown = quello che la figura ha
     * davvero, visible = la figura è sullo schermo (può essere nascosta dal grafico, da un widget o dalla pagina delle app).
     */
    public void drawn(boolean parked, int wanted, int shown, boolean visible) {
        if (parked || !active) {
            lastMoving = 0;
            return;
        }
        if (wanted > 0 && wanted != lastMoving) {
            arrived++;
            if (!visible) hidden++;
            else if (shown == wanted) drawn++;
            else missed++;
        }
        lastMoving = wanted;
    }

    /** «✓», «·» (nessuna freccia in marcia finora) o «✗» (arrivata con la figura visibile e non disegnata). */
    public String mark() {
        return missed > 0 ? "✗" : arrived == 0 ? "·" : "✓";
    }

    public String report() {
        return mark() + " fonte " + source() + " · frecce arrivate in marcia " + arrived + " · disegnate " + drawn
                + (hidden > 0 ? " · figura non sullo schermo " + hidden : "") + (missed > 0 ? " · NON disegnate " + missed : "");
    }
}
