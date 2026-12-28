package app.opendroiddash.map;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.location.Location;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;

import app.opendroiddash.speed.SpeedMonitor;
import app.opendroiddash.street.RoadMatcher;
import app.opendroiddash.street.StreetMap;
import app.opendroiddash.street.Streets;
import app.opendroiddash.util.Background;

/**
 * Karte, die mitfährt, Fahrtrichtung oder Norden oben, siehe {@link MapSettings}. Die Straßen werden im Hintergrund in ein großes Bild gezeichnet, das hier
 * nur verschoben und gedreht wird; ein neues Bild ist erst nach einigen hundert Metern nötig. Bewegt wird die Karte
 * nur während der Fahrt und nur, solange sie zu sehen ist.
 */
public final class LiveMapView extends View {
    private static final double METERS_PER_DEGREE = 111320;
    private static final int[] ROADS = {0xFF313844, 0xFF454E5D, 0xFF596476, 0xFF6E7B90};
    private static final int[] BRIGHT_ROADS = {0xFF556073, 0xFF717E94, 0xFF8E9CB3, 0xFFA9B7CE};
    /** Links davon steht nur Text. */
    private static final float LEFT_DP = 230;
    private static final float LEFT_FADE_DP = 270;
    /** Breiten bei einem dp je Meter. */
    private static final float[] WIDTHS = {5, 8, 10, 13};
    private static final float IMAGE_DP = 1120;
    /** Reicht für die Vorschau in den Einstellungen. */
    private static final float PREVIEW_IMAGE_DP = 760;
    /** Ein neues Bild entsteht, bevor sein Rand so nah kommt. */
    private static final float RESERVE_DP = 70;
    private static final float LEAD_DP = 90;
    private static final double JUMP_METERS = 400;
    /** Unter diesem Tempo ist die Richtung aus dem GPS Zufall. */
    private static final int MIN_HEADING_KMH = 6;
    /** Jedes zweite Bild des Bildschirms reicht für die ruhige Bewegung. */
    private static final long FRAME_DELAY_MS = 30;
    /** So viele Bilder je Sekunde muss das Radio schaffen, sonst rückt die Karte nur einmal je Sekunde weiter. */
    private static final int MIN_FRAMES = 9;

    private static boolean tooSlow;

    /** Blick auf die Karte. */
    private static final class Pose {
        double lat;
        double lon;
        double heading;
        /** Pixel je Meter. */
        double scale;

        void set(Pose other) {
            lat = other.lat;
            lon = other.lon;
            heading = other.heading;
            scale = other.scale;
        }
    }

    private static final class Image {
        /** Karte aus OpenStreetMap, deren Lizenz einen sichtbaren Hinweis verlangt. */
        boolean credit;
        Bitmap bitmap;
        double lat;
        double lon;
        double scale;
        boolean bright;
    }

    private final float density = getResources().getDisplayMetrics().density;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint shade = new Paint();
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final Matrix inverse = new Matrix();
    private final Path arrow = new Path();
    private final Runnable frame = this::advance;

    private final Pose pose = new Pose();
    private final Pose from = new Pose();
    private final Pose to = new Pose();
    private MapSettings settings;
    private boolean preview;
    private RoadMatcher matcher;
    private boolean active;
    private boolean placed;
    private boolean directed;
    private boolean live;
    /** Seit dem Einschalten gab es einen GPS-Punkt. */
    private boolean located;
    private int zoom;
    private long glideStart;
    private long glideMs;
    private boolean gliding;
    private int frames;
    private int slowGlides;
    private Image shown;
    /** Fertig, wartet aber, bis die Karte nah genug herangefahren ist. */
    private Image waiting;
    private Image spare;
    private boolean rendering;
    private Shader left;
    private Shader top;
    private Shader bottom;

    public LiveMapView(Context context, AttributeSet attributes) {
        super(context, attributes);
        settings = new MapSettings(context);
        arrow.moveTo(0, -13);
        arrow.lineTo(10, 11);
        arrow.lineTo(0, 6);
        arrow.lineTo(-10, 11);
        arrow.close();
    }

    public void setAccent(int accent) {
        int color = accent & 0xFFFFFF;
        halo.setShader(new RadialGradient(0, 0, 46, new int[]{0x8C000000 | color, 0x38000000 | color, color},
                new float[]{0.3f, 0.6f, 1}, Shader.TileMode.CLAMP));
    }

    /** Vorschau in den Einstellungen: ganze Fläche, Wagen in der Mitte. Vor dem ersten Anzeigen aufrufen. */
    public void setPreview() {
        preview = true;
    }

    /** Neue Einstellungen, der Ausschnitt gleitet dorthin. */
    public void show(MapSettings settings) {
        this.settings = settings;
        if (active && placed) {
            glideMs = 0;
            glide(false);
        }
    }

