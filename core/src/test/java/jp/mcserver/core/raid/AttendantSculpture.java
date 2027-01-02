package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Sculpture.Finish.*;
import static jp.mcserver.core.raid.Sculpture.p;

import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 追憶の近衛の彫刻（`raid_species.md` §6「見た目」）。
 *
 * <p>第一形態は羽根飾りの兜と、全身の板金鎧・赤い組紐・腰の外套。第二形態から、顔の見えない
 * 頭巾と煙の外套に変わる。手足と肩は共通で、左（+X）側に書いた形を右へ写す。
 */
final class AttendantSculpture {

    private AttendantSculpture() {
    }

    /** 1単位あたりの画素数。 */
    static int density(String part) {
        return switch (part) {
            case "頭" -> 12;
            case "胴", "右肩", "左肩" -> 10;
            case "外套", "外套裾" -> 7;
            default -> 9;
        };
    }

    static Sculpture of(String part, boolean hooded, AttendantDefinition.Arm arm) {
        Sculpture s = new Sculpture().lean();
        switch (part) {
            case "胴" -> torso(s, hooded);
            case "頭" -> {
                if (hooded) {
                    hood(s);
                } else {
                    helmet(s);
                }
            }
            case "左肩" -> pauldron(s);
            case "右肩" -> s.mirrored(() -> pauldron(s));
            case "左腕" -> upperArm(s);
            case "右腕" -> s.mirrored(() -> upperArm(s));
            case "左前腕" -> forearm(s);
            case "右前腕" -> s.mirrored(() -> forearm(s));
            case "左足" -> thigh(s);
            case "右足" -> s.mirrored(() -> thigh(s));
            case "左すね" -> shin(s);
            case "右すね" -> s.mirrored(() -> shin(s));
            case "外套" -> {
                if (hooded) {
                    smoke(s, false);
                } else {
                    cloak(s, false);
                }
            }
            case "外套裾" -> {
                if (hooded) {
                    smoke(s, true);
                } else {
                    cloak(s, true);
                }
            }
            case "剣" -> weapon(s, arm);
            case "副剣" -> weapon(s, arm);
            default -> throw new IllegalArgumentException("未知の部位: " + part);
        }
        return s;
    }

    private static void weapon(Sculpture s, AttendantDefinition.Arm arm) {
        switch (arm) {
            case TWIN -> straight(s);
            case SABER -> saber(s);
            case AXE -> axe(s);
            case MAUL -> maul(s);
            case GREAT -> great(s);
        }
    }

    // ------------------------------------------------------------ 道具

    /** 上下の端が角度で変わる、重ねた板。 */
    private static void lame(Sculpture s, Relief r, Finish finish, double a0, double a1,
                             DoubleUnaryOperator low, DoubleUnaryOperator high, int across, int up,
                             double thick, double lift) {
        double[][][] grid = new double[up + 1][across + 1][];
        for (int u = 0; u <= across; u++) {
            double a = a0 + (a1 - a0) * u / across;
            for (int v = 0; v <= up; v++) {
                double t = low.applyAsDouble(a) + (high.applyAsDouble(a) - low.applyAsDouble(a)) * v / up;
                grid[v][u] = r.at(a, t, lift);
            }
        }
        s.shell(finish, grid, thick, false, false);
    }

    /** 板の端に沿う縁取り。{@code lift} は板と同じだけ浮かせる。 */
    private static void hem(Sculpture s, Relief r, Finish finish, double a0, double a1, DoubleUnaryOperator at,
                            int pieces, double width, double height, double lift) {
        double[][][] sections = new double[pieces + 1][4][];
        for (int i = 0; i <= pieces; i++) {
            double a = a0 + (a1 - a0) * i / pieces;
            double t = at.applyAsDouble(a);
            double[] q = r.at(a, t, lift);
            double[] n = r.normal(a, t);
            double before = Math.max(Math.min(a0, a1), Math.min(Math.max(a0, a1), a - (a1 - a0) / pieces));
            double after = Math.max(Math.min(a0, a1), Math.min(Math.max(a0, a1), a + (a1 - a0) / pieces));
            double[] along = Sculpture.subtract(r.at(after, at.applyAsDouble(after), lift),
                    r.at(before, at.applyAsDouble(before), lift));
            double[] side = Sculpture.normalize(Sculpture.cross(n, along));
            double w = width / 2;
            sections[i][0] = off(q, side, -w, n, -0.10);
            sections[i][1] = off(q, side, -w * 0.6, n, height);
            sections[i][2] = off(q, side, w * 0.6, n, height);
            sections[i][3] = off(q, side, w, n, -0.10);
        }
        s.ribbon(finish, sections, false, true);
    }

    private static double[] off(double[] q, double[] a, double ka, double[] b, double kb) {
        return p(q[0] + a[0] * ka + b[0] * kb, q[1] + a[1] * ka + b[1] * kb, q[2] + a[2] * ka + b[2] * kb);
    }

    /** 根元から先へ細くなる、反った羽根・棘。{@code flat} は厚みの向き。 */
    private static void feather(Sculpture s, Finish finish, double[] flat, double thick, double[] half,
                                double[]... path) {
        for (int i = 0; i + 1 < path.length; i++) {
            double[] along = Sculpture.normalize(Sculpture.subtract(path[i + 1], path[i]));
            double[] side = Sculpture.normalize(Sculpture.cross(flat, along));
            double[] a = path[i];
            double[] b = path[i + 1];
            double ta = thick * (1 - 0.7 * i / path.length);
            double tb = thick * (1 - 0.7 * (i + 1) / path.length);
            s.hull(finish, off(a, side, half[i], flat, 0), off(a, side, -half[i], flat, 0),
                    off(a, side, 0, flat, ta), off(a, side, 0, flat, -ta),
                    off(b, side, half[i + 1], flat, 0), off(b, side, -half[i + 1], flat, 0),
                    off(b, side, 0, flat, tb), off(b, side, 0, flat, -tb));
        }
    }

    /** 煙のように巻き上がる布の切れ端。 */
    private static void wisp(Sculpture s, double[] from, double heading, double out, double size, double curl,
                             double width) {
        int steps = 7;
        double[][] path = new double[steps + 1][];
        double[] radii = new double[steps + 1];
        double x = 0;
        double y = 0;
        double a = Math.toRadians(heading);
        double turn = Math.toRadians(out);
        for (int i = 0; i <= steps; i++) {
            double k = (double) i / steps;
            path[i] = p(from[0] + Math.cos(turn) * x, from[1] + y, from[2] + Math.sin(turn) * x);
            radii[i] = i == steps ? 0 : width * (1 - k) * (0.8 + 0.5 * Math.sin(k * 7));
            x += Math.cos(a) * size / steps;
            y += Math.sin(a) * size / steps;
            a += Math.toRadians(curl) * (0.35 + 1.3 * k) / steps;
        }
        s.tube(COWL, 3, radii, path);
    }

    // ------------------------------------------------------------ 胴

