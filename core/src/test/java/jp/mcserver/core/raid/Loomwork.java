package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Regalia.blend;
import static jp.mcserver.core.raid.Regalia.bump;
import static jp.mcserver.core.raid.Regalia.cloud;
import static jp.mcserver.core.raid.Regalia.grain;
import static jp.mcserver.core.raid.Regalia.hash;

import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 綻びの織女の素材の色（`raid_species.md` §5）。
 *
 * <p>黒と赤を主とし、金は糸と背の衣に限る。狂王の金と違い、<b>彼女の金はただの金糸なので光らせない。</b>
 */
final class Loomwork {

    private Loomwork() {
    }

    private static final double[] SHINE = Sculpture.normalize(Sculpture.p(-0.34, 0.70, 0.62));

    // ------------------------------------------------------------ 顔の置き場所（頭の座標）

    static final double EYE_X = 1.28;
    static final double EYE_Y = -0.04;
    static final double EYE_HALF = 0.88;

    /** 頬の裂け目。{@code 始点 x, y, 終点 x, y, 始まりの太さ, 終わりの太さ}。 */
    private static final double[][] RIPS = {{1.86, -0.92, 1.96, -1.26, 0.01, 0.036}, {1.96, -1.26, 1.80, -1.62, 0.036, 0.028},
            {1.80, -1.62, 1.88, -2.00, 0.028, 0.01}, {1.96, -1.26, 2.22, -1.42, 0.024, 0.01}};

