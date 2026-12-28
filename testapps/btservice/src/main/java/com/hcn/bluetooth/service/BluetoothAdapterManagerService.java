package com.hcn.bluetooth.service;
import android.app.Service; import android.content.Intent; import android.os.*; import android.util.Log;
public class BluetoothAdapterManagerService extends Service {
  final Binder binder = new Binder() {
    @Override protected boolean onTransact(int code, Parcel in, Parcel out, int flags) throws RemoteException {
      if (code > 37) return super.onTransact(code, in, out, flags);
      in.enforceInterface("com.hcn.bluetooth.service.IBluetoothAdapterManagerService");
      if (code != 2 && code != 4 && code != 6 && code != 9 && code != 10 && code != 20 && code != 22 && code != 27) Log.i(Fake.TAG, "adapter " + code);
      switch (code) {
        case 1: Fake.enabled = in.readInt() != 0; out.writeNoException(); break;
        case 2: b(out, Fake.enabled); break;
        case 4: out.writeNoException(); out.writeString("CAR BT"); break;
        case 6: out.writeNoException(); out.writeString("0000"); break;
        case 9: out.writeNoException(); out.writeInt(Fake.paired.size()); for (String[] d : Fake.paired) Fake.device(out, d, 12); break;
        case 10: out.writeNoException(); Fake.device(out, Fake.enabled ? Fake.connected : null, 1); break;
        case 11: { String a = in.readString(); out.writeNoException(); Fake.main.postDelayed(() -> { Fake.connected = Fake.byAddress(a); Fake.adapter(6, Fake.connected, 2); }, 1500); break; }
        case 12: { String a = in.readString(); out.writeNoException(); Fake.main.postDelayed(() -> { Fake.connected = null; Fake.adapter(6, Fake.byAddress(a), 0); }, 700); break; }
        case 14: { String a = in.readString(); out.writeNoException(); Fake.main.postDelayed(() -> { String[] d = {"Pixel 8", a}; Fake.paired.add(d); Fake.adapter(5, d, 12); }, 1500); break; }
        case 15: { String a = in.readString(); out.writeNoException(); String[] d = Fake.byAddress(a); Fake.paired.remove(d); if (d == Fake.connected) Fake.connected = null; Fake.adapter(5, d, 10); break; }
        case 19: Fake.autoAnswer = in.readInt() != 0; out.writeNoException(); break;
        case 20: b(out, Fake.autoAnswer); break;
        case 21: Fake.autoConnect = in.readInt() != 0; out.writeNoException(); break;
        case 22: b(out, Fake.autoConnect); break;
        case 25: Fake.searching = true; out.writeNoException(); Fake.adapter(2, null, 1); Fake.main.postDelayed(() -> Fake.adapter(3, new String[]{"Pixel 8", "AA:BB:CC:DD:EE:03"}, 0), 1000); break;
        case 26: Fake.searching = false; out.writeNoException(); Fake.adapter(2, null, 0); break;
        case 27: b(out, Fake.searching); break;
        case 31: Log.i(Fake.TAG, "download " + in.readInt()); b(out, true); break;
        case 35: Fake.adapterCallback = in.readStrongBinder(); out.writeNoException(); break;
        case 36: Fake.adapterCallback = null; out.writeNoException(); break;
        default: b(out, false);
      }
      return true;
    }};
  static void b(Parcel out, boolean v) { out.writeNoException(); out.writeInt(v ? 1 : 0); }
  @Override public IBinder onBind(Intent i) { return binder; }
}