    private static void torso(Sculpture s, boolean hooded) {
        // 中身。隙間から見える黒い革と鎖
        s.chamfer(LAMELLAR, -4.4, -2.0, -2.6, 4.4, 7.4, 2.6, 1.4);
        Relief neck = new Relief(s, 1, new double[] {7.2, 3.1, 3.0, -0.3}, new double[] {9.0, 2.2, 2.3, -0.2},
                new double[] {11.0, 2.0, 2.1, 0});
        if (!hooded) {
            neck.ring(MAIL, 0, 1, 10, 2, 0.3);
            neck.hoop(LAMELLAR, 0.42, 10, 1.1, 0.30);
            neck.hoop(LAMELLAR, 0.74, 10, 1.0, 0.26);
        }

        Relief chest = new Relief(s, 0.90, new double[] {-2.2, 4.3, 3.3, 0, 0.5}, new double[] {0.8, 5.0, 4.0, 0, 0.9},
                new double[] {3.6, 6.0, 4.7, 0, 1.0}, new double[] {6.2, 6.0, 4.2, 0, 0.8},
                new double[] {8.4, 4.3, 2.9, 0, 0.3});
        // 胸甲。山形に切った板を3段重ねる
        DoubleUnaryOperator first = a -> 0.05 + 0.15 * Math.abs(a) / 66;
        DoubleUnaryOperator second = a -> 0.27 + 0.13 * Math.abs(a) / 72;
        DoubleUnaryOperator third = a -> 0.50 + 0.10 * Math.abs(a) / 78;
        lame(s, chest, PLATED, -66, 66, first, a -> 0.40, 8, 2, 0.4, 0);
        hem(s, chest, LATTEN, -66, 66, a -> first.applyAsDouble(a) + 0.035, 8, 0.85, 0.22, 0);
        lame(s, chest, PLATED, -72, 72, second, a -> 0.62, 8, 2, 0.45, 0.28);
        hem(s, chest, PLATED, -72, 72, a -> second.applyAsDouble(a) + 0.02, 8, 0.45, 0.16, 0.28);
        lame(s, chest, ENGRAVED, -78, 78, third, a -> 0.88, 10, 3, 0.5, 0.56);
        hem(s, chest, PLATED, -78, 78, a -> third.applyAsDouble(a) + 0.02, 10, 0.5, 0.18, 0.56);
        lame(s, chest, PLATED, -58, 58, a -> 0.80 + 0.05 * Math.abs(a) / 58, a -> 1.0, 8, 1, 0.5, 0.95);
        if (!hooded) {
            hem(s, chest, LATTEN, -58, 58, a -> 0.985, 8, 0.5, 0.20, 0.95);
        }
        // 背中の一枚板。中央に稜が立つ
        lame(s, chest, PLATED, 104, 256, a -> 0.26 * Math.abs(a - 180) / 76, a -> 0.98, 10, 4, 0.45, 0.35);
        chest.trim(PLATED, 0.55, 0.50, false, new double[] {180, 0.03}, new double[] {180, 0.35},
                new double[] {180, 0.70}, new double[] {180, 0.96});
        for (double t : new double[] {0.52, 0.72}) {
            hem(s, chest, PLATED, 112, 248, a -> t - 0.14 * (1 - Math.abs(a - 180) / 68), 8, 0.4, 0.16, 0.35);
        }
        s.both(() -> chest.scales(LAMELLAR, LAMELLAR, 74, 108, 0.05, 0.72, 3, 5, 1.5));

        // 腹の鎖帷子と、腰の帯
        Relief waist = new Relief(s, 0.94, new double[] {-10.0, 4.7, 3.7}, new double[] {-7.0, 4.4, 3.4},
                new double[] {-4.2, 4.0, 3.1}, new double[] {-1.6, 4.3, 3.3});
        waist.ring(MAIL, 0, 1, 14, 3, 0.35);
        DoubleUnaryOperator low = a -> 0.34 + 0.16 * Math.min(1, Math.abs(wrap(a)) / 62);
        DoubleUnaryOperator high = a -> 0.56 + 0.14 * Math.min(1, Math.abs(wrap(a)) / 62);
        lame(s, waist, PLATED, -180, 180, low, high, 18, 1, 0.3, 0.45);
        hem(s, waist, LATTEN, -180, 180, low, 18, 0.45, 0.20, 0.45);
        hem(s, waist, PLATED, -180, 180, high, 18, 0.45, 0.20, 0.45);
        s.both(() -> {
            // 腰の丸い鋲と、斜めに渡す革帯
            double[] q = waist.at(88, 0.60, 0.5);
            s.cone(PLATED, 8, q, 1.25, p(q[0] + 0.55, q[1], q[2]), 0.95);
            s.cone(LATTEN, 6, p(q[0] + 0.5, q[1], q[2]), 0.55, p(q[0] + 0.95, q[1], q[2]), 0.25);
            hem(s, waist, LAMELLAR, 12, 84, a -> 0.10 + 0.42 * (a - 12) / 72, 5, 1.05, 0.30, 0.35);
        });
        if (hooded) {
            hem(s, waist, LAMELLAR, -180, 180, a -> 0.86, 16, 1.15, 0.32, 0.25);
            hem(s, waist, LAMELLAR, -180, 180, a -> 0.30 - 0.10 * Math.sin(Math.toRadians(a)), 16, 1.05, 0.34, 0.55);
            s.chamfer(LATTEN, -0.9, -3.3, 3.3, 0.9, -1.9, 4.0, 0.25);
            s.hull(LAMELLAR, p(-6.0, 7.3, 3.2), p(-5.2, 7.9, 3.3), p(4.1, -1.2, 4.9), p(4.8, -0.4, 4.6),
                    p(-5.6, 7.4, 2.6), p(4.4, -1.0, 3.8));
        }

        faulds(s);
        front(s);
        s.both(() -> cords(s, hooded));
        // 腰の後ろの飾り板
        s.hull(PLATED, p(-2.0, -5.2, -3.9), p(2.0, -5.2, -3.9), p(-1.5, -7.6, -4.1), p(1.5, -7.6, -4.1),
                p(0, -9.6, -4.0), p(0, -6.2, -4.7), p(0, -4.2, -4.0));
        s.hull(LATTEN, p(-0.7, -5.9, -4.5), p(0.7, -5.9, -4.5), p(0, -5.1, -4.5), p(0, -6.9, -4.6), p(0, -5.9, -5.0));
    }

    private static double wrap(double a) {
        return ((a + 180) % 360 + 360) % 360 - 180;
    }

    /** 腰から下げる小札の草摺。前は脚が抜けるように開けておく。 */
    private static void faulds(Sculpture s) {
        Relief skirt = new Relief(s, 0.92, new double[] {-15.4, 6.2, 4.5}, new double[] {-11.0, 5.5, 4.2},
                new double[] {-7.0, 4.5, 3.5});
        s.both(() -> {
            lame(s, skirt, LAMELLAR, 42, 158, a -> 0.10 + 0.22 * Math.abs(a - 96) / 58, a -> 1.0, 6, 2, 0.3, 0);
            skirt.scales(LAMELLAR, LAMELLAR, 44, 156, 0.10, 0.98, 6, 5, 2.0);
            hem(s, skirt, PLATED, 42, 158, a -> 0.10 + 0.22 * Math.abs(a - 96) / 58, 6, 0.55, 0.30, 0);
            // 後ろ寄りの、尖った板
            for (int i = 0; i < 2; i++) {
                double a = 128 + i * 26;
                double[] q = skirt.at(a, 0.92, 0.45);
                s.at(q[0], q[1], q[2], 0, a, 0, () -> s.at(0, 0, 0, -8, 0, 0, () -> {
                    s.plate(PLATED, -0.1, 0.45, 0.4, -1.5, 0.4, 1.5, 0.4, 1.3, -4.2, 0, -6.4, -1.3, -4.2);
                    s.plate(LATTEN, 0.2, 0.6, 0.2, -0.28, -0.4, 0.28, -0.4, 0.18, -5.0, 0, -5.6, -0.18, -5.0);
                }));
            }
        });
    }

    /** 腰の前の逆三角の金具と、そこから垂れる赤い帯。先は剣先の形をしている。 */
    private static void front(Sculpture s) {
        s.hull(PLATED, p(-1.9, -6.2, 3.7), p(1.9, -6.2, 3.7), p(-1.2, -9.0, 4.3), p(1.2, -9.0, 4.3), p(0, -12.2, 4.3),
                p(0, -6.6, 4.9), p(0, -11.0, 4.9), p(0, -6.0, 3.8));
        s.both(() -> s.hull(LATTEN, p(0, -7.6, 5.15), p(0, -6.5, 5.1), p(2.1, -5.4, 3.9), p(2.1, -6.3, 3.95),
                p(0, -7.0, 4.4), p(1.9, -5.9, 3.4)));
        double[] y = {-9.4, -15.5, -21.5, -25.6};
        double[] z = {4.15, 4.5, 4.6, 4.5};
        double[] w = {0.95, 1.12, 1.28, 1.32};
        for (int i = 0; i < 3; i++) {
            int n = i;
            s.both(() -> {
                strip(s, SASH, 0.16, w[n] - 0.1, 0.16, w[n + 1] - 0.1, y[n], y[n + 1], z[n], z[n + 1], 0.10);
                strip(s, PLATED, w[n] - 0.1, w[n] + 0.10, w[n + 1] - 0.1, w[n + 1] + 0.10, y[n], y[n + 1], z[n], z[n + 1],
                        0.17);
            });
        }
        s.hull(LATTEN, p(-1.42, -25.4, 4.5), p(1.42, -25.4, 4.5), p(0, -24.0, 4.75), p(0, -29.2, 4.3),
                p(-0.9, -27.6, 4.4), p(0.9, -27.6, 4.4), p(0, -26.4, 4.95), p(0, -26.4, 4.15));
    }

    private static void strip(Sculpture s, Finish finish, double a0, double a1, double b0, double b1, double ya,
                              double yb, double za, double zb, double thick) {
        s.hull(finish, p(a0, ya, za - thick), p(a1, ya, za - thick), p(a0, ya, za + thick), p(a1, ya, za + thick),
                p(b0, yb, zb - thick), p(b1, yb, zb - thick), p(b0, yb, zb + thick), p(b1, yb, zb + thick));
    }

