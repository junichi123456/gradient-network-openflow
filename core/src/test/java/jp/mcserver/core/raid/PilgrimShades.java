package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Sculpture.p;
import static jp.mcserver.core.raid.Sculpture.Finish.ASH;
import static jp.mcserver.core.raid.Sculpture.Finish.BLOOM;
import static jp.mcserver.core.raid.Sculpture.Finish.GAUZE;
import static jp.mcserver.core.raid.Sculpture.Finish.GHOUL;
import static jp.mcserver.core.raid.Sculpture.Finish.BRASS;
import static jp.mcserver.core.raid.Sculpture.Finish.LAMELLA;
import static jp.mcserver.core.raid.Sculpture.Finish.PALL;
import static jp.mcserver.core.raid.Sculpture.Finish.RAG;
import static jp.mcserver.core.raid.Sculpture.Finish.STAVE;
import static jp.mcserver.core.raid.Sculpture.Finish.STRAW;
import static jp.mcserver.core.raid.Sculpture.Finish.TRESS;
import static jp.mcserver.core.raid.Sculpture.Finish.VEIL;

import java.util.Random;
import jp.mcserver.core.raid.Sculpture.Finish;
import jp.mcserver.core.raid.Sculpture.Weave;

/**
 * 不帰の巡礼者に従う、葬列の亡者（`raid_species.md` §4）。
 *
 * <p>1体が1つのモデルで、体は動かない。原点は足元の床、+Z が進む向き、1ブロック16単位。
 * 大人の背は約2ブロック。衣の裾は後ろへ流れ、霧に溶けて消える（{@link Mourning}）。
 */
final class PilgrimShades {

    private PilgrimShades() {
    }

    /** 1単位あたりの画素数。 */
    static final int DENSITY = 6;

    static Sculpture of(Procession.Shade shade) {
        return KnightSculpture.build(switch (shade) {
            case MONK -> PilgrimShades::monk;
            case VEILED -> PilgrimShades::veiled;
            case WARRIOR -> PilgrimShades::warrior;
            case UNBOUND -> PilgrimShades::unbound;
            case ELDER -> PilgrimShades::elder;
            case NOBLE -> PilgrimShades::noble;
            case CHILD -> s -> s.scaled(0.70, 0.70, 0.70, () -> child(s));
            case MAIDEN -> s -> s.scaled(0.95, 0.95, 0.95, () -> maiden(s));
            case TRAVELLER -> PilgrimShades::traveller;
            case BANDAGED -> PilgrimShades::bandaged;
        });
    }

    // ------------------------------------------------------------------ 亡者

    /** 骸骨の僧。大きな数珠を首に掛け、手を合わせて俯く。 */
    private static void monk(Sculpture s) {
        skirt(s, RAG, 1.0, 6.5, 4.6, 3);
        trail(s, RAG, 5, 9.5, 11);
        upper(s, 9, () -> {
            torso(s, RAG, true);
            collar(s, ASH);
            sash(s, ASH);
            // 袈裟
            band(s, ASH, 1.5, p(3.6, 8.3, 0.6), p(2.4, 6.2, 2.3), p(-0.4, 3.0, 2.75), p(-3.1, 0.6, 1.5));
            prayer(s, RAG, 4.6);
            beads(s, 0.40, 26, p(-2.0, 8.9, -0.9), p(-1.9, 7.6, 1.9), p(-0.9, 5.2, 2.9), p(0.2, 4.3, 3.1), p(1.2, 5.3, 2.9),
                    p(2.0, 7.6, 1.9), p(2.0, 8.9, -0.9));
            beads(s, 0.26, 14, p(0.5, 6.4, 5.6), p(1.0, 4.6, 5.9), p(0.4, 2.6, 5.7), p(-0.4, 4.4, 5.8), p(-0.4, 6.4, 5.6));
            head(s, 0, 14, 0, 0, 1);
        });
    }

    /** 薄絹を被った女。長い裾を引く。 */
    private static void veiled(Sculpture s) {
        skirt(s, PALL, 0.4, 10, 4.8, 5);
        trail(s, PALL, 4, 12, 23);
        upper(s, 10, () -> {
            torso(s, PALL, false);
            collar(s, ASH);
            sash(s, PALL);
            arms(s, PALL, 5.6, 2, p(-2.2, 1.4, 4.2), p(-0.3, 1.2, 6.0), p(2.6, 2.4, 3.8), p(0.4, 2.8, 6.4));
            head(s, 2, 20, 4, 0, 1);
            tresses(s, 20, 4, 16, 9.5, 20, 0.62, 3);
        });
        veil(s);
    }

    /** 鎧武者。兜の下は干からびた顔。左手を前へ差し出す。 */
    private static void warrior(Sculpture s) {
        skirt(s, RAG, 1.2, 8, 5.0, 7);
        trail(s, RAG, 6, 11, 31);
        upper(s, 5, () -> {
            torso(s, RAG, false);
            // 胴丸。段ごとに重なる小札
            for (int i = 0; i < 5; i++) {
                double y = 0.2 + i * 1.42;
                double wide = 1 + 0.10 * i;
                hoop(s, LAMELLA, 18, y - 0.1, y + 1.62, 3.66 * wide * 1.04, 2.72 + 0.10 * i, 3.52 * wide, 2.56 + 0.10 * i, 0.3, 0, 360);
            }
            hoop(s, BRASS, 18, 7.05, 7.35, 4.95, 3.15, 4.90, 3.10, 0.2, -62, 62);
            // 草摺
            for (int i = 0; i < 6; i++) {
                double a = i * 60 + 30;
                for (int row = 0; row < 3; row++) {
                    int r = row;
                    s.at(0, 0.4, 0, 0, a, 0, () -> s.at(0, -1.7 * r, 3.0 + 0.55 * r, -17, 0, 0, () -> s.hull(LAMELLA,
                            p(-1.75, 0, 0), p(1.75, 0, 0), p(-1.9, -1.95, 0.12), p(1.9, -1.95, 0.12),
                            p(-1.7, 0, 0.32), p(1.7, 0, 0.32), p(-1.85, -1.9, 0.44), p(1.85, -1.9, 0.44))));
                }
            }
            s.both(() -> {
                // 大袖
                for (int row = 0; row < 5; row++) {
                    int r = row;
                    s.at(4.3 + 0.42 * row, 8.0 - 1.28 * row, 0.1, 0, 0, 24 - 3 * row, () -> s.hull(LAMELLA, p(-0.2, 0, -2.0),
                            p(-0.2, 0, 2.0), p(0.45, -1.55, -2.2), p(0.45, -1.55, 2.2), p(0.2, 0.05, -1.9),
                            p(0.2, 0.05, 1.9), p(0.85, -1.5, -2.1), p(0.85, -1.5, 2.1)));
                    if (r == 0) {
                        s.hull(BRASS, p(3.9, 8.1, -1.9), p(3.9, 8.1, 1.9), p(4.7, 8.4, -1.9), p(4.7, 8.4, 1.9), p(4.6, 7.9, 0));
                    }
                }
            });
            arms(s, RAG, 3.2, 1, p(-5.4, 3.6, -0.6), p(-5.6, -0.8, 1.6), p(5.3, 3.4, 0.6), p(5.4, 2.2, 5.2));
            head(s, 1, 6, 0, 0, 1);
            helmet(s);
        });
    }

