package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Sculpture.p;
import static jp.mcserver.core.raid.Sculpture.Finish.CORD;
import static jp.mcserver.core.raid.Sculpture.Finish.FRAY;
import static jp.mcserver.core.raid.Sculpture.Finish.LINEN;
import static jp.mcserver.core.raid.Sculpture.Finish.MIRE;
import static jp.mcserver.core.raid.Sculpture.Finish.SCRIPT;
import static jp.mcserver.core.raid.Sculpture.Finish.TAR;
import static jp.mcserver.core.raid.Sculpture.Finish.VISAGE;
import static jp.mcserver.core.raid.Sculpture.Finish.WITHER;

import java.util.Random;
import jp.mcserver.core.raid.Sculpture.Finish;
import jp.mcserver.core.raid.Sculpture.Weave;

/**
 * 不帰の巡礼者に従う、葬列の亡者（`raid_species.md` §4）。
 *
 * <p>名も顔も失くした者たちである。<b>10体とも同じ体を持ち</b>（{@link #body}）、面の傷・姿勢・
 * 持ち物・わずかな色味だけが違う（{@link Trait}）。
 *
 * <p>1体が1つのモデルで、体は動かない。原点は足元の床、+Z が進む向き、1ブロック16単位。
 * 背は約2.1ブロック。
 *
 * <p>列には最大12体が並び、クライアントは表示体の面を毎フレーム積み直す。そのため<b>1体1,600面以下</b>に
 * 抑え（{@link #LIMIT}）、襞の細部・汚れ・ひびは絵に持たせる。
 */
final class PilgrimShades {

    private PilgrimShades() {
    }

    /** 1単位あたりの画素数。 */
    static final int DENSITY = 7;
    /** 1体の面の数の上限。 */
    static final int LIMIT = 1600;

    /**
     * 個体差。
     *
     * @param nod    頭のうつむき・向き・傾げ（度）
     * @param stoop  背の曲がり。1 で頭が約4単位前へ出る
     * @param sway   体の傾き。正で個体の左へ
     * @param drop   肩布の裾を下げる長さ
     * @param joined 両手を前で重ねるか
     * @param face   面の傷。0 が無傷、1 が縦の割れ、2 が欠けたこめかみ
     * @param dress  この者だけの持ち物
     */
    private record Trait(long seed, double nod, double turn, double roll, double stoop, double sway, double drop,
                         boolean joined, int face, java.util.function.Consumer<Sculpture> dress) {
    }

    static Sculpture of(Procession.Shade shade) {
        long seed = 100 + shade.ordinal();
        Trait trait = switch (shade) {
            case PLAIN -> new Trait(seed, 3, 0, 0, 0, 0, 0, false, 0, s -> { });
            case CRACKED -> new Trait(seed, 6, 10, -5, 0.15, 0.3, 0, false, 1, s -> { });
            case HOODED -> new Trait(seed, 9, 0, 3, 0.2, 0, 0, false, 0, PilgrimShades::hood);
            case JOINED -> new Trait(seed, 14, 0, 0, 0.3, 0, 0, true, 0, s -> { });
            case MANTLED -> new Trait(seed, 4, -8, 3, 0, -0.3, 3.6, false, 0, PilgrimShades::patches);
            case SMALL -> new Trait(seed, -5, 6, 7, 0, 0.2, 0, true, 0, s -> { });
            case BEADED -> new Trait(seed, 8, 0, -3, 0.1, 0, 0, false, 0, PilgrimShades::rosary);
            case BOUND -> new Trait(seed, 5, -12, 9, 0.1, 0.5, 0, false, 2, PilgrimShades::ropes);
            case SEALED -> new Trait(seed, 5, 0, 0, 0, 0, 0, false, 0, s -> { });
            case STOOPED -> new Trait(seed, 12, 5, -4, 1, 0, 0.6, false, 2, s -> { });
        };
        double size = shade == Procession.Shade.SMALL ? 0.80 : 1;
        return KnightSculpture.build(s -> {
            s.lean();
            // 色味の差はごくわずかにとどめる。彩度は上げない
            switch (shade) {
                case CRACKED -> s.dyed(0.93, 0.95, 0.97, seed);
                case HOODED -> s.dyed(0.86, 0.85, 0.83, seed);
                case JOINED -> s.dyed(1.02, 1.00, 0.96, seed);
                case MANTLED -> s.dyed(0.80, 0.81, 0.80, seed);
                case SMALL -> s.dyed(1.04, 1.04, 1.03, seed);
                case BEADED -> s.dyed(0.95, 0.91, 0.86, seed);
                case BOUND -> s.dyed(0.88, 0.90, 0.88, seed);
                case STOOPED -> s.dyed(0.84, 0.79, 0.74, seed);
                default -> s.dyed(1, 1, 1, seed);
            }
            s.bent(q -> {
                // 腰から上だけが曲がる。裾は床から動かない
                double up = Math.max(0, q[1] / size - 13) / 20;
                double ease = up * up;
                return p(q[0] + trait.sway * ease * 2.2, q[1] - trait.stoop * ease * 2.6,
                        q[2] + trait.stoop * ease * 5.2);
            }, () -> s.scaled(size, size, size, () -> {
                body(s, trait);
                head(s, trait, shade == Procession.Shade.SMALL ? 1.14 : 1, shade == Procession.Shade.SEALED);
                trait.dress.accept(s);
            }));
        });
    }

