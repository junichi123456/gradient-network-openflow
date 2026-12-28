package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Sculpture.p;
import static jp.mcserver.core.raid.Sculpture.Finish.AMETHYST;
import static jp.mcserver.core.raid.Sculpture.Finish.AURUM;
import static jp.mcserver.core.raid.Sculpture.Finish.BRONZE;
import static jp.mcserver.core.raid.Sculpture.Finish.OBSIDIAN;
import static jp.mcserver.core.raid.Sculpture.Finish.SHROUD;
import static jp.mcserver.core.raid.Sculpture.Finish.STEEL;
import static jp.mcserver.core.raid.Sculpture.Finish.TATTER;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * 覇権の狂王の骨格に属さない飾り（玉座・幻の兵・矢・石）の彫刻（`raid_species.md` §3）。
 *
 * <p>兵は同時に何体も出るため、王より面をずっと少なくしてある。人の形は残しつつ、
 * 兜の中は青紫の光だけで顔を持たない——王の思念であって人ではない。
 *
 * <p>原点は、玉座と兵では<b>足元の床</b>、矢と石では中心である。矢は切っ先を −Y に向けて描く。
 */
final class MadKingProps {

    private MadKingProps() {
    }

    /** 書き出す飾り。 */
    enum Prop {
        THRONE(MadKingDefinition.THRONE_MODEL, "throne", 8),
        SPEARMAN(MadKingDefinition.SPEARMAN_MODEL, "spearman", 6),
        ARCHER(MadKingDefinition.ARCHER_MODEL, "archer", 6),
        RIDER(MadKingDefinition.RIDER_FRAMES.get(0), "rider", 6),
        RIDER_2(MadKingDefinition.RIDER_FRAMES.get(1), "rider_2", 6),
        RIDER_3(MadKingDefinition.RIDER_FRAMES.get(2), "rider_3", 6),
        RIDER_4(MadKingDefinition.RIDER_FRAMES.get(3), "rider_4", 6),
        ARROW(MadKingDefinition.ARROW_MODEL, "arrow", 6),
        STONE(MadKingDefinition.STONE_MODEL, "stone", 5);

        final int id;
        final String file;
        final int density;

        Prop(int id, String file, int density) {
            this.id = id;
            this.file = file;
            this.density = density;
        }
    }

    /** 槍兵と弓兵。消えていく姿も書き出すため、ほかの飾りとは絵を分ける。 */
    static List<Integer> fades(Prop prop) {
        return switch (prop) {
            case SPEARMAN -> MadKingDefinition.SPEARMAN_FADES;
            case ARCHER -> MadKingDefinition.ARCHER_FADES;
            default -> List.of();
        };
    }

    /** 魔法陣の絵の大きさ。 */
    static final int CIRCLE_PIXELS = 128;

    /** 足元の魔法陣。二重の輪と六芒星、輪のあいだの刻み。透けた画素は作らない。 */
    static BufferedImage circle() {
        int size = CIRCLE_PIXELS;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        double middle = size / 2.0;
        // 外側の暗い色を先に太く、芯の明るい色を後から細く重ねて、光って見せる
        Color[] colors = {new Color(0x5A3FC8), new Color(0xB9A4FF)};
        float[] widths = {4.5f, 1.8f};
        for (int pass = 0; pass < 2; pass++) {
            g.setColor(colors[pass]);
            g.setStroke(new BasicStroke(widths[pass]));
            for (double radius : new double[] {60, 47, 18}) {
                g.draw(new Ellipse2D.Double(middle - radius, middle - radius, radius * 2, radius * 2));
            }
            for (int i = 0; i < 6; i++) {
                double a = Math.toRadians(i * 60 + 30);
                double b = Math.toRadians(i * 60 + 150);
                g.draw(new Line2D.Double(middle + Math.cos(a) * 47, middle + Math.sin(a) * 47,
                        middle + Math.cos(b) * 47, middle + Math.sin(b) * 47));
            }
            for (int i = 0; i < 18; i++) {
                double a = Math.toRadians(i * 20);
                double lean = Math.toRadians(i * 20 + (i % 3 - 1) * 5);
                g.draw(new Line2D.Double(middle + Math.cos(a) * 50.5, middle + Math.sin(a) * 50.5,
                        middle + Math.cos(lean) * 56.5, middle + Math.sin(lean) * 56.5));
            }
        }
        g.dispose();
        return image;
    }