    /** 髪で顔の隠れた、死に装束の女。両腕を垂らす。 */
    private static void unbound(Sculpture s) {
        skirt(s, ASH, 0.8, 7, 4.3, 9);
        trail(s, ASH, 4, 9, 41);
        upper(s, 4, () -> {
            torso(s, ASH, false);
            collar(s, PALL);
            sash(s, PALL);
            arms(s, ASH, 4.4, 0, p(-4.7, 3.6, 0.2), p(-4.6, -1.2, 1.4), p(4.7, 3.6, 0.2), p(4.5, -1.0, 1.8));
            head(s, 2, 16, -5, 0, 1);
            tresses(s, 16, -5, 26, 13.5, 6, 0.50, 5);
        });
    }

    /** 肋の浮いた禿頭の老人。深く腰を曲げる。 */
    private static void elder(Sculpture s) {
        skirt(s, RAG, 1.4, 6, 4.2, 11);
        trail(s, RAG, 5, 8.5, 51);
        upper(s, 21, () -> {
            torso(s, RAG, true);
            ribs(s);
            band(s, RAG, 1.7, p(3.3, 8.4, 0.2), p(2.9, 6.0, 2.2), p(1.7, 2.6, 2.9), p(0.6, 0.2, 2.7));
            band(s, RAG, 1.7, p(-3.3, 8.4, 0.2), p(-3.0, 6.0, 2.2), p(-2.1, 2.6, 2.8), p(-0.9, 0.2, 2.7));
            sash(s, ASH);
            arms(s, RAG, 3.6, 0, p(-4.8, 3.6, 1.2), p(-4.4, -1.0, 4.0), p(4.8, 3.4, 1.2), p(4.2, -1.4, 4.4));
            head(s, 1, 2, 6, 0, 1);
        });
    }

    /** 立烏帽子の公家。袖の中で手を組む。 */
    private static void noble(Sculpture s) {
        skirt(s, ASH, 0.6, 7, 5.2, 13);
        trail(s, ASH, 4, 9, 61);
        upper(s, 3, () -> {
            torso(s, ASH, false);
            collar(s, PALL);
            hoop(s, PALL, 14, 8.2, 9.3, 2.1, 1.9, 1.8, 1.65, 0.3, 0, 360);
            sash(s, RAG);
            arms(s, ASH, 7.0, -1, p(-5.2, 3.8, 1.4), p(-1.0, 2.7, 4.7), p(5.2, 3.8, 1.4), p(1.0, 2.9, 4.8));
            head(s, 1, 7, 3, 0, 1);
            cap(s, 1, 7, 3);
            s.at(0, 12.1, 0.6, 7, 0, 0, () -> {
                hoop(s, TRESS, 14, 0.9, 2.1, 1.95, 2.35, 1.90, 2.25, 0.25, 0, 360);
                s.scaled(0.72, 1, 1, () -> s.tube(TRESS, 12, new double[] {2.5, 2.35, 2.05, 1.85, 1.75, 1.2, 0.2},
                        p(0, 1.6, 0), p(0, 2.6, -0.1), p(0, 3.7, -0.22), p(0, 4.8, -0.40), p(0, 5.7, -0.62), p(0, 6.3, -0.85),
                        p(0, 6.5, -1.0)));
                s.both(() -> s.tube(PALL, 4, new double[] {0.12, 0.12, 0.12}, p(1.9, 1.4, 0.4), p(1.5, -1.0, 1.5), p(0.3, -3.0, 2.0)));
            });
        });
    }

    /** 編笠の旅人。同じ道で倒れた巡礼。 */
    private static void traveller(Sculpture s) {
        skirt(s, ASH, 1.2, 6, 4.4, 15);
        trail(s, RAG, 5, 8.5, 71);
        upper(s, 7, () -> {
            torso(s, ASH, true);
            collar(s, RAG);
            sash(s, RAG);
            beads(s, 0.30, 22, p(-1.9, 8.8, -0.8), p(-1.7, 7.2, 1.9), p(-0.5, 4.8, 2.8), p(0.5, 4.8, 2.8), p(1.7, 7.2, 1.9),
                    p(1.9, 8.8, -0.8));
            arms(s, ASH, 4.4, 0, p(-4.9, 3.6, 0.6), p(-4.4, -0.8, 3.0), p(4.9, 3.6, 0.6), p(4.4, -0.8, 3.0));
            head(s, 1, 10, 0, 0, 1);
            cap(s, 1, 10, 0);
            s.at(0, 12.6, 0.7, 11, 0, 4, () -> straw(s, 6.3, 3.4));
        });
    }

    /** 子ども。胸の前で手を握る。裾は短く、裸足が見える。 */
    private static void child(Sculpture s) {
        s.both(() -> {
            s.tube(GHOUL, 7, new double[] {0.95, 0.80, 0.95, 0.68, 0.55}, p(1.5, 12, 0), p(1.5, 9.6, 0.2), p(1.5, 8.4, 0.3),
                    p(1.5, 5.2, -0.1), p(1.5, 3.0, -0.2));
            s.hull(GHOUL, p(0.9, 2.2, -1.0), p(2.1, 2.2, -1.0), p(0.8, 2.2, 2.0), p(2.3, 2.2, 1.8), p(1.0, 3.4, -0.7),
                    p(2.0, 3.4, -0.7), p(1.1, 3.0, 0.8), p(2.0, 3.0, 0.8));
        });
        skirt(s, RAG, 8.0, 2.5, 4.1, 17);
        trail(s, RAG, 3, 5, 81);
        upper(s, 6, () -> {
            torso(s, RAG, false);
            collar(s, ASH);
            sash(s, ASH);
            arms(s, RAG, 3.6, 2, p(-4.6, 3.4, 1.2), p(-0.7, 4.2, 4.4), p(4.6, 3.4, 1.2), p(0.6, 4.6, 4.6));
            head(s, 2, 13, 8, 0, 1.28);
            bob(s, 1.28);
        });
    }

