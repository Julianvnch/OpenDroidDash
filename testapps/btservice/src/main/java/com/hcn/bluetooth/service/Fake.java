package com.hcn.bluetooth.service;
import android.os.*; import android.util.Log; import java.util.*;
/** Nachgestellter Bluetooth-Dienst: gleiche Nummern und Datenformate wie am Radio, aber ohne Funk. */
final class Fake {
  static final String TAG = "BTFAKE";
  static final Handler main = new Handler(Looper.getMainLooper());
  static final List<String[]> paired = new ArrayList<>(Arrays.asList(new String[]{"Pocket Phone", "AA:BB:CC:DD:EE:01"}, new String[]{"Second Phone", "AA:BB:CC:DD:EE:02"}));
  static String[] connected = paired.get(0);
  static boolean enabled = true, autoConnect = true, autoAnswer, searching, talking;
  static IBinder adapterCallback, musicCallback;
  static boolean playing; static int song; static long position, updated;
  static final String[][] songs = {{"First Light", "The Test Tones", "Null Island"}, {"A very long title that has to fit on the small field of the home screen", "Sample & Hold", "Overflow"}};
  static void device(Parcel p, String[] d, int status) { if (d == null) { p.writeInt(0); return; } p.writeInt(1); p.writeInt(0); p.writeInt(status); p.writeString(d[0]); p.writeString(d[1]); }
  static void adapter(int code, String[] device, int value) {
    if (adapterCallback == null) return;
    Parcel p = Parcel.obtain(); p.writeInterfaceToken("com.hcn.bluetooth.service.IAdapterCallback");
    if (device != null) device(p, device, 0);
    if (code != 3 && code != 4) p.writeInt(value);
    try { adapterCallback.transact(code, p, null, 1); } catch (RemoteException e) { Log.w(TAG, e); } p.recycle();
  }
  static void music() {
    if (musicCallback == null) return;
    try {
      Parcel p = Parcel.obtain(); p.writeInterfaceToken("com.hcn.bluetooth.service.IMusicCallback");
      for (String s : songs[song]) p.writeString(s);
      musicCallback.transact(3, p, null, 1); p.recycle();
      p = Parcel.obtain(); Parcel r = Parcel.obtain(); p.writeInterfaceToken("com.hcn.bluetooth.service.IMusicCallback");
      p.writeInt(1); p.writeInt(playing ? 3 : 2); p.writeLong(position); p.writeLong(200000); p.writeFloat(1); p.writeLong(updated); p.writeLong(0);
      musicCallback.transact(4, p, r, 0); r.readException(); p.recycle(); r.recycle();
    } catch (Exception e) { Log.e(TAG, "music", e); }
  }
  static String[] byAddress(String a) { for (String[] d : paired) if (d[1].equals(a)) return d; return null; }
}
