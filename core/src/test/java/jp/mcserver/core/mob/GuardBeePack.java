package jp.mcserver.core.mob;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import jp.mcserver.core.mob.GuardBeeBody.Part;
import jp.mcserver.core.mob.PixelModel.Box;
import jp.mcserver.core.mob.PixelModel.Finish;
import jp.mcserver.core.mob.PixelModel.Side;
import jp.mcserver.core.raid.Vec3;

/**
 * 番蜂のモデルと絵を書き出す。
 *
 * <p>実行: {@code java -cp out jp.mcserver.core.mob.GuardBeePack ../resourcepack}
 */
public final class GuardBeePack {

    /** 1単位あたりの画素数。 */
    static final int DENSITY = 2;

    private static final int PADDING = 1;
    private static final String TEXTURE = "item/mob/" + GuardBee.ID;

    /** 面1枚の、絵の中の置き場所。 */
    static final class Patch {
        final Part part;
        final Box box;
        final Side side;
        final int width;
        final int height;
        int x;
        int y;

        Patch(Part part, Box box, Side side) {
            this.part = part;
            this.box = box;
            this.side = side;
            this.width = Math.max(1, (int) Math.round(box.width(side) * DENSITY));
            this.height = Math.max(1, (int) Math.round(box.height(side) * DENSITY));
        }
    }

    final Map<Part, PixelModel> models = new EnumMap<>(Part.class);
    final List<Patch> patches = new ArrayList<>();
    final BufferedImage image;

