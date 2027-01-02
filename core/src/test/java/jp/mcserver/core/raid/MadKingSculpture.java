package jp.mcserver.core.raid;

import java.util.List;
import static jp.mcserver.core.raid.Sculpture.p;
import static jp.mcserver.core.raid.Sculpture.Finish.AMETHYST;
import static jp.mcserver.core.raid.Sculpture.Finish.AURUM;
import static jp.mcserver.core.raid.Sculpture.Finish.BRONZE;
import static jp.mcserver.core.raid.Sculpture.Finish.CUIRASS;
import static jp.mcserver.core.raid.Sculpture.Finish.EYEBALL;
import static jp.mcserver.core.raid.Sculpture.Finish.FRAME;
import static jp.mcserver.core.raid.Sculpture.Finish.HAIR;
import static jp.mcserver.core.raid.Sculpture.Finish.OBSIDIAN;
import static jp.mcserver.core.raid.Sculpture.Finish.SHROUD;
import static jp.mcserver.core.raid.Sculpture.Finish.SKIN;
import static jp.mcserver.core.raid.Sculpture.Finish.STEEL;
import static jp.mcserver.core.raid.Sculpture.Finish.TATTER;

import java.util.Random;

/**
 * 覇権の狂王の彫刻（`raid_species.md` §3）。
 *
 * <p>黒い甲冑に金の細い縁。茨のように尖った肩、開いた高い襟、裂けた外套。顔は<b>血の気の無い
 * 人間の顔</b>で、落ちくぼんだ目と乱れた長い黒髪を持つ。胸は縦に割れて金色の光が漏れ、
 * 王笏の籠には青紫の光が宿る。
 *
 * <p>左側（+X）の形だけを書き、右側は写して作る。顔・髪・裂け目だけは左右で変える。
 */
final class MadKingSculpture {

    private MadKingSculpture() {
    }

    /** 部位名から彫刻を引く。 */
    static Sculpture of(String part) {
        double[] build = build(part);
        return KnightSculpture.sided(part, s -> {
            if (!List.of("頭", "右前腕", "左前腕").contains(part)) {
                s.lean();   // 顔と手のほかは、見えない面を作らない
            }
            s.built(build[0], build[1], build[2], () -> shape(s, part));
        });
    }

    /**
     * 体つき（幅・高さ・奥行きの倍率）。<b>細身にするのはここである。</b>
     * 形は元のまま書き、組み上げるときに絞る。
     */
    static double[] build(String part) {
        return switch (part) {
            case "胴" -> new double[] {0.80, 1, 0.84};
            case "左肩", "右肩" -> new double[] {0.78, 0.92, 0.82};
            case "左腕", "右腕" -> new double[] {0.80, 1, 0.80};
            case "左前腕", "右前腕" -> new double[] {0.82, 1, 0.82};
            case "左足", "右足" -> new double[] {0.82, 1, 0.84};
            case "左すね", "右すね" -> new double[] {0.84, 1, 0.88};
            case "襟" -> new double[] {0.88, 1, 0.92};
            case "外套", "外套裾" -> new double[] {0.84, 1, 1};
            default -> new double[] {1, 1, 1};
        };
    }

    private static void shape(Sculpture s, String part) {
        switch (part) {
            case "胴" -> torso(s);
            case "頭" -> head(s);
            case "王冠" -> crown(s);
            case "襟" -> collar(s);
            case "光輪" -> halo(s);
            case "左肩", "右肩" -> pauldron(s);
            case "左腕", "右腕" -> upperArm(s);
            // 右手は王笏を握り、左手は力を抜いて垂らす
            case "左前腕", "右前腕" -> forearm(s, part.startsWith("左"));
            case "左足", "右足" -> thigh(s);
            case "左すね", "右すね" -> shin(s);
            case "王笏" -> sceptre(s);
            case "外套" -> cape(s, false);
            case "外套裾" -> cape(s, true);
            default -> throw new IllegalArgumentException("彫刻の無い部位である: " + part);
        }
    }

    /** 1単位あたりの画素数。顔だけ細かく描く。 */
    static int density(String part) {
        return switch (part) {
            case "頭" -> 13;
            case "胴" -> 11;
            case "王冠" -> 9;
            case "外套", "外套裾" -> 7;
            default -> 9;
        };
    }

    // ------------------------------------------------------------------ 部品

    /**
     * 剣の葉。根元（原点）から +Y へ伸び、表（+Z）に稜線が立つ。
     *
     * @param curl 先を裏へ反らせる量
     */
    private static void leaf(Sculpture s, Sculpture.Finish finish, double length, double half,
                             double thick, double curl) {
        s.hull(finish, p(-half * 0.62, 0, 0), p(half * 0.62, 0, 0), p(-half, length * 0.34, 0),
                p(half, length * 0.34, 0), p(0, length, -curl), p(0, -0.1, thick * 0.7),
                p(0, length * 0.36, thick), p(0, length * 0.3, -thick * 0.35));
    }

    /** 曲がった棘。3角の管で、先へ細る。 */
    private static void thorn(Sculpture s, double radius, double[]... path) {
        double[] radii = new double[path.length];
        for (int i = 0; i < path.length; i++) {
            radii[i] = radius * (1 - (double) i / (path.length - 1));
        }
        s.tube(BRONZE, 3, radii, path);
    }

    /** 曲面を這う茨。うねりながら進み、ところどころに棘を出す。 */
    private static void briar(Sculpture s, Relief ground, double a0, double a1, double t0, double t1,
                              double wave, double beat, int pieces, double radius, double lift) {
        boolean closed = Math.abs(a1 - a0) >= 359;
        double[][] path = new double[closed ? pieces : pieces + 1][];
        for (int i = 0; i < path.length; i++) {
            double k = (double) i / pieces;
            double a = a0 + (a1 - a0) * k;
            double t = t0 + (t1 - t0) * k + wave * Math.sin(beat * 2 * Math.PI * k + a0);
            path[i] = ground.at(a, t, lift + 0.18 * Math.cos(beat * 2 * Math.PI * k * 1.7 + t0 * 9));
            if (i % 3 == 1) {
                double[] n = ground.normal(a, t);
                double up = i % 2 == 0 ? 0.9 : -0.7;
                thorn(s, radius * 0.85, path[i], p(path[i][0] + n[0] * radius * 4.5,
                        path[i][1] + n[1] * 0.6 + up, path[i][2] + n[2] * radius * 4.5));
            }
        }
        if (closed) {
            s.loop(BRONZE, 3, radius, path);
        } else {
            double[] radii = new double[path.length];
            java.util.Arrays.fill(radii, radius);
            radii[0] = radius * 0.3;
            radii[radii.length - 1] = radius * 0.3;
            s.tube(BRONZE, 3, radii, path);
        }
    }

    // ------------------------------------------------------------------ 胴

