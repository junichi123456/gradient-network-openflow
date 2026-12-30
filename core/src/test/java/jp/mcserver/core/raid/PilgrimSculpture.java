package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Regalia.bump;
import static jp.mcserver.core.raid.Sculpture.p;
import static jp.mcserver.core.raid.Sculpture.Finish.BRASS;
import static jp.mcserver.core.raid.Sculpture.Finish.BROCADE;
import static jp.mcserver.core.raid.Sculpture.Finish.GEM;
import static jp.mcserver.core.raid.Sculpture.Finish.GILT;
import static jp.mcserver.core.raid.Sculpture.Finish.HAIR;
import static jp.mcserver.core.raid.Sculpture.Finish.JADE;
import static jp.mcserver.core.raid.Sculpture.Finish.LEATHER;
import static jp.mcserver.core.raid.Sculpture.Finish.PALE;
import static jp.mcserver.core.raid.Sculpture.Finish.ROBE;
import static jp.mcserver.core.raid.Sculpture.Finish.SHADED;
import static jp.mcserver.core.raid.Sculpture.Finish.SILK;
import static jp.mcserver.core.raid.Sculpture.Finish.STAVE;
import static jp.mcserver.core.raid.Sculpture.Finish.WICKER;

import java.util.Map;
import java.util.Random;
import jp.mcserver.core.raid.Sculpture.Finish;
import jp.mcserver.core.raid.Sculpture.Weave;

/**
 * 不帰の巡礼者の彫刻（`raid_species.md` §4）。
 *
 * <p>広い編笠、金刺繍の黒い羽織、翡翠色の裏地、鈴を鈴なりに吊るした杖。
 *
 * <p>衣は<b>個体の足元を原点とした座標</b>（1ブロック16単位、+Z が正面、+X が個体の左）で
 * まとめて書き、部位ごとの立ち姿の位置を打ち消して収める。こうすると、肩から裾まで
 * 別々の部位に分かれた布が、立ち姿でぴたりと繋がる。
 */
final class PilgrimSculpture {

    private PilgrimSculpture() {
    }

    private static final Map<String, Skeleton.Mat4> STANCE = PilgrimDefinition.stance();

    static Sculpture of(String part) {
        return KnightSculpture.build(s -> {
            if (!part.endsWith("前腕")) {
                s.lean();
            }
            switch (part) {
                case "頭" -> head(s);
                case "編笠" -> hat(s);
                case "右前腕" -> forearm(s, true);
                case "左前腕" -> s.mirrored(() -> forearm(s, false));
                case "右すね", "左すね" -> boot(s);
                case "鈴杖" -> staff(s);
                case "鈴1" -> bells(s, 3, 0.75, 7, 0.96, 1);
                case "鈴2" -> bells(s, 5, 1.35, 12, 1.02, 2);
                case "鈴3" -> bells(s, 6, 1.85, 18, 1.06, 3);
                case "鈴4" -> bells(s, 6, 2.05, 30, 1.06, 4);
                default -> s.within(STANCE.get(part), () -> garment(s, part));
            }
        });
    }

    private static void garment(Sculpture s, String part) {
        switch (part) {
            case "胴" -> torso(s);
            case "右袖" -> sleeve(s, true);
            case "左袖" -> sleeve(s, false);
            case "右身頃" -> coatRight(s);
            case "左身頃" -> coatLeft(s);
            case "背身頃" -> coatBack(s);
            case "裳" -> skirt(s);
            default -> throw new IllegalArgumentException("彫刻の無い部位である: " + part);
        }
    }

    /** 1単位あたりの画素数。 */
    static int density(String part) {
        return switch (part) {
            case "頭" -> 12;
            case "胴", "編笠", "右身頃" -> 14;
            case "鈴1", "鈴2", "鈴3", "鈴4" -> 11;
            default -> 13;
        };
    }

    // ------------------------------------------------------------------ 布

    /** 襞の形。丸く膨らんだ山と、細く折れた谷。谷で 0、山で 1。 */
    static double pleat(double angle) {
        return Math.pow(Math.abs(Math.sin(angle)), 0.72);
    }

    /** 布1枚。表の点と、襞の深さ・布の上の位置を持つ。 */
    static final class Cloth {
        final double[][][] grid;
        final double[][][] at;
        final int rows;
        final int columns;
        private final boolean closed;

        Cloth(int up, int across, boolean closed) {
            this.rows = up + 1;
            this.columns = closed ? across : across + 1;
            this.closed = closed;
            grid = new double[rows][columns][];
            at = new double[rows][closed ? across + 1 : columns][4];
        }

        void set(int v, int u, double[] point, double hollow) {
            grid[v][u] = point;
            at[v][u][3] = Math.max(0, Math.min(1, hollow));
            if (closed && u == 0) {
                at[v][columns][3] = at[v][0][3];
            }
        }

        /**
         * 点どうしの距離から、布の上の位置を決める。
         *
         * @param zero 横の 0 を置く場所（0 で左端、1 で右端）
         * @param low  いちばん下の段の、裾からの高さ
         */
        Cloth measure(double zero, double low) {
            int last = at[0].length - 1;
            for (int v = 0; v < rows; v++) {
                for (int u = 1; u <= last; u++) {
                    at[v][u][1] = at[v][u - 1][1] + Sculpture.distance(grid[v][u - 1], grid[v][u % columns]);
                }
                double start = at[v][last][1] * zero;
                for (int u = 0; u <= last; u++) {
                    at[v][u][1] -= start;
                    at[v][u][2] = v == 0 ? low : at[v - 1][u][2]
                            + Sculpture.distance(grid[v - 1][u % columns], grid[v][u % columns]);
                }
            }
            return this;
        }

        Embroidery pattern() {
            double left = 0;
            double right = 0;
            double top = 0;
            for (double[][] row : at) {
                left = Math.min(left, row[0][1]);
                right = Math.max(right, row[row.length - 1][1]);
                for (double[] q : row) {
                    top = Math.max(top, q[2]);
                }
            }
            Embroidery sheet = new Embroidery(left - 0.1, right + 0.1, top + 0.1);
            for (double[][] row : at) {
                for (double[] q : row) {
                    q[0] = sheet.id();
                }
            }
            return sheet;
        }

        Cloth on(Embroidery sheet) {
            for (double[][] row : at) {
                for (double[] q : row) {
                    q[0] = sheet.id();
                }
            }
            return this;
        }

        /**
         * 正面から見た点の並びを、布の上の位置の並びへ直す。
         *
         * @param pixels 共有された絵の中の位置（横・縦の画素）の並び
         */
        double[] front(double... pixels) {
            double[] found = new double[pixels.length];
            for (int i = 0; i < pixels.length; i += 2) {
                double x = (pixels[i] - 470) / 22.7;
                double y = (1215 - pixels[i + 1]) / 22.7;
                double best = Double.MAX_VALUE;
                for (int v = 0; v + 1 < rows; v++) {
                    for (int u = 0; u + 1 < columns; u++) {
                        double[] a = grid[v][u];
                        double[] b = grid[v][u + 1];
                        double[] c = grid[v + 1][u];
                        // 正面を向くマスだけを相手にし、マスの中は面に沿って補う
                        double e = b[0] - a[0];
                        double f = c[0] - a[0];
                        double g = b[1] - a[1];
                        double h = c[1] - a[1];
                        double det = e * h - f * g;
                        if (det < 1e-3) {
                            continue;
                        }
                        double m = ((x - a[0]) * h - (y - a[1]) * f) / det;
                        double n = ((y - a[1]) * e - (x - a[0]) * g) / det;
                        double mm = Math.max(-0.1, Math.min(1.1, m));
                        double nn = Math.max(-0.1, Math.min(1.1, n));
                        double miss = Math.hypot(m - mm, n - nn) - a[2] * 0.002;
                        if (miss < best) {
                            best = miss;
                            for (int k = 0; k < 2; k++) {
                                found[i + k] = at[v][u][k + 1] + (at[v][u + 1][k + 1] - at[v][u][k + 1]) * mm
                                        + (at[v + 1][u][k + 1] - at[v][u][k + 1]) * nn;
                            }
                        }
                    }
                }
            }
            return found;
        }

        /** 正面から見て真上に当たる向きの、布の上での傾き（度）。 */
        double upright(double px, double py) {
            double[] q = front(px, py + 14, px, py - 14);
            return Math.toDegrees(Math.atan2(q[3] - q[1], q[2] - q[0])) - 90;
        }

        /** 布の上のその位置で、真上に当たる向きの傾き（度）。背中のように正面から見えない所で使う。 */
        double leaning(double x, double y) {
            double best = Double.MAX_VALUE;
            double angle = 0;
            for (int v = 0; v + 1 < rows; v++) {
                for (int u = 0; u + 1 < columns; u++) {
                    double miss = Math.hypot(at[v][u][1] - x, at[v][u][2] - y);
                    if (miss < best) {
                        best = miss;
                        double wide = at[v + 1][u][1] - at[v][u][1];
                        double tall = at[v + 1][u][2] - at[v][u][2];
                        angle = -Math.toDegrees(Math.atan2(wide, tall));
                    }
                }
            }
            return angle;
        }

