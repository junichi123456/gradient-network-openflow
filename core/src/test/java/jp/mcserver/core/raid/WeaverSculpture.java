package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.PilgrimSculpture.along;
import static jp.mcserver.core.raid.PilgrimSculpture.mix;
import static jp.mcserver.core.raid.PilgrimSculpture.pleat;
import static jp.mcserver.core.raid.Regalia.bump;
import static jp.mcserver.core.raid.Sculpture.p;
import static jp.mcserver.core.raid.Sculpture.Finish.CHITIN;
import static jp.mcserver.core.raid.Sculpture.Finish.COURT;
import static jp.mcserver.core.raid.Sculpture.Finish.CRIMSON;
import static jp.mcserver.core.raid.Sculpture.Finish.FLESH;
import static jp.mcserver.core.raid.Sculpture.Finish.GLANCE;
import static jp.mcserver.core.raid.Sculpture.Finish.IRON;
import static jp.mcserver.core.raid.Sculpture.Finish.LOOM;
import static jp.mcserver.core.raid.Sculpture.Finish.MASK;
import static jp.mcserver.core.raid.Sculpture.Finish.NEEDLE;
import static jp.mcserver.core.raid.Sculpture.Finish.PEARL;
import static jp.mcserver.core.raid.Sculpture.Finish.PETAL;
import static jp.mcserver.core.raid.Sculpture.Finish.RUBY;
import static jp.mcserver.core.raid.Sculpture.Finish.STANDARD;
import static jp.mcserver.core.raid.Sculpture.Finish.THREAD;
import static jp.mcserver.core.raid.Sculpture.Finish.TRESS;
import static jp.mcserver.core.raid.Sculpture.Finish.VIOLET;

import java.util.Arrays;
import java.util.Map;
import java.util.Random;
import jp.mcserver.core.raid.PilgrimSculpture.Cloth;
import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 綻びの織女の彫刻（`raid_species.md` §5）。
 *
 * <p>上半身は宮廷の織り手、下は裂けた三つの国の旗。背に、欠けた織り枠と六本の腕を負う。
 *
 * <p>衣と旗は<b>裾の先を原点とした個体の座標</b>（1ブロック16単位）で書き、部位ごとの立ち姿の
 * 位置を打ち消して収める。背の腕は、付け根を原点に -Y へ伸び、<b>+X が曲がりの外側</b>を向く。
 */
final class WeaverSculpture {

    private WeaverSculpture() {
    }

    private static final Map<String, Skeleton.Mat4> STANCE = WeaverDefinition.stance();

    static Sculpture of(String part) {
        return KnightSculpture.build(s -> {
            if (!part.equals("頭") && !part.endsWith("前腕")) {
                s.lean();
            }
            switch (part) {
                case "頭" -> head(s);
                case "織り枠" -> frame(s);
                case "右前腕" -> {
                    s.at(0, -3.55, 0, () -> s.scaled(0.86, 0.90, 0.86, () -> PilgrimSculpture.hand(s, false, FLESH, PETAL, CHEEK)));
                    s.lean();
                    bareArm(s);
                }
                case "左前腕" -> {
                    s.at(0, -3.55, 0, () -> s.scaled(0.86, 0.90, 0.86, () -> s.mirrored(() -> PilgrimSculpture.hand(s, false, FLESH, PETAL, LAP))));
                    s.lean();
                    bareArm(s);
                    s.within(STANCE.get(part), () -> leftSleeve(s));
                }
                default -> {
                    if (part.startsWith("第")) {
                        limb(s, part);
                    } else {
                        s.within(STANCE.get(part), () -> garment(s, part));
                    }
                }
            }
        });
    }

    private static void garment(Sculpture s, String part) {
        switch (part) {
            case "胴" -> torso(s);
            case "右腕" -> rightSleeve(s);
            case "左腕" -> leftShoulder(s);
            case "黒旗" -> blackBanner(s);
            case "赤旗" -> redBanner(s);
            case "白旗" -> whiteBanner(s);
            default -> throw new IllegalArgumentException("彫刻の無い部位である: " + part);
        }
    }

    /** 1単位あたりの画素数。 */
    static int density(String part) {
        return switch (part) {
            case "頭" -> 13;
            case "胴", "右前腕" -> 12;
            case "織り枠" -> 9;
            default -> part.startsWith("第") ? 9 : 11;
        };
    }

    private static double[] vec(Vec3 q) {
        return p(q.x(), q.y(), q.z());
    }

    private static double[] joint(String part) {
        return vec(STANCE.get(part).position());
    }

    private static double[] plus(double[] a, double[] b, double k) {
        return p(a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k);
    }

    /** 八面の珠。 */
    private static void bead(Sculpture s, Finish finish, double[] at, double r, double tall) {
        s.hull(finish, p(at[0] - r, at[1], at[2]), p(at[0] + r, at[1], at[2]), p(at[0], at[1], at[2] - r),
                p(at[0], at[1], at[2] + r), p(at[0], at[1] - tall, at[2]), p(at[0], at[1] + tall, at[2]));
    }

    private static void thread(Sculpture s, double r, double[]... path) {
        double[] radii = new double[path.length];
        Arrays.fill(radii, r);
        s.tube(THREAD, 3, radii, path);
    }

    // ------------------------------------------------------------------ 顔

    /** 段ごとの、顔の半分の幅と前への深さ（高さ・幅・深さ）。顎は細く、頬はなだらか。 */
    private static final double[][] SKULL = {{-4.40, 0.40, 2.40}, {-4.16, 0.82, 2.82}, {-3.68, 1.24, 2.94},
            {-2.95, 1.86, 2.90}, {-2.1, 2.32, 2.92}, {-1.2, 2.60, 2.94}, {0.0, 2.68, 2.92}, {1.0, 2.70, 3.02},
            {2.2, 2.68, 3.04}, {3.4, 2.56, 2.74}};