    /** Nur eine sichtbare Karte belegt Speicher und bewegt sich. */
    public void setActive(boolean active) {
        if (active == this.active) {
            return;
        }
        this.active = active;
        if (active) {
            settings = new MapSettings(getContext());
            if (!placed) {
                restore();
            }
            to.scale = wantedScale();
            pose.scale = to.scale;
            check();
        } else {
            removeCallbacks(frame);
            gliding = false;
            pose.set(to);
            glideMs = 0;
            shown = null;
            waiting = null;
            spare = null;
            store();
        }
    }

    /** Neuer GPS-Punkt. */
    public void move(Location location, int kmh) {
        live = true;
        if (!placed) {
            restore(); // Im Stand gilt die zuletzt gemerkte Richtung.
            placed = false;
        }
        if (matcher == null) {
            StreetMap streets = Streets.map(getContext());
            matcher = streets == null ? null : new RoadMatcher(streets);
        }
        double lat = location.getLatitude();
        double lon = location.getLongitude();
        double heading = kmh < MIN_HEADING_KMH ? Double.NaN
                : location.hasBearing() && location.getBearing() != 0 ? location.getBearing() : headingTo(lat, lon);
        if (kmh < MIN_HEADING_KMH && located && directed) {
            // Im Stand wandert der GPS-Punkt, die Karte bleibt ruhig.
            invalidate();
            return;
        }
        if (matcher != null && matcher.find(lat, lon, heading)) {
            lat = matcher.latitude();
            lon = matcher.longitude();
            if (!Double.isNaN(heading)) {
                heading = matcher.direction();
            }
        }
        boolean jump = !placed || meters(lat, lon) > JUMP_METERS;
        placed = true;
        located = true;
        to.lat = lat;
        to.lon = lon;
        if (!Double.isNaN(heading)) {
            to.heading = heading;
            directed = true;
        }
        zoom = zoomFor(kmh, zoom);
        glide(jump || !active);
    }

    /** Manche Empfänger melden keine Richtung oder immer 0, dann zählt der Weg seit dem letzten Punkt. */
    private double headingTo(double lat, double lon) {
        double way = meters(lat, lon);
        return !located || way < 4 || way > 150 ? Double.NaN : Math.toDegrees(Math.atan2(
                (lon - to.lon) * Math.cos(Math.toRadians(lat)), lat - to.lat));
    }

    /** Kein GPS: Die Karte bleibt am letzten Ort stehen. */
    public void lost() {
        if (live) {
            live = false;
            invalidate();
        }
    }

    /** In der Stadt nah, über Land und auf der Autobahn weiter, mit etwas Abstand zwischen den Grenzen. */
    static int zoomFor(int kmh, int zoom) {
        int[] up = {62, 97};
        for (int i = zoom; i < up.length; i++) {
            if (kmh >= up[i]) {
                zoom = i + 1;
            }
        }
        while (zoom > 0 && kmh < up[zoom - 1] - 12) {
            zoom--;
        }
        return zoom;
    }

    private double wantedScale() {
        return settings.scale(zoom) * density;
    }

    private float leftEdge() {
        return preview ? 0 : LEFT_DP * density;
    }

    /** Drehung der Karte in Grad. */
    private double turn(Pose at) {
        return settings.north ? 0 : at.heading;
    }

    /** Passt der Inhalt des Bilds zu den Einstellungen? */
    private boolean fits(Image image) {
        return image.scale == wantedScale() && image.bright == settings.bright;
    }

    private double meters(double lat, double lon) {
        return Math.hypot((lat - to.lat) * METERS_PER_DEGREE,
                (lon - to.lon) * METERS_PER_DEGREE * Math.cos(Math.toRadians(lat)));
    }

    private void glide(boolean jump) {
        check();
        long now = SystemClock.uptimeMillis();
        // Herausgezoomt wird erst, wenn das größere Gebiet gezeichnet ist.
        to.scale = shown == null ? wantedScale() : Math.max(wantedScale(), shown.scale);
        if (jump || tooSlow || pose.scale == 0) {
            removeCallbacks(frame);
            gliding = false;
            pose.set(to);
            glideMs = 0;
            takeWaiting();
            invalidate();
            return;
        }
        from.set(pose);
        glideMs = glideMs == 0 ? 1000 : Math.max(500, Math.min(1500, now - glideStart));
        glideStart = now;
        frames = 0;
        gliding = true;
        removeCallbacks(frame);
        postOnAnimation(frame);
    }

