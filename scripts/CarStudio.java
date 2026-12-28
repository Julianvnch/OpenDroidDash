import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

/**
 * OpenDroidDash car studio: a tiny path tracer that builds the unbranded "clay model" on the home screen. No Blender, no
 * stock photos, no brand – just plain Java:
 *
 * <pre>java scripts/CarStudio.java hatch build/studio [samples] [scale]</pre>
 *
 * Shapes: hatch, city, sedan, suv, van. Writes per shape
 * <ul>
 *   <li>{@code scene_SHAPE_studio.png}  car on a softly lit floor, transparent background</li>
 *   <li>{@code scene_SHAPE_black.png}   car on black, reflection only</li>
 *   <li>{@code scene_SHAPE_paint.png}   mask: white = painted surface, used by CarImage to change the colour</li>
 *   <li>{@code scene_SHAPE.xml}         where the number plate and the headlights are in the picture</li>
 * </ul>
 * {@code scripts/car.sh} converts them and copies them into the app.
 *
 * Coordinates in metres: x to the front, y up, z to the right of the car. The camera looks at the left side.
 */
public class CarStudio {
    static final int WIDTH = 1392, HEIGHT = 900;

    // ------------------------------------------------------------------ shapes

    /** Side view and proportions of one body shape. */
    static class Shape {
        String name;
        /** Outline of the lower body and of the cabin, clockwise from the lower front. */
        double[][] body, cabin;
        double halfWidth, roofHalfWidth, belt, roof, frontAxle, rearAxle, wheel, sill, lightY, lightTilt, plateY;
        /** Door gaps as x positions at sill height and at the belt line. */
        double[][] doors;
        /** B pillar positions. */
        double[] pillars;
        double cameraDistance = 9.2, lookX = 0.05, lookY = 0.62, cameraY = 1.62;
        boolean cladding;
    }

    static Shape shape(String name) {
        Shape s = new Shape();
        s.name = name;
        switch (name) {
            case "city" -> {
                s.body = new double[][]{{1.60, .20}, {1.74, .28}, {1.79, .48}, {1.76, .68}, {1.62, .84}, {1.30, .95}, {.98, 1.02},
                        {.2, 1.04}, {-.8, 1.07}, {-1.45, 1.08}, {-1.62, .98}, {-1.70, .72}, {-1.72, .45}, {-1.66, .26}, {-1.5, .20}};
                s.cabin = new double[][]{{1.12, .90}, {.92, 1.08}, {.50, 1.37}, {.25, 1.50}, {-.15, 1.555}, {-.75, 1.55}, {-1.25, 1.49},
                        {-1.45, 1.36}, {-1.60, 1.05}, {-1.60, .90}};
                s.halfWidth = .83; s.roofHalfWidth = .60; s.belt = 1.06; s.roof = 1.555;
                s.frontAxle = 1.17; s.rearAxle = -1.13; s.wheel = .30; s.sill = .24; s.lightY = .765; s.lightTilt = .16; s.plateY = .47;
                s.doors = new double[][]{{.72, .80}, {-.52, -.62}};
                s.pillars = new double[]{-.58};
                s.lookY = .66; s.lookX = .02;
            }
            case "sedan" -> {
                s.body = new double[][]{{2.18, .20}, {2.31, .27}, {2.36, .45}, {2.33, .60}, {2.20, .71}, {1.75, .81}, {1.05, .92},
                        {.2, .97}, {-.8, 1.00}, {-1.7, 1.02}, {-2.18, 1.03}, {-2.33, .92}, {-2.36, .60}, {-2.28, .30}, {-2.1, .20}};
                s.cabin = new double[][]{{1.22, .80}, {.98, .98}, {.45, 1.25}, {.05, 1.39}, {-.40, 1.435}, {-.90, 1.41}, {-1.45, 1.27},
                        {-1.90, 1.08}, {-2.05, .98}, {-2.0, .80}};
                s.halfWidth = .91; s.roofHalfWidth = .60; s.belt = .975; s.roof = 1.435;
                s.frontAxle = 1.45; s.rearAxle = -1.40; s.wheel = .345; s.sill = .23; s.lightY = .655; s.lightTilt = .10; s.plateY = .43;
                s.doors = new double[][]{{.86, .95}, {-.18, -.20}, {-1.02, -1.15}};
                s.pillars = new double[]{-.22};
                s.lookY = .52; s.lookX = .05;
            }
            case "suv" -> {
                s.body = new double[][]{{1.98, .27}, {2.12, .36}, {2.17, .58}, {2.15, .82}, {2.02, .97}, {1.65, 1.06}, {1.05, 1.13},
                        {.2, 1.15}, {-.8, 1.18}, {-1.7, 1.20}, {-2.05, 1.16}, {-2.15, .90}, {-2.17, .55}, {-2.08, .34}, {-1.9, .27}};
                s.cabin = new double[][]{{1.24, .95}, {.98, 1.18}, {.55, 1.48}, {.22, 1.62}, {-.25, 1.675}, {-1.0, 1.66}, {-1.62, 1.59},
                        {-1.85, 1.44}, {-2.04, 1.14}, {-2.0, .95}};
                s.halfWidth = .93; s.roofHalfWidth = .65; s.belt = 1.155; s.roof = 1.675;
                s.frontAxle = 1.33; s.rearAxle = -1.33; s.wheel = .375; s.sill = .36; s.lightY = .885; s.lightTilt = .12; s.plateY = .60;
                s.doors = new double[][]{{.82, .90}, {-.18, -.21}, {-1.00, -1.16}};
                s.pillars = new double[]{-.22, -1.22};
                s.lookY = .70; s.cladding = true;
            }
            case "van" -> {
                s.body = new double[][]{{2.20, .24}, {2.34, .32}, {2.40, .55}, {2.37, .80}, {2.24, .98}, {1.95, 1.09}, {1.55, 1.17},
                        {.4, 1.19}, {-.8, 1.20}, {-2.0, 1.20}, {-2.32, 1.16}, {-2.40, .85}, {-2.40, .50}, {-2.32, .30}, {-2.1, .24}};
                s.cabin = new double[][]{{1.84, .95}, {1.60, 1.20}, {1.16, 1.60}, {.84, 1.81}, {.35, 1.90}, {-.8, 1.91}, {-1.95, 1.89},
                        {-2.22, 1.76}, {-2.34, 1.25}, {-2.32, .95}};
                s.halfWidth = .95; s.roofHalfWidth = .74; s.belt = 1.185; s.roof = 1.91;
                s.frontAxle = 1.55; s.rearAxle = -1.45; s.wheel = .35; s.sill = .30; s.lightY = .875; s.lightTilt = .14; s.plateY = .55;
                s.doors = new double[][]{{1.10, 1.16}, {.12, .10}, {-1.02, -1.04}};
                s.pillars = new double[]{.11, -1.05};
                s.lookY = .84; s.lookX = .03;
            }
            default -> {
                s.name = "hatch";
                s.body = new double[][]{{1.84, .20}, {1.98, .27}, {2.04, .46}, {2.01, .65}, {1.88, .78}, {1.50, .88}, {1.00, .97},
                        {.2, 1.00}, {-.8, 1.03}, {-1.62, 1.06}, {-1.88, 1.00}, {-1.99, .78}, {-2.01, .48}, {-1.93, .27}, {-1.75, .20}};
                s.cabin = new double[][]{{1.16, .85}, {.93, 1.03}, {.47, 1.30}, {.12, 1.435}, {-.35, 1.475}, {-.90, 1.445}, {-1.36, 1.365},
                        {-1.70, 1.22}, {-1.90, 1.02}, {-1.86, .85}};
                s.halfWidth = .89; s.roofHalfWidth = .60; s.belt = 1.005; s.roof = 1.48;
                s.frontAxle = 1.27; s.rearAxle = -1.27; s.wheel = .335; s.sill = .24; s.lightY = .715; s.lightTilt = .13; s.plateY = .45;
                s.doors = new double[][]{{.78, .86}, {-.22, -.25}, {-1.02, -1.13}};
                s.pillars = new double[]{-.26};
                s.lookY = .60;
            }
        }
        return s;
    }

