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
import static jp.mcserver.core.raid.Sculpture.Finish.LACQUER;
import static jp.mcserver.core.raid.Sculpture.Finish.GAUZE;
import static jp.mcserver.core.raid.Sculpture.Finish.MASK;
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
 * <p>体に沿う黒いドレスに、赤い裏地の打掛を羽織った宮廷の織り手。腰の後ろに蜘蛛の胴を負い、
 * そこから8本の細い脚が床へ伸びる。背には、織りかけの金の衣が上へたなびく。
 *
 * <p>衣は<b>床を原点とした個体の座標</b>（1ブロック16単位）で書き、部位ごとの立ち姿の位置を
 * 打ち消して収める。蜘蛛の脚は、付け根を原点に -Y へ伸び、<b>+X が曲がりの外側</b>を向く。
 */
final class WeaverSculpture {

    private WeaverSculpture() {
    }

    private static final Map<String, Skeleton.Mat4> STANCE = WeaverDefinition.stance();

    static Sculpture of(String part) {
        return of(part, 0);
    }

    /** @param cell 粗く作るときのマスの大きさ（単位）。0 なら書いたとおり */
    static Sculpture of(String part, double cell) {
        return KnightSculpture.build(s -> {
            if (cell > 0) {
                s.coarse(cell);
            }
            if (!part.equals("頭") && !part.endsWith("前腕")) {
                s.lean();
            }
            switch (part) {
                case "頭" -> head(s);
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
            case "蜘蛛の胴" -> abdomen(s);
            case "ドレス" -> gown(s);
            case "裾右" -> train(s, -1);
            case "裾左" -> train(s, 1);
            case "右足" -> foot(s, WeaverPose.RIGHT_KNEE, p(-2.3, 5.1, 3.0), -5);
            case "左足" -> foot(s, WeaverPose.LEFT_KNEE, p(2.3, 5.1, -0.6), 16);
            case "金衣右" -> goldRight(s);
            case "金衣左" -> goldLeft(s);
            case "金衣内" -> goldInner(s);
            default -> throw new IllegalArgumentException("彫刻の無い部位である: " + part);
        }
    }

    /** 1単位あたりの画素数。 */
    static int density(String part) {
        return switch (part) {
            case "頭" -> 18;
            case "胴", "右前腕", "右足", "左足" -> 12;
            case "金衣右", "金衣左", "金衣内" -> 9;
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

    /** 段ごとの、顔の半分の幅と前への深さ（高さ・幅・深さ）。頬はなだらかで、顎は小さく細い。 */
    private static final double[][] SKULL = {{-3.62, 0.40, 2.50}, {-3.44, 0.84, 2.80}, {-3.08, 1.34, 2.92},
            {-2.50, 1.90, 2.94}, {-1.80, 2.32, 2.96}, {-1.00, 2.58, 2.98}, {0.0, 2.71, 2.98}, {1.0, 2.74, 3.06},
            {2.2, 2.70, 3.08}, {3.4, 2.56, 2.76}};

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

    /** 鼻筋の高さ。{@code y, 前への出} の並び。低く細く、先がわずかに上を向く。 */
    private static final double[] RIDGE = {-1.17, 0.0, -1.05, 0.22, -0.91, 0.40, -0.76, 0.43, -0.50, 0.32, -0.15, 0.22,
            0.25, 0.17, 0.60, 0.11, 1.10, 0.06, 1.70, 0};

    /** 口の線の高さ。 */
    static double mouth(double side) {
        return -1.83 + 0.07 * side * side + 0.022 * Math.cos(side * 6.8);
    }

    static double brow(double side) {
        return 1.34 + 0.10 * (side - 0.35) - 0.22 * Math.pow(Math.max(0, side - 1.05), 2);
    }

    /**
     * 上まぶたと下まぶたの線。{@code k} は目頭 −1、目尻 1。
     *
     * <p>眠たげに半ば伏せた、切れ長の目。目尻が上がる。
     */
    static double lid(double k, boolean upper) {
        double arch = Math.pow(Math.max(0, 1 - k * k), 0.60);
        return upper ? Loomwork.EYE_Y + 0.25 * arch + 0.13 * k : Loomwork.EYE_Y - 0.31 * arch + 0.13 * k;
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
        double broad = y < -0.7 ? 0.22 : 0.17 + Math.max(0, y + 0.3) * 0.10;
        z += nose * Math.exp(-Math.pow(side / broad / 1.12, 2.8));
        z += 0.10 * bump(side - 0.25, 0.11, y + 0.92, 0.13);                         // 小鼻
        z += 0.05 * bump(side - 1.15, 0.90, y - brow(side) - 0.05, 0.26);            // 眉の骨
        z -= 0.20 * bump(side - Loomwork.EYE_X, 0.86, y - Loomwork.EYE_Y - 0.02, 0.46);   // 眼窩
        z -= 0.04 * bump(side - 0.52, 0.20, y - 0.16, 0.30);
        z += 0.13 * bump(side - 1.62, 0.72, y + 0.86, 0.56);                         // 頬
        z -= 0.03 * bump(side, 0.08, y + 1.42, 0.17);                                // 人中
        z += 0.20 * bump(side, 0.42, y - mouth(side) - 0.12, 0.11);                  // 上唇
        z += 0.27 * bump(side, 0.37, y - mouth(side) + 0.16, 0.15);                  // 下唇
        z -= 0.12 * bump(side, 0.58, y - mouth(side), 0.040);
        z -= 0.05 * bump(side - 0.68, 0.11, y + 1.80, 0.13);
        z -= 0.08 * bump(side, 0.42, y + 2.32, 0.17);
        z += 0.17 * bump(side, 0.44, y + 2.98, 0.36);                                // 顎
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

    /** 口を縫う、細い糸の数と、1針の上下の端。唇の合わせ目を浅く渡る。 */
    static final int STITCHES = 3;

    static double[][] stitch(int i) {
        double x = -0.27 + 0.27 * i;
        return new double[][] {{x, mouth(Math.abs(x)) + 0.17}, {x, mouth(Math.abs(x)) - 0.21}};
    }

    private static void head(Sculpture s) {
        // 頭蓋の芯
        s.cone(TRESS, 10, p(0, -3.0, -1.0), 2.0, p(0, 0.4, -0.75), 2.62);
        s.cone(TRESS, 10, p(0, 0.4, -0.75), 2.62, p(0, 3.8, -0.5), 2.55);
        int across = 36;
        double[] heights = {-3.60, -3.44, -3.24, -3.00, -2.74, -2.52, -2.36, -2.24, -2.13, -2.03, -1.94, -1.86, -1.78, -1.69,
                -1.60, -1.48, -1.35, -1.22, -1.10, -0.99, -0.88, -0.74, -0.56, -0.38, -0.18, 0.02, 0.22, 0.42, 0.62, 0.84, 1.06,
                1.30, 1.62, 2.05, 2.6};
        double[][][] mesh = new double[heights.length][across + 1][];
        for (int v = 0; v < heights.length; v++) {
            for (int u = 0; u <= across; u++) {
                mesh[v][u] = facePoint((double) u / across * 2 - 1, heights[v]);
            }
        }
        s.shell(MASK, mesh, 0.35, false, false);
        s.both(() -> eye(s));
        // 額の赤い石
        double brow = faceZ(0, 1.75);
        s.hull(RUBY, p(0, 1.98, brow + 0.02), p(0, 1.06, brow + 0.02), p(-0.17, 1.56, brow), p(0.17, 1.56, brow),
                p(0, 1.58, brow + 0.18));
        s.lean();
        tresses(s);
        crown(s);
        s.both(() -> {
            // 耳飾り。金の輪と、赤い花の房
            double[] ear = p(2.72, -1.15, 1.10);
            bead(s, THREAD, ear, 0.15, 0.15);
            flower(s, ear[0] + 0.10, ear[1] - 0.70, ear[2] + 0.05, 48, 0.50, 5);
            bead(s, RUBY, p(ear[0] + 0.10, ear[1] - 1.45, ear[2] + 0.12), 0.17, 0.42);
        });
    }

    private static void eye(Sculpture s) {
        int wide = 12;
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
            double over = 0.07 * (1 - 0.5 * k * k);
            hood[0][u] = p(x, top + 0.02, z - 0.08);
            hood[1][u] = p(x, top, z + over);
            hood[2][u] = p(x, top + 0.14, z + over + 0.02);
            hood[3][u] = p(x, top + 0.30, Math.max(z + over * 0.4 - 0.04, faceZ(x, top + 0.30) + 0.03));
            hood[4][u] = p(x, top + 0.48, faceZ(x, top + 0.48) - 0.05);
            lower[u] = p(x, low - 0.03, z + 0.01);
            thin[u] = 0.016 + 0.014 * (1 - k * k);
            lash[u] = p(x, top + 0.005, z + over + 0.03);
            dark[u] = 0.030 + 0.042 * Math.min(1, (k + 1) * 0.8);
        }
        double[] end = lash[wide];
        lash[wide + 1] = p(end[0] + 0.20, end[1] + 0.08, faceZ(end[0] + 0.24, end[1]) + 0.05);
        lash[wide + 2] = p(end[0] + 0.40, end[1] + 0.21, faceZ(end[0] + 0.40, end[1] + 0.2) + 0.02);
        dark[wide + 1] = 0.045;
        dark[wide + 2] = 0.012;
        s.shell(GLANCE, ball, 0.2, false, false);
        s.shell(MASK, hood, 0.06, false, false);
        s.tube(MASK, 4, thin, lower);
        s.tube(TRESS, 4, dark, lash);
        // 伏せたまつ毛
        for (int i = 0; i < 4; i++) {
            double[] a = lash[wide - 5 + i * 5 / 3];
            double out = 0.07 + i * 0.06;
            s.hull(TRESS, p(a[0] - 0.045, a[1], a[2]), p(a[0] + 0.045, a[1], a[2]), p(a[0], a[1] + 0.03, a[2] + 0.02),
                    p(a[0] + out, a[1] - 0.17 - 0.02 * i, a[2] + 0.16));
        }
        // 細く長い眉
        double[][] brow = new double[7][];
        double[] thick = {0.015, 0.036, 0.048, 0.048, 0.040, 0.026, 0.01};
        for (int i = 0; i < 7; i++) {
            double x = 0.50 + i * 0.27;
            brow[i] = p(x, brow(x) + 0.10, faceZ(x, brow(x) + 0.10) + 0.035);
        }
        s.tube(TRESS, 4, thick, brow);
    }

    /** 波打つ黒髪。頭の頂で高く結い残し、肩へ落ちて個体の左へ吹かれる。毛先の内側が赤い。 */
    private static void tresses(Sculpture s) {
        int around = 20;
        double[][] table = {{-3.2, 2.75, 2.7}, {-1.0, 3.15, 3.15}, {1.2, 3.25, 3.25}, {3.0, 3.0, 3.05}, {4.4, 2.1, 2.2}, {4.9, 0.6, 0.7}};
        double[][][] cap = new double[table.length][around + 1][];
        for (int v = 0; v < table.length; v++) {
            double from = v < 3 ? 68 : 0;
            for (int u = 0; u <= around; u++) {
                double a = Math.toRadians(from + (360 - 2 * from) * u / around);
                double wave = 0.12 * Math.sin(u * 2.1 + v);
                cap[v][u] = p(Math.sin(a) * (table[v][1] + wave), table[v][0], Math.cos(a) * (table[v][2] + wave) - 0.55);
            }
        }
        s.shell(TRESS, cap, 0.2, false, false);
        Random random = new Random(23);
        int count = 40;
        for (int i = 0; i < count; i++) {
            boolean inner = i % 3 == 2;
            double a = 54 + 252 * (i + 0.5) / count + (random.nextDouble() - 0.5) * 6;
            double back = Math.max(0, -Math.cos(Math.toRadians(a)));
            double tall = (inner ? 9.5 : 11.5) + 3.5 * back + 3.5 * random.nextDouble();
            double r = inner ? 2.7 : 3.0 + 0.25 * random.nextDouble();
            curl(s, a, 2.9 - 1.4 * random.nextDouble(), r, tall, 0.62 + 0.38 * random.nextDouble(), random, inner ? 0.75 : 1);
        }
        // 外へ跳ねる細い毛
        for (int i = 0; i < 12; i++) {
            curl(s, 58 + 244.0 * i / 11, 0.6 - 2.5 * random.nextDouble(), 3.35, 8 + 5 * random.nextDouble(), 0.17, random, 1.5);
        }
        // 右で分けた前髪。片方は頬へ、もう片方は耳の後ろへ流れる
        double[][][] locks = {
                {{-0.55, 3.4, 2.70}, {0.50, 2.85, 3.26}, {1.70, 2.10, 3.02}, {2.66, 0.85, 2.18}, {3.02, -1.0, 1.60}, {2.86, -2.8, 1.75}, {3.4, -4.8, 2.2}, {5.0, -6.2, 2.6}, {6.4, -5.7, 2.6}},
                {{-0.65, 3.4, 2.70}, {-1.40, 2.60, 3.12}, {-2.24, 1.60, 2.74}, {-2.84, 0.20, 2.02}, {-3.02, -1.7, 1.75}, {-2.62, -3.6, 2.15}, {-3.2, -5.8, 2.6}, {-4.7, -7.0, 2.7}, {-5.6, -6.2, 2.5}},
                {{0.0, 3.7, 2.40}, {1.20, 3.25, 2.80}, {2.46, 2.30, 2.32}, {3.30, 0.60, 1.30}, {3.50, -1.8, 0.8}, {3.20, -4.2, 0.9}, {4.4, -6.8, 1.3}, {6.7, -7.9, 1.5}, {8.0, -6.8, 1.4}},
                {{-1.1, 3.6, 2.35}, {-1.95, 3.00, 2.55}, {-2.80, 1.95, 2.00}, {-3.35, 0.10, 1.2}, {-3.45, -2.4, 0.9}, {-3.05, -5.0, 1.1}, {-3.9, -7.8, 1.5}, {-5.8, -8.7, 1.6}, {-6.6, -7.5, 1.4}},
                {{-0.60, 3.3, 2.85}, {-1.12, 2.42, 3.28}, {-1.74, 1.50, 3.06}, {-2.26, 0.45, 2.60}, {-2.56, -0.9, 2.22}, {-2.36, -2.2, 2.26}, {-2.02, -3.4, 2.62}, {-2.5, -4.6, 2.95}, {-3.2, -4.9, 3.1}},
                {{-0.50, 3.3, 2.85}, {0.10, 2.65, 3.32}, {1.02, 2.06, 3.30}, {1.90, 1.25, 2.92}, {2.52, 0.05, 2.32}, {2.50, -1.6, 2.16}, {2.16, -3.0, 2.50}, {2.7, -4.3, 2.90}, {3.4, -4.6, 3.05}}};
        double[] thick = {0.86, 0.84, 1.00, 1.00, 0.20, 0.22};
        for (int i = 0; i < locks.length; i++) {
            lock(s, locks[i], thick[i]);
        }
    }

    /**
     * 頭から落ちる、波打つ髪の1房。先は外へ巻き上がる。
     *
     * @param a    付け根の角度（度）。0 が正面
     * @param wide 房の幅の半分
     * @param wild 波と巻きの強さ
     */
    private static void curl(Sculpture s, double a, double y, double r, double tall, double wide, Random random, double wild) {
        double turn = Math.toRadians(a);
        double[] out = p(Math.sin(turn), 0, Math.cos(turn));
        double[] side = p(Math.cos(turn), 0, -Math.sin(turn));
        double phase = random.nextDouble() * 6;
        double wave = (22 + 16 * random.nextDouble()) * wild;
        double end = (95 + 75 * random.nextDouble()) * Math.min(1.2, wild + 0.2);
        double lean = (random.nextDouble() - 0.5) * 1.5;
        int n = 10;
        double[][] path = new double[n + 1][];
        path[0] = plus(p(out[0] * (r - 0.35), y, out[2] * (r - 0.35) - 0.55), out, 0);
        for (int k = 0; k < n; k++) {
            double f = (k + 0.5) / n;
            double bend = Math.toRadians(26 * Math.exp(-f * 7) + wave * Math.sin(phase + f * 9.5) * Math.min(1, f * 3)
                    + end * Math.pow(Math.max(0, f - 0.52) / 0.48, 1.6));
            double twist = lean + 0.9 * Math.sin(phase * 1.7 + f * 7);
            double[] go = plus(plus(p(0, -Math.cos(bend), 0), out, Math.sin(bend) * Math.cos(twist * 0.6) + 0.10), side, 0.42 * Math.sin(twist) * f);
            go[0] += 0.34 * f;   // 個体の左へ吹かれる
            path[k + 1] = plus(path[k], Sculpture.normalize(go), tall / n * (f > 0.7 ? 0.72 : 1));
        }
        lock(s, path, wide);
    }

    /** 平たい房。外側が丸く、内側が浅くくぼみ、先へ向けて細くなる。 */
    private static void lock(Sculpture s, double[][] path, double wide) {
        int n = path.length;
        int around = wide < 0.3 ? 3 : 6;
        double[][][] grid = new double[n][around][];
        for (int v = 0; v < n; v++) {
            double f = (double) v / (n - 1);
            double[] ahead = path[Math.min(n - 1, v + 1)];
            double[] behind = path[Math.max(0, v - 1)];
            double[] along = Sculpture.normalize(Sculpture.subtract(ahead, behind));
            double[] c = path[v];
            double[] away = p(c[0], 0.6, c[2] + 0.55);
            double[] out = Sculpture.normalize(plus(away, along, -Sculpture.dot(away, along)));
            double[] side = Sculpture.cross(along, out);
            double half = wide * (v == n - 1 ? 0.04 : (0.62 + 0.55 * Math.sin(Math.PI * Math.min(1, 0.12 + f * 0.95))) * (1 - 0.45 * f * f));
            double deep = half * (0.46 + 0.2 * f);
            for (int u = 0; u < around; u++) {
                double t = 2 * Math.PI * (u + 0.5) / around;
                double lift = Math.cos(t) * deep;
                grid[n - 1 - v][u] = plus(plus(c, side, Math.sin(t) * half), out, lift > 0 ? lift : lift * 0.55);
            }
        }
        if (PilgrimSculpture.outwardness(grid) < 0) {
            for (double[][] row : grid) {
                for (int u = 0; u < around / 2; u++) {
                    double[] swap = row[u];
                    row[u] = row[around - 1 - u];
                    row[around - 1 - u] = swap;
                }
            }
        }
        s.shell(TRESS, grid, 0.5, true, false);
    }

    /**
     * 冠。宮廷の織り手の階級を示した紫の布を、花の形に折って編んだもの。棘と赤い花が絡み、
     * 金の留め針が放射に立つ。前は低く、後ろへ高い。
     */
    private static void crown(Sculpture s) {
        s.at(0, 2.75, -0.55, -8, 0, 0, () -> {
            Random random = new Random(12);
            // 折った布の花弁。3段に重ね、上ほど立つ
            int[] counts = {13, 12, 8};
            double[] radii = {3.25, 3.15, 2.05};
            double[] heights = {0.0, 0.95, 1.90};
            double[] flare = {58, 34, 12};
            for (int ring = 0; ring < 3; ring++) {
                for (int i = 0; i < counts[ring]; i++) {
                    double turn = 360.0 * (i + 0.5 * ring) / counts[ring] + (random.nextDouble() - 0.5) * 9;
                    double back = 0.5 - 0.5 * Math.cos(Math.toRadians(turn));
                    double a = Math.toRadians(turn);
                    double size = (1.0 + 0.30 * back) * (0.88 + 0.28 * random.nextDouble());
                    double lean = flare[ring] + (random.nextDouble() - 0.5) * 16;
                    double r = radii[ring];
                    Finish cloth = ring == 0 && i % 4 == 1 ? CRIMSON : VIOLET;
                    s.at(Math.sin(a) * r, heights[ring] + 0.35 * back, Math.cos(a) * r, 0, turn, 0,
                            () -> s.at(0, 0, 0, lean, 0, 0, () -> petal(s, cloth, size)));
                }
            }
            s.cone(VIOLET, 9, p(0, 0.2, 0), 3.0, p(0, 2.6, 0), 1.7);
            // 棘。編んだ茎から外へ出る
            for (int i = 0; i < 15; i++) {
                double turn = -150 + 300.0 * i / 14 + (random.nextDouble() - 0.5) * 12;
                double a = Math.toRadians(turn);
                double y = 0.5 + 1.6 * random.nextDouble();
                double tall = 1.0 + 1.5 * random.nextDouble();
                double[] root = p(Math.sin(a) * 2.9, y, Math.cos(a) * 2.9);
                s.cone(CHITIN, 4, root, 0.17, p(Math.sin(a) * (3.4 + tall * 0.75), y + 0.4 + tall * 0.75, Math.cos(a) * (3.4 + tall * 0.6)), 0.01);
            }
            // 角のように反る黒い枝。太い物の先は二又に分かれる
            double[][] horns = {{-96, 3.6}, {-60, 4.6}, {-30, 3.2}, {24, 3.4}, {52, 4.8}, {88, 3.8}, {180, 3.4}};
            for (double[] horn : horns) {
                double a = Math.toRadians(horn[0]);
                double[] o = p(Math.sin(a), 0, Math.cos(a));
                double[] root = p(o[0] * 2.9, 1.0, o[2] * 2.9);
                double[] mid = p(o[0] * 3.9, 1.5 + horn[1] * 0.35, o[2] * 3.7);
                double[] high = p(o[0] * 4.0, 1.5 + horn[1] * 0.72, o[2] * 3.7 - 0.3);
                double[] tip = p(o[0] * 3.5, 1.6 + horn[1] * 1.10, o[2] * 3.2 - 0.6);
                s.tube(CHITIN, 5, new double[] {0.26, 0.21, 0.14, 0.01}, root, mid, high, tip);
                s.tube(CHITIN, 4, new double[] {0.15, 0.10, 0.01}, mid, plus(mid, p(o[0] * 0.8, 0.5, o[2] * 0.8), 1), plus(mid, p(o[0] * 1.1, 1.5, o[2] * 1.1), 1));
            }
            // 金の留め針
            for (double[] pin : new double[][] {{-18, 4.2}, {4, 5.0}, {34, 4.0}}) {
                double a = Math.toRadians(pin[0]);
                double[] root = p(Math.sin(a) * 1.4, 2.6, -1.0);
                double[] tip = p(Math.sin(a) * (1.6 + pin[1]), 2.0 + Math.cos(a) * pin[1], -1.9);
                s.tube(THREAD, 3, new double[] {0.08, 0.06, 0.01}, root, mix(root, tip, 0.5), tip);
                bead(s, RUBY, mix(root, tip, 0.70), 0.15, 0.15);
            }
            // 天辺を埋める、小さく折った布の花
            for (int i = 0; i < 14; i++) {
                double a = i * 2.39996;
                double r = 2.55 * Math.sqrt((i + 0.4) / 14);
                double high = 2.35 + 0.95 * Math.sqrt(Math.max(0, 1 - r * r / 7.8));
                s.at(Math.sin(a) * r, high, Math.cos(a) * r, Math.cos(a) * r * 17, i * 47, -Math.sin(a) * r * 17, () -> {
                    for (int k = 0; k < 5; k++) {
                        s.at(0, 0, 0, 0, 72 * k, 0, () -> s.hull(VIOLET, p(0, 0, 0.05), p(-0.40, 0.26, 0.42), p(0.40, 0.26, 0.42),
                                p(-0.20, 0.56, 0.82), p(0.20, 0.56, 0.82), p(0, 0.10, 0.60)));
                    }
                });
            }
            // こめかみから後ろへ流れる、黒く尖った葉
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(side * (30 + 21 * i));
                    double b = Math.toRadians(side * (30 + 21 * i + 24));
                    double y = 0.45 - 0.25 * (i % 2) + 0.10 * i;
                    double[] from = p(Math.sin(a) * 3.15, y, Math.cos(a) * 3.15);
                    double[] to = p(Math.sin(b) * 4.7, y - 0.15 + 0.55 * (i % 2), Math.cos(b) * 4.7);
                    double[] mid = mix(from, to, 0.45);
                    s.hull(LACQUER, from, plus(mid, p(0, 0.62, 0), 1), plus(mid, p(0, -0.55, 0), 1),
                            plus(mid, p(Math.sin(a) * 0.30, 0.05, Math.cos(a) * 0.30), 1), plus(mid, p(-Math.sin(a) * 0.12, 0, -Math.cos(a) * 0.12), 1), to);
                }
            }
            flower(s, 1.75, 1.75, 2.90, 26, 1.10, 1);
            flower(s, 3.20, 1.45, 1.35, 66, 1.00, 2);
            flower(s, -1.35, 2.35, 2.45, -24, 0.82, 3);
            flower(s, -3.10, 1.25, 1.50, -62, 0.92, 4);
            flower(s, 0.35, 3.25, 1.10, 8, 0.86, 6);
            // 縁に沿う珠
            for (int i = 0; i < 11; i++) {
                double a = Math.toRadians(-75 + 15.0 * i);
                bead(s, i % 3 == 1 ? THREAD : PEARL, p(Math.sin(a) * 3.42, -0.18 - 0.22 * Math.cos(a) * Math.cos(a), Math.cos(a) * 3.42), 0.15, 0.15);
            }
        });
        // 額へ垂れる細い鎖。まん中が赤い石へ届く
        for (int side = -1; side <= 1; side += 2) {
            double[][] path = new double[5][];
            for (int i = 0; i < 5; i++) {
                double t = i / 4.0;
                double x = side * 1.9 * t;
                double y = 1.95 + 0.55 * t - 0.45 * Math.sin(Math.PI * t);
                path[i] = p(x, y, faceZ(x, y) + 0.05);
            }
            thread(s, 0.032, path);
        }
        // 髪へ落ちる糸
        double[][] roots = {{-78, 6.4}, {-52, 3.0}, {58, 5.0}, {84, 7.4}, {130, 8.6}, {-126, 8.0}};
        for (int i = 0; i < roots.length; i++) {
            double a = Math.toRadians(roots[i][0]);
            double r = 3.75;
            double drop = roots[i][1];
            double[] low = p(Math.sin(a) * (r + 0.35) + 0.4, 2.7 - drop, Math.cos(a) * (r + 0.2) - 0.45);
            thread(s, 0.04, p(Math.sin(a) * 3.4, 2.75, Math.cos(a) * 3.4 - 0.45),
                    p(Math.sin(a) * (r + 0.2), 2.7 - drop * 0.5, Math.cos(a) * (r + 0.2) - 0.45), low);
            bead(s, i % 2 == 0 ? RUBY : PEARL, p(low[0], low[1] - 0.2, low[2]), 0.17, 0.26);
        }
    }

    /** 折った布の花弁1枚。根元が原点で、+Y へ伸び、+Z へ反る。 */
    private static void petal(Sculpture s, Finish finish, double size) {
        double w = 0.72 * size;
        double h = 2.0 * size;
        s.hull(finish, p(-w * 0.5, 0, 0), p(w * 0.5, 0, 0), p(-w, h * 0.48, 0.05), p(w, h * 0.48, 0.05), p(0, h * 0.45, 0.30));
        s.hull(finish, p(-w, h * 0.48, 0.05), p(w, h * 0.48, 0.05), p(0, h * 0.45, 0.30), p(0, h, 0.42 * size));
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
    private static final double[][] BUILD = {{28.5, 5.3, 3.7, 4.3}, {31.0, 5.1, 3.5, 4.1}, {33.6, 4.2, 3.1, 3.2},
            {36.6, 3.20, 2.65, 2.4}, {38.6, 3.40, 2.8, 2.45}, {41.0, 4.15, 3.30, 2.75}, {43.4, 4.65, 3.55, 2.95},
            {45.4, 4.95, 3.00, 2.85}, {46.9, 4.50, 2.50, 2.50}, {48.0, 2.90, 2.05, 2.15}, {48.8, 1.95, 1.75, 1.85}};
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

    /** 上衣の上端の高さ。前は首まで閉じ、脇から後ろへ低くなって肩が出る。 */
    private static double neckline(double a) {
        double k = Math.abs(((a + 180) % 360 + 360) % 360 - 180);
        double t = Math.max(0, Math.min(1, (k - 20) / 44));
        t = t * t * (3 - 2 * t);
        return 48.7 + (44.6 - 48.7) * t - 1.4 * Math.max(0, Math.min(1, (k - 90) / 60));
    }

    private static void torso(Sculpture s) {
        int around = 32;
        double[] heights = {42.4, 43.6, 44.6, 45.6, 46.4, 47.1, 47.7, 48.3, 48.8};
        double[][][] skin = new double[heights.length][around][];
        for (int v = 0; v < heights.length; v++) {
            for (int u = 0; u < around; u++) {
                skin[v][u] = body(360.0 * u / around, heights[v], 0);
            }
        }
        s.shell(FLESH, skin, 0.4, true, false);
        double[] rows = {33.0, 34.4, 35.6, 36.8, 38.2, 39.6, 41.0, 42.2, 43.2};
        double[][][] bodice = new double[rows.length + 5][around][];
        for (int u = 0; u < around; u++) {
            double a = 360.0 * u / around;
            for (int v = 0; v < bodice.length; v++) {
                double y = v < rows.length ? Math.min(rows[v], neckline(a) - 0.3 + 0.02 * v) : 43.2 + (neckline(a) - 43.2) * (v - rows.length + 1) / 5;
                if (neckline(a) < 43.6 && v >= rows.length - 1) {
                    y = neckline(a) - 0.12 * (bodice.length - 1 - v);
                }
                bodice[v][u] = body(a, y, 0.16);
            }
        }
        s.shell(COURT, bodice, 0.4, true, false);
        double[][] rim = new double[around][];
        for (int u = 0; u < around; u++) {
            rim[u] = body(360.0 * u / around, neckline(360.0 * u / around), 0.20);
        }
        s.loop(PETAL, 4, 0.11, rim);
        // 首から胸、腰へ流れる切り替え線
        for (int side = -1; side <= 1; side += 2) {
            for (double[] w : new double[][] {{10, 48.2, 34, 43.4, 15, 37.2}, {22, 46.6, 62, 42.6, 40, 37.0}}) {
                double[][] path = new double[9][];
                for (int i = 0; i < 9; i++) {
                    double t = i / 8.0;
                    double a = (1 - t) * (1 - t) * w[0] + 2 * t * (1 - t) * (2 * w[2] - (w[0] + w[4]) / 2) + t * t * w[4];
                    double y = (1 - t) * (1 - t) * w[1] + 2 * t * (1 - t) * (2 * w[3] - (w[1] + w[5]) / 2) + t * t * w[5];
                    path[i] = body(side * a, y, 0.20);
                }
                s.tube(w[0] < 15 ? PETAL : THREAD, 3, radii(9, w[0] < 15 ? 0.09 : 0.055), path);
            }
        }
        // 首元まで閉じた襟
        double[][] neck = {{48.3, 1.95}, {48.9, 1.56}, {49.9, 1.38}, {50.9, 1.40}, {51.5, 1.50}};
        double[][][] collar = new double[neck.length][16][];
        for (int v = 0; v < neck.length; v++) {
            for (int u = 0; u < 16; u++) {
                double a = 2 * Math.PI * u / 16;
                collar[v][u] = p(Math.sin(a) * neck[v][1], neck[v][0] - 0.25 * Math.cos(a) * v / 4,
                        Math.cos(a) * neck[v][1] * 0.98 + 0.12 * (neck[v][0] - 48));
            }
        }
        s.shell(COURT, collar, 0.2, true, true);
        s.tube(FLESH, 10, new double[] {1.24, 1.22}, p(0, 50.0, 0.3), p(0, 53.2, 0.6));
        for (double[] band : new double[][] {{48.75, 1.88}, {51.35, 1.56}}) {
            double[][] ring = new double[14][];
            for (int u = 0; u < 14; u++) {
                double a = 2 * Math.PI * u / 14;
                ring[u] = p(Math.sin(a) * band[1], band[0] - 0.2 * Math.cos(a), Math.cos(a) * band[1] + 0.12 * (band[0] - 48));
            }
            s.loop(THREAD, 4, 0.12, ring);
        }
        s.hull(RUBY, p(0, 50.6, 1.72), p(0, 49.3, 1.72), p(-0.36, 50.0, 1.60), p(0.36, 50.0, 1.60), p(0, 50.0, 2.02));
        girdle(s);
        mantle(s);
        chains(s);
    }

    /** 腰の細い帯。黒い布に、金の糸で編んだ網を重ねる。 */
    private static void girdle(Sculpture s) {
        int around = 28;
        double[] heights = {35.2, 35.5, 36.6, 37.7, 38.0};
        double[] lift = {0.16, 0.36, 0.40, 0.34, 0.14};
        double[][][] band = new double[heights.length][around][];
        for (int v = 0; v < heights.length; v++) {
            for (int u = 0; u < around; u++) {
                double a = 360.0 * u / around;
                band[v][u] = body(a, belt(a, heights[v]), lift[v]);
            }
        }
        s.shell(LACQUER, band, 0.3, true, false);
        for (double y : new double[] {35.5, 37.7}) {
            double[][] ring = new double[24][];
            for (int u = 0; u < 24; u++) {
                ring[u] = body(15.0 * u, belt(15.0 * u, y), 0.42);
            }
            s.loop(THREAD, 3, 0.08, ring);
        }
        // 網。中央から左右へ、蝶の翅のように広がる
        for (int side = -1; side <= 1; side += 2) {
            double[][] web = {{0, 40.0, 26, 39.6, 52, 37.6}, {0, 38.6, 24, 40.4, 60, 39.2}, {4, 36.6, 30, 38.4, 74, 36.6},
                    {4, 36.2, 28, 35.2, 66, 35.8}, {0, 35.4, 22, 33.4, 58, 34.6}, {16, 40.1, 20, 37.4, 12, 34.6}, {36, 39.8, 40, 37.0, 32, 34.2}};
            for (double[] w : web) {
                double[][] path = new double[6][];
                for (int i = 0; i < 6; i++) {
                    double t = i / 5.0;
                    path[i] = body(side * ((1 - t) * (1 - t) * w[0] + 2 * t * (1 - t) * w[2] + t * t * w[4]),
                            (1 - t) * (1 - t) * w[1] + 2 * t * (1 - t) * w[3] + t * t * w[5], 0.50);
                }
                thread(s, 0.062, path);
            }
            for (double[] w : new double[][] {{17, 38.9}, {37, 38.6}, {17, 35.6}, {35, 35.2}, {56, 37.0}}) {
                bead(s, w[0] == 17 ? RUBY : PEARL, body(side * w[0], w[1], 0.58), 0.19, 0.19);
            }
        }
    }

    private static double belt(double a, double y) {
        return y - 0.7 * Math.pow(Math.max(0, Math.cos(Math.toRadians(a))), 3);
    }

    /**
     * 肩から滑り落ちた打掛の襟。背から二の腕を回って、腰の脇へ下りる。
     *
     * <p>縁は折り目ごとに尖って外へ反り、表は黒、内側は赤い。
     */
    private static void mantle(Sculpture s) {
        int across = 34;
        double[] low = {36.4, 38.6, 41.0};
        Cloth cloth = new Cloth(7, across, false);
        for (int u = 0; u <= across; u++) {
            double k = (double) u / across * 2 - 1;
            double a = 180 + 141 * k;
            double r = Math.toRadians(a);
            double sin = Math.sin(r);
            double cos = Math.cos(r);
            double front = Math.max(0, cos) / Math.cos(Math.toRadians(39));
            // 襟の付け根。脇で最も高く張り、前は腰へ下りる
            double root = 43.6 + 0.9 * Math.pow(Math.abs(sin), 3) - 5.8 * Math.pow(front, 1.5);
            double wide = 7.7 - 3.2 * Math.pow(front, 1.2);
            double deep = cos > 0 ? 4.6 : 4.5;
            double point = Math.pow(Math.abs(((k * 4.5 + 100.0) % 1) - 0.5) * 2, 1.3);
            double tall = (3.0 - 0.9 * front) * (0.80 + 0.65 * point);
            for (int v = 0; v < 8; v++) {
                double[] at;
                if (v < 3) {
                    double t = Math.pow((low[v] - 36.4) / (root - 36.4 + 0.01), 0.8);
                    double y = Math.min(low[v], root - 0.25 * (3 - v));
                    t = Math.max(0, Math.min(1, t));
                    double[] waist = body(a, y, 0.55);
                    at = mix(waist, p(sin * wide, y, cos * deep), Math.min(0.92, t));
                    at[1] = y;
                } else {
                    double t = (v - 3) / 4.0;
                    double out = 0.5 * t + (1.6 + 0.9 * point) * t * t;
                    at = p(sin * (wide + out), root + tall * (t - 0.30 * t * t), cos * (deep + out));
                }
                cloth.set(v, u, at, v < 3 ? 0.35 + 0.25 * Math.sin(u * 1.3) : 0.55 - 0.40 * point);
            }
        }
        cloth.measure(0.5, 0);
        cloth.shell(s, COURT, CRIMSON, 0.16, true);
        // 縁の細い金糸
        double[][] edge = new double[across + 1][];
        for (int u = 0; u <= across; u++) {
            edge[u] = cloth.grid[7][u];
        }
        s.tube(THREAD, 3, radii(across + 1, 0.055), edge);
    }

    /** 体に巡らせた細い鎖と珠。 */
    private static void chains(Sculpture s) {
        // 胸の留め具
        double[] clasp = body(0, 46.9, 0.40);
        s.hull(THREAD, plus(clasp, p(-0.55, 0, 0), 1), plus(clasp, p(0.55, 0, 0), 1), plus(clasp, p(0, 0.6, -0.1), 1),
                plus(clasp, p(0, -0.8, 0.1), 1), plus(clasp, p(0, 0, 0.35), 1), plus(clasp, p(0, 0, -0.3), 1));
        bead(s, RUBY, plus(clasp, p(0, 0, 0.30), 1), 0.24, 0.34);
        double[][] swags = {{3, 47.0, 60, 44.8, 1.5}, {3, 46.6, 74, 43.6, 2.3}, {2, 34.6, 62, 35.6, 3.0},
                {2, 34.4, 84, 35.2, 4.6}};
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
        double[] top = body(0, 35.6, 0.75);
        s.hull(THREAD, plus(top, p(-0.75, 0, 0), 1), plus(top, p(0.75, 0, 0), 1), plus(top, p(0, 1.0, 0), 1),
                plus(top, p(0, -1.0, 0), 1), plus(top, p(0, 0, 0.4), 1), plus(top, p(0, 0, -0.3), 1));
        bead(s, RUBY, plus(top, p(0, 0, 0.36), 1), 0.30, 0.42);
        double[] low = plus(top, p(0, -1.0, 0.05), 1);
        thread(s, 0.06, low, plus(low, p(0.1, -2.4, 0.35), 1), plus(low, p(0.0, -4.6, 0.55), 1));
        bead(s, PEARL, plus(low, p(0.1, -1.6, 0.30), 1), 0.18, 0.18);
        bead(s, RUBY, plus(low, p(0, -5.0, 0.55), 1), 0.24, 0.55);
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
                hoop(plus(shoulder, arm, 0.26), arm, 1.9, 2.0, 24),
                hoop(plus(shoulder, arm, 0.55), arm, 2.9, 2.8, 24),
                hoop(plus(elbow, p(-0.4, -2.4, -0.6), 1), p(0.1, -0.35, 0.8), 4.3, 3.1, 24),
                hoop(plus(elbow, p(-0.2, -6.2, 1.5), 1), mouth, 8.6, 3.5, 24)},
                new int[] {3, 4, 6}, new double[] {0.2, 0.7, 1.3, 1.8}, 5.5, 1);
        cloth.shell(s, COURT, CRIMSON, 0.18, true);
        s.tube(THREAD, 3, radii(cloth.grid[0].length + 1, 0.10), closed(cloth.grid[0]));
        shoulder(s, shoulder, arm, elbow);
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
                hoop(plus(shoulder, arm, 0.26), arm, 1.9, 2.0, 24),
                hoop(plus(shoulder, arm, 0.58), arm, 2.9, 2.8, 24),
                hoop(plus(elbow, arm, 0.10), arm, 2.7, 2.7, 24)},
                new int[] {3, 4}, new double[] {0.2, 0.7, 0.9}, 5.5, 2);
        cloth.shell(s, COURT, CRIMSON, 0.18, true);
        shoulder(s, shoulder, arm, elbow);
    }

    /** 素肌の肩から肘まで。 */
    private static void shoulder(Sculpture s, double[] joint, double[] arm, double[] elbow) {
        double[] in = p(joint[0] - Math.signum(joint[0]) * 1.5, joint[1] - 0.95, joint[2]);
        double[] top = p(joint[0] - Math.signum(joint[0]) * 0.15, joint[1] - 0.70, joint[2]);
        s.tube(FLESH, 12, new double[] {0.05, 0.62, 0.98, 1.20, 1.26, 1.20, 1.06, 1.00, 0.96}, in, mix(in, top, 0.12), mix(in, top, 0.42), top, plus(joint, arm, 0.17), plus(joint, arm, 0.29),
                plus(joint, arm, 0.45), plus(joint, arm, 0.75), elbow);
    }

    private static void leftSleeve(Sculpture s) {
        double[] elbow = joint("左前腕");
        double[] hand = vec(WeaverPose.LEFT_HAND);
        double[] arm = Sculpture.subtract(hand, elbow);
        Cloth cloth = sleeve(new double[][][] {
                hoop(plus(elbow, p(0.2, 1.2, -0.3), 1), arm, 2.9, 2.9, 24),
                hoop(plus(elbow, arm, 0.30), p(arm[0], arm[1] * 0.75, arm[2]), 3.6, 3.0, 24),
                hoop(plus(plus(elbow, arm, 0.52), p(1.2, -5.0, -0.8), 1), p(arm[0] * 0.8, arm[1] * 0.30, arm[2]), 8.4, 4.0, 24)},
                new int[] {3, 6}, new double[] {0.8, 1.1, 1.9}, 5.5, 3);
        cloth.shell(s, COURT, CRIMSON, 0.18, true);
        s.tube(THREAD, 3, radii(cloth.grid[0].length + 1, 0.10), closed(cloth.grid[0]));
    }

    /** 肘から手首までの素肌と、手首に巻いた鎖。 */
    private static void bareArm(Sculpture s) {
        s.tube(FLESH, 12, new double[] {0.30, 0.94, 1.02, 0.88, 0.60, 0.56}, p(0, 0.9, -0.1), p(0, 0.3, 0), p(0, -2.0, 0.05), p(0, -4.4, 0.05),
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

    // ------------------------------------------------------------------ ドレスと裾

    /** ドレスの輪郭。{@code 高さ, 横の半径, 前の半径, 後ろの半径, 中心の横のずれ}。膝まで体に沿い、下で開く。 */
    private static final double[][] SHEATH = {{0.5, 9.0, 5.6, 12.5, 0.8}, {3.5, 7.2, 4.9, 9.4, 0.5}, {7.5, 5.6, 4.5, 6.6, 0.1},
            {12.0, 4.45, 4.3, 4.6, -0.3}, {17.0, 3.90, 4.05, 3.6, -0.4}, {22.0, 4.75, 4.0, 3.9, 0.0}, {27.0, 5.35, 3.95, 4.4, 0.35},
            {30.5, 5.35, 3.75, 4.35, 0.35}, {33.5, 4.45, 3.3, 3.45, 0.1}, {35.8, 3.55, 2.95, 2.75, 0}};
    private static final double[] SHEATH_AT = Arrays.stream(SHEATH).mapToDouble(row -> row[0]).toArray();

    private static double[] sheath(double a, double y, double lift) {
        double r = Math.toRadians(a);
        double cos = Math.cos(r);
        double wide = along(SHEATH_AT, y, i -> SHEATH[i][1]);
        double deep = along(SHEATH_AT, y, i -> SHEATH[i][cos > 0 ? 2 : 3]);
        double x = along(SHEATH_AT, y, i -> SHEATH[i][4]);
        return p(x + Math.sin(r) * (wide + lift), y, cos * (deep + lift));
    }

    /** 前の切れ込みの、開く角度。膝の下から裾へ向けて開き、右足が覗く。 */
    private static double slit(double y) {
        return 47 * Math.pow(Math.max(0, 1 - y / 13.5), 0.75);
    }

    private static void gown(Sculpture s) {
        double[] heights = {0.5, 3.8, 8.2, 13.2, 16.6, 18.8, 21.0, 23.2, 25.4, 27.4, 29.4, 31.2, 33.0, 34.4, 35.8};
        int across = 34;
        Cloth cloth = new Cloth(heights.length - 1, across, false);
        for (int v = 0; v < heights.length; v++) {
            double y = heights[v];
            double open = slit(y);
            double low = Math.pow(Math.max(0, 1 - y / 15), 1.6);
            double tight = Math.exp(-Math.pow((y - 21) / 8, 2));
            for (int u = 0; u <= across; u++) {
                double a = -20 + open * 0.42 + (360 - open) * u / across;
                double r = Math.toRadians(a);
                double wave = pleat(r * 6 + 0.9 * Math.sin(r * 2 + 1) + y * 0.07);
                double pull = pleat(r * 2.2 + y * 0.42 + 0.7);
                double lift = (wave - 0.6) * 2.3 * low + (pull - 0.6) * 0.30 * tight;
                double front = Math.max(0, Math.cos(r));
                double hem = v == 0 ? 0.9 * front + 0.5 * Math.sin(u * 2.3) * (1 - front) : 0;
                double[] at = sheath(a, y, lift);
                at[1] += hem;
                cloth.set(v, u, at, Math.pow(1 - wave, 1.3) * Math.min(1, low * 1.6) + 0.18 * (1 - pull) * tight);
            }
        }
        cloth.measure(0.5, 0);
        cloth.shell(s, COURT, CRIMSON, 0.16, true);
        // 切れ込みの縁に沿う、赤い細い縁取り
        for (int side = 0; side <= across; side += across) {
            double[][] path = new double[4][];
            for (int v = 0; v < 4; v++) {
                path[v] = cloth.grid[v][side];
            }
            s.tube(PETAL, 3, radii(4, 0.08), path);
        }
        // 左の腿に掛かる、糸の網と珠
        double[][] knots = {{18, 27.5}, {44, 29.0}, {70, 27.0}, {28, 22.5}, {54, 23.5}, {80, 21.5}, {38, 18.0}, {64, 18.5}};
        int[][] links = {{0, 1}, {1, 2}, {0, 3}, {1, 3}, {1, 4}, {2, 4}, {2, 5}, {3, 6}, {4, 6}, {4, 7}, {5, 7}, {6, 7}};
        for (int[] link : links) {
            double[] a = knots[link[0]];
            double[] b = knots[link[1]];
            thread(s, 0.045, sheath(a[0], a[1], 0.34), sheath((a[0] + b[0]) / 2, (a[1] + b[1]) / 2 - 0.5, 0.36), sheath(b[0], b[1], 0.34));
        }
        for (int i = 0; i < knots.length; i++) {
            bead(s, i % 3 == 0 ? RUBY : PEARL, sheath(knots[i][0], knots[i][1], 0.42), 0.17, 0.17);
        }
        for (double[] w : new double[][] {{38, 18.0, 9.0}, {64, 18.5, 6.5}}) {
            double[][] path = new double[5][];
            for (int i = 0; i < 5; i++) {
                double y = w[1] - w[2] * i / 4;
                path[i] = sheath(w[0] - i * 1.2, y, 0.55 + 0.45 * i);
            }
            thread(s, 0.05, path);
            for (int i = 1; i < 5; i++) {
                bead(s, i == 4 ? RUBY : PEARL, path[i], i == 4 ? 0.26 : 0.20, i == 4 ? 0.50 : 0.20);
            }
        }
    }

    /** 膝から下と、踵の高い靴。{@code ankle} は足首の位置、{@code turn} は爪先の開き（度）。 */
    private static void foot(Sculpture s, Vec3 joint, double[] ankle, double turn) {
        double[] knee = vec(joint);
        double[] up = plus(knee, Sculpture.subtract(knee, ankle), 0.12);
        double[][] path = {up, knee, mix(knee, ankle, 0.22), mix(knee, ankle, 0.48), mix(knee, ankle, 0.76), ankle, plus(ankle, p(0, -1.0, 0.1), 1)};
        path[2] = plus(path[2], p(0, 0, -0.35), 1);
        path[3] = plus(path[3], p(0, 0, -0.30), 1);
        s.tube(FLESH, 14, new double[] {1.55, 1.42, 1.50, 1.36, 0.92, 0.70, 0.74}, path);
        // 足首の鎖
        double[][] ring = new double[8][];
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            ring[i] = p(ankle[0] + Math.sin(a) * 0.92, ankle[1] + 0.35 + 0.18 * Math.cos(a), ankle[2] + Math.cos(a) * 0.92);
        }
        s.loop(THREAD, 3, 0.07, ring);
        bead(s, RUBY, plus(ankle, p(0, 0.35, 1.0), 1), 0.16, 0.22);
        s.at(ankle[0], 0, ankle[2], 0, turn, 0, () -> {
            double y = ankle[1];
            // 甲。足首から爪先へ、高い所から滑り落ちる
            s.scaled(0.92, 1, 1, () -> s.tube(FLESH, 12, new double[] {0.74, 0.84, 0.90, 0.86, 0.72}, p(0, y - 0.5, -0.05), p(0, y - 1.45, 0.45),
                    p(0, y - 2.5, 1.60), p(0, 1.45, 2.95), p(0, 1.05, 3.8)));
            // 靴。甲を広く見せる浅い形で、爪先が細く尖る。{@code z, 底, 上端, 幅の半分}
            double[][] cuts = {{-1.30, y - 2.2, y - 1.1, 0.26}, {-1.02, y - 2.6, y - 0.8, 0.62}, {-0.3, y - 2.8, y - 1.2, 0.78}, {0.7, y - 3.4, y - 2.1, 0.86},
                    {1.8, 0.75, 2.25, 0.94}, {2.8, 0.14, 1.75, 1.00}, {3.7, 0.04, 1.62, 0.96}, {4.7, 0.04, 1.16, 0.74}, {5.7, 0.04, 0.78, 0.42}, {6.5, 0.05, 0.40, 0.08}};
            int around = 12;
            double[][][] shoe = new double[cuts.length][around][];
            for (int v = 0; v < cuts.length; v++) {
                double[] w = cuts[v];
                for (int u = 0; u < around; u++) {
                    double a = 2 * Math.PI * (u + 0.5) / around;
                    double sin = Math.sin(a);
                    double cos = Math.cos(a);
                    shoe[v][u] = p(Math.signum(sin) * Math.pow(Math.abs(sin), 0.75) * w[3], (w[1] + w[2]) / 2 + Math.signum(cos) * Math.pow(Math.abs(cos), 0.75) * (w[2] - w[1]) / 2, w[0]);
                }
            }
            if (PilgrimSculpture.outwardness(shoe) < 0) {
                for (double[][] row : shoe) {
                    java.util.Collections.reverse(Arrays.asList(row));
                }
            }
            s.shell(LACQUER, shoe, 0.4, true, false);
            // 足首の革紐
            double[][] strap = new double[10][];
            for (int k = 0; k < 10; k++) {
                double a = Math.PI * k / 5;
                strap[k] = p(Math.sin(a) * 0.82, y - 0.35 - 0.25 * Math.cos(a), Math.cos(a) * 0.86 - 0.02);
            }
            s.loop(LACQUER, 4, 0.13, strap);
            // 細い踵
            s.tube(LACQUER, 5, new double[] {0.62, 0.32, 0.20, 0.24}, p(0, y - 2.6, -0.75), p(0, y - 3.7, -1.0), p(0, 0.5, -1.05), p(0, 0, -1.05));
        });
    }

    /** 打掛の裾の輪郭。腰の後ろから床へ落ち、後ろと左へ長く引く。 */
    private static final double[][] FALL = {{36.5, 4.3, 3.4, 3.6}, {33.0, 5.6, 4.0, 5.0}, {28.0, 6.7, 4.6, 6.4}, {22.0, 7.7, 5.2, 7.8},
            {15.0, 9.2, 6.0, 9.8}, {9.0, 11.4, 7.2, 12.6}, {4.0, 14.2, 8.6, 16.4}, {0.4, 17.0, 10.0, 20.0}};
    private static final double[] FALL_AT = {0, 0.09, 0.22, 0.38, 0.56, 0.73, 0.88, 1.0};

    private static double[] fall(double a, double d, double lift) {
        double r = Math.toRadians(a);
        double cos = Math.cos(r);
        double wide = along(FALL_AT, d, i -> FALL[i][1]);
        double deep = along(FALL_AT, d, i -> FALL[i][cos > 0 ? 2 : 3]);
        double out = (crease(a, d) - 0.62) * (0.3 + 0.9 * d + 2.4 * Math.pow(d, 3)) + lift;
        return p(Math.sin(r) * (wide + out), along(FALL_AT, d, i -> FALL[i][0]), cos * (deep + out));
    }

    private static double crease(double a, double d) {
        double r = Math.toRadians(a);
        return pleat(r * 5.6 + 0.8 * Math.sin(d * 4.4 + r * 1.5) + 0.4 * Math.sin(r * 3.3));
    }

    /** 打掛の裾の片側。前は大きく開いて、赤い裏地を見せる。{@code side} は 1 で個体の左。 */
    private static void train(Sculpture s, int side) {
        int up = 9;
        int across = 12;
        Cloth cloth = new Cloth(up, across, false);
        for (int v = 0; v <= up; v++) {
            double t = 1 - (double) v / up;
            double d = 0.80 * t + 0.20 * t * t;
            double front = side > 0 ? 62 - 14 * d : 74 - 12 * d;
            double from = side > 0 ? front : 176;
            double to = side > 0 ? 184 : 360 - front;
            for (int u = 0; u <= across; u++) {
                double a = from + (to - from) * u / across;
                double edge = side > 0 ? u : across - u;
                double[] at = fall(a, d, side > 0 ? 0.0 : 0.25);
                double[] out = p(Math.sin(Math.toRadians(a)), 0, Math.cos(Math.toRadians(a)));
                // 前の縁は、外へ返って裏地を見せる
                at = plus(at, out, edge < 1 ? 1.6 * d : edge < 2 ? 0.4 * d : 0);
                cloth.set(v, u, at, Math.pow(1 - crease(a, d), 1.25) * Math.min(1, 0.35 + 0.8 * d));
            }
        }
        cloth.measure(0.5, 0);
        for (double[][] row : cloth.at) {
            for (double[] q : row) {
                q[0] = 2;
                q[1] += side * 14;
            }
        }
        cloth.shell(s, STANDARD, CRIMSON, 0.16, true);
        // 裾を飾る襞。左は3段、右は2段。黒の下に赤が重なる
        double[][] tiers = side > 0 ? new double[][] {{0.62, 70, 160, 5.2, 2}, {0.78, 60, 176, 5.4, 0}, {0.93, 54, 186, 4.8, 2}}
                : new double[][] {{0.76, 186, 290, 5.2, 0}, {0.93, 180, 300, 4.8, 2}};
        for (double[] w : tiers) {
            ruffle(s, w[0], w[1], w[2], w[3], (int) w[4]);
        }
        strips(s, side > 0 ? new double[][] {{84, 0.55, 2, 0.8}, {128, 0.60, 0, 0.8}, {166, 0.5, 2, 0.9}}
                : new double[][] {{204, 0.62, 1, 0.75}, {246, 0.5, 2, 0.9}, {284, 0.6, 0, 0.8}}, side > 0 ? 5 : 8);
    }

    /** 裾の上に重なる、波打つ襞の1段。 */
    private static void ruffle(Sculpture s, double d, double from, double to, double tall, int land) {
        int across = (int) Math.round((to - from) / 9);
        Cloth cloth = new Cloth(2, across, false);
        for (int v = 0; v <= 2; v++) {
            double t = 1 - v / 2.0;
            for (int u = 0; u <= across; u++) {
                double a = from + (to - from) * u / across;
                double wave = Math.sin(u * 2.35 + land);
                double end = Math.sin(Math.PI * Math.min(1, Math.max(0.12, Math.min(u, across - u) / 3.0)) / 2);
                double[] at = fall(a, Math.min(1, d + 0.03 * Math.sin(u * 0.7)), 0.35 + (1.9 + 1.5 * wave) * t * end);
                at[1] = Math.max(0.25 + 0.2 * (wave + 1), at[1] - (tall * 0.75 + 0.6 * wave) * t * end + 0.6);
                cloth.set(v, u, at, 0.45 - 0.35 * wave * t);
            }
        }
        cloth.measure(0.5, 0);
        for (double[][] row : cloth.at) {
            for (double[] q : row) {
                q[0] = land;
                q[1] += 31 + d * 40;
            }
        }
        cloth.shell(s, STANDARD, land == 0 ? STANDARD : CRIMSON, 0.12, true);
    }

    /** 腰から垂れる、細く裂けた旗の切れ端。{@code 角度, 付け根の高さの割合, 国, 幅}。 */
    private static void strips(Sculpture s, double[][] rows, int seed) {
        Random random = new Random(seed);
        for (double[] w : rows) {
            int up = 5;
            double turn = (random.nextDouble() - 0.5) * 20;
            double curl = 1.5 + 1.8 * random.nextDouble();
            Cloth cloth = new Cloth(up, 2, false);
            for (int v = 0; v <= up; v++) {
                double t = 1 - (double) v / up;
                double d = 0.06 + (w[1] + 0.22) * t;
                double a = Math.toRadians(w[0] + turn * t * t);
                double[] c = fall(Math.toDegrees(a), Math.min(1, d), 0.7 + 1.6 * t);
                double half = w[3] * (0.75 + 0.45 * Math.sin(Math.PI * t)) * (1 - 0.70 * t * t);
                double twist = a + 0.6 * Math.sin(curl * t * 2.2);
                for (int u = 0; u <= 2; u++) {
                    double k = u - 1;
                    cloth.set(v, u, p(c[0] + Math.cos(twist) * half * k, c[1] - 0.5 * Math.abs(k) * t, c[2] - Math.sin(twist) * half * k),
                            0.35 + 0.25 * Math.sin(v * 1.4));
                }
            }
            cloth.measure(0.5, 6);
            for (double[][] row : cloth.at) {
                for (double[] q : row) {
                    q[0] = w[2];
                    q[1] += 23 + seed * 3;
                }
            }
            cloth.shell(s, STANDARD, STANDARD, 0.10, true);
        }
    }

    // ------------------------------------------------------------------ 金の衣

    /**
     * 上へたなびく金の衣の1枚。
     *
     * @param spine 通り道 {@code {x, y, z, 幅の半分, 面のひねり（度）}}。根元から先へ並べる
     * @param up    縦の段の数
     */
    private static void gauze(Sculpture s, double[][] spine, int up, double seed) {
        int across = 4;
        double[] keys = new double[spine.length];
        for (int i = 1; i < spine.length; i++) {
            keys[i] = keys[i - 1] + Sculpture.distance(p(spine[i][0], spine[i][1], spine[i][2]), p(spine[i - 1][0], spine[i - 1][1], spine[i - 1][2]));
        }
        double length = keys[spine.length - 1];
        double[][][] grid = new double[up + 1][across + 1][];
        double[][][] at = new double[up + 1][across + 1][];
        for (int v = 0; v <= up; v++) {
            double d = length * v / up;
            double[] c = spinePoint(spine, keys, d);
            double[] ahead = spinePoint(spine, keys, Math.min(length, d + 0.4));
            double[] behind = spinePoint(spine, keys, Math.max(0, d - 0.4));
            double[] f = Sculpture.normalize(p(ahead[0] - behind[0], ahead[1] - behind[1], ahead[2] - behind[2]));
            double[] flat = Sculpture.normalize(Sculpture.cross(f, p(0, 0, 1)));
            double[] deep = Sculpture.normalize(Sculpture.cross(flat, f));
            double turn = Math.toRadians(c[4] + 14 * Math.sin(d * 0.26 + seed));
            double[] side = plus(Sculpture.scale(flat, Math.cos(turn)), deep, Math.sin(turn));
            double[] out = Sculpture.normalize(Sculpture.cross(side, f));
            for (int u = 0; u <= across; u++) {
                double k = u * 2.0 / across - 1;
                double ripple = 0.55 * Math.sin(k * 3.6 + d * 0.33 + seed) + 0.45 * (1 - k * k);
                double half = c[3] * (1 + 0.10 * Math.sin(d * 0.55 + seed + k * 2));
                double[] point = plus(plus(p(c[0], c[1], c[2]), side, k * half), out, ripple * Math.min(1, c[3] / 2));
                grid[v][u] = point;
                at[v][u] = new double[] {Math.min((1 - Math.abs(k)) * half, length - d), k * half + Math.round(seed) * 30, d, d / length};
            }
        }
        s.shell(GAUZE, grid, new Sculpture.Weave(GAUZE, at), 0.10, false, true);
    }

    /** 通り道の途中の値を、滑らかに繋ぐ。 */
    private static double[] spinePoint(double[][] spine, double[] keys, double d) {
        int i = 0;
        while (i < keys.length - 2 && d > keys[i + 1]) {
            i++;
        }
        double t = (d - keys[i]) / (keys[i + 1] - keys[i]);
        double[] a = spine[Math.max(0, i - 1)];
        double[] b = spine[i];
        double[] c = spine[i + 1];
        double[] e = spine[Math.min(spine.length - 1, i + 2)];
        double[] r = new double[5];
        for (int k = 0; k < 5; k++) {
            r[k] = 0.5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - e[k]) * t * t
                    + (3 * b[k] - a[k] - 3 * c[k] + e[k]) * t * t * t);
        }
        return r;
    }

    /** 個体の右の衣。腰の後ろから外へ膨らみ、炎の舌のように細く尖って上へ抜ける。 */
    private static void goldRight(Sculpture s) {
        gauze(s, new double[][] {{3.0, 37.5, -11.0, 1.6, 10}, {-5.0, 38.0, -11.5, 2.8, 16}, {-13.0, 42.5, -12.0, 3.1, 10}, {-18.5, 51.0, -12.0, 2.7, -4},
                {-19.5, 60.0, -11.5, 2.2, -14}, {-16.8, 68.5, -11.0, 1.5, -20}, {-12.6, 75.0, -10.5, 0.25, -24}}, 12, 0.4);
        // 途中で裂けた端が、外へ跳ねる
        gauze(s, new double[][] {{-12.5, 41.0, -12.6, 1.0, 10}, {-18.0, 46.0, -13.0, 1.5, 0}, {-21.6, 53.0, -13.2, 1.1, -10}, {-23.4, 61.0, -13.0, 0.15, -16}}, 6, 1.9);
    }

    /** 個体の左の衣。いちばん長く、頭の上まで大きく回って、裂けた端が垂れる。 */
    private static void goldLeft(Sculpture s) {
        gauze(s, new double[][] {{-3.0, 37.0, -10.4, 1.4, -10}, {5.0, 37.8, -11.0, 2.7, -14}, {13.0, 42.5, -11.5, 3.0, -8}, {18.6, 51.0, -11.5, 2.7, 6},
                {19.2, 61.0, -11.0, 2.4, 14}, {15.0, 70.0, -10.4, 2.3, 18}, {7.0, 75.0, -9.8, 1.9, 22}, {-2.5, 74.6, -9.4, 0.5, 26}}, 15, 2.6);
        gauze(s, new double[][] {{13.5, 41.5, -12.2, 0.9, -10}, {19.5, 46.5, -12.6, 1.4, 0}, {22.8, 54.0, -12.6, 1.0, 10}, {23.6, 62.5, -12.2, 0.15, 16}}, 6, 3.7);
    }

    /** 内側で渦を巻く、短い2枚。 */
    private static void goldInner(Sculpture s) {
        gauze(s, new double[][] {{-2.0, 38.5, -9.6, 1.2, 10}, {-8.5, 43.0, -10.0, 2.2, 14}, {-13.2, 50.5, -10.2, 2.4, 6}, {-12.6, 58.0, -9.8, 2.1, -8},
                {-7.4, 61.4, -9.2, 1.5, -18}, {-3.0, 58.8, -8.8, 0.2, -26}}, 9, 4.4);
        gauze(s, new double[][] {{-11.0, 46.5, -10.8, 1.1, 8}, {-14.8, 54.5, -11.0, 1.9, -4}, {-13.6, 62.5, -10.6, 1.5, -14}, {-7.5, 68.0, -10.0, 0.15, -24}}, 6, 5.3);
    }

    // ------------------------------------------------------------------ 蜘蛛の胴と脚

    /** 腰の後ろに負う蜘蛛の胴。大小の瘤が寄り集まり、背から見ると虚ろな顔に見える。 */
    private static void abdomen(Sculpture s) {
        double[] c = vec(WeaverPose.ABDOMEN);
        lump(s, p(c[0], c[1], c[2] - 0.6), 5.4, 4.3, 4.4, 10, CHITIN);
        double[][] lumps = {{-2.3, 1.2, -3.9, 1.55}, {2.3, 1.2, -3.9, 1.55}, {0, -1.2, -4.6, 1.25}, {-1.7, -2.8, -3.9, 1.15}, {1.8, -2.7, -3.9, 1.2},
                {-3.6, -1.1, -3.4, 1.2}, {3.7, -1.0, -3.3, 1.2}, {0.1, -3.7, -3.4, 1.0}, {-3.1, -3.3, -2.8, 0.95}, {3.2, -3.3, -2.7, 0.95}, {0, 2.9, -3.6, 1.3}};
        for (int i = 0; i < lumps.length; i++) {
            double[] w = lumps[i];
            lump(s, p(c[0] + w[0], c[1] + w[1], c[2] + w[2]), w[3], w[3], w[3] * 0.85, 7, CHITIN);
        }
        for (int side = -1; side <= 1; side += 2) {
            // 眼窩のような輪と、中の艶のある瘤
            double[][] ring = new double[9][];
            for (int k = 0; k < 9; k++) {
                double a = 2 * Math.PI * k / 9;
                ring[k] = p(c[0] + side * 2.3 + Math.sin(a) * 1.35, c[1] + 1.2 + Math.cos(a) * 1.35, c[2] - 4.6);
            }
            s.loop(CHITIN, 4, 0.30, ring);
            lump(s, p(c[0] + side * 2.3, c[1] + 1.2, c[2] - 4.6), 1.0, 1.0, 0.8, 8, LACQUER);
            // 上へ反る棘
            s.tube(CHITIN, 5, new double[] {0.75, 0.62, 0.40, 0.02}, p(c[0] + side * 3.0, c[1] + 3.0, c[2] - 1.5), p(c[0] + side * 5.4, c[1] + 5.4, c[2] - 2.5),
                    p(c[0] + side * 6.8, c[1] + 9.0, c[2] - 2.6), p(c[0] + side * 6.2, c[1] + 13.0, c[2] - 1.6));
        }
        for (WeaverPose.Limb limb : WeaverPose.LIMBS) {
            double[] at = vec(limb.root());
            double[] out = Sculpture.normalize(Sculpture.subtract(vec(limb.elbow()), at));
            s.cone(CHITIN, 7, plus(at, out, -1.6), 1.45, plus(at, out, 0.9), 1.05);
        }
    }

    /** つぶれた球。 */
    private static void lump(Sculpture s, double[] c, double rx, double ry, double rz, int around, Finish finish) {
        int up = around > 8 ? 6 : 4;
        double[][][] grid = new double[up + 1][around][];
        for (int v = 0; v <= up; v++) {
            double b = Math.PI * (0.06 + 0.88 * v / up) - Math.PI / 2;
            for (int u = 0; u < around; u++) {
                double a = 2 * Math.PI * u / around;
                grid[v][u] = p(c[0] + Math.sin(a) * Math.cos(b) * rx, c[1] + Math.sin(b) * ry, c[2] + Math.cos(a) * Math.cos(b) * rz);
            }
        }
        s.shell(finish, grid, 0.4, true, false);
    }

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

    /** 付け根から膝まで。細い筒の途中に節があり、膝は小さく尖る。 */
    private static void upper(Sculpture s, int index, double length) {
        double[] cuts = {0, 0.34, 0.46, 0.50, 0.90, 1.0};
        double[] bow = {0, 0.55, 0.60, 0.58, 0.15, 0};
        double[] thick = {0.84, 0.66, 0.66, 0.86, 0.66, 0.80};
        double heavy = 0.96 + 0.06 * Math.sin(index * 2.3 + 1);
        path(s, CHITIN, 5, length, cuts, bow, thick, heavy, 0.90);
        s.hull(CHITIN, p(-0.6, -length + 0.9, 0), p(0.5, -length + 1.4, 0.55), p(0.5, -length + 1.4, -0.55), p(0.75, -length - 0.2, 0.55),
                p(0.75, -length - 0.2, -0.55), p(-0.4, -length - 0.7, 0), p(1.75, -length - 0.9, 0));
        s.cone(CHITIN, 4, p(0.5, -length * 0.91, 0), 0.30, p(1.45, -length * 0.90 + 0.7, 0), 0.01);
        for (int i = 0; i < 2; i++) {
            double t = 0.58 + 0.16 * i;
            double x = along(cuts, t, k -> bow[k]) + 0.5;
            s.cone(CHITIN, 4, p(x - 0.1, -length * t, 0), 0.18, p(x + 0.65, -length * t - 0.45, 0), 0.01);
        }
    }

    /** 膝から先。鎌のように反って細くなり、内側に細かい歯が並ぶ。道具は持たない。 */
    private static void lower(Sculpture s, int index, double length) {
        double[] cuts = {0, 0.05, 0.20, 0.42, 0.65, 0.85, 1.0};
        double[] bow = {0, 0.45, 1.75, 2.75, 2.45, 1.35, 0};
        double[] thick = {0.78, 0.86, 0.84, 0.68, 0.48, 0.27, 0.02};
        double heavy = 0.96 + 0.05 * Math.sin(index * 1.7);
        path(s, CHITIN, 5, length, cuts, bow, thick, heavy, 0.72);
        s.cone(CHITIN, 4, p(0.7, -1.1, 0), 0.30, p(1.85, 0.3, 0), 0.01);
        for (int i = 0; i < 4; i++) {
            double t = 0.47 + 0.10 * i;
            double x = along(cuts, t, k -> bow[k]) - along(cuts, t, k -> thick[k]) * heavy * 0.80;
            double tall = 0.78 - 0.09 * i;
            s.cone(CHITIN, 3, p(x + 0.15, -length * t + 0.15, 0), 0.21 - 0.012 * i, p(x - tall, -length * t - 0.55, 0), 0.01);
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
}