    private void advance() {
        if (!gliding) {
            return; // Im selben Bild angehalten: Dann lässt sich der Aufruf nicht mehr zurücknehmen.
        }
        double part = Math.min(1, (SystemClock.uptimeMillis() - glideStart) / (double) glideMs);
        double turn = ((to.heading - from.heading) % 360 + 540) % 360 - 180;
        pose.lat = from.lat + (to.lat - from.lat) * part;
        pose.lon = from.lon + (to.lon - from.lon) * part;
        pose.heading = from.heading + turn * part;
        pose.scale = from.scale + (to.scale - from.scale) * part;
        takeWaiting();
        invalidate();
        frames++;
        if (part < 1) {
            postOnAnimationDelayed(frame, FRAME_DELAY_MS);
            return;
        }
        gliding = false;
        pose.set(to);
        slowGlides = frames * 1000 / glideMs < MIN_FRAMES ? slowGlides + 1 : 0;
        if (slowGlides == 3) {
            tooSlow = true;
            Log.i("OpenDroidDash", "Karte bewegt sich nur noch einmal je Sekunde");
        }
        followScale();
    }

    /** Das größere Gebiet ist gezeichnet: jetzt herauszoomen, auch wenn der Wagen steht. */
    private void followScale() {
        if (shown != null && Math.abs(to.scale / wantedScale() - 1) > 0.001
                && Math.max(wantedScale(), shown.scale) != to.scale) {
            glide(false);
        }
    }

    private void takeWaiting() {
        if (waiting != null && pose.scale >= waiting.scale * 0.98) {
            spare = shown;
            shown = waiting;
            waiting = null;
        }
    }

    private float puckX() {
        return preview ? getWidth() / 2f : (leftEdge() + getWidth()) * 0.57f;
    }

    private float puckY() {
        return getHeight() * (settings.north ? 0.5f : 0.66f);
    }

    /** Bild → Ansicht. */
    private void place(Image image, Pose at) {
        float half = image.bitmap.getWidth() / 2f;
        double pixels = METERS_PER_DEGREE * image.scale;
        matrix.setTranslate((float) (-half - (at.lon - image.lon) * pixels * Math.cos(Math.toRadians(image.lat))),
                (float) (-half + (at.lat - image.lat) * pixels));
        float zoom = (float) (at.scale / image.scale);
        matrix.postScale(zoom, zoom);
        matrix.postRotate((float) -turn(at));
        matrix.postTranslate(puckX(), puckY());
    }

    /** Zeichnet ein neues Bild, wenn das bisherige bald nicht mehr reicht. */
    private void check() {
        if (!active || !placed || rendering || getWidth() == 0) {
            return;
        }
        double scale = wantedScale();
        Image current = waiting != null ? waiting : shown;
        if (current != null && fits(current) && covers(current)) {
            return;
        }
        // Mitte der Ansicht, etwas nach vorn verschoben, als Ort auf der Karte
        double angle = Math.toRadians(turn(to));
        double right = (leftEdge() + getWidth()) / 2 - puckX();
        double down = getHeight() / 2f - (preview || settings.north ? 0 : LEAD_DP * density) - puckY();
        double east = (right * Math.cos(angle) - down * Math.sin(angle)) / scale;
        double south = (right * Math.sin(angle) + down * Math.cos(angle)) / scale;
        Image next = spare == null ? new Image() : spare;
        spare = null;
        next.lat = to.lat - south / METERS_PER_DEGREE;
        next.lon = to.lon + east / METERS_PER_DEGREE / Math.cos(Math.toRadians(to.lat));
        next.scale = scale;
        next.bright = settings.bright;
        rendering = true;
        Context app = getContext().getApplicationContext();
        int size = Math.round((preview ? PREVIEW_IMAGE_DP : IMAGE_DP) * density);
        Background.run(() -> render(app, next, size, density), done -> {
            rendering = false;
            if (!active) {
                return;
            }
            if (shown == null || done.scale <= pose.scale * 1.02) {
                spare = shown;
                shown = done;
                waiting = null;
            } else {
                waiting = done;
            }
            if (!fits(done)) {
                check(); // Während des Zeichnens hat sich der Ausschnitt oder eine Einstellung geändert.
            }
            if (!gliding) {
                followScale();
            }
            invalidate();
        });
    }

    private boolean covers(Image image) {
        Pose at = new Pose();
        at.set(to);
        at.scale = image.scale;
        place(image, at);
        matrix.invert(inverse);
        float start = leftEdge();
        float[] corners = {start, 0, getWidth(), 0, start, getHeight(), getWidth(), getHeight()};
        inverse.mapPoints(corners);
        float reserve = RESERVE_DP * density;
        for (float corner : corners) {
            if (corner < reserve || corner > image.bitmap.getWidth() - reserve) {
                return false;
            }
        }
        return true;
    }