    // ------------------------------------------------------------------ 共通の体

    private static void body(Sculpture s, Trait trait) {
        Random random = new Random(trait.seed);
        double phase = trait.seed * 1.7;
        mire(s, random, phase);
        apron(s, random);
        robe(s, random, phase);
        for (int side = -1; side <= 1; side += 2) {
            stole(s, side, random, phase);
            sleeve(s, side, trait.joined, random, phase + side);
        }
        shawl(s, trait.drop, random, phase);
        cowl(s);
        flap(s, random);
        // 首。筋の浮いた、干からびた肌
        s.tube(WITHER, 7, new double[] {1.9, 1.7, 1.05, 0.72, 0.80}, p(0, 24.2, 0.5), p(0, 26.2, 0.3), p(0, 27.8, -0.1),
                p(0, 29.4, -0.2), p(0, 31.4, -0.1));
        for (int side = -1; side <= 1; side += 2) {
            s.tube(WITHER, 3, new double[] {0.16, 0.24, 0.20, 0.14}, p(side * 0.30, 26.6, 1.75), p(side * 0.52, 28.0, 0.85),
                    p(side * 0.60, 29.4, 0.35), p(side * 0.74, 31.0, -0.05));
        }
    }

    /** 泥に浸かって固まった、いちばん下の衣。裾は床へ溶けて広がる。 */
    private static void mire(Sculpture s, Random random, double phase) {
        double[][] rows = {{0.10, 4.9, 4.2}, {0.85, 4.0, 3.4}, {2.8, 3.42, 2.82}, {8.0, 3.05, 2.3}};
        int around = 24;
        double[] spread = new double[around];
        for (int u = 0; u < around; u++) {
            spread[u] = (u % 2 == 0 ? 0.86 : 1.06) + 0.22 * random.nextDouble();
        }
        double[][][] grid = new double[rows.length][around][];
        for (int v = 0; v < rows.length; v++) {
            double open = 1 - (double) v / (rows.length - 1);
            for (int u = 0; u < around; u++) {
                double a = 2 * Math.PI * u / around;
                double fold = 1 + 0.10 * open * Math.sin(a * 7 + phase);
                double reach = v == 0 ? spread[u] : 1;
                grid[v][u] = p(Math.sin(a) * rows[v][1] * fold * reach, rows[v][0], Math.cos(a) * rows[v][2] * fold * reach);
            }
        }
        s.shell(MIRE, grid, 0.22, true, false);
        // 床へ伸びる、根のような切れ端
        int count = 14;
        for (int i = 0; i < count; i++) {
            double a = 2 * Math.PI * (i + 0.7 * random.nextDouble()) / count;
            double length = 1.2 + 2.0 * Math.pow(random.nextDouble(), 1.3);
            double wide = 0.55 + 0.45 * random.nextDouble();
            double curl = (random.nextDouble() - 0.5) * 0.35;
            double[][][] rag = new double[4][2][];
            for (int v = 0; v < 4; v++) {
                double t = 1 - v / 3.0;
                double b = a + curl * t;
                double r = 1 + (length * t) / 4.2;
                double x = Math.sin(b) * 4.1 * r;
                double z = Math.cos(b) * 3.5 * r;
                double half = wide * (1 - 0.90 * Math.pow(t, 1.4));
                for (int u = 0; u < 2; u++) {
                    double w = (u * 2 - 1) * half;
                    rag[v][u] = p(x + Math.cos(b) * w, 0.14 + 0.75 * Math.pow(1 - t, 2),
                            z - Math.sin(b) * w);
                }
            }
            s.shell(MIRE, rag, 0.10, false, false);
        }
    }

    /** 前の合わせから覗く、濡れたように黒い前垂れと、結び目から下がる紐。 */
    private static void apron(Sculpture s, Random random) {
        int up = 5;
        int across = 4;
        double[][][] grid = new double[up + 1][across + 1][];
        for (int v = 0; v <= up; v++) {
            double y = 1.6 + 23.2 * v / up;
            double front = front(Math.max(5, y)) - 0.30;
            for (int u = 0; u <= across; u++) {
                double x = 2.6 * u / across - 1.3;
                grid[v][u] = p(x, y, front + 0.13 * (u % 2) - 0.12 * x * x);
            }
        }
        s.shell(TAR, grid, 0.2, false, false);
        double top = 22.3;
        s.tube(TAR, 4, new double[] {0.17, 0.20, 0.17}, p(-1.15, top + 0.15, front(top) - 0.12), p(0, top - 0.10, front(top) + 0.12),
                p(1.15, top + 0.15, front(top) - 0.12));
        s.tube(TAR, 5, new double[] {0.16, 0.44, 0.18}, p(-0.44, top, front(top) + 0.18), p(0, top, front(top) + 0.28),
                p(0.44, top, front(top) + 0.18));
        for (int i = 0; i < 4; i++) {
            double x = -0.60 + 0.40 * i;
            double end = 6.5 + 7.5 * random.nextDouble();
            double[][] path = new double[4][];
            for (int k = 0; k < 4; k++) {
                double t = k / 3.0;
                double y = top - 0.2 + (end - top) * t;
                path[k] = p(x * (0.25 + 0.95 * Math.min(1, t * 2.2)) + 0.07 * Math.sin(i * 2 + t * 7), y, front(y) - 0.02);
            }
            s.tube(TAR, 3, new double[] {0.12, 0.17, 0.15, 0.06}, path);
        }
    }