    static Sculpture of(Prop prop) {
        return KnightSculpture.build(switch (prop) {
            case THRONE -> MadKingProps::throne;
            case SPEARMAN -> s -> soldier(s, true);
            case ARCHER -> s -> soldier(s, false);
            case RIDER -> s -> rider(s, 0);
            case RIDER_2 -> s -> rider(s, 1);
            case RIDER_3 -> s -> rider(s, 2);
            case RIDER_4 -> s -> rider(s, 3);
            case ARROW -> MadKingProps::arrow;
            case STONE -> MadKingProps::stone;
        });
    }

    /** 剣の葉。根元（原点）から +Y へ伸びる。 */
    private static void blade(Sculpture s, Sculpture.Finish finish, double length, double half,
                              double thick) {
        s.hull(finish, p(-half * 0.6, 0, 0), p(half * 0.6, 0, 0), p(-half, length * 0.3, 0),
                p(half, length * 0.3, 0), p(0, length, 0), p(0, length * 0.3, thick),
                p(0, length * 0.3, -thick * 0.5));
    }

    // ------------------------------------------------------------------ 玉座

    private static void throne(Sculpture s) {
        // 王の脚が長いぶん、段を2つ重ねて座を高くする
        s.chamfer(OBSIDIAN, -13, 0, -15, 13, 2.4, 7.5, 0.9);
        s.chamfer(OBSIDIAN, -11.4, 2.2, -14, 11.4, SEAT_RISE + 0.4, 6.2, 0.9);
        s.at(0, SEAT_RISE, 0, () -> seat(s));
    }

    /** 段の高さ。 */
    private static final double SEAT_RISE = 4.8;

    private static void seat(Sculpture s) {
        // 台座と、棘のある足
        s.chamfer(OBSIDIAN, -10, 0, -13, 10, 2.2, 5, 1.2);
        s.chamfer(OBSIDIAN, -8.6, 2.2, -12, 8.6, 6.6, 1.6, 1.0);
        s.chamfer(SHROUD, -7.2, 6.4, -10.5, 7.2, 8.0, 1.8, 0.8);
        s.both(() -> {
            s.tube(STEEL, 4, new double[] {1.4, 1.0, 0}, p(8.6, 1.4, 3.6), p(11.0, 1.8, 6.0), p(11.4, 5.0, 8.4));
            s.tube(STEEL, 4, new double[] {1.4, 1.0, 0}, p(8.6, 1.4, -11), p(12.0, 2.0, -13), p(13.6, 6.0, -14));
            // 肘掛け。先は爪になって下へ曲がる
            s.hull(OBSIDIAN, p(7.6, 6.0, -11), p(9.6, 6.0, -11), p(7.6, 6.0, 0.4), p(9.6, 6.0, 0.4),
                    p(7.4, 13.0, -11), p(10.2, 13.0, -11), p(7.6, 12.4, 1.6), p(9.8, 12.4, 1.6));
            s.tube(BRONZE, 5, new double[] {1.3, 1.5, 1.2, 0}, p(8.7, 13.2, -10), p(8.8, 13.4, 1.0),
                    p(8.9, 12.2, 4.2), p(8.7, 9.4, 5.2));
            s.hull(AMETHYST, p(8.9, 14.4, 1.6), p(9.9, 13.6, 1.6), p(7.9, 13.6, 1.6), p(8.9, 13.6, 2.8),
                    p(8.9, 13.6, 0.4), p(8.9, 12.6, 1.6));
        });
        // 背もたれ。中央ほど高い剣の葉を扇のように並べる
        s.hull(OBSIDIAN, p(-8.0, 6.0, -12.6), p(8.0, 6.0, -12.6), p(-8.0, 6.0, -10.2), p(8.0, 6.0, -10.2),
                p(-9.6, 28, -14.6), p(9.6, 28, -14.6), p(-9.4, 28, -12.6), p(9.4, 28, -12.6),
                p(0, 35, -14.8), p(0, 35, -13.0));
        s.hull(SHROUD, p(-5.8, 8.5, -10.6), p(5.8, 8.5, -10.6), p(-6.6, 25, -12.2), p(6.6, 25, -12.2),
                p(0, 30.5, -12.6), p(-5.8, 8.5, -11.2), p(5.8, 8.5, -11.2), p(0, 18, -10.4));
        double[] lean = {0, 13, 25, 38, 52};
        double[] tall = {25, 21, 17, 13.5, 10};
        for (int i = 0; i < lean.length; i++) {
            int at = i;
            Runnable spire = () -> s.at(at * 2.1, 28 - at * 2.4, -13.8, -4, 0, -lean[at],
                    () -> blade(s, OBSIDIAN, tall[at], 2.3 - at * 0.15, 1.2));
            if (i == 0) {
                spire.run();
            } else {
                s.both(spire);
            }
        }
        s.hull(AURUM, p(0, 34, -12.4), p(-1.7, 31.2, -12.6), p(1.7, 31.2, -12.6), p(0, 27.6, -12.4),
                p(0, 31.2, -11.2), p(0, 31.2, -13.4));
        s.both(() -> {
            s.tube(AURUM, 3, new double[] {0.35, 0.28, 0.2, 0}, p(1.6, 31, -12.4), p(4.0, 29.4, -12.2),
                    p(5.6, 30.2, -12.6), p(8.0, 28.6, -12.6));
            s.tube(BRONZE, 4, new double[] {0.8, 0.7, 0.6, 0}, p(8.6, 13.6, -11), p(10.0, 20, -12.6),
                    p(11.2, 26, -13.4), p(14.6, 32, -13.0));
            s.tube(BRONZE, 3, new double[] {0.5, 0.4, 0}, p(9.8, 19, -12.4), p(12.6, 21, -11.4),
                    p(14.4, 25, -11.0));
        });
    }

