package com.hcn.autoradio.service;
import android.app.Service; import android.content.Intent; import android.os.*; import android.util.Log;
public class FMPlugService extends Service {
  static int khz = 98300; static long seekUntil; static int seekTo;
  final Binder binder = new Binder() {
    @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
      if (code > 25) return super.onTransact(code, data, reply, flags);
      data.enforceInterface("com.hcn.autoradio.IRadioServiceAPI");
      int out = 0; boolean seek = SystemClock.uptimeMillis() < seekUntil;
      if (!seek && seekTo != 0) { khz = seekTo; seekTo = 0; }
      if (code == 14) { khz = data.readInt(); Log.i("FUNK", "tune " + khz); }
      else if (code == 9 || code == 10) { seekUntil = SystemClock.uptimeMillis() + 1500; seekTo = khz + (code == 9 ? 1600 : -1600); Log.i("FUNK", "seek " + code); }
      else if (code == 18) out = khz; else if (code == 22) out = seek ? 1 : 0;
      else if (code == 25) { out = 1; Log.i("FUNK", "play"); }
      reply.writeNoException(); reply.writeInt(out); return true;
    }};
  @Override public IBinder onBind(Intent i) { Log.i("FUNK", "bind"); return binder; }
  @Override public void onDestroy() { Log.i("FUNK", "aus"); }
}
