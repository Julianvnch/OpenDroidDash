package com.hcn.bluetooth.service;
import android.app.Service; import android.content.Intent; import android.os.*; import android.util.Log;
public class BluetoothMusicService extends Service {
  final Binder binder = new Binder() {
    @Override protected boolean onTransact(int code, Parcel in, Parcel out, int flags) throws RemoteException {
      if (code > 12) return super.onTransact(code, in, out, flags);
      in.enforceInterface("com.hcn.bluetooth.service.IBluetoothMusicService");
      if (code == 5) {
        int c = in.readInt(); Log.i(Fake.TAG, "avrcp " + c);
        long now = SystemClock.elapsedRealtime();
        if (Fake.playing) Fake.position += now - Fake.updated;
        if (c == 0) Fake.playing = true; if (c == 1) Fake.playing = false;
        if (c == 4 || c == 5) { Fake.song = 1 - Fake.song; Fake.position = 0; }
        Fake.updated = now; Fake.main.post(Fake::music); out.writeNoException();
      } else if (code == 10) { Fake.musicCallback = in.readStrongBinder(); out.writeNoException(); }
      else if (code == 11) { Fake.musicCallback = null; out.writeNoException(); }
      else if (code == 12) { out.writeNoException(); out.writeStringArray(Fake.songs[Fake.song]); }
      else { Log.i(Fake.TAG, "music " + code); out.writeNoException(); out.writeInt(1); }
      return true;
    }};
  @Override public IBinder onBind(Intent i) { return binder; }
}
