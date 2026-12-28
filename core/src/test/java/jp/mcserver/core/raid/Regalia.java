package jp.mcserver.core.raid;

import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 覇権の狂王の素材の色（`raid_species.md` §3）。
 *
 * <p>模様は<b>部位の中の位置</b>と曲面の法線から決める。細かく割った曲面でも継ぎ目が出ず、
 * 甲冑の金のひびや顔の作りを、面を増やさずに描き込める。
 */
final class Regalia {

    private Regalia() {
    }

    /** 金属の照り返しの向き。 */
    private static final double[] SHINE = Sculpture.normalize(Sculpture.p(0.25, 0.80, 0.62));

    /** 目の中心（頭の座標。左右対称）。 */
    static final double EYE_X = 1.20;
    static final double EYE_Y = 0.42;
    /** 目の半分の幅。 */
    static final double EYE_HALF = 0.56;

    /**
     * 1画素の色（赤・緑・青・不透明度）。描かないなら null。
     *
     * @param at     部位の中の位置（単位）
     * @param normal 普段の姿勢での、曲面の法線
     * @param edge   折れ目の縁に掛かっている強さ（0〜1）
     * @param inset  輪郭までの距離
     */
    static double[] color(Finish finish, double[] at, double[] normal, double edge, double inset) {
        double fine = grain(at, 4);
        double broad = cloud(11, at, 2.6);
        double shine = Math.pow(Math.max(0, Sculpture.dot(normal, SHINE)), 7);
        switch (finish) {
            case OBSIDIAN, STEEL, CUIRASS -> {
                double k = 1 + (fine - 0.5) * 0.26 + (broad - 0.5) * 0.50;
                double[] c = {48 * k + 58 * shine, 43 * k + 50 * shine, 57 * k + 62 * shine, 255};
                if (finish == Finish.STEEL) {
                    blend(c, 128, 112, 104, edge * 0.38);
                    return c;
                }
                // 金継ぎのようなひび。まばらに入る
                double web = web(at, 1.9);
                double patch = cloud(41, at, 3.4);
                double vein = web < 0.06 && patch > 0.56 ? 0.62 : 0;
                blend(c, 158, 116, 54, vein);
                // 縁の金は擦り切れて、途切れ途切れに残る
                double worn = cloud(47, at, 1.1);
                blend(c, 176, 134, 70, edge * Math.max(0, Math.min(1, (worn - 0.26) * 2.6)) * 0.92);
                if (finish == Finish.CUIRASS) {
                    // 裂け目から広がる光の網
                    double off = Math.abs(at[0] - crack(at[1]));
                    double far = Math.hypot(off / 4.2, Math.max(0, Math.abs(at[1] - 4) - 3.5) / 3);
                    double glow = at[2] > 0 ? Math.max(0, 1 - far * 1.02) : 0;
                    double net = web(at, 1.25);
                    double line = Math.max(0, 1 - net / (0.04 + 0.11 * glow));
                    blend(c, 196, 104, 30, 0.50 * glow * Math.max(0, 1 - net / 0.30));
                    blend(c, 255, 206, 112, Math.min(1, line * 1.5) * Math.min(1, glow * 1.9));
                }
                return c;
            }
            case BRONZE -> {
                // 黒ずんだ地金に、擦れた縁だけが金に光る
                double k = 0.42 + (fine - 0.5) * 0.24 + (broad - 0.5) * 0.44 + 0.95 * shine
                        + 0.80 * edge;
                return new double[] {150 * k, 116 * k, 68 * k + 7, 255};
            }
            case SHROUD, TATTER -> {
                if (finish == Finish.TATTER) {
                    // 布の穴。下ほど大きい。縁はほつれて明るい
                    double low = Math.min(1, Math.max(0, -at[1] / 15.0));
                    double hole = cloud(53, Sculpture.p(at[0], at[1] * 0.45, 0), 1.5)
                            + (fine - 0.5) * 0.10;
                    double limit = 0.10 + 0.27 * low;
                    if (hole < limit) {
                        return null;
                    }
                    edge = Math.max(edge * 0.6, hole < limit + 0.05 ? 0.55 : 0);
                }
                double weave = grain(Sculpture.p(at[0] * 1.6, at[1] * 0.35, at[2]), 3);
                double k = 0.92 + (weave - 0.5) * 0.36 + (broad - 0.5) * 0.44 + 0.55 * shine;
                double[] c = {58 * k, 44 * k, 86 * k, 255};
                double web = web(at, 3.4);
                if (finish == Finish.SHROUD && web < 0.07 && cloud(43, at, 5) > 0.56) {
                    blend(c, 176, 132, 64, 0.62);
                }
                if (finish == Finish.SHROUD) {
                    blend(c, 206, 160, 82, edge * 0.85);
                } else {
                    blend(c, 142, 112, 190, edge * 0.6);
                }
                return c;
            }
            case SKIN -> {
                return skin(at, fine, broad, shine);
            }
            case EYEBALL -> {
                // 色の抜けた青。瞳の上は、まぶたの影に沈む
                double x = Math.abs(at[0]) - EYE_X + 0.02;
                double y = at[1] - EYE_Y - 0.03;
                double r = Math.hypot(x, y);
                double[] c = {128, 120, 126, 255};
                blend(c, 70, 44, 50, Math.max(0, Math.min(1, (Math.abs(x) - 0.26) / 0.25)) * 0.75);
                if (r < 0.225) {
                    c = new double[] {150, 186, 214, 255};
                    blend(c, 232, 246, 255, Math.max(0, 1 - Math.abs(r - 0.115) / 0.075));
                    if (r > 0.19) {
                        c = new double[] {40, 52, 74, 255};
                    } else if (r < 0.052) {
                        c = new double[] {18, 22, 34, 255};
                    }
                }
                double k = Math.max(-1, Math.min(1, (Math.abs(at[0]) - EYE_X) / EYE_HALF));
                double under = MadKingSculpture.lid(k, true) - at[1];
                blend(c, 26, 18, 28, Math.max(0, 1 - under / 0.10) * 0.85);
                double above = at[1] - MadKingSculpture.lid(k, false);
                blend(c, 60, 30, 36, Math.max(0, 1 - above / 0.05) * 0.6);
                return c;
            }
            case HAIR -> {
                double strand = grain(Sculpture.p(at[0] * 2.6, at[1] * 0.22, at[2] * 2.6), 2.4);
                double k = 0.78 + (strand - 0.5) * 1.10 + (fine - 0.5) * 0.12 + 1.15 * shine;
                return new double[] {52 * k, 46 * k, 58 * k, 255};
            }
            case AURUM -> {
                double k = Math.min(1, 0.25 + broad * 0.6 + (inset > 0.14 ? 0.32 : 0));
                return new double[] {255, 186 + 62 * k, 82 + 138 * k, 255};
            }
            case AMETHYST -> {
                double web = web(at, 1.5);
                double k = Math.min(1, 0.05 + broad * 0.55 + (web < 0.10 ? 0.55 : 0)
                        + 0.45 * edge + 0.25 * shine);
                return new double[] {112 + 136 * k, 84 + 150 * k, 255, 255};
            }
            default -> throw new IllegalStateException("未知の素材: " + finish);
        }
    }

