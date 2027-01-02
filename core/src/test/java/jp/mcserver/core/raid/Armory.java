package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Regalia.blend;
import static jp.mcserver.core.raid.Regalia.cloud;
import static jp.mcserver.core.raid.Regalia.grain;
import static jp.mcserver.core.raid.Regalia.hash;

import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 追憶の近衛の、鋼・彫金・布の塗り方（`raid_model_spec.md` §8）。
 *
 * <p>鋼は傷と錆の染みで使い込みを出し、彫金は面に沿った渦巻きの線で描く。
 */
final class Armory {

    private static final double[] SHINE = Sculpture.normalize(Sculpture.p(0.20, 0.82, 0.60));
    /** 背中側へ回り込む弱い光。後ろ姿が潰れないようにする。 */
    private static final double[] RIM = Sculpture.normalize(Sculpture.p(-0.45, 0.55, -0.75));

    private Armory() {
    }

    /**
     * @param at     模様を描く位置（部位の座標）
     * @param normal 置いたあとの向き
     * @param edge   折れ目の縁に掛かっている強さ（0〜1）
     * @param flat   面の向き（部位の座標）。彫金を面に沿わせるために使う
     */
    static double[] color(Finish finish, double[] at, double[] normal, double edge, double[] flat) {
        double fine = grain(at, 5);
        double broad = cloud(61, at, 2.3);
        double facing = Math.max(0, Sculpture.dot(normal, SHINE));
        double back = Math.max(0, Sculpture.dot(normal, RIM));
        double shine = Math.pow(facing, 6) + 0.45 * Math.pow(back, 5);
        double sheen = Math.pow(facing, 2.2) + 0.35 * Math.pow(back, 2);
        switch (finish) {
            case PLATED, ENGRAVED -> {
                double[] c = steel(at, fine, broad, shine, sheen);
                if (finish == Finish.ENGRAVED) {
                    double cut = carving(at, flat, 1.9);
                    blend(c, 34, 33, 38, 0.78 * Math.max(0, cut));
                    blend(c, 196, 194, 192, 0.55 * Math.max(0, -cut));
                }
                blend(c, 206, 203, 200, edge * 0.62);
                return c;
            }
            case LATTEN, CHASED -> {
                double tarnish = cloud(71, at, 1.5);
                double k = 0.62 + (fine - 0.5) * 0.20 + (broad - 0.5) * 0.36 + 0.85 * shine + 0.25 * sheen;
                double[] c = {156 * k, 132 * k, 86 * k + 6, 255};
                blend(c, 66, 58, 42, Math.max(0, tarnish - 0.55) * 1.5);
                if (finish == Finish.CHASED) {
                    double cut = carving(at, flat, 1.35);
                    blend(c, 44, 36, 24, 0.80 * Math.max(0, cut));
                    blend(c, 214, 190, 134, 0.5 * Math.max(0, -cut));
                }
                blend(c, 222, 198, 140, edge * 0.66);
                return c;
            }
            case MAIL -> {
                // 輪を互い違いに並べた鎖
                double[] q = spread(at, flat);
                double size = 0.42;
                double row = Math.floor(q[1] / size);
                double x = q[0] / size + (row % 2 == 0 ? 0 : 0.5);
                double dx = x - Math.floor(x) - 0.5;
                double dy = q[1] / size - row - 0.5;
                double ring = Math.abs(Math.hypot(dx, dy) - 0.34);
                double k = ring < 0.14 ? 0.95 + 0.7 * sheen + (fine - 0.5) * 0.3 : 0.34;
                return new double[] {64 * k, 58 * k, 58 * k, 255};
            }
            case LAMELLAR -> {
                double k = 0.80 + (fine - 0.5) * 0.28 + (broad - 0.5) * 0.50 + 0.75 * shine + 0.15 * sheen;
                double[] c = {62 * k, 52 * k, 50 * k, 255};
                blend(c, 120, 104, 94, edge * 0.26);
                return c;
            }
            case PLAIT -> {
                double twist = Math.sin(at[1] * 7.5 + Math.atan2(at[0], at[2]) * 2);
                double k = 0.74 + 0.34 * twist + 0.4 * sheen + (fine - 0.5) * 0.16;
                return new double[] {142 * k, 38 * k, 40 * k, 255};
            }
            case SASH -> {
                double weave = grain(Sculpture.p(at[0] * 2.0, at[1] * 0.5, at[2]), 3);
                double k = 0.80 + (weave - 0.5) * 0.26 + (broad - 0.5) * 0.34 + 0.35 * sheen;
                double[] c = {132 * k, 32 * k, 36 * k, 255};
                blend(c, 64, 20, 22, edge * 0.5);
                return c;
            }
            case MANTLE, PALL -> {
                double weave = grain(Sculpture.p(at[0] * 2.2, at[1] * 0.6, at[2]), 3);
                double low = Math.max(0, (-at[1] - 6.2) / 4.8);
                double k = 0.86 + (weave - 0.5) * 0.42 + (broad - 0.5) * 0.40 + 0.55 * sheen;
                double[] c = {44 * k, 37 * k, 39 * k, 255};
                double worn = cloud(83, Sculpture.p(at[0], at[1] * 0.4, at[2]), 1.4);
                if (finish == Finish.MANTLE) {
                    blend(c, 128, 114, 100, Math.max(0, Math.min(0.85, (low * 1.5 + worn - 1.05) * 2.2)));
                }
                blend(c, 96, 84, 80, edge * 0.12);
                return c;
            }
            case SMOKE -> {
                // 布の穴。下ほど大きく、縁から煙になる
                double low = Math.min(1, Math.max(0, -at[1] / 17.0));
                double hole = cloud(87, Sculpture.p(at[0], at[1] * 0.55, 0), 1.35) + (fine - 0.5) * 0.10;
                double limit = 0.04 + 0.30 * low;
                if (hole < limit) {
                    return null;
                }
                double k = 0.86 + (broad - 0.5) * 0.55 + (fine - 0.5) * 0.14 + 0.75 * sheen;
                double[] c = {44 * k, 40 * k, 49 * k, 255};
                blend(c, 104, 96, 116, Math.max(edge * 0.10, hole < limit + 0.05 ? 0.45 : 0));
                return c;
            }
            case COWL -> {
                double weave = grain(Sculpture.p(at[0] * 2.2, at[1] * 1.2, at[2] * 2.2), 3);
                double k = 0.84 + (weave - 0.5) * 0.30 + (broad - 0.5) * 0.55 + 0.95 * sheen;
                double[] c = {48 * k, 44 * k, 54 * k, 255};
                blend(c, 104, 96, 116, edge * 0.30);
                return c;
            }
            case GLOOM -> {
                return new double[] {7, 6, 10, 255};
            }
            case BLADE -> {
                double scratch = grain(Sculpture.p(at[0] * 3.2, at[1] * 0.25, at[2] * 3.2), 3);
                double k = 0.86 + (scratch - 0.5) * 0.34 + (broad - 0.5) * 0.30 + 0.9 * shine + 0.35 * sheen;
                double[] c = {132 * k, 136 * k, 146 * k, 255};
                blend(c, 58, 56, 62, Math.max(0, cloud(91, at, 1.2) - 0.62) * 1.6);
                blend(c, 206, 224, 240, edge * 0.85);
                return c;
            }
            case IRONED -> {
                double rust = cloud(97, at, 1.7);
                double k = 0.74 + (fine - 0.5) * 0.30 + (broad - 0.5) * 0.50 + 1.05 * shine + 0.25 * sheen;
                double[] c = {86 * k, 82 * k, 84 * k, 255};
                blend(c, 92, 54, 42, Math.max(0, rust - 0.56) * 1.5);
                blend(c, 182, 176, 170, edge * 0.60);
                return c;
            }
            case RUNE -> {
                // 縦に並ぶ、意味の読めない刻み
                double row = Math.floor(at[1] / 0.9);
                double y = at[1] / 0.9 - row;
                double x = at[0] / 0.55;
                boolean mark = false;
                for (int i = 0; i < 3; i++) {
                    double ax = hash(7, row, i, 0) * 1.6 - 0.8;
                    double bx = hash(8, row, i, 0) * 1.6 - 0.8;
                    double ay = 0.15 + 0.7 * hash(9, row, i, 0);
                    double by = 0.15 + 0.7 * hash(10, row, i, 0);
                    double t = Math.max(0, Math.min(1, ((x - ax) * (bx - ax) + (y - ay) * (by - ay))
                            / Math.max(1e-6, (bx - ax) * (bx - ax) + (by - ay) * (by - ay))));
                    mark |= Math.hypot(x - ax - t * (bx - ax), y - ay - t * (by - ay)) < 0.13;
                }
                double k = 0.8 + (fine - 0.5) * 0.3;
                return mark ? new double[] {216, 92, 52, 255} : new double[] {38 * k, 34 * k, 38 * k, 255};
            }
            default -> throw new IllegalStateException("未知の素材: " + finish);
        }
    }