    /** 長衣の太さ。{@code y} の高さでの横と奥行き。 */
    private static double[] girth(double y) {
        double low = Math.max(0, Math.min(1, 1 - (y - 5) / 20));
        return new double[] {2.75 + 1.05 * Math.pow(low, 1.3), 2.0 + 1.10 * Math.pow(low, 1.2)};
    }

    private static double front(double y) {
        return girth(y)[1];
    }

    /** 長衣の表面の点。{@code a} は正面を 0 とした角（ラジアン）、{@code lift} は外へ浮かせる長さ。 */
    private static double[] robeAt(double a, double y, double phase, double lift) {
        double[] g = girth(y);
        double low = Math.max(0, Math.min(1, 1 - (y - 5) / 20));
        double quiet = Math.min(1, Math.max(0, Math.abs(Math.abs(a > Math.PI ? a - 2 * Math.PI : a)) - 0.75) / 0.5);
        double fold = 1 + (0.03 + 0.075 * low) * quiet * Math.sin(a * 7 + phase);
        double cos = Math.cos(a);
        return p(Math.sin(a) * (g[0] * fold + lift), y,
                Math.signum(cos) * Math.pow(Math.abs(cos), 0.75) * (g[1] * fold + lift));
    }

    /** 前の開いた長衣。裾は裂け、下ほど泥を吸っている。 */
    private static void robe(Sculpture s, Random random, double phase) {
        int up = 5;
        int across = 20;
        double gap = 0.27;
        double[][][] grid = new double[up + 1][across + 1][];
        double[] ragged = new double[across + 1];
        for (int u = 0; u <= across; u++) {
            ragged[u] = (u % 2) * 0.55 + 1.5 * Math.pow(random.nextDouble(), 2);
        }
        for (int v = 0; v <= up; v++) {
            double t = (double) v / up;
            for (int u = 0; u <= across; u++) {
                double a = gap + (2 * Math.PI - 2 * gap) * u / across;
                double y = 4.7 + 19.3 * t + ragged[u] * Math.pow(1 - t, 5);
                grid[v][u] = robeAt(a, y, phase, 0);
            }
        }
        s.shell(LINEN, grid, 0.22, false, false);
    }

    /** 合わせの両側へ垂れる、文字の織り込まれた長い帯。 */
    private static void stole(Sculpture s, int side, Random random, double phase) {
        int up = 6;
        int across = 2;
        double hem = 4.1 + 0.9 * random.nextDouble();
        double[][][] grid = new double[up + 1][across + 1][];
        double[][][] cloth = new double[up + 1][across + 1][];
        for (int v = 0; v <= up; v++) {
            double t = (double) v / up;
            for (int u = 0; u <= across; u++) {
                double w = (double) u / across;
                double a = side > 0 ? 0.25 + 0.44 * w : -0.69 + 0.44 * w;
                double y = hem + (25 - hem) * t + (v == 0 ? 0.7 * random.nextDouble() : 0);
                double wave = 0.05 * Math.sin(t * 9 + phase + side);
                grid[v][u] = robeAt(a + wave * (1 - t) * 0.5, y, phase, 0.17 + 0.07 * Math.sin(w * Math.PI) + 0.10 * (1 - t));
                cloth[v][u] = new double[] {side > 0 ? 1 : 2, (w - 0.5) * 1.45, y, 0};
            }
        }
        s.shell(SCRIPT, grid, new Weave(LINEN, cloth), 0.12, false, false);
    }

    // ------------------------------------------------------------------ 袖

