package jp.mcserver.core.raid;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

/**
 * 装い（{@link Attire}）の絵とモデルを、個体の彫刻から起こす。
 *
 * <p>立体（兜と背の飾り）は、彫刻の面をそのまま使う。体に沿う絵は、<b>彫刻を箱の外から
 * 光線で写し取って</b>、バニラの防具の展開図へ並べる。
 *
 * <p>どちらも画素を3つに分ける。地（防具の素材の色を掛ける）・飾り（染料の色を掛ける）・
 * そのままの色。掛ける2つは、色を抜いて明るさだけを残す。
 */
final class AttireBaker {

    /** 画素の受け持ち。 */
    enum Channel { OWN, PLATE, DYE }

    /** 素材1つの塗り分け。 */
    record Tone(Channel channel, double gain) {
    }

    /** 素材と色から、受け持ちを決める。 */
    interface Palette {
        Tone tone(Sculpture.Finish finish, double[] color);
    }

    /**
     * 彫刻1つの置き方。
     *
     * @param at   位置（個体の単位）
     * @param turn 向き（度、XYZ 順）
     * @param size 倍率
     */
    record Placed(Sculpture shape, Vec3 at, Vec3 turn, double size,
                  Predicate<Sculpture.Face> keep) {

        Placed(Sculpture shape, Vec3 at, Vec3 turn, double size) {
            this(shape, at, turn, size, face -> true);
        }

        double[] matrix() {
            return Sculpture.compose(at.x(), at.y(), at.z(), turn.x(), turn.y(), turn.z());
        }
    }

    /**
     * 立体1つ。
     *
     * @param anchor  原点に置く位置（個体の単位）
     * @param k       個体の1単位を、体の何画素にするか
     * @param head    頭にかぶせるか。違えば、表示の実体で背に置く
     * @param density 個体の1単位あたりの絵の画素数
     * @param finest  これより小さい塊は描かない（体の画素）
     */
    record Solid(String file, List<Placed> parts, Vec3 anchor, double k, boolean head,
                 int density, double finest) {

        Solid(String file, List<Placed> parts, Vec3 anchor, double k, boolean head, int density) {
            this(file, parts, anchor, k, head, density, 0.30);
        }
    }

    /** 塊の下限に対する、描く面の幅の下限。板の厚みの縁がこれより細い。 */
    private static final double THINNEST = 0.7;

    /** 体の箱1つぶんの写し方。体の画素の、上から {@code from}〜{@code to} の帯を受け持つ。
     * 彫刻に当たらなかったところは {@code fill} で埋める。null なら透ける。 */
    record Band(double from, double to, List<Placed> parts, Vec3 top, Vec3 bottom,
                double halfX, double halfZ, double[] fill) {
    }

    /** 馬鎧の絵の層の名前。展開図の縦が、人の防具の2倍ある。 */
    static final String HORSE = "horse_body";

    private static final int PADDING = 1;
    /** 展開図の1画素を、何画素で描くか。 */
    static final int SKIN_DENSITY = 8;

    private final String id;
    private final Palette palette;
    private final List<Solid> solids = new ArrayList<>();
    private final Map<String, List<Object[]>> bands = new java.util.LinkedHashMap<>();
    /** 素材と受け持ちごとの、明るさの基準。 */
    private final Map<String, float[]> levels = new java.util.HashMap<>();

    AttireBaker(String id, Palette palette) {
        this.id = id;
        this.palette = palette;
    }

    void add(Solid solid) {
        solids.add(solid);
    }

    /** 体に沿う絵の箱。{@code layer} は {@code humanoid} か {@code humanoid_leggings}。 */
    void wrap(String layer, int u, int v, int w, int h, int d, Band... parts) {
        bands.computeIfAbsent(layer, key -> new ArrayList<>())
                .add(new Object[] {new int[] {u, v, w, h, d}, parts});
    }

    // ------------------------------------------------------------------ 立体

    /** 面を受け持ちごとに切り分けた1枚。同じ平面に重ねるが、画素は重ならない。 */
    private static final class Leaf {
        final SculptureBaker.Panel panel;
        final Placed placed;
        final Channel channel;
        final int left;
        final int top;
        final int width;
        final int height;
        final double[][][] pixels;
        int x;
        int y;