    /** 両肩から垂れる赤い組紐。先に金具が付く。 */
    private static void cords(Sculpture s, boolean hooded) {
        double x = hooded ? 3.5 : 3.9;
        s.tube(PLAIT, 5, new double[] {0.24, 0.24, 0.24, 0.23, 0.23, 0.22}, p(3.3, 9.2, 1.6), p(x, 7.2, 4.9),
                p(x + 0.2, 2.6, 6.0), p(x - 0.2, -2.8, 5.0), p(x, -8.4, 5.0), p(x - 0.1, -13.2, 5.2));
        s.cone(PLATED, 5, p(x - 0.1, -13.0, 5.2), 0.34, p(x - 0.1, -14.3, 5.2), 0.22);
        s.loop(PLATED, 4, 0.14, p(x - 0.1, -14.2, 5.2), p(x + 0.45, -14.9, 5.2), p(x - 0.1, -15.6, 5.2), p(x - 0.65, -14.9, 5.2));
        s.tube(PLAIT, 5, new double[] {0.23, 0.23, 0.22, 0.22}, p(3.3, 9.2, -1.0), p(3.7, 7.0, -4.6),
                p(4.0, 0.6, -5.0), p(3.7, -6.0, -4.7));
        s.cone(PLATED, 5, p(3.7, -5.8, -4.7), 0.42, p(3.7, -7.2, -4.7), 0.24);
    }

    // ------------------------------------------------------------ 頭

    /** 羽根飾りの兜。面頬は中央の稜が前へ尖り、目の切れ込みが中央へ下がる。 */
    private static void helmet(Sculpture s) {
        Relief skull = new Relief(s, 1, new double[] {-3.9, 2.2, 2.5, -0.3}, new double[] {-2.2, 2.62, 3.05, -0.1},
                new double[] {-0.3, 2.80, 3.35}, new double[] {1.5, 2.66, 3.25}, new double[] {2.9, 2.05, 2.55},
                new double[] {3.75, 1.15, 1.45}, new double[] {4.05, 0.1, 0.1});
        s.chamfer(TAR, -2.1, -3.4, -2.2, 2.1, 1.4, 2.5, 0.9);
        lame(s, skull, PLATED, 58, 302, a -> 0.04, a -> 0.52, 12, 3, 0.35, 0);
        lame(s, skull, PLATED, -180, 180, a -> 0.48, a -> 1.0, 16, 4, 0.35, 0.06);
        hem(s, skull, LAMELLAR, -180, 180, a -> 0.50 + 0.03 * Math.cos(Math.toRadians(a)), 16, 0.45, 0.20, 0.06);
        // 兜の中央を前後に走る稜
        s.tube(PLATED, 4, new double[] {0.20, 0.34, 0.36, 0.34, 0.26, 0.14}, p(0, 1.9, 3.35), p(0, 3.3, 2.2),
                p(0, 4.2, 0.1), p(0, 3.5, -2.0), p(0, 1.4, -3.45), p(0, -1.6, -3.3));
        s.both(() -> {
            // 眉の板
            s.hull(PLATED, p(0.2, -0.10, 4.35), p(1.5, 0.42, 3.55), p(2.85, 1.0, 1.9), p(2.72, 2.2, 1.9), p(1.3, 2.7, 2.9),
                    p(0, 2.9, 3.25), p(0, 0.9, 4.3), p(2.4, 1.2, 1.2), p(0, 1.2, 2.6));
            // 頬当て。下顎へ向けて絞る
            s.hull(PLATED, p(0, -0.95, 4.85), p(0, -3.7, 3.75), p(0.9, -4.2, 2.9), p(0.75, -0.62, 4.30), p(1.9, -3.2, 2.6),
                    p(2.0, -0.10, 3.0), p(0, -1.6, 2.4));
            s.hull(PLATED, p(1.95, -0.10, 3.05), p(1.85, -3.2, 2.65), p(2.2, -3.7, 1.0), p(2.95, 0.30, 1.5), p(2.95, -0.9, 0.9),
                    p(1.4, -1.5, 1.2));
            for (int i = 0; i < 3; i++) {
                // 息の穴
                s.hull(TAR, p(0.70 + i * 0.36, -2.0 - i * 0.05, 4.06 - i * 0.34), p(0.86 + i * 0.36, -2.0 - i * 0.05, 3.95 - i * 0.34),
                        p(0.66 + i * 0.36, -2.9 - i * 0.04, 3.86 - i * 0.30), p(0.80 + i * 0.36, -2.9 - i * 0.04, 3.74 - i * 0.30),
                        p(0.70 + i * 0.36, -2.4, 3.5 - i * 0.3));
            }
            // 切れ込みの縁と、奥の目
            s.tube(LATTEN, 4, new double[] {0.10, 0.17, 0.15, 0.08}, p(0.15, -0.20, 4.50), p(1.35, 0.36, 3.72),
                    p(2.3, 0.78, 2.75), p(2.95, 1.05, 1.75));
            s.tube(LATTEN, 4, new double[] {0.10, 0.16, 0.13, 0.07}, p(0.15, -0.92, 4.72), p(0.95, -0.48, 4.12),
                    p(2.05, -0.02, 3.05), p(3.0, 0.38, 1.55));
            s.hull(EYE, p(0.85, -0.20, 3.35), p(1.75, 0.20, 2.95), p(1.65, 0.34, 2.95), p(0.95, 0.02, 3.35), p(1.3, 0.05, 2.5));
            // こめかみの座
            s.cone(LATTEN, 8, p(2.60, 0.5, -0.1), 1.25, p(3.15, 0.5, -0.1), 1.05);
            s.cone(PLATED, 6, p(3.1, 0.5, -0.1), 0.62, p(3.45, 0.5, -0.1), 0.34);
            wing(s);
            // 首を守る、後ろへ開いた板
            lame(s, skull, PLATED, 66, 180, a -> -0.0, a -> 0.10, 6, 1, 0.3, 0.45);
            hem(s, skull, LATTEN, 66, 180, a -> 0.015, 6, 0.4, 0.2, 0.45);
        });
        // 額から下りる、くちばしの形の真鍮
        s.hull(LATTEN, p(-0.85, 1.75, 3.98), p(0.85, 1.75, 3.98), p(0, 3.0, 3.45), p(0, -0.72, 5.05), p(-0.22, -0.3, 4.6),
                p(0.22, -0.3, 4.6), p(0, 1.5, 4.55), p(0, 1.0, 3.6));
        s.hull(LATTEN, p(-0.62, -3.5, 3.75), p(0.62, -3.5, 3.75), p(0, -2.3, 4.55), p(0, -4.5, 3.55), p(0, -3.4, 4.35),
                p(0, -3.6, 3.0));
    }

    /** 上へ跳ねる3枚の羽根。 */
    private static void wing(Sculpture s) {
        double[] flat = Sculpture.normalize(p(1, 0.12, 0.28));
        feather(s, PLATED, flat, 0.24, new double[] {0.55, 0.72, 0.52, 0}, p(3.05, 0.2, 0.5), p(3.45, 2.6, 0.15),
                p(3.70, 5.0, -0.7), p(3.30, 7.4, -2.1));
        feather(s, PLATED, flat, 0.22, new double[] {0.50, 0.66, 0.46, 0}, p(3.0, 0.2, -0.3), p(3.35, 2.1, -1.1),
                p(3.55, 4.0, -2.3), p(3.2, 5.8, -3.9));
        feather(s, LAMELLAR, flat, 0.20, new double[] {0.45, 0.58, 0.40, 0}, p(2.95, 0.1, -0.9), p(3.2, 1.4, -2.1),
                p(3.35, 2.6, -3.5), p(3.05, 3.8, -5.0));
    }