    private static Image render(Context context, Image image, int size, float density) {
        long began = SystemClock.uptimeMillis();
        if (image.bitmap == null) {
            image.bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565);
        }
        image.bitmap.eraseColor(0xFF000000);
        StreetMap streets = Streets.map(context);
        image.credit = streets != null && !streets.isDemo();
        if (streets != null) {
            MapCanvas map = new MapCanvas(new Canvas(image.bitmap), size, size, image.lat, image.lon, image.scale);
            int[] colors = image.bright ? BRIGHT_ROADS : ROADS;
            float[] widths = new float[WIDTHS.length];
            for (int i = 0; i < widths.length; i++) {
                // Weiter weg schmaler, aber nicht im gleichen Maß, sonst verschwinden kleine Straßen.
                widths[i] = (float) (WIDTHS[i] * density * Math.sqrt(image.scale / density));
            }
            map.drawStreets(streets, StreetMap.MINOR, null, colors, widths);
        }
        image.bitmap.prepareToDraw();
        Log.d("OpenDroidDash", "Kartenbild in " + (SystemClock.uptimeMillis() - began) + " ms");
        return image;
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        float start = leftEdge();
        left = new LinearGradient(start, 0, start + LEFT_FADE_DP * density, 0, new int[]{0xFF000000, 0xB3000000, 0},
                new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP);
        top = new LinearGradient(0, 0, 0, height * 0.22f, 0xFF000000, 0, Shader.TileMode.CLAMP);
        bottom = new LinearGradient(0, height, 0, height * 0.8f, 0xFF000000, 0, Shader.TileMode.CLAMP);
        check();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (shown == null) {
            return;
        }
        // Schwarz über die ganze Breite, sonst wäre links eine Kante im Hintergrund zu sehen.
        canvas.drawColor(0xFF000000);
        float start = leftEdge();
        canvas.save();
        canvas.clipRect(start, 0, getWidth(), getHeight());
        place(shown, pose);
        canvas.drawBitmap(shown.bitmap, matrix, paint);
        canvas.restore();
        if (!preview) {
            fade(canvas, left, start, 0, start + LEFT_FADE_DP * density, getHeight());
            fade(canvas, top, start, 0, getWidth(), getHeight() * 0.22f);
            fade(canvas, bottom, start, getHeight() * 0.8f, getWidth(), getHeight());
        }
        if (shown.credit) {
            MapCanvas.drawCredit(canvas, getWidth(), getHeight(), density);
        }
        canvas.translate(puckX(), puckY());
        canvas.scale(density, density);
        boolean bright = live || preview;
        if (bright) {
            canvas.drawCircle(0, 0, 46, halo);
        }
        fill.setColor(0xFF0B0C0E);
        canvas.drawCircle(0, 0, 22, fill);
        fill.setColor(bright ? 0xFFFFFFFF : 0xFF7C8088);
        if (directed) {
            canvas.rotate((float) (pose.heading - turn(pose)));
            canvas.drawPath(arrow, fill);
        } else {
            canvas.drawCircle(0, 0, 9, fill);
        }
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(2);
        canvas.drawCircle(0, 0, 21, fill);
        fill.setStyle(Paint.Style.FILL);
    }

    private void fade(Canvas canvas, Shader shader, float x1, float y1, float x2, float y2) {
        shade.setShader(shader);
        canvas.drawRect(x1, y1, x2, y2, shade);
    }

    private SharedPreferences prefs() {
        return prefs(getContext());
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("map", Context.MODE_PRIVATE);
    }

    /** Breite und Länge des Wagens, ohne GPS der letzte gezeigte Ort, beim ersten Mal die Mitte der eigenen Stadt oder der Karte. */
    public static double[] place(Context context) {
        Location location = SpeedMonitor.location();
        if (location != null) {
            return new double[]{location.getLatitude(), location.getLongitude()};
        }
        SharedPreferences prefs = prefs(context);
        StreetMap map = prefs.contains("lat") ? null : Streets.map(context);
        double[] middle = map == null ? new double[2] : Streets.cityArea(context, map);
        return new double[]{prefs.getFloat("lat", (float) middle[0]), prefs.getFloat("lon", (float) middle[1])};
    }

    private void restore() {
        SharedPreferences prefs = prefs();
        double[] place = place(getContext());
        to.lat = place[0];
        to.lon = place[1];
        to.heading = prefs.getFloat("heading", 0);
        directed = prefs.contains("heading");
        to.scale = wantedScale();
        pose.set(to);
        placed = true;
    }

    private void store() {
        if (placed) {
            SharedPreferences.Editor editor = prefs().edit().putFloat("lat", (float) to.lat)
                    .putFloat("lon", (float) to.lon);
            if (directed) {
                editor.putFloat("heading", (float) to.heading);
            }
            editor.apply();
        }
    }
}