        Leaf(SculptureBaker.Panel panel, Placed placed, Channel channel, int[] box,
             double[][][] pixels) {
            this.panel = panel;
            this.placed = placed;
            this.channel = channel;
            this.left = box[0];
            this.top = box[1];
            this.width = box[2] - box[0] + 1;
            this.height = box[3] - box[1] + 1;
            this.pixels = pixels;
        }
    }

    private List<Leaf> leaves(Solid solid) {
        List<Leaf> leaves = new ArrayList<>();
        for (Placed placed : solid.parts()) {
            List<SculptureBaker.Panel> panels = SculptureBaker.panels(placed.shape(), placed.turn(),
                    Math.max(1, (int) Math.round(solid.density() * placed.size())));
            double unit = placed.size() * solid.k();
            panels.removeIf(panel -> !placed.keep().test(panel.face)
                    || panel.solid.radius() * unit < solid.finest()
                    || breadth(panel) * unit < THINNEST * solid.finest());
            boolean[] seen = new boolean[panels.size()];
            IntStream.range(0, panels.size()).parallel()
                    .forEach(i -> seen[i] = exposed(panels.get(i), placed.shape().solids()));
            List<SculptureBaker.Panel> hidden = new ArrayList<>();
            for (int i = 0; i < seen.length; i++) {
                if (!seen[i]) {
                    hidden.add(panels.get(i));
                }
            }
            panels.removeAll(hidden);
            List<List<Leaf>> found = IntStream.range(0, panels.size()).parallel()
                    .mapToObj(i -> split(panels.get(i), placed, i, unit)).toList();
            found.forEach(leaves::addAll);
        }
        return leaves;
    }

    /** 面の幅の狭いほう。 */
    private static double breadth(SculptureBaker.Panel panel) {
        double narrowest = Double.MAX_VALUE;
        for (int i = 0; i < panel.outline.length; i++) {
            double[] a = panel.outline[i];
            double[] b = panel.outline[(i + 1) % panel.outline.length];
            double length = Math.hypot(b[0] - a[0], b[1] - a[1]);
            double far = 0;
            for (double[] q : panel.outline) {
                far = Math.max(far, Math.abs((b[0] - a[0]) * (q[1] - a[1])
                        - (b[1] - a[1]) * (q[0] - a[0])) / length);
            }
            narrowest = length < 1e-6 ? narrowest : Math.min(narrowest, far);
        }
        return narrowest;
    }