    /** 使い込まれた鋼。細い傷と、黒ずみと、わずかな錆が乗る。 */
    private static double[] steel(double[] at, double fine, double broad, double shine, double sheen) {
        double k = 0.80 + (fine - 0.5) * 0.18 + (broad - 0.5) * 0.44 + 1.05 * shine + 0.28 * sheen;
        double[] c = {104 * k, 103 * k, 107 * k, 255};
        double pit = cloud(65, at, 0.55);
        blend(c, 50, 47, 48, Math.max(0, pit - 0.66) * 2.2);
        double stain = cloud(67, at, 1.8);
        blend(c, 92, 72, 58, Math.max(0, stain - 0.60) * 1.1);
        double scratch = grain(Sculpture.p(at[0] * 4, at[1] * 0.5 + at[0], at[2] * 4), 3);
        blend(c, 176, 174, 172, scratch > 0.93 ? 0.35 : 0);
        return c;
    }

    /** 面に沿った2次元の位置。面の向きから、いちばん寝ている2つの軸を選ぶ。 */
    private static double[] spread(double[] at, double[] flat) {
        double x = Math.abs(flat[0]);
        double y = Math.abs(flat[1]);
        double z = Math.abs(flat[2]);
        return y > x && y > z ? new double[] {at[0], at[2]}
                : x > z ? new double[] {at[2], at[1]} : new double[] {at[0], at[1]};
    }