    /** 胸の裂け目の、高さごとの横の位置（胴の座標）。胸甲の割れ目と同じ線である。 */
    static double crack(double y) {
        return 0.30 * (y - 4) * 0.55 + 0.34 * Math.sin(y * 1.9) + 0.16 * Math.sin(y * 4.3 + 1);
    }

    /** 顔を照らす光の向き。斜め上から当てて、彫りの影を深くする。 */
    private static final double[] KEY = Sculpture.normalize(Sculpture.p(-0.42, 0.62, 0.66));

    /**
     * 顔の起伏から計算した明るさ。
     *
     * <p>Minecraft がエンティティへ当てる光は弱く、起伏だけでは影が出ない。斜め上からの光と、
     * くぼみに溜まる影を、絵として描き込む。
     */
    private static double relief(double x, double y) {
        double step = 0.05;
        double z = MadKingSculpture.faceZ(x, y);
        double dx = (MadKingSculpture.faceZ(x + step, y) - MadKingSculpture.faceZ(x - step, y)) / (2 * step);
        double dy = (MadKingSculpture.faceZ(x, y + step) - MadKingSculpture.faceZ(x, y - step)) / (2 * step);
        double lit = Math.max(0, Sculpture.dot(Sculpture.normalize(Sculpture.p(-dx, -dy, 1)), KEY));
        double cavity = 0;
        for (double r : new double[] {0.12, 0.28, 0.55}) {
            double around = 0;
            for (int i = 0; i < 6; i++) {
                double a = Math.PI * i / 3;
                around += MadKingSculpture.faceZ(x + Math.cos(a) * r, y + Math.sin(a) * r) / 6;
            }
            // 顔の縁では丸みそのものを影と数えない
            cavity += Math.max(-0.06, Math.min(0.22, around - z)) * (r < 0.2 ? 2.2 : r < 0.4 ? 1.0 : 0.42);
        }
        // 鼻の下は、影をそのまま描くと口ひげに見える
        double under = Math.exp(-Math.pow(x / 0.75, 4) - Math.pow((y + 1.95) / 0.36, 2));
        cavity *= 1 - 0.85 * under;
        lit = Math.max(lit, 0.42 * under);
        return Math.max(0.24, Math.min(1.30, (0.46 + 0.80 * lit) * (1 - 1.10 * cavity)));
    }