    // ------------------------------------------------------------------ outlines as smooth distance fields

    /** Signed distance to a closed outline, sampled once and read back with cubic B-splines, so reflections stay smooth. */
    static class Outline {
        static final double STEP = .02;
        final double x0 = -2.9, y0 = -.4;
        final int w = 290, h = 140;
        final double[] grid = new double[w * h];

        Outline(double[][] points) {
            double[][] fine = points;
            for (int i = 0; i < 4; i++) fine = chaikin(fine);
            for (int r = 0; r < h; r++) for (int c = 0; c < w; c++) grid[r * w + c] = distance(fine, x0 + c * STEP, y0 + r * STEP);
        }

        static double[][] chaikin(double[][] p) {
            double[][] out = new double[p.length * 2][];
            for (int i = 0; i < p.length; i++) {
                double[] a = p[i], b = p[(i + 1) % p.length];
                out[i * 2] = new double[]{a[0] * .75 + b[0] * .25, a[1] * .75 + b[1] * .25};
                out[i * 2 + 1] = new double[]{a[0] * .25 + b[0] * .75, a[1] * .25 + b[1] * .75};
            }
            return out;
        }

        static double distance(double[][] p, double x, double y) {
            double best = 1e9;
            boolean in = false;
            for (int i = 0, j = p.length - 1; i < p.length; j = i++) {
                double ex = p[j][0] - p[i][0], ey = p[j][1] - p[i][1], wx = x - p[i][0], wy = y - p[i][1];
                double t = Math.max(0, Math.min(1, (wx * ex + wy * ey) / (ex * ex + ey * ey)));
                best = Math.min(best, Math.hypot(wx - ex * t, wy - ey * t));
                if (p[i][1] > y != p[j][1] > y && x < ex * (y - p[i][1]) / ey + p[i][0]) in = !in;
            }
            return in ? -best : best;
        }

        double at(double x, double y) {
            double fx = Math.max(1, Math.min(w - 3.001, (x - x0) / STEP)), fy = Math.max(1, Math.min(h - 3.001, (y - y0) / STEP));
            int c = (int) fx, r = (int) fy;
            double u = fx - c, v = fy - r, sum = 0;
            double u0 = (1 - u) * (1 - u) * (1 - u) / 6, u1 = (3 * u * u * u - 6 * u * u + 4) / 6, u3 = u * u * u / 6, u2 = 1 - u0 - u1 - u3;
            double v0 = (1 - v) * (1 - v) * (1 - v) / 6, v1 = (3 * v * v * v - 6 * v * v + 4) / 6, v3 = v * v * v / 6, v2 = 1 - v0 - v1 - v3;
            for (int k = 0; k < 4; k++) {
                int at = (r - 1 + k) * w + c - 1;
                sum += (k == 0 ? v0 : k == 1 ? v1 : k == 2 ? v2 : v3) * (u0 * grid[at] + u1 * grid[at + 1] + u2 * grid[at + 2] + u3 * grid[at + 3]);
            }
            return sum;
        }
    }