    /** 広く垂れる袖1本。袖口の下は黒く裂け、文字の帯と糸が膝の下まで垂れる。 */
    private static void sleeve(Sculpture s, int side, boolean joined, Random random, double phase) {
        double[] shoulder = p(side * 2.45, 26.2, -0.1);
        double[] elbow = joined ? p(side * 4.0, 20.4, 0.6) : p(side * 3.3, 20.4, 0);
        double[] cuff = joined ? p(side * 2.55, 15.9, 3.1) : p(side * 4.35, 14.7, 0.5);
        int up = 4;
        int around = 14;
        double[][][] grid = new double[up + 1][around][];
        double[] rim = new double[around];
        for (int u = 0; u < around; u++) {
            rim[u] = 0.14 * random.nextDouble();
        }
        for (int v = 0; v <= up; v++) {
            double t = 0.84 * v / up;   // 肩は肩布に隠れる
            for (int u = 0; u < around; u++) {
                double[] q = sleeveAt(cuff, elbow, shoulder, t, 2 * Math.PI * u / around, phase, 0);
                q[1] += rim[u] * (v == 0 ? 1 : 0);
                grid[v][u] = q;
            }
        }
        s.shell(LINEN, grid, 0.2, true, false);
        // 折り返した袖口
        double[][][] fold = new double[2][around][];
        for (int v = 0; v < 2; v++) {
            for (int u = 0; u < around; u++) {
                fold[v][u] = sleeveAt(cuff, elbow, shoulder, -0.02 + 0.075 * v, 2 * Math.PI * u / around, phase, v == 0 ? 0.24 : 0.10);
                fold[v][u][1] += rim[u] * (v == 0 ? 0.8 : 0.4);
            }
        }
        s.shell(LINEN, fold, 0.14, true, false);

        // 袖口から下の、黒く朽ちた布。前の内側を空け、手を見せる
        for (int layer = 0; layer < 2; layer++) {
            int across = 8 - 2 * layer;
            int rows = 3;
            double from = side > 0 ? 28 : 75;
            double to = side > 0 ? 285 : 332;
            double[][][] rag = new double[rows + 1][across + 1][];
            for (int u = 0; u <= across; u++) {
                double w = (double) u / across;
                double a = Math.toRadians(from + (to - from) * w);
                double end = (joined ? 9.5 : 8.0) + 1.6 * layer + (u % 2) * 1.5 + 2.4 * random.nextDouble();
                for (int v = 0; v <= rows; v++) {
                    double t = (double) v / rows;
                    double[] q = sleeveAt(cuff, elbow, shoulder, 0.03, a, phase, -0.14 - 0.42 * layer);
                    double y = end + (q[1] + 0.2 - end) * t;
                    double hang = 1 - t;
                    double pinch = 1 - 0.24 * hang;
                    rag[v][u] = p(cuff[0] + (q[0] - cuff[0]) * pinch + 0.18 * hang * Math.sin(y * 1.1 + u), y,
                            cuff[2] + (q[2] - cuff[2]) * pinch + 0.18 * hang * Math.cos(y * 0.9 + u * 2));
                }
            }
            s.shell(FRAY, rag, 0.12, false, false);
        }
        // 文字の帯
        double[] turns = side > 0 ? new double[] {-12, 48, 118} : new double[] {12, -48, -118};
        for (int i = 0; i < turns.length; i++) {
            double a = Math.toRadians(turns[i]);
            double[] top = sleeveAt(cuff, elbow, shoulder, 0.02, a, phase, 0.02);
            strip(s, top, a, 0.42, 4.0 + 2.8 * random.nextDouble(), 0, 3 + i, random);
        }
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(side * (15 + 62 * i));
            double[] top = sleeveAt(cuff, elbow, shoulder, 0.02, a, phase, -0.05);
            double end = 3.6 + 5 * random.nextDouble();
            double drift = random.nextDouble() - 0.5;
            s.tube(FRAY, 3, new double[] {0.09, 0.10, 0.06}, top, p(top[0] + 0.2 * drift, top[1] + (end - top[1]) * 0.5, top[2]),
                    p(top[0] + 0.4 * drift, end, top[2] + 0.1));
        }
        // 手
        if (joined) {
            s.tube(WITHER, 5, new double[] {0.62, 0.50, 0.44}, p(side * 2.6, 17.4, 3.0), p(side * 1.9, 16.4, 3.9), p(side * 1.35, 15.8, 4.4));
            hand(s, p(side * 1.35, 15.8, 4.4 + side * 0.16), p(-side * 0.86, -0.42, 0.20), p(0, -0.3, -1), 0.35);
        } else {
            s.tube(WITHER, 5, new double[] {0.62, 0.50, 0.44}, p(side * 4.0, 17.2, 0.6), p(side * 4.15, 15.6, 1.0), p(side * 4.2, 14.7, 1.15));
            hand(s, p(side * 4.2, 14.7, 1.15), p(-side * 0.06, -1, 0.12), p(-side, 0, -0.25), 0.22);
        }
    }

    /** 袖の表面の点。{@code t} は 0 が袖口、1 が肩。断面はいつも水平に置く。 */
    private static double[] sleeveAt(double[] cuff, double[] elbow, double[] shoulder, double t, double a, double phase,
                                     double lift) {
        double[] c = lerp(lerp(cuff, elbow, t), lerp(elbow, shoulder, t), t);
        double open = Math.max(0, 1 - t);
        double fold = 1 + 0.085 * open * Math.sin(a * 4 + phase) + 0.04 * Math.sin(a * 5 - phase + t * 4);
        double rx = (1.05 + 0.70 * Math.pow(open, 1.2)) * fold + lift;
        double rz = (1.40 + 0.95 * Math.pow(open, 1.1)) * fold + lift;
        return p(c[0] + Math.sin(a) * rx, c[1] - 0.35 * open * Math.cos(a), c[2] + Math.cos(a) * rz);
    }

    /** 垂れ下がる細い布。{@code a} は表の向く方角、{@code kind} は文字の並びの番号。 */
    private static void strip(Sculpture s, double[] top, double a, double half, double end, double forward, int kind, Random random) {
        int up = 5;
        double wave = random.nextDouble() * 6;
        double[][][] grid = new double[up + 1][2][];
        double[][][] cloth = new double[up + 1][2][];
        for (int v = 0; v <= up; v++) {
            double t = 1 - (double) v / up;
            double y = top[1] + (end - top[1]) * t;
            double out = 0.05 + 0.16 * Math.sin(wave + t * 5) * t + forward * t;
            double turn = a + 0.35 * t * Math.sin(wave + t * 3);
            for (int u = 0; u < 2; u++) {
                double w = (u * 2 - 1) * half * (1 - 0.18 * t);
                double tip = v == 0 ? 0.55 * random.nextDouble() : 0;
                grid[v][u] = p(top[0] + Math.sin(a) * out + Math.cos(turn) * w, y + tip,
                        top[2] + Math.cos(a) * out - Math.sin(turn) * w);
                cloth[v][u] = new double[] {kind, (u * 2 - 1) * 0.55, y, 0};
            }
        }
        s.shell(SCRIPT, grid, new Weave(SCRIPT, cloth), 0.08, false, true);
    }

    /** 骨ばった手。{@code reach} が指の向き、{@code palm} が手のひらの向き。{@code curl} は 0 で伸び、1 で握る。 */
    private static void hand(Sculpture s, double[] wrist, double[] reach, double[] palm, double curl) {
        double[] f = Sculpture.normalize(reach);
        double[] n = Sculpture.normalize(Sculpture.subtract(palm, Sculpture.scale(f, Sculpture.dot(palm, f))));
        double[] t = Sculpture.cross(n, f);
        s.hull(WITHER, on(wrist, f, t, n, -0.1, 0.36, 0.14), on(wrist, f, t, n, -0.1, -0.36, 0.14),
                on(wrist, f, t, n, -0.1, 0.36, -0.20), on(wrist, f, t, n, -0.1, -0.36, -0.20),
                on(wrist, f, t, n, 1.25, 0.60, 0.16), on(wrist, f, t, n, 1.25, -0.56, 0.16),
                on(wrist, f, t, n, 1.25, 0.56, -0.18), on(wrist, f, t, n, 1.25, -0.52, -0.18));
        for (int i = 0; i < 4; i++) {
            double z = 0.50 - i * 0.33;
            double k = i == 1 ? 1.12 : i == 3 ? 0.82 : 1;
            double[][] path = new double[4][];
            double fx = 1.15;
            double nx = 0;
            path[0] = on(wrist, f, t, n, fx, z, nx);
            double[] bones = {0.80 * k, 0.62 * k, 0.54 * k};
            for (int j = 0; j < 3; j++) {
                double a = Math.toRadians((8 + 14 * j) + curl * (46 + 34 * j) - i * 3);
                fx += Math.cos(a) * bones[j];
                nx += Math.sin(a) * bones[j];
                path[j + 1] = on(wrist, f, t, n, fx, z * (1 + 0.10 * (j + 1) * (1 - curl)), nx);
            }
            s.tube(WITHER, 3, new double[] {0.19, 0.18, 0.15, 0.06}, path);
        }
        s.tube(WITHER, 3, new double[] {0.21, 0.20, 0.16, 0.06}, on(wrist, f, t, n, 0.15, 0.40, 0.05),
                on(wrist, f, t, n, 0.75, 0.78, 0.16), on(wrist, f, t, n, 1.35, 0.88, 0.34), on(wrist, f, t, n, 1.85, 0.80, 0.52));
    }

    private static double[] on(double[] o, double[] f, double[] t, double[] n, double a, double b, double c) {
        return p(o[0] + f[0] * a + t[0] * b + n[0] * c, o[1] + f[1] * a + t[1] * b + n[1] * c,
                o[2] + f[2] * a + t[2] * b + n[2] * c);
    }

    private static double[] lerp(double[] a, double[] b, double t) {
        return p(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t);
    }

    // ------------------------------------------------------------------ 肩布

    /** 肩布の襟ぐり。前は胸元まで U の字に垂れ、うなじで高く立つ。 */
    private static double[] neckline(double a) {
        double back = 0.5 - 0.5 * Math.cos(a);
        double rise = 0.9 * Math.max(0, Math.sin(a)) * Math.sqrt(back);
        return p(Math.sin(a) * 1.50, 25.5 + 4.1 * Math.pow(back, 0.62) + rise, 2.45 - 4.0 * Math.pow(back, 0.85));
    }

    /** 肩から二の腕までを覆う布。前へ U の字の襞が重なる。 */
    private static void shawl(Sculpture s, double drop, Random random, double phase) {
        int up = 8;
        int around = 22;
        double[] ragged = new double[around];
        for (int u = 0; u < around; u++) {
            ragged[u] = 0.45 * random.nextDouble();
        }
        double[][][] grid = new double[up + 1][around][];
        for (int u = 0; u < around; u++) {
            double a = 2 * Math.PI * u / around;
            double sin = Math.sin(a);
            double cos = Math.cos(a);
            double back = 0.5 - 0.5 * cos;
            double flare = 1 + drop * 0.095;
            double[] hem = p(sin * 4.25 * flare, 23.2 + 0.5 * Math.abs(sin) - 0.9 * back - drop * (0.85 + 0.15 * back),
                    cos * 3.15 * (1 + drop * 0.03));
            double[] over = p(sin * 4.30, 25.3 + 2.3 * Math.pow(Math.max(back, Math.abs(sin) * 0.8), 0.8), cos * 3.45);
            double[] neck = neckline(a);
            for (int v = 0; v <= up; v++) {
                double t = (double) v / up;
                double[] q = lerp(lerp(hem, over, t), lerp(over, neck, t), t);
                double swell = Math.sqrt(Math.sin(Math.PI * Math.min(0.97, t + 0.04)));
                double fold = 0.21 * swell * Math.sin(2 * Math.PI * (2.1 * t + 0.30 * Math.sin(a + 0.7)) + phase)
                        + 0.09 * Math.sin(a * 6 + t * 6 + phase) * (1 - 0.6 * t);
                double[] out = Sculpture.normalize(p(sin, 0.15 + 0.75 * t, cos));
                grid[v][u] = p(q[0] + out[0] * fold, q[1] + out[1] * fold - (v == 0 ? ragged[u] : 0), q[2] + out[2] * fold);
            }
        }
        s.shell(LINEN, grid, 0.22, true, false);
        for (int i = 0; i < 5; i++) {
            double[] at = grid[0][random.nextInt(around)];
            double x = (random.nextDouble() - 0.5) * 0.4;
            s.tube(LINEN, 3, new double[] {0.07, 0.06, 0.02}, p(at[0], at[1] + 0.2, at[2]), p(at[0] * 1.02 + x, at[1] - 0.3, at[2] * 1.02),
                    p(at[0] * 1.03 + x * 1.6, at[1] - 0.6 - 0.5 * random.nextDouble(), at[2] * 1.03));
        }
    }

    /** 首を巻いて前へ垂れる、肩布の厚い縁。 */
    private static void cowl(Sculpture s) {
        int around = 18;
        for (int layer = 0; layer < 2; layer++) {
            double[][][] grid = new double[5][around][];
            for (int u = 0; u < around; u++) {
                double a = 2 * Math.PI * u / around;
                double back = 0.5 - 0.5 * Math.cos(a);
                double[] c = neckline(a);
                double r = layer == 0 ? 0.62 - 0.16 * back : 0.40 - 0.10 * back;
                double wide = layer == 0 ? 1.05 : 1.02;
                double drop = layer == 0 ? 0.25 : -0.62;
                for (int v = 0; v < 5; v++) {
                    double b = Math.toRadians(-95 + 265.0 * v / 4);
                    double roll = r * (1 + 0.12 * Math.sin(a * 5 + v * 1.4 + layer * 2));
                    double[] out = p(Math.sin(a), 0, Math.cos(a));
                    grid[v][u] = p(c[0] * wide + out[0] * Math.cos(b) * roll, c[1] - drop * (1 - 0.6 * back) + Math.sin(b) * roll,
                            c[2] + (layer == 0 ? 0.1 : -0.35) * (1 - back) + out[2] * Math.cos(b) * roll);
                }
            }
            s.shell(LINEN, grid, 0.12, true, false);
        }
    }

    /** 首を一周した布の端。個体の左の首筋に沿って、耳の後ろまで立ち上がる。 */
    private static void flap(Sculpture s, Random random) {
        double[][] path = {p(2.7, 26.6, 1.5), p(2.35, 28.4, 0.5), p(1.95, 30.2, -0.5), p(1.75, 31.6, -1.1),
                p(1.6, 32.7 + 0.5 * random.nextDouble(), -1.5)};
        double[] wide = {1.25, 1.10, 0.95, 0.75, 0.30};
        double[][][] grid = new double[path.length][3][];
        for (int v = 0; v < path.length; v++) {
            for (int u = 0; u < 3; u++) {
                double w = 1 - u;
                grid[v][u] = p(path[v][0] - 0.30 * Math.abs(w), path[v][1] + 0.35 * w * (v == 4 ? 1 : 0.4), path[v][2] + w * wide[v]);
            }
        }
        s.shell(LINEN, grid, 0.12, false, true);
    }

    // ------------------------------------------------------------------ 顔の無い面

    /** 面の断面。高さ・半幅・前・後ろ。顎が前へ突き出し、額から後ろは丸い。 */
    private static final double[][] MASK = {{0.00, 0.30, 1.42, 0.95}, {0.16, 0.50, 1.60, 0.72}, {0.45, 0.68, 1.66, 0.38},
            {0.85, 0.84, 1.66, -0.02}, {1.30, 1.00, 1.66, -0.62}, {1.75, 1.16, 1.68, -1.18}, {2.20, 1.31, 1.72, -1.56},
            {2.70, 1.43, 1.70, -1.80}, {3.15, 1.45, 1.56, -1.84}, {3.60, 1.34, 1.28, -1.68}, {3.95, 1.10, 0.92, -1.36},
            {4.20, 0.74, 0.50, -0.94}, {4.34, 0.30, 0.02, -0.46}};

    /** 面の表面の点（x, 高さ, z, 窪みの深さ）。 */
    private static double[] maskAt(double a, int row, int face) {
        double[] m = MASK[row];
        double h = m[0];
        double middle = (m[2] + m[3]) / 2;
        double deep = (m[2] - m[3]) / 2;
        double sin = Math.sin(a);
        double cos = Math.cos(a);
        double x = sin * m[1];
        double z = middle + Math.signum(cos) * Math.pow(Math.abs(cos), 0.82) * deep;
        double front = Math.max(0, Math.min(1, cos * 1.6));
        double side = Math.abs(x);
        // 目も鼻も口も無い。骨の名残だけが、わずかに透ける
        z -= 0.20 * bump(side - 0.66, 0.36, h - 2.28, 0.34) * front;
        z += 0.13 * bump(side, 0.24, h - 1.50, 0.80) * front;
        x *= 1 - 0.13 * bump(side - 0.95, 0.40, h - 1.20, 0.45);
        // 耳のあったところの裂け目
        double angle = Math.abs(a > Math.PI ? 2 * Math.PI - a : a);
        double ear = bump(angle - 1.86, 0.30, h - 2.45, 0.42);
        x *= 1 - 0.24 * ear;
        double hollow = 0.95 * ear;
        if (face == 2) {
            double hole = bump(x - 0.86, 0.36, h - 3.05, 0.40) * (cos > -0.2 ? 1 : 0);
            z -= 0.55 * hole;
            x -= 0.40 * hole;
            hollow = Math.max(hollow, 1.15 * hole);
        }
        return new double[] {x, h, z, Math.min(1, hollow)};
    }

    private static void head(Sculpture s, Trait trait, double size, boolean sealed) {
        inHead(s, trait.nod, trait.turn, trait.roll, size, () -> {
            int around = 22;
            double[][][] grid = new double[MASK.length][around][];
            double[][][] cloth = new double[MASK.length][around + 1][];
            for (int v = 0; v < MASK.length; v++) {
                for (int u = 0; u <= around; u++) {
                    double t = (double) u / around * 2 - 1;
                    double a = Math.PI * Math.signum(t) * Math.pow(Math.abs(t), 1.25);
                    double[] q = maskAt((a + 2 * Math.PI) % (2 * Math.PI), v, trait.face);
                    if (u < around) {
                        grid[v][u] = p(q[0], q[1] - 1.7, q[2]);
                    }
                    cloth[v][u] = new double[] {trait.face, a, q[1], q[3]};
                }
            }
            s.shell(VISAGE, grid, new Weave(VISAGE, cloth), 0.2, true, false);
            // 顎の下
            s.hull(VISAGE, p(-0.30, -1.70, 1.05), p(0.30, -1.70, 1.05), p(0, -1.70, 1.42), p(0, -1.70, 0.95), p(0, -1.45, 1.1));
            if (sealed) {
                talisman(s);
            }
        });
    }

    private static void inHead(Sculpture s, double nod, double turn, double roll, double size, Runnable body) {
        s.at(0, 31.6 + (size - 1) * 1.4, 0.05, nod, turn, roll, () -> s.scaled(size, size, size, body));
    }

    private static double bump(double x, double wide, double y, double tall) {
        return Math.exp(-(x * x) / (wide * wide) - (y * y) / (tall * tall));
    }

    // ------------------------------------------------------------------ 1体ずつの違い

    /** 面の額に貼られた、文字の紙。顎の下まで垂れる。 */
    private static void talisman(Sculpture s) {
        double[][] path = {{-4.3, 2.35}, {-3.2, 2.25}, {-2.1, 2.15}, {-1.0, 1.98}, {0.0, 1.88}, {0.9, 1.92}, {1.6, 1.70}, {2.0, 1.34}};
        double[][][] grid = new double[path.length][3][];
        double[][][] cloth = new double[path.length][3][];
        for (int v = 0; v < path.length; v++) {
            for (int u = 0; u < 3; u++) {
                double w = u - 1;
                grid[v][u] = p(w * 0.78 + (v < 3 ? 0.06 * (3 - v) : 0), path[v][0] + (v == 0 ? 0.35 * u : 0), path[v][1] - 0.16 * w * w);
                cloth[v][u] = new double[] {9, w * 0.62, path[v][0] + 6, 0};
            }
        }
        s.shell(SCRIPT, grid, new Weave(LINEN, cloth), 0.07, false, true);
        s.tube(CORD, 5, new double[] {0.09, 0.09, 0.09, 0.09, 0.09}, p(-1.52, 1.35, -0.2), p(-1.05, 1.62, 1.12), p(0, 1.72, 1.66),
                p(1.05, 1.62, 1.12), p(1.52, 1.35, -0.2));
    }

    /** 頭から被った布。面だけが覗く。 */
    private static void hood(Sculpture s) {
        inHead(s, 9, 0, 3, 1, () -> {
            int across = 12;
            int up = 5;
            double[][][] grid = new double[up + 1][across + 1][];
            for (int v = 0; v <= up; v++) {
                double t = (double) v / up;
                double turn = Math.toRadians(90 * t);
                for (int u = 0; u <= across; u++) {
                    double w = (double) u / across * 2 - 1;
                    // 前の縁は顔の横を下り、頂では額の上で繋がる
                    double a = Math.PI + w * Math.toRadians(122 + 58 * Math.min(1, 2.0 * Math.pow(t, 1.3)));
                    double r = Math.pow(Math.cos(turn), 0.62);
                    double crease = 1 + 0.05 * Math.sin(w * 13 + t * 4) * (1 - t);
                    double low = Math.pow(1 - t, 2.2);
                    grid[v][u] = p(Math.sin(a) * (1.86 + 0.55 * low) * r * crease, -2.6 + 6.0 * Math.sin(turn),
                            -0.10 + Math.cos(a) * (Math.cos(a) > 0 ? 2.40 : 2.25 + 0.25 * low) * r * crease);
                }
            }
            s.shell(LINEN, grid, 0.18, false, true);
        });
    }

    /** 肩布の上に重ねた、もう1枚の短い布。 */
    private static void patches(Sculpture s) {
        int around = 20;
        double[][][] grid = new double[5][around][];
        Random random = new Random(41);
        for (int u = 0; u < around; u++) {
            double a = 2 * Math.PI * u / around;
            double back = 0.5 - 0.5 * Math.cos(a);
            double slant = 0.9 * Math.sin(a);
            double[] hem = p(Math.sin(a) * 4.62, 23.5 - 0.5 * back + slant - 0.5 * random.nextDouble(), Math.cos(a) * 3.60);
            double[] over = p(Math.sin(a) * 4.5, 26.3 + 1.9 * Math.max(back, 0.8 * Math.abs(Math.sin(a))), Math.cos(a) * 3.72);
            double[] neck = neckline(a);
            for (int v = 0; v < 5; v++) {
                double t = v / 4.0;
                double[] q = lerp(lerp(hem, over, t), lerp(over, neck, t), t);
                double fold = 0.12 * Math.sin(a * 6 + t * 9);
                grid[v][u] = p(q[0] + Math.sin(a) * (0.12 + fold), q[1] + 0.16, q[2] + Math.cos(a) * (0.12 + fold));
            }
        }
        s.shell(FRAY, grid, 0.16, true, false);
    }

    /** 首から腹まで下がる、くすんだ木の数珠。 */
    private static void rosary(Sculpture s) {
        double[][] path = {p(-1.9, 28.2, -0.9), p(-2.5, 27.0, 1.4), p(-2.3, 24.8, 3.45), p(-1.75, 21.8, 3.15), p(-0.95, 18.6, 3.0), p(0, 17.2, 3.05),
                p(0.95, 18.6, 3.0), p(1.75, 21.8, 3.15), p(2.3, 24.8, 3.45), p(2.5, 27.0, 1.4), p(1.9, 28.2, -0.9)};
        int count = 15;
        for (int i = 0; i < count; i++) {
            double at = (double) i / (count - 1) * (path.length - 1);
            int k = Math.min(path.length - 2, (int) at);
            ball(s, lerp(path[k], path[k + 1], at - k), i == count / 2 ? 0.72 : 0.54);
        }
        for (int i = 0; i < 3; i++) {
            ball(s, p(0, 16.2 - 0.62 * i, 3.1), 0.28);
        }
        s.tube(CORD, 5, new double[] {0.12, 0.30, 0.26, 0.05}, p(0, 14.4, 3.1), p(0, 13.9, 3.15), p(0, 12.9, 3.2), p(0.05, 11.8, 3.2));
    }

    private static void ball(Sculpture s, double[] c, double r) {
        double[][] points = {p(c[0] + r, c[1], c[2]), p(c[0] - r, c[1], c[2]), p(c[0], c[1] + r, c[2]), p(c[0], c[1] - r, c[2]),
                p(c[0], c[1], c[2] + r), p(c[0], c[1], c[2] - r)};
        s.hull(CORD, points);
    }

    /** 腕ごと胴を縛る、古い縄。 */
    private static void ropes(Sculpture s) {
        double[][] loops = {{21.2, 0.35, 4.75}, {20.4, 0.10, 4.88}, {17.8, -0.5, 5.20}};
        for (double[] loop : loops) {
            double[][] path = new double[11][];
            for (int i = 0; i < path.length; i++) {
                double a = 2 * Math.PI * i / path.length;
                double cos = Math.cos(a);
                double sin = Math.sin(a);
                path[i] = p(Math.signum(sin) * Math.pow(Math.abs(sin), 0.80) * loop[2], loop[0] + loop[1] * sin + 0.12 * Math.sin(a * 3),
                        Math.signum(cos) * Math.pow(Math.abs(cos), 0.62) * 2.62);
            }
            s.loop(CORD, 3, 0.30, path);
        }
        // 前の結び目と、垂れた端
        s.tube(CORD, 5, new double[] {0.22, 0.48, 0.46, 0.2}, p(-1.5, 20.7, 2.75), p(-1.1, 20.9, 2.95), p(-0.7, 20.6, 2.95), p(-0.4, 20.4, 2.75));
        s.tube(CORD, 5, new double[] {0.22, 0.22, 0.21, 0.24, 0.05}, p(-1.1, 20.7, 2.95), p(-1.3, 18.6, 3.0), p(-1.1, 16.0, 3.05), p(-1.35, 13.4, 3.1),
                p(-1.4, 12.4, 3.1));
        s.tube(CORD, 5, new double[] {0.22, 0.22, 0.24, 0.05}, p(-0.8, 20.6, 2.95), p(-0.55, 18.4, 3.0), p(-0.75, 16.2, 3.05), p(-0.7, 15.2, 3.1));
    }
}