    /**
     * 1画素の色（赤・緑・青・不透明度）。描かないなら null。
     *
     * @param at     部位の中の位置（単位）
     * @param normal 普段の姿勢での、曲面の法線
     * @param edge   折れ目の縁に掛かっている強さ（0〜1）
     * @param cloth  布の上の位置 {@code {番号, 横, 裾からの高さ, 襞の深さ}}。無ければ null
     */
    static double[] color(Finish finish, double[] at, double[] normal, double edge, double[] cloth) {
        double fine = grain(at, 5);
        double broad = cloud(11, at, 2.6);
        double facing = Math.max(0, Sculpture.dot(normal, SHINE));
        double shine = Math.pow(facing, 7);
        double sheen = Math.pow(facing, 2.6);
        switch (finish) {
            case MASK -> {
                return face(at, fine, broad, normal);
            }
            case FLESH -> {
                double k = 1 + (fine - 0.5) * 0.04 + (broad - 0.5) * 0.08;
                double lit = Math.max(0.52, Math.min(1.20, 0.86 + 0.24 * facing + 0.14 * shine));
                double[] c = {210 * k * lit, 180 * k * Math.pow(lit, 0.95), 190 * k * Math.pow(lit, 0.80), 255};
                double vein = Regalia.web(Sculpture.p(at[0], at[1] * 0.6, at[2]), 2.9);
                blend(c, 122, 110, 158, vein < 0.05 ? 0.10 : 0);
                return c;
            }
            case GLANCE -> {
                return eye(at);
            }
            case TRESS -> {
                double strand = grain(Sculpture.p(at[0] * 2.6, at[1] * 0.20, at[2] * 2.6), 2.4);
                double k = 0.74 + (strand - 0.5) * 0.70 + 2.0 * shine + 0.60 * sheen;
                double[] c = {46 * k + 4, 30 * k + 3, 36 * k + 5, 255};
                // 毛先だけが、内側から焼けたように赤い
                double tip = Math.max(0, Math.min(1, (-1.5 - at[1]) / 7.5));
                blend(c, 168 * k + 24, 50 * k, 26 * k, 0.52 * tip * (0.4 + 0.8 * strand));
                return c;
            }
            case CHITIN -> {
                // 節に沿って走る細かな溝と、縁に残る赤錆色
                double groove = grain(Sculpture.p(at[0] * 0.7, at[1] * 2.0, at[2] * 0.7), 2);
                double k = 0.72 + (groove - 0.5) * 0.30 + (broad - 0.5) * 0.70 + (fine - 0.5) * 0.16;
                double[] c = {19 * k, 14 * k, 19 * k, 255};
                blend(c, 78, 18, 18, 0.34 * Math.max(0, cloud(17, at, 3.8) - 0.46) / 0.54);
                blend(c, 190, 160, 168, 0.60 * Math.pow(facing, 12) + 0.05 * sheen);
                blend(c, 112, 54, 52, 0.36 * edge);
                double scar = Regalia.web(Sculpture.p(at[0], at[1] * 0.5, at[2]), 2.4);
                blend(c, 10, 7, 11, scar < 0.05 && cloud(19, at, 3) > 0.5 ? 0.75 : 0);
                return c;
            }
            case LACQUER -> {
                double k = 0.8 + (broad - 0.5) * 0.4;
                double[] c = {16 * k + 60 * sheen, 11 * k + 50 * sheen, 15 * k + 58 * sheen, 255};
                blend(c, 236, 214, 220, 0.75 * Math.pow(facing, 14));
                blend(c, 120, 40, 44, 0.35 * edge);
                return c;
            }
            case THREAD -> {
                double turn = grain(Sculpture.p(at[0] * 0.6 + at[1] * 1.8, at[1] * 1.8 - at[2], at[2] * 0.6), 3);
                double k = 0.44 + 0.34 * turn + 0.34 * facing + 0.95 * shine + 0.45 * edge;
                double[] c = {182 * k, 134 * k, 64 * k + 4, 255};
                blend(c, 74, 46, 24, 0.45 * Math.max(0, 0.44 - broad) / 0.44);
                return c;
            }
            case GAUZE -> {
                return gauze(cloth, facing, shine);
            }
            case COURT -> {
                double hollow = cloth == null ? 0 : cloth[3];
                double weave = grain(Sculpture.p(at[0] * 1.4, at[1] * 0.4, at[2] * 1.4), 5);
                double k = 0.90 + (weave - 0.5) * 0.18 + (broad - 0.5) * 0.24;
                double lit = Math.max(0.12, 1.12 - 1.2 * hollow);
                double[] c = {(20 * k + 24 * sheen + 66 * shine) * lit, (16 * k + 21 * sheen + 62 * shine) * lit,
                        (23 * k + 30 * sheen + 74 * shine) * lit, 255};
                // 地の上に、同じ黒で織り込んだ糸の網
                double web = Regalia.web(at, 2.1);
                blend(c, 58 + 60 * shine, 54 + 60 * shine, 72 + 66 * shine, web < 0.055 ? 0.24 * lit : 0);
                medal(c, at[0] * 0.9 + 40, at[1] * 0.9 + (at[2] > 0 ? 0 : 5), lit);
                blend(c, 128, 28, 30, 0.45 * edge);
                return c;
            }
            case CRIMSON -> {
                double s = cloth == null ? at[0] + at[2] * 0.6 : cloth[1];
                double h = cloth == null ? at[1] : cloth[2];
                double hollow = cloth == null ? 0.3 : cloth[3];
                double[] c = satin(s, h, 1 - hollow, shine);
                blend(c, 236, 84, 60, 0.30 * edge);
                return c;
            }
            case STANDARD -> {
                return standard(at, cloth, facing, shine, sheen, edge);
            }
            case VIOLET -> {
                double weave = grain(Sculpture.p(at[0] * 1.2, at[1] * 0.5, at[2] * 1.2), 5);
                double k = 1.05 + (weave - 0.5) * 0.20 + (broad - 0.5) * 0.44 + 0.30 * sheen + 0.30 * shine;
                double[] c = {146 * k, 72 * k, 84 * k, 255};
                // 色の抜けた所
                blend(c, 214 * k, 138 * k, 124 * k, 0.70 * Math.max(0, cloud(31, at, 1.6) - 0.55) / 0.45);
                blend(c, 150, 84, 74, 0.45 * edge);
                return c;
            }
            case RUBY -> {
                double k = Math.min(1, 0.18 + 0.35 * broad + 1.1 * shine + 0.45 * edge + 0.25 * facing);
                return new double[] {120 + 135 * k, 10 + 120 * k * k, 18 + 110 * k * k, 255};
            }
            case PEARL -> {
                double k = 0.42 + 0.44 * facing + 0.9 * shine;
                return new double[] {160 * k, 150 * k, 158 * k, 255};
            }
            case PETAL -> {
                double k = 0.55 + 0.55 * cloud(37, at, 0.7) + 0.5 * shine + 0.35 * facing;
                double[] c = {168 * k, 18 * k, 22 * k, 255};
                blend(c, 240, 96, 72, 0.45 * edge);
                return c;
            }
            case STARRY -> {
                // 芯は白く、棘の先ほど淡い金になる
                double far = Math.min(1, Math.sqrt(Sculpture.dot(at, at)) / 14);
                double k = 0.94 + 0.10 * facing + (fine - 0.5) * 0.05;
                double[] c = {255 * k, 252 * k, 240 * k, 255};
                blend(c, 255, 214, 122, 0.75 * far * far);
                blend(c, 255, 255, 255, 0.6 * edge);
                return c;
            }
            case LUNAR -> {
                double k = 1.02 + 0.08 * facing + (fine - 0.5) * 0.05;
                double[] c = {228 * k, 236 * k, 252 * k, 255};
                // 海と、縁の明るい窪み
                double sea = Math.max(0, Math.min(1, (cloud(41, at, 17) - 0.44) * 4));
                blend(c, 138, 156, 204, 0.60 * sea);
                double[] way = Sculpture.normalize(at);
                for (double[] pit : PITS) {
                    double away = Math.acos(Math.min(1, Sculpture.dot(way, Sculpture.normalize(
                            Sculpture.p(pit[0], pit[1], pit[2]))))) / pit[3];
                    blend(c, 150, 166, 208, away < 0.86 ? 0.50 * (0.5 + 0.5 * away) : 0);
                    blend(c, 252, 254, 255, away >= 0.86 && away < 1.08 ? 0.85 : 0);
                }
                return c;
            }
            default -> throw new IllegalStateException("未知の素材: " + finish);
        }
    }