    /** 顔の見えない頭巾と、首に巻いた布。奥で目だけが薄く光る。 */
    private static void hood(Sculpture s) {
        Relief cowl = new Relief(s, 1, new double[] {-3.8, 3.3, 3.4, -0.2}, new double[] {-2.0, 3.45, 3.9, 0.2},
                new double[] {0.2, 3.45, 4.2, 0.5}, new double[] {2.2, 3.05, 4.0, 0.6}, new double[] {4.0, 2.10, 3.0, 0.3},
                new double[] {5.4, 1.00, 1.5, -0.6}, new double[] {6.1, 0.1, 0.1, -1.6});
        DoubleUnaryOperator open = t -> 40 * Math.sqrt(Math.max(0, 1 - Math.pow(t / 0.62, 4)));
        cowl.plate(COWL, open, t -> 360 - open.applyAsDouble(t), 0, 1, 18, 9, 0.6, 0);
        // 影に沈んだ顔。何も見えない
        s.hull(GLOOM, p(-2.9, -4.2, 0.9), p(2.9, -4.2, 0.9), p(-3.0, 1.6, 1.0), p(3.0, 1.6, 1.0), p(-1.9, 3.7, 1.4), p(1.9, 3.7, 1.4),
                p(-2.3, 0, -1.5), p(2.3, 0, -1.5), p(0, 4.0, -0.5));
        // 額へかぶさる庇。布の折れが何本か走る
        s.hull(COWL, cowl.at(-15, 0.60, -0.1), cowl.at(15, 0.60, -0.1), cowl.at(0, 0.56, 0.9), cowl.at(-24, 0.72, 0.1), cowl.at(24, 0.72, 0.1),
                cowl.at(0, 0.84, 0.35), cowl.at(0, 0.62, -0.9));
        s.both(() -> {
            s.tube(COWL, 5, new double[] {0.62, 0.56, 0.56, 0.54, 0.46, 0.34}, cowl.at(44, 0.0, 0.1), cowl.at(41, 0.18, 0.25),
                    cowl.at(37, 0.34, 0.3), cowl.at(28, 0.48, 0.35), cowl.at(15, 0.57, 0.5), cowl.at(0, 0.60, 0.75));
            s.tube(COWL, 4, new double[] {0.1, 0.42, 0.36, 0.05}, cowl.at(58, 0.06, 0), cowl.at(62, 0.34, 0.1),
                    cowl.at(66, 0.60, 0.1), cowl.at(96, 0.82, 0));
            s.tube(COWL, 4, new double[] {0.05, 0.40, 0.34, 0.05}, cowl.at(94, 0.02, 0), cowl.at(104, 0.26, 0.1),
                    cowl.at(112, 0.50, 0.1), cowl.at(150, 0.80, 0));
            s.hull(EYE, p(0.80, -0.42, 1.20), p(1.55, -0.08, 1.15), p(1.45, 0.04, 1.15), p(0.85, -0.24, 1.20), p(1.1, -0.15, 0.6));
        });
        // 首巻き。太さの違う布を、斜めに何重にも巻く
        double[][] rolls = {{-3.2, 3.75, 1.05, 0.45, 0}, {-4.1, 4.6, 1.20, -0.55, 1.3}, {-4.9, 5.5, 1.10, 0.5, 2.6},
                {-4.0, 4.0, 1.05, 0.8, 4.1}, {-5.4, 4.9, 1.2, -0.3, 0.4}};
        for (double[] roll : rolls) {
            double[][] path = new double[14][];
            for (int i = 0; i < path.length; i++) {
                double a = 2 * Math.PI * i / path.length;
                double r = roll[1] * (1 + 0.05 * Math.sin(a * 3 + roll[4]));
                path[i] = p(Math.sin(a) * r * 1.05, roll[0] + roll[3] * Math.sin(a + roll[4]) - 0.75 * Math.cos(a) + 0.3 * Math.sin(a * 2 + roll[4]),
                        Math.cos(a) * r * 0.92 - 0.1);
            }
            s.loop(COWL, 6, roll[2], path);
        }
        // 胸の前と背へ垂れる端
        rag(s, p(-0.6, -5.2, 5.0), p(0.3, -8.0, 5.9), p(0.9, -10.6, 5.6), 2.0);
        rag(s, p(-1.0, -5.2, -5.0), p(-2.2, -11.0, -6.6), p(-3.4, -16.5, -7.2), 1.7);
        rag(s, p(1.6, -5.2, -5.0), p(2.4, -9.5, -6.2), p(2.0, -13.2, -7.4), 1.4);
    }

    /** 先の尖った、垂れた布。 */
    private static void rag(Sculpture s, double[] a, double[] b, double[] c, double half) {
        s.hull(COWL, p(a[0] - half, a[1], a[2]), p(a[0] + half, a[1], a[2] + 0.1), p(a[0], a[1], a[2] - 0.35),
                p(b[0] - half * 0.9, b[1] + 0.4, b[2]), p(b[0] + half * 0.8, b[1], b[2]), p(b[0], b[1], b[2] - 0.3));
        s.hull(COWL, p(b[0] - half * 0.9, b[1] + 0.4, b[2]), p(b[0] + half * 0.8, b[1], b[2]), p(b[0], b[1], b[2] - 0.3), c,
                p(b[0], b[1] + 0.2, b[2] + 0.15));
    }

    // ------------------------------------------------------------ 腕

    /** 大きな丸い肩当て。板を下へ重ね、首側に立ち上がりの縁が付く。 */
    private static void pauldron(Sculpture s) {
        s.at(0.75, 0.5, 0, 0, 0, -14, () -> s.scaled(0.80, 0.82, 0.86, () -> {
            s.chamfer(LAMELLAR, -2.6, -3.2, -2.6, 2.2, 2.2, 2.6, 1.0);
            Relief dome = new Relief(s, 1, new double[] {-5.2, 3.3, 4.2}, new double[] {-3.2, 3.55, 4.55},
                    new double[] {-1.0, 3.55, 4.55}, new double[] {1.2, 3.15, 4.05}, new double[] {3.0, 2.15, 2.8},
                    new double[] {4.0, 0.9, 1.2}, new double[] {4.25, 0.1, 0.1});
            double a0 = -64;
            double a1 = 244;
            lame(s, dome, PLATED, a0 + 10, a1 - 10, a -> 0.02, a -> 0.20, 12, 1, 0.35, -0.05);
            hem(s, dome, LATTEN, a0 + 10, a1 - 10, a -> 0.035, 12, 0.60, 0.22, -0.05);
            lame(s, dome, ENGRAVED, a0 + 6, a1 - 6, a -> 0.16, a -> 0.36, 12, 1, 0.35, 0.18);
            hem(s, dome, PLATED, a0 + 6, a1 - 6, a -> 0.17, 12, 0.40, 0.18, 0.18);
            lame(s, dome, PLATED, a0 + 3, a1 - 3, a -> 0.32, a -> 0.52, 12, 1, 0.35, 0.40);
            hem(s, dome, PLATED, a0 + 3, a1 - 3, a -> 0.33, 12, 0.40, 0.18, 0.40);
            lame(s, dome, ENGRAVED, a0, a1, a -> 0.48, a -> 1.0, 12, 4, 0.40, 0.62);
            hem(s, dome, CHASED, a0, a1, a -> 0.505, 12, 0.75, 0.24, 0.62);
            // 前後の縁。下まで通す
            for (double a : new double[] {a0 + 4, a1 - 4}) {
                double[][] path = new double[7][];
                double[] radii = new double[7];
                for (int i = 0; i < 7; i++) {
                    path[i] = dome.at(a, 0.02 + 0.80 * i / 6, 0.45);
                    radii[i] = 0.42;
                }
                s.tube(CHASED, 5, radii, path);
            }
            // 首側に立ち上がる、三日月の板
            int pieces = 12;
            for (int i = 0; i < pieces; i++) {
                double b0 = Math.toRadians(-52 + 284.0 * i / pieces);
                double b1 = Math.toRadians(-52 + 284.0 * (i + 1) / pieces);
                double h0 = 1.35 * Math.sin(Math.PI * i / pieces) + 0.25;
                double h1 = 1.35 * Math.sin(Math.PI * (i + 1) / pieces) + 0.25;
                s.hull(PLATED, crest(b0, 0, -1.8), crest(b1, 0, -1.8), crest(b0, h0, -2.5), crest(b1, h1, -2.5),
                        crest(b0, 0, -2.3), crest(b1, 0, -2.3), crest(b0, h0, -2.85), crest(b1, h1, -2.85));
                s.hull(LATTEN, crest(b0, h0 - 0.05, -2.35), crest(b1, h1 - 0.05, -2.35), crest(b0, h0 + 0.3, -2.7),
                        crest(b1, h1 + 0.3, -2.7), crest(b0, h0 - 0.05, -3.0), crest(b1, h1 - 0.05, -3.0));
            }
            // 板を貫く縦の稜
            s.tube(PLATED, 4, new double[] {0.3, 0.42, 0.42, 0.24}, dome.at(90, 0.50, 0.7), dome.at(90, 0.66, 0.7),
                    dome.at(90, 0.84, 0.7), dome.at(90, 0.98, 0.7));
        }));
    }

    /** 肩当ての首側の縁の点。{@code b} は前から上を通って後ろへ回る角度。 */
    private static double[] crest(double b, double rise, double x) {
        double ry = 4.35 + rise;
        double rz = 4.25 + rise;
        return p(x + 0.0, Math.sin(b) * ry - 0.6, Math.cos(b) * rz);
    }

    private static void upperArm(Sculpture s) {
        Relief arm = new Relief(s, 1, new double[] {-8.8, 1.75, 1.75}, new double[] {-4.4, 2.0, 2.05},
                new double[] {0.6, 2.1, 2.1});
        arm.ring(MAIL, 0, 1, 9, 2, 0.3);
        arm.scales(LAMELLAR, LAMELLAR, 0, 360, 0.16, 0.74, 7, 4, 1.7);
        arm.hoop(PLATED, 0.13, 9, 0.9, 0.32);
        arm.hoop(LATTEN, 0.045, 9, 0.45, 0.30);
    }

