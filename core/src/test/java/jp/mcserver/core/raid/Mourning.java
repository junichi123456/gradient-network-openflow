package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Regalia.blend;
import static jp.mcserver.core.raid.Regalia.bump;
import static jp.mcserver.core.raid.Regalia.cloud;
import static jp.mcserver.core.raid.Regalia.grain;
import static jp.mcserver.core.raid.Regalia.hash;

import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 葬列の亡者の素材の色（`raid_species.md` §4）。
 *
 * <p>骨の灰色から泥の黒褐色までの、<b>くすんだ色だけ</b>を使う。鮮やかな色は1つも置かない。
 * 衣は上ほど白く褪せ、下ほど泥を吸って黒ずむ。位置は亡者の足元を原点とする。
 */
final class Mourning {

    private Mourning() {
    }

    private static final double[] MOON = Sculpture.normalize(Sculpture.p(-0.30, 0.62, 0.72));

    static double[] color(Finish finish, double[] at, double[] normal, double edge, double[] cloth, Sculpture.Dye dye) {
        // 染みの場所は1体ごとにずらす
        double[] spot = {at[0] + dye.seed() % 17 * 3.7, at[1], at[2] + dye.seed() % 13 * 2.9};
        double[] c = base(finish, at, spot, normal, edge, cloth);
        if (c == null) {
            return null;
        }
        c[0] *= dye.red();
        c[1] *= dye.green();
        c[2] *= dye.blue();
        return c;
    }

    private static double[] base(Finish finish, double[] at, double[] spot, double[] normal, double edge, double[] cloth) {
        double fine = grain(spot, 6);
        double broad = cloud(13, spot, 2.6);
        double facing = Math.max(0, Sculpture.dot(normal, MOON));
        double lit = 0.52 + 0.62 * facing;
        // 縦に流れる織り目
        double weave = grain(Sculpture.p(spot[0] * 1.6, spot[1] * 0.30, spot[2] * 1.6), 4);
        switch (finish) {
            case VISAGE -> {
                return visage(at, spot, fine, broad, lit, cloth);
            }
            case WITHER -> {
                double cord = grain(Sculpture.p(spot[0] * 2.6, spot[1] * 0.35, spot[2] * 2.6), 3);
                return tint(112, 101, 88, (0.66 + 0.44 * cord + 0.30 * (broad - 0.5)) * lit, 4 * edge);
            }
            case LINEN -> {
                return linen(at, spot, fine, broad, weave, lit, edge);
            }
            case SCRIPT -> {
                double[] c = linen(at, spot, fine, broad, weave, lit, edge);
                if (cloth != null) {
                    double wear = cloud(29, spot, 1.7);
                    double low = Math.max(0, 1 - at[1] / 9);
                    double ink = glyph((int) Math.round(cloth[0]), cloth[1], cloth[2]);
                    // 褪せた金の箔。剥げた字は、下地の染みだけが残る
                    blend(c, 118 * lit, 103 * lit, 76 * lit, ink * (wear < 0.36 ? 0.35 : 0.92) * (1 - 0.35 * low));
                    blend(c, 74 * lit, 66 * lit, 54 * lit, Math.abs(cloth[1]) > 0.60 && cloth[0] < 3 ? 0.42 : 0);
                }
                return c;
            }
            case FRAY -> {
                double hole = cloud(53, Sculpture.p(spot[0] * 1.2, spot[1] * 0.35, spot[2] * 1.2), 0.9);
                double low = Math.max(0, Math.min(1, (15 - at[1]) / 8));
                if (at[1] < 16 && hole < 0.10 + 0.22 * low) {
                    return null;
                }
                double[] c = tint(74, 67, 58, (0.70 + 0.50 * weave + 0.4 * (broad - 0.5)) * lit, 8 * edge);
                blend(c, 26, 24, 22, 0.80 * low);
                return c;
            }
            case TAR -> {
                double run = grain(Sculpture.p(spot[0] * 3.4, spot[1] * 0.10, 1), 3);
                double wet = Math.pow(Math.max(0, facing), 3) * Math.max(0, run - 0.62) / 0.38;
                double[] c = tint(38, 38, 34, (0.62 + 0.62 * run) * lit, 5 * edge);
                blend(c, 112, 112, 104, 0.50 * wet);
                blend(c, 56, 49, 40, 0.75 * Math.max(0, 1 - at[1] / 7));
                return c;
            }
            case MIRE -> {
                double crust = cloud(61, Sculpture.p(spot[0], spot[1] * 0.45, spot[2]), 1.0);
                double[] c = tint(68, 59, 48, (0.52 + 0.55 * crust + 0.34 * weave) * lit, 8 * edge);
                blend(c, 24, 21, 19, 0.75 * Math.max(0, 0.50 - broad) / 0.50);
                // 乾いて剥がれかけた、ところどころ白い泥
                blend(c, 128 * lit, 118 * lit, 102 * lit, 0.55 * Math.max(0, crust * fine - 0.52) / 0.48);
                blend(c, 118 * lit, 108 * lit, 94 * lit, 0.45 * Math.max(0, Math.min(1, (at[1] - 5) / 4)));
                return c;
            }
            case CORD -> {
                double twist = (at[0] + at[2]) * 1.7 + at[1] * 2.4;
                double strand = Math.abs(twist - Math.floor(twist) - 0.5) * 2;
                return tint(92, 82, 69, (0.55 + 0.50 * strand + 0.3 * (broad - 0.5) + 0.12 * fine) * lit, 8 * edge);
            }
            default -> throw new IllegalStateException("未知の素材: " + finish);
        }
    }