    /** 月の窪み。向きと、広がり（ラジアン）。 */
    private static final double[][] PITS = {{0.5, 0.6, 0.8, 0.24}, {-0.6, -0.2, 0.8, 0.30}, {0.1, -0.7, 0.7, 0.17},
            {-0.3, 0.8, 0.4, 0.15}, {0.9, -0.1, 0.3, 0.26}, {-0.9, 0.3, 0.1, 0.20}, {0.4, 0.2, -0.9, 0.32},
            {-0.5, 0.5, -0.7, 0.22}, {-0.2, -0.6, -0.8, 0.26}, {0.7, -0.6, -0.3, 0.16}, {0.8, 0.6, -0.1, 0.13},
            {-0.7, -0.7, 0.1, 0.18}, {0.3, 0.0, 0.95, 0.12}, {0.0, 0.95, -0.2, 0.18}};

    // ------------------------------------------------------------ 布

    /** 濡れたような赤い繻子。皺の細い光が、布の流れに沿って伸びる。 */
    private static double[] satin(double s, double h, double crest, double shine) {
        double hollow = 0.62 * (1 - crest) * (1 - crest);
        double warp = cloud(3, Sculpture.p(s * 0.5, h * 0.18, 0), 1.6) * 5.0;
        double ridge = Vestment.ridge(Vestment.silk(21, s * 1.10 + warp * 0.45, h * 0.36 + warp * 0.25));
        double silk = Vestment.silk(33, s * 0.7 + warp * 0.3, h * 0.24);
        double k = 0.42 + 0.66 * silk;
        double[] c = {128 * k, 12 * k, 15 * k, 255};
        blend(c, 196, 26, 22, 0.62 * Math.pow(ridge, 3) * (1.1 - 0.7 * hollow));
        blend(c, 226, 52, 36, 0.46 * crest * crest * (0.35 + silk));
        blend(c, 255, 132, 98, 0.55 * Math.pow(ridge, 9) * silk * (0.35 + 0.9 * crest));
        blend(c, 255, 150, 120, 0.30 * shine);
        blend(c, 26, 2, 8, 0.80 * hollow);
        return c;
    }