    // ------------------------------------------------------------------ 兵

    /** 兜と肩まで。原点は首の付け根。 */
    private static void bust(Sculpture s) {
        s.cone(STEEL, 7, p(0, -0.6, 0), 2.0, p(0, 2.2, 0.1), 2.5);
        s.cone(AMETHYST, 6, p(0, 2.0, 1.2), 1.5, p(0, 4.6, 1.2), 1.6);     // 顔の代わりの光
        s.hull(STEEL, p(-2.7, 4.2, 2.5), p(2.7, 4.2, 2.5), p(0, 4.0, 3.6), p(-3.1, 4.2, -2.4), p(3.1, 4.2, -2.4),
                p(-1.9, 7.2, 0.9), p(1.9, 7.2, 0.9), p(0, 8.0, -0.6), p(-1.9, 6.8, -2.2), p(1.9, 6.8, -2.2));
        s.hull(STEEL, p(-3.0, 1.6, -2.6), p(3.0, 1.6, -2.6), p(-3.1, 4.4, -2.4), p(3.1, 4.4, -2.4),
                p(-3.0, 1.6, -0.2), p(3.0, 1.6, -0.2), p(-3.1, 4.4, 0.6), p(3.1, 4.4, 0.6));
        s.at(0, 6.6, -0.8, -24, 0, 0, () -> blade(s, STEEL, 5.6, 0.9, 1.4));
        s.both(() -> {
            s.hull(STEEL, p(2.7, 4.2, 2.4), p(3.0, 4.2, 0.2), p(2.5, 1.0, 2.6), p(3.0, 1.2, 0.2), p(1.3, 1.4, 3.4),
                    p(2.2, 4.2, 3.0));
            // 肩。上へ反る2枚の葉
            s.at(3.6, -1.6, 0, 0, 0, -118, () -> blade(s, OBSIDIAN, 6.4, 2.6, 1.9));
            s.at(3.6, -0.4, 0, 0, 0, -74, () -> blade(s, OBSIDIAN, 5.4, 2.1, 1.7));
        });
    }

    private static void arm(Sculpture s, double[] shoulder, double[] elbow, double[] hand) {
        s.tube(STEEL, 5, new double[] {1.5, 1.4, 1.1}, shoulder, elbow, hand);
        s.tube(OBSIDIAN, 5, new double[] {1.9, 1.5}, p((elbow[0] + hand[0]) / 2, (elbow[1] + hand[1]) / 2,
                (elbow[2] + hand[2]) / 2), hand);
        s.chamfer(STEEL, hand[0] - 1.2, hand[1] - 1.2, hand[2] - 1.2, hand[0] + 1.2, hand[1] + 1.2,
                hand[2] + 1.2, 0.5);
    }