        void shell(Sculpture s, Finish finish, Finish lining, double thick, boolean back) {
            s.shell(finish, grid, new Weave(lining, at), thick, closed, back);
        }
    }

    // ------------------------------------------------------------------ 羽織

    /** 羽織の輪郭。{@code 高さ, 横の半径, 前の半径, 後ろの半径} を首から裾へ並べる。 */
    private static final double[][] COAT = {
            {40.9, 2.5, 1.9, 2.6}, {40.0, 4.0, 3.2, 3.3}, {38.7, 5.6, 4.3, 3.8}, {36.4, 6.3, 5.2, 4.2},
            {32.0, 6.8, 5.6, 4.6}, {26.5, 8.0, 6.2, 5.8}, {18.8, 10.6, 7.9, 8.6}, {11.0, 14.0, 9.8, 12.2},
            {3.4, 17.6, 12.2, 16.4}, {0.6, 19.0, 13.2, 18.4}};
    private static final double[] COAT_AT = {0, 0.035, 0.08, 0.14, 0.25, 0.40, 0.60, 0.80, 1.0, 1.075};

    static double along(double[] at, double d, java.util.function.IntToDoubleFunction value) {
        int i = 0;
        while (i < at.length - 2 && d > at[i + 1]) {
            i++;
        }
        double t = (d - at[i]) / (at[i + 1] - at[i]);
        double b = value.applyAsDouble(i);
        double c = value.applyAsDouble(i + 1);
        double before = i > 0 ? (b - value.applyAsDouble(i - 1)) / (at[i] - at[i - 1]) : (c - b) / (at[i + 1] - at[i]);
        double after = i + 2 < at.length ? (value.applyAsDouble(i + 2) - c) / (at[i + 2] - at[i + 1])
                : (c - b) / (at[i + 1] - at[i]);
        double here = (c - b) / (at[i + 1] - at[i]);
        double wide = at[i + 1] - at[i];
        double m0 = before * here <= 0 ? 0 : 2 * before * here / (before + here) * wide;
        double m1 = after * here <= 0 ? 0 : 2 * after * here / (after + here) * wide;
        double t2 = t * t;
        double t3 = t2 * t;
        return b * (2 * t3 - 3 * t2 + 1) + m0 * (t3 - 2 * t2 + t) + c * (3 * t2 - 2 * t3) + m1 * (t3 - t2);
    }

    /** 襞の大きさ。正面の刺繍のある所は浅く、脇と後ろは深い。 */
    private static double depth(double a, double d) {
        double calm = Math.max(0, 1 - Math.pow((a + 34) / 34, 4));
        double still = Math.exp(-Math.pow((Math.abs(a) - 180) / 20, 2));
        return (0.14 + 2.9 * Math.pow(Math.max(0, d - 0.08), 1.25)) * (1 - 0.42 * calm) * (1 - 0.45 * still);
    }

    private static double fold(double a, double d) {
        double r = Math.toRadians(a);
        return pleat(r * 8.4 + 0.55 * Math.sin(d * 4.2 + r * 1.7) + 0.35 * Math.sin(r * 3.1) + 0.4);
    }

    /**
     * 羽織の1点。
     *
     * @param a    角度（度）。0 が正面、90 が個体の左
     * @param d    首（0）から裾（1）までの割合
     * @param lift 外へずらす量
     */
    private static double[] coat(double a, double d, double lift) {
        double r = Math.toRadians(a);
        double sin = Math.sin(r);
        double cos = Math.cos(r);
        double y = along(COAT_AT, d, i -> COAT[i][0]);
        double wide = along(COAT_AT, d, i -> COAT[i][1]) * (sin < 0 ? 1 + 0.10 * d : 1 - 0.06 * d);
        double deep = along(COAT_AT, d, i -> COAT[i][cos > 0 ? 2 : 3]);
        double out = (fold(a, d) - 0.62) * depth(a, d) + lift;
        return p(sin * (wide + out), y, cos * (deep + out) - 0.25);
    }

    private static double hollow(double a, double d) {
        return Math.pow(1 - fold(a, d), 1.25) * Math.min(1, 0.25 + depth(a, d) / 0.9);
    }

    /** 前の合わせ目の横の位置。右の身頃は胸の中央を縦に通り、左は外へ大きく開く。 */
    private static final double[] EDGE_AT = {0, 0.08, 0.25, 0.40, 0.60, 0.80, 1.0, 1.075};
    private static final double[] EDGE_RIGHT = {-1.8, -2.2, -1.3, -1.4, -1.9, -3.0, -4.4, -4.9};
    private static final double[] EDGE_LEFT = {1.8, 2.3, 3.0, 4.7, 7.3, 10.0, 12.0, 12.6};

    private static double edge(double d, double[] at) {
        double x = along(EDGE_AT, d, i -> at[i]);
        double wide = along(COAT_AT, d, i -> COAT[i][1]) * (x < 0 ? 1 + 0.10 * d : 1 - 0.06 * d);
        return Math.toDegrees(Math.asin(Math.max(-0.95, Math.min(0.95, x / wide))));
    }

    /** 段の刻み。肩の丸みは細かく取る。 */
    private static double[] rows(int up, double from, double to) {
        double[] d = new double[up + 1];
        for (int v = 0; v <= up; v++) {
            double t = 1 - (double) v / up;
            d[v] = from + (to - from) * (0.55 * t + 0.45 * t * t);
        }
        return d;
    }

    private static void coatRight(Sculpture s) {
        int across = 26;
        double[] d = rows(19, 0, 1);
        Cloth cloth = new Cloth(19, across, false);
        for (int v = 0; v < d.length; v++) {
            double front = edge(d[v], EDGE_RIGHT);
            for (int u = 0; u <= across; u++) {
                double t = (double) u / across;
                double a = -114 + (front + 114) * t;
                cloth.set(v, u, coat(a, d[v], 0), hollow(a, d[v]));
            }
        }
        cloth.measure(1, 0);
        double tall = cloth.at[19][across][2];
        double band = Embroidery.BAND;
        Embroidery sheet = cloth.pattern();
        sheet.band(-40, -band - 0.15, 0.25);
        sheet.post(-band - 0.10, 0.25, tall);
        sheet.laurel(1.25, cloth.front(378, 560, 390, 520, 386, 470, 378, 412));
        sheet.snake(0.62, cloth.front(362, 690, 384, 664, 378, 634, 356, 612, 366, 584, 390, 590));
        sheet.laurel(1.25, cloth.front(300, 850, 346, 818, 374, 764, 382, 704));
        double[] foot = cloth.front(342, 784);
        sheet.column(foot[0], foot[1], cloth.upright(342, 740), 4.7);
        double[] wreath = cloth.front(318, 908);
        sheet.wreath(wreath[0], wreath[1], cloth.upright(318, 908), 1.90);
        sheet.snake(0.62, cloth.front(246, 1012, 266, 984, 288, 986, 284, 1016, 304, 1032, 328, 1008, 322, 980));
        sheet.laurel(1.30, cloth.front(238, 1088, 262, 1048, 280, 1010, 284, 976));
        sheet.laurel(1.25, cloth.front(250, 1092, 290, 1072, 328, 1058));
        sheet.laurel(1.30, cloth.front(196, 1086, 204, 1020, 216, 960, 246, 906));
        sheet.laurel(1.15, cloth.front(376, 350, 340, 358, 300, 380));
        sheet.laurel(1.30, cloth.front(120, 1100, 136, 1030, 150, 960));
        cloth.shell(s, ROBE, JADE, 0.20, true);
        lining(s, -100, -15, 0.95, 1.035, 20, -0.55);
        shreds(s, -112, -56, 8, 11);
    }

    private static void coatLeft(Sculpture s) {
        int across = 20;
        double[] d = rows(20, 0, 1);
        Cloth cloth = new Cloth(20, across, false);
        for (int v = 0; v < d.length; v++) {
            double front = edge(d[v], EDGE_LEFT);
            for (int u = 0; u <= across; u++) {
                double a = front + (114 - front) * u / across;
                cloth.set(v, u, coat(a, d[v], 0), hollow(a, d[v]));
            }
        }
        cloth.measure(0, 0);
        double tall = cloth.at[20][0][2];
        Embroidery sheet = cloth.pattern();
        double band = Embroidery.BAND;
        sheet.band(band + 0.15, 40, 0.25);
        sheet.post(0.10, 0.25, tall);
        sheet.laurel(1.25, band + 1.9, 4, band + 1.4, 9, band + 2.2, 14, band + 1.5, 20);
        sheet.laurel(1.25, band + 7.0, 3.5, band + 6.0, 8, band + 6.8, 13);
        sheet.snake(0.60, band + 4.4, 3.6, band + 3.2, 5.4, band + 4.9, 7.4, band + 3.6, 9.6, band + 4.6, 11.4);
        sheet.column(band + 11.5, 4.0, 0, 5.2);
        sheet.laurel(1.1, band + 1.0, 33, band + 1.6, 36.5, band + 3.6, 38.6);
        cloth.shell(s, ROBE, JADE, 0.20, true);
        lining(s, 62, 104, 0.95, 1.035, 12, -0.55);
        shreds(s, 60, 112, 8, 23);
    }