    private static void forearm(Sculpture s) {
        Relief guard = new Relief(s, 1, new double[] {-7.2, 1.45, 1.5}, new double[] {-4.6, 1.75, 1.85},
                new double[] {-2.0, 2.15, 2.25}, new double[] {0.8, 2.05, 2.15});
        guard.ring(MAIL, 0, 1, 9, 3, 0.3);
        // 外側と手の甲側を覆う板。中央に稜
        lame(s, guard, PLATED, -30, 210, a -> 0.05, a -> 0.72, 8, 3, 0.35, 0.28);
        guard.trim(PLATED, 0.4, 0.55, false, new double[] {88, 0.06}, new double[] {88, 0.36}, new double[] {88, 0.70});
        hem(s, guard, LATTEN, -30, 210, a -> 0.72 - 0.10 * Math.cos(Math.toRadians(a - 90)), 8, 0.6, 0.26, 0.28);
        for (double t : new double[] {0.20, 0.44}) {
            hem(s, guard, LAMELLAR, 210, 330, a -> t, 4, 0.9, 0.26, 0.05);
        }
        // 肘当て。外へ尖る
        s.hull(PLATED, p(1.6, 1.9, -1.9), p(1.6, 1.9, 1.9), p(2.0, -2.0, -2.0), p(2.0, -2.0, 2.0), p(3.35, 0.2, 0), p(2.7, 2.3, 0),
                p(2.8, -2.2, 0), p(1.2, 0, -2.5), p(1.2, 0, 2.5));
        s.hull(CHASED, p(1.7, 1.5, -2.1), p(1.7, 1.5, 2.1), p(2.5, 2.9, 0), p(3.0, 1.9, 0), p(1.9, 2.5, -1.9), p(1.9, 2.5, 1.9),
                p(1.2, 1.9, 0));
        feather(s, PLATED, p(0, 0, 1), 0.42, new double[] {0.9, 0.55, 0}, p(2.7, 1.8, 0), p(3.5, 3.4, 0), p(3.9, 5.2, 0));
        feather(s, LATTEN, p(0, 0, 1), 0.30, new double[] {0.6, 0.35, 0}, p(2.9, -1.5, 0), p(3.5, -2.9, 0), p(3.7, -4.2, 0));
        // 手首の開いた縁
        Relief cuff = new Relief(s, 1, new double[] {-7.7, 1.75, 1.85}, new double[] {-6.3, 2.05, 2.2}, new double[] {-5.4, 1.75, 1.85});
        cuff.ring(PLATED, 0, 1, 9, 2, 0.3);
        cuff.hoop(LATTEN, 0.52, 9, 0.55, 0.22);
        fist(s);
    }

    /** 柄を握る籠手。手の甲は外を向く。 */
    private static void fist(Sculpture s) {
        s.chamfer(PLATED, 0.8, -9.2, -2.0, 2.0, -6.9, 2.0, 0.5);
        for (int i = 0; i < 4; i++) {
            double z = -1.56 + i * 1.04;
            s.tube(PLATED, 5, new double[] {0.56, 0.50, 0.46, 0.34}, p(1.25, -9.2, z), p(-0.5, -9.7, z), p(-1.5, -8.9, z),
                    p(-1.0, -7.6, z));
            s.hull(LATTEN, p(1.3, -9.9, z - 0.3), p(1.3, -9.9, z + 0.3), p(0.6, -10.2, z), p(1.9, -9.3, z), p(1.2, -9.2, z));
        }
        s.tube(PLATED, 5, new double[] {0.56, 0.52, 0.34}, p(1.2, -7.4, 1.9), p(-0.2, -7.0, 2.5), p(-1.7, -7.5, 2.1));
    }

    // ------------------------------------------------------------ 脚

    private static void thigh(Sculpture s) {
        Relief leg = new Relief(s, 1, new double[] {-12.2, 1.75, 1.9}, new double[] {-8.0, 2.05, 2.3},
                new double[] {-4.0, 2.35, 2.6}, new double[] {0.6, 2.35, 2.5});
        leg.ring(MAIL, 0, 1, 10, 3, 0.3);
        lame(s, leg, PLATED, -96, 128, a -> 0.10, a -> 0.84, 10, 3, 0.4, 0.30);
        leg.trim(PLATED, 0.40, 0.55, false, new double[] {4, 0.12}, new double[] {4, 0.45}, new double[] {4, 0.72});
        // 上の縁。先の割れた真鍮の飾り板
        DoubleUnaryOperator edge = a -> 0.62 + 0.10 * Math.cos(Math.toRadians((a - 10) * 4.5));
        lame(s, leg, CHASED, -84, 116, edge, a -> 0.88, 10, 1, 0.3, 0.52);
        hem(s, leg, LATTEN, -84, 116, edge, 10, 0.40, 0.22, 0.52);
        hem(s, leg, LATTEN, -84, 116, a -> 0.88, 8, 0.50, 0.26, 0.52);
    }

    private static void shin(Sculpture s) {
        Relief greave = new Relief(s, 1, new double[] {-11.4, 1.50, 1.6, 0, 0.2}, new double[] {-9.0, 1.60, 1.8, -0.1, 0.4},
                new double[] {-5.6, 2.00, 2.25, -0.25, 0.6}, new double[] {-2.6, 2.15, 2.35, -0.2, 0.5},
                new double[] {1.2, 1.95, 2.05});
        greave.ring(MAIL, 0, 1, 10, 4, 0.3);
        lame(s, greave, PLATED, -118, 118, a -> 0.02, a -> 0.70, 10, 3, 0.4, 0.22);
        greave.trim(PLATED, 0.36, 0.45, false, new double[] {0, 0.04}, new double[] {0, 0.35}, new double[] {0, 0.62});
        hem(s, greave, LAMELLAR, 118, 242, a -> 0.30, 4, 0.8, 0.25, 0);
        hem(s, greave, LAMELLAR, 118, 242, a -> 0.55, 4, 0.8, 0.25, 0);

        // 膝。彫りの入った盾の板と、その下へ重ねた2枚の山形
        s.at(0, 0, 0, -6, 0, 0, () -> {
            s.hull(ENGRAVED, p(-2.2, 1.5, 1.2), p(2.2, 1.5, 1.2), p(0, 2.3, 1.9), p(-2.2, 1.6, 2.1), p(2.2, 1.6, 2.1), p(0, 1.9, 2.9),
                    p(-2.1, -0.8, 1.9), p(2.1, -0.8, 1.9), p(0, -2.5, 2.9), p(-1.3, 0.6, 3.4), p(1.3, 0.6, 3.4), p(0, -0.6, 3.7));
            double[][] rim = {{-2.35, 1.75, 1.8}, {0, 2.45, 2.7}, {2.35, 1.75, 1.8}, {2.2, -0.9, 1.8}, {0, -2.75, 2.8}, {-2.2, -0.9, 1.8}};
            double[][] tube = new double[7][];
            for (int i = 0; i < 7; i++) {
                tube[i] = p(rim[i % 6][0], rim[i % 6][1], rim[i % 6][2]);
            }
            s.tube(LATTEN, 4, new double[] {0.34, 0.34, 0.34, 0.34, 0.34, 0.34, 0.34}, tube);
            s.hull(PLATED, p(0, 1.8, 3.0), p(-0.45, 0.2, 3.5), p(0.45, 0.2, 3.5), p(0, -2.0, 3.2), p(0, -0.2, 4.25));
        });
        for (int i = 0; i < 2; i++) {
            double y = -2.3 - i * 1.75;
            double w = 2.45 - i * 0.15;
            double z = 3.15 - i * 0.25;
            Finish under = i == 0 ? PLATED : LATTEN;
            s.both(() -> {
                s.hull(PLATED, p(0, y - 0.4, z), p(0, y - 2.1, z - 0.1), p(w, y + 1.5, z - 1.9), p(w - 0.1, y - 0.2, z - 1.9),
                        p(0, y - 1.2, z + 0.35), p(0, y - 1.2, z - 0.7), p(w - 0.5, y + 0.6, z - 2.3));
                s.hull(under, p(0, y - 1.9, z + 0.05), p(0, y - 2.5, z - 0.05), p(w, y - 0.1, z - 1.85), p(w, y - 0.6, z - 1.9),
                        p(0, y - 2.1, z + 0.28), p(0, y - 2.2, z - 0.5), p(w - 0.5, y - 0.4, z - 2.2));
            });
        }
        foot(s);
    }