    /** 胴と裳。原点は足元。下は霧のように裂けて、足は見えない。 */
    private static void body(Sculpture s) {
        s.hull(STEEL, p(-4.2, 25, -2.2), p(4.2, 25, -2.2), p(-4.2, 25, 2.0), p(4.2, 25, 2.0), p(-2.9, 16, -1.8),
                p(2.9, 16, -1.8), p(-2.9, 16, 1.8), p(2.9, 16, 1.8), p(0, 23, 3.2));
        s.hull(AMETHYST, p(0, 24, 3.0), p(-0.7, 21.5, 2.9), p(0.7, 21.5, 2.9), p(0, 18.4, 2.5), p(0, 21.5, 3.5));
        for (int i = 0; i < 7; i++) {
            double turn = i * 360.0 / 7;
            double tall = 15.5 - (i % 3) * 1.8;
            s.at(0, 17.4, 0, 0, turn, 0, () -> s.hull(TATTER, p(-1.9, 0, 2.0), p(1.9, 0, 2.0), p(-2.3, -tall * 0.6, 3.6),
                    p(2.3, -tall * 0.6, 3.6), p(-0.4, -tall, 4.6), p(0, -tall * 0.6, 4.3), p(0, 0, 1.4)));
        }
        s.hull(SHROUD, p(-3.6, 25.4, -2.0), p(3.6, 25.4, -2.0), p(-4.8, 12, -5.4), p(4.8, 12, -5.4), p(-2.6, 3.4, -7.4),
                p(2.0, 6.0, -6.8), p(0, 14, -5.8), p(0, 25.4, -2.6));
    }

    private static void soldier(Sculpture s, boolean spear) {
        body(s);
        s.at(0, 26, 0, () -> bust(s));
        if (spear) {
            // 両手で、斜め上へ突き上げる
            arm(s, p(-4.6, 24, 0), p(-6.2, 19, 1.0), p(-3.4, 17.5, 3.6));
            arm(s, p(4.6, 24, 0), p(5.2, 20.4, 4.4), p(0.6, 21.6, 7.4));
            s.at(-3.4, 17.5, 3.6, 0, 0, 0, () -> {
                double[] from = p(-4.4, -4.6, -4.2);
                double[] to = p(8.6, 9.0, 9.4);
                s.tube(BRONZE, 5, new double[] {0.55, 0.55}, from, to);
                s.hull(AMETHYST, p(7.8, 8.2, 8.6), p(9.0, 11.6, 9.4), p(11.0, 9.4, 10.6), p(9.2, 9.6, 12.0),
                        p(14.2, 14.8, 15.4));
            });
        } else {
            arm(s, p(4.6, 24, 0), p(6.0, 23.4, 5.0), p(4.2, 26.0, 10.0));
            arm(s, p(-4.6, 24, 0), p(-8.0, 24.6, 0.4), p(-3.0, 26.4, 1.8));
            s.at(4.2, 26.0, 10.0, 0, 0, 0, () -> {
                s.tube(BRONZE, 4, new double[] {0.1, 0.6, 0.85, 0.6, 0.1}, p(1.4, 10.0, -4.0), p(0.7, 6.6, 0.0),
                        p(0, 0, 1.2), p(-0.7, -6.6, 0.0), p(-1.4, -10.0, -4.0));
                s.tube(AMETHYST, 3, new double[] {0.16, 0.16, 0.16}, p(1.4, 10.0, -4.0), p(-6.6, 0.4, -7.8),
                        p(-1.4, -10.0, -4.0));
                s.tube(AMETHYST, 3, new double[] {0.22, 0.22, 0}, p(-6.6, 0.4, -7.8), p(0.4, 0.1, 1.4),
                        p(1.6, 0.0, 3.6));
            });
        }
    }

    // ------------------------------------------------------------------ 騎兵

    /**
     * 駆ける脚の4コマ（伸びきる → 前脚で着く → 脚を畳む → 後脚で蹴る）。
     * 膝・球節・蹄の順に、高さと前後の位置。
     */
    private static final double[][][] FORELEG = {
            {{13.0, 14.6}, {9.6, 19.6}, {7.2, 22.4}},
            {{10.6, 10.8}, {5.0, 12.4}, {1.3, 14.4}},
            {{10.2, 7.6}, {5.6, 3.6}, {4.6, -0.4}},
            {{13.6, 13.4}, {8.8, 11.0}, {7.4, 7.6}}};
    private static final double[][][] HINDLEG = {
            {{10.6, -14.6}, {7.4, -20.4}, {4.6, -23.4}},
            {{10.4, -9.4}, {8.0, -14.0}, {5.0, -12.6}},
            {{10.2, -5.4}, {5.2, -5.6}, {1.4, -2.6}},
            {{9.8, -10.2}, {5.0, -13.6}, {1.3, -15.4}}};
    /** 体の上下と、前への傾き（度）。 */
    private static final double[][] CANTER = {{1.2, 0}, {0, 4}, {0.6, 0}, {0.2, -4}};

