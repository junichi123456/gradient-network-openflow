package jp.mcserver.core.raid;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

/**
 * 彫刻（{@link Sculpture}）をリソースパックのモデルと1枚の絵へ焼く（`raid_model_spec.md` §8）。
 *
 * <p><b>1つの面を、厚みの無い1つの要素にする。</b>要素の回転はどの角度でも取れるため
 * （26.x の書き方。{@code x}・{@code y}・{@code z} を直接書く）、傾いた面もそのまま置ける。
 * 多角形の輪郭は絵の透明部分で切り抜く。
 *
 * <p>絵には次を焼き込む。
 * <ul>
 *   <li>素材の模様（石目・ひび・縁の擦れ・布の襞）</li>
 *   <li><b>隙間の影</b>（同じ部位の塊どうしが遮る量を実際に光線で測る）</li>
 *   <li><b>陰影の補正</b>。Minecraft は傾いた面の明るさを最も近い軸の向きで決めるため、
 *       そのままでは隣り合う斜面が同じ明るさになり、面取りが見えない。
 *       本来の明るさとの比を絵に掛けておく</li>
 * </ul>
 */
final class SculptureBaker {

    /** 1単位あたりの画素数。1ブロックでは 96 画素になる。 */
    private static final int DENSITY = 6;

    /** 絵の中で面どうしを離す画素数。隣の色のにじみを防ぐ。 */
    private static final int PADDING = 2;

    /** 影を測る細かさ（1単位あたりの点数）と光線の本数・届く距離（単位）。 */
    private static final int SHADOW_DENSITY = 2;
    private static final int SHADOW_RAYS = 28;
    private static final double SHADOW_REACH = 7;

    private static final double[] LIGHT_0 = Sculpture.normalize(Sculpture.p(0.2, 1, -0.7));
    private static final double[] LIGHT_1 = Sculpture.normalize(Sculpture.p(-0.2, 1, 0.7));

    private final String texture;
    private final List<Part> parts = new ArrayList<>();

    /**
     * @param texture 絵の名前（{@code item/...}）
     */
    SculptureBaker(String texture) {
        this.texture = texture;
    }

    /**
     * 部位を1つ足す。
     *
     * @param file     書き出すモデルの場所（拡張子なし）
     * @param comment  モデルに残す覚え書き
     * @param scale    描く縮尺の分母（描画側が同じ倍率で戻す）
     * @param rotation 普段の姿勢での向き（度、XYZ 順）。陰影の補正に使う
     */
    void add(Path file, String comment, Sculpture sculpture, double scale, Vec3 rotation) {
        List<Panel> panels = new ArrayList<>();
        double[] world = Sculpture.compose(0, 0, 0, rotation.x(), rotation.y(), rotation.z());
        List<Sculpture.Solid> solids = sculpture.solids();
        for (Sculpture.Solid solid : solids) {
            for (Sculpture.Face face : solid.faces()) {
                if (!hidden(face, solid, solids)) {
                    panels.add(new Panel(face, solid, world));
                }
            }
        }
        parts.add(new Part(file, comment, solids, panels, scale));
    }

    private record Part(Path file, String comment, List<Sculpture.Solid> solids,
                        List<Panel> panels, double scale) {
    }

    /** 面1枚ぶんの割り付け。 */
    private static final class Panel {
        final Sculpture.Face face;
        final Sculpture.Solid solid;
        final double[] u;
        final double[] v;
        final double[] middle;
        final double[][] outline;
        final int width;
        final int height;
        final double tone;
        final double depth;
        /** 辺ごとの、隣の面との折れ具合（0〜1）。ほぼ平らに続く辺には縁の光を入れない。 */
        final double[] fold;
        int x;
        int y;