    /** 鉄靴。板を重ね、先は真鍮で尖る。くるぶしに小さな羽根。 */
    private static void foot(Sculpture s) {
        double f = -12.16;
        double[][] steps = {{-2.5, 1.35, 2.2}, {-0.8, 1.65, 2.9}, {0.9, 1.70, 2.35}, {2.4, 1.62, 1.75}, {3.9, 1.36, 1.25},
                {5.2, 0.95, 0.85}};
        for (int i = 0; i + 1 < steps.length; i++) {
            double[] a = steps[i];
            double[] b = steps[i + 1];
            double lift = i == 0 ? 0 : 0.18;
            s.hull(i % 2 == 0 ? PLATED : ENGRAVED, p(-a[1] - lift * 0.4, f, a[0]), p(a[1] + lift * 0.4, f, a[0]),
                    p(-a[1] * 0.80, f + a[2] * 0.66 + lift, a[0]), p(a[1] * 0.80, f + a[2] * 0.66 + lift, a[0]),
                    p(0, f + a[2] + lift, a[0]), p(-b[1], f, b[0]), p(b[1], f, b[0]),
                    p(-b[1] * 0.80, f + b[2] * 0.66, b[0]), p(b[1] * 0.80, f + b[2] * 0.66, b[0]), p(0, f + b[2], b[0]));
        }
        s.hull(LATTEN, p(-1.25, f, 4.5), p(1.25, f, 4.5), p(-0.95, f + 0.95, 4.5), p(0.95, f + 0.95, 4.5), p(0, f + 1.3, 4.4),
                p(0, f + 0.35, 8.2), p(-0.5, f, 6.8), p(0.5, f, 6.8), p(0, f + 0.95, 6.4));
        s.both(() -> {
            // 足首の、山形の真鍮
            s.hull(CHASED, p(0, f + 4.6, 2.2), p(0, f + 2.7, 2.75), p(2.05, f + 3.3, -0.3), p(1.95, f + 1.6, -0.2),
                    p(0, f + 3.5, 2.95), p(0, f + 3.3, 1.2), p(1.4, f + 2.6, -1.1));
        });
        s.cone(LATTEN, 7, p(1.5, f + 2.5, -0.5), 0.85, p(2.35, f + 2.5, -0.5), 0.62);
        double[] flat = Sculpture.normalize(p(1, 0, 0.2));
        feather(s, PLATED, flat, 0.18, new double[] {0.42, 0.46, 0}, p(2.1, f + 2.6, -0.8), p(2.6, f + 4.7, -1.7), p(2.5, f + 6.9, -3.1));
        feather(s, LAMELLAR, flat, 0.16, new double[] {0.36, 0.40, 0}, p(2.0, f + 2.4, -1.3), p(2.4, f + 3.8, -2.5), p(2.3, f + 5.2, -3.9));
    }

    // ------------------------------------------------------------ 外套

    /** 腰に巻いた外套。{@code down} は付け根から裾までの割合、{@code k} は横（−1〜1）。 */
    private static double[] drape(double k, double down, double length, double top, double flare, double wrap, double pleat,
                                  double lift) {
        double half = top + flare * down;
        double a = k * (1.25 - 0.18 * down);
        double fold = pleat * (0.25 + down) * Math.sin(k * 17 + 0.6) + pleat * 0.5 * Math.sin(k * 31 + down * 2);
        double x = Math.sin(a) / Math.sin(1.25) * half;
        double z = (1 - Math.cos(a)) * half * wrap - fold - lift;
        return p(x, -down * length, z - 0.25);
    }

    private static void cloak(Sculpture s, boolean low) {
        double length = AttendantDefinition.WAIST_CLOAK * 16;
        int across = 20;
        int up = low ? 4 : 4;
        Random random = new Random(41);
        double[] tear = new double[across + 1];
        for (int u = 0; u <= across; u++) {
            tear[u] = (u % 2 == 0 ? 0.20 : -0.12) * random.nextDouble() + 0.10 * random.nextDouble();
        }
        double[][][] grid = new double[up + 1][across + 1][];
        for (int v = 0; v <= up; v++) {
            for (int u = 0; u <= across; u++) {
                double k = (double) u / across * 2 - 1;
                double part = 1 - (double) v / up;
                double end = low ? 1 + tear[u] : 1;
                double down = (low ? 1 : 0) + part * (low ? end : 1);
                double[] q = drape(-k, down / 2, length * 2, 4.7, 3.4, 0.80, 0.34, 0);
                grid[v][u] = p(q[0], q[1] + (low ? length : 0), q[2]);
            }
        }
        s.shell(low ? MANTLE : PALL, grid, 0.16, false, true);
    }

    private static void smoke(Sculpture s, boolean low) {
        double length = AttendantDefinition.SMOKE_CLOAK * 16;
        int across = 20;
        int up = 5;
        for (int layer = 0; layer < 2; layer++) {
            Random random = new Random(53 + layer);
            double[] tear = new double[across + 1];
            for (int u = 0; u <= across; u++) {
                tear[u] = (u % 2 == 0 ? 0.26 : -0.34) * random.nextDouble() - 0.22 * layer;
            }
            if (layer == 1 && !low) {
                continue;
            }
            double[][][] grid = new double[up + 1][across + 1][];
            for (int v = 0; v <= up; v++) {
                for (int u = 0; u <= across; u++) {
                    double k = (double) u / across * 2 - 1;
                    double part = 1 - (double) v / up;
                    double down = (low ? 0.94 : 0) + part * (low ? 1.06 + tear[u] : 1.10);
                    double[] q = drape(-k, down / 2, length * 2, 5.2, 8.6, 0.74, 0.85, layer * 0.9 - (low ? 0.15 : 0));
                    grid[v][u] = p(q[0], q[1] + (low ? length : 0), q[2]);
                }
            }
            s.shell(SMOKE, grid, 0.16, false, true);
        }
        // 縁から立ちのぼる切れ端
        Random random = new Random(low ? 71 : 67);
        int count = low ? 12 : 8;
        for (int i = 0; i < count; i++) {
            double side = i % 2 == 0 ? 1 : -1;
            double k = side * (low ? 0.25 + 0.75 * ((i / 2 + 1) / 6.0) : 1);
            double down = low ? (i < 6 ? 1.95 : 1.25 + 0.12 * (i - 6)) : 0.10 + 0.22 * (i / 2);
            double[] q = drape(k, down / 2, length * 2, 5.2, 8.6, 0.74, 0.85, 0);
            double size = 6.0 + 5.0 * random.nextDouble();
            wisp(s, p(q[0], q[1] + (low ? length : 0), q[2]), low ? -62 + 50 * random.nextDouble() : 10 + 40 * random.nextDouble(),
                    side > 0 ? 8 + 30 * random.nextDouble() : 172 - 30 * random.nextDouble(), size,
                    (random.nextDouble() < 0.5 ? -1 : 1) * (80 + 90 * random.nextDouble()), 0.75);
        }
    }

    // ------------------------------------------------------------ 武器（切っ先は -Y、刃は +X）

    /** 柄と柄頭。 */
    private static void hilt(Sculpture s, double from, double to, double radius) {
        s.cone(LAMELLAR, 7, p(0, from, 0), radius, p(0, to, 0), radius * 0.92);
        int wraps = (int) Math.round((to - from) / 1.5);
        for (int i = 0; i < wraps; i++) {
            double y = from + (to - from) * (i + 0.5) / wraps;
            s.cone(i % 3 == 1 ? SASH : LAMELLAR, 7, p(0, y - 0.28, 0), radius * 1.16, p(0, y + 0.28, 0), radius * 1.16);
        }
    }

    private static void tassel(Sculpture s, double y) {
        feather(s, SASH, p(0, 0, 1), 0.10, new double[] {0.30, 0.34, 0.20, 0}, p(0.5, y, 0.5), p(1.6, y + 1.2, 0.9), p(2.0, y + 3.0, 1.0),
                p(3.0, y + 4.6, 0.8));
        feather(s, SASH, p(0, 0, 1), 0.10, new double[] {0.24, 0.28, 0}, p(0.5, y, 0.3), p(1.2, y + 1.8, 0.4), p(1.0, y + 3.8, 0.3));
    }

    private static void straight(Sculpture s) {
        double tip = -AttendantDefinition.Arm.TWIN.length() * 16;
        for (int side = -1; side <= 1; side += 2) {
            double k = side;
            s.hull(BLADE, p(0, -3.2, 0.34), p(0, -3.2, -0.34), p(k * 0.98, -3.2, 0), p(k * 0.80, tip + 4, 0), p(0, tip + 4, 0.26),
                    p(0, tip + 4, -0.26), p(k * 0.02, tip, 0));
        }
        s.hull(IRONED, p(-0.24, -3.0, 0.40), p(0.24, -3.0, 0.40), p(-0.14, tip + 7, 0.33), p(0.14, tip + 7, 0.33), p(-0.24, -3.0, -0.40),
                p(0.24, -3.0, -0.40), p(-0.14, tip + 7, -0.33), p(0.14, tip + 7, -0.33));
        s.hull(IRONED, p(0, -5.6, 0), p(-1.25, -3.4, 0), p(1.25, -3.4, 0), p(-0.9, -2.3, 0.5), p(0.9, -2.3, 0.5), p(-0.9, -2.3, -0.5),
                p(0.9, -2.3, -0.5));
        s.both(() -> {
            s.hull(IRONED, p(0, -3.1, 0.55), p(0, -3.1, -0.55), p(0, -2.1, 0.55), p(0, -2.1, -0.55), p(2.7, -2.75, 0.34),
                    p(2.7, -2.75, -0.34), p(2.7, -2.25, 0.34), p(2.7, -2.25, -0.34));
            s.cone(LATTEN, 6, p(2.5, -2.5, 0), 0.55, p(3.3, -2.5, 0), 0.36);
        });
        hilt(s, -2.2, 3.0, 0.46);
        s.cone(IRONED, 6, p(0, 3.0, 0), 0.60, p(0, 4.0, 0), 0.86);
        s.cone(IRONED, 6, p(0, 4.0, 0), 0.86, p(0, 5.2, 0), 0.16);
        tassel(s, 1.9);
    }