    /** 花柄の着物の女。結い髪がほつれ、深く俯く。 */
    private static void maiden(Sculpture s) {
        skirt(s, BLOOM, 0.4, 7.5, 4.6, 19);
        trail(s, BLOOM, 3, 9, 91);
        upper(s, 11, () -> {
            torso(s, BLOOM, false);
            collar(s, PALL);
            // 帯
            hoop(s, ASH, 18, -0.6, 3.4, 3.62, 2.72, 3.72, 2.74, 0.35, 0, 360);
            hoop(s, RAG, 18, 1.0, 1.7, 3.80, 2.88, 3.80, 2.88, 0.2, 0, 360);
            s.hull(ASH, p(-2.3, -0.6, -3.0), p(2.3, -0.6, -3.0), p(-2.5, 4.4, -3.0), p(2.5, 4.4, -3.0), p(-2.2, 0, -4.4),
                    p(2.2, 0, -4.4), p(-2.3, 3.9, -4.4), p(2.3, 3.9, -4.4));
            arms(s, BLOOM, 8.2, 0, p(-4.9, 3.6, 0.8), p(-3.4, -0.6, 3.4), p(4.9, 3.6, 0.8), p(3.6, -0.4, 3.6));
            head(s, 2, 24, -6, 0, 1);
            bun(s);
        });
    }

    /** 全身に布を巻かれた男。上半身ははだけている。 */
    private static void bandaged(Sculpture s) {
        skirt(s, RAG, 1.6, 5.5, 4.0, 21);
        trail(s, GAUZE, 5, 9, 101);
        upper(s, 12, () -> {
            torso(s, GAUZE, false);
            sash(s, RAG);
            band(s, RAG, 1.6, p(3.4, 8.4, -0.2), p(3.2, 6.0, 2.0), p(2.4, 2.6, 2.7), p(1.4, 0.2, 2.6));
            s.tube(GAUZE, 9, new double[] {1.55, 1.35, 1.05}, p(-3.6, 7.6, 0), p(-4.6, 4.6, 0.6), p(-5.0, 2.8, 0.8));
            s.tube(GAUZE, 9, new double[] {1.05, 0.95, 0.62}, p(-5.0, 2.8, 0.8), p(-4.7, 0.6, 2.4), p(-4.2, -1.2, 4.2));
            hand(s, p(-4.2, -1.2, 4.2), p(0.2, -0.72, 0.66), p(0.9, 0.1, 0), 0.6);
            arm(s, RAG, 3.8, 1, p(2.7, 7.35, 0), p(4.9, 3.6, 0.8), p(4.4, -0.8, 3.4), 0.5);
            head(s, 1, 8, -6, 0, 1);
            // 目の上まで巻いた布と、垂れた端
            s.at(0, 11.4, 0.7, 8, 0, -6, () -> {
                hoop(s, GAUZE, 16, 0.75, 1.7, 1.98, 2.32, 1.88, 2.22, 0.2, 0, 360);
                hoop(s, GAUZE, 16, 1.6, 2.4, 1.90, 2.24, 1.45, 1.75, 0.2, 0, 360);
                s.at(0, 0, 0, 0, 0, 24, () -> hoop(s, GAUZE, 16, 0.4, 1.2, 1.98, 2.36, 1.98, 2.36, 0.2, 0, 360));
                s.scaled(1, 0.55, 1, () -> s.cone(GAUZE, 12, p(0, 4.0, -0.1), 1.62, p(0, 5.4, -0.2), 0.7));
                band(s, GAUZE, 0.6, p(1.7, 1.0, -1.4), p(2.3, -0.8, -2.2), p(2.2, -2.8, -2.6), p(2.8, -5.0, -3.8));
            });
        });
    }

    // ------------------------------------------------------------------ 体

    /** 腰の高さ。上半身はここを支点に前へ傾く。中では腰が 0、肩が 7.8、頭の中心が 11.4。 */
    private static final double WAIST = 17.4;

    private static void upper(Sculpture s, double lean, Runnable body) {
        s.at(0, WAIST, 0, lean, 0, 0, body);
    }

    /** 裾の長い衣の下半分。裾は後ろへ流れ、ぎざぎざに裂ける。 */
    private static void skirt(Sculpture s, Finish finish, double hem, double trail, double wide, int seed) {
        int up = 7;
        int around = 26;
        Random random = new Random(seed);
        double[] ragged = new double[around];
        for (int u = 0; u < around; u++) {
            ragged[u] = (u % 2 == 0 ? 0 : 1.5) + 1.7 * random.nextDouble();
        }
        double phase = random.nextDouble() * 6;
        double[][][] grid = new double[up + 1][around][];
        for (int v = 0; v <= up; v++) {
            double t = (double) v / up;
            for (int u = 0; u < around; u++) {
                double a = 2 * Math.PI * u / around;
                double back = 0.5 - 0.5 * Math.cos(a);
                double open = 1 - t;
                double fold = 1 + open * (0.13 * Math.sin(a * 6.5 + phase) + 0.08 * Math.sin(a * 11 + phase * 2));
                double rx = (3.2 + (wide - 3.2) * Math.pow(open, 0.8)) * fold;
                double rz = (2.4 + (wide * 0.86 - 2.4) * Math.pow(open, 0.8)) * fold;
                double y = hem + (WAIST + 0.4 - hem) * t + ragged[u] * Math.pow(open, 3);
                grid[v][u] = p(Math.sin(a) * rx + 0.5 * open * Math.sin(phase + t * 3), y,
                        Math.cos(a) * rz - trail * Math.pow(open, 1.6) * (0.55 + 0.80 * back));
            }
        }
        s.shell(finish, grid, 0.24, true, false);
    }