    /** 外のどこかから見えるか。面の上の数点から、開けた向きへ光線を飛ばして確かめる。 */
    private static boolean exposed(SculptureBaker.Panel panel, List<Sculpture.Solid> solids) {
        List<double[]> points = new ArrayList<>(List.of(new double[] {0, 0}));
        double[] center = new double[2];
        for (double[] corner : panel.outline) {
            center[0] += corner[0] / panel.outline.length;
            center[1] += corner[1] / panel.outline.length;
        }
        points.set(0, center);
        for (double[] corner : panel.outline) {
            points.add(new double[] {corner[0] * 0.8 + center[0] * 0.2, corner[1] * 0.8 + center[1] * 0.2});
        }
        double[] n = panel.face.normal();
        for (double[] point : points) {
            double[] start = panel.space(point);
            for (int i = 0; i < 3; i++) {
                start[i] += n[i] * 0.05;
            }
            for (int ray = 0; ray < 20; ray++) {
                double z = Math.sqrt(1 - (ray + 0.5) / 20 * 0.93);
                double flat = Math.sqrt(1 - z * z);
                double angle = ray * 2.399963;
                double[] d = new double[3];
                for (int i = 0; i < 3; i++) {
                    d[i] = panel.u[i] * flat * Math.cos(angle) + panel.v[i] * flat * Math.sin(angle) + n[i] * z;
                }
                if (solids.stream().noneMatch(solid -> solid != panel.solid && blocks(solid, start, d))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean blocks(Sculpture.Solid solid, double[] start, double[] d) {
        double[] to = Sculpture.subtract(solid.center(), start);
        double along = Sculpture.dot(to, d);
        double gone = Sculpture.dot(to, to) - along * along;
        if (gone > solid.radius() * solid.radius() || along < -solid.radius()) {
            return false;
        }
        double near = 0;
        double far = 1e6;
        for (Sculpture.Face face : solid.faces()) {
            double speed = Sculpture.dot(face.normal(), d);
            double gap = face.offset() - Sculpture.dot(face.normal(), start);
            if (Math.abs(speed) < 1e-9) {
                if (gap < 0) {
                    return false;
                }
            } else if (speed < 0) {
                near = Math.max(near, gap / speed);
            } else {
                far = Math.min(far, gap / speed);
            }
        }
        return near < far;
    }

    /** 受け持ちを分けて2枚に描くのは、これより広い面だけである（体の画素の2乗）。 */
    private static final double SPLIT_AREA = 1.6;

    /** 面の1割に満たない受け持ちは、面をもう1枚増やすほどではないので、いちばん広い受け持ちへ混ぜる。 */
    private static final double SLIVER = 0.10;

    private List<Leaf> split(SculptureBaker.Panel panel, Placed placed, int index, double unit) {
        var brush = new SculptureBaker.Brush(placed.shape(), placed.shape().solids(), panel,
                new Random(id.hashCode() * 31L + index));
        double[][][] all = new double[panel.height][panel.width][];
        double[] share = new double[Channel.values().length];
        double total = 0;
        for (int py = 0; py < panel.height; py++) {
            for (int px = 0; px < panel.width; px++) {
                double[] color = brush.at(px, py);
                if (color == null || color[3] < 26) {
                    continue;
                }
                double[] split = tinted(panel.face.finish(), color, false);
                if (split[6] > 0) {
                    all[py][px] = split;
                    share[(int) split[4]]++;
                    total++;
                }
            }
        }
        int widest = 0;
        for (int i = 1; i < share.length; i++) {
            widest = share[i] > share[widest] ? i : widest;
        }
        boolean small = (double) panel.width * panel.height / panel.density / panel.density * unit * unit
                < SPLIT_AREA;
        double[] stand = null;
        for (double[][] row : all) {
            for (double[] pixel : row) {
                if (stand == null && pixel != null && pixel[4] == widest) {
                    stand = pixel;
                }
            }
        }
        Map<Channel, double[][][]> layers = new EnumMap<>(Channel.class);
        Map<Channel, int[]> boxes = new EnumMap<>(Channel.class);
        for (int py = 0; py < panel.height; py++) {
            for (int px = 0; px < panel.width; px++) {
                double[] split = all[py][px];
                if (split == null) {
                    continue;
                }
                if (split[4] != widest && (small || share[(int) split[4]] < total * SLIVER)) {
                    split = new double[] {split[0], split[1], split[2], split[3], stand[4], stand[5], stand[6]};
                }
                Channel channel = Channel.values()[(int) split[4]];
                double[][][] layer = layers.computeIfAbsent(channel,
                        key -> new double[panel.height][panel.width][]);
                layer[py][px] = split;
                int[] box = boxes.computeIfAbsent(channel, key -> new int[] {
                        Integer.MAX_VALUE, Integer.MAX_VALUE, -1, -1});
                box[0] = Math.min(box[0], px);
                box[1] = Math.min(box[1], py);
                box[2] = Math.max(box[2], px);
                box[3] = Math.max(box[3], py);
            }
        }
        List<Leaf> leaves = new ArrayList<>();
        layers.forEach((channel, pixels) -> leaves.add(
                new Leaf(panel, placed, channel, boxes.get(channel), pixels)));
        return leaves;
    }

    /**
     * 色を受け持ちへ振り分ける。{@code {赤, 緑, 青, 不透明度, 受け持ち}}。掛ける画素は、
     * 色を抜いた明るさと、明るさの基準の鍵を持つ。
     */
    private double[] tinted(Sculpture.Finish finish, double[] color, boolean skin) {
        Tone tone = palette.tone(finish, color);
        if (tone.channel() == Channel.OWN) {
            double g = tone.gain();
            return new double[] {color[0] * g, color[1] * g, color[2] * g, color[3], 0, 0, g};
        }
        double light = 0.35 * color[0] + 0.45 * color[1] + 0.20 * color[2];
        return new double[] {light, light, light, color[3], tone.channel().ordinal(),
                finish.ordinal() * 4 + tone.channel().ordinal() + (skin ? 1000 : 0), tone.gain()};
    }

    /** 明るさを、基準（明るいほうから1割めの値）に対する割合へ直す。 */
    private double[] settle(double[] pixel, Map<Integer, Double> reference) {
        if (pixel[4] == 0) {
            return pixel;
        }
        double level = Math.pow(Math.max(0, pixel[0]) / reference.get((int) pixel[5]), 0.85)
                * pixel[6];
        double value = 255 * Math.min(1, level);
        return new double[] {value, value, value, pixel[3], pixel[4]};
    }

    private static Map<Integer, Double> references(java.util.stream.Stream<double[]> pixels) {
        Map<Integer, List<Double>> values = new java.util.HashMap<>();
        pixels.filter(pixel -> pixel != null && pixel[4] != 0).forEach(pixel ->
                values.computeIfAbsent((int) pixel[5], key -> new ArrayList<>()).add(pixel[0]));
        Map<Integer, Double> found = new java.util.HashMap<>();
        values.forEach((key, list) -> {
            double[] sorted = list.stream().mapToDouble(Double::doubleValue).sorted().toArray();
            found.put(key, Math.max(6, sorted[(int) ((sorted.length - 1) * 0.90)]));
        });
        return found;
    }

    // ------------------------------------------------------------------ 書き出し

    void write(Path root) throws IOException {
        Path base = root.resolve("assets/raid");
        List<List<Leaf>> models = new ArrayList<>();
        for (Solid solid : solids) {
            models.add(leaves(solid));
        }
        List<Leaf> all = new ArrayList<>();
        models.forEach(all::addAll);
        Map<Integer, Double> reference = references(all.stream()
                .flatMap(leaf -> Arrays.stream(leaf.pixels)).flatMap(Arrays::stream));
        int[] size = pack(all);
        BufferedImage sheet = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_ARGB);
        for (Leaf leaf : all) {
            for (int y = 0; y < leaf.height; y++) {
                for (int x = 0; x < leaf.width; x++) {
                    double[] pixel = leaf.pixels[leaf.top + y][leaf.left + x];
                    if (pixel != null) {
                        sheet.setRGB(leaf.x + x, leaf.y + y, argb(settle(pixel, reference), 0xFFFFFF));
                    }
                }
            }
        }
        save(sheet, base.resolve("textures/item/attire/" + id + ".png"));
        for (int i = 0; i < models.size(); i++) {
            Path file = base.resolve("models/attire/" + id + "/" + solids.get(i).file() + ".json");
            Files.createDirectories(file.getParent());
            Files.writeString(file, model(solids.get(i), models.get(i), size), StandardCharsets.UTF_8);
            System.out.printf("  %-14s 面 %4d%n", solids.get(i).file(), models.get(i).size());
        }
        System.out.printf("[%s] %d×%d%n", id, size[0], size[1]);
        skins(base);
    }

    private static int argb(double[] pixel, int tint) {
        double[] scale = {(tint >> 16 & 255) / 255.0, (tint >> 8 & 255) / 255.0, (tint & 255) / 255.0};
        int out = (int) Math.round(Math.min(255, pixel[3])) << 24;
        for (int i = 0; i < 3; i++) {
            out |= (int) Math.max(0, Math.min(255, Math.round(pixel[i] * scale[i]))) << (16 - 8 * i);
        }
        return out;
    }

    private static void save(BufferedImage image, Path file) throws IOException {
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "png", file.toFile());
    }

    private static int[] pack(List<Leaf> leaves) {
        List<Leaf> ordered = new ArrayList<>(leaves);
        ordered.sort((a, b) -> b.height != a.height ? b.height - a.height : b.width - a.width);
        for (int width : new int[] {256, 512, 1024, 2048}) {
            int x = PADDING;
            int y = PADDING;
            int shelf = 0;
            boolean fits = true;
            for (Leaf leaf : ordered) {
                fits &= leaf.width + PADDING * 2 <= width;
                if (x + leaf.width + PADDING > width) {
                    x = PADDING;
                    y += shelf + PADDING;
                    shelf = 0;
                }
                leaf.x = x;
                leaf.y = y;
                x += leaf.width + PADDING;
                shelf = Math.max(shelf, leaf.height);
            }
            int height = (y + shelf + PADDING + 31) / 32 * 32;
            if (fits && height <= width) {
                return new int[] {width, height};
            }
        }
        throw new IllegalStateException("装いの絵が大きくなりすぎる");
    }

    private String model(Solid solid, List<Leaf> leaves, int[] size) {
        // 頭にかぶせる品は 0.625 倍されてから、表示の倍率（上限の4）が掛かる
        double scale = solid.head() ? 0.625 * 4 : Attire.DISPLAY_SCALE;
        double denominator = solid.head() ? scale / solid.k()
                : scale / (solid.k() * Attire.PIXEL * 16);
        StringBuilder json = new StringBuilder("{\n  \"__comment\": \"" + id + " / 自動生成（core の AttirePack）\",\n");
        json.append("  \"textures\": { \"skin\": \"raid:item/attire/").append(id)
                .append("\", \"particle\": \"#skin\" },\n");
        if (solid.head()) {
            json.append("  \"display\": { \"head\": { \"rotation\": [0, 180, 0], \"scale\": [4, 4, 4] } },\n");
        }
        json.append("  \"elements\": [\n");
        List<String> elements = new ArrayList<>();
        for (Leaf leaf : leaves) {
            elements.add(element(leaf, solid, denominator, size));
        }
        return json.append(String.join(",\n", elements)).append("\n  ]\n}\n").toString();
    }

    private static String element(Leaf leaf, Solid solid, double denominator, int[] size) {
        SculptureBaker.Panel panel = leaf.panel;
        double[] pose = leaf.placed.matrix();
        double[] u = turned(pose, panel.u);
        double[] v = turned(pose, panel.v);
        double[] n = turned(pose, panel.face.normal());
        // 切り分けた1枚の真ん中を、面の真ん中からずらす
        double du = (leaf.left + leaf.width / 2.0 - panel.width / 2.0) / panel.density;
        double dv = (panel.height / 2.0 - leaf.top - leaf.height / 2.0) / panel.density;
        double[] local = new double[3];
        for (int i = 0; i < 3; i++) {
            local[i] = (panel.middle[i] + panel.u[i] * du + panel.v[i] * dv) * leaf.placed.size();
        }
        double[] at = Sculpture.apply(pose, local);
        double[] anchor = {solid.anchor().x(), solid.anchor().y(), solid.anchor().z()};
        double k = leaf.placed.size() / denominator / panel.density / 2;
        double[] from = new double[3];
        double[] to = new double[3];
        for (int i = 0; i < 3; i++) {
            at[i] = 8 + (at[i] - anchor[i]) / denominator;
            double half = i == 0 ? leaf.width * k : i == 1 ? leaf.height * k : 0;
            from[i] = at[i] - half;
            to[i] = at[i] + half;
            if (from[i] < Appearance.MODEL_MIN || to[i] > Appearance.MODEL_MAX) {
                throw new IllegalStateException("モデルの座標に収まらない: " + solid.file());
            }
        }
        double[] turn = SculptureBaker.eulerZyx(u, v, n);
        String light = panel.face.finish().glows() ? ", \"light_emission\": 15" : "";
        String tint = switch (leaf.channel) {
            case OWN -> "";
            case DYE -> ", \"tintindex\": 0";
            case PLATE -> ", \"tintindex\": 1";
        };
        double w = 16.0 / size[0];
        double h = 16.0 / size[1];
        return "    { \"from\": " + SculptureBaker.triple(from) + ", \"to\": " + SculptureBaker.triple(to)
                + ", \"rotation\": { \"origin\": " + SculptureBaker.triple(at)
                + ", \"x\": " + SculptureBaker.number(turn[0]) + ", \"y\": " + SculptureBaker.number(turn[1])
                + ", \"z\": " + SculptureBaker.number(turn[2]) + " }" + light
                + ", \"faces\": { \"south\": { \"uv\": [" + SculptureBaker.number(leaf.x * w) + ", "
                + SculptureBaker.number(leaf.y * h) + ", " + SculptureBaker.number((leaf.x + leaf.width) * w)
                + ", " + SculptureBaker.number((leaf.y + leaf.height) * h)
                + "], \"texture\": \"#skin\"" + tint + " } } }";
    }

    private static double[] turned(double[] matrix, double[] direction) {
        double[] m = matrix.clone();
        m[3] = 0;
        m[7] = 0;
        m[11] = 0;
        return Sculpture.apply(m, direction);
    }

    // ------------------------------------------------------------------ 体に沿う絵

    /** 光線で写し取るために、面ごとの筆を引けるようにした彫刻。 */
    private static final class Target {
        final Placed placed;
        final Map<Sculpture.Face, SculptureBaker.Panel> panels = new IdentityHashMap<>();
        final Map<Sculpture.Face, SculptureBaker.Brush> brushes = java.util.Collections
                .synchronizedMap(new IdentityHashMap<>());

        Target(Placed placed) {
            this.placed = placed;
            for (var panel : SculptureBaker.panels(placed.shape(), placed.turn(), 6)) {
                if (placed.keep().test(panel.face)) {
                    panels.put(panel.face, panel);
                }
            }
        }
    }

    private void skins(Path base) throws IOException {
        Map<Placed, Target> targets = new IdentityHashMap<>();
        Map<String, double[][][]> drawn = new java.util.LinkedHashMap<>();
        for (var entry : bands.entrySet()) {
            double[][][] sheet = new double[(entry.getKey().equals(HORSE) ? 64 : 32) * SKIN_DENSITY][64 * SKIN_DENSITY][];
            for (Object[] box : entry.getValue()) {
                for (Band band : (Band[]) box[1]) {
                    band.parts().forEach(part -> targets.computeIfAbsent(part, Target::new));
                }
                trace(sheet, (int[]) box[0], (Band[]) box[1], targets, entry.getKey().equals(HORSE));
            }
            drawn.put(entry.getKey(), sheet);
        }
        Map<Integer, Double> reference = references(drawn.values().stream()
                .flatMap(Arrays::stream).flatMap(Arrays::stream));
        for (var entry : drawn.entrySet()) {
            Path folder = base.resolve("textures/entity/equipment/" + entry.getKey());
            double[][][] sheet = entry.getValue();
            for (Attire.Plate plate : Attire.Plate.values()) {
                if (plate.makes(entry.getKey().equals(HORSE) ? Attire.Piece.BODY : Attire.Piece.CHEST)) {
                    save(layer(sheet, reference, plate.tint(), false),
                            folder.resolve(id + "_" + plate.prefix() + ".png"));
                }
            }
            save(layer(sheet, reference, 0, true), folder.resolve(id + "_dye.png"));
        }
    }

    private BufferedImage layer(double[][][] sheet, Map<Integer, Double> reference, int tint,
                                boolean dye) {
        BufferedImage image = new BufferedImage(sheet[0].length, sheet.length,
                BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < sheet.length; y++) {
            for (int x = 0; x < sheet[0].length; x++) {
                double[] pixel = sheet[y][x];
                if (pixel == null || (pixel[4] == Channel.DYE.ordinal()) != dye) {
                    continue;
                }
                image.setRGB(x, y, argb(settle(pixel, reference),
                        pixel[4] == Channel.PLATE.ordinal() ? tint : 0xFFFFFF) | 0xFF000000);
            }
        }
        return image;
    }

    /** 箱の6面へ、外から見た彫刻を写す。 */
    /** @param lids 上と下の面も、埋める色が無くても写すか。人の体では見えないが、馬の顔と背は上から見える */
    private void trace(double[][][] sheet, int[] box, Band[] parts, Map<Placed, Target> targets, boolean lids) {
        int u = box[0];
        int v = box[1];
        int w = box[2];
        int h = box[3];
        int d = box[4];
        // {左上の横, 縦, 幅, 高さ}。右・正面・左・背面・上・下の順
        int[][] faces = {{u, v + d, d, h}, {u + d, v + d, w, h}, {u + d + w, v + d, d, h},
                {u + d + w + d, v + d, w, h}, {u + d, v, w, d}, {u + d + w, v, w, d}};
        double[][] outward = {{-1, 0, 0}, {0, 0, 1}, {1, 0, 0}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};
        for (int f = 0; f < 6; f++) {
            int face = f;
            int columns = faces[f][2] * SKIN_DENSITY;
            int rows = faces[f][3] * SKIN_DENSITY;
            IntStream.range(0, rows).parallel().forEach(row -> {
                for (int column = 0; column < columns; column++) {
                    double s = (column + 0.5) / columns;
                    double t = (row + 0.5) / rows;
                    double x = switch (face) {
                        case 0 -> -1;
                        case 2 -> 1;
                        case 3 -> 1 - 2 * s;
                        default -> 2 * s - 1;
                    };
                    double z = switch (face) {
                        case 0 -> 2 * s - 1;
                        case 1 -> 1;
                        case 2 -> 1 - 2 * s;
                        case 3 -> -1;
                        case 4 -> 2 * t - 1;
                        default -> 1 - 2 * t;
                    };
                    double down = face == 4 ? 0.01 : face == 5 ? h - 0.01 : t * h;
                    double[] pixel = look(parts, targets, x, down, z, outward[face], face >= 4, lids);
                    if (pixel != null) {
                        sheet[faces[face][1] * SKIN_DENSITY + row]
                                [faces[face][0] * SKIN_DENSITY + column] = pixel;
                    }
                }
            });
        }
    }

    private double[] look(Band[] bands, Map<Placed, Target> targets, double x, double down,
                          double z, double[] outward, boolean lid, boolean lids) {
        for (Band band : bands) {
            if (lid && !lids && band.fill() == null || down < band.from() || down >= band.to()) {
                continue;
            }
            double t = (down - band.from()) / (band.to() - band.from());
            Vec3 axis = band.top().lerp(band.bottom(), t);
            // 端の光線が輪郭を外さないよう、わずかに内側を通す
            double[] start = {axis.x() + x * band.halfX() * 0.93, axis.y(),
                    axis.z() + z * band.halfZ() * 0.93};
            for (int i = 0; i < 3; i++) {
                start[i] += outward[i] * 14;
            }
            double[] ray = {-outward[0], -outward[1], -outward[2]};
            double[] best = null;
            double nearest = lid ? 40 : 14 + Math.max(band.halfX(), band.halfZ());
            for (Placed part : band.parts()) {
                double[] hit = strike(targets.get(part), start, ray, nearest, outward);
                if (hit != null) {
                    nearest = hit[7];
                    best = hit;
                }
            }
            return best == null ? band.fill() : best;
        }
        return null;
    }

    /** 光線が最初に当たった、穴でない面の色。最後の値が距離である。 */
    private double[] strike(Target target, double[] start, double[] ray, double limit,
                            double[] outward) {
        double[] m = target.placed.matrix();
        double size = target.placed.size();
        double[] from = new double[3];
        double[] d = new double[3];
        double[] moved = {start[0] - m[3], start[1] - m[7], start[2] - m[11]};
        for (int i = 0; i < 3; i++) {
            from[i] = (m[i] * moved[0] + m[4 + i] * moved[1] + m[8 + i] * moved[2]) / size;
            d[i] = m[i] * ray[0] + m[4 + i] * ray[1] + m[8 + i] * ray[2];
        }
        List<Object[]> hits = new ArrayList<>();
        for (Sculpture.Solid solid : target.placed.shape().solids()) {
            double[] to = Sculpture.subtract(solid.center(), from);
            double along = Sculpture.dot(to, d);
            if (Sculpture.dot(to, to) - along * along > solid.radius() * solid.radius()) {
                continue;
            }
            double near = 0;
            double far = limit / size;
            Sculpture.Face entered = null;
            for (Sculpture.Face face : solid.faces()) {
                double speed = Sculpture.dot(face.normal(), d);
                double gap = face.offset() - Sculpture.dot(face.normal(), from);
                if (Math.abs(speed) < 1e-9) {
                    if (gap < 0) {
                        far = -1;
                    }
                } else if (speed < 0) {
                    if (gap / speed > near) {
                        near = gap / speed;
                        entered = face;
                    }
                } else {
                    far = Math.min(far, gap / speed);
                }
            }
            if (entered != null && near <= far && target.panels.containsKey(entered)) {
                hits.add(new Object[] {near, entered});
            }
        }
        hits.sort((a, b) -> Double.compare((double) a[0], (double) b[0]));
        for (Object[] hit : hits) {
            Sculpture.Face face = (Sculpture.Face) hit[1];
            SculptureBaker.Panel panel = target.panels.get(face);
            SculptureBaker.Brush brush = target.brushes.computeIfAbsent(face,
                    key -> new SculptureBaker.Brush(target.placed.shape(),
                            target.placed.shape().solids(), panel, new Random(id.hashCode())));
            double[] at = new double[3];
            for (int i = 0; i < 3; i++) {
                at[i] = from[i] + d[i] * (double) hit[0] - panel.middle[i];
            }
            double[] pixel = panel.pixel(new double[] {Sculpture.dot(at, panel.u),
                    Sculpture.dot(at, panel.v)});
            double[] color = brush.at(pixel[0], pixel[1]);
            if (color == null || color[3] < 128) {
                continue;
            }
            if (!face.finish().glows()) {
                double k = panel.drawn / SculptureBaker.light(outward);
                for (int i = 0; i < 3; i++) {
                    color[i] = Math.min(255, color[i] * k);
                }
            }
            double[] split = tinted(face.finish(), color, true);
            return split[6] == 0 ? null : new double[] {split[0], split[1], split[2], split[3],
                    split[4], split[5], split[6], (double) hit[0] * size};
        }
        return null;
    }
}
