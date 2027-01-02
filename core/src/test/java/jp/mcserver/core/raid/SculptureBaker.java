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
    static final int DENSITY = 6;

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
        add(file, comment, sculpture, scale, rotation, DENSITY);
    }

    /** @param density 1単位あたりの画素数。顔のように近くで見る部位は細かくする */
    void add(Path file, String comment, Sculpture sculpture, double scale, Vec3 rotation,
             int density) {
        parts.add(new Part(file, comment, sculpture, sculpture.solids(),
                panels(sculpture, rotation, density), scale));
    }

    /** 実際に描く面の数。ほかの塊に埋もれて見えない面は、書き出さないので数えない。 */
    static int visibleFaces(Sculpture sculpture) {
        List<Sculpture.Solid> solids = sculpture.solids();
        int count = 0;
        for (Sculpture.Solid solid : solids) {
            for (Sculpture.Face face : solid.faces()) {
                if (!solid.buried(face) && !hidden(face, solid, solids)) {
                    count++;
                }
            }
        }
        return count;
    }

    private record Part(Path file, String comment, Sculpture shape,
                        List<Sculpture.Solid> solids,
                        List<Panel> panels, double scale) {
    }

    /** 面1枚ぶんの割り付け。 */
    static final class Panel {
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
        final int density;
        final double[] world;
        /** 実際に当たる明るさ。面ごとに一定である。 */
        final double drawn;
        int x;
        int y;

        Panel(Sculpture.Face face, Sculpture.Solid solid, double[] world, int density) {
            this.density = density;
            this.world = world;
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
            int rim = face.normals() == null ? 1 : 3;   // 曲面は隣のマスへ少し重ねる
            this.width = (int) Math.ceil((maxU - minU) * density) + rim;
            this.height = (int) Math.ceil((maxV - minV) * density) + rim;
            double real = shade(Sculpture.apply(world, face.normal()));
            this.drawn = light(Sculpture.apply(world, nearestAxis(face.normal())));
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
                    if (solid.buried(other) && !solid.trimmed(other)) {
                        return 0;   // 隣のマスへ続く。縁ではない
                    }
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
            return edge(q, 0.17);
        }

        /** @param width 光る幅（単位） */
        double edge(double[] q, double width) {
            double strongest = 0;
            for (int i = 0; i < outline.length; i++) {
                double[] a = outline[i];
                double[] b = outline[(i + 1) % outline.length];
                double ex = b[0] - a[0];
                double ey = b[1] - a[1];
                double gap = (ex * (q[1] - a[1]) - ey * (q[0] - a[0])) / Math.hypot(ex, ey);
                if (gap < width) {
                    strongest = Math.max(strongest, fold[i]);
                }
            }
            return strongest;
        }

        /** 面の中での位置（単位）を、画素の位置へ戻す。 */
        double[] pixel(double[] q) {
            return new double[] {q[0] * density + width / 2.0 - 0.5,
                    height / 2.0 - 0.5 - q[1] * density};
        }

        /** 画素の中心の、面の中での位置（単位）。 */
        double[] local(double px, double py) {
            return new double[] {(px + 0.5 - width / 2.0) / density,
                    (height / 2.0 - py - 0.5) / density};
        }

        /** その位置の、曲面としての法線（部位の座標）。平らな面なら面の法線。 */
        double[] normalAt(double[] q) {
            List<double[]> normals = face.normals();
            if (normals == null) {
                return face.normal();
            }
            double[] sum = mix(normals, q, 3);
            double length = Math.sqrt(Sculpture.dot(sum, sum));
            return length < 1e-6 ? face.normal() : Sculpture.scale(sum, 1 / length);
        }

        /** その位置の、布の上の位置。型紙を持たない面なら null。 */
        double[] clothAt(double[] q) {
            List<double[]> cloth = face.cloth();
            if (cloth == null) {
                return null;
            }
            double[] found = flat(cloth, q, 4);
            found[0] = cloth.get(0)[0];
            found[3] = Math.max(0, Math.min(1, found[3]));
            return found;
        }

        /** 曲面としての法線を、マスの縁の外まで真っ直ぐに延ばしたもの。隣のマスとの継ぎ目が消える。 */
        double[] evenNormalAt(double[] q) {
            if (face.normals() == null) {
                return face.normal();
            }
            double[] sum = flat(face.normals(), q, 3);
            double length = Math.sqrt(Sculpture.dot(sum, sum));
            return length < 1e-6 ? face.normal() : Sculpture.scale(sum, 1 / length);
        }

        /** 頂点ごとの値を、点の載る三角形の傾きのまま、輪郭の外へも延ばす。 */
        private double[] flat(List<double[]> values, double[] q, int size) {
            double best = -Double.MAX_VALUE;
            double[] found = null;
            for (int i = 1; i + 1 < outline.length; i++) {
                double[] a = outline[0];
                double[] b = outline[i];
                double[] c = outline[i + 1];
                double area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
                if (Math.abs(area) < 1e-9) {
                    continue;
                }
                double m = ((q[0] - a[0]) * (c[1] - a[1]) - (q[1] - a[1]) * (c[0] - a[0])) / area;
                double n = ((b[0] - a[0]) * (q[1] - a[1]) - (b[1] - a[1]) * (q[0] - a[0])) / area;
                double inside = Math.min(1 - m - n, Math.min(m, n));
                if (inside > best) {
                    best = inside;
                    found = new double[size];
                    for (int k = 0; k < size; k++) {
                        found[k] = values.get(0)[k] * (1 - m - n) + values.get(i)[k] * m
                                + values.get(i + 1)[k] * n;
                    }
                }
            }
            return found == null ? values.get(0).clone() : found;
        }

        /** 頂点ごとの値を、凸多角形の平均値座標で混ぜる。 */
        private double[] mix(List<double[]> values, double[] q, int size) {
            int n = outline.length;
            double[] sum = new double[size];
            double total = 0;
            for (int i = 0; i < n; i++) {
                double[] a = outline[(i + n - 1) % n];
                double[] b = outline[i];
                double[] c = outline[(i + 1) % n];
                double reach = Math.hypot(b[0] - q[0], b[1] - q[1]);
                if (reach < 1e-4) {
                    return values.get(i).clone();
                }
                double weight = (half(a, b, q) + half(b, c, q)) / reach;
                total += weight;
                for (int k = 0; k < size; k++) {
                    sum[k] += values.get(i)[k] * weight;
                }
            }
            if (Math.abs(total) < 1e-9) {
                return values.get(0).clone();
            }
            for (int k = 0; k < size; k++) {
                sum[k] /= total;
            }
            return sum;
        }

        /** q から見た a と b のあいだの角の、半分の正接。 */
        private static double half(double[] a, double[] b, double[] q) {
            double ax = a[0] - q[0];
            double ay = a[1] - q[1];
            double bx = b[0] - q[0];
            double by = b[1] - q[1];
            double dot = ax * bx + ay * by;
            double cross = Math.max(0, ax * by - ay * bx);
            double length = Math.hypot(ax, ay) * Math.hypot(bx, by);
            return cross < 1e-9 ? 0 : (length - dot) / cross;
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

    /** 欠ける直前に光る色。 */
    private int ember = 0xFFA48CFF;

    /** 消えていく絵の、欠ける直前に光る色を変える。 */
    SculptureBaker fading(int color) {
        ember = color;
        return this;
    }

    /** 画素ごとの、欠け始める早さ（0〜1。小さいほど早い）。欠けた絵を作るときだけ使う。 */
    private float[][] life;

    /** 絵を1枚にまとめ、モデルと一緒に書き出す。 */
    void write(Path textures) throws IOException {
        write(textures, 0);
    }

    /**
     * 少しずつ欠けていく絵も {@code fades} 枚書き出す。面の割り付けは同じなので、
     * モデルは元のものを親にして絵だけを差し替えればよい。
     */
    void write(Path textures, int fades) throws IOException {
        List<Panel> all = new ArrayList<>();
        parts.forEach(part -> all.addAll(part.panels()));
        int[] size = pack(all);
        BufferedImage image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_ARGB);
        life = fades > 0 ? new float[size[1]][size[0]] : null;
        for (Part part : parts) {
            IntStream.range(0, part.panels().size()).parallel()
                    .forEach(i -> paint(image, part, part.panels().get(i), i));
        }
        Path file = textures.resolve(texture + ".png");
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "png", file.toFile());
        for (int stage = 1; stage <= fades; stage++) {
            ImageIO.write(half(faded(image, (stage - 0.35) / fades * 0.94)), "png",
                    textures.resolve(texture + "_fade" + stage + ".png").toFile());
        }
        int used = 0;
        for (Panel panel : all) {
            used += panel.width * panel.height;
        }
        System.out.printf(Locale.ROOT, "[%s] %d×%d（使用率 %d%%）、面 %d 枚%n", texture,
                size[0], size[1], used * 100L / ((long) size[0] * size[1]), all.size());
        for (Part part : parts) {
            Files.createDirectories(part.file().getParent());
            Files.writeString(part.file(), model(part, size), StandardCharsets.UTF_8);
            System.out.printf("  %-28s 塊 %3d / 面 %4d%n", part.file().getFileName(),
                    part.solids().size(), part.panels().size());
        }
    }

    /** {@code gone} まで欠けた絵。欠ける直前のところは光らせる。 */
    private BufferedImage half(BufferedImage image) {
        BufferedImage small = new BufferedImage(image.getWidth() / 2, image.getHeight() / 2,
                BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < small.getHeight(); y++) {
            for (int x = 0; x < small.getWidth(); x++) {
                small.setRGB(x, y, image.getRGB(x * 2, y * 2));
            }
        }
        return small;
    }

    private BufferedImage faded(BufferedImage image, double gone) {
        BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(),
                BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int color = image.getRGB(x, y);
                if (color >>> 24 != 0 && life[y][x] > gone) {
                    out.setRGB(x, y, life[y][x] < gone + 0.10 ? ember : color);
                }
            }
        }
        return out;
    }

    /** 足元から先に、1単位ほどの粒で欠けていく。 */
    private static float lifeAt(double[] at) {
        long seed = (long) Math.floor(at[2] / 1.1);
        double grain = noise(seed, Math.floor(at[0] / 1.1), Math.floor(at[1] / 1.1));
        double height = Math.max(0, Math.min(1, at[1] / 34));
        return (float) (0.62 * grain + 0.38 * height);
    }

    /**
     * 絵の大きさの候補（横・縦）。小さい順に試す。
     *
     * <p>横は2048までにする。横に長い絵は、ほかの絵との並び方しだいでクライアントに
     * 捨てられる（{@link AtlasCheck}）。
     */
    private static final int[][] SHEETS = {{128, 128}, {256, 256}, {512, 512}, {1024, 1024},
            {2048, 2048}, {2048, 4096}};

    /** 絵の横の上限。0なら決めない。 */
    private int narrow;

    /** 絵の横を1024までにする。ほかの絵の隙間へ入るので、まとめた絵を大きくせずに足せる。 */
    SculptureBaker narrow() {
        return narrow(1024);
    }

    SculptureBaker narrow(int width) {
        narrow = width;
        return this;
    }

    private boolean slim;

    /**
     * 絵の横を992までにする。横2048の絵は余白込みで2050になり、まとめた絵の右端に幅2042の帯が余る。
     * その帯へ2枚並ぶ。
     */
    SculptureBaker slim() {
        slim = true;
        return this;
    }

    private int[][] sheets() {
        if (slim) {
            return new int[][] {{992, 1024}, {992, 2048}, {992, 4096}};
        }
        return narrow > 0 ? new int[][] {{narrow, 1024}, {narrow, 2048}, {narrow, 4096}} : SHEETS;
    }

    /** 背の高い順に棚へ並べる。入らなければ1段大きい絵でやり直す。 */
    private int[] pack(List<Panel> panels) {
        List<Panel> ordered = new ArrayList<>(panels);
        ordered.sort((a, b) -> b.height != a.height ? b.height - a.height : b.width - a.width);
        for (int[] sheet : sheets()) {
            int size = sheet[0];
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
                if (y + panel.height + PADDING > sheet[1] || panel.width + PADDING * 2 > size) {
                    fits = false;
                    break;
                }
                panel.x = x;
                panel.y = y;
                x += panel.width + PADDING;
                shelf = Math.max(shelf, panel.height);
            }
            if (fits) {
                // 余白は描画側の記憶を食うだけなので、使った高さで切る（半分の絵も縮小版を作れるよう32の倍数）
                return new int[] {sheet[0], Math.min(sheet[1], (y + shelf + PADDING + 31) / 32 * 32)};
            }
        }
        throw new IllegalStateException("絵が大きくなりすぎる");
    }

    private String model(Part part, int[] size) {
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

    private static String element(Panel panel, double scale, int[] size) {
        double[] at = new double[3];
        for (int i = 0; i < 3; i++) {
            at[i] = 8 + panel.middle[i] / scale;
        }
        double halfWidth = panel.width / 2.0 / panel.density / scale;
        double halfHeight = panel.height / 2.0 / panel.density / scale;
        double[] from = {at[0] - halfWidth, at[1] - halfHeight, at[2]};
        double[] to = {at[0] + halfWidth, at[1] + halfHeight, at[2]};
        for (int i = 0; i < 3; i++) {
            if (from[i] < Appearance.MODEL_MIN || to[i] > Appearance.MODEL_MAX) {
                throw new IllegalStateException("モデルの座標に収まらない: "
                        + from[i] + "〜" + to[i] + "（縮尺の分母を上げること）");
            }
        }
        double[] turn = eulerZyx(panel.u, panel.v, panel.face.normal());
        double k = 16.0 / size[0];
        double h = 16.0 / size[1];
        String light = panel.face.finish().glows() ? ", \"light_emission\": 15" : "";
        return "    { \"from\": " + triple(from) + ", \"to\": " + triple(to)
                + ", \"rotation\": { \"origin\": " + triple(at) + ", \"x\": " + number(turn[0])
                + ", \"y\": " + number(turn[1]) + ", \"z\": " + number(turn[2]) + " }" + light
                + ", \"faces\": { \"south\": { \"uv\": [" + number(panel.x * k) + ", "
                + number(panel.y * h) + ", " + number((panel.x + panel.width) * k) + ", "
                + number((panel.y + panel.height) * h) + "], \"texture\": \"#skin\" } } }";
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

    static String triple(double[] values) {
        return "[" + number(values[0]) + ", " + number(values[1]) + ", " + number(values[2]) + "]";
    }

    static String number(double value) {
        double rounded = Math.round(value * 10000) / 10000.0;
        return rounded == Math.rint(rounded) ? String.valueOf((long) rounded)
                : String.valueOf(rounded);
    }

    // ------------------------------------------------------------------ 光と影

    /** Minecraft がエンティティへ当てる光（{@code light.glsl}）と同じ式。 */
    static double light(double[] normal) {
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
        // 光線の届く範囲にある塊だけを先に選ぶ
        List<Sculpture.Solid> near = new ArrayList<>();
        for (Sculpture.Solid solid : solids) {
            if (solid != own && !solid.finish().translucent()
                    && Sculpture.distance(solid.center(), start) <= solid.radius() + SHADOW_REACH
                    && !solid.contains(start, 0)) {
                near.add(solid);
            }
        }
        double open = 0;
        for (double[] ray : rays) {
            double[] d = new double[3];
            for (int i = 0; i < 3; i++) {
                d[i] = u[i] * ray[0] + v[i] * ray[1] + normal[i] * ray[2];
            }
            double nearest = SHADOW_REACH;
            for (Sculpture.Solid solid : near) {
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
        int columns = Math.max(2, panel.width * SHADOW_DENSITY / panel.density + 1);
        int rows = Math.max(2, panel.height * SHADOW_DENSITY / panel.density + 1);
        double[][] map = new double[rows][columns];
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                double[] local = {
                        ((double) column / (columns - 1) - 0.5) * panel.width / panel.density,
                        (0.5 - (double) row / (rows - 1)) * panel.height / panel.density};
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
        Brush brush = new Brush(part.shape(), part.solids(), panel, new Random(texture.hashCode() * 31L
                + part.comment().hashCode() * 7L + index));
        for (int py = 0; py < panel.height; py++) {
            for (int px = 0; px < panel.width; px++) {
                double[] color = brush.at(px, py);
                if (color == null) {
                    continue;
                }
                int alpha = (int) Math.round(color[3]);
                int rgb = channel(color[0]) << 16 | channel(color[1]) << 8 | channel(color[2]);
                synchronized (image) {
                    image.setRGB(panel.x + px, panel.y + py, alpha << 24 | rgb);
                    if (life != null) {
                        life[panel.y + py][panel.x + px] = lifeAt(panel.space(panel.local(px, py)));
                    }
                }
            }
        }
    }

    /** 面1枚の、素材と影を合わせた色を、好きな位置で答える筆。 */
    static final class Brush {
        private final Sculpture shape;
        private final Panel panel;
        private final double[][] shadow;
        private final List<double[]> cracks;
        private final double seamShift;
        private final long cellSeed;

        Brush(Sculpture shape, List<Sculpture.Solid> solids, Panel panel, Random random) {
            Sculpture.Finish finish = panel.face.finish();
            this.shape = shape;
            this.panel = panel;
            this.shadow = finish.glows() ? null : shadow(panel, solids);
            this.cracks = finish == Sculpture.Finish.IVORY
                    || finish == Sculpture.Finish.STONE ? cracks(panel, random) : List.of();
            this.seamShift = random.nextDouble() * 4;
            this.cellSeed = random.nextLong();
        }

        /** 画素の位置の色（赤・緑・青・不透明度）。輪郭の外と布の穴では null。 */
        double[] at(double px, double py) {
            Sculpture.Finish finish = panel.face.finish();
            double[] q = panel.local(px, py);
            double inset = panel.inset(q);
            if (inset < (panel.face.normals() == null ? -0.75 : -1.05) / panel.density) {
                return null;
            }
            boolean royal = finish.ordinal() >= Sculpture.Finish.OBSIDIAN.ordinal();
            boolean vested = finish.ordinal() >= Sculpture.Finish.ROBE.ordinal();
            double[] bent = Sculpture.apply(panel.world,
                    vested ? panel.evenNormalAt(q) : panel.normalAt(q));
            boolean woven = finish.ordinal() >= Sculpture.Finish.MASK.ordinal();
            boolean dead = !woven && finish.ordinal() >= Sculpture.Finish.VISAGE.ordinal();
            boolean armed = finish.ordinal() >= Sculpture.Finish.PLATED.ordinal();
            double[] color = armed ? Armory.color(finish, shape.drawnAt(panel.space(q)), bent,
                    panel.edge(q, 0.13), panel.face.normal())
                    : woven ? Loomwork.color(finish, shape.drawnAt(panel.space(q)), bent,
                    panel.edge(q, 0.13), panel.clothAt(q))
                    : dead ? Mourning.color(finish, shape.drawnAt(panel.space(q)), bent,
                    panel.edge(q, 0.13), panel.clothAt(q), shape.dye())
                    : vested ? Vestment.color(finish, shape.drawnAt(panel.space(q)),
                    bent, panel.edge(q, 0.13), panel.clothAt(q))
                    : royal ? Regalia.color(finish, shape.drawnAt(panel.space(q)),
                    bent, panel.edge(q, 0.13), inset)
                    : color(finish, panel, q, inset, cracks, seamShift, cellSeed);
            if (color == null) {
                return null;   // 布の穴
            }
            if (!finish.glows()) {
                double tone = royal ? shade(bent) / panel.drawn : panel.tone;
                double open = sample(shadow, (px + 0.5) / panel.width,
                        (py + 0.5) / panel.height);
                if (woven) {
                    // 織女の肌は、面の重なりが作る細い影で汚れないように、影を浅くする
                    open = 1 - (1 - open) * switch (finish) {
                        case MASK, GLANCE -> 0.26;
                        case FLESH -> 0.50;
                        default -> 1.0;
                    };
                }
                // 隙間は黒ではなく紫へ沈める（空の色が回り込む）
                double dark = Math.pow(1 - open, 1.15);
                color[0] *= (1 - 0.86 * dark) * tone;
                color[1] *= (1 - 0.88 * dark) * tone;
                color[2] *= (1 - (dead ? 0.87 : 0.78) * dark) * tone;   // 亡者の影には色を差さない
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
            return color;
        }
    }

    /** 見える面だけを取り出す。 */
    static List<Panel> panels(Sculpture sculpture, Vec3 rotation, int density) {
        List<Panel> panels = new ArrayList<>();
        double[] world = Sculpture.compose(0, 0, 0, rotation.x(), rotation.y(), rotation.z());
        List<Sculpture.Solid> solids = sculpture.solids();
        for (Sculpture.Solid solid : solids) {
            for (Sculpture.Face face : solid.faces()) {
                if (!solid.buried(face) && !hidden(face, solid, solids)) {
                    panels.add(new Panel(face, solid, world, density));
                }
            }
        }
        return panels;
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
        double area = panel.width * panel.height / (double) (panel.density * panel.density);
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