    /** 後ろへたなびく、裂けた布の帯。 */
    private static void trail(Sculpture s, Finish finish, int count, double reach, int seed) {
        Random random = new Random(seed);
        for (int i = 0; i < count; i++) {
            double side = count == 1 ? 0 : (double) i / (count - 1) * 2 - 1;
            double x = side * 3.4 + random.nextDouble() - 0.5;
            double top = WAIST + 0.6 * random.nextDouble();
            double far = reach * (0.75 + 0.5 * random.nextDouble());
            double end = 2.0 + 5.0 * random.nextDouble();
            double wide = 1.5 + 0.9 * random.nextDouble();
            double wave = random.nextDouble() * 6;
            int up = 7;
            double[][][] grid = new double[up + 1][3][];
            for (int v = 0; v <= up; v++) {
                double t = 1 - (double) v / up;
                double z = -1.5 - (1 - Math.abs(side) * 0.45) * 0.6 - far * Math.pow(t, 1.35);
                double y = top + (end - top) * Math.pow(t, 0.80) + 0.7 * Math.sin(wave + t * 5) * t;
                double half = wide * (0.42 + 0.75 * Math.sin(Math.PI * Math.min(1, t * 0.95 + 0.05))) * (1 - 0.86 * Math.pow(t, 4));
                double cx = x + side * 2.4 * t + 0.8 * Math.sin(wave + t * 4) * t;
                for (int u = 0; u < 3; u++) {
                    double w = 1 - u;
                    grid[v][u] = p(cx + w * half, y + 0.45 * Math.abs(w) * t, z + 0.5 * (1 - Math.abs(w)) * Math.sin(wave + t * 6));
                }
            }
            s.shell(finish, grid, 0.18, false, true);
        }
    }

    /** 胴。{@code bare} なら胸元が開き、干からびた胸が覗く。 */
    private static void torso(Sculpture s, Finish finish, boolean bare) {
        double[][] rows = {{-0.8, 3.15, 2.35}, {1.4, 3.10, 2.30}, {3.6, 3.45, 2.45}, {5.6, 3.95, 2.55}, {7.0, 4.10, 2.35},
                {8.0, 3.45, 2.05}, {8.7, 2.40, 1.70}, {9.2, 1.60, 1.40}};
        int around = 22;
        double[][][] grid = new double[rows.length][around][];
        for (int v = 0; v < rows.length; v++) {
            for (int u = 0; u < around; u++) {
                double a = 2 * Math.PI * u / around;
                double crease = 1 + 0.03 * Math.sin(a * 5 + v * 1.7);
                double sin = Math.sin(a);
                double cos = Math.cos(a);
                grid[v][u] = p(Math.signum(sin) * Math.pow(Math.abs(sin), 0.86) * rows[v][1] * crease, rows[v][0],
                        Math.signum(cos) * Math.pow(Math.abs(cos), 0.86) * rows[v][2] * crease);
            }
        }
        s.shell(finish, grid, 0.3, true, false);
        // 首と、鎖骨の見える胸元
        s.tube(finish == GAUZE ? GAUZE : GHOUL, 9, new double[] {1.25, 0.98, 1.0}, p(0, 8.0, -0.2), p(0, 9.6, 0.1), p(0, 10.9, 0.3));
        if (finish != GAUZE) {
            double low = bare ? 2.2 : 5.4;
            s.hull(GHOUL, p(-1.7, 8.8, 1.1), p(1.7, 8.8, 1.1), p(-1.5, 7.2, 2.35), p(1.5, 7.2, 2.35), p(0, low, 2.72),
                    p(0, 6.4, 2.76), p(-1.5, 8.6, 0.4), p(1.5, 8.6, 0.4), p(0, low, 1.8));
            s.both(() -> s.tube(GHOUL, 5, new double[] {0.16, 0.24, 0.20}, p(0.25, 8.15, 1.75), p(1.2, 8.45, 1.75), p(2.3, 8.75, 1.1)));
        }
    }

    private static void ribs(Sculpture s) {
        s.hull(GHOUL, p(-2.5, 7.6, 1.9), p(2.5, 7.6, 1.9), p(-2.2, 2.6, 2.0), p(2.2, 2.6, 2.0), p(0, 7.4, 2.7), p(0, 2.4, 2.6),
                p(-1.3, 5.4, 2.7), p(1.3, 5.4, 2.7));
        s.both(() -> {
            for (int i = 0; i < 5; i++) {
                double y = 6.9 - i * 0.92;
                s.tube(GHOUL, 5, new double[] {0.16, 0.21, 0.17}, p(0.28, y, 2.86), p(1.35, y - 0.16, 2.82), p(2.45, y + 0.36, 2.2));
            }
        });
        s.tube(GHOUL, 5, new double[] {0.2, 0.26, 0.18}, p(0, 7.4, 2.72), p(0, 5.6, 2.95), p(0, 3.4, 2.82));
    }

    /** 合わせの襟。 */
    private static void collar(Sculpture s, Finish finish) {
        band(s, finish, 0.85, p(1.7, 9.5, -0.8), p(1.9, 8.8, 0.9), p(1.45, 7.2, 2.40), p(0.3, 4.6, 2.72), p(-1.4, 1.0, 2.42));
        band(s, finish, 0.85, p(-1.7, 9.5, -0.8), p(-1.9, 8.8, 0.9), p(-1.45, 7.2, 2.50), p(-0.3, 4.6, 2.84), p(1.4, 1.0, 2.50));
    }

    private static void sash(Sculpture s, Finish finish) {
        hoop(s, finish, 18, -0.9, 0.3, 3.45, 2.62, 3.40, 2.58, 0.3, 0, 360);
        hoop(s, finish, 18, 0.1, 1.3, 3.48, 2.66, 3.36, 2.54, 0.3, 0, 360);
        band(s, finish, 0.9, p(1.0, 0.6, 2.9), p(1.5, -1.6, 3.3), p(1.2, -4.0, 3.5), p(1.7, -6.8, 3.3));
        band(s, finish, 0.8, p(0.7, 0.6, 2.9), p(0.2, -1.4, 3.4), p(0.4, -3.4, 3.6), p(-0.1, -5.4, 3.4));
    }

    /** 体の丸みに沿う、幅のある帯。胴の中心から外を向く。 */
    private static void band(Sculpture s, Finish finish, double width, double[]... path) {
        double[][][] sections = new double[path.length][4][];
        for (int i = 0; i < path.length; i++) {
            double[] ahead = path[Math.min(path.length - 1, i + 1)];
            double[] behind = path[Math.max(0, i - 1)];
            double[] along = Sculpture.normalize(Sculpture.subtract(ahead, behind));
            double[] out = Sculpture.normalize(p(path[i][0] * 0.8, 0.15, path[i][2]));
            double[] side = Sculpture.normalize(Sculpture.cross(along, out));
            out = Sculpture.cross(side, along);
            for (int k = 0; k < 4; k++) {
                double w = (k == 0 || k == 3 ? -0.5 : 0.5) * width;
                double h = k < 2 ? 0.16 : -0.16;
                sections[i][k] = p(path[i][0] + side[0] * w + out[0] * h, path[i][1] + side[1] * w + out[1] * h,
                        path[i][2] + side[2] * w + out[2] * h);
            }
        }
        s.ribbon(finish, sections, false, false);
    }