    /** 黒い布にまばらに散る、赤い糸巻きの紋。 */
    private static void medal(double[] c, double x, double y, double lit) {
        double size = 5.2;
        double row = Math.floor(y / size);
        double column = Math.floor(x / size + (row % 2) * 0.5);
        if (hash(43, column, row, 0) < 0.84) {
            return;
        }
        double u = (x / size + (row % 2) * 0.5 - column - 0.5) * size;
        double v = (y / size - row - 0.5) * size;
        double r = Math.hypot(u, v);
        double turn = Math.atan2(u, v);
        double ring = Math.abs(r - 1.05) < 0.10 || Math.abs(r - 0.34) < 0.09 ? 1 : 0;
        double spoke = r < 1.05 && r > 0.34 && Math.abs(Math.sin(turn * 4 + r * 2.2)) < 0.30 ? 1 : 0;
        blend(c, 158 * lit, 26 * lit, 26 * lit, 0.72 * Math.max(ring, spoke));
    }

    /** 旗の縁取りの幅（単位）。 */
    private static final double HEM = 1.0;

    /** 三つの国の旗。裾は裂け、色は褪せ、紋章は半ば擦り切れている。 */
    private static double[] standard(double[] at, double[] cloth, double facing, double shine, double sheen,
                                     double edge) {
        int land = (int) Math.round(cloth[0]);
        double s = cloth[1];
        double h = cloth[2];
        double hollow = cloth[3];
        double tear = tear(land, s);
        double hole = cloud(53 + land, Sculpture.p(s, h * 0.42, land), 1.5);
        if (h < tear || hole < 0.20 * Math.max(0, 1 - h / 12) + 0.04) {
            return null;
        }
        double fray = h < tear + 0.35 || hole < 0.20 * Math.max(0, 1 - h / 12) + 0.075 ? 1 : 0;
        double weave = grain(Sculpture.p(s, h, 2), 5);
        double thread = grain(Sculpture.p(s * 2.2, h * 0.22, 3), 3);
        double broad = cloud(59, Sculpture.p(s, h, land * 7), 3.4);
        double k = (0.90 + (weave - 0.5) * 0.16 + (thread - 0.5) * 0.18 + (broad - 0.5) * 0.30)
                * Math.max(0.16, 1.14 - 1.10 * hollow);
        double[] c = switch (land) {
            case 0 -> new double[] {(136 * k + 60 * sheen * k), 17 * k + 12 * sheen * k, 19 * k + 10 * sheen * k, 255};
            case 1 -> new double[] {196 * k, 187 * k, 180 * k, 255};
            default -> new double[] {23 * k + (13 * sheen + 12 * shine) * k, 20 * k + (13 * sheen + 14 * shine) * k,
                    27 * k + (19 * sheen + 20 * shine) * k, 255};
        };
        // 白は、古い血と煤で下から汚れている
        if (land == 1) {
            double soil = Math.max(0, Math.min(1, (13 + 6 * (broad - 0.5) - h) / 13));
            blend(c, 104 * k, 78 * k, 76 * k, 0.75 * soil);
            blend(c, 130 * k, 34 * k, 34 * k, 0.60 * Math.max(0, cloud(67, Sculpture.p(s, h * 0.6, 1), 2.6) - 0.62) / 0.38);
        } else {
            blend(c, 12, 5, 8, 0.45 * Math.max(0, 1 - h / 7));
        }
        double worn = Math.max(0, Math.min(1, (cloud(71, Sculpture.p(s, h, land), 1.3) - 0.24) * 2.6));
        double mark = Math.max(emblem(land, s, h), border(h));
        double gold = (0.60 + 0.30 * thread + 0.45 * shine + 0.25 * facing) * Math.max(0.25, 1.1 - 0.9 * hollow);
        if (land == 1) {
            blend(c, 122 * gold, 96 * gold, 66 * gold, 0.80 * mark * worn);
        } else {
            blend(c, 190 * gold, 142 * gold, 76 * gold, 0.86 * mark * worn);
        }
        blend(c, c[0] * 1.5 + 22, c[1] * 1.5 + 16, c[2] * 1.5 + 18, 0.60 * fray);
        // 繕った跡。金の糸の縫い目が、布をまたいで走る
        double seam = Math.abs(s - 3.4 * Math.sin(h * 0.21 + land * 2.1) - land * 1.7 + 1.5);
        if (h > 5 && h < 27 && (h * 0.95) % 1 < 0.15 && seam < 0.42) {
            blend(c, 208 * gold, 158 * gold, 82 * gold, 0.90);
        } else if (h > 5 && h < 27 && seam < 0.07) {
            blend(c, 8, 5, 7, 0.75);
        }
        return c;
    }