    private static void coatBack(Sculpture s) {
        int across = 32;
        double[] d = rows(16, 0, 1);
        Cloth cloth = new Cloth(16, across, false);
        for (int v = 0; v < d.length; v++) {
            for (int u = 0; u <= across; u++) {
                double a = 98 + 164.0 * u / across;
                cloth.set(v, u, coat(a, d[v], -0.28), hollow(a, d[v]));
            }
        }
        cloth.measure(0.5, 0);
        Embroidery sheet = cloth.pattern();
        sheet.band(-40, 40, 0.25);
        sheet.wreath(0, 24.5, 0, 3.7);
        sheet.snake(0.85, -4.4, 12.2, -2.0, 10.4, 0.2, 12.4, -1.6, 14.8, 1.2, 16.6, 0.0, 19.0);
        for (int side = -1; side <= 1; side += 2) {
            sheet.column(side * 7.2, 5.0, cloth.leaning(side * 7.2, 9.0), 9.0);
            sheet.laurel(1.7, side * 0.8, 4.0, side * 3.6, 6.0, side * 4.6, 10.5, side * 4.2, 16.0);
            sheet.laurel(1.7, side * 12.6, 3.6, side * 11.2, 9.0, side * 11.0, 15.0, side * 8.6, 20.5);
            sheet.laurel(1.5, side * 1.4, 31.0, side * 3.6, 32.4, side * 5.4, 35.0);
            sheet.laurel(1.6, side * 19.5, 3.6, side * 18.0, 8.0, side * 16.6, 13.0);
        }
        cloth.shell(s, ROBE, JADE, 0.20, true);
        lining(s, 104, 256, 0.95, 1.035, 32, -0.8);
        shreds(s, 100, 260, 20, 37);
    }

    /** 裾の下からのぞく、翡翠色の裏地。 */
    private static void lining(Sculpture s, double from, double to, double top, double bottom,
                               int across, double lift) {
        Cloth cloth = new Cloth(3, across, false);
        for (int v = 0; v <= 3; v++) {
            for (int u = 0; u <= across; u++) {
                double a = from + (to - from) * u / across;
                double ragged = 0.012 * Math.sin(u * 0.62 + from) + 0.008 * Math.sin(u * 1.13);
                double d = bottom + (v == 0 ? ragged : 0) + (top - bottom) * v / 3.0;
                cloth.set(v, u, coat(a, d, lift), 0.70 - 0.60 * hollow(a, d));
            }
        }
        cloth.measure(0, 0.1);
        cloth.shell(s, JADE, JADE, 0.14, true);
    }

    /** 霧へ溶けていく、裾の裂け目。羽織の裾から細い切れ端が何本も流れる。 */
    private static void shreds(Sculpture s, double from, double to, int count, int seed) {
        Random random = new Random(seed);
        Embroidery plain = new Embroidery(0, 0.1, 0.1);
        for (int i = 0; i < count; i++) {
            double a = from + (to - from) * (i + 0.5) / count;
            double half = (to - from) / count * (0.36 + 0.30 * random.nextDouble());
            double bottom = 1.035 + 0.045 * random.nextDouble();
            double drift = (random.nextDouble() - 0.5) * 7;
            double lift = -0.12 + 0.25 * random.nextDouble();
            Cloth cloth = new Cloth(4, 3, false);
            for (int v = 0; v <= 4; v++) {
                double t = 1 - v / 4.0;
                double d = 0.985 + (bottom - 0.985) * t;
                for (int u = 0; u <= 3; u++) {
                    double w = u / 1.5 - 1;
                    double point = half * (1 - 0.70 * t * t);
                    double angle = a + w * point + drift * t * t;
                    double[] q = coat(angle, d - (v == 0 ? 0.02 * Math.abs(w) + 0.012 * (u % 2) : 0), lift);
                    cloth.set(v, u, q, 0.35 * t);
                }
            }
            // 裾からの高さを負にして、先のほうへ穴を開ける
            cloth.measure(0, -2.6).on(plain);
            for (double[][] row : cloth.at) {
                for (double[] q : row) {
                    q[1] += seed * 7 + i * 13;
                    q[2] -= 0.6;
                }
            }
            cloth.shell(s, ROBE, ROBE, 0.12, true);
        }
    }

    // ------------------------------------------------------------------ 袖

    /** 右の袖口。手首から時計回りに一周する。{@code x, y, z} の並び。 */
    private static final double[][] CUFF_RIGHT = {{-10.7, 38.1, 7.6}, {-9.0, 35.6, 7.9}, {-8.2, 31.0, 7.3},
            {-8.6, 26.0, 7.4}, {-10.4, 20.0, 7.6}, {-12.4, 14.4, 6.6}, {-15.2, 9.6, 3.6}, {-16.9, 13.2, 0.8},
            {-15.7, 20.0, -0.4}, {-14.3, 27.0, 0.6}, {-12.9, 33.0, 3.0}, {-11.8, 36.9, 5.9}};
    private static final double[][] CUFF_LEFT = {{8.6, 28.7, 5.2}, {7.0, 26.8, 5.9}, {6.6, 23.0, 5.7},
            {7.6, 17.6, 4.6}, {9.6, 12.0, 2.4}, {12.4, 7.6, -0.6}, {14.2, 12.0, -2.8}, {13.4, 18.6, -1.8},
            {13.3, 24.4, 0.6}, {12.7, 28.0, 2.6}, {10.6, 29.2, 4.3}};
    private static final double[][] HOLE = {{3.4, 39.7, -0.2}, {4.0, 38.4, 1.8}, {4.5, 35.5, 2.7}, {4.8, 31.0, 3.0},
            {5.0, 27.5, 2.6}, {5.2, 25.5, 0}, {5.0, 28.0, -2.8}, {4.7, 33.0, -3.0}, {4.1, 37.6, -2.2}};

    /** 閉じた輪を滑らかに繋ぎ、{@code count} 点に割る。最初の点から始まる。 */
    static double[][] ring(double[][] points, int count, double mirror) {
        int n = points.length;
        int fine = 24;
        double[][] dense = new double[n * fine + 1][];
        double[] length = new double[dense.length];
        for (int i = 0; i < dense.length; i++) {
            int k = i / fine % n;
            double t = (i % fine) / (double) fine;
            double[] q = new double[3];
            for (int c = 0; c < 3; c++) {
                double a = points[(k + n - 1) % n][c];
                double b = points[k][c];
                double e = points[(k + 1) % n][c];
                double f = points[(k + 2) % n][c];
                q[c] = 0.5 * (2 * b + (e - a) * t + (2 * a - 5 * b + 4 * e - f) * t * t
                        + (3 * b - a - 3 * e + f) * t * t * t);
            }
            q[0] *= mirror;
            dense[i] = q;
            length[i] = i == 0 ? 0 : length[i - 1] + Sculpture.distance(dense[i - 1], q);
        }
        double[][] ring = new double[count][];
        int j = 0;
        for (int i = 0; i < count; i++) {
            double want = length[length.length - 1] * i / count;
            while (length[j + 1] < want) {
                j++;
            }
            double t = (want - length[j]) / Math.max(1e-9, length[j + 1] - length[j]);
            ring[i] = p(dense[j][0] + (dense[j + 1][0] - dense[j][0]) * t,
                    dense[j][1] + (dense[j + 1][1] - dense[j][1]) * t,
                    dense[j][2] + (dense[j + 1][2] - dense[j][2]) * t);
        }
        return ring;
    }

    private static void sleeve(Sculpture s, boolean right) {
        int around = 40;
        int up = 9;
        double[][] cuff = ring(right ? CUFF_RIGHT : CUFF_LEFT, around, 1);
        double[][] hole = ring(HOLE, around, right ? -1 : 1);
        // 布の上の位置の 0 を、正面から見える側の中ほどに置く。継ぎ目は背中側へ回る
        int start = around * 3 / 4;
        double[][][] raw = new double[up + 1][around][];
        double[][] hollow = new double[up + 1][around];
        for (int v = 0; v <= up; v++) {
            double t = Math.pow((double) v / up, 0.92);
            double ease = t * t * (3 - 2 * t);
            double k = 0.45 * t + 0.55 * ease;
            for (int u = 0; u < around; u++) {
                int i = (u + start) % around;
                double turn = 2 * Math.PI * i / around;
                double low = 0.5 - 0.5 * Math.cos(turn);
                double sag = Math.sin(Math.PI * t);
                double wave = pleat(turn * 5.5 + 1.1 * Math.sin(turn * 2 + 1) + 0.5 * Math.sin(turn * 5) + t * 1.8);
                double size = (0.45 + 1.65 * low) * (1 - 0.45 * t);
                double[] q = new double[3];
                for (int axis = 0; axis < 3; axis++) {
                    q[axis] = cuff[i][axis] * (1 - k) + hole[i][axis] * k;
                }
                double cx = right ? -12.0 * (1 - k) - 5.6 * k : 11.0 * (1 - k) + 5.6 * k;
                double cy = (right ? 24 : 20) * (1 - k) + 32 * k;
                double cz = (right ? 3.6 : 2.0) * (1 - k);
                double[] out = Sculpture.normalize(p(q[0] - cx, (q[1] - cy) * 0.35, q[2] - cz));
                double push = (wave - 0.62) * size * (v == 0 ? 0.75 : 1);
                raw[v][u] = p(q[0] + out[0] * push, q[1] + out[1] * push - sag * (0.9 + 2.4 * low),
                        q[2] + out[2] * push);
                hollow[v][u] = Math.pow(1 - wave, 1.25) * Math.min(1, size * 1.3);
            }
        }
        // 表が外を向く回り方へ揃える
        boolean flip = outwardness(raw) < 0;
        Cloth cloth = new Cloth(up, around, true);
        for (int v = 0; v <= up; v++) {
            for (int u = 0; u < around; u++) {
                int i = flip ? around - 1 - u : u;
                cloth.set(v, u, raw[v][i], hollow[v][i]);
            }
        }
        cloth.measure(0.5, 0);
        Embroidery sheet = cloth.pattern();
        sheet.band(-60, 60, 0.25);
        if (right) {
            sheet.laurel(1.15, cloth.front(290, 392, 316, 378, 342, 362));
            sheet.laurel(1.15, cloth.front(300, 640, 312, 580, 322, 520, 330, 460));
        } else {
            double[] wreath = cloth.front(622, 506);
            sheet.wreath(wreath[0], wreath[1], cloth.upright(622, 506), 1.55);
            sheet.laurel(1.2, cloth.front(602, 464, 596, 430, 584, 392));
        }
        cloth.shell(s, ROBE, JADE, 0.20, true);
    }