    /**
     * 渦巻く唐草の彫り。溝の中で正、溝のすぐ脇の盛り上がりで負を返す。
     *
     * <p>少しずつずらした格子に渦を1つずつ置き、渦どうしを線でつなぐ。
     */
    private static double carving(double[] at, double[] flat, double size) {
        double[] q = spread(at, flat);
        double x = q[0] / size;
        double y = q[1] / size;
        double best = 9;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                double cx = Math.floor(x) + i;
                double cy = Math.floor(y) + j;
                double px = cx + 0.5 + (hash(21, cx, cy, 0) - 0.5) * 0.35;
                double py = cy + 0.5 + (hash(22, cx, cy, 0) - 0.5) * 0.35;
                double dx = x - px;
                double dy = y - py;
                double r = Math.hypot(dx, dy);
                if (r > 0.62) {
                    continue;
                }
                double hand = hash(23, cx, cy, 0) < 0.5 ? 1 : -1;
                double turn = hand * Math.atan2(dy, dx) / (2 * Math.PI) + hash(24, cx, cy, 0);
                double arm = r / 0.24 - turn;
                double off = Math.abs(arm - Math.rint(arm)) * 0.24;
                best = Math.min(best, off + Math.max(0, r - 0.50) * 0.6);
            }
        }
        double line = best * size;
        double width = 0.10;
        return line < width ? 1 - line / width * 0.4 : line < width * 2.0 ? -0.6 : 0;
    }
}