    /** 体を巻く輪。{@code from}〜{@code to} は正面を 0 とした角度（度）。 */
    private static void hoop(Sculpture s, Finish finish, int around, double y0, double y1, double x0, double z0,
                             double x1, double z1, double thick, double from, double to) {
        boolean closed = to - from >= 360;
        double[][][] grid = new double[2][closed ? around : around + 1][];
        for (int u = 0; u < grid[0].length; u++) {
            double a = Math.toRadians(from + (to - from) * u / around);
            grid[0][u] = p(Math.sin(a) * x0, y0, Math.cos(a) * z0);
            grid[1][u] = p(Math.sin(a) * x1, y1, Math.cos(a) * z1);
        }
        s.shell(finish, grid, thick, closed, true);
    }

    // ------------------------------------------------------------------ 腕

    /** 両腕。{@code grip} は指の曲がり（0 で開き、2 で握る。負なら手を袖に隠す）。 */
    private static void arms(Sculpture s, Finish finish, double drop, int grip, double[] rightElbow, double[] rightWrist,
                             double[] leftElbow, double[] leftWrist) {
        arm(s, finish, drop, -1, p(-2.7, 7.35, 0), rightElbow, rightWrist, grip);
        arm(s, finish, drop, 1, p(2.7, 7.35, 0), leftElbow, leftWrist, grip);
    }

    /** 広い袖の腕1本。袖口は下へ長く垂れ、縁が裂ける。 */
    private static void arm(Sculpture s, Finish finish, double drop, int side, double[] shoulder, double[] elbow,
                            double[] wrist, double grip) {
        int up = 5;
        int around = 14;
        double[] tip = lerp(elbow, wrist, 0.86);
        Random random = new Random((long) (drop * 100) + side);
        double[][][] grid = new double[up + 1][around][];
        for (int v = 0; v <= up; v++) {
            double t = (double) v / up;
            double[] c = curve(tip, elbow, shoulder, t);
            double[] near = curve(tip, elbow, shoulder, Math.min(1, t + 0.05));
            double[] far = curve(tip, elbow, shoulder, Math.max(0, t - 0.05));
            double[] along = Sculpture.normalize(Sculpture.subtract(near, far));
            double[] across = Sculpture.normalize(Sculpture.cross(along, p(0, Math.abs(along[1]) > 0.93 ? 0.3 : 1, -1)));
            for (int u = 0; u < around; u++) {
                double a = 2 * Math.PI * u / around;
                double low = 0.5 - 0.5 * Math.cos(a);
                double hang = drop * Math.pow(low, 1.5) * Math.pow(1 - t, 1.25);
                double r = (1.10 + 0.62 * Math.sin(Math.PI * Math.min(1, t * 1.02)) - 0.10 * t) * (1 + (1 - t) * 0.10 * Math.sin(a * 4 + 1));
                double rag = v == 0 ? low * 1.3 * random.nextDouble() : 0;
                // 断面は腕に垂直な輪。下の側だけを真下へ引き伸ばす
                double[] over = Sculpture.cross(across, along);
                double x = Math.sin(a) * r;
                double y = Math.cos(a) * r;
                grid[v][u] = p(c[0] + across[0] * x + over[0] * y, c[1] + across[1] * x + over[1] * y - hang + rag,
                        c[2] + across[2] * x + over[2] * y - hang * 0.22);
            }
        }
        if (!outward(grid)) {
            for (double[][] row : grid) {
                java.util.Collections.reverse(java.util.Arrays.asList(row));
            }
        }
        s.shell(finish, grid, 0.2, true, true);
        if (grip < 0) {
            return;
        }
        s.tube(GHOUL, 7, new double[] {0.60, 0.54, 0.42, 0.46}, lerp(elbow, wrist, 0.42), lerp(elbow, wrist, 0.60), lerp(elbow, wrist, 0.87), wrist);
        double[] reach = Sculpture.normalize(Sculpture.subtract(wrist, elbow));
        double[] down = p(-side * 0.55, -0.75, 0);
        hand(s, wrist, reach, down, grip * 0.5);
    }

    /** 骨ばった手。{@code reach} が指の向き、{@code palm} が手のひらの向き。{@code curl} は 0 で伸び、1 で握る。 */
    private static void hand(Sculpture s, double[] wrist, double[] reach, double[] palm, double curl) {
        double[] f = Sculpture.normalize(reach);
        double[] n = Sculpture.normalize(Sculpture.subtract(palm, Sculpture.scale(f, Sculpture.dot(palm, f))));
        double[] t = Sculpture.cross(n, f);
        s.hull(GHOUL, on(wrist, f, t, n, -0.1, 0.36, 0.14), on(wrist, f, t, n, -0.1, -0.36, 0.14),
                on(wrist, f, t, n, -0.1, 0.36, -0.20), on(wrist, f, t, n, -0.1, -0.36, -0.20),
                on(wrist, f, t, n, 1.35, 0.66, 0.16), on(wrist, f, t, n, 1.35, -0.62, 0.16),
                on(wrist, f, t, n, 1.35, 0.62, -0.18), on(wrist, f, t, n, 1.35, -0.58, -0.18));
        for (int i = 0; i < 4; i++) {
            double z = 0.54 - i * 0.36;
            double k = i == 1 ? 1.08 : i == 3 ? 0.80 : 1;
            double[][] path = new double[4][];
            double fx = 1.25;
            double nx = 0;
            path[0] = on(wrist, f, t, n, fx, z, nx);
            double[] bones = {0.70 * k, 0.52 * k, 0.46 * k};
            for (int j = 0; j < 3; j++) {
                double a = Math.toRadians((14 + 18 * j) + curl * (46 + 34 * j) - i * 3);
                fx += Math.cos(a) * bones[j];
                nx += Math.sin(a) * bones[j];
                path[j + 1] = on(wrist, f, t, n, fx, z * (1 + 0.10 * (j + 1) * (1 - curl)), nx);
            }
            s.tube(GHOUL, 5, new double[] {0.17, 0.16, 0.145, 0.07}, path);
        }
        s.tube(GHOUL, 5, new double[] {0.20, 0.18, 0.15, 0.07}, on(wrist, f, t, n, 0.15, 0.42, 0.05),
                on(wrist, f, t, n, 0.75, 0.86, 0.16), on(wrist, f, t, n, 1.25, 0.98, 0.34 + 0.3 * curl),
                on(wrist, f, t, n, 1.70 - 0.3 * curl, 0.92 - 0.3 * curl, 0.52 + 0.5 * curl));
    }

