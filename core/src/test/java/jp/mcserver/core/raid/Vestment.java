package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Regalia.blend;
import static jp.mcserver.core.raid.Regalia.cloud;
import static jp.mcserver.core.raid.Regalia.grain;

import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 不帰の巡礼者の素材の色（`raid_species.md` §4）。
 *
 * <p>黒い絹・翡翠の裏地・金の刺繍・古い真鍮。布の模様は{@link Embroidery}の型紙から引き、
 * それ以外は{@link Regalia}と同じく<b>部位の中の位置と曲面の法線</b>から決める。
 */
final class Vestment {

    private Vestment() {
    }

    private static final double[] SHINE = Sculpture.normalize(Sculpture.p(-0.30, 0.72, 0.62));

    /**
     * 1画素の色（赤・緑・青・不透明度）。描かないなら null。
     *
     * @param at     部位の中の位置（単位）
     * @param normal 普段の姿勢での、曲面の法線
     * @param edge   折れ目の縁に掛かっている強さ（0〜1）
     * @param cloth  布の上の位置 {@code {型紙, 横, 裾からの高さ, 襞の深さ}}。無ければ null
     */
    static double[] color(Finish finish, double[] at, double[] normal, double edge, double[] cloth) {
        double fine = grain(at, 5);
        double broad = cloud(11, at, 2.6);
        double facing = Math.max(0, Sculpture.dot(normal, SHINE));
        double shine = Math.pow(facing, 7);
        // 絹の艶。襞の山だけを広く光らせる
        double sheen = Math.pow(facing, 2.6);
        switch (finish) {
            case ROBE -> {
                double hollow = cloth == null ? 0 : cloth[3];
                double weave = grain(Sculpture.p(at[0] * 1.4, at[1] * 0.4, at[2] * 1.4), 5);
                double k = 0.90 + (weave - 0.5) * 0.20 + (broad - 0.5) * 0.20;
                double lit = Math.max(0.10, 1.10 - 1.25 * hollow);
                double[] c = {(19 * k + 30 * sheen + 16 * shine) * lit, (19 * k + 32 * sheen + 18 * shine) * lit,
                        (23 * k + 37 * sheen + 22 * shine) * lit, 255};
                if (cloth == null) {
                    blend(c, 120, 90, 50, edge * 0.35);
                    return c;
                }
                double s = cloth[1];
                double h = cloth[2];
                if (torn(cloth)) {
                    return null;
                }
                // 地紋。光の当たり方でだけ見える、黒の上の黒
                double[] ground = Embroidery.scroll(s * 0.8 + 3, h * 0.8);
                blend(c, 58 + 40 * shine, 57 + 42 * shine, 70 + 48 * shine, 0.38 * ground[1] * ground[0]);
                double[] thread = Embroidery.get((int) cloth[0]).sample(s, h);
                // 刺繍は布より少し浮いて見えるよう、下に影を落とす
                double drop = Embroidery.get((int) cloth[0]).sample(s - 0.10, h + 0.12)[1];
                blend(c, 6, 5, 8, 0.75 * drop);
                double worn = 0.72 + 0.42 * cloud(47, Sculpture.p(s, h, 3), 1.7);
                double twill = 0.80 + 0.40 * Regalia.hash(9, Math.floor((s + h) * 7), Math.floor((s - h) * 3), 1);
                double gold = (0.24 + 0.86 * thread[0]) * worn * twill * (1.08 - 0.72 * hollow)
                        * (0.72 + 0.42 * facing + 0.50 * shine);
                blend(c, 178 * gold, 134 * gold, 80 * gold, Math.min(1, thread[1] * 1.25));
                return c;
            }
            case JADE -> {
                // 裏から見るので、表の谷がこちらでは山になる
                double crest = cloth == null ? 0.5 : cloth[3];
                double hollow = 0.62 * (1 - crest) * (1 - crest);
                double s = cloth == null ? at[0] : cloth[1];
                double h = cloth == null ? at[1] : cloth[2];
                if (cloth != null && torn(cloth)) {
                    return null;
                }
                // 繻子の皺。布の流れに沿って伸びる細い光が、稲妻のように枝分かれする
                double warp = cloud(3, Sculpture.p(s * 0.5, h * 0.18, 0), 1.6) * 5.0;
                double ridge = ridge(silk(21, s * 1.25 + warp * 0.45, h * 0.42 + warp * 0.25));
                double crumple = ridge(silk(29, s * 0.95 + warp * 0.7, h * 1.15 - warp * 0.5));
                double silk = silk(33, s * 0.7 + warp * 0.3, h * 0.24);
                double k = 0.34 + 0.72 * silk;
                double[] c = {6 * k, 80 * k, 70 * k, 255};
                blend(c, 20, 138, 116, 0.70 * Math.pow(ridge, 3) * (1.1 - 0.7 * hollow));
                blend(c, 16, 122, 104, 0.50 * Math.pow(crumple, 4));
                blend(c, 40, 176, 148, 0.55 * crest * crest * (0.35 + silk));
                blend(c, 120, 234, 204, 0.80 * Math.pow(ridge, 9) * silk * (0.35 + 0.9 * crest));
                blend(c, 108, 226, 196, 0.62 * Math.pow(crumple, 10) * silk);
                blend(c, 140, 240, 214, 0.36 * shine);
                blend(c, 1, 20, 21, 0.72 * hollow);
                blend(c, 60, 150, 128, 0.25 * edge);
                return c;
            }
            case BROCADE -> {
                double s = cloth == null ? at[0] : cloth[1];
                double h = cloth == null ? at[1] : cloth[2];
                double hollow = cloth == null ? 0.3 : cloth[3];
                double k = (0.9 + (fine - 0.5) * 0.2) * (1.25 - 0.95 * hollow);
                double[] c = {20 * k + 14 * shine, 18 * k + 12 * shine, 21 * k + 14 * shine, 255};
                if (cloth != null) {
                    double[] thread = Embroidery.scroll(s, h);
                    double worn = 0.60 + 0.62 * cloud(51, Sculpture.p(s, h, 1), 2.2);
                    double twill = 0.82 + 0.36 * Regalia.hash(9, Math.floor((s + h) * 7), Math.floor((s - h) * 3), 2);
                    double gold = (0.26 + 0.80 * thread[0]) * worn * twill * (1.22 - 0.85 * hollow)
                            * (0.80 + 0.45 * shine);
                    // 花は赤銅、葉と蔓は鈍い金
                    double rose = cloud(61, Sculpture.p(s, h, 5), 2.4);
                    blend(c, 176 * gold, (108 + 26 * rose) * gold, (80 - 10 * rose) * gold, thread[1]);
                }
                return c;
            }
            case SILK -> {
                double weave = grain(Sculpture.p(at[0] * 0.5, at[1] * 1.6, at[2] * 0.5), 5);
                double k = 0.88 + (weave - 0.5) * 0.24 + (broad - 0.5) * 0.36;
                double hollow = cloth == null ? 0 : cloth[3];
                double lit = Math.max(0.10, 1.12 - 1.25 * hollow);
                double[] c = {(20 * k + 32 * sheen + 20 * shine) * lit, (20 * k + 33 * sheen + 21 * shine) * lit,
                        (24 * k + 38 * sheen + 25 * shine) * lit, 255};
                if (cloth != null) {
                    double[] ground = Embroidery.scroll(cloth[1], cloth[2]);
                    blend(c, 66 + 50 * shine, 62 + 50 * shine, 76 + 56 * shine, 0.46 * ground[1] * ground[0]);
                }
                blend(c, 84, 82, 96, 0.35 * edge);
                return c;
            }
            case WICKER -> {
                return wicker(at, normal, fine, broad, shine);
            }
            case BRASS -> {
                // 長く鳴らされて擦れた真鍮。くぼみは黒ずみ、ところどころ緑青が出る
                double stain = cloud(71, at, 0.9);
                double k = 0.13 + 0.30 * stain + (fine - 0.5) * 0.12 + 1.35 * shine
                        + 0.34 * facing + 0.42 * edge;
                double[] c = {150 * k, 115 * k, 72 * k + 4, 255};
                blend(c, 40, 30, 20, 0.62 * Math.max(0, 0.42 - stain) / 0.42);
                blend(c, 58, 98, 80, 0.55 * Math.max(0, cloud(73, at, 1.3) - 0.66) / 0.34);
                return c;
            }
            case STAVE -> {
                double strand = grain(Sculpture.p(at[0] * 2.2, at[1] * 0.16, at[2] * 2.2), 4);
                double knot = cloud(77, Sculpture.p(at[0], at[1] * 0.5, at[2]), 1.4);
                double k = 0.50 + 0.38 * strand + 0.34 * (knot - 0.4) + 1.1 * shine + 0.35 * edge;
                return new double[] {86 * k, 63 * k, 42 * k + 3, 255};
            }
            case GILT -> {
                double k = 0.46 + (fine - 0.5) * 0.22 + (broad - 0.5) * 0.30 + 1.15 * shine
                        + 0.55 * edge + 0.20 * facing;
                return new double[] {176 * k, 134 * k, 76 * k + 4, 255};
            }
            case GEM -> {
                double k = Math.min(1, 0.30 + 0.5 * broad + 0.8 * shine + 0.4 * edge);
                return new double[] {30 + 130 * k, 150 + 100 * k, 150 + 90 * k, 255};
            }
            case PALE -> {
                double k = 1 + (fine - 0.5) * 0.05 + (broad - 0.5) * 0.10;
                double hollow = cloth == null ? 0.18 : cloth[3];
                double lit = Math.max(0.30, Math.min(1.40, 0.72 + 0.58 * facing + 0.30 * shine - 0.85 * hollow));
                // 影は青緑へ沈み、光は冷えた白へ寄る
                double[] c = {206 * k * lit, 194 * k * Math.pow(lit, 0.95), 186 * k * Math.pow(lit, 0.86), 255};
                double vein = Regalia.web(Sculpture.p(at[0], at[1] * 0.7, 0), 2.6);
                blend(c, 118, 134, 140, vein < 0.05 ? 0.16 : 0);
                return c;
            }
            case SHADED -> {
                double[] c = Regalia.color(Finish.SKIN, at, normal, edge, 0);
                // 口元から上へ向かって、笠の影へ沈む。目は見えない
                double deep = Math.max(0, Math.min(1, (at[1] + 4.5) / 2.35));
                double k = 0.95 * (1 - deep) * (1 - deep);
                c[0] = c[0] * k + 5;
                c[1] = c[1] * k * 1.02 + 8;
                c[2] = c[2] * k * 1.05 + 10;
                return c;
            }
            case LEATHER -> {
                double crease = Regalia.web(Sculpture.p(at[0], at[1] * 2.0, at[2]), 1.3);
                double k = 0.9 + (broad - 0.5) * 0.5 + (crease < 0.05 ? -0.35 : 0) + 0.5 * edge;
                return new double[] {30 * k + 42 * shine, 27 * k + 40 * shine, 30 * k + 44 * shine, 255};
            }
            default -> {
                return Mourning.color(finish, at, normal, edge, cloth);
            }
        }
    }