    /** 裾の裂け目の深さ（裾からの高さ）。細い裂け目がところどころ深く入る。 */
    private static double tear(int land, double s) {
        double jag = 1.5 * cloud(73 + land, Sculpture.p(s, 0, 0), 0.8) + 2.0 * cloud(79 + land, Sculpture.p(s, 5, 0), 2.6) - 0.7;
        double cell = Math.floor(s / 3.1);
        double middle = (cell + 0.25 + 0.5 * hash(83, cell, land, 0)) * 3.1;
        double deep = 3.0 + 7.5 * hash(89, cell, land, 1);
        double slit = Math.max(0, 1 - Math.abs(s - middle) / 0.55);
        return Math.max(0, jag) + deep * Math.pow(slit, 0.7);
    }

    /** 裾に沿う縁取り。 */
    private static double border(double h) {
        double y = h - 3.4;
        return Math.abs(y) < 0.10 || Math.abs(y - HEM) < 0.10
                || y > 0 && y < HEM && Math.abs(y - HEM / 2) < 0.10 ? 0.8 : 0;
    }

    /** 国の紋章。赤は冠を戴く麦、白は日輪、黒は辺境の門。 */
    private static double emblem(int land, double s, double h) {
        double x = s;
        double y = h - 15.5;
        double r = Math.hypot(x, y);
        if (r > 5.2) {
            return 0;
        }
        double ring = Math.abs(r - 4.9) < 0.16 || Math.abs(r - 4.45) < 0.09 ? 1 : 0;
        double side = Math.abs(x);
        boolean on = switch (land) {
            case 0 -> {
                // 麦の穂2本と、その上の冠
                double stem = Math.abs(side - 0.35 - Math.pow((y + 3.6) / 5.2, 2) * 2.4);
                boolean ear = y > -3.4 && y < 1.6 && (stem < 0.14
                        || stem < 0.62 && ((y * 1.7 - stem * 1.6) % 1 + 1) % 1 < 0.52);
                boolean crown = y > 1.2 && y < 1.9 && side < 1.5
                        || y >= 1.9 && y < 3.4 && side < 1.5 && (y - 1.9) / 1.5 < 1 - Math.abs((side + 0.5) % 1 - 0.5) * 2;
                yield ear || crown;
            }
            case 1 -> {
                double turn = Math.atan2(x, y);
                boolean disc = Math.abs(r - 1.5) < 0.20 || r < 0.55;
                boolean ray = r > 1.95 && r < 3.9 && Math.abs(Math.sin(turn * 6)) < 0.62 * (1 - (r - 1.95) / 2.2);
                yield disc || ray;
            }
            default -> {
                boolean tower = side > 1.45 && side < 2.75 && y > -3 && y < 1.5 && !(side > 1.92 && side < 2.28 && y > -0.6 && y < 0.6)
                        || y >= 1.75 && y < 3.3 && Math.abs(side - 2.1) < 0.95 * (1 - (y - 1.75) / 1.55);
                boolean arch = side < 0.85 && y < -1.1 + Math.sqrt(Math.max(0, 0.72 - side * side));
                boolean wall = side <= 1.30 && y > -3 && y < (side < 0.32 || side > 0.80 ? 0.7 : 0.25) && !arch;
                boolean spear = side < 0.12 && y > 0.7 && y < 3.7 || side < 0.42 && Math.abs(y - 3.1) < 0.45 * (1 - side / 0.42);
                yield tower || wall || spear;
            }
        };
        return Math.max(ring, on ? 1 : 0);
    }

