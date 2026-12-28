package app.opendroiddash.trips;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import java.io.File;
import java.io.IOException;

import app.opendroiddash.R;
import app.opendroiddash.speed.SpeedLogic;
import app.opendroiddash.speed.SpeedMonitor;
import app.opendroiddash.street.RoadTrack;
import app.opendroiddash.street.Streets;

/** Zeichnet Fahrten auf, auch während CarPlay oder eine andere App vorn ist. */
public final class TripService extends Service implements LocationListener {
    private static final String CHANNEL = "trips";
    private static final float MAX_ERROR_METERS = 50;
    /** Bei ausgeschaltetem Bildschirm und stehendem Wagen geht das GPS nach dieser Zeit aus, das schont die Batterie. */
    private static final long IDLE_MS = 2 * 60 * 1000;

    /** Kilometer und Dauer der laufenden Fahrt für die Startseite. */
    public static final class Live {
        public final double meters;
        public final int seconds;
        final long start;
        private final long shownAt = SystemClock.elapsedRealtime();

        private Live(Trip trip, long time) {
            start = trip.start;
            meters = trip.meters;
            seconds = (int) ((time - trip.start) / 1000);
        }
    }

    private static volatile Live live;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            handler.removeCallbacks(idle);
            screenOff = Intent.ACTION_SCREEN_OFF.equals(intent.getAction());
            if (screenOff) {
                handler.postDelayed(idle, IDLE_MS);
            } else {
                listen();
            }
        }
    };
    private final Runnable idle = this::sleep;
    private HandlerThread thread;
    private Handler handler;
    private LocationManager manager;
    private TripRecorder recorder;
    /** Merkt sich die gefahrenen Straßen, null ohne Karte. */
    private RoadTrack roads;
    private boolean screenOff;

    /** Laufende Fahrt oder null. */
    public static Live live() {
        Live now = live;
        return now == null || SystemClock.elapsedRealtime() - now.shownAt > TripRecorder.PAUSE_MS ? null : now;
    }

    static TripFiles files(Context context) {
        return new TripFiles(new File(context.getFilesDir(), "fahrten"));
    }

    /**
     * Nach dem Zurückholen einer Sicherung: Fahrten ab diesem Zeitpunkt noch einmal in „Meine Straßen“ übernehmen,
     * denn die Sammlung aus der Sicherung kennt sie nicht.
     */
    public static void importAgain(Context context, long since) {
        RoadImport.again(context, since);
    }

    /** Nur aus einer sichtbaren Seite aufrufen. Ohne Standortfreigabe passiert nichts. */
    public static void start(Context context) {
        if (Build.VERSION.SDK_INT >= 23 && context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        Intent intent = new Intent(context, TripService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (RuntimeException e) { // Android oder die Firmware erlaubt gerade keinen Dienst.
            Log.w("OpenDroidDash", "Fahrten werden nicht aufgezeichnet", e);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            startForeground(1, notification());
        } catch (RuntimeException e) { // Nach einem Neustart durch Android nicht immer erlaubt.
            Log.w("OpenDroidDash", "Fahrten werden nicht aufgezeichnet", e);
            stopSelf();
        }
        recorder = new TripRecorder(files(this));
        manager = (LocationManager) getSystemService(LOCATION_SERVICE);
        thread = new HandlerThread("fahrten");
        thread.start();
        handler = new Handler(thread.getLooper());
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screen, filter, null, handler);
        handler.post(() -> {
            roads = Streets.track(this);
            listen();
            // Startet Android den Dienst bei dunklem Bildschirm neu, meldet niemand mehr, dass er aus ist.
            screenOff = !((PowerManager) getSystemService(POWER_SERVICE)).isInteractive();
            if (screenOff) {
                handler.postDelayed(idle, IDLE_MS);
            }
        });
        RoadImport.start(getApplicationContext());
    }

    private Notification notification() {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(
                    CHANNEL, getString(R.string.trips), NotificationManager.IMPORTANCE_LOW));
            builder = new Notification.Builder(this, CHANNEL);
        } else {
            builder = new Notification.Builder(this).setPriority(Notification.PRIORITY_MIN);
        }
        return builder.setSmallIcon(R.drawable.ic_trips)
                .setContentTitle(getString(R.string.trips_recording))
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, TripsActivity.class),
                        Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0))
                .setShowWhen(false)
                .setOngoing(true)
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        unregisterReceiver(screen);
        manager.removeUpdates(this);
        handler.removeCallbacksAndMessages(null);
        handler.post(this::sleep);
        thread.quitSafely();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void listen() {
        try {
            if (manager.getAllProviders().contains(LocationManager.GPS_PROVIDER)) {
                manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, handler.getLooper());
            }
        } catch (SecurityException e) { // Freigabe wurde entzogen.
            stopSelf();
        }
    }

    private void sleep() {
        manager.removeUpdates(this);
        recorder.close();
        live = null;
    }

    @Override
    public void onLocationChanged(Location location) {
        if (!location.hasSpeed() || location.hasAccuracy() && location.getAccuracy() > MAX_ERROR_METERS) {
            return;
        }
        SpeedMonitor.remember(location);
        int kmh = SpeedLogic.toKmh(location.getSpeed());
        if (screenOff && kmh > 0) {
            handler.removeCallbacks(idle);
            handler.postDelayed(idle, IDLE_MS);
        }
        try {
            if (roads != null && kmh > 0) {
                roads.add(location.getLatitude(), location.getLongitude(), location.getTime());
            }
            recorder.add(location.getTime(), location.getLatitude(), location.getLongitude(), kmh);
        } catch (IOException e) { // Etwa Speicher voll: Die Anzeige läuft weiter.
            Log.w("OpenDroidDash", "Fahrt nicht gespeichert", e);
            recorder.close();
        }
        Trip trip = recorder.trip();
        live = trip == null ? null : new Live(trip, location.getTime());
    }

    @Override
    public void onProviderEnabled(String provider) {
    }

    @Override
    public void onProviderDisabled(String provider) {
    }

    /** Muss vor Android 11 vorhanden sein, sonst stürzt die App beim Aufruf ab. */
    @Override
    @SuppressWarnings("deprecation")
    public void onStatusChanged(String provider, int status, Bundle extras) {
    }
}