    private static void torso(Sculpture s) {
        // 首と骨格。首だけは肌である
        s.cone(SKIN, 9, p(0, 7.0, -0.7), 1.65, p(0, 10.6, -0.2), 1.12);
        s.chamfer(FRAME, -5.2, 0.8, -3.0, 5.2, 7.2, 2.6, 1.2);
        s.both(() -> s.chamfer(FRAME, 4.4, 3.4, -2.2, 8.0, 7.6, 2.2, 0.8));
        s.chamfer(FRAME, -3.6, -9.0, -2.5, 3.6, 1.4, 2.4, 0.9);

        // 胸甲。縦の裂け目で左右に割れている
        Relief chest = new Relief(s, 0.88, new double[] {-1.6, 4.5, 3.4, 0, 0.5},
                new double[] {0.8, 5.3, 4.2, 0, 0.8}, new double[] {3.6, 6.3, 4.8, 0, 0.9},
                new double[] {6.0, 6.2, 4.3, 0, 0.7}, new double[] {8.2, 4.3, 2.8, 0, 0.3});
        double[] gap = {2, 6, 4, 9, 6, 12, 7, 9, 4, 2};
        double[] other = {2, 4, 8, 5, 11, 7, 10, 5, 6, 2};
        chest.plate(CUIRASS, t -> middle(t) + jag(gap, t), t -> 100, 0, 1, 11, 9, 0.7, 0);
        chest.plate(CUIRASS, t -> -100, t -> middle(t) - jag(other, t), 0, 1, 11, 9, 0.7, 0);
        chest.plate(OBSIDIAN, 100, 260, 0, 1, 8, 4, 0.6);
        fissure(s, chest);

        // 鎖骨と脇腹に重ねた、尖った板
        s.both(() -> {
            for (int i = 0; i < 4; i++) {
                double[] at = chest.at(34 + i * 13, 0.90 - i * 0.035, 0.25);
                double turn = 34 + i * 13;
                double tall = 3.0 - i * 0.2;
                s.at(at[0], at[1], at[2], -16, turn, 0,
                        () -> s.at(0, 0, 0, 0, 0, 180 - 16, () -> leaf(s, OBSIDIAN, tall, 1.05, 0.45, 0.2)));
            }
            for (int i = 0; i < 5; i++) {
                double[] at = chest.at(58 + i * 4, 0.62 - i * 0.125, 0.15);
                double wide = 1.5 - i * 0.08;
                double turn = 60 + i * 4;
                s.at(at[0], at[1], at[2], -4, turn, 0,
                        () -> s.at(0, 0, 0, 0, 0, 118, () -> leaf(s, OBSIDIAN, 4.2, wide, 0.5, 0.9)));
            }
            briar(s, chest, 24, 96, 0.80, 0.36, 0.05, 2, 9, 0.20, 0.35);
            briar(s, chest, 20, 92, 0.10, 0.30, 0.04, 2, 8, 0.18, 0.35);
        });

        // 帯。何本もの茨が絡み合う
        Relief waist = new Relief(s, 0.92, new double[] {-7.0, 4.9, 3.8}, new double[] {-4.2, 4.3, 3.3},
                new double[] {-1.4, 4.6, 3.6});
        waist.ring(OBSIDIAN, 0, 1, 14, 2, 0.5);
        double[][] vines = {{0.18, 0.10, 4}, {0.42, 0.13, 3}, {0.64, 0.11, 5}, {0.86, 0.07, 4}};
        for (double[] vine : vines) {
            briar(s, waist, vine[0] * 90, vine[0] * 90 + 360, vine[0], vine[0], vine[1], vine[2], 22,
                    0.24, 0.30);
        }
        for (int i = -2; i <= 2; i++) {
            // 留め金の上へ伸びる、逆さの王冠
            double x = i * 0.95;
            double tall = i == 0 ? 4.2 : Math.abs(i) == 1 ? 2.9 : 2.2;
            s.at(x, -4.6, 4.0 - Math.abs(i) * 0.25, 4, i * 14, 180 + i * 9,
                    () -> leaf(s, BRONZE, tall, 0.62, 0.5, 0));
        }
        s.hull(AURUM, p(0, -3.6, 4.6), p(-0.62, -4.4, 4.5), p(0.62, -4.4, 4.5), p(0, -5.5, 4.6),
                p(0, -4.4, 5.05), p(0, -4.4, 4.0));

        // 腰から吊る、尖った草摺
        s.both(() -> {
            double[][] faulds = {{30, 7.4, 1.5}, {56, 9.0, 1.7}, {84, 9.6, 1.8}, {112, 8.6, 1.7},
                    {142, 7.2, 1.6}};
            for (int row = 0; row < 2; row++) {
                for (int i = 0; i < faulds.length; i++) {
                    double a = faulds[i][0] + (row == 0 ? 0 : 13);
                    double tall = faulds[i][1] * (row == 0 ? 1 : 0.66);
                    double wide = faulds[i][2];
                    double[] at = waist.at(a, 0.16, row == 0 ? 0.5 : 0.95);
                    s.at(at[0], at[1], at[2], 0, a, 0, () -> s.at(0, 0, 0, 14, 0, 180,
                            () -> s.mirrored(() -> leafOut(s, tall, wide))));
                }
            }
        });
        robes(s, waist);
    }

    /** 外（+Z）へ反る、草摺の1枚。上下を返して使う。 */
    private static void leafOut(Sculpture s, double tall, double wide) {
        s.at(0, 0, 0, 26, 0, 0, () -> leaf(s, OBSIDIAN, tall, wide, 0.55, 0.5));
    }

    /** 裂け目の中心の角度。胸甲の絵（{@link Regalia#crack}）と同じ線を通る。 */
    private static double middle(double t) {
        double y = -1.6 + t * 9.8;
        return Math.toDegrees(Math.atan2(Regalia.crack(y), 5.2));
    }

    private static double jag(double[] degrees, double t) {
        double at = Math.max(0, Math.min(1, t)) * (degrees.length - 1);
        int i = Math.min(degrees.length - 2, (int) at);
        return degrees[i] + (degrees[i + 1] - degrees[i]) * (at - i);
    }

    /** 胸の裂け目。奥の光の芯と、そこから枝分かれする稲妻。 */
    private static void fissure(Sculpture s, Relief chest) {
        // 光の芯。胸甲のすぐ裏を、割れ目に沿って満たす
        chest.plate(AURUM, t -> middle(t) - 17, t -> middle(t) + 17, 0.02, 0.98, 2, 9, 0.3, -0.42);
        for (int i = 0; i < 6; i++) {
            double t = 0.12 + i * 0.15;
            double[] q = chest.at(middle(t), t, -0.3);
            double wide = 0.62 - Math.abs(i - 2.6) * 0.09;
            s.hull(AURUM, p(q[0] - wide, q[1], q[2]), p(q[0] + wide, q[1] + 0.2, q[2]),
                    p(q[0] + 0.15, q[1] + 1.2, q[2]), p(q[0] - 0.1, q[1] - 1.0, q[2]),
                    p(q[0], q[1] + 0.1, q[2] + 0.20));
        }
        Random random = new Random(7);
        double[][] roots = {{0.90, 1}, {0.80, -1}, {0.70, 1}, {0.62, -1}, {0.52, 1}, {0.45, -1},
                {0.36, 1}, {0.28, -1}, {0.18, 1}, {0.10, -1}};
        for (double[] root : roots) {
            double t = root[0];
            double a = middle(t) + root[1] * 7;
            double[][] path = new double[5][];
            for (int i = 0; i < path.length; i++) {
                path[i] = new double[] {a, t};
                a += root[1] * (6 + random.nextDouble() * 7);
                t = Math.max(0.03, Math.min(0.97, t + (random.nextDouble() - 0.45) * 0.13));
            }
            chest.trim(AURUM, 0.22, 0.07, false, path);
            double[] fork = path[2];
            chest.trim(AURUM, 0.15, 0.06, false, fork,
                    new double[] {fork[0] + root[1] * 7, Math.min(0.96, fork[1] + 0.09)},
                    new double[] {fork[0] + root[1] * 11, Math.min(0.98, fork[1] + 0.11)});
        }
    }

    /** 長衣。腰から裂けた布を何枚も垂らす。 */
    private static void robes(Sculpture s, Relief waist) {
        double[][] strips = {
                // 中心の角度・半分の幅・長さ・外への開き・襞の位相
                {0, 2.1, 17.0, 2.6, 0}, {-24, 2.3, 20.4, 3.6, 1}, {26, 2.2, 19.4, 3.6, 2},
                {-52, 2.4, 21.6, 4.4, 3}, {54, 2.4, 22.2, 4.4, 4}, {-82, 2.5, 21.4, 4.4, 5},
                {84, 2.5, 20.8, 4.4, 6}, {-114, 2.5, 22.0, 4.4, 7}, {116, 2.5, 21.4, 4.4, 8},
                {-148, 2.6, 21.2, 3.8, 9}, {150, 2.6, 21.8, 3.8, 10}, {180, 2.6, 20.6, 3.6, 11}};
        for (double[] strip : strips) {
            double[] root = waist.at(strip[0], 0.10, 0.1);
            boolean front = strip[0] == 0;
            s.at(root[0], root[1], root[2], 0, strip[0], 0, () -> cloth(s, front ? SHROUD : TATTER, 4,
                    8, strip[1], strip[2], strip[3], strip[4]));
        }
    }

    /**
     * 1枚の裂けた布。原点から下へ垂れ、外（+Z）へ開く。先は斜めに尖る。
     */
    private static void cloth(Sculpture s, Sculpture.Finish finish, int across, int up, double half,
                              double length, double flare, double seed) {
        double[][][] outer = new double[up + 1][across + 1][];
        for (int v = 0; v <= up; v++) {
            double down = 1 - (double) v / up;
            for (int u = 0; u <= across; u++) {
                double k = (double) u / across * 2 - 1;
                double tip = 0.55 * Math.sin(seed * 2.1);
                double reach = 1 - 0.34 * Math.abs(k - tip) * down;
                double wide = half * (1 + 0.42 * down) * (down > 0.99 ? 0.72 : 1);
                double wave = Math.sin(k * 2.6 + seed * 1.7 + down * 2.4) * 0.55 * down;
                outer[v][u] = p(k * wide + 0.4 * Math.sin(down * 4 + seed) * down,
                        -length * down * reach, flare * Math.pow(down, 0.62) + wave);
            }
        }
        s.shell(finish, outer, 0.16, false, true);
    }

    // ------------------------------------------------------------------ 頭