    // ------------------------------------------------------------ 金の衣

    /** 織りかけの金の衣。根元は琥珀色で、先へ行くほど淡い。端は裂け、虫食いの穴が開く。 */
    private static double[] gauze(double[] cloth, double facing, double shine) {
        double margin = cloth[0];
        double s = cloth[1];
        double h = cloth[2];
        double far = cloth[3];
        double middleOf = Math.round(s / 30) * 30;
        double half = margin + Math.abs(s - middleOf);
        double tear = Math.min(0.42 * half, 0.06 + 0.40 * cloud(101, Sculpture.p(s * 0.4, h, 0), 0.9)
                + 2.6 * Math.max(0, cloud(103, Sculpture.p(s * 0.2, h, 3), 2.2) - 0.58) * (0.4 + far));
        double rim = margin - tear;
        double cell = Math.floor(h / 6.5);
        for (double k = cell - 1; k <= cell + 1; k++) {
            double row = middleOf / 30;
            if (half > 1.6 && k > 1 && hash(107, k, row, 0) < 0.72) {
                double middle = (k + 0.25 + 0.5 * hash(109, k, row, 1)) * 6.5;
                double across = middleOf + (hash(113, k, row, 2) - 0.5) * 1.9;
                double size = 0.36 + 0.26 * hash(127, k, row, 3);
                rim = Math.min(rim, Math.hypot((h - middle) * 0.55, s - across) - size);
            }
        }
        if (rim < 0) {
            return null;
        }
        double fold = cloud(131, Sculpture.p(s * 1.1, h * 0.16, 0), 1.0);
        double weave = grain(Sculpture.p(s * 1.6, h * 0.5, 1), 4);
        double k = 0.74 + 0.34 * (fold - 0.3) + (weave - 0.5) * 0.08 + 0.30 * facing + 0.36 * shine;
        double t = Math.min(1, far * 1.15);
        double[] c = {(218 + 34 * t) * k, (124 + 92 * t) * k, (74 + 104 * t) * k, 255};
        blend(c, 176 * k, 78 * k, 50 * k, 0.60 * Math.max(0, 0.46 - fold) / 0.46);
        blend(c, 255, 238, 206, 0.60 * Math.max(0, fold - 0.62) / 0.38);
        blend(c, 112, 48, 32, rim < 0.14 ? 0.55 : 0);
        return c;
    }

    // ------------------------------------------------------------ 顔

