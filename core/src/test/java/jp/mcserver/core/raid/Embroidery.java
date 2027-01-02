package jp.mcserver.core.raid;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 金刺繍の型紙（`raid_species.md` §4）。
 *
 * <p>布を平らに広げた1枚の絵に、メアンダー（雷文）・月桂樹・蛇・イオニア式の柱・髑髏を描く。
 * 彫刻の側は<b>布の上の位置</b>だけを面に持たせ、{@link Vestment} がここから色を引く。
 *
 * <p>座標は布の上の長さ（単位）で、横が右へ、縦が<b>裾から上へ</b>伸びる。
 * 絵の赤は糸の明るさ、不透明度は糸の有無を表す。
 */
final class Embroidery {

    /** 1単位あたりの画素数。描く側の倍ほど細かくして、引くときに均す。 */
    private static final int DENSITY = 28;

    private static final List<Embroidery> ALL = new ArrayList<>();

    private final double left;
    private final double height;
    private final BufferedImage image;
    private final Graphics2D g;
    private final AffineTransform base;

    /** 型紙を1枚用意する。戻り値の {@link #id()} を布の上の位置の先頭へ入れる。 */
    Embroidery(double left, double right, double height) {
        this.left = left;
        this.height = height;
        image = new BufferedImage((int) Math.ceil((right - left) * DENSITY),
                (int) Math.ceil(height * DENSITY), BufferedImage.TYPE_INT_ARGB);
        g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(0, image.getHeight());
        g.scale(DENSITY, -DENSITY);
        g.translate(-left, 0);
        base = g.getTransform();
        ALL.add(this);
    }

    int id() {
        return ALL.indexOf(this);
    }

    static Embroidery get(int id) {
        return ALL.get(id);
    }

    /** その位置の {明るさ, 糸の濃さ}（0〜1）。まわりの画素をならして返す。 */
    double[] sample(double s, double h) {
        double x = (s - left) * DENSITY;
        double y = (height - h) * DENSITY;
        double bright = 0;
        double cover = 0;
        for (int i = 0; i < 4; i++) {
            int px = (int) Math.floor(x - 0.5 + i % 2);
            int py = (int) Math.floor(y - 0.5 + i / 2);
            if (px < 0 || py < 0 || px >= image.getWidth() || py >= image.getHeight()) {
                continue;
            }
            int c = image.getRGB(px, py);
            double a = (c >>> 24) / 255.0;
            cover += a / 4;
            bright += a * (c >> 16 & 255) / 255.0 / 4;
        }
        return new double[] {cover < 1e-6 ? 0 : bright / cover, cover};
    }

    // ------------------------------------------------------------------ 筆

    private void ink(double bright) {
        float k = (float) Math.max(0, Math.min(1, bright));
        g.setColor(new Color(k, k, k, 1f));
    }

    private void pen(double width) {
        g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    private void line(double... xy) {
        Path2D path = new Path2D.Double();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            path.lineTo(xy[i], xy[i + 1]);
        }
        g.draw(path);
    }

    /** 点を滑らかに繋いだ線。 */
    private static Path2D curve(double[] xy) {
        Path2D path = new Path2D.Double();
        path.moveTo(xy[0], xy[1]);
        int n = xy.length / 2;
        for (int i = 0; i + 1 < n; i++) {
            int a = Math.max(0, i - 1) * 2;
            int b = i * 2;
            int c = (i + 1) * 2;
            int d = Math.min(n - 1, i + 2) * 2;
            path.curveTo(xy[b] + (xy[c] - xy[a]) / 6, xy[b + 1] + (xy[c + 1] - xy[a + 1]) / 6,
                    xy[c] - (xy[d] - xy[b]) / 6, xy[c + 1] - (xy[d + 1] - xy[b + 1]) / 6,
                    xy[c], xy[c + 1]);
        }
        return path;
    }

    /** 線を同じ間隔の点へ直す。{x, y, 向き} の並び。 */
    private static List<double[]> steps(Path2D path, double gap) {
        List<double[]> found = new ArrayList<>();
        PathIterator it = path.getPathIterator(null, 0.01);
        double[] c = new double[6];
        double px = 0;
        double py = 0;
        double left = 0;
        for (; !it.isDone(); it.next()) {
            int kind = it.currentSegment(c);
            if (kind == PathIterator.SEG_LINETO) {
                double length = Math.hypot(c[0] - px, c[1] - py);
                double angle = Math.atan2(c[1] - py, c[0] - px);
                while (left < length) {
                    double t = left / length;
                    found.add(new double[] {px + (c[0] - px) * t, py + (c[1] - py) * t, angle});
                    left += gap;
                }
                left -= length;
            }
            px = c[0];
            py = c[1];
        }
        return found;
    }

