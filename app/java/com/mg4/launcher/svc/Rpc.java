// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

/**
 * Chiamate binder "a mano" verso i servizi SAIC: stesso protocollo dei proxy AIDL generati
 * (interface token + argomenti, poi readException + risultato), senza dipendere dalle loro classi.
 */
public final class Rpc {
    private Rpc() {}

    /** Scrive gli argomenti della chiamata nel parcel. */
    public interface Args {
        void write(Parcel p);
    }

    /** Legge il risultato dal parcel di risposta. */
    public interface Reader<T> {
        T read(Parcel p);
    }

    public static final Args NONE = p -> {};

    public static <T> T call(IBinder b, String descriptor, int code, Args args, Reader<T> reader)
            throws RemoteException {
        if (b == null) throw new RemoteException("binder non disponibile");
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        // 0.4.2 (SWI68 1.2.3): nella scatola nera le chiamate al servizio radio e i comandi ai servizi dell'auto
        // (servizi carapi senza risposta da leggere = comandi; le letture no), con codice, esito e millisecondi
        String box = RADIO.equals(descriptor) ? "radio" : reader == null && descriptor.startsWith(CARAPI) ? shortName(descriptor) : null;
        long t0 = box != null ? android.os.SystemClock.uptimeMillis() : 0;
        boolean ok = false;
        try {
            data.writeInterfaceToken(descriptor);
            if (args != null) args.write(data);
            b.transact(code, data, reply, 0);
            reply.readException();
            T out = reader == null ? null : reader.read(reply);
            ok = true;
            return out;
        } finally {
            reply.recycle();
            data.recycle();
            if (box != null) BlackBox.call(box, code, ok, android.os.SystemClock.uptimeMillis() - t0);
        }
    }

    /** Servizio radio della SWI132 (android.car radio). */
    private static final String RADIO = "com.android.car.radio.service.IRadioManager";
    private static final String CARAPI = "com.saicmotor.carapi.";

    /** "com.saicmotor.carapi.hvac.ICarHvacService" → "auto ICarHvacService". */
    private static String shortName(String d) {
        return "auto " + d.substring(d.lastIndexOf('.') + 1);
    }

    public static void call(IBinder b, String descriptor, int code, Args args) throws RemoteException {
        call(b, descriptor, code, args, null);
    }

    public static int callInt(IBinder b, String descriptor, int code) throws RemoteException {
        Integer v = call(b, descriptor, code, NONE, Parcel::readInt);
        return v == null ? 0 : v;
    }

    public static float callFloat(IBinder b, String descriptor, int code) throws RemoteException {
        Float v = call(b, descriptor, code, NONE, Parcel::readFloat);
        return v == null ? 0f : v;
    }

    public static boolean callBool(IBinder b, String descriptor, int code) throws RemoteException {
        Integer v = call(b, descriptor, code, NONE, Parcel::readInt);
        return v != null && v != 0;
    }

    public static String callString(IBinder b, String descriptor, int code) throws RemoteException {
        return call(b, descriptor, code, NONE, Parcel::readString);
    }

    public static IBinder callBinder(IBinder b, String descriptor, int code, Args args) throws RemoteException {
        return call(b, descriptor, code, args, Parcel::readStrongBinder);
    }

    /** Legge un Parcelable restituito con la convenzione AIDL (int 0 = null). */
    public static <T> T readNullable(Parcel p, Reader<T> body) {
        return p.readInt() != 0 ? body.read(p) : null;
    }
}
