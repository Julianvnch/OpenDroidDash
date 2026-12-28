package app.opendroiddash.speed;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import app.opendroiddash.street.StreetInfo;
import app.opendroiddash.street.Streets;

/** Liest Geschwindigkeit, Straße und Tempolimit per GPS, nur zwischen {@link #start()} und {@link #stop()}. */
public final class SpeedMonitor implements LocationListener {
    public enum State { NO_PERMISSION, NO_GPS_DEVICE, GPS_OFF, SEARCHING, OK }

    public interface Listener {
        /**
         * @param kmh    nur bei {@link State#OK} gültig
         * @param street Straße und Tempolimit am Standort
         */
        void onSpeed(State state, int kmh, StreetInfo street);
    }

    private final Context context;
    private final LocationManager manager;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Streets streets;
    private StreetInfo street = StreetInfo.NONE;
    /** Letzter Messwert aller Seiten, damit beim Seitenwechsel nicht kurz "Kein GPS" steht. */
    private static int lastKmh;
    private static StreetInfo lastStreet = StreetInfo.NONE;
    private static long lastAt = -SpeedLogic.STALE_AFTER_MS;
    private static volatile Received received;
    /** Der Straßenname bleibt etwas länger als das Tempo, etwa im Tunnel. */
    private final Runnable stale = () -> report(State.SEARCHING, 0, street);
    private final Runnable forgetStreet = () -> report(State.SEARCHING, 0, StreetInfo.NONE);

    public SpeedMonitor(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        streets = new Streets(context);
        manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
    }

    /** Punkt der Fahrtaufzeichnung, die auch auf Seiten ohne Tempoanzeige läuft. Aus jedem Thread erlaubt. */
    public static void remember(Location location) {
        received = new Received(location);
    }

    /** Letzter GPS-Punkt aller Seiten oder null. */
    public static Location location() {
        Received last = received;
        return last == null ? null : last.location;
    }

    /** Zeitpunkt nach eigener Uhr, denn manche Geräte stempeln Punkte mit falscher Laufzeit. */
    private static final class Received {
        final Location location;
        final long at = SystemClock.elapsedRealtime();

        Received(Location location) {
            this.location = location;
        }
    }

    public void start() {
        streets.reset();
        if (Build.VERSION.SDK_INT >= 23
                && context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            report(State.NO_PERMISSION, 0, StreetInfo.NONE);
            return;
        }
        if (!manager.getAllProviders().contains(LocationManager.GPS_PROVIDER)) {
            report(State.NO_GPS_DEVICE, 0, StreetInfo.NONE);
            return;
        }
        long age = SystemClock.elapsedRealtime() - lastAt;
        if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            report(State.GPS_OFF, 0, StreetInfo.NONE);
        } else if (age < SpeedLogic.STALE_AFTER_MS) {
            street = lastStreet;
            expireAfter(SpeedLogic.STALE_AFTER_MS - age);
            report(State.OK, lastKmh, street);
        } else {
            report(State.SEARCHING, 0, StreetInfo.NONE);
            Received last = received;
            if (last != null && SystemClock.elapsedRealtime() - last.at < SpeedLogic.STALE_AFTER_MS) {
                onLocationChanged(last.location);
            }
        }
        manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
    }

    public void stop() {
        handler.removeCallbacks(stale);
        handler.removeCallbacks(forgetStreet);
        manager.removeUpdates(this);
    }

    @Override
    public void onLocationChanged(Location location) {
        if (location.hasSpeed()) {
            remember(location);
            expireAfter(SpeedLogic.STALE_AFTER_MS);
            int kmh = SpeedLogic.toKmh(location.getSpeed());
            street = streets.find(location, kmh);
            lastKmh = kmh;
            lastStreet = street;
            lastAt = SystemClock.elapsedRealtime();
            report(State.OK, kmh, street);
        }
    }

    private void expireAfter(long milliseconds) {
        handler.removeCallbacks(stale);
        handler.postDelayed(stale, milliseconds);
        handler.removeCallbacks(forgetStreet);
        handler.postDelayed(forgetStreet, milliseconds + Streets.KEEP_MS - SpeedLogic.STALE_AFTER_MS);
    }

    @Override
    public void onProviderEnabled(String provider) {
        report(State.SEARCHING, 0, StreetInfo.NONE);
    }

    @Override
    public void onProviderDisabled(String provider) {
        handler.removeCallbacks(stale);
        handler.removeCallbacks(forgetStreet);
        report(State.GPS_OFF, 0, StreetInfo.NONE);
    }

    /** Muss vor Android 11 vorhanden sein, sonst stürzt die App beim Aufruf ab. */
    @Override
    @SuppressWarnings("deprecation")
    public void onStatusChanged(String provider, int status, Bundle extras) {
    }

    private void report(State state, int kmh, StreetInfo street) {
        listener.onSpeed(state, kmh, street);
    }
}