    private static void saber(Sculpture s) {
        double tip = -AttendantDefinition.Arm.SABER.length() * 16;
        int n = 9;
        double[][] spine = new double[n + 1][];
        double[][] edge = new double[n + 1][];
        for (int i = 0; i <= n; i++) {
            double k = (double) i / n;
            double y = -2.8 + (tip + 2.8) * k;
            // 中ほどが刃の側へ膨らみ、先は峰の側へ反る
            double x = 3.5 * Math.sin(Math.PI * Math.min(1, k * 1.05)) * (1 - 0.35 * k) - 3.6 * k * k;
            double wide = 2.1 * (0.66 + 0.55 * Math.sin(Math.PI * Math.min(1, k * 1.25))) * (k < 0.72 ? 1 : 1 - Math.pow((k - 0.72) / 0.28, 1.6));
            spine[i] = p(x - wide * 0.42, y, 0);
            edge[i] = p(x + wide * 0.58, y + 0.15, 0);
        }
        double[][][] body = new double[n + 1][][];
        double[][][] keen = new double[n + 1][][];
        for (int i = 0; i <= n; i++) {
            double thick = 0.34 * (1 - 0.6 * i / n);
            double[] c = mid(spine[i], edge[i], 0.42);
            body[i] = new double[][] {z(spine[i], thick * 0.7), z(c, thick), z(c, -thick), z(spine[i], -thick * 0.7)};
            keen[i] = new double[][] {z(c, thick), edge[i], z(c, -thick)};
        }
        s.ribbon(ENGRAVED, java.util.Arrays.copyOf(body, 7), false, false);
        s.ribbon(BLADE, java.util.Arrays.copyOfRange(body, 6, n + 1), false, false);
        s.ribbon(BLADE, keen, false, false);
        // 峰の根元の、茨のような鉤
        for (int i = 0; i < 4; i++) {
            double[] a = mid(spine[1], spine[3], i / 3.5);
            s.hull(IRONED, p(a[0] + 0.2, a[1] - 0.5, 0.2), p(a[0] + 0.2, a[1] + 0.5, 0.2), p(a[0] + 0.2, a[1], -0.25), p(a[0] - 1.1, a[1] + 0.7, 0));
        }
        s.hull(CHASED, p(-1.5, -2.4, 0.5), p(1.5, -2.4, 0.5), p(-1.5, -2.4, -0.5), p(1.5, -2.4, -0.5), p(0, -4.4, 0.45), p(0, -4.4, -0.45),
                p(0, -1.7, 0.7), p(0, -1.7, -0.7));
        s.tube(LATTEN, 5, new double[] {0.5, 0.42, 0.34, 0}, p(1.0, -2.4, 0), p(2.7, -2.3, 0), p(3.5, -3.1, 0), p(3.2, -4.3, 0));
        s.tube(LATTEN, 5, new double[] {0.5, 0.42, 0.34, 0}, p(-1.0, -2.4, 0), p(-2.5, -2.2, 0), p(-3.3, -3.0, 0), p(-2.9, -4.1, 0));
        hilt(s, -2.0, 3.2, 0.48);
        s.hull(CHASED, p(-0.6, 3.0, 0.5), p(0.7, 3.0, 0.5), p(-0.6, 3.0, -0.5), p(0.7, 3.0, -0.5), p(0.9, 4.8, 0.4), p(0.9, 4.8, -0.4), p(-0.7, 4.4, 0),
                p(2.3, 5.4, 0), p(0.4, 5.5, 0));
        tassel(s, 1.9);
    }

    private static double[] mid(double[] a, double[] b, double k) {
        return p(a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k);
    }

    private static double[] z(double[] q, double z) {
        return p(q[0], q[1], q[2] + z);
    }

    /** 長い柄。革と赤い布を巻く。 */
    private static void shaft(Sculpture s, double top, double bottom) {
        s.cone(STAVE, 7, p(0, top, 0), 0.58, p(0, bottom, 0), 0.58);
        for (double y = top + 2.0; y < bottom - 0.8; y += 1.7) {
            boolean red = Math.abs(((y - top) / 1.7) % 5 - 1) < 0.9;
            s.at(0, y, 0, 14, 0, 10, () -> s.cone(red ? SASH : LAMELLAR, 7, p(0, -0.42, 0), 0.74, p(0, 0.42, 0), 0.74));
        }
    }