    // ------------------------------------------------------------------ geometry

    static final int PAINT = 1, GLASS = 2, TYRE = 3, RIM = 4, DARK = 5, LAMP = 6, PLATE = 7, GAP = 8, LENS = 9;

    final Shape s;
    final Outline body, cabin;

    CarStudio(Shape s) {
        this.s = s;
        body = new Outline(s.body);
        cabin = new Outline(s.cabin);
    }

    static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
    static double smooth(double a, double b, double v) { double t = clamp((v - a) / (b - a)); return t * t * (3 - 2 * t); }
    static double max(double a, double b, double k) { double h = Math.max(k - Math.abs(a - b), 0) / k; return Math.max(a, b) + h * h * h * k / 6; }
    static double min(double a, double b, double k) { return -max(-a, -b, k); }

    /** The nose and the windscreen are curved when seen from above. */
    double bow(double x, double z) {
        double q = z / s.halfWidth;
        return .20 * q * q * smooth(0, 1.9, x) - .14 * q * q * smooth(0, 1.9, -x) + .07 * q * q * q * q * smooth(1.2, 2.0, x);
    }

    /** Half width of the lower body. The hollow below the shoulder is what makes the light run along the doors. */
    double side(double x, double y) {
        double low = s.sill, up = s.belt, t = (y - low) / (up - low);
        double w = s.halfWidth;
        w -= .055 * smooth(.62, 1.15, t) + .035 * smooth(.35, -.1, t);
        w -= .034 * Math.exp(-Math.pow((t - .40) / .17, 2)) * smooth(s.frontAxle, s.frontAxle - .7, x) * smooth(s.rearAxle, s.rearAxle + .7, x);
        w += .012 * Math.exp(-Math.pow((t - .76) / .06, 2));
        double f = Math.hypot(x - s.frontAxle, y - s.wheel), r = Math.hypot(x - s.rearAxle, y - s.wheel);
        w += .022 * Math.exp(-Math.pow((Math.min(f, r) - s.wheel - .07) / .10, 2));
        double ends = Math.abs(x) - (Math.max(s.frontAxle, -s.rearAxle) + .1);
        if (ends > 0) w -= .26 * ends * ends;
        return w;
    }

    double shell(double x, double y, double z) {
        double d = max(body.at(x + bow(x, z), y), (z - side(x, y)) * .97, .16);
        double t = clamp((y - s.belt) / (s.roof - s.belt));
        double half = s.halfWidth - .085 + (s.roofHalfWidth - s.halfWidth + .085) * Math.pow(t, 1.15) - .05 * smooth(-.6, -1.9, x);
        double top = max(cabin.at(x + bow(x, z) * 1.15, y), (z - half) * .93, .13);
        return min(d, top, .045);
    }

    double wheel(double x, double y, double z, double axle, boolean rim) {
        double r = Math.hypot(x - axle, y - s.wheel), out = z - (s.halfWidth - .012);
        double R = s.wheel, inner = R * .74;
        if (!rim) {
            double tyre = max(Math.abs(out + .105) - .10, r - R, .05);
            return Math.max(tyre, inner - r);
        }
        // Rim: a lip and ten slim double spokes that bend inwards to the hub.
        double lip = Math.max(Math.abs(r - inner + .012) - .014, Math.abs(out + .10) - .095);
        double angle = Math.atan2(y - s.wheel, x - axle), part = Math.PI * 2 / 5;
        double a = angle - Math.round(angle / part) * part;
        double across = Math.abs(Math.abs(a) * r - .028 - .040 * r / R) - (.012 + .010 * (1 - r / R));
        double depth = out + .022 + .055 * smooth(R * .75, 0, r);
        double spokes = Math.max(Math.max(across, Math.abs(depth + .012) - .014), r - inner);
        double hub = max(r - .052, Math.abs(depth + .008) - .020, .02);
        double disc = Math.max(r - R * .56, Math.abs(out + .125) - .012);
        double back = Math.max(r - inner, Math.abs(out + .185) - .008);
        return Math.min(Math.min(lip, min(spokes, hub, .02)), Math.min(disc, back));
    }

    double mirror(double x, double y, double z) {
        double mx = x - cowl() + .20, my = y - s.belt - .085, mz = z - s.halfWidth - .055;
        double r = Math.sqrt(mx * mx / (.075 * .075) + my * my / (.062 * .062) + mz * mz / (.105 * .105));
        double shape = max((r - 1) * .060, -mx - .035, .02);
        double foot = Math.max(Math.max(Math.abs(mx) - .025, Math.abs(my + .055) - .012), Math.abs(mz + .09) - .07);
        return min(shape, foot, .02);
    }

    double cowl() { return s.cabin[1][0]; }