    /** 胸の前で合わせた両手と、肘から下がる袖。 */
    private static void prayer(Sculpture s, Finish finish, double drop) {
        for (int side = -1; side <= 1; side += 2) {
            double[] elbow = p(side * 4.6, 2.9, 2.2);
            double[] wrist = p(side * 0.42, 5.0, 5.2);
            arm(s, finish, drop, side, p(side * 2.7, 7.35, 0), elbow, wrist, -1);
            s.tube(GHOUL, 7, new double[] {0.56, 0.52, 0.40, 0.44}, lerp(elbow, wrist, 0.45), lerp(elbow, wrist, 0.62), lerp(elbow, wrist, 0.88), wrist);
            hand(s, wrist, p(-side * 0.04, 0.94, 0.30), p(-side, 0, 0), 0);
        }
    }

    private static double[] on(double[] o, double[] f, double[] t, double[] n, double a, double b, double c) {
        return p(o[0] + f[0] * a + t[0] * b + n[0] * c, o[1] + f[1] * a + t[1] * b + n[1] * c,
                o[2] + f[2] * a + t[2] * b + n[2] * c);
    }

    private static double[] lerp(double[] a, double[] b, double t) {
        return p(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t);
    }

    private static double[] curve(double[] a, double[] b, double[] c, double t) {
        return lerp(lerp(a, b, t), lerp(b, c, t), t);
    }

    private static boolean outward(double[][][] grid) {
        double sum = 0;
        for (int v = 0; v + 1 < grid.length; v++) {
            int n = grid[v].length;
            double[] c = p(0, 0, 0);
            for (double[] q : grid[v]) {
                for (int i = 0; i < 3; i++) {
                    c[i] += q[i] / n;
                }
            }
            for (int u = 0; u < n; u++) {
                sum += Sculpture.dot(Sculpture.cross(Sculpture.subtract(grid[v][(u + 1) % n], grid[v][u]),
                        Sculpture.subtract(grid[v + 1][u], grid[v][u])), Sculpture.subtract(grid[v][u], c));
            }
        }
        return sum > 0;
    }

    // ------------------------------------------------------------------ 頭

    /**
     * 頭。
     *
     * @param kind 0 が髑髏、1 が干からびた顔、2 が女と子どもの顔
     * @param nod  うつむき（度）
     */
    private static void head(Sculpture s, int kind, double nod, double roll, double turn, double size) {
        s.at(0, 11.4 + (size - 1) * 1.6, 0.7, nod, turn, roll, () -> s.scaled(size, size, size, () -> {
            double[] heights = {-2.55, -2.35, -2.0, -1.72, -1.52, -1.32, -1.12, -0.80, -0.48, -0.18, 0.05, 0.28, 0.52, 0.80,
                    1.2, 1.75, 2.25, 2.55};
            int around = 32;
            double[][][] grid = new double[heights.length][around][];
            double[][][] cloth = new double[heights.length][around + 1][];
            for (int v = 0; v < heights.length; v++) {
                for (int u = 0; u <= around; u++) {
                    // 正面ほど細かく刻む
                    double t = (double) u / around * 2 - 1;
                    double a = Math.PI * Math.signum(t) * Math.pow(Math.abs(t), 1.45);
                    double[] q = visage(a, heights[v], kind);
                    if (u < around) {
                        grid[v][u] = p(q[0], q[1], q[2]);
                    }
                    cloth[v][u] = new double[] {kind, q[0], q[1], q[3]};
                }
            }
            s.shell(GHOUL, grid, new Weave(GHOUL, cloth), 0.3, true, false);
            if (kind != 2) {
                s.both(() -> s.tube(GHOUL, 5, new double[] {0.10, 0.22, 0.12}, p(1.62, 0.55, -0.1), p(1.86, 0.05, -0.25),
                        p(1.60, -0.55, -0.05)));
            }
        }));
    }

    /** 頭の表面の点（x, y, z, 窪みの深さ）。{@code a} は正面を 0 とした角（ラジアン）。 */
    private static double[] visage(double a, double y, int kind) {
        double level = y / (y > 0 ? 2.60 : 2.75);
        double round = Math.sqrt(Math.max(0.02, 1 - level * level * (y > 0 ? 1 : 0.82)));
        double wide = 1.80 * round;
        double front = 1.86 * Math.pow(round, 0.7);
        double back = 2.35 * round * (y < -0.6 ? Math.max(0.55, 1 + (y + 0.6) * 0.30) : 1);
        if (y < -0.7) {
            wide *= Math.max(0.60, 1 + (y + 0.7) * (kind == 2 ? 0.20 : 0.17));   // 顎へ絞る
        }
        double x = Math.sin(a) * wide;
        double cos = Math.cos(a);
        double z = cos > 0 ? Math.pow(cos, 0.80) * front : cos * back;
        double face = Math.max(0, Math.min(1, cos * 1.8));
        double side = Math.abs(x);
        double eye = bump(side - 0.70, kind == 0 ? 0.40 : 0.34, y - 0.16, kind == 0 ? 0.36 : 0.24);
        double hollow = 0;
        if (kind == 2) {
            z -= 0.30 * eye * face;
            z += 0.34 * bump(side, 0.20, y + 0.55, 0.42) * face;           // 鼻
            z += 0.10 * bump(side, 0.42, y + 1.36, 0.16) * face;           // 唇
            hollow = 0.62 * bump(side - 0.70, 0.30, y - 0.10, 0.13) + 0.30 * eye + 0.30 * bump(side - 0.18, 0.12, y + 0.80, 0.08);
        } else {
            boolean skull = kind == 0;
            z -= (skull ? 0.95 : 0.62) * eye * face;
            z += 0.24 * bump(side - 0.75, 0.62, y - 0.66, 0.18) * face;     // 眉の骨
            z += 0.20 * bump(side - 1.20, 0.36, y + 0.50, 0.24) * face;     // 頬骨
            x *= 1 - (skull ? 0.20 : 0.14) * bump(side - 1.45, 0.60, y + 1.20, 0.42);
            z -= 0.34 * bump(side - 1.15, 0.34, y + 1.20, 0.36) * face;     // こけた頬
            if (skull) {
                z -= 0.55 * bump(side, 0.20, y + 0.48, 0.26) * face;
                z += 0.22 * bump(side, 0.75, y + 1.42, 0.40) * face;
            } else {
                z += 0.30 * bump(side, 0.18, y + 0.40, 0.42) * face;
                z += 0.12 * bump(side, 0.70, y + 1.42, 0.36) * face;
            }
            hollow = (skull ? 1.25 : 1.05) * eye * face + (skull ? 1.1 : 0.25) * bump(side, 0.17, y + 0.52, 0.22) * face
                    + 0.55 * bump(side - 1.15, 0.30, y + 1.15, 0.32) * face
                    + 0.35 * bump(side - 1.6, 0.4, y - 0.4, 0.5);
        }
        return new double[] {x, y, z, Math.min(1, hollow)};
    }