    /** 柄の節。棘の付いた鉄の輪。 */
    private static void collar(Sculpture s, double y, double radius) {
        s.cone(IRONED, 8, p(0, y - 0.7, 0), radius, p(0, y + 0.7, 0), radius);
        s.cone(LATTEN, 8, p(0, y + 0.55, 0), radius * 1.12, p(0, y + 0.95, 0), radius * 1.12);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI * i / 2;
            s.hull(IRONED, p(Math.cos(a) * radius * 0.8 - Math.sin(a) * 0.3, y, Math.sin(a) * radius * 0.8 + Math.cos(a) * 0.3),
                    p(Math.cos(a) * radius * 0.8 + Math.sin(a) * 0.3, y, Math.sin(a) * radius * 0.8 - Math.cos(a) * 0.3),
                    p(Math.cos(a) * radius * 0.8, y + 0.35, Math.sin(a) * radius * 0.8),
                    p(Math.cos(a) * radius * 2.0, y, Math.sin(a) * radius * 2.0));
        }
    }

    /** 十字架の飾り。表と裏の両面に置く。 */
    private static void cross(Sculpture s, double x, double y, double size, double z) {
        for (int side = -1; side <= 1; side += 2) {
            double f = z * side;
            double g = (z + 0.28) * side;
            s.hull(LATTEN, p(x - size * 0.13, y - size, f), p(x + size * 0.13, y - size, f), p(x - size * 0.13, y + size * 1.3, f),
                    p(x + size * 0.13, y + size * 1.3, f), p(x, y - size * 1.25, f), p(x, y + size * 1.6, f), p(x, y - size, g), p(x, y + size * 1.3, g));
            s.hull(LATTEN, p(x - size * 0.8, y - size * 0.13, f), p(x - size * 0.8, y + size * 0.13, f), p(x + size * 0.8, y - size * 0.13, f),
                    p(x + size * 0.8, y + size * 0.13, f), p(x - size * 1.0, y, f), p(x + size * 1.0, y, f), p(x - size * 0.8, y, g),
                    p(x + size * 0.8, y, g));
        }
    }

    private static void axe(Sculpture s) {
        double tip = -AttendantDefinition.Arm.AXE.length() * 16;
        double head = tip + 9.0;
        shaft(s, head + 2, 11.5);
        collar(s, head + 4.2, 0.95);
        collar(s, 11.3, 0.9);
        s.cone(IRONED, 6, p(0, 12.0, 0), 0.9, p(0, 15.0, 0), 0);
        // 頭の箱と、上の槍先
        s.chamfer(IRONED, -1.35, head - 3.4, -1.0, 1.35, head + 2.2, 1.0, 0.3);
        s.cone(IRONED, 6, p(0, head - 3.2, 0), 1.0, p(0, head - 4.2, 0), 1.2);
        s.cone(IRONED, 6, p(0, head - 4.2, 0), 0.9, p(0, tip, 0), 0);
        // 三日月の刃。刃こぼれを付ける
        int n = 12;
        double[][][] body = new double[n + 1][][];
        double[][][] keen = new double[n + 1][][];
        for (int i = 0; i <= n; i++) {
            double k = i / (double) n * 2 - 1;
            double y = head - 0.6 + (k > 0 ? 9.0 : 6.4) * k;
            double chip = i % 3 == 1 ? -0.55 : 0;
            double[] q = p(7.6 - 2.6 * k * k + chip, y, 0);
            double[] r = p(1.2 + 3.6 * k * k * (k > 0 ? 1.15 : 1.0), head - 0.6 + (k > 0 ? 7.4 : 5.4) * k * (0.35 + 0.65 * k * k), 0);
            double[] c = mid(r, q, 0.72);
            body[i] = new double[][] {z(r, 0.5), z(c, 0.34), z(c, -0.34), z(r, -0.5)};
            keen[i] = new double[][] {z(c, 0.34), q, z(c, -0.34)};
        }
        s.ribbon(IRONED, body, false, false);
        s.ribbon(BLADE, keen, false, false);
        // 背の鉤
        feather(s, IRONED, p(0, 0, 1), 0.55, new double[] {1.7, 1.25, 0.75, 0}, p(-1.0, head - 0.4, 0), p(-3.6, head - 1.2, 0),
                p(-6.0, head - 0.6, 0), p(-8.2, head + 1.4, 0));
        cross(s, 4.1, head - 0.5, 1.5, 0.42);
        cross(s, 0, head - 0.7, 1.9, 1.0);
        s.both(() -> s.cone(IRONED, 6, p(1.5, head + 3.0, 0), 0.5, p(1.5, head + 6.2, 0), 0.5));
        tassel(s, head + 6.5);
    }

    private static void maul(Sculpture s) {
        double tip = -AttendantDefinition.Arm.MAUL.length() * 16;
        double head = tip + 5.4;
        shaft(s, head + 3, 11.5);
        collar(s, head + 5.2, 1.0);
        collar(s, 11.3, 0.9);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI * i / 2 + 0.78;
            feather(s, IRONED, p(-Math.sin(a), 0, Math.cos(a)), 0.25, new double[] {0.45, 0.4, 0}, p(Math.cos(a) * 0.6, 12.0, Math.sin(a) * 0.6),
                    p(Math.cos(a) * 1.7, 13.0, Math.sin(a) * 1.7), p(Math.cos(a) * 1.1, 14.8, Math.sin(a) * 1.1));
        }
        s.cone(IRONED, 6, p(0, 12.0, 0), 0.7, p(0, 15.0, 0), 0);
        // 横に寝た八角の頭。両端が太い
        drum(s, IRONED, head, -3.6, 3.6, 3.3, 3.3);
        s.both(() -> {
            drum(s, IRONED, head, 3.4, 7.2, 4.05, 4.05);
            drum(s, CHASED, head, 3.1, 3.9, 4.2, 4.2);
            drum(s, LATTEN, head, 6.5, 7.0, 4.2, 4.2);
            drum(s, IRONED, head, 7.2, 8.0, 4.05, 3.2);
            for (int i = 0; i < 5; i++) {
                double a = 2 * Math.PI * i / 4;
                double r = i == 4 ? 0 : 2.2;
                s.cone(IRONED, 5, p(7.9, head + Math.sin(a) * r, Math.cos(a) * r), 0.75, p(10.2, head + Math.sin(a) * r, Math.cos(a) * r), 0);
            }
            for (int i = 0; i < 4; i++) {
                double a = Math.PI * i / 2 + Math.PI / 4;
                s.cone(IRONED, 4, p(5.2, head + Math.sin(a) * 3.9, Math.cos(a) * 3.9), 0.6, p(5.4, head + Math.sin(a) * 5.3, Math.cos(a) * 5.3), 0);
            }
        });
        s.cone(IRONED, 6, p(0, head - 3.0, 0), 1.3, p(0, head - 4.0, 0), 1.3);
        s.cone(IRONED, 6, p(0, head - 4.0, 0), 1.0, p(0, tip - 1.4, 0), 0);
        // 表と裏の、黒い八角の石と金の放射
        for (int side = -1; side <= 1; side += 2) {
            double f = side * 3.2;
            double g = side * 3.75;
            s.cone(LATTEN, 8, p(0, head, f), 1.75, p(0, head, g), 1.45);
            s.cone(OBSIDIAN, 8, p(0, head, side * 3.5), 1.15, p(0, head, side * 4.35), 0.55);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4;
                double len = i % 2 == 0 ? 3.1 : 2.6;
                double cx = Math.cos(a);
                double cy = Math.sin(a);
                s.hull(i % 2 == 0 ? LATTEN : IRONED, p(cx * 1.4 - cy * 0.45, head + cy * 1.4 + cx * 0.45, f), p(cx * 1.4 + cy * 0.45, head + cy * 1.4 - cx * 0.45, f),
                        p(cx * 1.5, head + cy * 1.5, g), p(cx * len, head + cy * len, side * 3.3), p(cx * 1.6, head + cy * 1.6, side * 2.8));
            }
        }
        tassel(s, head + 7.5);
    }

    /** x 方向に寝た八角の柱。 */
    private static void drum(Sculpture s, Finish finish, double y, double x0, double x1, double r0, double r1) {
        double[][] points = new double[16][];
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * (i + 0.5) / 4;
            points[i] = p(x0, y + Math.sin(a) * r0, Math.cos(a) * r0);
            points[i + 8] = p(x1, y + Math.sin(a) * r1, Math.cos(a) * r1);
        }
        s.hull(finish, points);
    }

    private static void great(Sculpture s) {
        double tip = -AttendantDefinition.Arm.GREAT.length() * 16;
        // 刃こぼれのある、幅の広い刃。根元で一度くびれる
        double[][] outline = {{-3.0, 2.9}, {-6.2, 2.1}, {-7.0, 2.75}, {-12.4, 2.55}, {-12.9, 2.2}, {-18.6, 2.5}, {-19.2, 2.15}, {-25.0, 2.55},
                {-25.6, 2.25}, {tip + 5.4, 2.6}, {tip, 0.02}};
        int n = outline.length;
        double[][][] body = new double[n][][];
        double[][][] keen = new double[n][][];
        for (int i = 0; i < n; i++) {
            double y = outline[i][0];
            double w = outline[i][1];
            double thin = i + 1 == n ? 0.03 : 0.42;
            double thick = i + 1 == n ? 0.05 : 0.55;
            body[i] = new double[][] {p(0, y, thick), p(w * 0.66, y, thin), p(w * 0.66, y, -thin), p(0, y, -thick)};
            keen[i] = new double[][] {p(w * 0.66, y, thin), p(w, y, 0), p(w * 0.66, y, -thin)};
        }
        s.both(() -> {
            s.ribbon(IRONED, body, false, false);
            s.ribbon(BLADE, keen, false, false);
        });
        // 樋と、そこに刻まれた文字
        for (int side = -1; side <= 1; side += 2) {
            s.hull(RUNE, p(-0.55, -8.5, side * 0.60), p(0.55, -8.5, side * 0.60), p(-0.45, tip + 8, side * 0.60), p(0.45, tip + 8, side * 0.60),
                    p(0, tip + 6, side * 0.58), p(0, -10, side * 0.4));
        }
        // 根元に絡む茨
        s.both(() -> {
            for (int side = -1; side <= 1; side += 2) {
                s.tube(IRONED, 4, new double[] {0.34, 0.30, 0.24, 0}, p(1.6, -3.2, side * 0.6), p(1.9, -6.0, side * 0.7), p(0.9, -8.6, side * 0.75),
                        p(1.5, -11.5, side * 0.65));
            }
            s.hull(IRONED, p(1.6, -3.0, 0.3), p(1.6, -3.0, -0.3), p(3.0, -4.6, 0), p(3.9, -6.4, 0), p(2.2, -6.0, 0));
            s.hull(IRONED, p(0, -2.9, 0.85), p(0, -2.9, -0.85), p(0, -1.6, 0.85), p(0, -1.6, -0.85), p(4.6, -2.3, 0.5), p(4.6, -2.3, -0.5),
                    p(4.6, -1.5, 0.5), p(4.6, -1.5, -0.5));
            s.cone(SASH, 6, p(2.2, -2.1, 0), 0.92, p(3.2, -2.0, 0), 0.86);
            s.hull(IRONED, p(4.3, -3.0, 0.5), p(4.3, -3.0, -0.5), p(4.3, -0.9, 0.5), p(4.3, -0.9, -0.5), p(5.9, -3.0, 0), p(5.7, -0.8, 0), p(5.2, -1.9, 0.75),
                    p(5.2, -1.9, -0.75));
        });
        s.hull(IRONED, p(-1.3, -2.2, 0.8), p(1.3, -2.2, 0.8), p(0, -5.4, 0.7), p(0, -0.9, 0.9), p(0, -2.4, 1.35), p(-1.3, -2.2, -0.8), p(1.3, -2.2, -0.8),
                p(0, -5.4, -0.7), p(0, -0.9, -0.9), p(0, -2.4, -1.35));
        hilt(s, -1.2, 7.6, 0.58);
        s.cone(IRONED, 7, p(0, 7.4, 0), 0.74, p(0, 8.6, 0), 1.15);
        s.cone(IRONED, 7, p(0, 8.6, 0), 1.15, p(0, 9.9, 0), 0.55);
        tassel(s, 5.0);
    }
}