    /**
     * 王の顔。眉の下に沈んだ目、こけた頬、引き結んだ口。左の頬からこめかみへ、黒いひびが走る。
     */
    private static double[] skin(double[] at, double fine, double broad, double shine) {
        double side = Math.abs(at[0]);
        double y = at[1];
        double k = 1 + (fine - 0.5) * 0.06 + (broad - 0.5) * 0.12;
        if (at[2] < 0.4 || y < -4.75 || y > 4) {
            // 首・耳・顔の脇。顎と髪の影に入る
            double dim = (y > 4 ? 0.42 + 0.05 * Math.max(0, 9 - y) : 0.55) + 0.25 * shine;
            return new double[] {176 * k * dim, 162 * k * dim, 158 * k * dim, 255};
        }
        double[] c = {202 * k, 188 * k, 182 * k, 255};
        // 目の周りの隈。目尻の下まで広がる
        blend(c, 70, 46, 56, 0.74 * bump(side - EYE_X, 0.82, y - EYE_Y + 0.14, 0.46));
        blend(c, 54, 34, 44, 0.70 * bump(side - EYE_X - 0.10, 0.66, y - EYE_Y + 0.42, 0.20));
        blend(c, 112, 92, 98, 0.42 * bump(side - 1.75, 0.55, y + 1.95, 0.85));
        // 唇は、肌よりわずかに暗いだけにする
        double mouth = MadKingSculpture.mouth(side);
        double lip = Math.max(0, 1 - Math.pow(side / 0.94, 2.4));
        if (y > mouth && y < mouth + 0.21 * lip) {
            blend(c, 116, 82, 84, 0.62);
        } else if (y <= mouth && y > mouth - 0.27 * lip) {
            blend(c, 138, 102, 102, 0.55);
        }
        // 無精髭の影
        if (y < -1.7) {
            double beard = Math.min(1, (-1.7 - y) / 0.7) * Math.min(1, side < 0.5 && y > -2.2 ? 0.5 : 1);
            blend(c, 92, 84, 92, 0.30 * beard * (0.45 + fine * 1.1));
        }
        double light = relief(at[0], y);
        for (int i = 0; i < 3; i++) {
            // 影は青紫へ、光は暖かい灰色へ寄せる
            c[i] *= Math.pow(light, i == 2 ? 0.88 : i == 1 ? 1.04 : 1.0);
        }
        // 口の線・鼻の穴・まぶたの際
        if (side < 0.98 && Math.abs(y - mouth) < 0.040 + 0.012 * (1 - side)) {
            blend(c, 34, 20, 26, 0.92);
        }
        blend(c, 30, 18, 24, 0.85 * bump(side - 0.27, 0.11, y + 1.52, 0.065));
        double across = (side - EYE_X) / EYE_HALF;
        if (Math.abs(across) < 1.12) {
            double in = Math.max(-1, Math.min(1, across));
            double over = y - MadKingSculpture.lid(in, true);
            if (over > -0.06 && over < 0.075) {
                blend(c, 22, 14, 20, 0.90);
            }
            double under = MadKingSculpture.lid(in, false) - y;
            if (under > -0.02 && under < 0.05) {
                blend(c, 64, 34, 40, 0.75);
            }
        }
        // 額と目の下の細い皺
        for (double line : new double[] {1.85, 2.25}) {
            if (Math.abs(y - line - 0.09 * Math.cos(at[0] * 1.6)) < 0.030 && side < 1.6) {
                blend(c, 74, 62, 68, 0.45);
            }
        }
        double bag = y - (0.02 - 0.10 * Math.cos((side - 1.1) * 1.8));
        if (side > 0.62 && side < 1.75 && Math.abs(bag) < 0.030) {
            blend(c, 58, 40, 48, 0.55);
        }
        // 片側だけのひび。目尻の下から顎へ、枝分かれして走る
        double crack = web(Sculpture.p(at[0] + 3, y * 0.75, 0), 0.92);
        double spread = Math.max(bump(at[0] - 2.05, 0.75, y + 0.75, 1.45), 0.8 * bump(at[0] - 2.2, 0.5, y - 1.6, 0.9));
        if (crack < 0.042 * Math.min(1, spread * 1.8)) {
            blend(c, 22, 14, 20, 0.92);
        } else if (crack < 0.10 * spread) {
            blend(c, 66, 46, 54, 0.45);
        }
        return c;
    }