    private static double bump(double x, double wide, double y, double tall) {
        return Math.exp(-(x * x) / (wide * wide) - (y * y) / (tall * tall));
    }

    /** 顔に掛かり、背へ流れる長い髪。{@code face} は正面から何度まで空けるか。 */
    private static void tresses(Sculpture s, double nod, double roll, int count, double length, double face, double wide, int seed) {
        Random random = new Random(seed);
        cap(s, 1, nod, roll);
        double fore = 2.0 * Math.sin(Math.toRadians(nod));
        for (int i = 0; i < count; i++) {
            double t = (i + 0.5) / count;
            double a = Math.toRadians(face + (360 - 2 * face) * t);
            double r = 1.0 + 0.08 * random.nextDouble();
            double x = Math.sin(a) * 2.02 * r;
            double z = 0.55 + fore * 0.35 + Math.cos(a) * (Math.cos(a) > 0 ? 2.10 : 2.40) * r;
            double down = length * (0.72 + 0.34 * random.nextDouble());
            double w = wide * (0.7 + 0.5 * random.nextDouble());
            double bend = (random.nextDouble() - 0.5) * 1.5;
            double out = Math.cos(a) > 0.2 ? 0.7 : -0.9;
            s.tube(TRESS, 5, new double[] {w * 0.6, w, w, w * 0.85, w * 0.5, 0.04}, p(x * 0.45, 13.75, 0.7 + fore + (z - 0.7) * 0.45),
                    p(x * 0.98, 12.4, z), p(x * 1.06, 10.4, z), p(x * 1.12 + bend * 0.3, 11.5 - down * 0.45, z + out * 0.5),
                    p(x * 1.20 + bend * 0.7, 11.5 - down * 0.75, z + out), p(x * 1.25 + bend * 1.3, 11.5 - down, z + out * 1.1));
        }
    }

    /** 髪の地。頭の上半分と後ろを覆う。 */
    private static void cap(Sculpture s, double size, double nod, double roll) {
        s.at(0, 11.4 + (size - 1) * 1.6, 0.7, nod, 0, roll, () -> s.scaled(size, size, size, () -> {
            double[][][] grid = new double[7][20][];
            for (int u = 0; u < 20; u++) {
                double a = 2 * Math.PI * u / 20;
                double back = 0.5 - 0.5 * Math.cos(a);
                double line = 1.35 - 3.3 * Math.pow(back, 1.2);          // 生え際
                for (int v = 0; v < 7; v++) {
                    double y = line + (2.58 - line) * Math.sin(Math.PI / 2 * v / 6);
                    double[] q = visage(a, y, 2);
                    double[] out = Sculpture.normalize(p(q[0], 0.5 + y * 0.8, q[2]));
                    grid[v][u] = p(q[0] + out[0] * 0.24, q[1] + out[1] * 0.24, q[2] + out[2] * 0.24);
                }
            }
            s.shell(TRESS, grid, 0.3, true, true);
        }));
    }

    /** 子どもの切り下げ髪。 */
    private static void bob(Sculpture s, double size) {
        cap(s, size, 13, 8);
        Random random = new Random(8);
        for (int i = 0; i < 22; i++) {
            double a = Math.toRadians(4 + 352.0 * i / 21);
            boolean fringe = Math.cos(a) > 0.72;
            double x = Math.sin(a) * 2.62;
            double z = 0.6 + Math.cos(a) * 2.80;
            double end = fringe ? 12.1 - 0.7 * random.nextDouble() : 8.2 - 1.4 * random.nextDouble();
            double w = 0.42 + 0.18 * random.nextDouble();
            s.tube(TRESS, 5, new double[] {w * 0.7, w, w * 0.9, 0.05}, p(x * 0.5, 14.8, 0.6 + (z - 0.6) * 0.5), p(x, 13.2, z),
                    p(x * 1.03, (13.2 + end) / 2, z + 0.1), p(x * 0.98 + random.nextDouble() * 0.5 - 0.25, end, z + 0.15));
        }
    }

    /** ほつれた結い髪。 */
    private static void bun(Sculpture s) {
        cap(s, 1, 24, -6);
        s.at(0, 11.4, 0.7, 24, 0, -6, () -> s.at(0, 2.3, -1.3, -34, 0, 0, () -> {
            s.scaled(1, 0.85, 1, () -> s.tube(TRESS, 9, new double[] {0.7, 1.35, 1.5, 1.05, 0.2}, p(0, -0.6, 0), p(0, 0.2, 0),
                    p(0, 1.2, 0), p(0, 2.1, 0), p(0, 2.5, 0)));
            s.tube(BRASS, 5, new double[] {0.10, 0.10, 0.22}, p(-2.6, 0.2, 0.4), p(1.6, 1.4, 0.2), p(2.5, 1.65, 0.1));
        }));
        Random random = new Random(6);
        for (int i = 0; i < 12; i++) {
            double side = i % 2 == 0 ? 1 : -1;
            double a = Math.toRadians(28 + 9.0 * i);
            double x = Math.sin(a) * 2.02 * side;
            double z = 0.7 + Math.cos(a) * 2.2;
            double down = 3.2 + 3.4 * random.nextDouble();
            double bend = random.nextDouble() - 0.5;
            s.tube(TRESS, 4, new double[] {0.22, 0.26, 0.17, 0.03}, p(x * 0.8, 12.9, 1.3 + (z - 0.7) * 0.8), p(x * 1.02, 11.4, z + 0.6),
                    p(x * 1.08 + bend, 11.6 - down * 0.55, z + 1.0), p(x * 1.1 + bend * 1.8, 11.6 - down, z + 1.2));
        }
    }

    // ------------------------------------------------------------------ 被り物