        Panel(Sculpture.Face face, Sculpture.Solid solid, double[] world) {
            this.face = face;
            this.solid = solid;
            this.v = Sculpture.up(face.normal());
            this.u = Sculpture.cross(v, face.normal());
            double minU = Double.MAX_VALUE;
            double maxU = -Double.MAX_VALUE;
            double minV = Double.MAX_VALUE;
            double maxV = -Double.MAX_VALUE;
            for (double[] corner : face.corners()) {
                minU = Math.min(minU, Sculpture.dot(corner, u));
                maxU = Math.max(maxU, Sculpture.dot(corner, u));
                minV = Math.min(minV, Sculpture.dot(corner, v));
                maxV = Math.max(maxV, Sculpture.dot(corner, v));
            }
            double cu = (minU + maxU) / 2;
            double cv = (minV + maxV) / 2;
            this.middle = new double[3];
            for (int i = 0; i < 3; i++) {
                middle[i] = u[i] * cu + v[i] * cv + face.normal()[i] * face.offset();
            }
            this.outline = new double[face.corners().size()][];
            for (int i = 0; i < outline.length; i++) {
                double[] corner = face.corners().get(i);
                outline[i] = new double[] {Sculpture.dot(corner, u) - cu,
                        Sculpture.dot(corner, v) - cv};
            }
            // 半画素ずつ広げ、隣の面との間に隙間が見えないようにする
            this.width = (int) Math.ceil((maxU - minU) * DENSITY) + 1;
            this.height = (int) Math.ceil((maxV - minV) * DENSITY) + 1;
            double real = shade(Sculpture.apply(world, face.normal()));
            double drawn = light(Sculpture.apply(world, nearestAxis(face.normal())));
            this.tone = real / drawn;
            this.depth = real;
            this.fold = new double[outline.length];
            for (int i = 0; i < outline.length; i++) {
                fold[i] = fold(face, solid, face.corners().get(i),
                        face.corners().get((i + 1) % outline.length));
            }
        }

        private static double fold(Sculpture.Face face, Sculpture.Solid solid,
                                   double[] a, double[] b) {
            for (Sculpture.Face other : solid.faces()) {
                if (other != face && touches(other, a) && touches(other, b)) {
                    double angle = Math.toDegrees(Math.acos(Math.max(-1,
                            Math.min(1, Sculpture.dot(face.normal(), other.normal())))));
                    return Math.max(0, Math.min(1, (angle - 14) / 22));
                }
            }
            return 1;
        }

        private static boolean touches(Sculpture.Face face, double[] corner) {
            for (double[] other : face.corners()) {
                if (Sculpture.distance(other, corner) < 1e-3) {
                    return true;
                }
            }
            return false;
        }

        /** 縁の光の強さ（0〜1）。はっきり折れた辺のすぐ内側だけが光る。 */
        double edge(double[] q) {
            double strongest = 0;
            for (int i = 0; i < outline.length; i++) {
                double[] a = outline[i];
                double[] b = outline[(i + 1) % outline.length];
                double ex = b[0] - a[0];
                double ey = b[1] - a[1];
                double gap = (ex * (q[1] - a[1]) - ey * (q[0] - a[0])) / Math.hypot(ex, ey);
                if (gap < 0.17) {
                    strongest = Math.max(strongest, fold[i]);
                }
            }
            return strongest;
        }

        /** 画素の中心の、面の中での位置（単位）。 */
        double[] local(int px, int py) {
            return new double[] {(px + 0.5 - width / 2.0) / DENSITY,
                    (height / 2.0 - py - 0.5) / DENSITY};
        }

        double[] space(double[] local) {
            double[] q = new double[3];
            for (int i = 0; i < 3; i++) {
                q[i] = middle[i] + u[i] * local[0] + v[i] * local[1];
            }
            return q;
        }

        /** 輪郭までの距離。内側が正。 */
        double inset(double[] q) {
            double nearest = Double.MAX_VALUE;
            for (int i = 0; i < outline.length; i++) {
                double[] a = outline[i];
                double[] b = outline[(i + 1) % outline.length];
                double ex = b[0] - a[0];
                double ey = b[1] - a[1];
                double length = Math.hypot(ex, ey);
                nearest = Math.min(nearest,
                        (ex * (q[1] - a[1]) - ey * (q[0] - a[0])) / length);
            }
            return nearest;
        }
    }

    // ------------------------------------------------------------------ 書き出し

