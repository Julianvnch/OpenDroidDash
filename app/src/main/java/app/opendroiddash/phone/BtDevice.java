package app.opendroiddash.phone;

import android.os.Parcel;

import java.util.ArrayList;
import java.util.List;

/** Ein Handy, wie es der Bluetooth-Dienst des Radios beschreibt (dort "BluetoothDeviceInfo"). */
final class BtDevice {
    final String name;
    final String address;

    BtDevice(String name, String address) {
        this.name = name == null || name.trim().isEmpty() ? address : name.trim();
        this.address = address;
    }

    boolean is(BtDevice other) {
        return other != null && address.equalsIgnoreCase(other.address);
    }

    /** Liest ein Gerät, vor dem steht, ob es überhaupt folgt. */
    static BtDevice readOptional(Parcel parcel) {
        return parcel.readInt() == 0 ? null : read(parcel);
    }

    private static BtDevice read(Parcel parcel) {
        parcel.readInt(); // Platz in der Liste
        parcel.readInt(); // Zustand: je nach Aufruf Kopplung oder Verbindung, deshalb nicht verwertbar
        String name = parcel.readString();
        String address = parcel.readString();
        return new BtDevice(name, address == null ? "" : address);
    }

    static List<BtDevice> readList(Parcel parcel) {
        List<BtDevice> devices = new ArrayList<>();
        int count = parcel.readInt(); // -1 steht für "keine Liste".
        for (int i = 0; i < count; i++) {
            BtDevice device = readOptional(parcel);
            if (device != null && !device.address.isEmpty()) {
                devices.add(device);
            }
        }
        return devices;
    }
}