    /** 脚1本。左の脚は次のコマへ少しだけ先に進め、左右がぴったり揃わないようにする。 */
    private static void leg(Sculpture s, double[][][] frames, int frame, int side, double hipY,
                            double hipZ, double thick) {
        double early = side > 0 ? 0.3 : 0;
        double[][] now = frames[frame];
        double[][] next = frames[(frame + 1) % frames.length];
        double[][] at = new double[4][];
        at[0] = p(side * 2.6, hipY, hipZ);
        for (int i = 0; i < 3; i++) {
            at[i + 1] = p(side * 2.8, now[i][0] + (next[i][0] - now[i][0]) * early,
                    now[i][1] + (next[i][1] - now[i][1]) * early);
        }
        s.tube(STEEL, 5, new double[] {thick, 1.35, 0.9, 1.4}, at[0], at[1], at[2], at[3]);
    }

    /** 騎兵。前へ駆ける。頭の先まで約 2.6 ブロック。 */
    private static void rider(Sculpture s, int frame) {
        s.at(0, 18 + CANTER[frame][0], 0, CANTER[frame][1], 0, 0,
                () -> s.at(0, -18, 0, 0, 0, 0, () -> horseman(s, frame)));
    }

    private static void horseman(Sculpture s, int frame) {
        for (int side = -1; side <= 1; side += 2) {
            leg(s, FORELEG, frame, side, 16.6, 8.0, 2.0);
            leg(s, HINDLEG, frame, side, 16.4, -10.0, 2.4);
        }
        // 馬の胴・首・頭
        s.cone(STEEL, 8, p(0, 17.6, -11), 4.2, p(0, 18.2, 0), 4.6);
        s.cone(STEEL, 8, p(0, 18.2, 0), 4.6, p(0, 18.6, 9), 4.4);
        s.tube(STEEL, 6, new double[] {3.7, 2.9, 2.2}, p(0, 19.4, 8.4), p(0, 25.0, 13.4), p(0, 28.6, 16.4));
        s.hull(OBSIDIAN, p(-1.7, 30.6, 14.6), p(1.7, 30.6, 14.6), p(-1.9, 26.6, 16.0), p(1.9, 26.6, 16.0),
                p(-1.1, 27.4, 22.6), p(1.1, 27.4, 22.6), p(-1.2, 24.6, 21.6), p(1.2, 24.6, 21.6), p(0, 30.0, 19.0));
        s.at(0, 30.2, 17.4, 38, 0, 0, () -> blade(s, BRONZE, 7.0, 0.8, 1.0));
        s.both(() -> {
            s.hull(AMETHYST, p(1.5, 28.6, 17.4), p(2.1, 28.2, 18.4), p(1.5, 28.4, 19.6), p(1.6, 27.7, 18.6));
            s.at(1.2, 30.4, 14.8, -10, 0, -16, () -> blade(s, STEEL, 3.0, 0.7, 0.8));
            // 馬鎧
            s.at(3.6, 21.4, 6.0, 0, 0, -160, () -> blade(s, OBSIDIAN, 10.5, 3.6, 1.4));
            s.at(3.8, 21.0, -8.4, 0, 0, -164, () -> blade(s, OBSIDIAN, 10.0, 3.6, 1.4));
            s.hull(TATTER, p(4.3, 20.6, -3.4), p(4.3, 20.6, 3.4), p(5.4, 11.0, -4.6), p(5.4, 12.6, 2.6), p(5.8, 6.4, -6.6),
                    p(3.9, 20.6, 0));
        });
        s.at(0, 21.0, 9.6, 118, 0, 0, () -> blade(s, OBSIDIAN, 9.0, 3.4, 1.4));
        for (int i = 0; i < 5; i++) {
            // たてがみは青紫の炎
            double y = 21.6 + i * 2.2;
            double z = 7.8 + i * 1.6;
            s.hull(AMETHYST, p(-0.6, y, z), p(0.6, y, z), p(0, y + 2.4, z + 1.2), p(0, y + 1.8, z - 5.4 + i * 0.3));
        }
        s.tube(TATTER, 5, new double[] {1.0, 1.7, 1.1, 0}, p(0, 19.4, -11.4), p(0, 19.0, -17.0), p(0.4, 14.6, -21.6),
                p(-0.4, 11.0, -26.0));
        // 乗り手
        s.hull(STEEL, p(-3.6, 33.0, -3.6), p(3.6, 33.0, -3.6), p(-3.6, 33.4, 0.6), p(3.6, 33.4, 0.6), p(-2.7, 22.4, -4.2),
                p(2.7, 22.4, -4.2), p(-2.7, 22.4, 0.0), p(2.7, 22.4, 0.0), p(0, 31.0, 1.8));
        s.at(0, 34.0, -0.8, 12, 0, 0, () -> bust(s));
        s.both(() -> s.tube(STEEL, 5, new double[] {1.9, 1.6, 1.2, 0.2}, p(2.8, 23.0, -2.0), p(5.4, 20.0, 3.6),
                p(5.6, 13.0, 2.0), p(5.6, 11.8, 6.0)));
        arm(s, p(4.2, 31.6, -1.0), p(5.4, 27.0, 1.0), p(2.4, 26.4, 5.4));
        arm(s, p(-4.2, 31.6, -1.0), p(-6.6, 27.4, -2.4), p(-6.4, 26.4, 2.4));
        s.tube(BRONZE, 6, new double[] {0.5, 1.2, 0.8, 0.6}, p(-6.4, 26.4, -10), p(-6.4, 26.4, 4.4), p(-6.4, 26.4, 5.4),
                p(-6.4, 26.2, 26));
        s.hull(AMETHYST, p(-7.7, 26.2, 25), p(-5.1, 26.2, 25), p(-6.4, 27.5, 25), p(-6.4, 24.9, 25), p(-6.4, 26.0, 36));
        s.hull(SHROUD, p(-3.2, 33.2, -3.2), p(3.2, 33.2, -3.2), p(-4.8, 27.0, -11.0), p(4.8, 28.0, -10.6),
                p(-2.4, 23.0, -20.0), p(1.6, 25.4, -17.6), p(0, 29.6, -11.0));
    }

