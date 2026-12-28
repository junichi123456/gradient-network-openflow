package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Regalia.blend;
import static jp.mcserver.core.raid.Regalia.cloud;
import static jp.mcserver.core.raid.Regalia.grain;

import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 葬列の亡者の素材の色（`raid_species.md` §4）。
 *
 * <p>どれも色が抜けて青黒く、<b>足元へ行くほど霧の色に寄り、粒になって欠けて消える</b>。
 * 位置は亡者の足元を原点とする。
 */
final class Mourning {

    private Mourning() {
    }

    /** この高さ（単位）から下が、霧に溶け始める。 */
    static final double MIST = 10;

    private static final double[] MOON = Sculpture.normalize(Sculpture.p(-0.35, 0.70, 0.62));

    static double[] color(Finish finish, double[] at, double[] normal, double edge, double[] cloth) {
        double low = Math.max(0, 1 - at[1] / MIST);
        double grit = 0.72 * cloud(91, at, 1.0) + 0.28 * grain(at, 1.8);
        if (grit < 1.02 * low - 0.10) {
            return null;
        }
        double[] c = base(finish, at, normal, edge, cloth);
        if (c == null) {
            return null;
        }
        // 月明かりの冷たい縁と、下から這い上がる霧
        double rim = Math.pow(Math.max(0, 1 - Math.abs(normal[2])), 3) * Math.max(0, normal[1] + 0.35);
        blend(c, 128, 150, 164, 0.16 * rim);
        blend(c, 116, 134, 146, 0.62 * Math.pow(Math.max(0, 1 - at[1] / (MIST * 1.5)), 1.4));
        return c;
    }

    private static double[] base(Finish finish, double[] at, double[] normal, double edge, double[] cloth) {
        double fine = grain(at, 5);
        double broad = cloud(13, at, 2.4);
        double facing = Math.max(0, Sculpture.dot(normal, MOON));
        double lit = 0.42 + 0.80 * facing;
        double weave = grain(Sculpture.p(at[0] * 1.5, at[1] * 0.35, at[2] * 1.5), 4);
        double k = (0.86 + (weave - 0.5) * 0.34 + (broad - 0.5) * 0.50) * lit;
        switch (finish) {
            case GHOUL -> {
                return flesh(at, fine, broad, facing, edge, cloth);
            }
            case RAG -> {
                return holed(at, 0.13, 0.30) ? null : tint(60, 53, 49, k, 14 * edge);
            }
            case ASH -> {
                return holed(at, 0.10, 0.26) ? null : tint(92, 98, 102, k, 20 * edge);
            }
            case PALL -> {
                return holed(at, 0.05, 0.24) ? null : tint(158, 166, 172, k, 16 * edge);
            }
            case VEIL -> {
                if (holed(at, 0.10, 0.34)) {
                    return null;
                }
                double thread = Math.max(grain(Sculpture.p(at[0] * 3, at[1] * 0.3, at[2] * 3), 5),
                        grain(Sculpture.p(at[0] * 0.4, at[1] * 3, at[2] * 0.4), 5));
                double[] c = tint(178, 190, 198, (0.70 + 0.34 * thread + 0.3 * (broad - 0.5)) * lit, 24 * edge);
                c[3] = Math.min(235, 96 + 90 * thread * broad * 2 + 70 * edge);
                return c;
            }
            case BLOOM -> {
                if (holed(at, 0.06, 0.26)) {
                    return null;
                }
                double[] c = tint(52, 42, 58, k, 12 * edge);
                // 枯れた赤の花。まばらに散る
                double s = Math.atan2(at[0], at[2]) * 4.4;
                double[] thread = Embroidery.scroll(s * 0.85, at[1] * 0.85);
                double red = cloud(63, at, 2.0);
                double tone = (0.42 + 0.75 * thread[0]) * lit;
                blend(c, (150 + 40 * red) * tone, (58 + 40 * red) * tone, (62 + 30 * red) * tone, 0.86 * thread[1]);
                return c;
            }
            case LAMELLA -> {
                // 縦に並ぶ小札と、段ごとの威し糸
                double turn = Math.atan2(at[0], at[2]) * 5.2;
                double row = at[1] / 0.62;
                double y = row - Math.floor(row);
                double x = turn / 0.42 - Math.floor(turn / 0.42);
                double rust = cloud(71, at, 1.2);
                double m = (0.70 + 0.5 * (fine - 0.5) + 0.7 * Math.pow(facing, 5) + 0.5 * edge) * lit;
                double[] c = {58 * m, 54 * m, 54 * m, 255};
                blend(c, 98 * lit, 62 * lit, 44 * lit, 0.60 * Math.max(0, rust - 0.52) / 0.48);
                blend(c, 12, 11, 14, y < 0.16 ? 0.85 : x < 0.12 ? 0.55 : 0);
                blend(c, 84 * lit, 44 * lit, 40 * lit, y > 0.30 && y < 0.62 && x > 0.34 && x < 0.66 ? 0.55 : 0);
                return c;
            }
            case GAUZE -> {
                double wind = at[1] * 1.25 + 0.55 * Math.sin(Math.atan2(at[0], at[2]) + at[1] * 0.2)
                        + 0.5 * cloud(77, at, 2.0);
                double y = wind - Math.floor(wind);
                double stain = cloud(79, at, 1.8);
                double[] c = tint(134, 128, 114, (0.62 + 0.52 * y + (fine - 0.5) * 0.24) * lit, 12 * edge);
                blend(c, 62, 46, 38, 0.65 * Math.max(0, stain - 0.60) / 0.40);
                blend(c, 16, 16, 18, y < 0.13 ? 0.85 : 0);
                return c;
            }
            case STRAW -> {
                double s = cloth == null ? at[0] : cloth[1];
                double h = cloth == null ? at[1] : cloth[2];
                double strand = grain(Sculpture.p(s * 3.2, h * 0.25, 1), 5);
                double ring = Math.abs(h / 1.15 - Math.floor(h / 1.15) - 0.5) * 2;
                double[] c = tint(98, 92, 80, (0.50 + 0.62 * strand + 0.3 * (broad - 0.5)) * lit, 26 * edge);
                blend(c, 18, 17, 18, ring > 0.86 ? 0.6 : 0);
                return c;
            }
            case TRESS -> {
                double strand = grain(Sculpture.p(at[0] * 2.8, at[1] * 0.22, at[2] * 2.8), 2.6);
                return tint(44, 45, 52, (0.50 + 0.95 * strand) * lit + 0.9 * Math.pow(facing, 8), 0);
            }
            default -> throw new IllegalStateException("未知の素材: " + finish);
        }
    }