    GuardBeePack() {
        for (Part part : Part.values()) {
            PixelModel model = GuardBeeSculpture.of(part);
            models.put(part, model);
            for (Box box : model.boxes) {
                for (Side side : box.sides()) {
                    patches.add(new Patch(part, box, side));
                }
            }
        }
        int size = 128;
        while (!pack(size)) {
            size *= 2;
        }
        image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (Patch patch : patches) {
            for (int py = 0; py < patch.height; py++) {
                for (int px = 0; px < patch.width; px++) {
                    image.setRGB(patch.x + px, patch.y + py, color(patch, px, py));
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        Path root = Path.of(args.length > 0 ? args[0] : "../resourcepack").resolve("assets/raid");
        new GuardBeePack().write(root);
    }

    private boolean pack(int size) {
        List<Patch> ordered = new ArrayList<>(patches);
        ordered.sort(Comparator.comparingInt((Patch p) -> -p.height).thenComparingInt(p -> -p.width));
        int x = PADDING;
        int y = PADDING;
        int shelf = 0;
        for (Patch patch : ordered) {
            if (x + patch.width + PADDING > size) {
                x = PADDING;
                y += shelf + PADDING;
                shelf = 0;
            }
            if (y + patch.height + PADDING > size) {
                return false;
            }
            patch.x = x;
            patch.y = y;
            x += patch.width + PADDING;
            shelf = Math.max(shelf, patch.height);
        }
        return true;
    }

    private void write(Path root) throws IOException {
        Path png = root.resolve("textures/" + TEXTURE + ".png");
        Files.createDirectories(png.getParent());
        ImageIO.write(image, "png", png.toFile());
        Path folder = root.resolve("models/mob/" + GuardBee.ID);
        Path items = root.resolve("items/mob/" + GuardBee.ID);
        Files.createDirectories(folder);
        Files.createDirectories(items);
        for (Part part : Part.values()) {
            Files.writeString(folder.resolve(part.model() + ".json"), model(part), StandardCharsets.UTF_8);
            // 殴られたときに赤く染めるため、色を後から掛けられるようにしておく
            Files.writeString(items.resolve(part.model() + ".json"),
                    "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"raid:mob/" + GuardBee.ID
                            + "/" + part.model() + "\", \"tints\": [{ \"type\": \"minecraft:custom_model_data\","
                            + " \"index\": 0, \"default\": 16777215 }] } }\n", StandardCharsets.UTF_8);
        }
        System.out.printf("[%s] %d×%d、部位 %d、箱 %d、面 %d%n", TEXTURE, image.getWidth(), image.getHeight(),
                models.size(), models.values().stream().mapToInt(m -> m.boxes.size()).sum(), patches.size());
    }

    private String model(Part part) {
        List<String> elements = new ArrayList<>();
        double k = 16.0 / image.getWidth();
        for (Box box : models.get(part).boxes) {
            List<String> faces = new ArrayList<>();
            for (Patch p : patches) {
                if (p.part == part && p.box == box) {
                    faces.add("\"" + p.side.label + "\": { \"uv\": [" + number(p.x * k) + ", " + number(p.y * k)
                            + ", " + number((p.x + p.width) * k) + ", " + number((p.y + p.height) * k)
                            + "], \"texture\": \"#skin\", \"tintindex\": 0 }");
                }
            }
            Vec3 m = box.middle().plus(new Vec3(8, 8, 8));
            Vec3 h = box.size().times(0.5);
            Vec3 from = m.minus(h);
            Vec3 to = m.plus(h);
            if (Math.min(from.x(), Math.min(from.y(), from.z())) < -16
                    || Math.max(to.x(), Math.max(to.y(), to.z())) > 32) {
                throw new IllegalStateException(part + " がモデルの範囲に収まらない: " + box);
            }
            Vec3 t = box.turn();
            String turn = t.equals(Vec3.ZERO) ? "" : ", \"rotation\": { \"origin\": " + triple(m) + ", \"x\": "
                    + number(t.x()) + ", \"y\": " + number(t.y()) + ", \"z\": " + number(t.z()) + " }";
            elements.add("    { \"from\": " + triple(from) + ", \"to\": " + triple(to) + turn
                    + (box.finish().glows() ? ", \"light_emission\": 15" : "")
                    + ", \"faces\": { " + String.join(", ", faces) + " } }");
        }
        return "{\n  \"__comment\": \"番蜂（minecraft_server_spec.md §1.5）/ 自動生成（core の GuardBeePack）\",\n"
                + "  \"textures\": { \"skin\": \"raid:" + TEXTURE + "\", \"particle\": \"#skin\" },\n"
                + "  \"elements\": [\n" + String.join(",\n", elements) + "\n  ]\n}\n";
    }

    private static String triple(Vec3 v) {
        return "[" + number(v.x()) + ", " + number(v.y()) + ", " + number(v.z()) + "]";
    }

    private static String number(double value) {
        double rounded = Math.round(value * 10000) / 10000.0;
        return rounded == Math.rint(rounded) ? String.valueOf((long) rounded)
                : String.format(Locale.ROOT, "%s", rounded);
    }

    // ------------------------------------------------------------------ 塗り

    private static int color(Patch patch, int px, int py) {
        Box box = patch.box;
        Side side = patch.side;
        double w = box.width(side);
        double h = box.height(side);
        // 面の中での位置。u は右、v は上へ進む（-0.5〜0.5）
        double u = (px + 0.5) / patch.width - 0.5;
        double v = 0.5 - (py + 0.5) / patch.height;
        Vec3 local = side.normal.times(Math.abs(side.normal.dot(box.size())) / 2)
                .plus(side.u.times(u * w)).plus(side.v.times(v * h));
        if (box.mirrored()) {
            local = new Vec3(-local.x(), local.y(), local.z());   // 左右で同じ模様にする
        }
        Box drawn = box.mirrored() ? new Box(box.finish(), new Vec3(-box.middle().x(), box.middle().y(),
                box.middle().z()), box.size(), new Vec3(box.turn().x(), -box.turn().y(), -box.turn().z()),
                box.flat(), false) : box;
        Vec3 at = drawn.place(local);
        boolean edge = px == 0 || py == 0 || px == patch.width - 1 || py == patch.height - 1;
        long seed = Math.round(drawn.middle().x() * 7 + drawn.middle().y() * 131 + drawn.middle().z() * 17)
                + box.finish().ordinal() * 1009L;
        return switch (box.finish()) {
            case FUR, THIGH -> fur(box, side, local, at, v, h, seed);
            case MUSCLE -> muscle(side, local, at, edge, seed);
            case CHITIN -> chitin(local, v, edge, seed, 1);
            case PLATE -> plate(side, local, u, v, edge, seed);
            case STRIPE -> stripe(local, at, side, seed);
            case MOUTH -> shade(0x6E1F1E, 0.75 + 0.4 * noise(seed, px, py));
            case TOOTH -> shade(0xF1E2BC, 0.72 + 0.28 * (v + 0.5) + (edge ? 0.04 : 0));
            case GLOW -> shade(0xFF9A2E, edge ? 1 : 1.25);
            case WING -> wing(box, local);
        };
    }

    /** 毛。縦の筋を束ね、板なら先を不揃いに尖らせる。 */
    private static int fur(Box box, Side side, Vec3 local, Vec3 at, double v, double h, long seed) {
        double across = Math.abs(side.normal.x()) > 0.5 ? local.z() : local.x();
        double along = side.normal.y() != 0 ? local.z() : local.y();
        int strand = (int) Math.floor(across * DENSITY);
        double lock = noise(seed, Math.floor(strand / 2.0), 3);
        double fine = noise(seed, strand, Math.floor(along * DENSITY / 3 + lock * 4));
        if (box.flat()) {
            // 房ごとに長さを変える。房の中央ほど長い
            int tuft = Math.floorDiv(strand, 3);
            int inside = Math.floorMod(strand, 3);
            double reach = 0.42 + 0.42 * noise(seed + 5, tuft, 0) + (inside == 1 ? 0.24 : inside == 0 ? 0 : -0.14);
            if (0.5 - v > reach) {
                return 0;
            }
        }
        double deep = box.flat() ? 0.5 - v : 0;
        // 箱の下ほど影に入る。毛先だけは明るい
        double k = side == Side.UP ? 1.06 : side == Side.DOWN ? 0.62
                : 1.0 - 0.20 * (0.5 - v) * Math.min(1, h / 5);
        k *= 0.89 + 0.14 * fine + 0.08 * lock;
        k *= 1 - 0.10 * deep;
        int base = fine > 0.9 ? 0xFFCB55 : fine < 0.12 ? 0xC98820 : lock > 0.5 ? 0xF2B433 : 0xE8A528;
        if (box.finish() == Finish.THIGH && !box.flat() && side.normal.y() == 0) {
            // 腿の黒い斑点
            double[][] spots = {{1.4, 1.5}, {-1.4, -1.7}};
            for (double[] spot : spots) {
                if (Math.abs(across - spot[0]) < 0.5 && Math.abs(along - spot[1]) < 0.55) {
                    return shade(0x4A2F1C, k);
                }
            }
        }
        return shade(base, k);
    }

    /** 黒褐色の胴。腹は中央の溝と横の節で割れて見える。 */
    private static int muscle(Side side, Vec3 local, Vec3 at, boolean edge, long seed) {
        double k = 0.86 + 0.2 * noise(seed, Math.floor(local.x() * 2 + local.z() * 2), Math.floor(at.y() * 2));
        if (side == Side.SOUTH) {
            double x = Math.abs(at.x());
            double band = Math.floorMod((int) Math.floor(at.y() * DENSITY), 4);
            if (x < 0.5 || (at.y() < 7.5 && x < 2.6 && band == 0)) {
                k *= 0.62;
            } else if (at.y() < 7.5 && x < 2.6 && band == 3) {
                k *= 1.34;
            } else if (x >= 2.6 && x < 3.1) {
                k *= 0.7;
            }
            if (at.y() > 7.5 && at.y() < 8.6) {
                k *= 1.25;
            }
        }
        if (side == Side.UP) {
            k *= 1.15;
        } else if (side == Side.DOWN) {
            k *= 0.7;
        }
        return shade(0x4A3A37, edge ? k * 0.9 : k);
    }

    /** 黒い殻。上の縁に光を拾い、下の縁は沈む。 */
    private static int chitin(Vec3 local, double v, boolean edge, long seed, double bright) {
        double grain = noise(seed, Math.floor(local.x() * 2 + 40), Math.floor(local.y() * 2) + Math.floor(local.z() * 2) * 31);
        double k = bright * (0.84 + 0.26 * grain + 0.3 * v);
        return shade(grain > 0.9 ? 0x5C464A : 0x3B2E33, edge ? k * 1.14 : k);
    }

    /** 磨かれた面。斜めの艶が1本走る。 */
    private static int plate(Side side, Vec3 local, double u, double v, boolean edge, long seed) {
        double gloss = Math.abs(u * 0.7 + v - 0.14);
        double k = 0.78 + 0.34 * v + 0.06 * noise(seed, Math.floor(local.x() * 2 + 9), Math.floor(local.y() * 2));
        int base = 0x3A3034;
        if (gloss < 0.10 && side != Side.DOWN) {
            base = 0x75656A;
        } else if (gloss < 0.2 && side != Side.DOWN) {
            base = 0x524449;
        }
        return shade(edge ? 0x54464A : base, edge ? k * 1.05 : k);
    }

    /** 黄と黒の縞。境目は毛羽立つ。 */
    private static int stripe(Vec3 local, Vec3 at, Side side, long seed) {
        double across = Math.abs(side.normal.x()) > 0.5 ? local.z() : local.x();
        int strand = (int) Math.floor(across * DENSITY);
        double ragged = at.y() + (noise(77, strand, side.ordinal()) - 0.5) * 0.9;
        double phase = Math.floorMod((long) Math.floor((ragged + 0.9) * 100), 340L) / 340.0;
        boolean black = phase < 0.46;
        double k = 0.84 + 0.26 * noise(seed, strand, Math.floor(at.y() * 2));
        k *= 1.08 - 0.5 * Math.pow(Math.abs(across) / 4.4, 2);   // 丸い腹に見えるよう、端を沈める
        if (side == Side.DOWN) {
            k *= 0.7;
        }
        return shade(black ? 0x33272A : phase > 0.88 ? 0xC07F1B : 0xF0AE2C, k);
    }

    /** 透ける羽。前の縁と付け根に太い筋が走り、細い筋が網になる。 */
    private static int wing(Box box, Vec3 local) {
        double length = box.size().x();
        double half = box.size().y() / 2;
        double t = local.x() / length + 0.5;          // 付け根 0 → 先 1
        double y = local.y() / half;                    // 前の縁 1 → 後ろ −1
        double front = 0.96 - 0.5 * Math.pow(1 - t, 3) - 0.9 * Math.pow(Math.max(0, t - 0.72) / 0.28, 2.4);
        double rear = -(0.08 + 0.92 * Math.sin(Math.PI * Math.min(1, 0.06 + 0.62 * t)))
                * (1 - Math.pow(Math.max(0, t - 0.66) / 0.34, 2.6)) + 0.04;
        double step = 1.0 / (half * DENSITY);
        if (y > front + step * 0.3 || y < rear - step * 0.3 || t > 0.995) {
            return 0;
        }
        boolean rim = y > front - step * 1.1;
        boolean root = t < 0.13 && Math.abs(y - front) < 0.5;
        if (rim || root) {
            return alpha(0x3E322E, 235);
        }
        // 付け根から扇に開く筋
        double fan = Math.pow(t, 0.8);
        double[] ribs = {0.5 + 0.02 * fan, 0.45 - 0.5 * fan, 0.4 - 1.05 * fan};
        for (double rib : ribs) {
            if (Math.abs(y - rib) < step * 0.55 && t < 0.86) {
                return alpha(0x6B5848, 190);
            }
        }
        // 筋どうしをつなぐ短い節
        double row = y > ribs[0] ? 0 : y > ribs[1] ? 1 : y > ribs[2] ? 2 : 3;
        double node = (t * 4.5 + row * 0.37 + y * 0.22 + 1) % 1;
        if (t > 0.3 && node < 4.5 / (length * DENSITY)) {
            return alpha(0x7C6754, 160);
        }
        if (y < rear + step * 1.0) {
            return alpha(0x9A8266, 170);
        }
        double k = 0.94 + 0.1 * noise(5, Math.floor(t * 12), Math.floor(y * 4));
        return alpha(shade(0xF3E3C3, k), 118);
    }

    private static int alpha(int rgb, int alpha) {
        return alpha << 24 | rgb & 0xFFFFFF;
    }

    private static int shade(int rgb, double k) {
        int r = channel((rgb >> 16 & 255) * k);
        int g = channel((rgb >> 8 & 255) * k);
        int b = channel((rgb & 255) * k);
        return 255 << 24 | r << 16 | g << 8 | b;
    }

    private static int channel(double value) {
        return (int) Math.max(0, Math.min(255, Math.round(value)));
    }

    /** 格子点ごとに決まる 0〜1 の値。 */
    private static double noise(long seed, double x, double y) {
        long h = seed * 0x9E3779B97F4A7C15L + (long) x * 0xC2B2AE3D27D4EB4FL + (long) y * 0x165667B19E3779F9L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h >>> 11) / (double) (1L << 53);
    }
}