    /** Distance to the car. {@code what[0]} receives the part. */
    double map(double x, double y, double zz, int[] what) {
        double z = Math.abs(zz);
        double shell = shell(x, y, z);
        int part = PAINT;
        double front = Math.hypot(x - s.frontAxle, y - s.wheel), rear = Math.hypot(x - s.rearAxle, y - s.wheel);
        double arch = Math.max(Math.min(front, rear) - s.wheel - .045, s.halfWidth - .30 - z);
        double d = max(shell, -arch, .018);
        if (-arch > shell - .004) part = DARK;
        double flat = .27 - y > shell ? .27 - y : shell;
        if (flat > d) d = Math.max(d, s.sill - .05 - y);
        double w = 1e9;
        // Wheels and mirrors only matter close by.
        if (Math.max(Math.min(front, rear) - s.wheel, s.halfWidth - .24 - z) < d) {
            w = wheel(x, y, z, x > 0 ? s.frontAxle : s.rearAxle, false);
            if (w < d) { d = w; part = TYRE; }
            w = wheel(x, y, z, x > 0 ? s.frontAxle : s.rearAxle, true);
            if (w < d) { d = w; part = RIM; }
        }
        if (Math.sqrt(Math.pow(x - cowl() + .20, 2) + Math.pow(y - s.belt - .06, 2) + Math.pow(z - s.halfWidth, 2)) - .22 < d) {
            w = mirror(x, y, z);
            if (w < d) { d = w; part = PAINT; }
        }
        // Number plate, slightly in front of the bumper.
        if (x > 1.2 && z < .4) {
            double px = body.at(x + bow(x, z), y) - .012;
            double plate = Math.max(Math.max(px, -px - .02), Math.max(z - .26, Math.abs(y - s.plateY) - .056));
            if (plate < d) { d = plate; part = PLATE; }
        }
        if (what != null) what[0] = part == PAINT ? surface(x, y, z, shell) : part;
        return d;
    }

    /** Material of a point on the shell: glass, lights, grille, gaps or paint. */
    int surface(double x, double y, double z, double shell) {
        if (z > s.halfWidth + .005 && y > s.belt - .02) return y < s.belt + .055 && x > cowl() - .21 ? DARK : PAINT; // mirror
        double bx = x + bow(x, z), t = (y - s.belt) / (s.roof - s.belt);
        double c = cabin.at(x + bow(x, z) * 1.15, y);
        double half = s.halfWidth - .085 + (s.roofHalfWidth - s.halfWidth + .085) * Math.pow(clamp(t), 1.15);
        double sideGap = half - z; // 0 on the side windows, large in the middle of the car
        if (t > .02) {
            boolean onSide = c < -.052;
            if (onSide && t > .07 && t < .91) {
                for (double p : s.pillars) if (Math.abs(x - p + .05 * t) < .022) return DARK;
                return c < -.075 ? GLASS : DARK;
            }
            if (!onSide && sideGap > .055 && x > s.cabin[3][0] - .06 && t > .03) return sideGap > .068 ? GLASS : DARK;
            if (!onSide && sideGap > .06 && x < s.cabin[6][0] - .02 && t > .12 && t < .9) return GLASS;
        }
        // Front: slim headlights, light band, grille.
        if (x > s.frontAxle + .25) {
            double line = s.lightY + s.lightTilt * Math.pow(z / s.halfWidth, 2.2);
            double dy = y - line;
            double lamp = smooth(.34, .50, z) * .030 + .006;
            if (z < .86 && Math.abs(dy) < lamp + .010) {
                if (z > .40 && Math.abs(dy) < lamp - .004) {
                    return Math.abs(dy - lamp * .45) < .0065 || Math.abs(z - .60) < .050 && dy < lamp * .2 && dy > -lamp * .72
                            || Math.abs(z - .73) < .050 && dy < lamp * .2 && dy > -lamp * .72 ? LAMP : LENS;
                }
                return Math.abs(dy) < .0055 ? LAMP : DARK;
            }
            double low = s.sill + .02, high = s.plateY - .085;
            double edge = .60 + (y - low) * .5;
            if (y > low && y < high && z < edge) return DARK;
            if (z > .66 && z < .69 + (y - low) * .15 && y > low + .02 && y < s.plateY + .06) return DARK;
        }
        if (y < s.sill + (s.cladding ? .085 : .025)) return DARK;
        if (s.cladding && Math.min(Math.hypot(x - s.frontAxle, y - s.wheel), Math.hypot(x - s.rearAxle, y - s.wheel)) < s.wheel + .10) return DARK;
        // Gaps: doors, bonnet.
        double g = .0042;
        if (y < s.belt + .01 && z > s.halfWidth - .2) {
            for (double[] door : s.doors) {
                double k = (y - s.sill) / (s.belt - s.sill), dx = door[0] + (door[1] - door[0]) * k + .03 * Math.sin(k * Math.PI);
                double wheelGap = Math.hypot(x - s.rearAxle, y - s.wheel) - s.wheel - .17;
                if (door == s.doors[s.doors.length - 1] && k < .75 && s.doors.length > 2 && dx - s.rearAxle < s.wheel + .30) {
                    if (Math.abs(wheelGap) < g && x > s.rearAxle && y > s.sill + .05 && x < s.rearAxle + .60 && k < .62) return GAP;
                    if (k > .62 && Math.abs(x - dx) < g) return GAP;
                } else if (Math.abs(x - dx) < g && y > s.sill + .06) return GAP;
            }
            double first = s.doors[0][0], last = s.doors[s.doors.length - 1][0];
            if (Math.abs(y - s.sill - .06) < g && x < first && x > Math.max(last, s.rearAxle + s.wheel + .14)) return GAP;
            for (int i = 0; i + 1 < s.doors.length; i++) {
                double hx = s.doors[i + 1][1] + .16, hy = s.belt - .115;
                if (Math.abs(x - hx) < .085 && Math.abs(y - hy) < .0115) return Math.abs(Math.abs(y - hy) - .0095) < .002 ? GAP : PAINT;
            }
        }
        if (bx > cowl() + .02 && y > s.lightY + .06) {
            double bonnet = s.halfWidth - .135 - .10 * smooth(cowl(), 2.1, bx);
            if (Math.abs(z - bonnet) < g) return GAP;
        }
        return PAINT;
    }

    // ------------------------------------------------------------------ light

