package app.opendroiddash.trips;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;

import app.opendroiddash.map.MapCanvas;
import app.opendroiddash.street.StreetMap;

/** Zeichnet eine Fahrt auf das Straßennetz. Die Ränder laufen aus, damit die Karte auf der Seite liegt. */
final class TripMap {
    private static final int[] ROAD_COLORS = {0xFF262B34, 0xFF353B46, 0xFF464D5A, 0xFF566072};
    private static final float[] ROAD_WIDTHS = {1.6f, 2.4f, 3.2f, 4.4f};
    /** Kleinster gezeigter Ausschnitt in Metern, sonst wäre eine kurze Fahrt riesig. */
    private static final double MIN_METERS = 700;
    /** Ab dieser Breite des Ausschnitts wären Wohnstraßen nur noch Rauschen. */
    private static final double MINOR_UP_TO_METERS = 14000;
    private static final double MAIN_UP_TO_METERS = 60000;
    private static final double METERS_PER_DEGREE = 111320;
    private static final float MARGIN_DP = 52;
    private static final float FADE_DP = 40;

    private final int width;
    private final int height;
    private final float density;
    private final Canvas canvas;
    private final MapCanvas roads;
    private double pixelsPerMeter;

    private TripMap(Canvas canvas, Trip trip, int width, int height, float density) {
        this.canvas = canvas;
        this.width = width;
        this.height = height;
        this.density = density;
        roads = fit(trip);
    }

    /** @param streets Karte oder null, dann erscheint nur die Strecke. */
    static Bitmap draw(Trip trip, StreetMap streets, int width, int height, float density, int accent) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        TripMap map = new TripMap(new Canvas(bitmap), trip, width, height, density);
        if (streets != null) {
            map.drawStreets(streets);
        }
        map.fadeEdges();
        if (streets != null && !streets.isDemo()) {
            MapCanvas.drawCredit(map.canvas, width, height, density);
        }
        map.drawTrip(trip, accent);
        return bitmap;
    }

    private MapCanvas fit(Trip trip) {
        int south = Integer.MAX_VALUE;
        int north = Integer.MIN_VALUE;
        int west = Integer.MAX_VALUE;
        int east = Integer.MIN_VALUE;
        for (int i = 0; i < trip.size; i++) {
            south = Math.min(south, trip.lat[i]);
            north = Math.max(north, trip.lat[i]);
            west = Math.min(west, trip.lon[i]);
            east = Math.max(east, trip.lon[i]);
        }
        double centerLat = (south + (double) north) / 2e6;
        double centerLon = (west + (double) east) / 2e6;
        double lonScale = Math.cos(Math.toRadians(centerLat));
        double metersX = Math.max(MIN_METERS, (east - west) / 1e6 * METERS_PER_DEGREE * lonScale);
        double metersY = Math.max(MIN_METERS / 2, (north - south) / 1e6 * METERS_PER_DEGREE);
        float margin = 2 * MARGIN_DP * density;
        pixelsPerMeter = Math.min((width - margin) / metersX, (height - margin) / metersY);
        return new MapCanvas(canvas, width, height, centerLat, centerLon, pixelsPerMeter);
    }

    private void drawStreets(StreetMap streets) {
        double meters = width / pixelsPerMeter;
        int kind = meters < MINOR_UP_TO_METERS ? StreetMap.MINOR
                : meters < MAIN_UP_TO_METERS ? StreetMap.MAIN : StreetMap.FEDERAL;
        // Weit herausgezoomt dünner, sonst läuft das Netz zu.
        float zoom = meters < 5000 ? 1.5f : meters < MINOR_UP_TO_METERS ? 1 : 0.8f;
        float[] widths = new float[ROAD_WIDTHS.length];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = ROAD_WIDTHS[i] * zoom * density;
        }
        roads.drawStreets(streets, kind, null, ROAD_COLORS, widths);
    }

    private void fadeEdges() {
        float fade = FADE_DP * density;
        fade(0, 0, fade, 0);
        fade(width, 0, width - fade, 0);
        fade(0, 0, 0, fade);
        fade(0, height, 0, height - fade);
    }

    private void fade(float fromX, float fromY, float toX, float toY) {
        Paint paint = new Paint();
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        paint.setShader(new LinearGradient(fromX, fromY, toX, toY, 0, 0xFF000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
    }

    private void drawTrip(Trip trip, int accent) {
        Path path = new Path();
        path.moveTo(roads.x(trip.lon[0] / 1e6), roads.y(trip.lat[0] / 1e6));
        float lastX = Float.NaN;
        float lastY = Float.NaN;
        for (int i = 1; i < trip.size; i++) {
            float x = roads.x(trip.lon[i] / 1e6);
            float y = roads.y(trip.lat[i] / 1e6);
            // Punkte im Stand und unter einem Pixel Abstand machen die Linie nur unruhig.
            if (i == trip.size - 1 || !(Math.hypot(x - lastX, y - lastY) < density)) {
                path.lineTo(x, y);
                lastX = x;
                lastY = y;
            }
        }
        canvas.drawPath(path, line(0x26000000 | accent & 0xFFFFFF, 16));
        canvas.drawPath(path, line(0x40000000 | accent & 0xFFFFFF, 10));
        canvas.drawPath(path, line(accent, 5));
        dot(trip, 0, 0xFF0B0C0E);
        dot(trip, trip.size - 1, 0xFFFFFFFF);
    }

    /** Start als Ring, Ziel gefüllt. */
    private void dot(Trip trip, int index, int fill) {
        float x = roads.x(trip.lon[index] / 1e6);
        float y = roads.y(trip.lat[index] / 1e6);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFF000000);
        canvas.drawCircle(x, y, 11 * density, paint);
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(x, y, 8.5f * density, paint);
        paint.setColor(fill);
        canvas.drawCircle(x, y, 5 * density, paint);
    }

    private Paint line(int color, float widthDp) {
        return MapCanvas.line(color, widthDp * density);
    }
}