    /** 向きを変えた濃淡を3枚重ねて、格子の目を消したもの。 */
    private static double silk(long seed, double x, double y) {
        double sum = 0;
        for (int i = 0; i < 3; i++) {
            double a = i * 1.05 + 0.3;
            sum += cloud(seed + i, Sculpture.p(x * Math.cos(a) - y * Math.sin(a) + i * 9,
                    x * Math.sin(a) + y * Math.cos(a), i * 5), 1.5);
        }
        return Math.max(0, Math.min(1, 0.5 + (sum / 3 - 0.5) * 1.7));
    }

    /** 0.5 の線の上で 1 になる、尾根のような値。 */
    private static double ridge(double value) {
        return Math.max(0, 1 - Math.abs(value - 0.5) * 2.6);
    }

    /** 裾の先は裂けて、穴が開く。裾からの高さが負のところほど多い。 */
    private static boolean torn(double[] cloth) {
        double h = cloth[2];
        if (h > 0) {
            return false;
        }
        double hole = cloud(53, Sculpture.p(cloth[1], h * 0.45, cloth[0]), 1.0);
        return hole < 0.16 + 0.17 * Math.min(2.4, -h);
    }

    /** 笠の半径。ここから内側へ雷文の帯が入る。 */
    static final double RIM = 8.7;