    static double outwardness(double[][][] grid) {
        double sum = 0;
        int n = grid[0].length;
        int v = grid.length / 2;
        double[] c = p(0, 0, 0);
        for (double[] q : grid[v]) {
            for (int i = 0; i < 3; i++) {
                c[i] += q[i] / n;
            }
        }
        for (int u = 0; u < n; u++) {
            double[] normal = Sculpture.cross(Sculpture.subtract(grid[v][(u + 1) % n], grid[v][u]),
                    Sculpture.subtract(grid[v + 1][u], grid[v][u]));
            sum += Sculpture.dot(normal, Sculpture.subtract(grid[v][u], c));
        }
        return sum;
    }

    // ------------------------------------------------------------------ 胸と合わせ

    /** 胸の面の前後の位置。鎖骨・胸筋・みぞおちの起伏を持つ。 */
    private static double chest(double x, double y) {
        double side = Math.abs(x);
        double taper = 1 - 0.035 * Math.max(0, 35.5 - y);
        double z = 3.05 * taper * Math.pow(Math.max(0, 1 - Math.pow(side / 5.5, 2.4)), 0.55);
        z -= 0.42 * Math.max(0, y - 37.2);
        z += 0.62 * bump(side - 1.95, 1.75, y - 35.3, 1.50);
        z -= 0.34 * bump(side, 0.34, y - 35.2, 2.3);
        z += 0.30 * bump(side - 1.9, 1.7, y - 38.35 - 0.10 * side, 0.26);
        z -= 0.34 * bump(side, 0.50, y - 38.55, 0.42);
        z -= 0.16 * bump(side - 1.6, 1.2, y - 37.6, 0.36);
        return z;
    }

    private static double chestHollow(double x, double y) {
        double side = Math.abs(x);
        return 0.55 * bump(side, 0.24, y - 35.0, 2.1) + 0.42 * bump(side - 1.6, 1.2, y - 37.65, 0.34)
                + 0.60 * bump(side, 0.42, y - 38.6, 0.36) + 0.62 * bump(side - 1.9, 1.5, y - 33.55, 0.30)
                + 0.30 * Math.max(0, (side - 3.0) / 1.6);
    }

    private static void torso(Sculpture s) {
        // 首。顎の影へ入るほど暗い
        double[][][] neck = new double[5][18][];
        double[][][] neckAt = new double[5][19][];
        for (int v = 0; v < 5; v++) {
            double t = v / 4.0;
            for (int u = 0; u <= 18; u++) {
                double a = 2 * Math.PI * u / 18;
                double r = 1.50 - 0.08 * t + 0.10 * Math.exp(-Math.pow((Math.abs(Math.sin(a / 2 + 0.0)) - 0.42) / 0.12, 2)) * (1 - t);
                neckAt[v][u] = new double[] {0, 0, 0, 0.20 * t + 0.12 * Math.abs(Math.sin(a))};
                if (u < 18) {
                    neck[v][u] = p(Math.sin(a) * r, 38.0 + 3.4 * t, Math.cos(a) * r + 0.15 + 0.45 * t);
                }
            }
        }
        s.shell(PALE, neck, new Weave(PALE, neckAt), 0.3, true, false);
        // 胸
        int across = 18;
        int up = 14;
        Cloth skin = new Cloth(up, across, false);
        for (int v = 0; v <= up; v++) {
            double y = 31.4 + 7.6 * v / up;
            for (int u = 0; u <= across; u++) {
                double x = -4.4 + 8.8 * u / across;
                skin.set(v, u, p(x, y, chest(x, y)), chestHollow(x, y));
            }
        }
        skin.measure(0.5, 0);
        skin.shell(s, PALE, PALE, 0.3, false);
        // 背と脇の芯。前から向こうが透けない
        s.cone(SILK, 12, p(0, 29, -0.6), 3.0, p(0, 37.5, -0.9), 2.9);
        lapel(s, true);
        lapel(s, false);
        sash(s);
        necklaces(s);
        mantle(s);
    }

    /** 合わせの着物の片側。胸を斜めに横切る縁から脇へ、襞を寄せて巻く。 */
    private static void lapel(Sculpture s, boolean right) {
        int across = 13;
        int up = 10;
        Cloth cloth = new Cloth(up, across, false);
        for (int v = 0; v <= up; v++) {
            double y = 30.6 + 8.6 * v / up;
            // 右の襟は首の右から左の脇へ下り、左の襟はその下に隠れる
            double lip = right ? -2.35 + 0.78 * Math.max(0, 39.1 - y)
                    : 3.55 - 1.3 * Math.max(0, (38.0 - y) / 7.0);
            lip = Math.min(4.3, lip);
            for (int u = 0; u <= across; u++) {
                double t = (double) u / across;
                double x = right ? -5.4 + (lip + 5.4) * t : lip + (5.4 - lip) * t;
                double off = right ? lip - x : x - lip;
                double crease = pleat(off * 1.55 + 0.35 * Math.sin(y * 0.9));
                double roll = 0.30 * Math.exp(-off * 2.6);
                double z = chest(Math.max(-5.2, Math.min(5.2, x)), y) + (right ? 0.62 : 0.34)
                        + 0.24 * crease + roll;
                cloth.set(v, u, p(x, y, z), 0.9 * Math.pow(1 - crease, 1.3));
            }
        }
        cloth.measure(right ? 1 : 0, 0);
        cloth.shell(s, SILK, SILK, 0.22, false);
    }

    /** 幅の広い帯。何枚もの布を斜めに重ねて巻く。 */
    private static void sash(Sculpture s) {
        double[] lean = {0.5, -0.7, 0.35, -0.4, 0.6};
        for (int i = 0; i < 5; i++) {
            double low = 29.9 + i * 0.66;
            int around = 16;
            Cloth cloth = new Cloth(3, around, false);
            for (int v = 0; v <= 3; v++) {
                double t = v / 3.0;
                for (int u = 0; u <= around; u++) {
                    double a = Math.toRadians(-105 + 210.0 * u / around);
                    double swell = 0.42 * Math.sin(Math.PI * t) + 0.05 * Math.sin(u * 1.3 + i * 2);
                    double r = 4.15 + 0.04 * i + swell + 0.05 * (i % 2);
                    double y = low + 0.95 * t + lean[i] * Math.sin(a) * 0.6;
                    cloth.set(v, u, p(Math.sin(a) * r, y, Math.cos(a) * (r * 0.80) + 0.05),
                            0.85 * Math.pow(Math.abs(2 * t - 1), 1.5));
                }
            }
            cloth.measure(0.5, 0);
            cloth.shell(s, SILK, SILK, 0.25, false);
        }
    }

    private static double[] onChest(double x, double y, double lift) {
        return p(x, y, chest(x, y) + lift);
    }