    /** 中心を決めて、傾けて、大きさを変えて描く。 */
    Embroidery at(double x, double y, double degrees, double scale, Runnable body) {
        AffineTransform saved = g.getTransform();
        g.translate(x, y);
        g.rotate(Math.toRadians(degrees));
        g.scale(scale, scale);
        body.run();
        g.setTransform(saved);
        return this;
    }

    // ------------------------------------------------------------------ 縁

    /** 帯の幅。 */
    static final double BAND = 1.9;

    /** 横へ走るメアンダーの帯。{@code y} は帯の下の端。 */
    Embroidery band(double x0, double x1, double y) {
        ink(0.62);
        pen(0.17);
        line(x0, y + 0.10, x1, y + 0.10);
        line(x0, y + BAND - 0.10, x1, y + BAND - 0.10);
        ink(0.40);
        pen(0.07);
        line(x0, y + 0.29, x1, y + 0.29);
        line(x0, y + BAND - 0.29, x1, y + BAND - 0.29);
        int keys = Math.max(1, (int) Math.round((x1 - x0) / 1.42));
        double unit = (x1 - x0) / keys;
        for (int i = 0; i < keys; i++) {
            double x = x0 + unit * i;
            key(x, y + 0.46, unit, BAND - 0.92);
        }
        return this;
    }