    /** Soft boxes: centre, two half axes, radiance, softness of the edge. */
    static final double[][] BOXES = {
            // overhead, along the car
            {-.5, 4.3, -.5, 3.4, 0, 0, 0, 0, 1.0, 8.4, .45},
            // long strip on the side of the camera, runs along the shoulder
            {-.6, 3.0, -6.2, 5.0, 0, 0, 0, .75, .25, 5.6, .35},
            // low side fill, brings out the doors
            {-1.0, 1.30, -7.5, 5.5, 0, 0, 0, .50, 0, .85, .9},
            // front, left of the camera
            {7.5, 2.3, .6, 0, 0, 2.3, 0, 1.0, 0, 3.0, .5},
            // reflections in the windscreen and in the side windows
            {-.9, 4.6, 3.3, 2.4, 0, 0, 0, 0, .8, 1.5, .7},
            {-6.0, 4.7, -6.2, 3.2, 0, 0, 0, .9, .2, 1.7, .8},
            // rim light from behind
            {-6.5, 2.9, 3.0, 0, 0, 3.0, 0, .9, 0, 5.0, .4},
    };

    /** Radiance of the studio in a direction. */
    static double environment(double ox, double oy, double oz, double dx, double dy, double dz) {
        double sum = dy > 0 ? .02 + .12 * dy * dy : .008;
        for (double[] b : BOXES) {
            double ux = b[3], uy = b[4], uz = b[5], vx = b[6], vy = b[7], vz = b[8];
            double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            double den = dx * nx + dy * ny + dz * nz;
            if (Math.abs(den) < 1e-9) continue;
            double t = ((b[0] - ox) * nx + (b[1] - oy) * ny + (b[2] - oz) * nz) / den;
            if (t <= 0) continue;
            double px = ox + dx * t - b[0], py = oy + dy * t - b[1], pz = oz + dz * t - b[2];
            double u = Math.abs(px * ux + py * uy + pz * uz) / (ux * ux + uy * uy + uz * uz);
            double v = Math.abs(px * vx + py * vy + pz * vz) / (vx * vx + vy * vy + vz * vz);
            if (u < 1 && v < 1) sum += b[9] * smooth(1, 1 - b[10], u) * smooth(1, 1 - b[10], v);
        }
        return sum;
    }

    // ------------------------------------------------------------------ tracing

    static class Hit { double t, x, y, z, nx, ny, nz; int part; final int[] what = new int[1]; final double[] sharp = new double[1]; }