    /** 幾重にも掛けた首飾り。 */
    private static void necklaces(Sculpture s) {
        double[][] chains = {{1.75, 40.1, 38.75, 0.09}, {2.0, 39.8, 38.15, 0.11}, {2.25, 39.4, 37.45, 0.10}};
        for (int c = 0; c < chains.length; c++) {
            double[] row = chains[c];
            int beads = 22 + c * 4;
            for (int i = 0; i <= beads; i++) {
                double k = (double) i / beads * 2 - 1;
                double x = row[0] * Math.signum(k) * Math.pow(Math.abs(k), 0.92);
                double y = row[2] + (row[1] - row[2]) * Math.pow(Math.abs(k), 1.55);
                double[] q = onChest(x, y, 0.20);
                double r = row[3] * (i % 3 == 0 ? 1.15 : 0.82);
                s.cone(GILT, 4, p(q[0], q[1] - r, q[2]), r, p(q[0], q[1] + r, q[2] + 0.02), r * 0.7);
                if (c == 1 && i % 4 == 1) {
                    double[] drop = onChest(x, y - 0.42, 0.20);
                    s.cone(GILT, 4, p(q[0], q[1] - r, q[2]), 0.05, drop, 0.11);
                    s.cone(i % 8 == 1 ? GEM : GILT, 5, drop, 0.13, p(drop[0], drop[1] - 0.30, drop[2]), 0.03);
                }
            }
        }
        // 垂れ飾り。十字に開いた透かし細工の中央に、青い石を抱く
        double[] at = onChest(0, 36.45, 0.30);
        s.at(at[0], at[1], at[2], -4, 0, 0, () -> s.scaled(0.86, 0.86, 0.86, () -> {
            for (int i = 0; i < 4; i++) {
                double turn = i * 90;
                double reach = i == 2 ? 1.30 : i == 0 ? 0.95 : 0.80;
                s.at(0, 0, 0, 0, 0, turn, () -> {
                    s.hull(GILT, p(-0.10, 0.2, 0), p(0.10, 0.2, 0), p(-0.26, reach * 0.62, 0), p(0.26, reach * 0.62, 0),
                            p(0, reach, 0), p(0, reach * 0.55, 0.16), p(0, reach * 0.55, -0.08));
                    s.cone(GILT, 5, p(0, reach, 0), 0.12, p(0, reach + 0.18, 0), 0.05);
                });
                s.at(0, 0, 0, 0, 0, turn + 45, () -> {
                    double[][] curl = new double[8][];
                    for (int k = 0; k < 8; k++) {
                        double a = 2 * Math.PI * k / 8;
                        curl[k] = p(Math.sin(a) * 0.17, 0.52 + Math.cos(a) * 0.17, 0.02);
                    }
                    s.loop(GILT, 3, 0.055, curl);
                });
            }
            s.cone(GILT, 10, p(0, 0, -0.10), 0.40, p(0, 0, 0.12), 0.34);
            s.cone(GEM, 8, p(0, 0, 0.12), 0.25, p(0, 0, 0.30), 0.12);
            s.cone(GEM, 5, p(0, -0.80, 0.12), 0.11, p(0, -0.80, 0.24), 0.05);
            s.both(() -> s.cone(GEM, 5, p(0.52, 0, 0.12), 0.09, p(0.52, 0, 0.22), 0.04));
        }));
    }

    /** 右肩に寄せて留めた、羽織の襟の襞と丸い留め具。 */
    private static void mantle(Sculpture s) {
        for (int side = -1; side <= 1; side += 2) {
            int folds = side < 0 ? 3 : 2;
            for (int i = 0; i < folds; i++) {
                int up = 8;
                int around = 6;
                double grow = i * 0.95;
                Cloth cloth = new Cloth(up, around, true);
                for (int v = 0; v <= up; v++) {
                    double t = (double) v / up;
                    double a = Math.toRadians((side < 0 ? 26 : 34) + 148 * t);
                    double r = 2.55 + grow + 0.22 * Math.sin(t * 7 + i * 2);
                    double[] c = p(side * Math.sin(a) * (r + 0.4), 40.55 - grow * 0.62 - 0.55 * Math.cos(a) - 0.25 * Math.sin(t * 5 + i),
                            Math.cos(a) * (r * 0.86) - 0.15);
                    double[] out = p(side * Math.sin(a), 0, Math.cos(a));
                    double fat = (0.74 - 0.05 * i) * Math.pow(Math.sin(Math.PI * Math.min(0.97, Math.max(0.06, t * 0.93 + 0.05))), 0.45);
                    for (int u = 0; u < around; u++) {
                        double b = 2 * Math.PI * u / around * (side < 0 ? 1 : -1);
                        double wide = Math.cos(b) * fat;
                        double tall = Math.sin(b) * fat * 0.78;
                        cloth.set(v, u, p(c[0] + out[0] * wide, c[1] + tall - 0.25 * wide, c[2] + out[2] * wide),
                                Math.max(0, -Math.sin(b)) * 0.8);
                    }
                }
                cloth.measure(0.5, 0);
                cloth.shell(s, SILK, SILK, 0.25, false);
            }
        }
        // 留め具
        s.at(-3.25, 39.0, 2.75, -22, -24, 0, () -> {
            s.cone(GILT, 14, p(0, 0, -0.35), 1.08, p(0, 0, 0.18), 1.02);
            s.cone(GILT, 14, p(0, 0, 0.18), 0.86, p(0, 0, 0.34), 0.74);
            double[][] rim = new double[12][];
            for (int i = 0; i < 12; i++) {
                double a = 2 * Math.PI * i / 12;
                rim[i] = p(Math.cos(a) * 0.98, Math.sin(a) * 0.98, 0.18);
                s.cone(GILT, 4, p(Math.cos(a) * 0.72, Math.sin(a) * 0.72, 0.28), 0.09,
                        p(Math.cos(a) * 0.72, Math.sin(a) * 0.72, 0.42), 0.05);
            }
            s.loop(GILT, 4, 0.12, rim);
            for (int i = 0; i < 6; i++) {
                s.at(0, 0, 0.34, 0, 0, i * 60, () -> s.hull(GILT, p(0, 0.05, 0), p(-0.14, 0.28, 0),
                        p(0.14, 0.28, 0), p(0, 0.62, 0), p(0, 0.28, 0.14)));
            }
            s.cone(GEM, 6, p(0, 0, 0.34), 0.17, p(0, 0, 0.52), 0.08);
        });
    }

    // ------------------------------------------------------------------ 裳

    private static double[] skirtAt(double degrees, double y, double lift, double pleats, double size) {
        double a = Math.toRadians(degrees);
        double t = (31.6 - y) / 28.0;
        double wide = 3.9 + 0.9 * Math.sqrt(Math.max(0, t)) + 2.1 * t;
        double deep = Math.cos(a) > 0 ? 3.2 + 0.8 * Math.sqrt(Math.max(0, t)) + 3.6 * t : 3.0 + 3.6 * t;
        double out = (pleat(a * pleats + 0.5 * Math.sin(t * 3 + a * 2)) - 0.62) * size * (0.25 + t) + lift;
        return p(Math.sin(a) * (wide + out), y, Math.cos(a) * (deep + out));
    }

    private static double skirtHollow(double degrees, double y, double pleats, double size) {
        double a = Math.toRadians(degrees);
        double t = (31.6 - y) / 28.0;
        return Math.pow(1 - pleat(a * pleats + 0.5 * Math.sin(t * 3 + a * 2)), 1.3) * Math.min(1, size * (0.35 + t));
    }

    private static void skirt(Sculpture s) {
        // 花唐草の裳。細かい襞を寄せて足首まで落ちる
        int around = 66;
        int up = 8;
        Cloth brocade = new Cloth(up, around, true);
        for (int v = 0; v <= up; v++) {
            double y = 3.4 + 26.6 * v / up;
            for (int u = 0; u < around; u++) {
                double a = -180 + 360.0 * u / around;
                double hem = v == 0 ? 0.35 * Math.sin(u * 0.9) : 0;
                brocade.set(v, u, skirtAt(a, y + hem, 0, 9, 0.95), skirtHollow(a, y, 9, 0.95));
            }
        }
        brocade.measure(0.5, 0.2);
        brocade.shell(s, BROCADE, BROCADE, 0.20, false);
        // 上に重ねた黒い布。左の膝へ向けて斜めに長く垂れる
        int wide = 30;
        int tall = 8;
        Cloth over = new Cloth(tall, wide, false);
        for (int u = 0; u <= wide; u++) {
            double a = -128 + 256.0 * u / wide;
            double low = 21.4 - 7.4 * Math.exp(-Math.pow((a - 40) / 20, 2)) - 0.9 * Math.sin(a * 0.11)
                    - 6.0 * Math.max(0, (Math.abs(a) - 70) / 58);
            for (int v = 0; v <= tall; v++) {
                double y = low + (31.8 - low) * v / tall;
                over.set(v, u, skirtAt(a, y, 0.85, 5.5, 1.25), skirtHollow(a, y, 5.5, 1.25));
            }
        }
        over.measure(0.5, 0);
        over.shell(s, SILK, SILK, 0.20, true);
        // 左の切れ込みからのぞく翡翠色の布
        Cloth slit = new Cloth(8, 9, false);
        for (int v = 0; v <= 8; v++) {
            double y = 4.0 + 18.5 * v / 8;
            for (int u = 0; u <= 9; u++) {
                double a = 33 + (20 + 12 * (1 - v / 8.0)) * u / 9 + 3 * Math.sin(v * 0.8);
                double hem = v == 0 ? 1.2 * Math.sin(u * 0.8) : 0;
                slit.set(v, u, skirtAt(a, y + hem, 0.62, 9, 0.95), 0.75 - 0.70 * skirtHollow(a, y, 9, 0.95));
            }
        }
        slit.measure(0, 0.2);
        slit.shell(s, JADE, JADE, 0.16, true);
    }

    // ------------------------------------------------------------------ 頭と笠

