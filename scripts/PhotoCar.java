import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Puts a photo of your own car on the home screen instead of the drawn one:
 * java scripts/PhotoCar.java car.png [hatch|city|sedan|suv|van] [plate=x,y,x,y,x,y,x,y] [lights=x,y,x,y]
 *
 * <p>car.png is the car alone on a transparent background, ideally seen from the front left. The result goes to personal/res
 * and replaces the given shape (default hatch), which personal_car_shape has to name. The photo keeps its own paint.
 *
 * <p>plate and lights are pixels in car.png. plate: corners of the number plate, upper left, upper right, lower right, lower
 * left; OpenDroidDash then draws your plate over the real one. lights: near and far headlight, they light up in the greeting.
 */
public class PhotoCar {
    static final int WIDTH = 1392, HEIGHT = 900, LEFT = 522, RIGHT = 1362, TOP = 92, BOTTOM = 612;

    public static void main(String[] args) throws Exception {
        String shape = "hatch", plate = "", lights = "";
        BufferedImage photo = args.length == 0 ? null : ImageIO.read(new File(args[0]));
        if (photo == null) throw new IllegalArgumentException("Usage: java scripts/PhotoCar.java car.png [shape] [plate=…] [lights=…]");
        for (int i = 1; i < args.length; i++) {
            if (args[i].startsWith("plate=")) plate = args[i].substring(6);
            else if (args[i].startsWith("lights=")) lights = args[i].substring(7);
            else if (java.util.List.of("hatch", "city", "sedan", "suv", "van").contains(args[i])) shape = args[i];
            else throw new IllegalArgumentException("Unknown: " + args[i]);
        }
        Rectangle car = bounds(photo);
        if (car.isEmpty() || car.width == photo.getWidth() && car.height == photo.getHeight() && (photo.getRGB(0, 0) >>> 24) > 200)
            throw new IllegalArgumentException("The background of " + args[0] + " has to be transparent.");
        double scale = Math.min((RIGHT - LEFT) / (double) car.width, (BOTTOM - TOP) / (double) car.height);
        double x = RIGHT - car.width * scale - car.x * scale, y = BOTTOM - (car.y + car.height) * scale;
        Path images = Files.createDirectories(Path.of("personal/res/drawable-nodpi")), values = Files.createDirectories(Path.of("personal/res/values"));
        for (String kind : new String[]{"studio", "black"})
            ImageIO.write(scene(photo, x, y, scale, kind.equals("studio")), "png", images.resolve("scene_" + shape + "_" + kind + ".png").toFile());
        // Black mask: the app must not repaint the photo.
        ImageIO.write(new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB), "png", images.resolve("scene_" + shape + "_paint.png").toFile());
        Files.writeString(values.resolve("scene_" + shape + ".xml"), "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<!-- Written by scripts/PhotoCar.java -->\n<resources>\n"
                + "    <string name=\"scene_" + shape + "_plate\" translatable=\"false\">" + moved(plate, 8, x, y, scale) + "</string>\n"
                + "    <string name=\"scene_" + shape + "_lights\" translatable=\"false\">" + moved(lights, 4, x, y, scale) + "</string>\n</resources>\n");
        System.out.println("Done. Set personal_car_shape to " + shape + " in personal/res/values/personal.xml and rebuild.");
    }

    /** Smallest box around everything that is not transparent. */
    static Rectangle bounds(BufferedImage image) {
        int west = image.getWidth(), north = image.getHeight(), east = 0, south = 0;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++)
            if ((image.getRGB(x, y) >>> 24) > 40) {
                west = Math.min(west, x); east = Math.max(east, x + 1);
                north = Math.min(north, y); south = Math.max(south, y + 1);
            }
        return new Rectangle(west, north, Math.max(0, east - west), Math.max(0, south - north));
    }

    static BufferedImage scene(BufferedImage photo, double x, double y, double scale, boolean studio) {
        BufferedImage scene = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = graphics(scene);
        // Reflection in the floor, fading out downwards
        BufferedImage mirror = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D m = graphics(mirror);
        m.drawImage(photo, new AffineTransform(scale, 0, 0, -scale, x, 2 * BOTTOM - 26 - y), null);
        m.setComposite(AlphaComposite.DstIn);
        m.setPaint(new GradientPaint(0, BOTTOM - 30, new Color(0, 0, 0, studio ? 80 : 46), 0, BOTTOM + 170, new Color(0, 0, 0, 0)));
        m.fillRect(0, 0, WIDTH, HEIGHT);
        if (studio) pool(g, (LEFT + RIGHT) / 2.0, BOTTOM - 10, 520, 90, new Color(255, 255, 255, 60));
        g.drawImage(mirror, 0, 0, null);
        pool(g, (LEFT + RIGHT) / 2.0, BOTTOM - 34, 430, 46, new Color(0, 0, 0, 210));
        g.drawImage(photo, new AffineTransform(scale, 0, 0, scale, x, y), null);
        return scene;
    }

    static Graphics2D graphics(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }

    /** Soft ellipse on the floor: light or shadow. */
    static void pool(Graphics2D g, double x, double y, double width, double height, Color color) {
        AffineTransform before = g.getTransform();
        g.translate(x, y);
        g.scale(1, height / width);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) width, new float[]{0, .55f, 1},
                new Color[]{color, new Color(color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha() / 2), new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)}));
        g.fill(new Ellipse2D.Double(-width, -width, width * 2, width * 2));
        g.setTransform(before);
    }

    static String moved(String points, int count, double x, double y, double scale) {
        if (points.isEmpty()) return "";
        String[] parts = points.split(",");
        if (parts.length != count) throw new IllegalArgumentException("Expected " + count + " numbers, got: " + points);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++)
            result.append(i == 0 ? "" : " ").append(String.format(Locale.ROOT, "%.1f", Double.parseDouble(parts[i].trim()) * scale + (i % 2 == 0 ? x : y)));
        return result.toString();
    }
}