    /** @return false if the ray misses the car */
    boolean march(double ox, double oy, double oz, double dx, double dy, double dz, double far, Hit hit) {
        // Bounding box
        double t0 = 0, t1 = far;
        double[] o = {ox, oy, oz}, d = {dx, dy, dz}, lo = {-2.6, .0, -1.2}, hi = {2.6, 2.1, 1.2};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-12) { if (o[i] < lo[i] || o[i] > hi[i]) return false; continue; }
            double a = (lo[i] - o[i]) / d[i], b = (hi[i] - o[i]) / d[i];
            t0 = Math.max(t0, Math.min(a, b));
            t1 = Math.min(t1, Math.max(a, b));
        }
        if (t0 > t1) return false;
        double t = t0;
        for (int i = 0; i < 220 && t < t1; i++) {
            double e = map(ox + dx * t, oy + dy * t, oz + dz * t, null);
            if (e < .0004) {
                hit.t = t;
                hit.x = ox + dx * t; hit.y = oy + dy * t; hit.z = oz + dz * t;
                return true;
            }
            t += e * .82;
        }
        return false;
    }

    void normal(Hit h) {
        double e = .0012;
        double a = map(h.x + e, h.y - e, h.z - e, null), b = map(h.x - e, h.y - e, h.z + e, null);
        double c = map(h.x - e, h.y + e, h.z - e, null), d = map(h.x + e, h.y + e, h.z + e, null);
        double nx = a - b - c + d, ny = -a - b + c + d, nz = -a + b - c + d, l = 1 / Math.sqrt(nx * nx + ny * ny + nz * nz);
        h.nx = nx * l; h.ny = ny * l; h.nz = nz * l;
        map(h.x, h.y, h.z, h.what);
        h.part = h.what[0];
    }

    /** Light arriving from a direction; other parts of the car are shaded roughly. */
    double incoming(double ox, double oy, double oz, double dx, double dy, double dz, Hit scratch, SplittableRandom random, int depth) {
        double floor = dy < -1e-6 ? -oy / dy : 1e9;
        if (march(ox, oy, oz, dx, dy, dz, floor, scratch)) {
            if (depth > 0) { normal(scratch); return shade(scratch, dx, dy, dz, new Hit(), random, depth - 1); }
            return .03;
        }
        if (floor < 1e8) {
            double fx = ox + dx * floor, fz = oz + dz * floor;
            return .10 * pool(fx, fz);
        }
        return environment(ox, oy, oz, dx, dy, dz);
    }

    /** Pool of light on the studio floor. */
    static double pool(double x, double z) {
        double q = Math.pow((x + .2) / 2.9, 2) + Math.pow((z + .5) / 1.9, 2);
        return smooth(1.9, 0, Math.sqrt(q)) * .55 + .45 * Math.exp(-q * 1.6);
    }

    /** Brightness of a point on the car. */
    double shade(Hit h, double dx, double dy, double dz, Hit scratch, SplittableRandom random, int depth) {
        double soft = shade(h, dx, dy, dz, scratch, random, depth, h.sharp);
        return soft + h.sharp[0];
    }

    /** @param sharp receives the clear reflection, which must not be blurred when the noise is removed */
    double shade(Hit h, double dx, double dy, double dz, Hit scratch, SplittableRandom random, int depth, double[] sharp) {
        double x = h.x, y = h.y, z = h.z, nx = h.nx, ny = h.ny, nz = h.nz;
        int part = h.part;
        sharp[0] = 0;
        if (part == LAMP) { sharp[0] = 1.9; return 0; }
        double diffuse, metal, rough, f0;
        switch (part) {
            case PAINT -> { diffuse = .17; metal = .66; rough = .27; f0 = .05; }
            case GLASS -> { diffuse = .003; metal = 0; rough = 0; f0 = .034; }
            case RIM -> { diffuse = .05; metal = .50; rough = .30; f0 = .02; }
            case TYRE -> { diffuse = .022; metal = 0; rough = .5; f0 = .012; }
            case PLATE -> { diffuse = .06; metal = 0; rough = .3; f0 = .02; }
            case LENS -> { diffuse = .02; metal = .10; rough = .2; f0 = .06; }
            case GAP -> { diffuse = .01; metal = 0; rough = .5; f0 = 0; }
            default -> { diffuse = .016; metal = 0; rough = .35; f0 = .022; }
        }
        double ox = x + nx * .004, oy = y + ny * .004, oz = z + nz * .004, sum = 0;
        double[] v = new double[3];
        // Diffuse: cosine-weighted.
        around(nx, ny, nz, 1, random, v, true);
        sum += diffuse * incoming(ox, oy, oz, v[0], v[1], v[2], scratch, random, 0);
        double cos = Math.max(0, -(dx * nx + dy * ny + dz * nz));
        double rx = dx + 2 * cos * nx, ry = dy + 2 * cos * ny, rz = dz + 2 * cos * nz;
        if (metal > 0) {
            // Base coat: blurred reflection.
            around(rx, ry, rz, rough, random, v, false);
            if (v[0] * nx + v[1] * ny + v[2] * nz > 0) sum += metal * incoming(ox, oy, oz, v[0], v[1], v[2], scratch, random, Math.min(depth, 1));
        }
        double fresnel = f0 == 0 ? 0 : f0 + (1 - f0) * Math.pow(1 - cos, 5) * (part == PAINT || part == GLASS ? .75 : .25);
        if (fresnel > 0) {
            double blur = part == PAINT || part == GLASS || part == LENS ? .006 : rough;
            around(rx, ry, rz, blur, random, v, false);
            sharp[0] = fresnel * incoming(ox, oy, oz, v[0], v[1], v[2], scratch, random, depth);
        }
        return sum;
    }

    /** Random direction around an axis. */
    static void around(double x, double y, double z, double spread, SplittableRandom random, double[] out, boolean cosine) {
        double a = random.nextDouble() * Math.PI * 2, u = random.nextDouble(), r, h;
        if (cosine) { r = Math.sqrt(u); h = Math.sqrt(1 - u); }
        else { r = spread * Math.sqrt(-Math.log(1 - u * .98)) * .7; h = 1; }
        double tx, ty, tz;
        if (Math.abs(y) < .9) { tx = z; ty = 0; tz = -x; } else { tx = 0; ty = -z; tz = y; }
        double l = 1 / Math.sqrt(tx * tx + ty * ty + tz * tz);
        tx *= l; ty *= l; tz *= l;
        double bx = y * tz - z * ty, by = z * tx - x * tz, bz = x * ty - y * tx, c = Math.cos(a) * r, d = Math.sin(a) * r;
        double vx = x * h + tx * c + bx * d, vy = y * h + ty * c + by * d, vz = z * h + tz * c + bz * d;
        l = 1 / Math.sqrt(vx * vx + vy * vy + vz * vz);
        out[0] = vx * l; out[1] = vy * l; out[2] = vz * l;
    }

    // ------------------------------------------------------------------ camera

    double camX, camY, camZ, fX, fY, fZ, rX, rZ, uX, uY, uZ, focal;
    /** Where the point the camera looks at appears in the picture. */
    double centerX, centerY;
    /** The car fills this part of the picture; left of it the app shows speed and street. */
    static final double LEFT = 522, RIGHT = 1362, TOP = 92, BOTTOM = 612;

    void camera() {
        double azimuth = Math.toRadians(47);
        camX = s.lookX + Math.cos(azimuth) * s.cameraDistance;
        camZ = -Math.sin(azimuth) * s.cameraDistance;
        camY = s.cameraY;
        fX = s.lookX - camX; fY = s.lookY - camY; fZ = -camZ;
        double l = 1 / Math.sqrt(fX * fX + fY * fY + fZ * fZ);
        fX *= l; fY *= l; fZ *= l;
        l = 1 / Math.hypot(fX, fZ);
        rX = -fZ * l; rZ = fX * l;
        uX = -rZ * fY; uY = rZ * fX - rX * fZ; uZ = rX * fY;
        // Every shape gets the same place in the picture.
        focal = 1;
        double x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
        for (double[][] outline : new double[][][]{s.body, s.cabin}) for (double[] p : outline) for (double z : new double[]{-.93, -.5, 0, .5, .93}) {
            double[] q = project(p[0] - bow(p[0], z * s.halfWidth), p[1] < .35 ? 0 : p[1], z * (outline == s.body ? s.halfWidth : s.roofHalfWidth));
            x0 = Math.min(x0, q[0]); x1 = Math.max(x1, q[0]); y0 = Math.min(y0, q[1]); y1 = Math.max(y1, q[1]);
        }
        focal = Math.min((RIGHT - LEFT) / (x1 - x0), (BOTTOM - TOP) / (y1 - y0));
        centerX = RIGHT - x1 * focal;
        centerY = BOTTOM - y1 * focal;
    }

    double[] project(double x, double y, double z) {
        double px = x - camX, py = y - camY, pz = z - camZ, depth = px * fX + py * fY + pz * fZ;
        return new double[]{centerX + (px * rX + pz * rZ) / depth * focal, centerY - (px * uX + py * uY + pz * uZ) / depth * focal};
    }

    /** Exposure, then a film-like curve with deep shadows. */
    static double tone(double v) {
        v *= 1.9;
        double t = Math.pow(clamp(v * (1 + v * .12) / (1 + v * .62)), 1 / 2.2);
        return t * .55 + .45 * t * t * (3 - 2 * t);
    }

    void render(Path folder, int samples, double scale) throws Exception {
        camera();
        int w = (int) (WIDTH * scale), h = (int) (HEIGHT * scale), grid = Math.max(1, (int) Math.round(Math.sqrt(samples)));
        BufferedImage studio = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB), black = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        BufferedImage paint = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        AtomicInteger done = new AtomicInteger();
        // Per pixel: soft light, clear reflection, coverage, painted part, lamps, light and reflection on the floor, normal
        float[][] film = new float[10][w * h];
        IntStream.range(0, h).parallel().forEach(row -> {
            SplittableRandom random = new SplittableRandom(row * 7919L + 17);
            Hit hit = new Hit(), scratch = new Hit();
            for (int col = 0; col < w; col++) {
                double soft = 0, sharp = 0, cover = 0, mask = 0, painted = 0, glow = 0, mirrored = 0, nx = 0, ny = 0, nz = 0;
                for (int i = 0; i < grid * grid; i++) {
                    double px = (col + (i % grid + random.nextDouble()) / grid) / scale - centerX, py = centerY - (row + (i / grid + random.nextDouble()) / grid) / scale;
                    double dx = fX * focal + rX * px + uX * py, dy = fY * focal + uY * py, dz = fZ * focal + rZ * px + uZ * py;
                    double l = 1 / Math.sqrt(dx * dx + dy * dy + dz * dz);
                    dx *= l; dy *= l; dz *= l;
                    double floor = dy < -1e-6 ? -camY / dy : 1e9;
                    if (march(camX, camY, camZ, dx, dy, dz, floor, hit)) {
                        normal(hit);
                        cover++;
                        mask += hit.part == PAINT ? 1 : 0;
                        painted += hit.part == PAINT ? 1 : hit.part * .1;
                        soft += Math.min(shade(hit, dx, dy, dz, scratch, random, 2, hit.sharp), 4);
                        sharp += Math.min(hit.sharp[0], 3);
                        nx += hit.nx; ny += hit.ny; nz += hit.nz;
                    } else if (floor < 40) {
                        double fx = camX + dx * floor, fz = camZ + dz * floor;
                        double[] v = new double[3];
                        // Shadow: how much of the overhead light reaches the floor.
                        around(0, 1, 0, 1, random, v, true);
                        double open = march(fx, .002, fz, v[0], v[1], v[2], 1e9, scratch) ? 0 : 1;
                        glow += pool(fx, fz) * open;
                        // Polished floor, more blurred with distance.
                        around(dx, -dy, dz, .012, random, v, false);
                        if (march(fx, .002, fz, v[0], v[1], v[2], 1e9, hit)) {
                            normal(hit);
                            double fade = .24 * smooth(.95, .0, hit.y);
                            double value = Math.min(shade(hit, v[0], v[1], v[2], scratch, random, 0), 2) * fade;
                            mirrored += value;
                            mask += hit.part == PAINT ? .8 * fade / .24 * .5 : 0;
                        }
                    }
                }
                double n = grid * grid;
                double c = Math.max(cover, 1e-6);
                double[] all = {soft / c, sharp / c, cover / n, painted / c, glow / n, mirrored / n, nx / c, ny / c, nz / c, 0};
                for (int i = 0; i < all.length; i++) film[i][row * w + col] = (float) all[i];
                int m = (int) Math.round(255 * clamp(mask / n));
                paint.setRGB(col, row, m << 16 | m << 8 | m);
            }
            int ready = done.incrementAndGet();
            if (ready % (h / 10) == 0) System.err.print(ready * 100 / h + "% ");
        });
        System.err.println();
        dots(film, w, h);
        for (int step = 1; step <= 4; step *= 2) film[0] = calm(film, 0, w, h, step, true);
        for (int step = 1; step <= 8; step *= 2) film[4] = calm(film, 4, w, h, step, false);
        for (int step = 1; step <= 2; step *= 2) film[5] = calm(film, 5, w, h, step, false);
        for (int i = 0; i < w * h; i++) {
            studio.setRGB(i % w, i / w, pixel(film[0][i] + film[1][i], film[2][i], film[5][i], film[4][i] * .050));
            black.setRGB(i % w, i / w, pixel(film[0][i] + film[1][i], film[2][i], film[5][i], 0));
        }
        Files.createDirectories(folder);
        save(studio, folder, "studio");
        save(black, folder, "black");
        save(paint, folder, "paint");
        Files.writeString(folder.resolve("scene_" + s.name + ".xml"), positions());
    }

    /** Single pixels that differ from all their neighbours of the same material are noise. */
    static void dots(float[][] film, int w, int h) {
        for (int layer = 0; layer < 2; layer++) {
            float[] in = film[layer].clone();
            for (int row = 1; row < h - 1; row++) for (int col = 1; col < w - 1; col++) {
                int at = row * w + col, n = 0;
                if (film[2][at] <= 0) continue;
                float[] near = new float[8];
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int to = at + dy * w + dx;
                    if (to != at && film[2][to] > 0 && Math.abs(film[3][to] - film[3][at]) < .3) near[n++] = in[to];
                }
                if (n < 5) continue;
                java.util.Arrays.sort(near, 0, n);
                film[layer][at] = Math.max(near[1], Math.min(near[n - 2], in[at]));
            }
        }
    }

    /** Removes noise without crossing edges: neighbours count if they are the same material and face the same way. */
    static float[] calm(float[][] film, int layer, int w, int h, int step, boolean car) {
        float[] in = film[layer], out = new float[in.length];
        double[] kernel = {.0625, .25, .375, .25, .0625};
        IntStream.range(0, h).parallel().forEach(row -> {
            for (int col = 0; col < w; col++) {
                int at = row * w + col;
                boolean onCar = film[2][at] > 0;
                if (onCar != car && (car || film[2][at] >= 1)) { out[at] = in[at]; continue; }
                double sum = 0, weights = 0;
                for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) {
                    int r = row + dy * step, c = col + dx * step;
                    if (r < 0 || c < 0 || r >= h || c >= w) continue;
                    int to = r * w + c;
                    double weight = kernel[dy + 2] * kernel[dx + 2], delta = in[to] - in[at];
                    if (car) {
                        if (film[2][to] <= 0) continue;
                        double a = film[6][to] - film[6][at], b = film[7][to] - film[7][at], d = film[8][to] - film[8][at], m = film[3][to] - film[3][at];
                        weight *= Math.exp(-(a * a + b * b + d * d) / .006 - m * m / .02 - delta * delta / (.02 + Math.pow(Math.max(in[at], in[to]), 2) * (step == 1 ? 3 : .6)));
                    } else {
                        if (film[2][to] > 0) continue;
                        double level = Math.max(in[at], in[to]) + .02;
                        weight *= Math.exp(-delta * delta / (level * level * (layer == 4 ? .35 : .10)));
                    }
                    sum += weight * in[to];
                    weights += weight;
                }
                out[at] = weights > 0 ? (float) (sum / weights) : in[at];
            }
        });
        return out;
    }

    void save(BufferedImage image, Path folder, String kind) throws Exception {
        ImageIO.write(image, "png", new File(folder.toFile(), "scene_" + s.name + "_" + kind + ".png"));
    }

    /** The car is opaque, light on the floor is laid over whatever is behind it. */
    static int pixel(double car, double cover, double mirrored, double glow) {
        double c = cover > 0 ? tone(car) : 0, floor = cover < 1 ? tone((mirrored + glow) / (1 - cover)) : 0;
        double floorAlpha = floor * (1 - cover), alpha = clamp(cover + floorAlpha);
        if (alpha < .004) return 0;
        double value = clamp((c * cover + floorAlpha) / alpha);
        int r = (int) Math.round(255 * clamp(value * .985)), g = (int) Math.round(255 * clamp(value * .994)), b = (int) Math.round(255 * clamp(value * 1.018));
        return (int) Math.round(alpha * 255) << 24 | r << 16 | g << 8 | b;
    }

    /** Finds the outer surface of the nose at a height and a distance from the middle. */
    double nose(double y, double z) {
        double x = 2.9;
        for (int i = 0; i < 400; i++) { double d = map(x, y, z, null); if (d < .0005) break; x -= Math.max(d * .7, .0002); }
        return x;
    }

    String positions() {
        List<String> plate = new ArrayList<>(), lights = new ArrayList<>();
        // Corners as seen from the front: upper left, upper right, lower right, lower left.
        for (double[] c : new double[][]{{.056, .26}, {.056, -.26}, {-.056, -.26}, {-.056, .26}}) {
            double[] p = project(nose(s.plateY + c[0] * .97, Math.abs(c[1]) * .995), s.plateY + c[0], c[1]);
            plate.add(String.format(Locale.ROOT, "%.1f", p[0]));
            plate.add(String.format(Locale.ROOT, "%.1f", p[1]));
        }
        for (double z : new double[]{-.66, .66}) {
            double y = s.lightY + s.lightTilt * Math.pow(Math.abs(z) / s.halfWidth, 2.2);
            double[] p = project(nose(y, Math.abs(z)), y, z);
            lights.add(String.format(Locale.ROOT, "%.1f", p[0]));
            lights.add(String.format(Locale.ROOT, "%.1f", p[1]));
        }
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<!-- Written by scripts/CarStudio.java. Pixels in the 1392 x 900 picture. -->\n<resources>\n"
                + "    <!-- Number plate: upper left, upper right, lower right, lower left, x and y each. -->\n"
                + "    <string name=\"scene_" + s.name + "_plate\" translatable=\"false\">" + String.join(" ", plate) + "</string>\n"
                + "    <!-- Headlights: near and far one. -->\n"
                + "    <string name=\"scene_" + s.name + "_lights\" translatable=\"false\">" + String.join(" ", lights) + "</string>\n</resources>\n";
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) { System.err.println("java scripts/CarStudio.java hatch|city|sedan|suv|van FOLDER [samples] [scale]"); System.exit(1); }
        long began = System.nanoTime();
        new CarStudio(shape(args[0])).render(Path.of(args[1]), args.length > 2 ? Integer.parseInt(args[2]) : 64, args.length > 3 ? Double.parseDouble(args[3]) : 1);
        System.err.printf("%s: %.0f s%n", args[0], (System.nanoTime() - began) / 1e9);
    }
}