    private static double[] eye(double[] at) {
        double side = Math.abs(at[0]);
        double x = side - EYE_X;
        double y = at[1] - EYE_Y - 0.03;   // 瞳はわずかに下を向く
        double r = Math.hypot(x, y);
        double[] c = {222, 208, 214, 255};
        blend(c, 176, 104, 116, Math.max(0, Math.min(1, (Math.abs(x) - 0.50) / 0.36)) * 0.60);
        if (r < 0.43) {
            // 上は暗く、下へ向けて明るむ赤い瞳
            double low = Math.max(0, Math.min(1, 0.5 - y / 0.6));
            c = new double[] {116 + 110 * low, 22 + 74 * low, 36 + 70 * low, 255};
            if (r > 0.365) {
                c = new double[] {54, 12, 24, 255};
            } else if (r < 0.15) {
                c = new double[] {26, 6, 14, 255};
            }
            blend(c, 255, 244, 246, Math.hypot(at[0] - Math.signum(at[0]) * EYE_X + 0.14, y - 0.15) < 0.095 ? 0.95 : 0);
        }
        double k = Math.max(-1, Math.min(1, x / EYE_HALF));
        blend(c, 28, 10, 20, Math.max(0, 1 - (WeaverSculpture.lid(k, true) - at[1]) / 0.12) * 0.85);
        return c;
    }

    private static final double[] KEY = Sculpture.normalize(Sculpture.p(-0.46, 0.58, 0.68));

    /** 顔の起伏から計算した明るさ。狂王と同じ考え方だが、彫りを浅く、影を柔らかくする。 */
    private static double relief(double x, double y) {
        double step = 0.13;
        double z = WeaverSculpture.faceZ(x, y);
        double dx = (WeaverSculpture.faceZ(x + step, y) - WeaverSculpture.faceZ(x - step, y)) / (2 * step);
        double dy = (WeaverSculpture.faceZ(x, y + step) - WeaverSculpture.faceZ(x, y - step)) / (2 * step);
        double lit = Math.max(0, Sculpture.dot(Sculpture.normalize(Sculpture.p(-dx, -dy, 1)), KEY));
        double cavity = 0;
        double side0 = Math.abs(x);
        for (double r : new double[] {0.14, 0.34, 0.62}) {
            double around = 0;
            for (int i = 0; i < 6; i++) {
                double a = Math.PI * i / 3;
                around += WeaverSculpture.faceZ(x + Math.cos(a) * r, y + Math.sin(a) * r) / 6;
            }
            cavity += Math.max(-0.05, Math.min(y < -0.8 && y > -1.5 && side0 < 0.6 ? 0.08 : 0.20, around - z)) * (r < 0.2 ? 1.6 : r < 0.4 ? 0.9 : 0.40);
        }
        return Math.max(0.86, Math.min(1.08, (0.93 + 0.15 * lit) * (1 - 0.20 * cavity)));
    }