    /** 段ごとの、顔の半分の幅と前への深さ（高さ・幅・深さ）。 */
    private static final double[][] SKULL = {{-4.75, 0.70, 2.15}, {-4.45, 1.08, 2.90}, {-3.9, 1.48, 3.08},
            {-3.1, 1.98, 2.92}, {-2.3, 2.38, 2.98}, {-1.2, 2.66, 3.00}, {0.0, 2.84, 2.98},
            {1.0, 2.80, 3.06}, {2.2, 2.80, 3.06}, {3.4, 2.74, 2.75}};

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
            // 段のあいだを滑らかに繋ぐ
            r[k] = 0.5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t
                    + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t);
        }
        return r;
    }

    /** 鼻筋の高さ。{@code y, 前への出} の並び。根元で一度へこみ、わずかに鉤鼻になる。 */
    private static final double[] RIDGE = {-1.66, 0.0, -1.52, 0.62, -1.32, 1.24, -1.05, 1.36, -0.65, 1.22,
            -0.20, 1.13, 0.20, 0.92, 0.52, 0.62, 0.85, 0.44, 1.20, 0.30, 1.75, 0};

    /** 口の線の高さ。両端が下がる。 */
    static double mouth(double side) {
        return -2.46 - 0.16 * side * side + 0.05 * Math.exp(-side * side / 0.03) * -1;
    }

    /** 眉の中心線。内側が目の際まで下がる。 */
    static double brow(double side) {
        return 0.86 + 0.34 * (side - 0.35) - 0.28 * Math.pow(Math.max(0, side - 1.1), 2);
    }

    /** 上まぶたと下まぶたの線。{@code k} は目頭 −1、目尻 1。 */
    static double lid(double k, boolean upper) {
        double arch = Math.pow(Math.max(0, 1 - k * k), 0.62);
        return upper ? Regalia.EYE_Y + 0.01 + 0.17 * arch + 0.05 * k
                : Regalia.EYE_Y - 0.03 - 0.14 * arch + 0.05 * k;
    }

    /**
     * 顔の表面の前後の位置。骨格の丸みに、眉・眼窩・鼻・頬骨・唇・顎の起伏を足す。
     * 陰影（{@link Regalia}）も、この起伏から計算して描く。
     */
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
        double broad = y < -0.7 ? 0.38 : 0.28 + Math.max(0, y) * 0.16;
        z += nose * Math.exp(-Math.pow(side / broad, 2.3));
        z += 0.40 * Regalia.bump(side - 0.50, 0.17, y + 1.24, 0.22);               // 小鼻
        // 眉の骨。内側へ寄せて盛り上げ、眉間に縦の溝を刻む
        z += 0.46 * Regalia.bump(side - 1.10, 0.95, y - brow(side) - 0.05, 0.25);
        z += 0.20 * Regalia.bump(side - 0.42, 0.20, y - 1.02, 0.26);
        z -= 0.12 * Regalia.bump(side - 0.19, 0.08, y - 1.14, 0.32);
        z -= 0.66 * Regalia.bump(side - Regalia.EYE_X, 0.68, y - Regalia.EYE_Y, 0.36);   // 眼窩
        z -= 0.15 * Regalia.bump(side - 0.62, 0.22, y - 0.40, 0.28);               // 目頭のくぼみ
        z += 0.10 * Regalia.bump(side - 1.15, 0.55, y + 0.10, 0.14);               // 涙袋
        z += 0.42 * Regalia.bump(side - 1.95, 0.52, y + 0.62, 0.32);               // 頬骨
        z -= 0.66 * Regalia.bump(side - 1.80, 0.46, y + 2.00, 0.82);               // こけた頬
        z += 0.08 * Regalia.bump(side - 1.90, 0.42, y + 2.92, 0.30);               // 顎の角
        // 小鼻から口の脇へ下りる皺
        if (y < -1.1 && y > -3.0) {
            double fold = side - (0.70 + (-1.25 - y) * 0.42);
            double fade = Math.min(1, Math.min(-1.1 - y, y + 3.0) / 0.35);
            z -= 0.10 * fade * Math.exp(-fold * fold / 0.010);
            z += 0.08 * fade * Math.exp(-Math.pow(fold - 0.24, 2) / 0.05);
        }
        z -= 0.09 * Regalia.bump(side, 0.09, y + 1.98, 0.28);                      // 人中
        z += 0.22 * Regalia.bump(side, 0.66, y - mouth(side) - 0.16, 0.13);        // 上唇
        z += 0.26 * Regalia.bump(side, 0.52, y - mouth(side) + 0.20, 0.15);        // 下唇
        z -= 0.26 * Regalia.bump(side, 0.86, y - mouth(side), 0.055);              // 口の線
        z -= 0.20 * Regalia.bump(side - 0.96, 0.15, y + 2.70, 0.20);               // 口の端
        z -= 0.20 * Regalia.bump(side, 0.60, y + 3.14, 0.20);                      // 唇の下
        z += 0.48 * Regalia.bump(side, 0.62, y + 3.92, 0.42);                      // 顎
        z -= 0.08 * Regalia.bump(side, 0.09, y + 4.00, 0.30);
        return z;
    }

    static double[] face(double k, double y) {
        double a = Math.toRadians(104) * Math.signum(k) * Math.pow(Math.abs(k), 1.30);
        double[] row = skull(y);
        double x = row[1] * Math.signum(a) * Math.pow(Math.abs(Math.sin(a)), 0.95);
        if (Math.abs(a) > Math.PI / 2) {
            return p(row[1] * Math.signum(a), y, -(Math.abs(a) - Math.PI / 2) * 5.5);
        }
        return p(x, y, faceZ(x, y));
    }

    private static void head(Sculpture s) {
        // 頭蓋の芯。髪の隙間から向こうが透けないようにする
        s.cone(HAIR, 10, p(0, -3.2, -0.9), 2.3, p(0, 0.4, -0.7), 2.85);
        s.cone(HAIR, 10, p(0, 0.4, -0.7), 2.85, p(0, 3.6, -0.5), 2.75);
        // 顔
        int across = 34;
        double[] heights = {-4.7, -4.42, -4.1, -3.8, -3.5, -3.25, -3.05, -2.88, -2.72, -2.58, -2.46, -2.34,
                -2.20, -2.0, -1.80, -1.64, -1.50, -1.34, -1.18, -0.95, -0.68, -0.40, -0.14, 0.08, 0.28, 0.46,
                0.64, 0.80, 0.94, 1.08, 1.24, 1.45, 1.75, 2.15, 2.7, 3.3};
        double[][][] mesh = new double[heights.length][across + 1][];
        for (int v = 0; v < heights.length; v++) {
            for (int u = 0; u <= across; u++) {
                mesh[v][u] = face((double) u / across * 2 - 1, heights[v]);
            }
        }
        s.shell(SKIN, mesh, 0.35, false, false);
        s.both(() -> {
            // 目。まぶたは眉の下からかぶさり、瞳の上を隠す
            int wide = 8;
            double[][][] eye = new double[4][wide + 1][];
            double[][][] hood = new double[4][wide + 1][];
            double[][] lower = new double[wide + 1][];
            double[] thin = new double[wide + 1];
            for (int u = 0; u <= wide; u++) {
                double k = (double) u / wide * 2 - 1;
                double x = Regalia.EYE_X + Regalia.EYE_HALF * k;
                double top = lid(k, true);
                double low = lid(k, false);
                double ball = faceZ(x, Regalia.EYE_Y) + 0.10 + 0.20 * (1 - k * k);
                for (int v = 0; v < 4; v++) {
                    eye[v][u] = p(x, low - 0.04 + v / 3.0 * (top - low + 0.10), ball - 0.05 * Math.abs(v - 1.5));
                }
                double over = 0.13 * (1 - 0.6 * k * k);
                hood[0][u] = p(x, top + 0.02, ball - 0.10);
                hood[1][u] = p(x, top, ball + over);
                hood[2][u] = p(x, top + 0.13, Math.max(ball + over * 0.8, faceZ(x, top + 0.13) + 0.03));
                hood[3][u] = p(x * 1.0, top + 0.34, faceZ(x, top + 0.34) - 0.06);
                lower[u] = p(x, low - 0.03, ball + 0.02);
                thin[u] = 0.035 + 0.045 * (1 - k * k);
            }
            s.shell(EYEBALL, eye, 0.2, false, false);
            s.shell(SKIN, hood, 0.06, false, false);
            s.tube(SKIN, 4, thin, lower);
            // 眉。毛の束を外へ流して重ねる
            for (int i = 0; i < 9; i++) {
                double x = 0.36 + i * 0.215;
                double y = brow(x);
                double tall = 0.17 * (i > 6 ? 1 - (i - 6) * 0.28 : 1);
                double z = faceZ(x, y);
                double next = x + 0.42;
                s.hull(HAIR, p(x, y - tall, faceZ(x, y - tall) - 0.02), p(x - 0.04, y + tall * 0.7, faceZ(x, y + tall * 0.7) - 0.02),
                        p(x + 0.12, y, z + 0.11), p(next, brow(next) + 0.06, faceZ(next, brow(next)) + 0.03),
                        p(x + 0.1, y, z - 0.12));
            }
            // 耳
            s.hull(SKIN, p(2.85, 0.9, -0.5), p(3.25, 1.0, -0.9), p(3.3, 0.4, -1.0), p(3.05, -0.9, -0.5),
                    p(2.8, -1.0, -0.2), p(2.8, 0.3, -0.1), p(2.7, 0.2, -0.9));
        });
        hair(s);
    }

    /** 乱れた長い黒髪。冠の下から肩へ落ち、数本は顔に掛かる。 */
    private static void hair(Sculpture s) {
        Relief cap = new Relief(s, 1, new double[] {-5.4, 3.1, 2.9, -1.1}, new double[] {-2.4, 3.25, 3.1, -0.8},
                new double[] {1.0, 3.25, 3.1, -0.4}, new double[] {3.6, 3.1, 3.0, -0.2});
        cap.plate(HAIR, 78, 282, 0, 1, 12, 4, 0.4);
        Random random = new Random(21);
        for (int layer = 0; layer < 2; layer++) {
            int count = layer == 0 ? 21 : 18;
            for (int i = 0; i < count; i++) {
                double a = Math.toRadians(66 + 228.0 * (i + 0.5 * layer) / (count - 1)
                        + (random.nextDouble() - 0.5) * 8);
                double sin = Math.sin(a);
                double cos = Math.cos(a);
                double tall = 8.2 + random.nextDouble() * 4.4 - layer * 1.4;
                double out = 0.5 + layer * 0.35 + random.nextDouble() * 0.6;
                double sway = (random.nextDouble() - 0.5) * 2.4;
                double thick = 0.44 + random.nextDouble() * 0.26;
                double[][] path = {p(sin * 2.95, 3.3, cos * 2.95 - 0.3),
                        p(sin * (3.25 + layer * 0.3), 1.2, cos * (3.2 + layer * 0.3) - 0.4),
                        p(sin * (3.25 + out * 0.6) + sway * 0.12, -1.8, cos * (3.1 + out * 0.6) - 0.7),
                        p(sin * (3.4 + out) + sway * 0.45, 3.3 - tall * 0.78, cos * (3.2 + out) - 0.9),
                        p(sin * (4.0 + out * 1.8) + sway, 3.3 - tall, cos * (3.6 + out * 1.6) - 1.0)};
                s.tube(HAIR, 4, new double[] {thick * 0.7, thick, thick * 0.95, thick * 0.6, 0}, path);
            }
        }
        // 外へ乱れて流れる細い毛
        for (int i = 0; i < 26; i++) {
            double a = Math.toRadians(58 + 244.0 * i / 25 + (random.nextDouble() - 0.5) * 9);
            double sin = Math.sin(a);
            double cos = Math.cos(a);
            double drop = 6.0 + random.nextDouble() * 6.5;
            double out = 1.4 + random.nextDouble() * 2.8;
            double curl = (random.nextDouble() - 0.5) * 2.2;
            double r = 0.13 + random.nextDouble() * 0.10;
            s.tube(HAIR, 3, new double[] {r, r * 1.2, r, r * 0.7, 0}, p(sin * 3.2, 2.6, cos * 3.2 - 0.4),
                    p(sin * 3.7, 0.4, cos * 3.6 - 0.5),
                    p(sin * (3.8 + out * 0.4) + curl * 0.5, 2.6 - drop * 0.55, cos * (3.6 + out * 0.4) - 0.6),
                    p(sin * (3.8 + out) - curl * 0.4, 2.6 - drop * 0.82, cos * (3.6 + out) - 0.7),
                    p(sin * (4.0 + out * 1.6) + curl, 2.6 - drop, cos * (3.8 + out * 1.4) - 0.8));
        }
        // 顔の両脇と、額に掛かる房
        double[][][] locks = {
                {{2.35, 3.3, 1.9}, {2.95, 1.4, 1.75}, {3.05, -1.2, 1.5}, {2.75, -4.0, 1.9}, {3.3, -6.8, 2.5}},
                {{2.7, 3.3, 1.2}, {3.2, 0.8, 0.9}, {3.35, -2.4, 0.8}, {3.5, -5.4, 1.5}, {4.4, -8.2, 2.2}},
                {{-2.35, 3.3, 1.9}, {-3.0, 1.2, 1.7}, {-3.0, -1.8, 1.4}, {-3.3, -4.6, 2.1}, {-2.9, -7.4, 2.9}},
                {{-2.7, 3.3, 1.2}, {-3.2, 0.6, 0.9}, {-3.45, -2.8, 0.6}, {-3.9, -5.8, 1.2}, {-5.0, -8.0, 1.6}},
                {{1.5, 3.3, 2.85}, {2.1, 2.0, 2.75}, {2.62, 0.4, 2.15}, {2.55, -1.4, 2.0}, {2.05, -3.0, 2.5}},
                {{-1.7, 3.3, 2.75}, {-2.25, 1.9, 2.6}, {-2.7, 0.5, 2.05}, {-2.7, -0.8, 1.9}, {-2.4, -2.0, 2.3}},
                {{0.5, 3.4, 3.2}, {0.95, 2.4, 3.35}, {1.55, 1.5, 3.25}, {2.0, 0.5, 2.75}, {2.15, -1.2, 2.55}},
                {{0.2, 3.4, 3.2}, {0.50, 2.5, 3.45}, {0.75, 1.7, 3.5}, {0.82, 1.0, 3.5}, {0.70, 0.3, 3.45}},
                {{-1.0, 3.4, 3.1}, {-1.55, 2.2, 3.2}, {-2.0, 1.0, 2.85}, {-2.2, -0.4, 2.6}, {-1.95, -2.4, 2.65}}};
        double[] thick = {0.42, 0.50, 0.42, 0.50, 0.20, 0.19, 0.11, 0.09, 0.10};
        for (int i = 0; i < locks.length; i++) {
            double r = thick[i];
            s.tube(HAIR, 4, new double[] {r * 0.8, r, r * 0.9, r * 0.6, 0}, locks[i]);
        }
    }

    // ------------------------------------------------------------------ 王冠

    /**
     * 王冠。くすんだ金の、岩を割ったような尖塔が不揃いに並ぶ。正面が最も高く、1本は折れている。
     * 原点は帯の下から1.5単位。
     */
    private static void crown(Sculpture s) {
        Random random = new Random(5);
        // 帯。上下の縁が不揃いに波打つ
        int around = 32;
        double[][][] band = new double[4][around][];
        for (int u = 0; u < around; u++) {
            double a = 2 * Math.PI * u / around;
            double front = Math.max(0, Math.cos(a));
            for (int v = 0; v < 4; v++) {
                double t = v / 3.0;
                double wobble = (random.nextDouble() - 0.5) * 0.28;
                // 正面は眉間へ尖って下がる
                double low = -1.45 - 1.00 * Math.pow(front, 44) + wobble * 0.6;
                double high = 0.85 + wobble;
                double r = 3.45 + 0.35 * t + (v == 1 || v == 2 ? 0.16 : 0) + wobble * 0.5;
                band[v][u] = p(Math.sin(a) * r, low + (high - low) * t, Math.cos(a) * (r + 0.10) - 0.25);
            }
        }
        s.shell(BRONZE, band, 0.45, true, false);
        Relief ring = new Relief(s, 1, new double[] {-1.4, 3.6, 3.7, -0.25}, new double[] {0.9, 3.95, 4.05, -0.25});
        briar(s, ring, 0, 360, 0.30, 0.30, 0.16, 7, 26, 0.17, 0.12);
        briar(s, ring, 40, 400, 0.70, 0.70, 0.14, 6, 24, 0.17, 0.14);

        // 尖塔。高さ・根元の幅は1本ずつ変える
        double[] angle = {0, 33, 62, 96, 131, 166, 200, 236, 268, 299, 328};
        double[] tall = {7.3, 3.4, 5.6, 4.2, 5.2, 3.8, 4.8, 4.0, 1.5, 5.4, 3.7};
        for (int i = 0; i < angle.length; i++) {
            boolean broken = i == 8;
            double h = tall[i];
            double w = i == 0 ? 1.15 : 0.72 + 0.05 * h;
            double lean = 0.35 + random.nextDouble() * 0.5;
            double twist = (random.nextDouble() - 0.5) * 0.5;
            s.at(0, 0, -0.25, 0, angle[i], 0, () -> {
                double z = 3.75;
                double[][] cuts = broken ? new double[][] {{0, 1.0}, {0.6, 0.85}, {1.0, 0.5}}
                        : new double[][] {{0, 1.0}, {0.16, 0.66}, {0.34, 0.60}, {0.42, 0.40}, {0.66, 0.30},
                                {0.72, 0.20}, {1, 0.01}};
                double[][][] spire = new double[cuts.length][][];
                for (int k = 0; k < cuts.length; k++) {
                    double y = 0.5 + h * cuts[k][0];
                    double half = w * cuts[k][1];
                    double out = z + lean * cuts[k][0] * cuts[k][0] * 2;
                    double x = twist * cuts[k][0] * 1.4;
                    double jag = broken && k == 2 ? 0.5 : 0;
                    spire[k] = new double[][] {p(x - half, y - jag, out), p(x - half * 0.25, y, out + half * 0.75),
                            p(x + half * 0.35, y, out + half * 0.70), p(x + half, y + jag, out),
                            p(x, y, out - half * 0.7)};
                }
                s.ribbon(BRONZE, spire, false, false);
                // 脇から分かれる棘
                double[][] spurs = spurs(h);
                for (double[] spur : spurs) {
                    double y = 0.5 + h * spur[0];
                    thorn(s, 0.24, p(spur[1] * w * 0.4, y, z + 0.2), p(spur[1] * (w * 0.7 + 0.45), y + 0.25, z + 0.4),
                            p(spur[1] * (w * 0.7 + 0.7), y + 1.15, z + 0.55));
                }
                if (broken) {
                    s.cone(AURUM, 4, p(0.1, 1.7, z + 0.1), 0.26, p(0.3, 2.9, z + 0.3), 0);
                    s.at(0.6, 4.1, z + 0.7, 14, 20, -28, () -> s.hull(BRONZE, p(-0.45, -0.7, 0),
                            p(0.4, -0.35, 0), p(0, 0, 0.35), p(0, 0, -0.3), p(0.1, 2.2, 0.1)));
                }
            });
            // 尖塔のあいだの、低い棘の束
            double between = angle[i] + (i + 1 < angle.length ? angle[i + 1] - angle[i] : 32) / 2;
            s.at(0, 0, -0.25, 0, between, 0, () -> {
                thorn(s, 0.30, p(0, 0.4, 3.75), p(0.1, 1.3, 3.95), p(-0.1, 2.3, 4.25));
                thorn(s, 0.20, p(0.4, 0.4, 3.75), p(0.75, 1.0, 4.0), p(0.9, 1.6, 4.35));
                thorn(s, 0.20, p(-0.4, 0.4, 3.75), p(-0.7, 0.9, 4.0), p(-1.0, 1.4, 4.3));
            });
        }
    }

    /** 尖塔の脇の棘の位置（高さの割合・左右）。低い尖塔には付けない。 */
    private static double[][] spurs(double height) {
        return height < 2 ? new double[0][] : height < 4.5 ? new double[][] {{0.20, 1}, {0.34, -1}}
                : new double[][] {{0.12, -1}, {0.26, 1}, {0.44, -1}};
    }

    // ------------------------------------------------------------------ 襟

    /** 高い襟。前が大きく開き、角は外へ尖る。内側にもう1枚、低い襟を重ねる。 */
    private static void collar(Sculpture s) {
        flap(s, 24, 5, 3.9, 6.6, 3.1, 1.0, 148);
        flap(s, 16, 3, 3.0, 3.6, 1.3, 0.55, 150);
        // 首元で合わせる留め金
        s.both(() -> thorn(s, 0.3, p(1.7, 0.4, 4.9), p(0.6, -0.3, 5.5), p(-0.6, -1.0, 5.3)));
        s.hull(BRONZE, p(0, 0.5, 5.5), p(-0.8, -0.3, 5.3), p(0.8, -0.3, 5.3), p(0, -1.6, 5.4),
                p(0, -0.3, 6.0), p(0, -0.3, 4.8));
    }

    /**
     * 襟1枚。
     *
     * @param radius 首まわりの半径
     * @param height 後ろの高さ
     * @param flare  外への開き
     * @param point  前の角をさらに尖らせる度合い
     * @param reach  後ろの中心から前の端までの角度（度）
     */
    private static void flap(Sculpture s, int across, int up, double radius, double height,
                             double flare, double point, double reach) {
        double[][][] outer = new double[up + 1][across + 1][];
        double[][][] inner = new double[up + 1][across + 1][];
        for (int u = 0; u <= across; u++) {
            // k = -1 で左前の角、+1 で右前の角
            double k = (double) u / across * 2 - 1;
            double a = Math.toRadians(180 + k * reach);
            double corner = Math.pow(Math.abs(k), 5);
            for (int v = 0; v <= up; v++) {
                double t = (double) v / up;
                double open = flare * Math.pow(t, 1.35) + point * 4.4 * corner * t * t;
                double y = height * t * (0.90 + 0.10 * Math.cos(k * 9) - 0.10 * Math.abs(k))
                        + point * 1.3 * corner * t + (1 - t) * -1.1 * Math.abs(k);
                double x = Math.sin(a) * (radius + open);
                double z = Math.cos(a) * (radius * 0.86 + open * (1 - 0.45 * corner)) + 1.4 + k * k * 0.9;
                outer[v][u] = p(x, y, z);
                double shrink = 0.34;
                inner[v][across - u] = p(x - Math.sin(a) * shrink, y, z - Math.cos(a) * shrink);
            }
        }
        s.shell(SHROUD, outer, 0.17, false, false);
        s.shell(SHROUD, inner, 0.17, false, false);
        // 縁の金
        double[][] edge = new double[across + 1 + up * 2][];
        double[] radii = new double[edge.length];
        for (int i = 0; i < edge.length; i++) {
            double[] q = i < up ? outer[i][0] : i <= up + across ? outer[up][i - up]
                    : outer[2 * up + across - i][across];
            double[] m = i < up ? inner[i][across] : i <= up + across ? inner[up][across - (i - up)]
                    : inner[2 * up + across - i][0];
            edge[i] = p((q[0] + m[0]) / 2, (q[1] + m[1]) / 2, (q[2] + m[2]) / 2);
            radii[i] = 0.20;
        }
        s.tube(BRONZE, 4, radii, edge);
    }

    // ------------------------------------------------------------------ 光輪

    /** 光輪。金色の稲妻が輪を結び、ところどころで星のように弾ける。黒い欠片が周りを漂う。 */
    private static void halo(Sculpture s) {
        Random random = new Random(11);
        ring(s, random, 8.4, 44, 0.17, 0.30, 0, 360);
        ring(s, random, 9.9, 40, 0.11, 0.34, 24, 330);
        // 輪をつなぐ細い稲妻
        for (int i = 0; i < 18; i++) {
            double a = i * 20 + random.nextDouble() * 12;
            double reach = i % 3 == 0 ? 12.6 : 10.4;
            bolt(s, random, a, 8.3, reach, 0.10);
        }
        // 星
        double[] stars = {90, 128, 161, 197, 236, 281, 322, 8, 47};
        for (int i = 0; i < stars.length; i++) {
            double a = Math.toRadians(stars[i]);
            double r = i % 2 == 0 ? 8.4 : 9.9;
            double size = i == 0 ? 1.7 : 0.75 + 0.25 * (i % 3);
            s.at(Math.cos(a) * r, Math.sin(a) * r, 0, 0, 0, stars[i] - 90, () -> star(s, size));
        }
        // 真上へ伸びる光の柱
        s.hull(AURUM, p(-0.34, 8.4, 0), p(0.34, 8.4, 0), p(0, 8.4, 0.3), p(0, 8.4, -0.3), p(0, 17.5, 0));
        // 黒い欠片
        double[][] shards = {{26, 11.2, 1.5}, {58, 12.4, 1.0}, {112, 12.8, 1.1}, {149, 11.4, 1.6},
                {178, 12.2, 1.2}, {212, 11.6, 1.4}, {250, 12.0, 1.0}, {301, 11.8, 1.3}, {340, 12.6, 1.1},
                {70, 11.0, 0.7}, {190, 10.9, 0.7}, {318, 13.4, 0.7}};
        for (double[] shard : shards) {
            double a = Math.toRadians(shard[0]);
            double size = shard[2];
            s.at(Math.cos(a) * shard[1], Math.sin(a) * shard[1], 0.3, 14, 26, shard[0] - 60 + size * 40, () -> {
                s.hull(OBSIDIAN, p(-size * 0.7, 0, 0), p(size * 0.6, size * 0.3, 0), p(0.1, size * 1.7, 0.1),
                        p(0.25, -size * 1.3, 0), p(-0.1, 0.1, size * 0.45), p(0, 0, -size * 0.4));
                if (size > 1.05) {
                    thorn(s, 0.16, p(0.1, size * 0.2, 0.2), p(size * 0.8, size * 0.9, 0.2),
                            p(size * 0.9, size * 1.8, 0));
                }
            });
        }
    }

    /** 揺らぐ光の輪。 */
    private static void ring(Sculpture s, Random random, double radius, int pieces, double thick,
                             double wobble, double from, double to) {
        boolean closed = to - from >= 360;
        double[][] path = new double[closed ? pieces : pieces + 1][];
        double[] radii = new double[path.length];
        for (int i = 0; i < path.length; i++) {
            double a = Math.toRadians(from + (to - from) * i / pieces);
            double r = radius + (random.nextDouble() - 0.5) * wobble;
            path[i] = p(Math.cos(a) * r, Math.sin(a) * r, (random.nextDouble() - 0.5) * wobble);
            radii[i] = thick;
        }
        if (closed) {
            s.loop(AURUM, 3, thick, path);
        } else {
            s.tube(AURUM, 3, radii, path);
        }
    }

    private static void bolt(Sculpture s, Random random, double degrees, double from, double to,
                             double thick) {
        double[][] path = new double[4][];
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(degrees + (random.nextDouble() - 0.5) * 9);
            double r = from + (to - from) * i / 3;
            path[i] = p(Math.cos(a) * r, Math.sin(a) * r, (random.nextDouble() - 0.5) * 0.6);
        }
        s.tube(AURUM, 3, new double[] {thick, thick, thick * 0.7, 0}, path);
    }

    /** 4方へ尖る星。 */
    private static void star(Sculpture s, double size) {
        s.hull(AURUM, p(-size * 0.22, 0, 0), p(size * 0.22, 0, 0), p(0, size * 1.5, 0), p(0, -size * 1.1, 0),
                p(0, 0, size * 0.25), p(0, 0, -size * 0.25));
        s.hull(AURUM, p(-size * 0.8, 0, 0), p(size * 0.8, 0, 0), p(0, size * 0.22, 0), p(0, -size * 0.22, 0),
                p(0, 0, size * 0.25), p(0, 0, -size * 0.25));
    }

    // ------------------------------------------------------------------ 肩

    /** 肩当て。黒い剣の葉を4段に重ね、上の段ほど上を向く。隙間から茨の棘が突き出る。 */
    private static void pauldron(Sculpture s) {
        s.chamfer(FRAME, -3.4, -3.0, -2.8, 2.6, 2.4, 2.8, 1.0);
        Relief dome = new Relief(s, 0.92, new double[] {-2.0, 4.0, 4.5, 0}, new double[] {0.4, 4.2, 4.7},
                new double[] {2.4, 3.4, 3.9}, new double[] {3.7, 2.0, 2.4}, new double[] {4.2, 0.5, 0.6});
        dome.plate(OBSIDIAN, -60, 240, 0, 1, 12, 4, 0.6);
        double[][] tiers = {
                // 高さの割合・枚数・長さ・半分の幅・外への傾き（度。180 で真下）・並べる範囲の半分
                {0.02, 13, 5.2, 0.86, 160, 112}, {0.20, 13, 5.4, 0.86, 136, 118},
                {0.38, 11, 5.4, 0.82, 106, 122}, {0.58, 9, 5.0, 0.78, 74, 126}, {0.76, 6, 3.8, 0.66, 40, 126}};
        for (int row = 0; row < tiers.length; row++) {
            double[] tier = tiers[row];
            int count = (int) tier[1];
            double half = tier[5];
            for (int i = 0; i < count; i++) {
                double k = (double) i / (count - 1) * 2 - 1;
                double a = 90 + half * k;
                double tall = tier[2] * (1 - 0.40 * k * k) * (1 - 0.13 * ((i * 5 + row) % 3));
                double[] at = dome.at(a, tier[0], 0.05);
                double tilt = tier[4] - 7 * ((i * 3 + row) % 3);
                s.at(at[0], at[1], at[2], 0, a, 0, () -> s.at(0, 0, 0, tilt, 0, 0,
                        () -> leaf(s, OBSIDIAN, tall, tier[3], 0.5, -0.5)));
            }
        }
        // 茨の棘
        double[][] spikes = {{40, 0.50, 4.6}, {66, 0.68, 6.4}, {92, 0.60, 7.6}, {118, 0.68, 6.2},
                {142, 0.50, 4.6}, {78, 0.36, 4.4}, {106, 0.36, 4.2}, {20, 0.34, 3.2}, {162, 0.34, 3.2}};
        for (double[] spike : spikes) {
            double[] q = dome.at(spike[0], spike[1], -0.2);
            double[] n = dome.normal(spike[0], spike[1]);
            double r = spike[2];
            s.tube(STEEL, 4, new double[] {0.62, 0.42, 0.22, 0}, q,
                    p(q[0] + n[0] * r * 0.36, q[1] + n[1] * r * 0.36 + 0.3, q[2] + n[2] * r * 0.36),
                    p(q[0] + n[0] * r * 0.62, q[1] + n[1] * r * 0.62 + 1.1, q[2] + n[2] * r * 0.62),
                    p(q[0] + n[0] * r * 0.74, q[1] + n[1] * r * 0.74 + 2.6, q[2] + n[2] * r * 0.74));
        }
        briar(s, dome, 10, 170, 0.36, 0.36, 0.06, 4, 14, 0.18, 0.7);
        briar(s, dome, 0, 180, 0.14, 0.14, 0.05, 5, 14, 0.18, 0.8);
    }

    // ------------------------------------------------------------------ 腕

    private static void upperArm(Sculpture s) {
        Relief arm = new Relief(s, 1, new double[] {-8.6, 1.8, 1.8}, new double[] {-4.4, 2.15, 2.15},
                new double[] {0.8, 2.2, 2.2});
        arm.ring(FRAME, 0, 1, 10, 3, 0.4);
        for (int row = 0; row < 3; row++) {
            for (int i = 0; i < 5; i++) {
                double a = -36 + i * 62 + row * 20;
                double[] at = arm.at(a, 0.72 - row * 0.23, 0.12);
                s.at(at[0], at[1], at[2], 0, a, 0, () -> s.at(0, 0, 0, 170, 0, 0,
                        () -> leaf(s, OBSIDIAN, 3.4, 1.25, 0.45, -0.25)));
            }
        }
        briar(s, arm, 0, 420, 0.12, 0.72, 0.02, 3, 16, 0.17, 0.55);
    }

    /**
     * 前腕。
     *
     * @param open 指を伸ばして垂らすか。そうでない手は、前後に通る王笏を握る
     */
    private static void forearm(Sculpture s, boolean open) {
        Relief guard = new Relief(s, 0.92, new double[] {-7.3, 2.5, 2.5}, new double[] {-6.3, 1.95, 1.95},
                new double[] {-4.4, 2.1, 2.1}, new double[] {-1.8, 2.75, 2.75}, new double[] {0.4, 2.5, 2.5},
                new double[] {1.3, 1.8, 1.8});
        guard.ring(OBSIDIAN, 0, 1, 14, 5, 0.45);
        // 外側に重ねた細い板。肘から手首へ流れる
        for (int row = 0; row < 4; row++) {
            for (int i = 0; i < 5; i++) {
                double a = 90 + (i - 2) * 38 + (row % 2) * 12;
                double[] at = guard.at(a, 0.84 - row * 0.19, 0.12);
                double tall = 3.0 - row * 0.25;
                s.at(at[0], at[1], at[2], 0, a, 0, () -> s.at(0, 0, 0, 172, 0, 0,
                        () -> leaf(s, OBSIDIAN, tall, 0.92, 0.42, -0.20)));
            }
        }
        // 肘と、籠手の外を走る棘
        for (int i = 0; i < 4; i++) {
            double[] q = guard.at(128 + i * 8, 0.94 - i * 0.17, 0);
            double tall = 3.4 - i * 0.6;
            s.tube(STEEL, 4, new double[] {0.55 - i * 0.05, 0.32, 0}, q,
                    p(q[0] * 1.35, q[1] + tall * 0.4, q[2] * 1.35 - tall * 0.25),
                    p(q[0] * 1.55, q[1] + tall, q[2] * 1.5 - tall * 0.55));
        }
        briar(s, guard, 200, 560, 0.10, 0.80, 0.02, 3, 16, 0.17, 0.40);
        guard.hoop(BRONZE, 0.02, 14, 0.40, 0.30);
        guard.hoop(BRONZE, 0.24, 14, 0.30, 0.26);
        s.cone(FRAME, 8, p(0, -6.2, 0), 1.45, p(0, -7.7, 0), 1.35);
        // 手は顔の長さと釣り合う大きさにする。握る手は王笏の軸、垂らす手は手首を中心に縮める
        double wrist = open ? -7.3 : -8.0;
        double small = open ? 0.80 : 0.88;
        s.at(0, wrist, 0, () -> s.scaled(small, small, small, () -> s.at(0, -wrist, 0,
                () -> {
                    if (open) {
                        hangingHand(s);
                    } else {
                        fist(s);
                    }
                })));
    }

    /** 指1本。節ごとに板を重ね、先は爪になる。 */
    private static void finger(Sculpture s, double r, double[] a, double[] b, double[] c, double[] d) {
        s.tube(STEEL, 5, new double[] {r, r * 0.86}, a, b);
        s.tube(STEEL, 5, new double[] {r * 0.98, r * 0.78}, b, c);
        s.tube(STEEL, 5, new double[] {r * 0.90, 0.02}, c, d);
        s.cone(BRONZE, 5, b, r * 1.12, p(b[0] + (c[0] - b[0]) * 0.16, b[1] + (c[1] - b[1]) * 0.16,
                b[2] + (c[2] - b[2]) * 0.16), r * 1.12);
    }

    /** 王笏（前後に通る）を握る手。 */
    private static void fist(Sculpture s) {
        s.chamfer(STEEL, 0.8, -9.3, -2.1, 2.1, -6.9, 2.1, 0.5);
        for (int i = 0; i < 4; i++) {
            double z = -1.68 + i * 1.12;
            finger(s, 0.60, p(1.3, -7.0, z), p(-1.1, -6.75, z), p(-1.75, -8.6, z), p(0.4, -9.75, z));
            s.tube(STEEL, 5, new double[] {0.58, 0.54}, p(1.5, -9.0, z), p(-0.5, -9.5, z));
            thorn(s, 0.34, p(1.7, -7.0, z), p(2.4, -6.7, z), p(2.9, -6.0, z));
        }
        finger(s, 0.62, p(1.3, -7.6, 1.9), p(0.3, -7.2, 2.75), p(-1.0, -7.3, 2.9), p(-2.2, -8.2, 2.5));
        // 金の指輪
        s.cone(BRONZE, 6, p(-1.15, -7.5, 0.56), 0.72, p(-1.3, -7.95, 0.56), 0.72);
        s.cone(AURUM, 5, p(-1.9, -7.6, 0.56), 0.28, p(-2.2, -7.6, 0.56), 0.12);
    }

    /** 力を抜いて垂らした手。 */
    private static void hangingHand(Sculpture s) {
        s.hull(STEEL, p(-0.75, -7.3, -1.35), p(0.8, -7.3, -1.35), p(-0.75, -7.3, 1.35), p(0.8, -7.3, 1.35),
                p(-0.7, -10.0, -1.9), p(0.7, -10.0, -1.9), p(-0.7, -10.0, 1.9), p(0.7, -10.0, 1.9),
                p(1.15, -8.7, 0));
        for (int i = 0; i < 4; i++) {
            double z = -1.55 + i * 1.03;
            double k = i == 1 || i == 2 ? 1.0 : 0.84;
            finger(s, 0.52, p(0.1, -9.8, z), p(0.15, -9.8 - 1.8 * k, z * 1.12), p(-0.5, -9.8 - 3.2 * k, z * 1.18),
                    p(-1.6, -9.8 - 4.5 * k, z * 1.2));
            thorn(s, 0.28, p(0.75, -9.8, z), p(1.35, -9.5, z), p(1.75, -8.8, z));
        }
        finger(s, 0.56, p(-0.1, -8.0, 1.3), p(-0.5, -9.0, 2.35), p(-1.0, -10.2, 2.85), p(-1.8, -11.6, 2.7));
        s.cone(BRONZE, 6, p(0.13, -10.7, 0.53), 0.66, p(0.14, -11.1, 0.54), 0.66);
        s.cone(AURUM, 5, p(0.6, -10.9, 0.53), 0.26, p(0.95, -10.9, 0.53), 0.12);
    }

    // ------------------------------------------------------------------ 足

    private static void thigh(Sculpture s) {
        Relief leg = new Relief(s, 0.95, new double[] {-13.0, 2.0, 2.1}, new double[] {-6.6, 2.5, 2.7},
                new double[] {1.0, 2.8, 3.0});
        leg.ring(FRAME, 0, 1, 10, 3, 0.4);
        for (int row = 0; row < 4; row++) {
            for (int i = 0; i < 4; i++) {
                double a = -48 + i * 50 + row * 16;
                double[] at = leg.at(a, 0.82 - row * 0.19, 0.15);
                s.at(at[0], at[1], at[2], 0, a, 0, () -> s.at(0, 0, 0, 171, 0, 0,
                        () -> leaf(s, OBSIDIAN, 4.8, 1.45, 0.5, -0.2)));
            }
        }
        briar(s, leg, -60, 240, 0.72, 0.12, 0.03, 4, 17, 0.18, 0.6);
    }

    private static void shin(Sculpture s) {
        Relief greave = new Relief(s, 0.90, new double[] {-11.2, 1.65, 1.7, 0, 0.3},
                new double[] {-9.2, 1.75, 1.9, 0, 0.5}, new double[] {-6.6, 2.15, 2.35, -0.1, 0.6},
                new double[] {-3.8, 2.55, 2.75, -0.2, 0.7}, new double[] {-1.0, 2.35, 2.5, 0, 0.6},
                new double[] {1.4, 2.15, 2.25, 0, 0.4});
        greave.ring(OBSIDIAN, 0, 1, 14, 5, 0.45);
        // 膝。重ねた3枚の刃と、上へ跳ねる棘
        for (int i = -1; i <= 1; i++) {
            double[] at = greave.at(i * 40, 0.84, 0.2);
            double tall = i == 0 ? 5.2 : 4.0;
            double turn = i * 40;
            s.at(at[0], at[1], at[2], 0, turn, 0, () -> {
                s.at(0, 0, 0, 10, 0, 0, () -> leaf(s, OBSIDIAN, tall, 1.3, 0.8, -0.4));
                s.at(0, 0.3, 0, 172, 0, 0, () -> leaf(s, OBSIDIAN, tall * 0.8, 1.25, 0.7, -0.2));
            });
        }
        // すねの板
        for (int row = 0; row < 4; row++) {
            for (int i = 0; i < 4; i++) {
                double a = -66 + i * 44 + (row % 2) * 20;
                double[] at = greave.at(a, 0.64 - row * 0.15, 0.12);
                s.at(at[0], at[1], at[2], 0, a, 0, () -> s.at(0, 0, 0, 172, 0, 0,
                        () -> leaf(s, OBSIDIAN, 3.4, 1.05, 0.5, -0.2)));
            }
        }
        briar(s, greave, 30, 520, 0.08, 0.72, 0.03, 4, 24, 0.18, 0.55);
        for (int i = 0; i < 3; i++) {
            double[] q = greave.at(150 + i * 14, 0.80 - i * 0.2, 0);
            s.tube(STEEL, 4, new double[] {0.5, 0.28, 0}, q, p(q[0] * 1.3, q[1] + 0.8, q[2] * 1.45),
                    p(q[0] * 1.4, q[1] + 2.0 - i * 0.3, q[2] * 1.8));
        }
        // 鉄靴。細く尖った爪先へ、板を重ねる
        double f = -MadKingDefinition.rig().part("左すね").appearance().scale().y() * 16;
        double[][] toes = {{-2.6, 1.55, 2.2}, {-0.9, 1.95, 2.55}, {0.9, 2.0, 2.05}, {2.5, 1.85, 1.55},
                {4.0, 1.45, 1.1}, {5.4, 0.85, 0.7}, {7.6, 0.04, 0.25}};
        for (int i = 0; i + 1 < toes.length; i++) {
            double[] a = toes[i];
            double[] b = toes[i + 1];
            double lift = i == 0 ? 0 : 0.16;
            s.hull(OBSIDIAN, p(-a[1] - lift * 0.5, f, a[0]), p(a[1] + lift * 0.5, f, a[0]),
                    p(-a[1] * 0.82, f + a[2] * 0.62 + lift, a[0]), p(a[1] * 0.82, f + a[2] * 0.62 + lift, a[0]),
                    p(0, f + a[2] + lift, a[0]), p(-b[1], f, b[0]), p(b[1], f, b[0]),
                    p(-b[1] * 0.82, f + b[2] * 0.62, b[0]), p(b[1] * 0.82, f + b[2] * 0.62, b[0]),
                    p(0, f + b[2], b[0]));
        }
        s.both(() -> {
            thorn(s, 0.30, p(1.6, f + 1.2, -0.4), p(2.4, f + 1.6, -0.8), p(2.9, f + 2.6, -1.4));
            thorn(s, 0.24, p(1.7, f + 0.9, 1.4), p(2.3, f + 1.2, 1.2), p(2.7, f + 1.9, 0.9));
        });
        s.tube(STEEL, 4, new double[] {0.8, 0.45, 0}, p(0, f + 1.0, -2.4), p(0, f + 1.4, -3.6),
                p(0, f + 2.6, -4.6));
    }

    // ------------------------------------------------------------------ 王笏

    /**
     * 王笏。手元（原点）から −Y へ伸びる。先は三日月の爪が籠を作り、中に青紫の光を抱く。
     * 石突は、稲妻を閉じ込めた結晶の槍になっている。
     */
    private static void sceptre(Sculpture s) {
        Relief shaft = new Relief(s, 1, new double[] {-19.5, 0.62, 0.62}, new double[] {-10, 0.72, 0.72},
                new double[] {0, 0.66, 0.66}, new double[] {8.6, 0.72, 0.72});
        shaft.ring(OBSIDIAN, 0, 1, 8, 6, 0.4);
        briar(s, shaft, 0, 1500, 0.05, 0.60, 0.004, 5, 46, 0.13, 0.12);
        for (double y : new double[] {2.8, -2.9, -8.0, -13.2}) {
            s.cone(BRONZE, 8, p(0, y + 0.55, 0), 0.82, p(0, y, 0), 1.12);
            s.cone(BRONZE, 8, p(0, y, 0), 1.12, p(0, y - 0.55, 0), 0.82);
        }

        // 首。尖った輪を積み重ねた塔
        double[][] collars = {{-16.4, 1.35, 5}, {-17.8, 1.7, 6}, {-19.2, 2.0, 7}};
        for (double[] c : collars) {
            s.cone(BRONZE, 8, p(0, c[0] + 0.7, 0), c[1] * 0.62, p(0, c[0], 0), c[1]);
            s.cone(BRONZE, 8, p(0, c[0], 0), c[1], p(0, c[0] - 0.7, 0), c[1] * 0.58);
            for (int i = 0; i < c[2]; i++) {
                double a = 360 * i / c[2] + c[0] * 20;
                s.at(0, c[0], 0, 0, a, 0, () -> thorn(s, 0.36, p(0, 0, c[1] * 0.8), p(0, 0.1, c[1] + 0.7),
                        p(0, -1.0, c[1] + 1.2)));
            }
        }
        // 籠。大きな三日月の爪2本と、前後の細い肋2本
        for (int i = 0; i < 4; i++) {
            boolean main = i % 2 == 0;
            s.at(0, 0, 0, 0, 90 * i, 0, () -> {
                double[][] line = main
                        ? new double[][] {{0.9, -19.8}, {2.7, -20.9}, {3.9, -22.8}, {4.3, -25.2}, {3.9, -27.6},
                                {2.9, -29.6}, {1.5, -31.2}}
                        : new double[][] {{0.8, -19.8}, {2.0, -20.9}, {2.8, -22.6}, {3.0, -24.6}, {2.6, -26.4},
                                {1.8, -27.8}, {0.9, -28.8}};
                double[] wide = main ? new double[] {0.7, 0.95, 1.0, 0.92, 0.74, 0.48, 0.03}
                        : new double[] {0.5, 0.55, 0.55, 0.48, 0.38, 0.24, 0.02};
                double[][][] claw = new double[line.length][][];
                for (int j = 0; j < line.length; j++) {
                    double[] before = line[Math.max(0, j - 1)];
                    double[] after = line[Math.min(line.length - 1, j + 1)];
                    double tx = after[0] - before[0];
                    double ty = after[1] - before[1];
                    double length = Math.hypot(tx, ty);
                    double nx = -ty / length;
                    double ny = tx / length;
                    double w = wide[j];
                    claw[j] = new double[][] {p(line[j][0] - nx * w * 0.7, line[j][1] - ny * w * 0.7, 0),
                            p(line[j][0], line[j][1], w * 0.72),
                            p(line[j][0] + nx * w * 0.7, line[j][1] + ny * w * 0.7, 0),
                            p(line[j][0], line[j][1], -w * 0.72)};
                }
                s.ribbon(OBSIDIAN, claw, false, false);
                for (int j = 1; j < 6; j++) {
                    double[] q = line[j];
                    double out = main ? 1.7 : 1.0;
                    double rise = (3 - j) * 0.45;
                    thorn(s, main ? 0.42 : 0.28, p(q[0] + wide[j] * 0.3, q[1], 0),
                            p(q[0] + wide[j] + out * 0.45, q[1] + rise * 0.6, 0),
                            p(q[0] + wide[j] + out, q[1] + rise - 0.9, 0));
                }
            });
        }
        // 光の核。結晶の芯と、籠へ伸びる稲妻
        s.cone(AMETHYST, 7, p(0, -21.6, 0), 0.5, p(0, -23.6, 0), 1.55);
        s.cone(AMETHYST, 7, p(0, -23.6, 0), 1.55, p(0, -25.0, 0), 1.45);
        s.cone(AMETHYST, 7, p(0, -25.0, 0), 1.45, p(0, -27.2, 0), 0.42);
        s.cone(AMETHYST, 5, p(0, -26.6, 0), 0.52, p(0, -34.6, 0), 0);
        Random random = new Random(3);
        for (int i = 0; i < 12; i++) {
            double a = i * 137.5;
            double y = -21.6 - i * 0.55;
            double x = Math.cos(Math.toRadians(a));
            double z = Math.sin(Math.toRadians(a));
            s.tube(AMETHYST, 3, new double[] {0.16, 0.13, 0.10, 0}, p(x * 1.0, y - 0.6, z * 1.0),
                    p(x * 1.8, y + random.nextDouble() - 0.8, z * 1.8),
                    p(x * 2.5, y + random.nextDouble() * 1.6 - 1.2, z * 2.2),
                    p(x * 3.2, y + random.nextDouble() * 1.6 - 1.4, z * 2.7));
        }

        // 石突。茨の座と、結晶の槍
        s.cone(BRONZE, 8, p(0, 8.0, 0), 0.8, p(0, 8.8, 0), 1.6);
        s.cone(BRONZE, 8, p(0, 8.8, 0), 1.6, p(0, 9.6, 0), 1.2);
        for (int i = 0; i < 6; i++) {
            s.at(0, 0, 0, 0, 60 * i, 0, () -> thorn(s, 0.36, p(0, 8.9, 1.2), p(0, 9.6, 2.1), p(0, 11.0, 2.4)));
        }
        double[][] spear = {{9.4, 0.7, 0.5}, {10.8, 1.7, 0.95}, {12.4, 1.95, 1.0}, {15.0, 1.25, 0.7},
                {18.2, 0.02, 0.02}};
        double[][][] sections = new double[spear.length][][];
        for (int i = 0; i < spear.length; i++) {
            double[] q = spear[i];
            sections[i] = new double[][] {p(-q[1], q[0], 0), p(-q[1] * 0.4, q[0], q[2]), p(q[1] * 0.4, q[0], q[2]),
                    p(q[1], q[0], 0), p(q[1] * 0.4, q[0], -q[2]), p(-q[1] * 0.4, q[0], -q[2])};
        }
        s.ribbon(AMETHYST, sections, false, false);
        s.both(() -> {
            for (int i = 0; i < 3; i++) {
                double y = 11.0 + i * 1.5;
                double x = 1.75 - i * 0.2;
                s.hull(AMETHYST, p(x, y - 0.6, 0), p(x - 0.2, y + 0.5, 0.25), p(x - 0.2, y + 0.5, -0.25),
                        p(x - 0.3, y - 0.2, 0.3), p(x + 0.9, y + 1.2, 0));
            }
        });
    }

    // ------------------------------------------------------------------ 外套

    private static final double CAPE = MadKingDefinition.CAPE_LENGTH * 16;

    /**
     * 外套。肩から落ち、裾は何本もの長い切れ端に裂けて流れる。
     *
     * @param hem 裾（下半分）か
     */
    private static void cape(Sculpture s, boolean hem) {
        if (!hem) {
            int across = 26;
            int up = 6;
            double[][][] outer = new double[up + 1][across + 1][];
            double[][][] inner = new double[up + 1][across + 1][];
            for (int v = 0; v <= up; v++) {
                double down = 1 - (double) v / up;
                for (int u = 0; u <= across; u++) {
                    double k = (double) u / across * 2 - 1;
                    outer[v][u] = drape(k, down, 0);
                    inner[v][across - u] = drape(k, down, 0.34);
                }
            }
            s.shell(SHROUD, outer, 0.17, false, false);
            s.shell(TATTER, inner, 0.17, false, false);
            // 肩から垂れる、細い切れ端
            for (int i = 0; i < 6; i++) {
                double k = (i - 2.5) / 2.5 * 0.95;
                rag(s, k, 0.12 + 0.10 * (i % 3), 0.62, 0.075, -0.9 - 0.3 * (i % 2), i + 20);
            }
            return;
        }
        // 裾は1枚の布にせず、幅も長さも違う切れ端を重ねる
        double[] length = {1.05, 0.80, 1.22, 0.92, 1.30, 1.02, 1.18, 0.86, 1.26, 0.98, 1.12};
        for (int i = 0; i < length.length; i++) {
            double k = (i / (length.length - 1.0) * 2 - 1) * 0.86;
            rag(s, k, 0.93, 1.0 + length[i], 0.135, i % 2 == 0 ? 0.25 : 0.60, i);
        }
        for (int i = 0; i < 10; i++) {
            double k = ((i + 0.5) / 10 * 2 - 1) * 0.90;
            rag(s, k, 0.95, 1.55 + 0.30 * ((i * 3) % 5) / 4.0, 0.085, 0.9 - 1.5 * (i % 2), i + 40);
        }
    }

    /**
     * 外套の切れ端1本。{@code from} から {@code to} まで垂れ、先は2つに裂ける。
     *
     * @param k     横の位置（−1〜1）
     * @param half  半分の幅（横の位置の割合）
     * @param depth 前後のずれ
     */
    private static void rag(Sculpture s, double k, double from, double to, double half, double depth,
                            int seed) {
        int up = to > 1 ? 8 : 5;
        int across = half > 0.1 ? 4 : 3;
        double[][][] outer = new double[up + 1][across + 1][];
        double shift = to > 1 ? 1 : 0;
        for (int v = 0; v <= up; v++) {
            double t = 1 - (double) v / up;
            double down = from + (to - from) * t;
            double drift = Math.sin(seed * 1.9) * 0.10 * t * t;
            for (int u = 0; u <= across; u++) {
                double w = (double) u / across * 2 - 1;
                double thin = half * (1 - 0.62 * t * t) * (0.86 + 0.14 * Math.sin(t * 9 + seed));
                double notch = Math.abs(w) < 0.4 ? 0.10 * (to - from) : 0;
                double reach = down - (t > 0.99 ? notch + 0.05 * (to - from) * ((u + seed) % 2) : 0);
                double[] q = drape(k + drift + w * thin, reach, 0);
                double flutter = Math.sin(t * 5.2 + seed * 1.3 + w) * 1.1 * t;
                outer[v][u] = p(q[0], q[1] + shift * CAPE, q[2] - depth * Math.min(1, t * 4 + 0.6)
                        - flutter - 1.6 * t * t * (0.5 + 0.5 * Math.sin(seed * 2.7)));
            }
        }
        s.shell(TATTER, outer, 0.16, false, true);
    }

    /**
     * 外套の1点。
     *
     * @param k    横の位置（−1〜1）
     * @param down 付け根からの割合（1 で上半分の下端、2 で裾）
     * @param lift 体の側（+Z）へずらす量
     */
    private static double[] drape(double k, double down, double lift) {
        double half = 8.2 + 3.0 * down + 3.0 * down * down;
        double folds = Math.sin(k * 14.5 + 0.6) * (0.20 + 0.66 * down)
                + Math.sin(k * 6.3) * (0.10 + 0.40 * down);
        // 肩に沿って前へ回り込む
        double wrap = k * k * (4.2 - 0.6 * down);
        // 格子の横×上が後ろ（−Z）を向くよう、x は逆に進める
        return p(-k * half, -down * CAPE, folds + wrap + lift);
    }
}