    private static void head(Sculpture s) {
        double[] heights = {-4.7, -4.42, -4.1, -3.8, -3.5, -3.25, -3.05, -2.88, -2.72, -2.58, -2.46, -2.34,
                -2.20, -2.0, -1.80, -1.60, -1.40, -1.18, -0.80, 0.2, 1.6, 3.2};
        int across = 24;
        double[][][] mesh = new double[heights.length][across + 1][];
        for (int v = 0; v < heights.length; v++) {
            for (int u = 0; u <= across; u++) {
                mesh[v][u] = MadKingSculpture.face((double) u / across * 2 - 1, heights[v]);
            }
        }
        s.shell(SHADED, mesh, 0.35, false, false);
        hair(s);
    }

    /** うなじで束ねる所と、束ねた髪が襟を越えて羽織の背へ落ちる道筋（頭の中の位置。頭は 0.64 倍で描く）。 */
    private static final double[] TIE = {0, -1.75, -4.15};
    private static final double[][] TAIL = {{0, -1.75, -4.15}, {0.05, -2.5, -6.15}, {0.10, -4.3, -7.55},
            {0.06, -8.2, -7.70}, {-0.12, -13.0, -7.55}, {-0.18, -18.0, -7.85}, {0.05, -23.0, -8.55}};

    /**
     * 黒髪。頭のつむじから後ろへ撫で付け、うなじで金の元結に束ねて、背へ長く垂らす。
     * 顔の両脇だけは束ねずに、肩へ落とす。
     */
    private static void hair(Sculpture s) {
        // 頭の丸み。房のすき間から地が見えないよう、下敷きにする
        double[][][] skull = new double[7][16][];
        for (int v = 0; v < skull.length; v++) {
            double polar = Math.toRadians(-52 + 126.0 * v / 6);
            for (int u = 0; u < 16; u++) {
                double a = 2 * Math.PI * u / 16;
                skull[v][u] = scalp(a, polar, 0.0);
            }
        }
        s.shell(HAIR, skull, 0.3, true, false);
        Random random = new Random(11);
        // 撫で付けた房。つむじから頭の丸みに沿い、うなじへ集まる
        for (int layer = 0; layer < 2; layer++) {
            int count = layer == 0 ? 15 : 12;
            for (int i = 0; i < count; i++) {
                double t = (i + (layer == 0 ? 0.5 : 0.1 + 0.8 * random.nextDouble())) / count;
                double a = Math.toRadians(68 + 224 * t);
                double lift = 0.10 + 0.16 * layer + 0.08 * random.nextDouble();
                double wide = layer == 0 ? 0.52 : 0.24 + 0.12 * random.nextDouble();
                double back = -Math.cos(a);
                double[][] path = new double[8][];
                double[] radii = new double[8];
                for (int k = 0; k < 6; k++) {
                    double f = k / 5.0;
                    double polar = Math.toRadians(70 - (78 + 26 * back) * f);
                    double[] q = scalp(a + (Math.PI - a) * 0.42 * f * f, polar, lift);
                    path[k] = q;
                    radii[k] = wide * (0.62 + 0.38 * Math.sin(Math.PI * Math.min(1, f + 0.25)));
                }
                double side = Math.sin(a);
                path[6] = p(side * 0.62, TIE[1] + 0.62, TIE[2] + 0.42 - 0.10 * layer);
                path[7] = p(side * 0.34, TIE[1], TIE[2] + 0.10 * Math.cos(i * 2.1));
                radii[6] = wide * 0.62;
                radii[7] = wide * 0.42;
                s.tube(HAIR, 4, radii, path);
            }
        }
        // 元結。金の紐を三巻きして、端を垂らす
        for (int i = 0; i < 3; i++) {
            double[][] ring = new double[12][];
            for (int k = 0; k < 12; k++) {
                double a = 2 * Math.PI * k / 12;
                double x = Math.sin(a) * 0.80;
                double z = Math.cos(a) * 0.62;
                ring[k] = p(TIE[0] + x, TIE[1] - 0.05 - i * 0.30 + z * 0.42, TIE[2] - 0.08 - i * 0.15 + z * 0.90);
            }
            s.loop(GILT, 5, 0.17, ring);
        }
        for (int side = -1; side <= 1; side += 2) {
            s.tube(GILT, 5, new double[] {0.13, 0.12, 0.11, 0.17, 0.05}, p(side * 0.4, -2.2, -5.9), p(side * 1.0, -3.0, -7.5),
                    p(side * 1.35, -5.4, -8.45), p(side * 1.30, -8.6, -8.55), p(side * 1.32, -9.6, -8.55));
        }
        // 束ねた髪。元結の下で膨らみ、先へ行くほど細く散る
        for (int i = 0; i < 19; i++) {
            double ring = i < 6 ? 0.45 : 1.0;
            double a = 2 * Math.PI * i / (i < 6 ? 6 : 13) + 0.3;
            double stop = 0.72 + 0.28 * random.nextDouble();
            double phase = random.nextDouble() * 6;
            double wide = 0.42 + 0.14 * random.nextDouble();
            double[][] path = new double[8][];
            double[] radii = new double[8];
            for (int k = 0; k < 8; k++) {
                double f = k / 7.0;
                double[] c = tail(f * stop);
                double belly = 0.36 + 1.30 * Math.pow(Math.sin(Math.PI * Math.min(1, 0.06 + f * 0.62)), 0.8);
                double wave = 0.22 * Math.sin(phase + f * 6.5) * f;
                path[k] = p(c[0] + Math.sin(a) * belly * ring + wave, c[1], c[2] + Math.cos(a) * belly * 0.42 * ring);
                radii[k] = k == 7 ? 0.03 : wide * (0.62 + 0.55 * Math.sin(Math.PI * Math.min(1, 0.12 + f * 0.75))) * (1 - 0.55 * f * f);
            }
            s.tube(HAIR, 5, radii, path);
        }
        // 顔の両脇から肩へ落ちる髪。先は細く、ばらける
        for (int i = 0; i < 12; i++) {
            double t = (i % 6 + 0.5) / 6;
            double sign = i < 6 ? 1 : -1;
            double a = Math.toRadians(58 + 48 * t) * sign;
            double r = 2.45 + 0.30 * random.nextDouble();
            double end = -4.8 - 3.2 * random.nextDouble();
            double x = Math.sin(a) * r;
            double z = Math.cos(a) * r - 0.7;
            double bend = (random.nextDouble() - 0.5) * 1.6;
            double wide = 0.26 + 0.24 * random.nextDouble();
            s.tube(HAIR, 5, new double[] {wide * 0.7, wide, wide, wide * 0.80, wide * 0.50, 0.03},
                    p(x * 0.80, 2.9, z * 0.8), p(x * 1.0, 1.4, z), p(x * 1.05, -0.8, z + 0.05),
                    p(x * 1.03 - bend * 0.35, end * 0.42, z + 0.12),
                    p(x * 1.13 + bend * 0.5, end * 0.74, z + 0.35), p(x * 1.30 + bend * 1.3, end, z + 0.5));
        }
        // うなじのおくれ毛
        for (int i = 0; i < 6; i++) {
            double x = (i < 3 ? 1 : -1) * (0.9 + 0.45 * (i % 3));
            double end = -3.6 - 1.6 * random.nextDouble();
            s.tube(HAIR, 4, new double[] {0.16, 0.18, 0.13, 0.02}, p(x, 0.0, -3.1), p(x * 1.05, -1.3, -3.9),
                    p(x * 1.15, -2.7, -5.6), p(x * 1.45, end, -7.1));
        }
    }

    /** 頭の丸みの上の点。{@code polar} は上下の角（ラジアン。頂が 90 度）。 */
    private static double[] scalp(double a, double polar, double lift) {
        double flat = Math.cos(polar);
        return p(Math.sin(a) * flat * (2.42 + lift), 0.75 + Math.sin(polar) * (3.35 + lift),
                -0.72 + Math.cos(a) * flat * (2.72 + lift));
    }

    /** 束ねた髪の道筋の、{@code t}（0〜1）の位置。 */
    private static double[] tail(double t) {
        double at = Math.max(0, Math.min(1, t)) * (TAIL.length - 1);
        int i = Math.min(TAIL.length - 2, (int) at);
        return mix(TAIL[i], TAIL[i + 1], at - i);
    }

    /** 編笠。縁の雷文と、先の金の飾り。 */
    private static void hat(Sculpture s) {
        int around = 42;
        double[] radii = {8.7, 7.6, 6.3, 4.9, 3.4, 1.9, 0.35};
        double[][][] cone = new double[radii.length][around][];
        for (int v = 0; v < radii.length; v++) {
            double r = radii[v];
            for (int u = 0; u < around; u++) {
                double a = 2 * Math.PI * u / around;
                double warp = 0.10 * Math.sin(a * 3 + 0.7) * (r / 8.7) + 0.05 * Math.sin(a * 7);
                cone[v][u] = p(Math.sin(a) * r, hatHeight(r) + warp * r / 8.7, Math.cos(a) * r);
            }
        }
        s.shell(WICKER, cone, 0.22, true, true);
        double[][] rim = new double[around][];
        for (int u = 0; u < around; u++) {
            double a = 2 * Math.PI * u / around;
            double warp = 0.10 * Math.sin(a * 3 + 0.7) + 0.05 * Math.sin(a * 7);
            rim[u] = p(Math.sin(a) * 8.72, warp - 0.08, Math.cos(a) * 8.72);
        }
        s.loop(GILT, 5, 0.15, rim);
        // 先の飾り。葉をかぶせた形の金具
        s.cone(GILT, 8, p(0, 4.05, 0), 0.78, p(0, 4.75, 0), 0.40);
        s.cone(GILT, 8, p(0, 4.75, 0), 0.40, p(0, 5.45, -0.08), 0.02);
        for (int i = 0; i < 5; i++) {
            s.at(0, 4.1, 0, 0, i * 72, 0, () -> s.hull(GILT, p(-0.42, -0.02, 0.62), p(0.42, -0.02, 0.62),
                    p(0, -0.72, 1.55), p(0, 0.35, 0.42), p(0, -0.20, 1.05), p(-0.30, -0.28, 0.95), p(0.30, -0.28, 0.95),
                    p(0, -0.42, 0.9)));
        }
    }