    /** 青白い顔。紅を引いた目元、赤い唇、左の頬から顎へ走る黒い綻び。口は細い糸で縫われている。 */
    private static double[] face(double[] at, double fine, double broad, double[] normal) {
        double x = at[0];
        double y = at[1];
        double side = Math.abs(x);
        double k = 1 + (fine - 0.5) * 0.012 + (broad - 0.5) * 0.03;
        if (at[2] < 0.1 || y < -4.6) {
            double dim = 0.60 + 0.2 * Math.max(0, normal[1]);
            return new double[] {182 * k * dim, 182 * k * dim, 208 * k * dim, 255};
        }
        double[] c = {216 * k, 184 * k, 190 * k, 255};
        // 生え際へ向けて、青みを帯びた影が落ちる
        blend(c, 158, 150, 204, 0.60 * Math.max(0, Math.min(1, (y - 0.9) / 1.3)) + 0.40 * Math.max(0, Math.min(1, (side - 1.9) / 0.8)));
        // 目元の紅。まぶたから目尻の外へ流れる
        blend(c, 168, 40, 62, 0.50 * bump(side - EYE_X - 0.22, 0.74, y - EYE_Y - 0.52, 0.24));
        blend(c, 142, 26, 50, 0.60 * bump(side - EYE_X - 0.84, 0.34, y - EYE_Y - 0.24, 0.22));
        blend(c, 186, 104, 134, 0.24 * bump(side - EYE_X - 0.1, 0.70, y - EYE_Y + 0.46, 0.14));
        blend(c, 214, 104, 122, 0.52 * bump(side - 1.62, 0.60, y + 0.84, 0.40));
        blend(c, 214, 130, 142, 0.26 * bump(side, 0.24, y + 0.84, 0.22));
        // 唇。小さく、下がふっくらしている
        double mouth = WeaverSculpture.mouth(side);
        double lip = Math.max(0, 1 - Math.pow(side / 0.62, 2.2));
        double bow = 0.21 - 0.07 * Math.exp(-side * side / 0.016);
        boolean upper = y > mouth && y < mouth + bow * Math.pow(lip, 0.7);
        boolean lower = y <= mouth && y > mouth - 0.28 * Math.pow(lip, 0.6);
        if (upper) {
            blend(c, 164, 18, 40, 0.94);
        } else if (lower) {
            blend(c, 206, 34, 54, 0.94);
        }
        double light = relief(x, y);
        for (int i = 0; i < 3; i++) {
            c[i] *= Math.pow(light, i == 2 ? 0.82 : i == 1 ? 1.02 : 1.0);
        }
        if (lower) {
            blend(c, 255, 150, 150, 0.45 * bump(x + 0.16, 0.26, y - mouth + 0.15, 0.06));
        }
        if (side < 0.60 && Math.abs(y - mouth) < 0.030) {
            blend(c, 82, 8, 26, 0.85);
        }
        blend(c, 128, 78, 100, 0.50 * bump(side - 0.14, 0.06, y + 1.05, 0.042));   // 鼻の穴
        // まぶたの折れ目と際
        double across = (side - EYE_X) / EYE_HALF;
        if (Math.abs(across) < 1.35) {
            double in = Math.max(-1, Math.min(1, across));
            double crease = WeaverSculpture.lid(in, true) + 0.24 + 0.06 * (1 - in * in) - Math.max(0, across - 1) * 0.2;
            blend(c, 86, 18, 40, 0.70 * Math.max(0, 1 - Math.abs(y - crease) / 0.045) * (across > -0.9 ? 1 : 0));
            double under = WeaverSculpture.lid(in, false) - y;
            blend(c, 96, 22, 44, under > -0.02 && under < 0.05 && Math.abs(across) <= 1 ? 0.18 + 0.36 * Math.max(0, across) : 0);
        }
        // 左の頬の綻び。目尻の下から顎へ、縫い目がほどけるように細く裂ける
        double rip = 9;
        for (double[] w : RIPS) {
            double[] a = {w[0], w[1]};
            double dx = w[2] - w[0];
            double dy = w[3] - w[1];
            double t = Math.max(0, Math.min(1, ((x - a[0]) * dx + (y - a[1]) * dy) / (dx * dx + dy * dy)));
            double away = Math.hypot(x - a[0] - dx * t, y - a[1] - dy * t);
            rip = Math.min(rip, away - w[4] + (w[4] - w[5]) * t);
        }
        blend(c, 122, 78, 116, rip < 0.06 ? 0.42 : 0);
        blend(c, 26, 8, 22, rip < 0 ? 0.92 : 0);
        // 口を縫う、細い糸。明るい色だと歯に見えるので、唇より暗い赤にする
        for (int i = 0; i < WeaverSculpture.STITCHES; i++) {
            double[][] hole = WeaverSculpture.stitch(i);
            double t = Math.max(0, Math.min(1, (y - hole[1][1]) / (hole[0][1] - hole[1][1])));
            double gap = Math.hypot(x - hole[1][0] - (hole[0][0] - hole[1][0]) * t, y - hole[1][1] - (hole[0][1] - hole[1][1]) * t);
            blend(c, 74, 8, 24, gap < 0.034 ? 0.78 : 0);
        }
        return c;
    }
}