    /** 編笠。外側は鱗のように重なった編み目、内側は放射状の骨。 */
    private static double[] wicker(double[] at, double[] normal, double fine, double broad,
                                   double shine) {
        double r = Math.hypot(at[0], at[2]);
        double turn = Math.atan2(at[0], at[2]) / (2 * Math.PI) + 0.5;
        double k = 0.86 + (fine - 0.5) * 0.24 + (broad - 0.5) * 0.36;
        if (normal[1] < 0) {
            // 裏。竹の骨と、それを留める輪
            double rib = Math.abs(((turn * 40) % 1) - 0.5) * 2 * r * 2 * Math.PI / 80;
            double ring = Math.abs(((r / 1.5) % 1) - 0.5) * 1.5;
            double[] c = {30 * k, 27 * k, 26 * k, 255};
            blend(c, 74, 60, 44, rib < 0.10 ? 0.75 : 0);
            blend(c, 96, 76, 50, ring < 0.07 ? 0.70 : 0);
            return c;
        }
        if (r > RIM - Embroidery.BAND - 0.10) {
            double[] keys = Embroidery.keys(turn * 14.2 * 3.5, RIM - r);
            double[] c = {26 * k, 23 * k, 24 * k, 255};
            double worn = 0.70 + 0.5 * cloud(47, at, 1.4);
            double gold = (0.28 + 0.84 * keys[0]) * worn * (0.95 + 0.5 * shine);
            blend(c, 182 * gold, 138 * gold, 82 * gold, Math.min(1, keys[1] * 1.2));
            return c;
        }
        // 編み目。段ごとに半目ずらし、下の縁を明るく、上を隣の段の影に沈める
        double tall = 0.62;
        double row = Math.floor(r / tall);
        double across = Math.max(8, Math.round((row + 0.5) * tall * 2 * Math.PI / 0.78));
        double x = (turn * across + (row % 2) * 0.5) % 1;
        double y = r / tall - row;
        double scale = y - 0.32 * Math.pow(Math.abs(x - 0.5) * 2, 2.2);
        double lit = 0.52 + 0.55 * Math.max(0, scale) + 0.20 * Regalia.hash(5, row, Math.floor(x + turn * across), 2);
        double[] c = {43 * k * lit + 26 * shine, 41 * k * lit + 26 * shine, 46 * k * lit + 30 * shine, 255};
        blend(c, 104, 98, 96, scale > 0.52 && scale < 0.70 ? 0.40 : 0);
        blend(c, 6, 6, 8, scale < 0.04 || Math.abs(x - 0.5) > 0.45 ? 0.70 : 0);
        return c;
    }
}