    /** 頭から背へ垂れ、裾を引く薄絹。 */
    private static void veil(Sculpture s) {
        int up = 11;
        int across = 20;
        double[][][] grid = new double[up + 1][across + 1][];
        double lean = Math.toRadians(10);
        for (int v = 0; v <= up; v++) {
            double t = 1 - (double) v / up;          // 0 が頭の頂、1 が裾
            for (int u = 0; u <= across; u++) {
                double b = (double) u / across * 2 - 1;
                // 正面を空けて頭を包み、下では背だけを覆う
                double a = Math.PI + b * Math.toRadians(150 - 62 * Math.min(1, t * 1.7));
                double r = 2.35 * Math.sin(Math.PI / 2 * Math.min(1, t / 0.16)) + 7.2 * Math.pow(Math.max(0, t - 0.16) / 0.84, 1.15);
                double y = 14.25 - 1.9 * Math.pow(Math.min(1, t / 0.16), 2) - 29.0 * Math.pow(Math.max(0, t - 0.12) / 0.88, 1.05);
                double fold = 1 + Math.max(0, t - 0.15) * 0.17 * Math.sin(b * 15 + t * 3);
                double x = Math.sin(a) * r * fold * 0.94;
                double z = 0.7 + Math.cos(a) * r * fold * (0.75 + 0.25 * t) - 9.5 * Math.pow(Math.max(0, t - 0.2) / 0.8, 1.6);
                double ragged = v == 0 ? 2.2 * Math.abs(Math.sin(u * 2.7)) : 0;
                double wy = y * Math.cos(lean) - z * Math.sin(lean) * Math.max(0, 1 - t * 1.4);
                double wz = z + Math.max(0, y) * Math.sin(lean);
                grid[v][across - u] = p(-x, WAIST + wy + ragged, wz);
            }
        }
        if (!facing(grid)) {
            for (double[][] row : grid) {
                java.util.Collections.reverse(java.util.Arrays.asList(row));
            }
        }
        s.shell(VEIL, grid, 0.12, false, true);
    }

    /** 背を向く布か（中ほどの面の法線が後ろを向くか）。 */
    private static boolean facing(double[][][] grid) {
        int v = grid.length / 2;
        int u = grid[v].length / 2;
        return Sculpture.cross(Sculpture.subtract(grid[v][u + 1], grid[v][u]), Sculpture.subtract(grid[v + 1][u], grid[v][u]))[2] < 0;
    }

    /** 編笠。 */
    private static void straw(Sculpture s, double wide, double tall) {
        int around = 26;
        double[] radii = {1, 0.80, 0.56, 0.30, 0.05};
        double[][][] grid = new double[radii.length][around][];
        double[][][] cloth = new double[radii.length][around + 1][];
        for (int v = 0; v < radii.length; v++) {
            double r = radii[v] * wide;
            for (int u = 0; u <= around; u++) {
                double a = 2 * Math.PI * u / around;
                double warp = 0.16 * Math.sin(a * 3 + 0.4) * radii[v];
                if (u < around) {
                    grid[v][u] = p(Math.sin(a) * r, tall * (1 - Math.pow(radii[v], 1.15)) + warp, Math.cos(a) * r);
                }
                cloth[v][u] = new double[] {0, a * wide * 0.7, r, 0};
            }
        }
        s.shell(STRAW, grid, new Weave(STRAW, cloth), 0.2, true, true);
    }

    /** 兜。鉢・錣・鍬形。 */
    private static void helmet(Sculpture s) {
        s.at(0, 11.7, 0.6, 6, 0, 0, () -> {
            double[][][] bowl = new double[6][20][];
            for (int v = 0; v < 6; v++) {
                double polar = Math.toRadians(86.0 * v / 5);
                for (int u = 0; u < 20; u++) {
                    double a = 2 * Math.PI * u / 20;
                    double rib = 1 + 0.035 * (u % 2);
                    bowl[v][u] = p(Math.sin(a) * Math.cos(polar) * 2.45 * rib, 0.85 + Math.sin(polar) * 2.55,
                            Math.cos(a) * Math.cos(polar) * 2.72 * rib);
                }
            }
            s.shell(LAMELLA, bowl, 0.3, true, true);
            s.cone(BRASS, 8, p(0, 3.2, 0), 0.62, p(0, 3.75, 0), 0.30);
            // 眉庇
            hoop(s, BRASS, 12, 0.62, 0.98, 3.05, 3.65, 2.52, 2.80, 0.2, -58, 58);
            // 錣。後ろへ広がる
            for (int i = 0; i < 4; i++) {
                double y = 0.95 - i * 0.78;
                hoop(s, LAMELLA, 16, y - 0.95, y, 2.95 + 0.36 * i, 3.15 + 0.36 * i, 2.62 + 0.36 * i, 2.82 + 0.36 * i, 0.2, 62, 298);
            }
            s.both(() -> {
                // 吹返しと鍬形
                s.hull(BRASS, p(2.6, 0.9, 1.5), p(2.6, -0.8, 1.3), p(4.0, 0.7, 2.1), p(3.9, -0.4, 1.9), p(2.7, 0.9, 1.3), p(3.9, 0.6, 1.9));
                s.tube(BRASS, 5, new double[] {0.26, 0.40, 0.46, 0.36, 0.05}, p(0.4, 1.5, 2.75), p(1.3, 2.5, 3.0), p(1.75, 3.7, 3.0),
                        p(1.75, 4.8, 2.75), p(1.45, 5.7, 2.45));
            });
            s.hull(BRASS, p(-0.5, 1.2, 2.7), p(0.5, 1.2, 2.7), p(0, 2.2, 2.6), p(0, 1.4, 3.2), p(0, 0.9, 2.9));
            s.both(() -> s.tube(RAG, 4, new double[] {0.13, 0.13, 0.13}, p(2.3, 0.2, 1.0), p(1.7, -2.0, 1.6), p(0.2, -3.0, 1.9)));
        });
    }

    /** 珠を連ねた輪。 */
    private static void beads(Sculpture s, double size, int count, double[]... path) {
        for (int i = 0; i < count; i++) {
            double at = (double) i / (count - 1) * (path.length - 1);
            int k = Math.min(path.length - 2, (int) at);
            double[] c = lerp(path[k], path[k + 1], at - k);
            double r = size * (i % 7 == 3 ? 1.3 : 1);
            double[][] ball = new double[10][];
            for (int j = 0; j < 4; j++) {
                double a = Math.PI / 2 * j + 0.4;
                ball[j] = p(c[0] + Math.cos(a) * r * 0.92, c[1] + r * 0.38, c[2] + Math.sin(a) * r * 0.92);
                ball[j + 4] = p(c[0] + Math.cos(a + 0.78) * r * 0.92, c[1] - r * 0.38, c[2] + Math.sin(a + 0.78) * r * 0.92);
            }
            ball[8] = p(c[0], c[1] + r, c[2]);
            ball[9] = p(c[0], c[1] - r, c[2]);
            s.hull(STAVE, ball);
        }
    }
}
