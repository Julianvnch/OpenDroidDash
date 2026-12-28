package com.hcn.bluetooth.service;
import android.app.Service; import android.content.Intent; import android.os.*; import android.util.Log;
public class BluetoothHfpclientService extends Service {
  static int lastState = 7; static String lastNumber = "";
  void call(int state, String number) {
    try {
      lastState = state; lastNumber = number;
      Class<?> c = Class.forName("android.bluetooth.BluetoothHeadsetClientCall");
      Object call = c.getConstructors()[0].getParameterTypes().length == 7
        ? c.getConstructors()[0].newInstance(android.bluetooth.BluetoothAdapter.getDefaultAdapter() == null ? null : android.bluetooth.BluetoothAdapter.getDefaultAdapter().getRemoteDevice("AA:BB:CC:DD:EE:01"), 1, state, number, false, true, false) : null;
      sendBroadcast(new Intent("android.bluetooth.headsetclient.profile.action.AG_CALL_CHANGED").putExtra("android.bluetooth.headsetclient.extra.CALL", (Parcelable) call));
      Log.i(Fake.TAG, "gemeldet " + state);
    } catch (Throwable e) { Log.w(Fake.TAG, "Meldung nicht möglich", e); }
  }
  @Override public int onStartCommand(Intent i, int f, int id) { call(i.getIntExtra("state", 4), i.getStringExtra("number")); return START_NOT_STICKY; }
  final Binder binder = new Binder() {
    @Override protected boolean onTransact(int code, Parcel in, Parcel out, int flags) throws RemoteException {
      if (code > 7) return super.onTransact(code, in, out, flags);
      in.enforceInterface("com.hcn.bluetooth.service.IBluetoothHfpclientService");
      if (code == 2) { Log.i(Fake.TAG, "dial " + in.readString()); Fake.main.postDelayed(() -> Fake.talking = true, 2500); }
      else if (code == 3) Log.i(Fake.TAG, "tone " + (char) in.readByte());
      else if (code != 1) Log.i(Fake.TAG, "hfp " + code);
      if (code == 5) { Fake.main.removeCallbacksAndMessages(null); Fake.talking = false; }
      if (code == 6) Fake.talking = !Fake.talking;
      out.writeNoException(); if (code == 1) out.writeInt(Fake.talking ? 1 : 0);
      return true;
    }};
  @Override public IBinder onBind(Intent i) { return binder; }
}