    private static double hatHeight(double r) {
        return 4.45 * (1 - Math.pow(r / 8.7, 1.10));
    }

    // ------------------------------------------------------------------ 手

    /**
     * 肘から先。右手は杖を握り、左手は力を抜いて垂らす。
     *
     * @param grip 杖（前後に通る）を握る手か。どちらも右手の形で書く
     */
    private static void forearm(Sculpture s, boolean grip) {
        s.tube(SILK, 9, new double[] {0.70, 0.96, 0.88}, p(0, -4.55, 0), p(0, -4.8, 0), p(0, -5.2, 0));
        s.cone(GILT, 10, p(0, -5.15, 0), 0.80, p(0, -5.42, 0), 0.78);
        // 杖を握るときは、親指が杖の上の端（奥）を向く
        s.at(0, 0, 0, 0, grip ? 180 : 0, 0, () -> hand(s, grip, PALE, SILK, null));
    }

    /**
     * 右手。指先が -Y、親指が +Z、手のひらが +X を向く。
     *
     * <p>手首から4本の中手骨を扇に広げ、その先に節ごとに折れる指を継ぐ。甲には骨の筋が出る。
     *
     * @param pose 指ごとの節の曲がり（度）。null なら握るか垂らすかの決まった形
     */
    static void hand(Sculpture s, boolean grip, Finish skin, Finish nail, double[][] pose) {
        // 手首。横に広く、前後に薄い
        s.scaled(0.74, 1, 1, () -> s.tube(skin, 10, new double[] {0.66, 0.62, 0.70}, p(0, -5.1, 0),
                p(0, -5.8, 0), p(grip ? -0.16 : 0, -6.3, 0)));
        double[] spread = {0.86, 0.29, -0.28, -0.82};
        double[] thick = {0.31, 0.32, 0.30, 0.26};
        double[][] bones = {{1.25, 0.86, 0.72}, {1.38, 0.96, 0.76}, {1.28, 0.90, 0.74}, {1.02, 0.68, 0.64}};
        double[][] curl = pose != null ? pose : grip
                ? new double[][] {{50, 118, 176}, {54, 122, 182}, {57, 126, 186}, {62, 134, 192}}
                : new double[][] {{4, 20, 32}, {9, 30, 46}, {14, 38, 56}, {20, 46, 66}};
        double[] reach = grip ? new double[] {-8.36, -8.42, -8.36, -8.20} : new double[] {-8.66, -8.84, -8.68, -8.36};
        double out = grip ? -1.00 : -0.10;
        double[][] knuckles = new double[4][];
        for (int i = 0; i < 4; i++) {
            knuckles[i] = p(out + (i == 1 || i == 2 ? -0.06 : 0.04), reach[i], spread[i]);
        }
        // 手のひら。指の付け根へ向かって広がる
        for (int i = 0; i < 3; i++) {
            double[] a = knuckles[i];
            double[] b = knuckles[i + 1];
            double z0 = spread[i] * 0.62;
            double z1 = spread[i + 1] * 0.62;
            double wrist = grip ? -0.14 : 0;
            s.hull(skin, p(wrist - 0.20, -6.15, z0), p(wrist - 0.20, -6.15, z1), p(wrist + 0.34, -6.15, z0),
                    p(wrist + 0.34, -6.15, z1), p(a[0] - 0.16, a[1], a[2]), p(b[0] - 0.16, b[1], b[2]),
                    p(a[0] + 0.32, a[1] - 0.05, a[2]), p(b[0] + 0.32, b[1] - 0.05, b[2]));
        }
        for (int i = 0; i < 4; i++) {
            double[] k = knuckles[i];
            double r = thick[i];
            double wrist = grip ? -0.20 : -0.08;
            // 甲の筋と、付け根の関節
            s.tube(skin, 6, new double[] {0.20, r * 0.80, r * 0.90, r * 0.92}, p(wrist, -6.0, spread[i] * 0.52),
                    p(wrist * 0.6 + k[0] * 0.4, -6.75, spread[i] * 0.72), p(wrist * 0.2 + k[0] * 0.8, -7.7, spread[i] * 0.92), k);
            finger(s, skin, nail, k, bones[i], curl[i], r, (i - 1.4) * (grip ? 0.5 : 4.2));
        }
        // 親指とその付け根の膨らみ
        double[][] thumb = grip
                ? new double[][] {p(-0.24, -6.15, 0.46), p(-0.34, -6.95, 1.16), p(0.52, -7.28, 1.52), p(1.02, -8.10, 1.42)}
                : new double[][] {p(0.10, -6.25, 0.48), p(0.36, -7.18, 1.24), p(0.56, -8.02, 1.56), p(0.76, -8.72, 1.60)};
        s.tube(skin, 7, new double[] {0.42, 0.40}, thumb[0], thumb[1]);
        digit(s, skin, nail, 0.33, thumb[1], thumb[2], thumb[3]);
        if (!grip) {
            s.scaled(0.8, 1, 1, () -> s.tube(skin, 7, new double[] {0.30, 0.50, 0.44, 0.16}, p(0.16, -6.2, 0.32),
                    p(0.32, -6.8, 0.56), p(0.38, -7.5, 0.72), p(0.30, -8.2, 0.70)));
        }
    }

