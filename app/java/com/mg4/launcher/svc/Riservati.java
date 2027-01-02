// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 1.0.5 (protezione dei log): l'unica funzione che nasconde i dati riservati in tutto quello che esce dal launcher (valori,
 * eventi, registro dei crash delle altre app, rapporti). Senza Android, per le prove.
 * <p>
 * Nasconde il valore dei campi avnid, token, uid, sign, aesKey, imsi, iccid, imei e vin (anche accessToken, app_sign,
 * avn_id…), cioè il nome del campo seguito da «=» o «:», e i numeri di 15 cifre o più. Il confronto è sul nome intero del
 * campo, diviso in parole: «assign», «guida», «Vincolo», «VINTAGE» restano.
 * <p>
 * Restano anche, perché servono a capire i crash e non dicono niente di nessuno (visti nei log veri):
 * «token=Token{…» (finestra di Android), «uid = 1000» (numero di programma di Android), gli indirizzi e i registri di
 * memoria a 16 cifre dei crash nativi, i decimali lunghi e i numeri limite a 64 bit («Davey!», «FORTIFY»).
 */
public final class Riservati {
    public static final String NASCOSTO = "<nascosto>";

    /** nome del campo, virgolette (anche \"), «=» o «:», poi il valore. */
    private static final Pattern CAMPO = Pattern.compile(
            "(?<![A-Za-z0-9_])([A-Za-z][A-Za-z0-9_-]{1,40})(\\\\?[\"'])?[ \\t]{0,3}[=:][ \\t]{0,3}");
    private static final Pattern NUMERO = Pattern.compile("(?<![0-9])[0-9]{15,}(?![0-9])");
    private static final Pattern PAROLE = Pattern.compile("[_-]+|(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");
    private static final Pattern FINESTRA = Pattern.compile("Token\\{[0-9a-f]+[ }]");
    private static final String MAX_LONG = "9223372036854775807", MENO_UNO = "184467440737095";   // -1… a 64 bit senza segno

    private static long nascosti;

    private Riservati() {}

    public static synchronized long nascosti() {
        return nascosti;
    }

    private static synchronized void conta(int n) {
        nascosti += n;
    }

    /** Testo senza dati riservati (lo stesso oggetto se non c'è niente da nascondere). */
    public static String pulisci(String t) {
        if (t == null || t.isEmpty()) return t;
        int[] n = new int[1];
        String out = numeri(campi(t, n), n);
        if (n[0] > 0) conta(n[0]);
        return out;
    }

    private static String campi(String t, int[] n) {
        if (t.indexOf('=') < 0 && t.indexOf(':') < 0) return t;
        Matcher m = CAMPO.matcher(t);
        StringBuilder sb = null;
        int from = 0, pos = 0;
        while (m.find(pos)) {
            pos = m.end();
            if (!riservato(m.group(1))) {
                pos = m.end(1);   // il valore può contenere un altro campo («msg: token=…»)
                continue;
            }
            int a = m.end(), b = fine(t, a);
            String v = t.substring(a, b);
            if (innocuo(m.group(1), v, t, a)) continue;
            if (sb == null) sb = new StringBuilder(t.length());
            sb.append(t, from, a).append(NASCOSTO);
            from = b;
            pos = b;
            n[0]++;
        }
        return sb == null ? t : sb.append(t, from, t.length()).toString();
    }

    /** Fine del valore: virgolette di chiusura, parentesi chiusa o, senza virgolette, il primo separatore. */
    private static int fine(String t, int a) {
        int len = t.length(), i = a;
        if (i >= len) return a;
        boolean esc = t.charAt(i) == '\\' && i + 1 < len;
        char q = t.charAt(esc ? i + 1 : i);
        if (q == '"' || q == '\'') {
            for (i += esc ? 2 : 1; i < len && t.charAt(i) != '\n'; i++) {
                if (t.charAt(i) != q) continue;
                if (!esc && t.charAt(i - 1) == '\\') continue;
                return i + 1;
            }
            return i;
        }
        if (q == '{' || q == '[') {   // elenco o oggetto: via fino a fine riga
            int e = t.indexOf('\n', i);
            return e < 0 ? len : e;
        }
        if (t.regionMatches(true, i, "Bearer ", 0, 7)) i += 7;
        while (i < len && " \t\r\n,;&)}]|\"'".indexOf(t.charAt(i)) < 0) i++;
        return i;
    }

    static boolean riservato(String campo) {
        String s = campo.toLowerCase(Locale.ROOT);
        if (s.contains("imsi") || s.contains("iccid") || s.contains("avnid") || s.contains("avn_id") || s.contains("aeskey")
                || s.contains("aes_key")) return true;
        String[] p = PAROLE.split(campo);
        for (String w : p) if (w.equalsIgnoreCase("imei") || w.equalsIgnoreCase("vin")) return true;
        String last = p[p.length - 1].toLowerCase(Locale.ROOT);
        return last.equals("token") || last.equals("uid") || last.equals("sign") || s.endsWith("accesstoken");
    }

    private static boolean innocuo(String campo, String v, String t, int a) {
        if (v.isEmpty() || v.equals("null") || v.equals("\"\"") || v.startsWith(NASCOSTO)) return true;
        String c = campo.toLowerCase(Locale.ROOT);
        if (c.endsWith("token")) return FINESTRA.matcher(t).region(a, t.length()).lookingAt();
        return c.equals("uid") && uidAndroid(v);
    }

    /** Numero di programma di Android: utente × 100000 + 1000…19999 (o 0, 2000, 99000…); mai un codice di un servizio MG. */
    private static boolean uidAndroid(String v) {
        if (v.length() > 7) return false;
        for (int i = 0; i < v.length(); i++) if (v.charAt(i) < '0' || v.charAt(i) > '9') return false;
        int n = Integer.parseInt(v), appId = n % 100_000;
        return n < 2_100_000 && (n == 0 || appId >= 1000 && appId < 20_000 || appId >= 99_000);
    }

    private static String numeri(String t, int[] n) {
        Matcher m = NUMERO.matcher(t);
        StringBuilder sb = null;
        int from = 0;
        while (m.find()) {
            int a = m.start(), b = m.end();
            if (tecnico(t, a, b)) continue;
            if (sb == null) sb = new StringBuilder(t.length());
            sb.append(t, from, a).append(NASCOSTO);
            from = b;
            n[0]++;
        }
        return sb == null ? t : sb.append(t, from, t.length()).toString();
    }

    private static boolean tecnico(String t, int a, int b) {
        int len = b - a;
        if (t.startsWith("0000", a)) return true;                                        // indirizzo di memoria
        if (len == 19 && t.startsWith(MAX_LONG, a) || len == 20 && t.startsWith(MENO_UNO, a)) return true;
        if (a >= 2 && t.charAt(a - 1) == '.' && Character.isDigit(t.charAt(a - 2))) return true;   // decimali
        if (a >= 2 && t.charAt(a - 1) == 'x' && t.charAt(a - 2) == '0') return true;     // 0x…
        if (esadecimale(t, a - 1) || esadecimale(t, b)) return true;                      // pezzo di un numero esadecimale
        if (len != 16) return false;
        int r = t.lastIndexOf('\n', a) + 1, tag = t.indexOf("/DEBUG", r);                 // registri dei crash nativi
        return tag >= 0 && tag < a;
    }

    /** Lettera a-f minuscola attaccata al numero: registri e indirizzi dei crash («feff75626…»). */
    private static boolean esadecimale(String t, int i) {
        return i >= 0 && i < t.length() && t.charAt(i) >= 'a' && t.charAt(i) <= 'f';
    }

    /** Come pulisci, per un file da mandare (UTF-8): gli stessi byte se non c'è niente da nascondere. */
    public static byte[] pulisci(byte[] b) {
        if (b == null || b.length == 0) return b;
        String t = new String(b, java.nio.charset.StandardCharsets.UTF_8), p = pulisci(t);
        return p.equals(t) ? b : p.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
}