    private static double[] tint(double r, double g, double b, double k, double lift) {
        return new double[] {r * k + lift, g * k + lift, b * k + lift * 1.1, 255};
    }

    /** 布の穴。下へ行くほど多い。 */
    private static boolean holed(double[] at, double base, double more) {
        double low = Math.max(0, Math.min(1, 1 - at[1] / 17));
        return cloud(53, Sculpture.p(at[0], at[1] * 0.42, at[2]), 1.2) < base + more * low;
    }

    /**
     * 肌と骨。顔の彫刻が {@code cloth} に、面の中の位置と窪みの深さを持たせる。
     * 先頭の番号は 0 が髑髏、1 が干からびた顔、2 が女と子どもの青ざめた顔。
     */
    private static double[] flesh(double[] at, double fine, double broad, double facing, double edge,
                                  double[] cloth) {
        double hollow = cloth == null ? 0.10 : cloth[3];
        int kind = cloth == null ? 1 : (int) Math.round(cloth[0]);
        double k = (0.90 + (fine - 0.5) * 0.14 + (broad - 0.5) * (kind == 2 ? 0.12 : 0.44)) * (0.46 + 0.72 * facing);
        double[] c = kind == 2 ? tint(214, 216, 220, k, 0) : kind == 0 ? tint(206, 194, 172, k, 6 * edge)
                : tint(168, 154, 138, k, 6 * edge);
        if (kind != 2) {
            double crack = Regalia.web(at, 1.5);
            blend(c, 34, 28, 26, crack < 0.05 ? 0.60 : 0);
            blend(c, 66, 58, 52, 0.55 * Math.max(0, 0.42 - broad) / 0.42);
        }
        if (cloth != null) {
            double x = cloth[1];
            double y = cloth[2];
            if (kind != 2 && Math.abs(x) < 0.92 && Math.abs(y + 1.42) < 0.30) {
                // 剥き出しの歯
                double tooth = Math.abs(x) / 0.23;
                boolean gap = tooth - Math.floor(tooth) < 0.22 || Math.abs(y + 1.42) < 0.045;
                double show = kind == 0 ? 0.95 : 0.55;
                blend(c, 176 * (0.5 + facing * 0.6), 166 * (0.5 + facing * 0.6), 142 * (0.5 + facing * 0.6), show);
                blend(c, 14, 12, 12, gap ? 0.85 : 0);
            } else if (kind == 2 && Math.abs(x) < 0.48 && Math.abs(y + 1.36) < 0.10) {
                blend(c, 62, 40, 48, 0.75);
            }
            blend(c, 9, 10, 13, Math.min(0.97, 1.15 * hollow));
        }
        return c;
    }
}