    // ------------------------------------------------------------------ 模様

    private static void blend(double[] c, double red, double green, double blue, double k) {
        double t = Math.max(0, Math.min(1, k));
        c[0] += (red - c[0]) * t;
        c[1] += (green - c[1]) * t;
        c[2] += (blue - c[2]) * t;
    }

    /** 山なりの重み（0〜1）。 */
    static double bump(double x, double wide, double y, double tall) {
        return Math.exp(-(x * x) / (wide * wide) - (y * y) / (tall * tall));
    }

    /** 画素ごとの粗さ。 */
    private static double grain(double[] at, double density) {
        return hash(77, Math.floor(at[0] * density), Math.floor(at[1] * density),
                Math.floor(at[2] * density));
    }

    /** なめらかに変わる 0〜1 の値。{@code size} は濃淡の大きさ（単位）。 */
    private static double cloud(long seed, double[] at, double size) {
        double[] cell = new double[3];
        double[] in = new double[3];
        for (int i = 0; i < 3; i++) {
            double scaled = at[i] / size + 64;
            cell[i] = Math.floor(scaled);
            double t = scaled - cell[i];
            in[i] = t * t * (3 - 2 * t);
        }
        double sum = 0;
        for (int corner = 0; corner < 8; corner++) {
            int x = corner & 1;
            int y = corner >> 1 & 1;
            int z = corner >> 2;
            sum += (x == 1 ? in[0] : 1 - in[0]) * (y == 1 ? in[1] : 1 - in[1])
                    * (z == 1 ? in[2] : 1 - in[2])
                    * hash(seed, cell[0] + x, cell[1] + y, cell[2] + z);
        }
        return sum;
    }

    /**
     * ひびの網。散らした点の縄張りの境目からの、おおよその距離（単位）。境目で 0 になる。
     */
    private static double web(double[] at, double size) {
        double[] q = {at[0] / size + 64, at[1] / size + 64, at[2] / size + 64};
        double[] best = null;
        double[] next = null;
        double near = Double.MAX_VALUE;
        double second = Double.MAX_VALUE;
        for (int i = 0; i < 27; i++) {
            double x = Math.floor(q[0]) + i % 3 - 1;
            double y = Math.floor(q[1]) + i / 3 % 3 - 1;
            double z = Math.floor(q[2]) + i / 9 - 1;
            double[] point = {x + hash(5, x, y, z), y + hash(6, x, y, z), z + hash(7, x, y, z)};
            double d = Sculpture.distance(point, q);
            if (d < near) {
                second = near;
                next = best;
                near = d;
                best = point;
            } else if (d < second) {
                second = d;
                next = point;
            }
        }
        double apart = Math.max(0.05, Sculpture.distance(best, next));
        return (second * second - near * near) / (2 * apart) * size;
    }

    /** 格子点ごとに決まる 0〜1 の値。 */
    private static double hash(long seed, double x, double y, double z) {
        long h = seed * 0x9E3779B97F4A7C15L + (long) x * 0xC2B2AE3D27D4EB4FL
                + (long) y * 0x165667B19E3779F9L + (long) z * 0x27D4EB2F165667C5L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 29;
        return (h >>> 11) / (double) (1L << 53);
    }
}