    /** 絵を1枚にまとめ、モデルと一緒に書き出す。 */
    void write(Path textures) throws IOException {
        List<Panel> all = new ArrayList<>();
        parts.forEach(part -> all.addAll(part.panels()));
        int size = pack(all);
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (Part part : parts) {
            IntStream.range(0, part.panels().size()).parallel()
                    .forEach(i -> paint(image, part, part.panels().get(i), i));
        }
        Path file = textures.resolve(texture + ".png");
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "png", file.toFile());
        int used = 0;
        for (Panel panel : all) {
            used += panel.width * panel.height;
        }
        System.out.printf(Locale.ROOT, "[%s] %d×%d（使用率 %d%%）、面 %d 枚%n", texture,
                size, size, used * 100L / ((long) size * size), all.size());
        for (Part part : parts) {
            Files.createDirectories(part.file().getParent());
            Files.writeString(part.file(), model(part, size), StandardCharsets.UTF_8);
            System.out.printf("  %-28s 塊 %3d / 面 %4d%n", part.file().getFileName(),
                    part.solids().size(), part.panels().size());
        }
    }

    /** 背の高い順に棚へ並べる。入らなければ1段大きい正方形でやり直す。 */
    private static int pack(List<Panel> panels) {
        List<Panel> ordered = new ArrayList<>(panels);
        ordered.sort((a, b) -> b.height != a.height ? b.height - a.height : b.width - a.width);
        for (int size = 128; size <= 4096; size *= 2) {
            int x = PADDING;
            int y = PADDING;
            int shelf = 0;
            boolean fits = true;
            for (Panel panel : ordered) {
                if (x + panel.width + PADDING > size) {
                    x = PADDING;
                    y += shelf + PADDING;
                    shelf = 0;
                }
                if (y + panel.height + PADDING > size || panel.width + PADDING * 2 > size) {
                    fits = false;
                    break;
                }
                panel.x = x;
                panel.y = y;
                x += panel.width + PADDING;
                shelf = Math.max(shelf, panel.height);
            }
            if (fits) {
                return size;
            }
        }
        throw new IllegalStateException("絵が大きくなりすぎる");
    }

    private String model(Part part, int size) {
        StringBuilder json = new StringBuilder();
        json.append("{\n  \"__comment\": \"").append(part.comment())
                .append(" / 自動生成（core の ModelPack）\",\n");
        json.append("  \"textures\": { \"skin\": \"").append(texture)
                .append("\", \"particle\": \"#skin\" },\n  \"elements\": [\n");
        List<String> elements = new ArrayList<>();
        for (Panel panel : part.panels()) {
            elements.add(element(panel, part.scale(), size));
        }
        return json.append(String.join(",\n", elements)).append("\n  ]\n}\n").toString();
    }

    private static String element(Panel panel, double scale, int size) {
        double[] at = new double[3];
        for (int i = 0; i < 3; i++) {
            at[i] = 8 + panel.middle[i] / scale;
        }
        double halfWidth = panel.width / 2.0 / DENSITY / scale;
        double halfHeight = panel.height / 2.0 / DENSITY / scale;
        double[] from = {at[0] - halfWidth, at[1] - halfHeight, at[2]};
        double[] to = {at[0] + halfWidth, at[1] + halfHeight, at[2]};
        for (int i = 0; i < 3; i++) {
            if (from[i] < Appearance.MODEL_MIN || to[i] > Appearance.MODEL_MAX) {
                throw new IllegalStateException("モデルの座標に収まらない: "
                        + from[i] + "〜" + to[i] + "（縮尺の分母を上げること）");
            }
        }
        double[] turn = eulerZyx(panel.u, panel.v, panel.face.normal());
        double k = 16.0 / size;
        String light = panel.face.finish().glows() ? ", \"light_emission\": 15" : "";
        return "    { \"from\": " + triple(from) + ", \"to\": " + triple(to)
                + ", \"rotation\": { \"origin\": " + triple(at) + ", \"x\": " + number(turn[0])
                + ", \"y\": " + number(turn[1]) + ", \"z\": " + number(turn[2]) + " }" + light
                + ", \"faces\": { \"south\": { \"uv\": [" + number(panel.x * k) + ", "
                + number(panel.y * k) + ", " + number((panel.x + panel.width) * k) + ", "
                + number((panel.y + panel.height) * k) + "], \"texture\": \"#skin\" } } }";
    }

    /** 列が u・v・法線の回転を、Rz·Ry·Rx の角（度）へ分ける。モデルの要素の回転と同じ順序。 */
    static double[] eulerZyx(double[] u, double[] v, double[] n) {
        double y = Math.asin(Math.max(-1, Math.min(1, -u[2])));
        double x;
        double z = 0;
        if (Math.abs(u[2]) > 1 - 1e-7) {
            x = Math.atan2(u[2] < 0 ? v[0] : -v[0], v[1]);
        } else {
            x = Math.atan2(v[2], n[2]);
            z = Math.atan2(u[1], u[0]);
        }
        return new double[] {Math.toDegrees(x), Math.toDegrees(y), Math.toDegrees(z)};
    }

    private static String triple(double[] values) {
        return "[" + number(values[0]) + ", " + number(values[1]) + ", " + number(values[2]) + "]";
    }

    private static String number(double value) {
        double rounded = Math.round(value * 10000) / 10000.0;
        return rounded == Math.rint(rounded) ? String.valueOf((long) rounded)
                : String.valueOf(rounded);
    }

    // ------------------------------------------------------------------ 光と影

    /** Minecraft がエンティティへ当てる光（{@code light.glsl}）と同じ式。 */
    private static double light(double[] normal) {
        return Math.min(1, 0.4 + 0.6 * (Math.max(0, Sculpture.dot(LIGHT_0, normal))
                + Math.max(0, Sculpture.dot(LIGHT_1, normal))));
    }

    /**
     * 描きたい明るさ。面取りの一枚一枚が見分けられるよう、本来の光より傾きの差を強調する。
     *
     * <p>斜め上から当たる光を基本に、下を向く面を深く沈める。前後は対称にしてある
     * （どちらから見ても同じ密度で見えるように）。左右はわずかに変え、同じ形の単調さを避ける。
     *
     * <p>前後を向く面には、Minecraft の光が最大でも約0.74しか当たらない。目標をそれより高く
     * 取ると、上を向いた前面がすべて上限に張り付いて質感が消えるため、正面をその下に置く。
     */
    private static double shade(double[] n) {
        double up = Math.max(0, n[1]);
        double down = Math.max(0, -n[1]);
        double value = 0.41 + 0.29 * Math.pow(Math.abs(n[2]), 1.4) + 0.22 * up
                + 0.24 * up * up * up * up - 0.36 * down + 0.05 * n[0];
        return Math.max(0.19, value);
    }

    private static double[] nearestAxis(double[] n) {
        int best = 0;
        for (int i = 1; i < 3; i++) {
            if (Math.abs(n[i]) > Math.abs(n[best]) + 1e-9) {
                best = i;
            }
        }
        double[] axis = new double[3];
        axis[best] = Math.signum(n[best]);
        return axis;
    }

    /** ほかの塊に完全に埋もれた面か。描いても見えないので捨てる。 */
    private static boolean hidden(Sculpture.Face face, Sculpture.Solid own,
                                  List<Sculpture.Solid> solids) {
        for (Sculpture.Solid other : solids) {
            if (other == own || other.finish().translucent()) {
                continue;
            }
            boolean inside = true;
            for (double[] corner : face.corners()) {
                if (!other.contains(corner, 0.02)) {
                    inside = false;
                    break;
                }
            }
            if (inside) {
                return true;
            }
        }
        return false;
    }

    /** その点がどれだけ開けているか（0〜1）。同じ部位の塊が遮る量を測る。 */
    private static double openness(double[] at, double[] normal, Sculpture.Solid own,
                                   List<Sculpture.Solid> solids, double[][] rays) {
        double[] v = Sculpture.up(normal);
        double[] u = Sculpture.cross(v, normal);
        double[] start = new double[3];
        for (int i = 0; i < 3; i++) {
            start[i] = at[i] + normal[i] * 0.06;
        }
        double open = 0;
        for (double[] ray : rays) {
            double[] d = new double[3];
            for (int i = 0; i < 3; i++) {
                d[i] = u[i] * ray[0] + v[i] * ray[1] + normal[i] * ray[2];
            }
            double nearest = SHADOW_REACH;
            for (Sculpture.Solid solid : solids) {
                if (solid == own || solid.finish().translucent() || solid.contains(start, 0)
                        || Sculpture.distance(solid.center(), start)
                                > solid.radius() + nearest) {
                    continue;
                }
                nearest = Math.min(nearest, hit(solid, start, d, nearest));
            }
            open += nearest / SHADOW_REACH;
        }
        return open / rays.length;
    }

    private static double hit(Sculpture.Solid solid, double[] start, double[] d, double limit) {
        double near = 0;
        double far = limit;
        for (Sculpture.Face face : solid.faces()) {
            double speed = Sculpture.dot(face.normal(), d);
            double gap = face.offset() - Sculpture.dot(face.normal(), start);
            if (Math.abs(speed) < 1e-9) {
                if (gap < 0) {
                    return limit;
                }
            } else if (speed < 0) {
                near = Math.max(near, gap / speed);
            } else {
                far = Math.min(far, gap / speed);
            }
            if (near > far) {
                return limit;
            }
        }
        return near;
    }

    private static final double[][] RAYS = rays();

    /** 面の正面ほど密な光線の束。 */
    private static double[][] rays() {
        double[][] rays = new double[SHADOW_RAYS][];
        for (int i = 0; i < SHADOW_RAYS; i++) {
            double r = Math.sqrt((i + 0.5) / SHADOW_RAYS);
            double angle = i * 2.399963;
            rays[i] = new double[] {r * Math.cos(angle), r * Math.sin(angle),
                    Math.sqrt(1 - r * r)};
        }
        return rays;
    }

    private static double[][] shadow(Panel panel, List<Sculpture.Solid> solids) {
        int columns = Math.max(2, panel.width * SHADOW_DENSITY / DENSITY + 1);
        int rows = Math.max(2, panel.height * SHADOW_DENSITY / DENSITY + 1);
        double[][] map = new double[rows][columns];
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                double[] local = {
                        ((double) column / (columns - 1) - 0.5) * panel.width / DENSITY,
                        (0.5 - (double) row / (rows - 1)) * panel.height / DENSITY};
                map[row][column] = openness(panel.space(clamp(panel, local)),
                        panel.face.normal(), panel.solid, solids, RAYS);
            }
        }
        return map;
    }

    /** 輪郭の外の点は、中心へ寄せて内側の値を使う。 */
    private static double[] clamp(Panel panel, double[] q) {
        double[] moved = q;
        double[] center = new double[2];
        for (double[] corner : panel.outline) {
            center[0] += corner[0] / panel.outline.length;
            center[1] += corner[1] / panel.outline.length;
        }
        for (int i = 0; i < 12 && panel.inset(moved) < 0; i++) {
            moved = new double[] {moved[0] * 0.8 + center[0] * 0.2,
                    moved[1] * 0.8 + center[1] * 0.2};
        }
        return moved;
    }

    private static double sample(double[][] map, double x, double y) {
        double fx = Math.max(0, Math.min(map[0].length - 1.001, x * (map[0].length - 1)));
        double fy = Math.max(0, Math.min(map.length - 1.001, y * (map.length - 1)));
        int ix = (int) fx;
        int iy = (int) fy;
        double tx = fx - ix;
        double ty = fy - iy;
        return (map[iy][ix] * (1 - tx) + map[iy][ix + 1] * tx) * (1 - ty)
                + (map[iy + 1][ix] * (1 - tx) + map[iy + 1][ix + 1] * tx) * ty;
    }

    // ------------------------------------------------------------------ 塗り

    private void paint(BufferedImage image, Part part, Panel panel, int index) {
        Sculpture.Finish finish = panel.face.finish();
        Random random = new Random(texture.hashCode() * 31L
                + part.comment().hashCode() * 7L + index);
        double[][] shadow = finish.glows() ? null : shadow(panel, part.solids());
        List<double[]> cracks = finish == Sculpture.Finish.IVORY
                || finish == Sculpture.Finish.STONE ? cracks(panel, random) : List.of();
        double seamShift = random.nextDouble() * 4;
        long cellSeed = random.nextLong();
        for (int py = 0; py < panel.height; py++) {
            for (int px = 0; px < panel.width; px++) {
                double[] q = panel.local(px, py);
                double inset = panel.inset(q);
                if (inset < -0.75 / DENSITY) {
                    continue;
                }
                double[] color = color(finish, panel, q, inset, cracks, seamShift, cellSeed);
                if (!finish.glows()) {
                    double open = sample(shadow, (px + 0.5) / panel.width,
                            (py + 0.5) / panel.height);
                    // 隙間は黒ではなく紫へ沈める（空の色が回り込む）
                    double dark = Math.pow(1 - open, 1.15);
                    color[0] *= (1 - 0.86 * dark) * panel.tone;
                    color[1] *= (1 - 0.88 * dark) * panel.tone;
                    color[2] *= (1 - 0.78 * dark) * panel.tone;
                }
                // 明るすぎる色は、色味を保ったまま上限へ収める
                double peak = Math.max(color[0], Math.max(color[1], color[2]));
                double limit = finish.glows() ? 255 : 230;
                if (peak > limit) {
                    // 上限の手前からなだらかに寄せ、ひびや目地の濃淡を残す
                    double soft = limit + (255 - limit) * (1 - Math.exp((limit - peak) / 40));
                    for (int i = 0; i < 3; i++) {
                        color[i] *= soft / peak;
                    }
                }
                int alpha = (int) Math.round(color[3]);
                int rgb = channel(color[0]) << 16 | channel(color[1]) << 8 | channel(color[2]);
                synchronized (image) {
                    image.setRGB(panel.x + px, panel.y + py, alpha << 24 | rgb);
                }
            }
        }
    }

    private static int channel(double value) {
        return (int) Math.max(0, Math.min(255, Math.round(value)));
    }

    /** 素材ごとの色（赤・緑・青・不透明度）。 */
    private static double[] color(Sculpture.Finish finish, Panel panel, double[] q, double inset,
                                  List<double[]> cracks, double shift, long seed) {
        double fine = noise(seed, Math.floor(q[0] * 2), Math.floor(q[1] * 2));
        double coarse = noise(seed + 1, Math.floor((q[0] + shift) / 2.5),
                Math.floor((q[1] + shift) / 2.5));
        switch (finish) {
            case IVORY -> {
                double k = 1 + (fine - 0.5) * 0.07 + (coarse - 0.5) * 0.09;
                double row = Math.floor((q[1] + shift) / 4.2);
                double brick = (q[1] + shift) - row * 4.2;
                double column = q[0] + shift + noise(seed + 2, row, 0) * 5.5;
                double joint = column - Math.floor(column / 5.5) * 5.5;
                if ((brick < 0.17 && noise(seed + 3, row, Math.floor(column / 5.5)) > 0.2)
                        || (joint < 0.17 && noise(seed + 4, row, Math.floor(column / 5.5)) > 0.35)) {
                    k *= 0.80;
                }
                // 石の一枚ごとに、わずかに明るさを変える
                k *= 0.95 + 0.10 * noise(seed + 6, row, Math.floor(column / 5.5));
                k *= crack(cracks, q, 0.8);
                k *= 1 + 0.26 * panel.edge(q);
                // 明るい面は暖かい白、暗い面は紫がかった灰。影の中の色味を揃える
                double warm = Math.max(0, Math.min(1, (panel.depth - 0.3) / 0.4));
                return new double[] {242 * k, (212 + 8 * warm) * k, (227 - 5 * warm) * k, 255};
            }
            case STONE -> {
                double k = 1 + (fine - 0.5) * 0.14 + (coarse - 0.5) * 0.16;
                k *= crack(cracks, q, 0.6);
                k *= inset < 0.3 ? 1.16 : 1;
                return new double[] {130 * k, 118 * k, 128 * k, 255};
            }
            case FRAME, BAND -> {
                double k = 1 + (fine - 0.5) * 0.16 + (coarse - 0.5) * 0.34;
                k *= 1 + 0.5 * panel.edge(q);
                double base = finish == Sculpture.Finish.FRAME ? 1 : 1.75;
                return new double[] {47 * k * base, 44 * k * base, 52 * k * base, 255};
            }
            case CLOTH -> {
                double fold = noise(seed + 5, Math.floor((q[0] + shift) / 1.5), 0);
                double k = 0.78 + fold * 0.4 + (fine - 0.5) * 0.12 + (coarse - 0.5) * 0.22;
                k *= inset < 0.3 ? 1.25 : 1;
                return new double[] {58 * k, 38 * k, 98 * k, 255};
            }
            case VOID -> {
                double k = 0.6 + coarse * 0.75 + (fine - 0.5) * 0.15;
                k *= inset < 0.3 ? 1.35 : 1;
                return new double[] {72 * k, 40 * k, 150 * k, 255};
            }
            case EYE -> {
                double k = Math.min(1, Math.max(0, inset / 0.5));
                return new double[] {150 + 105 * k, 130 + 120 * k, 255, 255};
            }
            case EDGE -> {
                double k = 0.35 + coarse * 0.5 + fine * 0.15 + (inset < 0.35 ? 0.35 : 0);
                k = Math.min(1, k);
                return new double[] {152 + 96 * k, 112 + 126 * k, 255, 255};
            }
            case GOLD -> {
                double k = Math.min(1, 0.3 + coarse * 0.55 + (inset < 0.35 ? 0.35 : 0));
                return new double[] {255, 186 + 60 * k, 84 + 120 * k, 235};
            }
            case GHOST -> {
                double k = coarse * 0.8 + fine * 0.2;
                return new double[] {92 + 62 * k, 60 + 66 * k, 236 + 19 * k, 178 + 40 * k};
            }
            case GHOST_EDGE -> {
                double k = Math.min(1, coarse * 0.75 + (inset < 0.35 ? 0.4 : 0));
                return new double[] {146 + 84 * k, 108 + 104 * k, 255, 228 + 27 * k};
            }
            default -> throw new IllegalStateException("未知の素材: " + finish);
        }
    }

    /** ひび。面が十分に広いときだけ、折れ線を数本走らせる。 */
    private static List<double[]> cracks(Panel panel, Random random) {
        List<double[]> lines = new ArrayList<>();
        double area = panel.width * panel.height / (double) (DENSITY * DENSITY);
        int count = area < 12 ? 0 : (int) Math.min(4, area / 60 + random.nextDouble() * 1.1);
        for (int i = 0; i < count; i++) {
            double[] corner = panel.outline[random.nextInt(panel.outline.length)];
            double[] next = panel.outline[random.nextInt(panel.outline.length)];
            double t = random.nextDouble();
            double x = corner[0] + (next[0] - corner[0]) * t;
            double y = corner[1] + (next[1] - corner[1]) * t;
            double angle = Math.atan2(-y, -x) + (random.nextDouble() - 0.5) * 1.4;
            int steps = 3 + random.nextInt(4);
            for (int step = 0; step < steps; step++) {
                double length = 0.7 + random.nextDouble() * 1.6;
                double nx = x + Math.cos(angle) * length;
                double ny = y + Math.sin(angle) * length;
                lines.add(new double[] {x, y, nx, ny});
                x = nx;
                y = ny;
                angle += (random.nextDouble() - 0.5) * 1.9;
            }
        }
        return lines;
    }

    private static double crack(List<double[]> lines, double[] q, double darkness) {
        double nearest = 1;
        for (double[] line : lines) {
            double ex = line[2] - line[0];
            double ey = line[3] - line[1];
            double t = Math.max(0, Math.min(1,
                    ((q[0] - line[0]) * ex + (q[1] - line[1]) * ey) / (ex * ex + ey * ey)));
            nearest = Math.min(nearest,
                    Math.hypot(q[0] - line[0] - ex * t, q[1] - line[1] - ey * t));
        }
        return nearest < 0.09 ? darkness : 1;
    }

    /** 格子点ごとに決まる 0〜1 の値。 */
    private static double noise(long seed, double x, double y) {
        long h = seed * 0x9E3779B97F4A7C15L + (long) x * 0xC2B2AE3D27D4EB4FL
                + (long) y * 0x165667B19E3779F9L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h >>> 11) / (double) (1L << 53);
    }
}
