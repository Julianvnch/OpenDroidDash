package app.opendroiddash.apps;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.widget.ImageView;

import java.util.Locale;

import app.opendroiddash.ui.Fonts;

/**
 * Einheitliche App-Symbole: abgerundetes Quadrat wie bei iOS. Gängige Apps bekommen ein eigenes
 * Symbol, Marken behalten ihr Logo, unbekannte Apps des Herstellers ihren Anfangsbuchstaben.
 */
public final class AppIcons {
    /** Android zeigt von den 108 Einheiten eines anpassbaren Symbols nur die mittleren 72. */
    private static final float ADAPTIVE_SCALE = 108f / 72;
    private static final float ON_PLATE = 0.72f;

    private AppIcons() {
    }

    /** Symbol einer App in fertiger Größe. */
    public static Bitmap load(Context context, ActivityInfo info, String label, int size) {
        PackageManager pm = context.getPackageManager();
        boolean system = (info.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        int own = AppSymbols.find(info.packageName, label, system);
        if (own != 0) {
            return own(context, own, size);
        }
        Drawable icon = info.loadIcon(pm);
        boolean modern = Build.VERSION.SDK_INT >= 26 && icon instanceof AdaptiveIconDrawable;
        if (system && !modern && !info.packageName.startsWith("com.google.")
                && !info.packageName.equals("com.android.chrome")
                && !info.packageName.equals("com.android.vending") && !label.trim().isEmpty()) {
            return letter(context, label.trim(), size);
        }
        return render(icon, size);
    }

    /** Eigenes Symbol ohne Treppenstufen verkleinert: erst halbiert, dann eingepasst. */
    public static Bitmap own(Context context, int resource, int size) {
        Bitmap bitmap = BitmapFactory.decodeResource(context.getResources(), resource);
        while (bitmap.getWidth() >= size * 2) {
            bitmap = Bitmap.createScaledBitmap(bitmap, bitmap.getWidth() / 2,
                    bitmap.getHeight() / 2, true);
        }
        return Bitmap.createScaledBitmap(bitmap, size, size, true);
    }

    /** Zeigt ein eigenes Symbol so, dass es auch stark verkleinert glatte Ränder hat. */
    public static void show(ImageView view, int resource) {
        view.setImageResource(resource);
        if (view.getDrawable() instanceof BitmapDrawable) {
            ((BitmapDrawable) view.getDrawable()).setMipMap(true);
        }
    }

    private static Bitmap letter(Context context, String label, int size) {
        Bitmap content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(content);
        drawPlate(canvas, size, true);
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(Color.WHITE);
        text.setTypeface(Fonts.medium(context));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(size * 0.56f);
        canvas.drawText(label.substring(0, label.offsetByCodePoints(0, 1)).toUpperCase(Locale.getDefault()),
                size / 2f, size / 2f - (text.ascent() + text.descent()) / 2, text);
        return cutOut(content, size);
    }

    /** Feste Bitmapgröße: Manche Apps liefern sehr große Symbole, das kostet auf 1 GB RAM zu viel. */
    private static Bitmap render(Drawable icon, int size) {
        Bitmap content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(content);
        if (Build.VERSION.SDK_INT >= 26 && icon instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable adaptive = (AdaptiveIconDrawable) icon;
            drawLayer(canvas, adaptive.getBackground(), size);
            drawLayer(canvas, adaptive.getForeground(), size);
        } else {
            Bitmap plain = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, size, size);
            icon.draw(new Canvas(plain));
            if (fillsSquare(plain)) {
                canvas.drawBitmap(plain, 0, 0, null);
            } else {
                drawPlate(canvas, size, isPale(plain));
                canvas.translate(size * (1 - ON_PLATE) / 2, size * (1 - ON_PLATE) / 2);
                canvas.scale(ON_PLATE, ON_PLATE);
                canvas.drawBitmap(plain, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
            }
            plain.recycle();
        }
        return cutOut(content, size);
    }

    private static void drawLayer(Canvas canvas, Drawable layer, int size) {
        if (layer != null) {
            int margin = Math.round(size * (ADAPTIVE_SCALE - 1) / 2);
            layer.setBounds(-margin, -margin, size + margin, size + margin);
            layer.draw(canvas);
        }
    }

    private static void drawPlate(Canvas canvas, int size, boolean dark) {
        Paint plate = new Paint();
        plate.setShader(new LinearGradient(0, 0, 0, size, dark ? 0xFF4A4E58 : 0xFFFFFFFF,
                dark ? 0xFF24272E : 0xFFDFE2E8, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, size, size, plate);
    }

    /** true, wenn auch die Bereiche nahe der Ecken deckend sind. */
    private static boolean fillsSquare(Bitmap icon) {
        int near = Math.round(icon.getWidth() * 0.12f);
        int far = icon.getWidth() - 1 - near;
        int middle = icon.getWidth() / 2;
        int edge = Math.round(icon.getWidth() * 0.03f);
        int[][] points = {{near, near}, {far, near}, {near, far}, {far, far},
                {edge, middle}, {icon.getWidth() - 1 - edge, middle},
                {middle, edge}, {middle, icon.getWidth() - 1 - edge}};
        for (int[] point : points) {
            if (Color.alpha(icon.getPixel(point[0], point[1])) < 250) {
                return false;
            }
        }
        return true;
    }

    /** true, wenn das Symbol auf heller Fläche kaum zu sehen wäre. */
    private static boolean isPale(Bitmap icon) {
        long brightness = 0;
        int count = 0;
        int step = Math.max(1, icon.getWidth() / 24);
        for (int y = 0; y < icon.getHeight(); y += step) {
            for (int x = 0; x < icon.getWidth(); x += step) {
                int color = icon.getPixel(x, y);
                if (Color.alpha(color) > 128) {
                    brightness += Math.min(Color.red(color),
                            Math.min(Color.green(color), Color.blue(color)));
                    count++;
                }
            }
        }
        return count > 0 && brightness / count > 200;
    }

    private static Bitmap cutOut(Bitmap content, int size) {
        Bitmap result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        canvas.drawPath(shape(size), paint);
        content.recycle();
        return result;
    }

    /** Weich einlaufende Ecken wie bei iOS, dieselbe Form wie in docs/design/v4/symbole.py. */
    private static Path shape(int size) {
        float margin = size / 64f;
        float half = size / 2f - margin;
        float r = half * 2 * 0.2237f;
        // Eine Ecke von der waagerechten zur senkrechten Kante, Abstände von der Ecke.
        float[] corner = {1.528665f * r, 0, 1.08849f * r, 0, 0.86841f * r, 0, 0.63149f * r, 0.07491f * r,
                0.37282f * r, 0.16906f * r, 0.16906f * r, 0.37282f * r, 0.07491f * r, 0.63149f * r,
                0, 0.86841f * r, 0, 1.08849f * r, 0, 1.528665f * r};
        Path path = new Path();
        for (int quarter = 0; quarter < 4; quarter++) {
            float[] p = new float[corner.length];
            for (int i = 0; i < corner.length; i += 2) {
                float x = half - corner[i];
                float y = corner[i + 1] - half;
                for (int turn = 0; turn < quarter; turn++) {
                    float old = x;
                    x = -y;
                    y = old;
                }
                p[i] = size / 2f + x;
                p[i + 1] = size / 2f + y;
            }
            if (quarter == 0) {
                path.moveTo(p[0], p[1]);
            } else {
                path.lineTo(p[0], p[1]);
            }
            for (int i = 2; i < p.length; i += 6) {
                path.cubicTo(p[i], p[i + 1], p[i + 2], p[i + 3], p[i + 4], p[i + 5]);
            }
        }
        path.close();
        return path;
    }
}