    private static double[] skull(double y) {
        int i = 0;
        while (i < SKULL.length - 2 && y > SKULL[i + 1][0]) {
            i++;
        }
        double t = Math.max(0, Math.min(1, (y - SKULL[i][0]) / (SKULL[i + 1][0] - SKULL[i][0])));
        double[] a = SKULL[Math.max(0, i - 1)];
        double[] b = SKULL[i];
        double[] c = SKULL[i + 1];
        double[] d = SKULL[Math.min(SKULL.length - 1, i + 2)];
        double[] r = new double[3];
        for (int k = 1; k < 3; k++) {
            r[k] = 0.5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t
                    + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t);
        }
        return r;
    }

    /** 鼻筋の高さ。{@code y, 前への出} の並び。細く、先がわずかに上を向く。 */
    private static final double[] RIDGE = {-1.40, 0.0, -1.27, 0.40, -1.10, 0.78, -0.92, 0.86, -0.62, 0.68, -0.22, 0.48,
            0.20, 0.34, 0.60, 0.25, 1.10, 0.14, 1.70, 0};

    /** 口の線の高さ。 */
    static double mouth(double side) {
        return -2.22 - 0.06 * side * side + 0.03 * Math.cos(side * 5.0);
    }

    static double brow(double side) {
        return 1.22 + 0.24 * (side - 0.35) - 0.26 * Math.pow(Math.max(0, side - 1.05), 2);
    }

    /**
     * 上まぶたと下まぶたの線。{@code k} は目頭 −1、目尻 1。
     *
     * <p>伏せた目なので、上まぶたは真ん中が下がり、開いているのは下の細い三日月だけである。
     */
    static double lid(double k, boolean upper) {
        double arch = Math.pow(Math.max(0, 1 - k * k), 0.62);
        return upper ? Loomwork.EYE_Y + 0.10 * arch + 0.10 * k : Loomwork.EYE_Y - 0.31 * arch + 0.10 * k;
    }

    static double faceZ(double x, double y) {
        double side = Math.abs(x);
        double[] row = skull(y);
        double part = Math.min(1, side / row[1]);
        double z = row[2] * Math.pow(Math.max(0, 1 - part * part * part), 0.62);
        double nose = 0;
        for (int i = 0; i + 3 < RIDGE.length; i += 2) {
            if (y >= RIDGE[i] && y <= RIDGE[i + 2]) {
                double t = (y - RIDGE[i]) / (RIDGE[i + 2] - RIDGE[i]);
                t = t * t * (3 - 2 * t);
                nose = RIDGE[i + 1] + (RIDGE[i + 3] - RIDGE[i + 1]) * t;
            }
        }
        double broad = y < -0.8 ? 0.27 : 0.21 + Math.max(0, y + 0.3) * 0.10;
        z += nose * Math.exp(-Math.pow(side / broad, 2.2));
        z += 0.24 * bump(side - 0.33, 0.13, y + 1.06, 0.16);                         // 小鼻
        z += 0.16 * bump(side - 1.15, 0.90, y - brow(side) - 0.05, 0.26);            // 眉の骨
        z -= 0.32 * bump(side - Loomwork.EYE_X, 0.76, y - Loomwork.EYE_Y - 0.04, 0.42);   // 眼窩
        z -= 0.12 * bump(side - 0.55, 0.20, y - 0.20, 0.30);
        z += 0.20 * bump(side - 1.80, 0.60, y + 0.70, 0.42);                         // 頬骨
        z -= 0.10 * bump(side - 1.62, 0.46, y + 2.05, 0.70);                         // 頬のくぼみ
        z -= 0.06 * bump(side, 0.09, y + 1.72, 0.22);                                // 人中
        z += 0.24 * bump(side, 0.52, y - mouth(side) - 0.14, 0.13);                  // 上唇
        z += 0.30 * bump(side, 0.44, y - mouth(side) + 0.18, 0.15);                  // 下唇
        z -= 0.22 * bump(side, 0.74, y - mouth(side), 0.05);
        z -= 0.10 * bump(side - 0.84, 0.13, y + 2.26, 0.16);
        z -= 0.18 * bump(side, 0.50, y + 2.82, 0.19);
        z += 0.30 * bump(side, 0.50, y + 3.60, 0.42);                                // 顎
        return z;
    }

    private static double[] facePoint(double k, double y) {
        double a = Math.toRadians(104) * Math.signum(k) * Math.pow(Math.abs(k), 1.30);
        double[] row = skull(y);
        if (Math.abs(a) > Math.PI / 2) {
            return p(row[1] * Math.signum(a), y, -(Math.abs(a) - Math.PI / 2) * 5.5);
        }
        double x = row[1] * Math.signum(a) * Math.pow(Math.abs(Math.sin(a)), 0.95);
        return p(x, y, faceZ(x, y));
    }

    /** 口を縫う糸の数と、1針の上下の穴。針目は少しずつ傾いて、そろわない。 */
    static final int STITCHES = 5;

    static double[][] stitch(int i) {
        double x = -0.60 + i * 0.30;
        double lean = (i % 2 == 0 ? 1 : -1) * 0.07;
        double open = 0.43 - 0.04 * Math.abs(i - 2);
        return new double[][] {{x - lean, mouth(Math.abs(x)) + open}, {x + lean, mouth(Math.abs(x)) - open - 0.03}};
    }

    private static void head(Sculpture s) {
        // 頭蓋の芯
        s.cone(TRESS, 10, p(0, -3.0, -1.0), 2.0, p(0, 0.4, -0.75), 2.62);
        s.cone(TRESS, 10, p(0, 0.4, -0.75), 2.62, p(0, 3.8, -0.5), 2.55);
        int across = 27;
        double[] heights = {-4.36, -4.16, -3.88, -3.55, -3.20, -2.90, -2.69, -2.52, -2.39, -2.26, -2.15, -2.04, -1.89,
                -1.70, -1.48, -1.32, -1.16, -0.98, -0.74, -0.50, -0.22, 0.02, 0.24, 0.46, 0.70, 0.95, 1.25, 1.65, 2.15,
                2.6};
        double[][][] mesh = new double[heights.length][across + 1][];
        for (int v = 0; v < heights.length; v++) {
            for (int u = 0; u <= across; u++) {
                mesh[v][u] = facePoint((double) u / across * 2 - 1, heights[v]);
            }
        }
        s.shell(MASK, mesh, 0.35, false, false);
        s.both(() -> eye(s));
        // 口の縫い目。糸が唇を引き絞って渡る
        for (int i = 0; i < STITCHES; i++) {
            double[][] hole = stitch(i);
            double x = (hole[0][0] + hole[1][0]) / 2;
            double y = mouth(Math.abs(x));
            s.tube(TRESS, 3, new double[] {0.020, 0.026, 0.026, 0.020}, p(hole[0][0], hole[0][1], faceZ(hole[0][0], hole[0][1]) - 0.03),
                    p(x - 0.01, y + 0.17, faceZ(x, y + 0.17) + 0.04), p(x + 0.01, y - 0.18, faceZ(x, y - 0.18) + 0.04),
                    p(hole[1][0], hole[1][1], faceZ(hole[1][0], hole[1][1]) - 0.03));
        }
        // 結び残した糸の端が、口の端から垂れる
        double[][] last = stitch(0);
        s.tube(TRESS, 3, new double[] {0.035, 0.035, 0.03, 0.02}, p(last[1][0], last[1][1], faceZ(last[1][0], last[1][1])),
                p(-0.80, -3.2, faceZ(-0.80, -3.2) + 0.05), p(-0.74, -4.2, 2.80), p(-0.86, -5.3, 2.85));
        // 額の赤い石
        double brow = faceZ(0, 1.75);
        s.hull(RUBY, p(0, 1.92, brow + 0.02), p(0, 1.02, brow + 0.02), p(-0.19, 1.52, brow), p(0.19, 1.52, brow),
                p(0, 1.54, brow + 0.20));
        s.lean();
        tresses(s);
        crown(s);
        s.both(() -> {
            // 耳飾り。赤い房と金の輪
            double[] ear = p(2.62, -1.15, 0.35);
            bead(s, THREAD, ear, 0.17, 0.17);
            bead(s, RUBY, p(ear[0] + 0.04, ear[1] - 0.62, ear[2] + 0.04), 0.27, 0.40);
            for (int i = 0; i < 3; i++) {
                s.tube(PETAL, 3, new double[] {0.07, 0.10, 0.02}, p(ear[0] + 0.04, -2.1, ear[2] + 0.04),
                        p(ear[0] + (i - 1) * 0.13, -2.9, ear[2] + 0.12), p(ear[0] + (i - 1) * 0.24, -3.9 - i * 0.2, ear[2] + 0.1));
            }
        });
    }

    private static void eye(Sculpture s) {
        int wide = 8;
        double[][][] ball = new double[3][wide + 1][];
        double[][][] hood = new double[5][wide + 1][];
        double[][] lower = new double[wide + 1][];
        double[] thin = new double[wide + 1];
        double[][] lash = new double[wide + 3][];
        double[] dark = new double[wide + 3];
        for (int u = 0; u <= wide; u++) {
            double k = (double) u / wide * 2 - 1;
            double x = Loomwork.EYE_X + Loomwork.EYE_HALF * k;
            double top = lid(k, true);
            double low = lid(k, false);
            double round = 0.24 * (1 - k * k);
            double z = faceZ(x, Loomwork.EYE_Y) + 0.12 + round;
            for (int v = 0; v < 3; v++) {
                ball[v][u] = p(x, low - 0.04 + v / 2.0 * (top - low + 0.12), z - 0.06 * v * 0);
            }
            double over = 0.10 * (1 - 0.5 * k * k);
            hood[0][u] = p(x, top + 0.02, z - 0.08);
            hood[1][u] = p(x, top, z + over);
            hood[2][u] = p(x, top + 0.14, z + over + 0.02);
            hood[3][u] = p(x, top + 0.30, Math.max(z + over * 0.4 - 0.04, faceZ(x, top + 0.30) + 0.03));
            hood[4][u] = p(x, top + 0.52, faceZ(x, top + 0.52) - 0.05);
            lower[u] = p(x, low - 0.03, z + 0.01);
            thin[u] = 0.030 + 0.030 * (1 - k * k);
            lash[u] = p(x, top + 0.005, z + over + 0.03);
            dark[u] = 0.030 + 0.030 * Math.min(1, (k + 1) * 0.9);
        }
        double[] end = lash[wide];
        lash[wide + 1] = p(end[0] + 0.24, end[1] + 0.08, faceZ(end[0] + 0.24, end[1]) + 0.05);
        lash[wide + 2] = p(end[0] + 0.48, end[1] + 0.22, faceZ(end[0] + 0.48, end[1] + 0.2) + 0.02);
        dark[wide + 1] = 0.045;
        dark[wide + 2] = 0.012;
        s.shell(GLANCE, ball, 0.2, false, false);
        s.shell(MASK, hood, 0.06, false, false);
        s.tube(MASK, 4, thin, lower);
        s.tube(TRESS, 4, dark, lash);
        // 伏せたまつ毛
        for (int i = 0; i < 4; i++) {
            double[] a = lash[5 + i];
            double out = 0.08 + i * 0.05;
            s.hull(TRESS, p(a[0] - 0.045, a[1], a[2]), p(a[0] + 0.045, a[1], a[2]), p(a[0], a[1] + 0.03, a[2] + 0.02),
                    p(a[0] + out, a[1] - 0.17 - 0.02 * i, a[2] + 0.16));
        }
        // 細く長い眉
        double[][] brow = new double[7][];
        double[] thick = {0.015, 0.036, 0.048, 0.048, 0.040, 0.026, 0.01};
        for (int i = 0; i < 7; i++) {
            double x = 0.50 + i * 0.27;
            brow[i] = p(x, brow(x) + 0.10, faceZ(x, brow(x) + 0.10) + 0.01);
        }
        s.tube(TRESS, 4, thick, brow);
    }

    /** 波打つ黒髪。冠の下から肩へ落ち、毛先が外へ跳ねる。 */
    private static void tresses(Sculpture s) {
        // 頭の丸みを覆う面
        int around = 22;
        double[][] table = {{-3.4, 2.65, 2.55}, {-1.0, 3.05, 3.05}, {1.2, 3.12, 3.15}, {3.0, 2.92, 2.98}};
        double[][][] cap = new double[table.length][around + 1][];
        for (int v = 0; v < table.length; v++) {
            for (int u = 0; u <= around; u++) {
                double a = Math.toRadians(72 + 216.0 * u / around);
                double wave = 0.10 * Math.sin(u * 2.1 + v);
                cap[v][u] = p(Math.sin(a) * (table[v][1] + wave), table[v][0], Math.cos(a) * (table[v][2] + wave) - 0.55);
            }
        }
        s.shell(TRESS, cap, 0.2, false, false);
        Random random = new Random(17);
        for (int i = 0; i < 32; i++) {
            double t = (i + 0.5) / 32;
            double a = Math.toRadians(60 + 240 * t + (random.nextDouble() - 0.5) * 7);
            double sin = Math.sin(a);
            double cos = Math.cos(a);
            double back = Math.max(0, -cos);
            double tall = 7.8 + 5.4 * back + 3.0 * random.nextDouble();
            double belly = 0.75 + 0.55 * random.nextDouble();
            double flip = 0.7 + 1.5 * random.nextDouble();
            double wide = 0.52 + 0.30 * random.nextDouble();
            double phase = random.nextDouble() * 6;
            double[][] path = new double[8][];
            double[] radii = new double[8];
            for (int k = 0; k < 8; k++) {
                double f = k / 7.0;
                double grow = Math.min(1, f * 2.4);
                double r = 2.70 + belly * Math.sin(Math.PI * Math.min(1, 0.05 + f * 0.95)) + 0.55 * f + flip * Math.pow(f, 3.6)
                        + 0.30 * Math.sin(phase + f * 9.5) * grow;
                double wave = 0.66 * Math.sin(phase * 1.7 + f * 9.0) * grow;
                path[k] = p(sin * r + cos * wave, 3.0 - tall * f + 0.75 * Math.pow(f, 6) * flip,
                        cos * r - sin * wave - 0.55 - 0.45 * back * f);
                radii[k] = k == 7 ? 0.02 : wide * (0.72 + 0.45 * Math.sin(Math.PI * (0.10 + 0.72 * f))) * (1 - 0.80 * f * f);
            }
            s.tube(TRESS, 3, radii, path);
        }
        // 細くほつれた毛
        for (int i = 0; i < 9; i++) {
            double a = Math.toRadians(56 + 248.0 * i / 8);
            double drop = 7 + 5 * random.nextDouble();
            double out = 1.6 + 2.6 * random.nextDouble();
            double curl = (random.nextDouble() - 0.5) * 2.6;
            double sin = Math.sin(a);
            double cos = Math.cos(a);
            s.tube(TRESS, 3, new double[] {0.10, 0.15, 0.13, 0.10, 0.01}, p(sin * 3.1, 1.2, cos * 3.1 - 0.5),
                    p(sin * 3.8 + cos * curl * 0.5, 1.2 - drop * 0.3, cos * 3.8 - 0.5), p(sin * 3.7 - cos * curl * 0.5, 1.2 - drop * 0.6, cos * 3.7 - 0.6),
                    p(sin * (3.9 + out * 0.6) + cos * curl, 1.2 - drop * 0.88, cos * (3.9 + out * 0.5) - 0.7), p(sin * (4.2 + out), 1.2 - drop, cos * (4.0 + out) - 0.6));
        }
        // 額の生え際から左右へ分ける前髪と、頬に掛かる細い房
        double[][][] locks = {
                {{0.05, 3.0, 2.75}, {0.75, 2.45, 3.25}, {1.72, 1.75, 3.05}, {2.62, 0.55, 2.20}, {2.95, -1.3, 1.75}, {2.75, -3.6, 1.95}, {3.35, -6.0, 2.5}, {4.3, -7.4, 3.3}},
                {{-0.05, 3.0, 2.75}, {-0.75, 2.50, 3.25}, {-1.76, 1.80, 3.02}, {-2.66, 0.50, 2.15}, {-3.00, -1.5, 1.70}, {-2.85, -3.8, 2.0}, {-3.5, -6.2, 2.5}, {-4.7, -7.6, 3.2}},
                {{0.6, 3.2, 2.50}, {1.45, 2.75, 2.85}, {2.45, 1.90, 2.40}, {3.15, 0.30, 1.55}, {3.30, -2.0, 1.1}, {3.05, -4.6, 1.2}, {3.9, -7.4, 1.6}, {5.4, -9.0, 2.1}},
                {{-0.6, 3.2, 2.50}, {-1.45, 2.75, 2.85}, {-2.45, 1.90, 2.40}, {-3.18, 0.20, 1.5}, {-3.35, -2.2, 1.0}, {-3.15, -5.0, 1.1}, {-4.0, -7.9, 1.5}, {-5.3, -9.6, 1.9}},
                {{0.05, 2.9, 2.9}, {0.45, 2.40, 3.32}, {1.10, 1.75, 3.34}, {1.85, 0.95, 2.98}, {2.36, -0.35, 2.38}, {2.30, -1.9, 2.20}, {2.02, -3.2, 2.45}, {2.25, -4.4, 2.75}},
                {{-0.05, 2.9, 2.9}, {-0.55, 2.35, 3.30}, {-1.28, 1.65, 3.28}, {-2.02, 0.75, 2.82}, {-2.44, -0.9, 2.2}, {-2.26, -2.4, 2.15}, {-1.92, -3.6, 2.50}, {-2.10, -4.9, 2.90}}};
        double[] thick = {0.52, 0.52, 0.62, 0.62, 0.13, 0.12};
        for (int i = 0; i < locks.length; i++) {
            double r = thick[i];
            s.tube(TRESS, i < 4 ? 5 : 3, new double[] {r * 0.5, r * 0.9, r, r, r, r * 0.92, r * 0.6, 0.02}, locks[i]);
        }
    }

    /**
     * 冠。宮廷の織り手の階級を示す六角の帽子。金の針を放射に挿し、縁から垂れた糸が額と髪へ食い込む。
     */
    private static void crown(Sculpture s) {
        s.at(0, 2.62, -0.45, 2, 0, 0, () -> {
            // 六角の筒。上へ行くほど開き、天は低い角錐になる
            double[][] profile = {{-0.15, 3.42}, {0.55, 3.46}, {0.62, 3.26}, {2.40, 3.52}, {3.05, 3.92}, {3.22, 3.86},
                    {3.65, 1.60}, {3.85, 0.15}};
            double[][][] wall = new double[profile.length][6][];
            for (int v = 0; v < profile.length; v++) {
                for (int u = 0; u < 6; u++) {
                    double a = Math.toRadians(60 * u + 30);
                    double dent = v == 3 ? 0.10 * Math.sin(u * 2.4) : 0;
                    wall[v][u] = p(Math.sin(a) * (profile[v][1] + dent), profile[v][0], Math.cos(a) * (profile[v][1] + dent));
                }
            }
            for (int v = 0; v + 1 < profile.length; v++) {
                boolean gilt = v == 0 || v == 4;
                for (int u = 0; u < 6; u++) {
                    int w = (u + 1) % 6;
                    // 面ごとに、中心側へ薄い板として置く
                    double[] a = wall[v][u];
                    double[] b = wall[v][w];
                    double[] c = wall[v + 1][w];
                    double[] d = wall[v + 1][u];
                    double[] in = p(-(a[0] + b[0]) * 0.03, v >= 5 ? -0.25 : 0, -(a[2] + b[2]) * 0.03);
                    s.hull(gilt ? THREAD : VIOLET, a, b, c, d, plus(a, in, 1), plus(b, in, 1), plus(c, in, 1), plus(d, in, 1));
                }
            }
            // 角の金の柱と、天の飾り
            for (int u = 0; u < 6; u++) {
                double[] low = plus(wall[2][u], p(0, 0, 0), 1);
                s.tube(THREAD, 4, new double[] {0.13, 0.13, 0.17, 0.02}, low, wall[3][u], wall[4][u],
                        p(wall[5][u][0] * 1.10, 3.95, wall[5][u][2] * 1.10));
            }
            s.cone(THREAD, 6, p(0, 3.6, 0), 0.42, p(0, 4.25, 0), 0.28);
            bead(s, RUBY, p(0, 4.62, 0), 0.38, 0.52);
            // 正面の紋章。糸が何重にも掛かって読めない
            s.at(0, 1.45, 2.96, -6, 0, 0, () -> {
                double[][] ring = new double[8][];
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4;
                    ring[i] = p(Math.sin(a) * 0.72, Math.cos(a) * 0.72, 0.06);
                }
                s.loop(THREAD, 4, 0.10, ring);
                Random random = new Random(8);
                for (int i = 0; i < 9; i++) {
                    double y = -0.95 + i * 0.24;
                    double lean = (random.nextDouble() - 0.5) * 0.9;
                    s.tube(THREAD, 3, new double[] {0.05, 0.05}, p(-1.35, y - lean, 0.13 + 0.02 * (i % 3)), p(1.35, y + lean, 0.13 + 0.02 * (i % 3)));
                }
            });
            // 放射に挿した金の針。長さも向きもそろわない
            double[][] pins = {{-78, 4.6}, {-55, 5.6}, {-33, 4.4}, {-14, 6.0}, {8, 4.9}, {27, 6.3}, {50, 4.7}, {74, 5.4}};
            for (double[] pin : pins) {
                double a = Math.toRadians(pin[0]);
                double[] root = p(Math.sin(a) * 2.2, 2.0 + Math.cos(a) * 1.2, -1.9);
                double[] tip = p(Math.sin(a) * (2.9 + pin[1]), 2.4 + Math.cos(a) * (1.6 + pin[1]), -2.7);
                s.tube(THREAD, 4, new double[] {0.13, 0.12, 0.02}, root, mix(root, tip, 0.5), tip);
                bead(s, pin[1] > 5.5 ? RUBY : THREAD, mix(root, tip, 0.62), 0.24, 0.24);
            }
            // 赤い花。左に2つ、右に1つ
            flower(s, 2.95, 1.25, 2.35, 46, 1.25, 1);
            flower(s, 3.55, 2.25, 0.85, 80, 0.95, 2);
            flower(s, -3.25, 0.9, 1.75, -58, 0.90, 3);
        });
        // 縁から垂れる糸。額と髪に食い込み、先に珠が下がる
        double[][] roots = {{-74, 7.8}, {-58, 5.4}, {-41, 2.6}, {43, 2.2}, {60, 6.0}, {77, 8.6}, {118, 9.5}, {-116, 9.0}};
        for (int i = 0; i < roots.length; i++) {
            double a = Math.toRadians(roots[i][0]);
            double r = 3.42;
            double drop = roots[i][1];
            double sway = 0.25 * Math.sin(i * 2.3);
            double[] low = p(Math.sin(a) * (r + 0.25) + sway, 2.9 - drop, Math.cos(a) * (r + 0.15) - 0.35);
            thread(s, 0.05, p(Math.sin(a) * r, 2.95, Math.cos(a) * r - 0.35),
                    p(Math.sin(a) * (r + 0.12), 2.9 - drop * 0.5, Math.cos(a) * (r + 0.12) - 0.35), low);
            if (drop > 4) {
                bead(s, i % 2 == 0 ? RUBY : PEARL, p(low[0], low[1] - 0.2, low[2]), 0.20, 0.30);
            }
        }
        for (int i = 0; i < 5; i++) {
            double x = -1.5 + i * 0.75;
            double y = 1.35 + 0.35 * Math.sin(i * 1.9);
            thread(s, 0.035, p(x * 1.1, 2.55, faceZ(x, 2.55) + 0.12), p(x, (2.55 + y) / 2, faceZ(x, (2.55 + y) / 2) + 0.05),
                    p(x * 0.96, y, faceZ(x, y) - 0.03));
        }
    }

    private static void flower(Sculpture s, double x, double y, double z, double turn, double size, int seed) {
        s.at(x, y, z, -12, turn, seed * 23, () -> s.scaled(size, size, size, () -> {
            for (int ring = 0; ring < 2; ring++) {
                int count = ring == 0 ? 6 : 4;
                double open = ring == 0 ? 1.0 : 0.62;
                for (int i = 0; i < count; i++) {
                    double lift = ring * 0.22;
                    s.at(0, 0, lift, 0, 0, i * 360.0 / count + ring * 30, () -> s.hull(PETAL, p(0, 0.05, 0), p(-0.42 * open, 0.62 * open, 0.16),
                            p(0.42 * open, 0.62 * open, 0.16), p(-0.22 * open, 1.08 * open, 0.42), p(0.22 * open, 1.08 * open, 0.42),
                            p(0, 0.65 * open, 0.02)));
                }
            }
            bead(s, THREAD, p(0, 0, 0.42), 0.17, 0.17);
        }));
    }

    // ------------------------------------------------------------------ 胴

    /** 胴の輪郭。{@code 高さ, 横の半径, 前の半径, 後ろの半径} を下から並べる。 */
    private static final double[][] BUILD = {{28.5, 5.5, 3.8, 4.4}, {31.0, 5.3, 3.6, 4.2}, {33.6, 4.4, 3.2, 3.3},
            {36.2, 3.55, 2.85, 2.6}, {38.4, 3.70, 3.0, 2.6}, {41.0, 4.45, 3.45, 2.85}, {43.4, 4.95, 3.65, 3.05},
            {45.4, 5.25, 3.10, 2.95}, {46.9, 4.75, 2.60, 2.60}, {48.0, 3.10, 2.15, 2.25}, {48.8, 1.95, 1.75, 1.85}};
    private static final double[] BUILD_AT = Arrays.stream(BUILD).mapToDouble(row -> row[0]).toArray();

    /** 胴の表面の1点。{@code a} は角度（度）で、0 が正面、90 が個体の左。 */
    private static double[] body(double a, double y, double lift) {
        double r = Math.toRadians(a);
        double cos = Math.cos(r);
        double sin = Math.sin(r);
        double x = sin * (along(BUILD_AT, y, i -> BUILD[i][1]) + lift);
        double z = cos * (along(BUILD_AT, y, i -> BUILD[i][cos > 0 ? 2 : 3]) + lift);
        if (cos > 0) {
            z += 0.75 * bump(Math.abs(x) - 2.1, 1.5, y - 43.2, 1.9);
        }
        return p(x, y, z);
    }

    private static void torso(Sculpture s) {
        int around = 22;
        double[] heights = {29.5, 31.5, 33.6, 35.2, 36.6, 38.4, 40.2, 41.8, 43.2, 44.6, 45.8, 46.8, 47.6, 48.3, 48.8};
        double[][][] skin = new double[heights.length][around][];
        for (int v = 0; v < heights.length; v++) {
            for (int u = 0; u < around; u++) {
                skin[v][u] = body(360.0 * u / around, heights[v], 0);
            }
        }
        s.shell(COURT, skin, 0.4, true, false);
        // 首元まで閉じた襟
        double[][] neck = {{48.3, 1.95}, {49.2, 1.62}, {50.6, 1.52}, {52.2, 1.62}, {53.0, 1.78}};
        double[][][] collar = new double[neck.length][12][];
        for (int v = 0; v < neck.length; v++) {
            for (int u = 0; u < 12; u++) {
                double a = 2 * Math.PI * u / 12;
                collar[v][u] = p(Math.sin(a) * neck[v][1], neck[v][0] - 0.25 * Math.cos(a) * v / 4,
                        Math.cos(a) * neck[v][1] * 0.98 + 0.12 * (neck[v][0] - 48));
            }
        }
        s.shell(COURT, collar, 0.2, true, true);
        s.tube(FLESH, 10, new double[] {1.36, 1.32}, p(0, 50.5, 0.3), p(0, 54.2, 0.6));
        for (double[] band : new double[][] {{48.75, 2.0}, {50.5, 1.62}, {52.75, 1.86}}) {
            double[][] ring = new double[14][];
            for (int u = 0; u < 14; u++) {
                double a = 2 * Math.PI * u / 14;
                ring[u] = p(Math.sin(a) * band[1], band[0] - 0.2 * Math.cos(a), Math.cos(a) * band[1] + 0.12 * (band[0] - 48));
            }
            s.loop(THREAD, 4, 0.12, ring);
        }
        s.hull(RUBY, p(0, 51.0, 2.05), p(0, 49.6, 1.95), p(-0.42, 50.35, 1.95), p(0.42, 50.35, 1.95), p(0, 50.35, 2.45));
        // 合わせ。赤い裏地が細く覗く
        lapel(s, true);
        lapel(s, false);
        sash(s);
        standCollar(s);
        chains(s);
    }

    private static void lapel(Sculpture s, boolean over) {
        int up = 9;
        double sign = over ? -1 : 1;
        for (int layer = 0; layer < 2; layer++) {
            double lift = (over ? 0.30 : 0.12) + (layer == 0 ? 0 : 0.12);
            double[][][] grid = new double[up + 1][3][];
            for (int v = 0; v <= up; v++) {
                double t = (double) v / up;
                double y = 37.2 + (48.0 - 37.2) * t;
                double middle = sign * (-34 + 78 * Math.pow(t, 1.15)) * -1 * (over ? 1 : 1);
                middle = sign * (44 * Math.pow(t, 0.9) - 22 * (1 - t));
                double half = (layer == 0 ? 11 : 8.4) * (0.8 + 0.5 * t);
                double shift = layer == 0 ? 0 : sign * 3.2;
                for (int u = 0; u <= 2; u++) {
                    grid[v][u] = body(middle + shift + (u - 1) * half, y, lift + (u == 1 ? 0.10 : 0));
                }
            }
            s.shell(layer == 0 ? CRIMSON : COURT, grid, 0.12, false, false);
        }
    }

    /** 腰の帯。赤い布に金の糸を巻き、左で結んで垂らす。 */
    private static void sash(Sculpture s) {
        int around = 24;
        double[] heights = {34.0, 34.5, 35.5, 36.6, 37.6, 38.0};
        double[] lift = {0.15, 0.55, 0.62, 0.62, 0.52, 0.10};
        double[][][] band = new double[heights.length][around][];
        for (int v = 0; v < heights.length; v++) {
            for (int u = 0; u < around; u++) {
                double a = 360.0 * u / around;
                band[v][u] = body(a, heights[v] + 0.35 * Math.cos(Math.toRadians(a)), lift[v] + 0.08 * Math.sin(u * 2.6 + v * 1.7));
            }
        }
        s.shell(CRIMSON, band, 0.3, true, false);
        for (double y : new double[] {34.6, 35.0, 36.0, 37.4}) {
            double[][] ring = new double[20][];
            for (int u = 0; u < 20; u++) {
                double a = 18.0 * u;
                ring[u] = body(a, y + 0.35 * Math.cos(Math.toRadians(a)) + 0.10 * Math.sin(u + y), 0.74);
            }
            s.loop(THREAD, 3, 0.09, ring);
        }
    }

    /** 背から立つ大きな襟。表は黒、内側は赤い裏地。前へ来るほど低く、胸元へ折れる。 */
    private static void standCollar(Sculpture s) {
        int across = 24;
        Cloth cloth = new Cloth(4, across, false);
        for (int v = 0; v <= 4; v++) {
            double t = v / 4.0;
            for (int u = 0; u <= across; u++) {
                double k = (double) u / across * 2 - 1;
                double a = 180 + 138 * k;
                double front = Math.pow(Math.abs(k), 3);
                double base = 47.0 - 4.6 * front;
                double tall = 6.4 * (1 - 0.55 * front) * (1 + 0.05 * Math.sin(k * 9));
                double[] root = body(a, Math.min(48.2, base + 0.6), 0.45);
                double out = 1.2 * t + 2.6 * t * t + 0.35 * Math.sin(k * 14) * t;
                double r = Math.toRadians(a);
                cloth.set(v, u, p(root[0] + Math.sin(r) * out * (1 + 0.4 * front), base + tall * (t - 0.18 * t * t * t),
                        root[2] + Math.cos(r) * out * (1 - 0.5 * front)), 0.25 + 0.25 * Math.sin(k * 14));
            }
        }
        cloth.measure(0.5, 0);
        cloth.shell(s, COURT, CRIMSON, 0.16, true);
        thread(s, 0.10, cloth.grid[4]);
    }

    /** 体に巡らせた細い鎖と珠。 */
    private static void chains(Sculpture s) {
        // 胸の留め具
        double[] clasp = body(0, 42.6, 0.75);
        s.hull(THREAD, plus(clasp, p(-0.9, 0, 0), 1), plus(clasp, p(0.9, 0, 0), 1), plus(clasp, p(0, 0.9, -0.1), 1),
                plus(clasp, p(0, -0.9, 0), 1), plus(clasp, p(0, 0, 0.45), 1), plus(clasp, p(0, 0, -0.3), 1));
        bead(s, RUBY, plus(clasp, p(0, 0, 0.40), 1), 0.36, 0.50);
        double[][] swags = {{4, 42.6, 84, 45.0, 2.6}, {4, 42.3, 88, 42.0, 2.4}, {3, 41.9, 80, 39.4, 1.6}, {2, 35.4, 66, 36.6, 3.6},
                {2, 35.2, 84, 35.6, 5.0}};
        for (int side = -1; side <= 1; side += 2) {
            for (double[] w : swags) {
                double[][] path = new double[7][];
                for (int i = 0; i < 7; i++) {
                    double t = i / 6.0;
                    path[i] = body(side * (w[0] + (w[2] - w[0]) * t), w[1] + (w[3] - w[1]) * t - w[4] * 4 * t * (1 - t), 0.52 + 0.25 * Math.sin(Math.PI * t));
                }
                thread(s, 0.075, path);
                bead(s, PEARL, path[3], 0.20, 0.20);
                bead(s, w[4] > 3 ? RUBY : PEARL, path[5], 0.17, 0.17);
            }
        }
        // 帯の前から下がる飾り
        double[] top = body(0, 35.6, 0.95);
        s.hull(THREAD, plus(top, p(-0.75, 0, 0), 1), plus(top, p(0.75, 0, 0), 1), plus(top, p(0, 1.0, 0), 1),
                plus(top, p(0, -1.0, 0), 1), plus(top, p(0, 0, 0.4), 1), plus(top, p(0, 0, -0.3), 1));
        bead(s, RUBY, plus(top, p(0, 0, 0.36), 1), 0.30, 0.42);
    }

    // ------------------------------------------------------------------ 袖

    /**
     * 2本の輪を繋ぐ袖。
     *
     * @param rings 付け根から袖口までの輪。どれも同じ点の数で、最初の点が上を向く
     * @param rows  輪と輪のあいだの段の数
     */
    private static Cloth sleeve(double[][][] rings, int[] rows, double[] size, double folds, double seed) {
        int around = rings[0].length;
        int up = Arrays.stream(rows).sum();
        double[][][] raw = new double[up + 1][around][];
        double[][] hollow = new double[up + 1][around];
        int v = 0;
        for (int k = 0; k < rows.length; k++) {
            for (int j = k == 0 ? 0 : 1; j <= rows[k]; j++, v++) {
                double t = (double) j / rows[k];
                double[] center = new double[3];
                for (int u = 0; u < around; u++) {
                    raw[v][u] = mix(rings[k][u], rings[k + 1][u], t);
                    center = plus(center, raw[v][u], 1.0 / around);
                }
                double swell = size[k] + (size[k + 1] - size[k]) * t;
                for (int u = 0; u < around; u++) {
                    double turn = 2 * Math.PI * u / around;
                    double wave = pleat(turn * folds + 0.9 * Math.sin(turn * 2 + seed) + v * 0.22);
                    // 腕が抜ける上の縁だけは、襞を寄せず滑らかにする
                    double top = Math.exp(-Math.pow(Math.min(turn, 2 * Math.PI - turn) / 0.85, 2));
                    wave += (0.62 - wave) * top * 0.9;
                    double[] out = Sculpture.normalize(Sculpture.subtract(raw[v][u], center));
                    raw[v][u] = plus(raw[v][u], out, (wave - 0.62) * swell);
                    hollow[v][u] = Math.pow(1 - wave, 1.25) * Math.min(1, swell * 1.2);
                }
            }
        }
        // 裾からの高さを正しく測るため、袖口を下の段に置く
        double[][][] turned = new double[up + 1][][];
        for (int i = 0; i <= up; i++) {
            turned[i] = raw[up - i];
        }
        boolean flip = PilgrimSculpture.outwardness(turned) < 0;
        Cloth cloth = new Cloth(up, around, true);
        for (int i = 0; i <= up; i++) {
            for (int u = 0; u < around; u++) {
                int w = flip ? around - 1 - u : u;
                cloth.set(i, u, turned[i][w], hollow[up - i][w]);
            }
        }
        cloth.measure(0.5, 0);
        return cloth;
    }

    /** 中心と、上向き・横向きの半径で決まる輪。最初の点が上を向く。 */
    private static double[][] hoop(double[] center, double[] forward, double tall, double wide, int count) {
        double[] f = Sculpture.normalize(forward);
        double[] up = Sculpture.normalize(Sculpture.subtract(p(0, 1, 0), Sculpture.scale(f, f[1])));
        double[] side = Sculpture.cross(f, up);
        double[][] ring = new double[count][];
        for (int i = 0; i < count; i++) {
            double a = 2 * Math.PI * i / count;
            ring[i] = plus(plus(center, up, Math.cos(a) * tall), side, Math.sin(a) * wide);
        }
        return ring;
    }

    private static void rightSleeve(Sculpture s) {
        double[] shoulder = joint("右腕");
        double[] elbow = joint("右前腕");
        double[] arm = Sculpture.subtract(elbow, shoulder);
        double[] mouth = p(0.42, 0, 0.90);
        Cloth cloth = sleeve(new double[][][] {
                hoop(plus(shoulder, p(0.9, 0.2, 0), 1), p(-0.9, -0.5, 0.25), 2.3, 2.5, 22),
                hoop(plus(shoulder, arm, 0.45), arm, 2.8, 2.7, 22),
                hoop(plus(elbow, p(-0.4, -2.4, -0.6), 1), p(0.1, -0.35, 0.8), 4.3, 3.1, 22),
                hoop(plus(elbow, p(-0.2, -6.2, 1.5), 1), mouth, 8.6, 3.5, 22)},
                new int[] {3, 4, 6}, new double[] {0.2, 0.7, 1.3, 1.8}, 5.5, 1);
        cloth.shell(s, COURT, CRIMSON, 0.18, true);
        s.tube(THREAD, 3, radii(cloth.grid[0].length + 1, 0.10), closed(cloth.grid[0]));
        s.tube(FLESH, 8, new double[] {1.05, 1.0, 0.98}, plus(shoulder, arm, 0.5), plus(shoulder, arm, 0.8), elbow);
    }

    private static double[] radii(int count, double r) {
        double[] radii = new double[count];
        Arrays.fill(radii, r);
        return radii;
    }

    private static double[][] closed(double[][] ring) {
        double[][] path = Arrays.copyOf(ring, ring.length + 1);
        path[ring.length] = ring[0];
        return path;
    }

    private static void leftShoulder(Sculpture s) {
        double[] shoulder = joint("左腕");
        double[] elbow = joint("左前腕");
        double[] arm = Sculpture.subtract(elbow, shoulder);
        Cloth cloth = sleeve(new double[][][] {
                hoop(plus(shoulder, p(-0.9, 0.2, 0), 1), p(0.9, -0.5, 0.1), 2.3, 2.5, 22),
                hoop(plus(shoulder, arm, 0.45), arm, 2.8, 2.7, 22),
                hoop(plus(elbow, arm, 0.10), arm, 2.7, 2.7, 22)},
                new int[] {3, 4}, new double[] {0.2, 0.7, 0.9}, 5.5, 2);
        cloth.shell(s, COURT, CRIMSON, 0.18, false);
    }

    private static void leftSleeve(Sculpture s) {
        double[] elbow = joint("左前腕");
        double[] hand = vec(WeaverPose.LEFT_HAND);
        double[] arm = Sculpture.subtract(hand, elbow);
        Cloth cloth = sleeve(new double[][][] {
                hoop(plus(elbow, p(0.2, 1.2, -0.3), 1), arm, 2.9, 2.9, 22),
                hoop(plus(elbow, arm, 0.30), p(arm[0], arm[1] * 0.75, arm[2]), 3.6, 3.0, 22),
                hoop(plus(plus(elbow, arm, 0.52), p(1.2, -5.0, -0.8), 1), p(arm[0] * 0.8, arm[1] * 0.30, arm[2]), 8.4, 4.0, 22)},
                new int[] {3, 6}, new double[] {0.8, 1.1, 1.9}, 5.5, 3);
        cloth.shell(s, COURT, CRIMSON, 0.18, true);
        s.tube(THREAD, 3, radii(cloth.grid[0].length + 1, 0.10), closed(cloth.grid[0]));
    }

    /** 肘から手首までの素肌と、手首に巻いた鎖。 */
    private static void bareArm(Sculpture s) {
        s.tube(FLESH, 9, new double[] {0.30, 0.94, 1.02, 0.88, 0.60, 0.56}, p(0, 0.9, -0.1), p(0, 0.3, 0), p(0, -2.0, 0.05), p(0, -4.4, 0.05),
                p(0, -7.2, 0), p(0, -8.0, 0));
        for (double[] turn : new double[][] {{-7.35, 0.84, 0.10}, {-6.7, 0.90, -0.18}, {-5.9, 0.98, 0.22}}) {
            double[][] ring = new double[8][];
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4;
                ring[i] = p(Math.sin(a) * turn[1], turn[0] + turn[2] * Math.sin(a), Math.cos(a) * turn[1]);
            }
            s.loop(THREAD, 3, 0.07, ring);
        }
        bead(s, RUBY, p(0.2, -7.5, 0.92), 0.18, 0.24);
    }

    /** 頬に添えた右手と、裾の前に垂らした左手の、指ごとの曲がり（度）。 */
    private static final double[][] CHEEK = {{4, 12, 22}, {12, 34, 52}, {30, 72, 104}, {42, 92, 128}};
    private static final double[][] LAP = {{2, 14, 22}, {6, 22, 34}, {12, 30, 44}, {10, 26, 36}};

    // ------------------------------------------------------------------ 旗布

    /** 旗布の輪郭。{@code 高さ, 横の半径, 前の半径, 後ろの半径} を腰から裾へ並べる。 */
    private static final double[][] FALL = {{34.6, 3.9, 3.1, 3.0}, {32.4, 5.0, 3.6, 3.9}, {29.5, 5.8, 4.2, 4.8},
            {25.0, 6.1, 4.7, 5.3}, {19.0, 6.4, 5.2, 6.0}, {13.0, 7.4, 6.2, 7.4}, {8.0, 9.2, 7.8, 9.8}, {3.5, 11.6, 9.8, 13.0},
            {0.0, 13.6, 11.4, 16.0}};
    private static final double[] FALL_AT = {0, 0.064, 0.148, 0.278, 0.45, 0.625, 0.77, 0.90, 1.0};

    private static double[] fall(double a, double d, double lift, double seed) {
        double r = Math.toRadians(a);
        double sin = Math.sin(r);
        double cos = Math.cos(r);
        double y = along(FALL_AT, d, i -> FALL[i][0]);
        double wide = along(FALL_AT, d, i -> FALL[i][1]);
        double deep = along(FALL_AT, d, i -> FALL[i][cos > 0 ? 2 : 3]);
        double out = (crease(a, d, seed) - 0.62) * depth(d) + lift;
        return p(sin * (wide + out), y, cos * (deep + out));
    }

    private static double depth(double d) {
        return 0.18 + 0.85 * d + 3.3 * Math.pow(d, 3.2);
    }

    private static double crease(double a, double d, double seed) {
        double r = Math.toRadians(a);
        return pleat(r * 6.2 + 0.8 * Math.sin(d * 5.0 + r * 1.5 + seed) + 0.4 * Math.sin(r * 3.3 + seed) + 0.5 * seed);
    }

    /**
     * 旗1枚。腰から裾まで、角度 {@code from} から {@code to} の間を覆う。端の角度は高さで変わる。
     *
     * @param land 国の番号（0 赤・1 白・2 黒）
     */
    private static Cloth banner(int land, int up, int across, java.util.function.DoubleUnaryOperator from,
                                java.util.function.DoubleUnaryOperator to, double lift, double center, double reach) {
        Cloth cloth = new Cloth(up, across, false);
        for (int v = 0; v <= up; v++) {
            double t = 1 - (double) v / up;
            double d = reach * (0.72 * t + 0.28 * t * t);
            double a0 = from.applyAsDouble(d);
            double a1 = to.applyAsDouble(d);
            for (int u = 0; u <= across; u++) {
                double a = a0 + (a1 - a0) * u / across;
                double rim = Math.min(u, across - u) == 0 ? 0.35 * d : 0;
                cloth.set(v, u, fall(a, d, lift + 0.8 * lift * d + rim, land * 2.1),
                        Math.pow(1 - crease(a, d, land * 2.1), 1.25) * Math.min(1, 0.35 + depth(d) / 1.6));
            }
        }
        cloth.measure(center, 0);
        for (double[][] row : cloth.at) {
            for (double[] q : row) {
                q[0] = land;
            }
        }
        return cloth;
    }

    private static void blackBanner(Sculpture s) {
        Cloth cloth = banner(2, 13, 18, d -> -80 + 40 * d * d, d -> 58 - 52 * Math.pow(d, 1.15), 0.85, 0.52, 1);
        cloth.shell(s, STANDARD, CRIMSON, 0.16, true);
        // 腰の後ろを覆う、短く裂けた布。赤と白の境を隠す
        Cloth rear = banner(2, 5, 16, d -> 84 + 30 * d, d -> 282 - 44 * d, 1.0, 0.5, 0.50);
        for (double[][] row : rear.at) {
            for (double[] q : row) {
                q[1] += 47;
            }
        }
        rear.shell(s, STANDARD, CRIMSON, 0.16, true);
        // 前へ垂れる珠の鎖
        double[][] drops = {{-22, 0.10, 0.66}, {8, 0.10, 0.80}, {34, 0.12, 0.60}};
        for (double[] w : drops) {
            double[][] path = new double[7][];
            for (int i = 0; i < 7; i++) {
                double t = i / 6.0;
                path[i] = fall(w[0] + 5 * Math.sin(t * 3 + w[0]), w[1] + (w[2] - w[1]) * t, 2.0 + 1.2 * t, 4.2);
            }
            thread(s, 0.07, path);
            for (int i = 2; i < 7; i++) {
                bead(s, i % 3 == 0 ? RUBY : PEARL, path[i], i % 3 == 0 ? 0.32 : 0.23, i % 3 == 0 ? 0.45 : 0.23);
            }
        }
        strips(s, new double[][] {{-12, 0.55, 2, 1.7}, {14, 0.62, 0, 1.9}, {30, 0.5, 1, 1.4}}, 3);
    }

    private static void redBanner(Sculpture s) {
        Cloth cloth = banner(0, 11, 20, d -> 14 - 18 * d, d -> 186 + 24 * d * d, 0.45, 0.42, 1);
        cloth.shell(s, STANDARD, STANDARD, 0.16, true);
        strips(s, new double[][] {{60, 0.75, 0, 1.6}, {118, 0.80, 2, 2.0}, {150, 0.78, 0, 1.5}}, 5);
    }

    private static void whiteBanner(Sculpture s) {
        Cloth cloth = banner(1, 11, 19, d -> -190, d -> -40 + 26 * d, 0.02, 0.56, 1);
        cloth.shell(s, STANDARD, STANDARD, 0.16, true);
        strips(s, new double[][] {{-70, 0.76, 1, 1.6}, {-112, 0.80, 2, 2.0}, {-150, 0.78, 0, 1.6}}, 7);
    }

    /** 旗の内側から裾へ流れる、細く裂けた布。{@code 角度, 付け根の高さの割合, 国, 幅}。 */
    private static void strips(Sculpture s, double[][] rows, int seed) {
        Random random = new Random(seed);
        for (double[] w : rows) {
            int up = 7;
            double turn = (random.nextDouble() - 0.5) * 26;
            double curl = 1.5 + 1.8 * random.nextDouble();
            Cloth cloth = new Cloth(up, 2, false);
            for (int v = 0; v <= up; v++) {
                double t = 1 - (double) v / up;
                double d = w[1] + (1.10 - w[1]) * t;
                double a = Math.toRadians(w[0] + turn * t * t);
                double[] c = fall(Math.toDegrees(a), Math.min(1, d), -1.4 - 0.8 * t, 1.3);
                c[1] -= Math.max(0, d - 1) * 34;
                double half = w[3] * (0.75 + 0.45 * Math.sin(Math.PI * t)) * (1 - 0.55 * t * t);
                double twist = a + 0.9 * Math.sin(curl * t * 2.2);
                for (int u = 0; u <= 2; u++) {
                    double k = u - 1;
                    cloth.set(v, u, p(c[0] + Math.cos(twist) * half * k, c[1] - 0.5 * Math.abs(k) * t, c[2] - Math.sin(twist) * half * k
                            + (u == 1 ? 0.35 : 0)), 0.35 + 0.25 * Math.sin(v * 1.4));
                }
            }
            cloth.measure(0.5, 0);
            for (double[][] row : cloth.at) {
                for (double[] q : row) {
                    q[0] = w[2];
                    q[1] += 23 + seed * 3;
                }
            }
            cloth.shell(s, STANDARD, STANDARD, 0.12, true);
        }
    }

    // ------------------------------------------------------------------ 織り枠

    /** 輪の外の半径。角度は真下が 0、個体の左が正。欠けた口は右上にある。 */
    private static final double RING = 21.6;
    private static final double RING_FROM = -139;
    private static final double RING_TO = 128;

    /** 欠けた端へ近づくほど細くなる、輪の内側の半径。 */
    private static double inner(double turn) {
        double t = turn < 0 ? turn / RING_FROM : turn / RING_TO;
        return RING - 0.25 - 6.2 * Math.pow(Math.max(0, 1 - Math.pow(t, 2.2)), 0.75);
    }

    private static double[] ring(double turn, double r, double z) {
        double a = Math.toRadians(turn);
        return p(Math.sin(a) * r, -Math.cos(a) * r, z);
    }

    private static void frame(Sculpture s) {
        int along = 34;
        double[][][] face = new double[4][along + 1][];
        double[][] outer = new double[along + 1][];
        double[][] inner = new double[along + 1][];
        double[] thick = new double[along + 1];
        double[] thin = new double[along + 1];
        for (int u = 0; u <= along; u++) {
            double turn = RING_FROM + (RING_TO - RING_FROM) * u / along;
            double in = inner(turn);
            double out = RING + 0.25 * Math.sin(turn * 0.11) + 0.15 * Math.sin(turn * 0.37);
            for (int v = 0; v < 4; v++) {
                double t = v / 3.0;
                face[3 - v][u] = ring(turn, in + (out - in) * t, 0.55 * Math.sin(Math.PI * t));
            }
            outer[u] = ring(turn, out, 0);
            inner[u] = ring(turn, in, 0);
            double taper = Math.min(1, Math.min(u, along - u) / 5.0);
            thick[u] = 0.10 + 0.34 * taper;
            thin[u] = 0.06 + 0.22 * taper;
        }
        s.shell(LOOM, face, 0.55, false, true);
        s.tube(LOOM, 4, thick, outer);
        s.tube(LOOM, 4, thin, inner);
        // 剥がれて反り返った薄板
        double[][] flakes = {{-128, 1, 9.5, 2.0}, {-92, 1, 12.0, 2.6}, {-52, -1, 8.0, 1.5}, {48, 1, 9.0, 1.8}, {86, -1, 12.5, 2.5}, {116, -1, 8.0, 1.6}};
        for (double[] w : flakes) {
            flake(s, w[0], w[1], w[2], w[3]);
        }
        // 輪の内へ巻き込む、いちばん大きな薄板
        flake(s, -108, 2, 17.0, 3.4);
        // 杼（ひ）を掛ける釘と、背へ張った縦糸
        double[] hub = p(0, -10.6, 2.0);
        for (int i = 0; i < 17; i++) {
            double turn = -112 + 13.6 * i;
            double r = inner(turn);
            double[] peg = ring(turn, r - 0.55, 0.25);
            s.tube(THREAD, 4, new double[] {0.22, 0.12}, ring(turn, r + 0.3, 0.25), ring(turn, r - 0.9, 0.35));
            double[] at = p(hub[0] + 3.9 * Math.sin(Math.toRadians(turn)), hub[1] - 2.6 * Math.cos(Math.toRadians(turn)), hub[2] - 1.0);
            if (i == 5 || i == 12) {
                // 切れた糸。先が丸まって垂れる
                double[] mid = mix(peg, at, 0.35);
                thread(s, 0.07, peg, plus(mid, p(0.6, -1.2, -0.6), 1), plus(mid, p(-0.4, -4.0, -0.9), 1), plus(mid, p(0.5, -5.4, -0.4), 1));
                continue;
            }
            thread(s, 0.075, peg, at);
        }
        machine(s, hub);
    }

    /**
     * 輪から剥がれた薄板。
     *
     * @param way 1 と -1 は外へ、2 は輪の内側へ巻く
     */
    private static void flake(Sculpture s, double from, double way, double length, double wide) {
        int up = 9;
        boolean inward = way > 1.5;
        double sign = inward ? 1 : way;
        double[][][] grid = new double[up + 1][2][];
        for (int v = 0; v <= up; v++) {
            double t = (double) v / up;
            double turn = from + sign * Math.toDegrees(length * t / RING);
            double r = inward ? inner(turn) + 0.6 - 7.6 * Math.pow(t, 1.4) : RING - 0.8 + 3.4 * Math.pow(t, 1.7);
            double half = wide * 0.5 * Math.pow(Math.sin(Math.PI * Math.min(1, 0.22 + 0.78 * t)), 0.8) + 0.02;
            double z = (inward ? 1.6 : -0.9) * Math.sin(Math.PI * t * 0.8);
            double tilt = (inward ? 1.1 : 0.7) * t;
            grid[v][0] = ring(turn, r - half * Math.cos(tilt), z - half * Math.sin(tilt));
            grid[v][1] = ring(turn, r + half * Math.cos(tilt), z + half * Math.sin(tilt));
        }
        s.shell(LOOM, grid, 0.22, false, true);
    }

    /** 背の仕掛け。歯車と、綜絖（縦糸を上げ下げする枠）。腕はここから生える。 */
    private static void machine(Sculpture s, double[] hub) {
        gear(s, hub[0], hub[1], hub[2] - 0.2, 3.9, 14, 0.7);
        gear(s, hub[0] - 3.7, hub[1] + 3.6, hub[2] + 0.4, 2.0, 9, 0.6);
        gear(s, hub[0] + 3.4, hub[1] - 3.9, hub[2] + 0.4, 2.3, 10, 0.6);
        s.cone(THREAD, 8, plus(hub, p(0, 0, -1.6), 1), 0.9, plus(hub, p(0, 0, 1.2), 1), 1.3);
        bead(s, RUBY, plus(hub, p(0, 0, -1.6), 1), 0.65, 0.65);
        for (double y : new double[] {5.6, -6.4}) {
            s.box(IRON, -5.6, hub[1] + y - 0.35, hub[2] - 1.0, 5.6, hub[1] + y + 0.35, hub[2] - 0.3);
        }
        for (int side = -1; side <= 1; side += 2) {
            s.box(IRON, side * 5.2 - 0.3, hub[1] - 6.4, hub[2] - 0.95, side * 5.2 + 0.3, hub[1] + 5.6, hub[2] - 0.35);
        }
        for (int i = 0; i < 9; i++) {
            double x = -4.4 + i * 1.1;
            double y = hub[1] - 0.4 + 1.3 * Math.sin(i * 1.7);
            thread(s, 0.055, p(x, hub[1] + 5.6, hub[2] - 1.1), p(x, hub[1] - 6.4, hub[2] - 1.1));
            bead(s, IRON, p(x, y, hub[2] - 1.1), 0.22, 0.42);
        }
        // 腕の付け根の受け
        for (WeaverPose.Limb limb : WeaverPose.LIMBS) {
            double[] at = Sculpture.subtract(vec(limb.root()), vec(WeaverPose.FRAME));
            double[] out = Sculpture.normalize(Sculpture.subtract(vec(limb.elbow()), vec(limb.root())));
            s.cone(IRON, 7, plus(at, out, -1.4), 1.9, plus(at, out, 1.1), 1.55);
            s.cone(THREAD, 7, plus(at, out, 1.0), 1.65, plus(at, out, 1.5), 1.5);
        }
    }

    private static void gear(Sculpture s, double x, double y, double z, double r, int teeth, double thick) {
        s.at(x, y, z, () -> {
            s.cone(IRON, teeth, p(0, 0, -thick / 2), r * 0.86, p(0, 0, thick / 2), r * 0.86);
            for (int i = 0; i < teeth; i++) {
                s.at(0, 0, 0, 0, 0, 360.0 * i / teeth, () -> s.box(IRON, -r * 0.11, r * 0.76, -thick / 2, r * 0.11, r, thick / 2));
            }
            for (int i = 0; i < 5; i++) {
                s.at(0, 0, 0, 0, 0, 72.0 * i, () -> s.box(THREAD, -0.12, 0.2, -thick / 2 - 0.14, 0.12, r * 0.72, thick / 2 + 0.1));
            }
        });
    }

    // ------------------------------------------------------------------ 背の腕

    private static void limb(Sculpture s, String part) {
        boolean end = part.endsWith("先");
        String name = end ? part.substring(0, part.length() - 1) : part;
        for (int i = 0; i < WeaverPose.LIMBS.length; i++) {
            if (WeaverPose.LIMBS[i].name().equals(name)) {
                if (end) {
                    lower(s, i, WeaverPose.LIMBS[i].lower());
                } else {
                    upper(s, i, WeaverPose.LIMBS[i].upper());
                }
                return;
            }
        }
        throw new IllegalArgumentException("彫刻の無い部位である: " + part);
    }

    /** 付け根から肘まで。節ごとに殻が重なり、肘は角のように尖る。 */
    private static void upper(Sculpture s, int index, double length) {
        double[] cuts = {0, 0.10, 0.30, 0.55, 0.80, 0.93, 1.0};
        double[] bow = {0, 0.35, 1.0, 1.25, 0.7, 0.2, 0};
        double[] thick = {1.15, 1.25, 1.62, 1.42, 1.15, 1.35, 1.15};
        double heavy = 1.08 + 0.10 * Math.sin(index * 2.3 + 1);
        path(s, CHITIN, 8, length, cuts, bow, thick, heavy, 0.82);
        // 重なる殻の縁
        for (double t : new double[] {0.22 + 0.02 * index, 0.62 - 0.02 * index}) {
            double x = along(cuts, t, i -> bow[i]);
            double r = along(cuts, t, i -> thick[i]) * heavy;
            s.scaled(1, 1, 0.84, () -> s.cone(CHITIN, 8, p(x, -length * t + 0.9, 0), r * 1.02, p(x + 0.05, -length * t - 0.5, 0), r * 1.32));
        }
        // 肘の角
        s.hull(CHITIN, p(-0.9, -length + 1.6, 0), p(0.7, -length + 2.4, 0.9), p(0.7, -length + 2.4, -0.9), p(1.3, -length - 0.2, 0.8),
                p(1.3, -length - 0.2, -0.8), p(-0.6, -length - 1.2, 0), p(3.1, -length - 1.6 - 0.3 * index % 2, 0));
        s.cone(CHITIN, 5, p(1.4, -length * 0.90, 0), 0.55, p(3.0, -length * 0.88 + 1.5, 0), 0.02);
        // 外側の棘
        for (int i = 0; i < 4; i++) {
            double t = 0.30 + 0.13 * i + 0.02 * Math.sin(index * 3 + i);
            double x = along(cuts, t, k -> bow[k]) + along(cuts, t, k -> thick[k]) * heavy * 0.85;
            double tall = 0.9 + 0.5 * Math.sin(index + i * 2.1);
            s.cone(CHITIN, 4, p(x - 0.2, -length * t, 0), 0.40, p(x + tall, -length * t - 0.8, 0), 0.01);
        }
        wrap(s, index, length, cuts, bow, thick, heavy);
    }

    /** 修繕の跡。布か金糸が、腕ごとに違うところへ巻いてある。 */
    private static void wrap(Sculpture s, int index, double length, double[] cuts, double[] bow, double[] thick, double heavy) {
        double from = new double[] {0.36, 0.40, 0.38, 0.68, 0.30, 0.42}[index];
        boolean cord = index % 2 == 0;
        int turns = cord ? 5 : 3;
        for (int i = 0; i < turns; i++) {
            double t = from + i * (cord ? 0.028 : 0.055);
            double x = along(cuts, t, k -> bow[k]);
            double r = along(cuts, t, k -> thick[k]) * heavy + (cord ? 0.10 : 0.16);
            double lean = 0.35 * Math.sin(i * 2.7 + index);
            if (cord) {
                double[][] ring = new double[8][];
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI * k / 4;
                    ring[k] = p(x + Math.sin(a) * r, -length * t + lean * Math.sin(a), Math.cos(a) * r * 0.84);
                }
                s.loop(THREAD, 3, 0.15, ring);
            } else {
                int land = index == 1 ? 1 : 0;
                double[][][] band = new double[2][9][];
                double[][][] at = new double[2][9][];
                for (int v = 0; v < 2; v++) {
                    for (int k = 0; k <= 8; k++) {
                        double a = Math.PI * k / 4;
                        band[v][k] = p(x + Math.sin(a) * r, -length * t + lean * Math.sin(a) + (v - 0.5) * 1.5, Math.cos(a) * r * 0.84);
                        at[v][k] = new double[] {land, 40 + i * 5 + k * r * 0.78, 24 + v * 1.5, 0.15};
                    }
                }
                s.shell(STANDARD, band, new Sculpture.Weave(STANDARD, at), 0.12, false, false);
            }
        }
        if (!cord) {
            // 巻いた布の余りが垂れる
            double t = from + 0.055;
            double x = along(cuts, t, k -> bow[k]);
            double[][][] tail = new double[5][2][];
            double[][][] at = new double[5][2][];
            for (int v = 0; v < 5; v++) {
                double f = 1 - v / 4.0;
                for (int u = 0; u < 2; u++) {
                    tail[v][u] = p(x - 1.2 - 0.6 * Math.sin(f * 3), -length * t - 5.5 * f * 0.4 - 0.2, (u - 0.5) * (1.4 - 0.7 * f) + 1.2 * f);
                    tail[v][u][0] -= 3.6 * f;
                    at[v][u] = new double[] {index == 1 ? 1 : 0, 60 + u * 1.4, 6 + v * 1.4, 0.2};
                }
            }
            s.shell(STANDARD, tail, new Sculpture.Weave(STANDARD, at), 0.10, false, true);
        }
    }

    /** 殻の1節。断面は前後に薄い。 */
    private static void path(Sculpture s, Finish finish, int sides, double length, double[] cuts, double[] bow, double[] thick,
                             double heavy, double flat) {
        double[][] path = new double[cuts.length][];
        double[] radii = new double[cuts.length];
        for (int i = 0; i < cuts.length; i++) {
            path[i] = p(bow[i], -length * cuts[i], 0);
            radii[i] = thick[i] * heavy;
        }
        s.scaled(1, 1, flat, () -> s.tube(finish, sides, radii, path));
    }

    /** 殻の部分の長さの割合。残りが道具になる。 */
    private static final double SHELL = 0.60;

    /** 肘から先。鎌のように反った殻が、そのまま道具の柄になる。 */
    private static void lower(Sculpture s, int index, double length) {
        double shell = length * SHELL;
        double[] cuts = {0, 0.08, 0.28, 0.55, 0.82, 1.0};
        double[] bow = {0, 0.5, 1.55, 1.75, 0.95, 0.10};
        double[] thick = {1.15, 1.30, 1.32, 1.05, 0.78, 0.66};
        double heavy = 1.05 + 0.08 * Math.sin(index * 1.7);
        path(s, CHITIN, 8, shell, cuts, bow, thick, heavy, 0.70);
        s.cone(CHITIN, 5, p(1.2, -1.4, 0), 0.60, p(3.1, 0.7, 0), 0.02);
        // 内側の刃の歯。先へ行くほど細かい
        for (int i = 0; i < 6; i++) {
            double t = 0.34 + 0.105 * i;
            double x = along(cuts, t, k -> bow[k]) - along(cuts, t, k -> thick[k]) * heavy * 0.80;
            double tall = 1.05 - 0.11 * i;
            s.cone(CHITIN, 4, p(x + 0.25, -shell * t + 0.2, 0), 0.36 - 0.03 * i, p(x - tall, -shell * t - 0.75, 0), 0.01);
        }
        double x = along(cuts, 0.18, k -> bow[k]);
        double r = along(cuts, 0.18, k -> thick[k]) * heavy;
        s.scaled(1, 1, 0.72, () -> s.cone(CHITIN, 8, p(x, -shell * 0.18 + 0.8, 0), r * 1.02, p(x + 0.1, -shell * 0.18 - 0.5, 0), r * 1.30));
        // 道具を継いだ口金
        s.cone(THREAD, 8, p(0.12, -shell + 0.9, 0), 0.80, p(0.02, -shell - 0.7, 0), 0.62);
        for (int i = 0; i < 3; i++) {
            double y = -shell + 1.5 + i * 0.45;
            double[][] ring = new double[6][];
            for (int k = 0; k < 6; k++) {
                double a = Math.PI * k / 3;
                ring[k] = p(0.22 + 0.1 * i + Math.sin(a) * 0.86, y + 0.1 * Math.sin(a), Math.cos(a) * 0.72);
            }
            s.loop(THREAD, 3, 0.12, ring);
        }
        double tool = length - shell;
        s.at(0, -shell - 0.5, 0, () -> tool(s, index, tool - 0.5));
    }

    /** 腕ごとの道具。根元が原点で、-Y へ {@code length} だけ伸びる。 */
    private static void tool(Sculpture s, int index, double length) {
        switch (index) {
            case 0 -> {
                // 長針。糸を張る。針穴から金の糸が流れる
                eyelet(s, 0.62, 1.5);
                s.tube(NEEDLE, 6, new double[] {0.40, 0.44, 0.34, 0.02}, p(0, -2.6, 0), p(0, -4.2, 0), p(0, -length * 0.72, 0), p(0, -length, 0));
                trail(s, THREAD, 0.09, 1.0, 7.5);
            }
            case 1 -> {
                // 留め針。丸い頭と、太い軸
                bead(s, THREAD, p(0, -0.9, 0), 1.25, 1.05);
                s.cone(NEEDLE, 6, p(0, -1.4, 0), 0.62, p(0, -length * 0.62, 0), 0.52);
                s.cone(NEEDLE, 6, p(0, -length * 0.62, 0), 0.52, p(0, -length, 0), 0.01);
                s.cone(THREAD, 6, p(0, -2.6, 0), 0.74, p(0, -3.1, 0), 0.74);
            }
            case 2 -> {
                // 縫い針。弓なりに反り、赤い糸を引く
                eyelet(s, 0.55, 1.3);
                double[][] path = new double[7][];
                double[] radii = {0.36, 0.38, 0.36, 0.32, 0.25, 0.16, 0.02};
                for (int i = 0; i < 7; i++) {
                    double t = i / 6.0;
                    path[i] = p(1.9 * Math.sin(Math.PI * t * 0.95) * 0.9 - 2.2 * t * t, -2.3 - (length - 2.3) * t, 0);
                }
                s.tube(NEEDLE, 6, radii, path);
                trail(s, PETAL, 0.10, -1.0, 8.5);
            }
            case 3 -> {
                // 裁ち鋏。2枚の刃が要で交わる
                bead(s, THREAD, p(0, -2.2, 0), 0.95, 0.95);
                for (int side = -1; side <= 1; side += 2) {
                    int way = side;
                    s.at(0, -2.2, side * 0.17, 0, 0, side * 9, () -> {
                        s.hull(NEEDLE, p(-0.75, 1.0, -0.12), p(0.75, 1.0, -0.12), p(-0.75, 1.0, 0.12), p(0.75, 1.0, 0.12),
                                p(way * 1.25, -2.2, -0.16), p(way * 1.25, -2.2, 0.16), p(way * -0.35, -2.2, -0.05), p(way * -0.35, -2.2, 0.05),
                                p(way * 0.95, -(length - 2.2) * 0.66, -0.12), p(way * 0.95, -(length - 2.2) * 0.66, 0.12),
                                p(way * -0.10, -(length - 2.2), 0));
                    });
                    double[][] ring = new double[7][];
                    for (int k = 0; k < 7; k++) {
                        double a = 2 * Math.PI * k / 7;
                        ring[k] = p(side * 1.15 + Math.sin(a) * 0.72, -0.35 + Math.cos(a) * 1.05, side * 0.15);
                    }
                    s.loop(NEEDLE, 4, 0.20, ring);
                }
            }
            case 4 -> {
                // 糸巻き。金の糸を巻いた胴と、先の針
                s.cone(IRON, 8, p(0, -0.4, 0), 1.55, p(0, -0.9, 0), 1.55);
                double[][] bulge = {{-0.9, 1.05}, {-2.2, 1.42}, {-4.0, 1.48}, {-5.6, 1.12}};
                double[][] path = new double[4][];
                double[] radii = new double[4];
                for (int i = 0; i < 4; i++) {
                    path[i] = p(0, bulge[i][0], 0);
                    radii[i] = bulge[i][1];
                }
                s.tube(THREAD, 10, radii, path);
                s.cone(IRON, 8, p(0, -5.6, 0), 1.45, p(0, -6.1, 0), 1.45);
                s.tube(NEEDLE, 6, new double[] {0.34, 0.28, 0.02}, p(0, -6.1, 0), p(0, -length * 0.8, 0), p(0, -length, 0));
                trail(s, THREAD, 0.09, 1.4, 6.0);
            }
            default -> {
                // 探針。先の小さな輪に赤い石が下がり、綻びを探す
                s.tube(NEEDLE, 5, new double[] {0.36, 0.26, 0.20}, p(0, 0, 0), p(0, -length * 0.5, 0), p(0, -length * 0.76, 0));
                double y = -length * 0.76 - 1.25;
                double[][] ring = new double[9][];
                for (int k = 0; k < 9; k++) {
                    double a = 2 * Math.PI * k / 9;
                    ring[k] = p(Math.sin(a) * 1.25, y + Math.cos(a) * 1.25, 0);
                }
                s.loop(THREAD, 4, 0.18, ring);
                bead(s, RUBY, p(0, y, 0), 0.55, 0.72);
                s.cone(NEEDLE, 4, p(0, y - 1.2, 0), 0.22, p(0, -length, 0), 0.01);
            }
        }
    }

    /** 針穴。 */
    private static void eyelet(Sculpture s, double wide, double tall) {
        double[][] ring = new double[8][];
        for (int k = 0; k < 8; k++) {
            double a = 2 * Math.PI * k / 8;
            ring[k] = p(Math.sin(a) * wide, -0.2 - tall + Math.cos(a) * tall, 0);
        }
        s.loop(NEEDLE, 4, 0.22, ring);
    }

    /** 道具の根元から流れる糸の端。 */
    private static void trail(Sculpture s, Finish finish, double r, double side, double length) {
        s.tube(finish, 3, new double[] {r, r, r, r * 0.6}, p(0, -1.6, 0), p(side * 1.2, -length * 0.35, 0.9),
                p(side * 1.9, -length * 0.72, 0.4), p(side * 1.4, -length, 1.3));
    }
}