    /** 骨のように褪せた麻。染み・細いひび・裾の泥。 */
    private static double[] linen(double[] at, double[] spot, double fine, double broad, double weave, double lit, double edge) {
        double[] c = tint(190, 181, 167, (0.88 + 0.16 * (weave - 0.5) + 0.10 * (fine - 0.5) + 0.26 * (broad - 0.5)) * lit, 12 * edge);
        double stain = cloud(79, spot, 3.4);
        blend(c, 138 * lit, 122 * lit, 101 * lit, 0.62 * Math.max(0, stain - 0.58) / 0.42);
        double crack = Regalia.web(Sculpture.p(spot[0], spot[1] * 0.62, spot[2]), 4.6);
        blend(c, 92, 81, 68, crack < 0.055 && cloud(83, spot, 2.2) > 0.52 ? 0.62 : 0);
        // 泥が這い上がる高さは、場所によって違う。袖口も汚れている
        double climb = 9.0 + 6.0 * (cloud(87, Sculpture.p(spot[0], 0, spot[2]), 1.6) - 0.5);
        double soil = Math.max(0, Math.min(1, (climb - at[1]) / 6.5));
        blend(c, 78 * lit, 67 * lit, 54 * lit, 0.92 * Math.pow(soil, 0.85) * (0.80 + 0.35 * weave));
        double cuff = Math.exp(-Math.pow((at[1] - 14.8) / 1.5, 2)) * Math.max(0, Math.min(1, (Math.hypot(at[0], at[2]) - 2.9) / 0.9));
        blend(c, 104 * lit, 90 * lit, 73 * lit, 0.72 * cuff * (0.55 + 0.6 * broad));
        return c;
    }

    /**
     * 顔の無い面。骨の色で、耳の裂け目から褐色の染みが顎へ流れる。
     *
     * @param cloth 傷の番号・正面を 0 とした角・顎からの高さ・窪みの深さ
     */
    private static double[] visage(double[] at, double[] spot, double fine, double broad, double lit, double[] cloth) {
        double[] c = tint(192, 187, 177, (0.90 + 0.08 * (fine - 0.5) + 0.20 * (broad - 0.5)) * lit, 0);
        if (cloth == null) {
            return c;
        }
        double a = cloth[1];
        double h = cloth[2];
        double side = Math.abs(a);
        // 縦の筋状の汚れ。耳から下と、顎の先に濃い
        double streak = grain(Sculpture.p(a * 2.6, h * 0.22, 3), 3.4);
        double flow = 0.85 * bump(side - 1.45, 0.52, h - 1.15, 1.20) + 0.55 * bump(side, 0.55, h - 0.10, 0.60);
        blend(c, 92 * lit, 79 * lit, 65 * lit, flow * (0.25 + 0.95 * streak));
        blend(c, 128 * lit, 118 * lit, 104 * lit, 0.40 * Math.max(0, cloud(97, spot, 0.9) - 0.55) / 0.45);
        double vein = Regalia.web(spot, 1.7);
        blend(c, 104 * lit, 93 * lit, 80 * lit, vein < 0.035 ? 0.45 : 0);
        if (cloth[0] == 1) {
            // 額から顎へ走る、縦の割れ
            double line = 0.20 + 0.16 * Math.sin(h * 2.3) + 0.09 * Math.sin(h * 7.1);
            double wide = 0.035 + 0.055 * bump(h - 2.6, 1.0, 0, 1);
            double gap = Math.abs(a - line);
            blend(c, 26, 23, 21, gap < wide ? 0.94 : 0);
            blend(c, 110 * lit, 98 * lit, 84 * lit, gap < wide + 0.09 ? 0.45 : 0);
            double branch = Math.abs(a - line - (h - 2.55) * 0.55);
            blend(c, 34, 30, 27, h > 2.55 && h < 3.5 && branch < 0.035 ? 0.85 : 0);
            double twig = Math.abs(a - line + (h - 1.5) * 0.8);
            blend(c, 34, 30, 27, h > 0.9 && h < 1.5 && twig < 0.035 ? 0.85 : 0);
        }
        blend(c, 22, 19, 17, Math.min(0.96, 1.15 * cloth[3]));
        return c;
    }

    /** 読めない文字の1画素。{@code x} は帯の中心から、{@code y} は床から。字の濃さ（0〜1）を返す。 */
    private static double glyph(int kind, double x, double y) {
        double size = 1.06;
        double row = Math.floor(y / size);
        int gx = (int) Math.floor((x + 0.45) / 0.18);
        int gy = (int) Math.floor((y / size - row) * 6);
        if (gx < 0 || gx > 4 || gy > 4 || hash(kind, row, 1, 0) < 0.07) {
            return 0;
        }
        boolean across = gy % 2 == 0 && hash(kind, row, 2, gy) < 0.66
                && gx >= (hash(kind, row, 3, gy) < 0.3 ? 1 : 0) && gx <= (hash(kind, row, 4, gy) < 0.3 ? 3 : 4);
        boolean down = gx % 2 == 0 && hash(kind, row, 5, gx) < 0.52
                && gy >= (hash(kind, row, 6, gx) < 0.4 ? 2 : 0) && gy <= (hash(kind, row, 7, gx) < 0.4 ? 2 : 4);
        boolean dot = hash(kind, row, 8 + gx, gy) < 0.10;
        return across || down || dot ? 1 : 0;
    }

    private static double[] tint(double r, double g, double b, double k, double lift) {
        return new double[] {r * k + lift, g * k + lift, b * k + lift, 255};
    }
}