    /** メアンダーの1目。外から渦を巻いて戻り、次の目へ続く。 */
    private void key(double x, double y, double w, double h) {
        double[] shape = {0, 0, 0, 1, 0.78, 1, 0.78, 0.30, 0.36, 0.30, 0.36, 0.64, 0.56, 0.64};
        double[] xy = new double[shape.length];
        for (int i = 0; i < shape.length; i += 2) {
            xy[i] = x + 0.06 + shape[i] * w;
            xy[i + 1] = y + shape[i + 1] * h;
        }
        ink(0.92);
        g.setStroke(new BasicStroke(0.15f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        line(xy);
        line(x + 0.06 - w * 0.22, y, x + 0.06, y);
        line(x + 0.06 + 0.78 * w, y, x + 0.06 + w * 0.78 + w * 0.0, y + 0.30 * h);
    }

    /** 縦へ走るメアンダーの帯。{@code x} は帯の左の端。 */
    Embroidery post(double x, double y0, double y1) {
        return at(x + BAND, y0, 90, 1, () -> band(0, y1 - y0, 0));
    }

    // ------------------------------------------------------------------ 草木

    /** 葉。原点から +X へ伸びる。 */
    private void leaf(double length, double wide, double bright) {
        Path2D shape = new Path2D.Double();
        shape.moveTo(0, 0);
        shape.curveTo(length * 0.25, wide, length * 0.65, wide * 0.8, length, 0);
        shape.curveTo(length * 0.65, -wide * 0.8, length * 0.25, -wide, 0, 0);
        ink(bright * 0.78);
        g.fill(shape);
        // 片側だけ明るい糸で縫い、中央に筋を入れる
        Path2D half = new Path2D.Double();
        half.moveTo(0, 0);
        half.curveTo(length * 0.25, wide, length * 0.65, wide * 0.8, length, 0);
        half.closePath();
        ink(bright);
        g.fill(half);
        ink(0.16);
        pen(0.045);
        line(length * 0.08, 0, length * 0.86, 0);
    }

    /** 月桂樹の枝。点を通る線に沿って、葉を左右へ出す。 */
    Embroidery laurel(double leafLength, double... xy) {
        Path2D stem = curve(xy);
        List<double[]> points = steps(stem, leafLength * 0.42);
        ink(0.55);
        pen(0.13);
        g.draw(stem);
        Random random = new Random(Math.round(xy[0] * 31 + xy[1] * 17));
        for (int i = 1; i < points.size(); i++) {
            double[] at = points.get(i);
            double t = (double) i / points.size();
            double grown = leafLength * (1.12 - 0.5 * t) * (0.88 + 0.24 * random.nextDouble());
            int side = i % 2 == 0 ? 1 : -1;
            at(at[0], at[1], Math.toDegrees(at[2]) + side * (30 + 14 * random.nextDouble()), 1,
                    () -> leaf(grown, grown * 0.17, 0.80 + 0.20 * random.nextDouble()));
            if (i % 5 == 3) {
                double a = at[2] - side * 1.2;
                ink(0.95);
                g.fill(new Ellipse2D.Double(at[0] + Math.cos(a) * 0.34 - 0.13,
                        at[1] + Math.sin(a) * 0.34 - 0.13, 0.26, 0.26));
            }
        }
        double[] end = points.get(points.size() - 1);
        return at(end[0], end[1], Math.toDegrees(end[2]), 1,
                () -> leaf(leafLength * 0.75, leafLength * 0.12, 0.95));
    }

    /** 髑髏を抱く、丸い月桂冠。 */
    Embroidery wreath(double x, double y, double degrees, double radius) {
        return at(x, y, degrees, 1, () -> {
            for (int side = -1; side <= 1; side += 2) {
                double[] xy = new double[16];
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(-90 + side * (12 + i * 21.5));
                    xy[i * 2] = Math.cos(a) * radius;
                    xy[i * 2 + 1] = Math.sin(a) * radius;
                }
                laurel(radius * 0.44, xy);
            }
            at(0, radius * 0.03, 0, radius * 0.50, this::skull);
        });
    }

    /** 髑髏。半径およそ1。 */
    private void skull() {
        Path2D bone = curve(new double[] {0, 1.05, 0.62, 0.92, 0.92, 0.45, 0.86, -0.05, 0.60, -0.36,
                0.50, -0.62, 0.42, -1.0, 0, -1.10, -0.42, -1.0, -0.50, -0.62, -0.60, -0.36, -0.86, -0.05,
                -0.92, 0.45, -0.62, 0.92, 0, 1.05});
        ink(0.84);
        g.fill(bone);
        ink(1);
        g.fill(new Ellipse2D.Double(-0.45, 0.35, 0.80, 0.55));
        ink(0.03);
        g.fill(new Ellipse2D.Double(-0.62, -0.18, 0.48, 0.50));
        g.fill(new Ellipse2D.Double(0.14, -0.18, 0.48, 0.50));
        Path2D nose = new Path2D.Double();
        nose.moveTo(0, -0.08);
        nose.lineTo(0.15, -0.44);
        nose.lineTo(-0.15, -0.44);
        nose.closePath();
        g.fill(nose);
        pen(0.05);
        line(-0.42, -0.72, 0.42, -0.72);
        for (int i = -2; i <= 2; i++) {
            line(i * 0.15, -0.56, i * 0.15, -0.94);
        }
    }

    /** 蛇。点を通る線に沿って太さが変わり、先に頭が付く。 */
    Embroidery snake(double thick, double... xy) {
        Path2D body = curve(xy);
        List<double[]> points = steps(body, 0.05);
        int n = points.size();
        for (int pass = 0; pass < 3; pass++) {
            ink(new double[] {0.34, 0.80, 1.0}[pass]);
            for (int i = 0; i < n; i++) {
                double[] at = points.get(i);
                double t = (double) i / n;
                double wide = thick * Math.min(1, 0.18 + t * 2.2) * new double[] {1, 0.76, 0.34}[pass];
                double off = pass == 2 ? thick * 0.14 : 0;
                g.fill(new Ellipse2D.Double(at[0] - Math.sin(at[2]) * off - wide / 2,
                        at[1] + Math.cos(at[2]) * off - wide / 2, wide, wide));
            }
        }
        // 鱗
        ink(0.22);
        pen(0.05);
        for (int i = 0; i < n - 8; i += 5) {
            double[] at = points.get(i);
            double t = (double) i / n;
            double wide = thick * Math.min(1, 0.18 + t * 2.2) * 0.40;
            double lean = at[2] + (i / 5 % 2 == 0 ? 2.1 : 1.05);
            line(at[0] - Math.cos(lean) * wide, at[1] - Math.sin(lean) * wide,
                    at[0] + Math.cos(lean) * wide, at[1] + Math.sin(lean) * wide);
        }
        double[] end = points.get(n - 1);
        return at(end[0], end[1], Math.toDegrees(end[2]), thick, () -> {
            ink(0.92);
            g.fill(curve(new double[] {-0.4, 0.45, 0.3, 0.66, 1.0, 0.40, 1.35, 0, 1.0, -0.40, 0.3, -0.66,
                    -0.4, -0.45, -0.4, 0.45}));
            ink(0.05);
            g.fill(new Ellipse2D.Double(0.45, 0.18, 0.24, 0.24));
            ink(0.7);
            pen(0.09);
            line(1.3, 0, 1.75, 0);
            line(1.75, 0, 2.05, 0.18);
            line(1.75, 0, 2.05, -0.18);
        });
    }

    /** 横倒しにしない、イオニア式の柱。足元の中央が原点で、高さは 1。 */
    Embroidery column(double x, double y, double degrees, double tall) {
        return at(x, y, degrees, tall, () -> {
            ink(0.62);
            g.fill(new java.awt.geom.Rectangle2D.Double(-0.185, 0, 0.37, 0.045));
            ink(0.85);
            g.fill(new java.awt.geom.Rectangle2D.Double(-0.155, 0.055, 0.31, 0.04));
            Path2D shaft = new Path2D.Double();
            shaft.moveTo(-0.115, 0.10);
            shaft.lineTo(0.115, 0.10);
            shaft.lineTo(0.095, 0.80);
            shaft.lineTo(-0.095, 0.80);
            shaft.closePath();
            ink(0.72);
            g.fill(shaft);
            ink(0.12);
            pen(0.013);
            for (int i = -2; i <= 2; i++) {
                line(i * 0.041, 0.11, i * 0.035, 0.79);
            }
            ink(0.95);
            pen(0.010);
            for (int i = -2; i <= 1; i++) {
                line(i * 0.041 + 0.015, 0.11, i * 0.035 + 0.013, 0.79);
            }
            ink(0.80);
            g.fill(new java.awt.geom.Rectangle2D.Double(-0.17, 0.82, 0.34, 0.05));
            g.fill(new java.awt.geom.Rectangle2D.Double(-0.20, 0.93, 0.40, 0.045));
            // 渦巻き
            pen(0.026);
            for (int side = -1; side <= 1; side += 2) {
                double[] xy = new double[36];
                for (int i = 0; i < 18; i++) {
                    double a = i * 0.62;
                    double r = 0.082 * (1 - i / 19.0);
                    xy[i * 2] = side * (0.165 + Math.sin(a) * r);
                    xy[i * 2 + 1] = 0.835 + Math.cos(a) * r;
                }
                ink(1);
                g.draw(curve(xy));
            }
        });
    }

    // ------------------------------------------------------------------ 花唐草

    /** 花唐草で一面を埋める。裳の柄と、黒い布の地紋に使う。 */
    Embroidery scrolls(double width) {
        Random random = new Random(20);
        // 蔓。裾から上へうねりながら伸び、左右へ巻く
        for (double x = left + 0.8; x < left + width; x += 2.5) {
            double shift = random.nextDouble() * 6;
            double[] xy = new double[(int) (height / 1.0) * 2 + 4];
            for (int i = 0; i < xy.length / 2; i++) {
                xy[i * 2] = x + 0.72 * Math.sin(i * 0.85 + shift);
                xy[i * 2 + 1] = i * 1.0 - 0.6;
            }
            Path2D vine = curve(xy);
            ink(0.62);
            pen(0.13);
            g.draw(vine);
            List<double[]> points = steps(vine, 0.62);
            for (int i = 1; i < points.size(); i++) {
                double[] at = points.get(i);
                int side = i % 2 == 0 ? 1 : -1;
                double lean = Math.toDegrees(at[2]) + side * (48 + 22 * random.nextDouble());
                double size = 0.75 + 0.5 * random.nextDouble();
                if (i % 5 == 2) {
                    at(at[0], at[1], lean, 1, () -> {
                        ink(0.62);
                        pen(0.10);
                        g.draw(curve(new double[] {0, 0, 0.55, 0.28, 0.95, 0.05, 0.82, -0.32, 0.50, -0.24,
                                0.58, 0.0}));
                    });
                } else {
                    at(at[0], at[1], lean, 1, () -> leaf(size, size * 0.27, 0.62 + 0.3 * random.nextDouble()));
                }
            }
        }
        // 花
        for (double y = 0.9; y < height; y += 2.7) {
            for (double x = left + 1.2 + (Math.round(y / 2.7) % 2) * 1.35; x < left + width; x += 2.7) {
                double fx = x + (random.nextDouble() - 0.5) * 0.9;
                double fy = y + (random.nextDouble() - 0.5) * 0.9;
                double size = 0.62 + 0.30 * random.nextDouble();
                at(fx, fy, random.nextDouble() * 72, size, () -> {
                    for (int i = 0; i < 5; i++) {
                        at(0, 0, i * 72, 1, () -> {
                            ink(0.72);
                            g.fill(new Ellipse2D.Double(0.14, -0.38, 0.86, 0.76));
                            ink(0.96);
                            g.fill(new Ellipse2D.Double(0.48, -0.24, 0.48, 0.48));
                            ink(0.24);
                            pen(0.05);
                            line(0.2, 0, 0.62, 0);
                        });
                    }
                    ink(0.28);
                    g.fill(new Ellipse2D.Double(-0.24, -0.24, 0.48, 0.48));
                    ink(1);
                    g.fill(new Ellipse2D.Double(-0.13, -0.13, 0.26, 0.26));
                });
            }
        }
        return this;
    }

    // ------------------------------------------------------------------ 共通の柄

    private static final double TILE = 24;
    /** 花唐草の1枚。横は繰り返して使う。 */
    private static final Embroidery SCROLLS = new Embroidery(0, TILE, 32).scrolls(TILE);
    /** 雷文の帯。横は繰り返して使う。 */
    private static final Embroidery KEYS = new Embroidery(0, 14.2, BAND).band(0, 14.2, 0);

    static double[] scroll(double s, double h) {
        return SCROLLS.sample(((s % TILE) + TILE) % TILE, ((h % 32) + 32) % 32);
    }

    static double[] keys(double s, double h) {
        return KEYS.sample(((s % 14.2) + 14.2) % 14.2, h);
    }
}