    // ------------------------------------------------------------------ 矢と石

    /** 矢。切っ先が −Y、全長約 1.5 ブロック。 */
    private static void arrow(Sculpture s) {
        s.tube(STEEL, 4, new double[] {0.42, 0.42}, p(0, 11, 0), p(0, -8, 0));
        s.hull(AMETHYST, p(-1.5, -7.4, 0), p(1.5, -7.4, 0), p(0, -7.4, 1.0), p(0, -7.4, -1.0), p(0, -13.4, 0),
                p(0, -6.4, 0));
        s.both(() -> s.hull(TATTER, p(0.2, 5.6, 0), p(2.0, 8.2, 0), p(2.0, 12.4, 0), p(0.2, 10.6, 0), p(0.6, 8.8, 0.16)));
        s.hull(TATTER, p(0, 5.6, 0.2), p(0, 8.2, 2.0), p(0, 12.4, 2.0), p(0, 10.6, 0.2), p(0.16, 8.8, 0.6));
    }

    /** 投石。裂け目から光の漏れる岩。直径約 2.2 ブロック。 */
    private static void stone(Sculpture s) {
        s.cone(AMETHYST, 8, p(0, -11, 0), 9, p(0, 0, 0), 14.6);
        s.cone(AMETHYST, 8, p(0, 0, 0), 14.6, p(0, 11, 0), 9);
        java.util.Random random = new java.util.Random(4);
        for (int i = 0; i < 18; i++) {
            double y = 1 - 2 * (i + 0.5) / 18;
            double a = i * 137.508;
            double level = Math.toDegrees(Math.asin(y));
            double size = 6.6 + random.nextDouble() * 1.4;
            s.at(0, 0, 0, 0, a, 0, () -> s.at(0, 0, 0, -level, 0, 0, () -> s.at(0, 0, 11.5, 0, 0,
                    random.nextInt(60), () -> {
                        double[][] rock = new double[13][];
                        for (int k = 0; k < 6; k++) {
                            double t = Math.toRadians(k * 60);
                            double r = size * (0.86 + 0.24 * random.nextDouble());
                            rock[k] = p(Math.cos(t) * r, Math.sin(t) * r, 0.6);
                            rock[k + 6] = p(Math.cos(t) * r * 0.62, Math.sin(t) * r * 0.62, 4.6 + random.nextDouble());
                        }
                        rock[12] = p(0, 0, -4);
                        s.hull(OBSIDIAN, rock);
                    })));
        }
    }
}