    /**
     * 付け根から先へ、節ごとに折れる指1本。
     *
     * @param curl 節ごとの曲がり（度）。まっすぐ伸びて 0、手のひらへ折れるほど大きい
     */
    private static void finger(Sculpture s, Finish skin, Finish nail, double[] knuckle, double[] bones,
                               double[] curl, double r, double fan) {
        double[][] joints = new double[4][];
        joints[0] = knuckle;
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(curl[i]);
            joints[i + 1] = p(joints[i][0] + Math.sin(a) * bones[i], joints[i][1] - Math.cos(a) * bones[i],
                    joints[i][2] - Math.sin(Math.toRadians(fan)) * bones[i]);
        }
        digit(s, skin, nail, r, joints);
    }

    /** 節の並びに沿う指。関節が膨らみ、節の途中は細い。先に黒く塗った爪が付く。 */
    private static void digit(Sculpture s, Finish skin, Finish tint, double r, double[]... joints) {
        int n = joints.length - 1;
        double[][] path = new double[n * 2 + 2][];
        double[] radii = new double[path.length];
        for (int i = 0; i < n; i++) {
            double k = 1 - 0.09 * i;
            path[i * 2] = joints[i];
            radii[i * 2] = r * k;
            path[i * 2 + 1] = mix(joints[i], joints[i + 1], 0.5);
            radii[i * 2 + 1] = r * k * 0.84;
        }
        double[] tip = joints[n];
        path[n * 2] = tip;
        radii[n * 2] = r * 0.66;
        path[n * 2 + 1] = mix(joints[n - 1], tip, 1.0 + 0.16 / Sculpture.distance(joints[n - 1], tip));
        radii[n * 2 + 1] = r * 0.30;
        s.tube(skin, 7, radii, path);
        // 爪は、指の折れる外側に付く
        double[] along = Sculpture.normalize(Sculpture.subtract(tip, joints[n - 1]));
        double[] before = Sculpture.normalize(Sculpture.subtract(joints[n - 1], joints[n - 2]));
        double[] bend = Sculpture.subtract(before, Sculpture.scale(along, Sculpture.dot(before, along)));
        double[] up = Sculpture.normalize(bend);
        double[] side = Sculpture.cross(along, up);
        double[][] nail = new double[8][];
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -1 : 1;
            double y = (i & 2) == 0 ? 0 : 1;
            double t = (i & 4) == 0 ? -0.30 : 0.26;
            nail[i] = new double[3];
            for (int k = 0; k < 3; k++) {
                nail[i][k] = tip[k] + along[k] * t + side[k] * x * r * (t < 0 ? 0.50 : 0.34)
                        + up[k] * r * (y == 0 ? 0.40 : t < 0 ? 0.90 : 0.72);
            }
        }
        s.hull(tint, nail);
    }

    static double[] mix(double[] a, double[] b, double t) {
        return p(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t);
    }

    // ------------------------------------------------------------------ 足

    private static void boot(Sculpture s) {
                s.tube(LEATHER, 10, new double[] {1.58, 1.50, 1.30, 1.22, 1.30}, p(0, -5.2, 0), p(0, -7.4, -0.05),
                p(0, -9.4, 0), p(0, -11.2, 0.05), p(0, -12.4, 0.15));
        s.tube(LEATHER, 10, new double[] {1.72, 1.72}, p(0, -5.0, 0), p(0, -5.6, 0));
        // 足の甲と爪先
        s.hull(LEATHER, p(-1.05, -13.3, -1.45), p(1.05, -13.3, -1.45), p(-1.15, -13.3, 1.6), p(1.15, -13.3, 1.6),
                p(-0.75, -13.3, 3.7), p(0.75, -13.3, 3.7), p(-0.85, -11.6, -1.35), p(0.85, -11.6, -1.35),
                p(-0.85, -11.4, 0.9), p(0.85, -11.4, 0.9), p(-0.62, -12.5, 3.3), p(0.62, -12.5, 3.3), p(0, -12.7, 4.1));
        s.hull(LEATHER, p(-1.15, -13.8, -1.6), p(1.15, -13.8, -1.6), p(-1.28, -13.8, 1.7), p(1.28, -13.8, 1.7),
                p(-0.7, -13.8, 4.1), p(0.7, -13.8, 4.1), p(-1.15, -13.25, -1.6), p(1.15, -13.25, -1.6),
                p(-1.28, -13.25, 1.7), p(1.28, -13.25, 1.7), p(-0.7, -13.25, 4.1), p(0.7, -13.25, 4.1));
        for (int i = 0; i < 6; i++) {
            double y = -7.2 - i * 0.80;
            double z = 1.42 - 0.03 * i;
            s.tube(SILK, 3, new double[] {0.10, 0.10}, p(-0.62, y, z), p(0.62, y - 0.36, z + 0.05));
            s.tube(SILK, 3, new double[] {0.10, 0.10}, p(0.62, y, z), p(-0.62, y - 0.36, z + 0.05));
        }
    }

    // ------------------------------------------------------------------ 鈴杖

    /** 杖の柄と、頂の冠。握りが原点で、上（+Y）に鈴の段が並ぶ。 */
    private static void staff(Sculpture s) {
        int pieces = 20;
        double[][] path = new double[pieces + 1][];
        double[] radii = new double[pieces + 1];
        for (int i = 0; i <= pieces; i++) {
            double y = -PilgrimPose.SHAFT + (PilgrimPose.SHAFT + 16.4) * i / pieces;
            path[i] = p(0.10 * Math.sin(y * 0.55), y, 0.08 * Math.sin(y * 0.41 + 1));
            radii[i] = 0.50 + 0.05 * Math.sin(i * 2.3) - 0.004 * i;
        }
        s.tube(STAVE, 8, radii, path);
        // 石突き
        double tip = -PilgrimPose.SHAFT;
        s.cone(BRASS, 8, p(path[0][0], tip - 1.1, path[0][2]), 0.16, p(path[0][0], tip - 0.1, path[0][2]), 0.50);
        s.cone(BRASS, 8, p(path[0][0], tip - 0.1, path[0][2]), 0.56, p(path[0][0], tip + 0.9, path[0][2]), 0.54);
        for (double y : new double[] {-15.0, -7.5, 2.6, 6.5, 10.0, 13.5}) {
            s.cone(BRASS, 9, p(0.10 * Math.sin(y * 0.55), y - 0.22, 0.05), 0.66,
                    p(0.10 * Math.sin(y * 0.55), y + 0.22, 0.05), 0.66);
        }
        // 頂の冠。雷文の刻まれた輪と、丸い蓋
        double[][][] crown = new double[5][20][];
        double[][] profile = {{15.75, 1.50}, {16.05, 1.78}, {16.75, 1.78}, {17.05, 1.55}, {17.30, 0.70}};
        for (int v = 0; v < 5; v++) {
            for (int u = 0; u < 20; u++) {
                double a = 2 * Math.PI * u / 20;
                crown[v][u] = p(Math.sin(a) * profile[v][1], profile[v][0], Math.cos(a) * profile[v][1]);
            }
        }
        s.shell(BRASS, crown, 0.22, true, true);
        for (int i = 0; i < 20; i++) {
            s.at(0, 16.4, 0, 0, i * 18, 0, () -> s.box(BRASS, -0.13, -0.24, 1.70, 0.13, 0.24, 1.92));
        }
        for (double y : new double[] {16.03, 16.78}) {
            double[][] ring = new double[20][];
            for (int i = 0; i < 20; i++) {
                double a = 2 * Math.PI * i / 20;
                ring[i] = p(Math.sin(a) * 1.82, y, Math.cos(a) * 1.82);
            }
            s.loop(BRASS, 4, 0.11, ring);
        }
        s.cone(BRASS, 9, p(0, 17.2, 0), 0.72, p(0, 17.7, 0), 0.42);
        s.cone(BRASS, 9, p(0, 17.7, 0), 0.50, p(0, 18.2, 0), 0.62);
        s.cone(BRASS, 9, p(0, 18.2, 0), 0.62, p(0, 18.75, 0), 0.12);
        for (int i = 0; i < 6; i++) {
            s.at(0, 15.8, 0, 0, i * 60 + 12, 0, () -> s.box(BRASS, -0.10, -0.10, 0.3, 0.10, 0.10, 1.6));
        }
    }

    /**
     * 鈴の1段。杖に緩く通した輪に、鎖で鈴を吊るす。段ごとに揺れるので、原点は輪の中心である。
     *
     * @param spread 外へ振れている角度（度）。上の段ほど大きく振れる
     */
    private static void bells(Sculpture s, int count, double radius, double spread, double size,
                              int seed) {
        Random random = new Random(seed * 71);
        double[][] ring = new double[12][];
        for (int i = 0; i < 12; i++) {
            double a = 2 * Math.PI * i / 12;
            ring[i] = p(Math.sin(a) * radius, 0, Math.cos(a) * radius);
        }
        s.loop(BRASS, 5, 0.15, ring);
        for (int i = 0; i < 3; i++) {
            s.at(0, 0, 0, 0, i * 120 + seed * 40, 0, () -> s.box(BRASS, -0.09, -0.08, 0.45, 0.09, 0.08, radius));
        }
        for (int i = 0; i < count; i++) {
            double turn = 360.0 * i / count + seed * 27 + (random.nextDouble() - 0.5) * 16;
            double out = spread + (random.nextDouble() - 0.5) * 14;
            double lean = (random.nextDouble() - 0.5) * 16;
            double k = size * (0.90 + 0.18 * random.nextDouble());
            double drop = 0.40 + 0.35 * random.nextDouble();
            s.at(0, 0, 0, 0, turn, 0, () -> s.at(0, 0, radius, -out, 0, lean,
                    () -> bell(s, drop, k)));
        }
    }

    /** 鈴1つ。鎖の輪から下げる。口は開いていて、中に舌がある。 */
    private static void bell(Sculpture s, double drop, double k) {
        for (int i = 0; i < 2; i++) {
            double y = -0.16 - drop * 0.75 * i;
            double[][] link = new double[5][];
            for (int j = 0; j < 5; j++) {
                double a = 2 * Math.PI * j / 5;
                link[j] = i == 0 ? p(Math.sin(a) * 0.17, y + Math.cos(a) * 0.30, 0)
                        : p(0, y + Math.cos(a) * 0.30, Math.sin(a) * 0.17);
            }
            s.loop(BRASS, 3, 0.07, link);
        }
        s.at(0, -drop - 0.42, 0, () -> s.scaled(k, k, k, () -> {
            double[][] loop = new double[6][];
            for (int j = 0; j < 6; j++) {
                double a = 2 * Math.PI * j / 6;
                loop[j] = p(Math.sin(a) * 0.24, 0.10 + Math.cos(a) * 0.22, 0);
            }
            s.loop(BRASS, 3, 0.09, loop);
            double[][] profile = {{-2.22, 1.13}, {-2.02, 1.05}, {-1.60, 0.84}, {-1.05, 0.72}, {-0.50, 0.66},
                    {-0.22, 0.52}, {-0.08, 0.20}};
            int sides = 10;
            double[][][] wall = new double[profile.length][sides][];
            for (int v = 0; v < profile.length; v++) {
                for (int u = 0; u < sides; u++) {
                    double a = 2 * Math.PI * u / sides;
                    wall[v][u] = p(Math.sin(a) * profile[v][1], profile[v][0], Math.cos(a) * profile[v][1]);
                }
            }
            s.shell(BRASS, wall, 0.11, true, true);
            for (double[] band : new double[][] {{-1.72, 0.96}}) {
                double[][] hoop = new double[sides][];
                for (int u = 0; u < sides; u++) {
                    double a = 2 * Math.PI * u / sides;
                    hoop[u] = p(Math.sin(a) * band[1], band[0], Math.cos(a) * band[1]);
                }
                s.loop(BRASS, 3, 0.07, hoop);
            }
            s.cone(BRASS, 4, p(0, -1.9, 0), 0.07, p(0, -0.6, 0), 0.05);
            s.cone(BRASS, 6, p(0, -2.36, 0), 0.20, p(0, -1.95, 0), 0.26);
        }));
    }
}
