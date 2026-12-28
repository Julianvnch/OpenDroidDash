package app.opendroiddash.car;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.widget.ImageView;

import app.opendroiddash.Personal;
import app.opendroiddash.R;
import app.opendroiddash.util.Background;

/** Bild des Autos in der gewählten Form und Farbe. Gerechnet wird nur nach einer Änderung und beim Start. */
public final class CarImage {
    /** Links davon steht kein Auto, siehe scripts/CarStudio.java. */
    private static final int FIRST_COLUMN = 480;
    private static final int ROWS_AT_ONCE = 60;

    private static Bitmap image;
    private static String imageKey = "";

    private CarImage() {
    }

    /** Zeigt das Auto, sobald es fertig ist. Bis dahin bleibt das bisherige Bild stehen. */
    public static void show(ImageView view, boolean black) {
        Context app = view.getContext().getApplicationContext();
        MyCar car = MyCar.load(app);
        String key = car.shape + " " + car.color + " " + car.plate + " " + black;
        if (key.equals(view.getTag(R.id.scene))) {
            return;
        }
        view.setTag(R.id.scene, key);
        if (key.equals(imageKey)) {
            view.setImageBitmap(image);
            return;
        }
        Background.run(() -> render(app, car, black), rendered -> {
            image = rendered;
            imageKey = key;
            if (key.equals(view.getTag(R.id.scene))) {
                view.setImageBitmap(rendered);
            }
        });
    }

    private static Bitmap render(Context context, MyCar car, boolean black) {
        Bitmap scene = load(context, black ? car.shape.black : car.shape.studio);
        if (car.color != BodyColor.SILVER) {
            Bitmap mask = load(context, car.shape.paint);
            paint(scene, mask, car.color.shades());
            mask.recycle();
        }
        mount(context, scene, car);
        return scene;
    }

    private static Bitmap load(Context context, int id) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        options.inMutable = true;
        Bitmap bitmap = BitmapFactory.decodeResource(context.getResources(), id, options);
        // Sonst rechnet die Anzeige die Größe um, und der Ausschnitt in den Einstellungen stimmt nicht.
        bitmap.setDensity(Bitmap.DENSITY_NONE);
        return bitmap;
    }

    /** Ersetzt den Lack. Die Maske ist weiß auf dem Auto und schwach auf seiner Spiegelung im Boden. */
    private static void paint(Bitmap scene, Bitmap mask, int[] shades) {
        int width = scene.getWidth() - FIRST_COLUMN;
        int[] pixels = new int[width * ROWS_AT_ONCE];
        int[] amounts = new int[pixels.length];
        for (int top = 0; top < scene.getHeight(); top += ROWS_AT_ONCE) {
            int rows = Math.min(ROWS_AT_ONCE, scene.getHeight() - top);
            scene.getPixels(pixels, 0, width, FIRST_COLUMN, top, width, rows);
            mask.getPixels(amounts, 0, width, FIRST_COLUMN, top, width, rows);
            for (int i = 0; i < width * rows; i++) {
                int amount = amounts[i] & 0xFF;
                if (amount > 2) {
                    pixels[i] = mix(pixels[i], shades, amount);
                }
            }
            scene.setPixels(pixels, 0, width, FIRST_COLUMN, top, width, rows);
        }
    }

    private static int mix(int pixel, int[] shades, int amount) {
        int red = pixel >> 16 & 0xFF;
        int green = pixel >> 8 & 0xFF;
        int blue = pixel & 0xFF;
        int shade = shades[(red * 77 + green * 150 + blue * 29) >> 8];
        red += ((shade >> 16 & 0xFF) - red) * amount / 255;
        green += ((shade >> 8 & 0xFF) - green) * amount / 255;
        blue += ((shade & 0xFF) - blue) * amount / 255;
        return pixel & 0xFF000000 | red << 16 | green << 8 | blue;
    }

    /** Legt das Schild perspektivisch auf die Stoßstange. */
    private static void mount(Context context, Bitmap scene, MyCar car) {
        double[] corners = Personal.numbers(context.getString(car.shape.plate));
        if (corners.length != 8) {
            return; // Ein eigenes Bild ohne Kennzeichen lässt den Eintrag leer.
        }
        float[] target = new float[8];
        for (int i = 0; i < target.length; i++) {
            target[i] = (float) corners[i];
        }
        Matrix matrix = new Matrix();
        matrix.setPolyToPoly(new float[]{0, 0, PlatePainter.WIDTH, 0, PlatePainter.WIDTH, PlatePainter.HEIGHT,
                0, PlatePainter.HEIGHT}, 0, target, 0, 4);
        // Erst groß zeichnen und dann verkleinern: Direkt gezeichnet würde die Schrift pixelig.
        Bitmap sign = Bitmap.createBitmap(PlatePainter.WIDTH / 4, PlatePainter.HEIGHT / 2, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(sign);
        canvas.scale(0.25f, 0.5f);
        new PlatePainter(context).draw(canvas, car.plate, false);
        Paint shadow = new Paint();
        shadow.setShader(new LinearGradient(0, 0, PlatePainter.WIDTH, PlatePainter.HEIGHT,
                new int[]{0x4D1A2230, 0x1A1A2230, 0x421A2230}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(0, 0, PlatePainter.WIDTH, PlatePainter.HEIGHT, 16, 16, shadow);
        matrix.preScale(4, 2);
        new Canvas(scene).drawBitmap(sign, matrix, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        sign.recycle();
    }
}
