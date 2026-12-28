package app.opendroiddash.map;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import app.opendroiddash.street.StreetMap;
import app.opendroiddash.ui.Palette;

/** Zeichnet Straßen in ein Bild mit Norden oben. */
public final class MapCanvas {
    private static final double METERS_PER_DEGREE = 111320;

    private final Canvas canvas;
    private final int width;
    private final int height;
    private final double centerLat;
    private final double centerLon;
    private final double lonScale;
    private final double pixelsPerMeter;

    public MapCanvas(Canvas canvas, int width, int height, double centerLat, double centerLon,
            double pixelsPerMeter) {
        this.canvas = canvas;
        this.width = width;
        this.height = height;
        this.centerLat = centerLat;
        this.centerLon = centerLon;
        this.pixelsPerMeter = pixelsPerMeter;
        lonScale = Math.cos(Math.toRadians(centerLat));
    }

    public float x(double lon) {
        return (float) (width / 2f + (lon - centerLon) * METERS_PER_DEGREE * lonScale * pixelsPerMeter);
    }

    public float y(double lat) {
        return (float) (height / 2f - (lat - centerLat) * METERS_PER_DEGREE * pixelsPerMeter);
    }

    /**
     * @param kind   ab dieser Bedeutung, siehe {@link StreetMap}
     * @param colors je Bedeutung eine Farbe
     * @param widths je Bedeutung eine Breite in Pixeln
     * @param filter nur diese Straßenstücke; null = alle
     */
    public void drawStreets(StreetMap streets, int kind, StreetMap.Filter filter, int[] colors, float[] widths) {
        double halfLat = height / 2.0 / pixelsPerMeter / METERS_PER_DEGREE;
        double halfLon = width / 2.0 / pixelsPerMeter / METERS_PER_DEGREE / lonScale;
        Path[] paths = new Path[colors.length];
        for (int i = 0; i < paths.length; i++) {
            paths[i] = new Path();
        }
        streets.paint(centerLat - halfLat, centerLon - halfLon, centerLat + halfLat, centerLon + halfLon, kind,
                filter, new StreetMap.Painter() {
                    private Path path;
                    private boolean first;

                    @Override
                    public void onLine(int lineKind) {
                        path = paths[lineKind];
                        first = true;
                    }

                    @Override
                    public void onPoint(double latitude, double longitude) {
                        if (first) {
                            path.moveTo(x(longitude), y(latitude));
                            first = false;
                        } else {
                            path.lineTo(x(longitude), y(latitude));
                        }
                    }
                });
        for (int i = kind; i < paths.length; i++) {
            canvas.drawPath(paths[i], line(colors[i], widths[i]));
        }
    }

    public static Paint line(int color, float width) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
        paint.setStrokeWidth(width);
        return paint;
    }

    /** Quellenangabe unten rechts. Die Lizenz ODbL verlangt sie überall, wo die Karte zu sehen ist. */
    public static void drawCredit(Canvas canvas, float right, float bottom, float density) {
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(13 * density);
        text.setColor(Palette.text(0x99));
        text.setShadowLayer(3 * density, 0, 0, Palette.ground());
        canvas.drawText("© OpenStreetMap", right - 12 * density, bottom - 10 * density, text);
    }
}
