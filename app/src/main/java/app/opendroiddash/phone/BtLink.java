package app.opendroiddash.phone;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.util.Log;

/** Verbindung zu einem der drei Bluetooth-Dienste des Radios, ohne deren Schnittstellen-Dateien. */
final class BtLink implements ServiceConnection {
    static final String PACKAGE = "com.hcn.bluetoothservice";

    /** Liest die Antwort des Dienstes. */
    interface Reader<T> {
        T read(Parcel reply);
    }

    static final Reader<Boolean> BOOLEAN = reply -> reply.readInt() != 0;
    static final Reader<String> STRING = Parcel::readString;

    private static final String TAG = "CarBluetooth";
    private static final String INTERFACES = "com.hcn.bluetooth.service.";

    private final String name;
    private final Runnable changed;
    private volatile IBinder binder;

    /** @param changed im UI-Thread, sobald der Dienst da oder wieder weg ist */
    BtLink(String name, Runnable changed) {
        this.name = name;
        this.changed = changed;
    }

    static Intent intent(String name) {
        String service = INTERFACES + name;
        return new Intent(service).setClassName(PACKAGE, service);
    }

    /** @return false, wenn es den Dienst nicht gibt oder er OpenDroidDash nicht zulässt */
    boolean bind(Context context) {
        try {
            return context.bindService(intent(name), this, Context.BIND_AUTO_CREATE);
        } catch (SecurityException e) {
            Log.w(TAG, name + " abgelehnt", e);
            return false;
        }
    }

    void unbind(Context context) {
        binder = null;
        try {
            context.unbindService(this);
        } catch (IllegalArgumentException e) {
            // War nicht verbunden.
        }
    }

    boolean isReady() {
        return binder != null;
    }

    @Override
    public void onServiceConnected(ComponentName component, IBinder service) {
        binder = service;
        changed.run();
    }

    @Override
    public void onServiceDisconnected(ComponentName component) {
        binder = null;
        changed.run();
    }

    void send(int command, Object... values) {
        call(command, reply -> null, null, values);
    }

    /** Nicht im UI-Thread. Schlägt der Aufruf fehl, kommt {@code otherwise} zurück. */
    <T> T call(int command, Reader<T> reader, T otherwise, Object... values) {
        IBinder target = binder;
        if (target == null) {
            return otherwise;
        }
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(descriptor(name));
            for (Object value : values) {
                if (value instanceof String) {
                    data.writeString((String) value);
                } else if (value instanceof IBinder) {
                    data.writeStrongBinder((IBinder) value);
                } else if (value instanceof Boolean) {
                    data.writeInt((Boolean) value ? 1 : 0);
                } else {
                    data.writeInt((Integer) value);
                }
            }
            if (!target.transact(command, data, reply, 0)) {
                return otherwise;
            }
            reply.readException();
            T result = reader.read(reply);
            return result == null ? otherwise : result;
        } catch (RemoteException | RuntimeException e) {
            Log.w(TAG, name + " Befehl " + command, e);
            return otherwise;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    /** Schnittstellen heißen wie ihre Dienste mit einem I davor. */
    static String descriptor(String name) {
        return INTERFACES + "I" + name;
    }
}
