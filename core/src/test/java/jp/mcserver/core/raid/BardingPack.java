package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Sculpture.Finish.*;

import java.util.List;
import jp.mcserver.core.raid.AttireBaker.Band;
import jp.mcserver.core.raid.AttireBaker.Placed;
import jp.mcserver.core.raid.AttireBaker.Solid;
import jp.mcserver.core.raid.AttireBaker.Tone;
import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 馬鎧の外装（{@link Attire.Piece#BODY}）の彫刻。
 *
 * <p>馬鎧と分かる作りを先に決め、そこへ個体らしさを載せる。どの個体も同じ部分を持つ。
 * 面甲（顔）・首甲（首の背）・胸甲・脇甲（鞍の下）・尻甲。<b>鞍の場所と腹・脚の下は空ける。</b>
 *
 * <p>長さの単位は馬の体の1画素で、足元が 0、+Y が上、+Z が正面、+X が馬の左である。
 * 胴は x±5・y 11〜21・z −10〜12。頭と首は、首の付け根を原点に、傾ける前の向きで書く。
 *
 * <p>体に沿う絵は動きに遅れないが、平らである。胴の鎧だけは立体（{@code plates}）も重ねる。
 * 頭は描画側だけが知る揺れを持つので、立体を付けない。
 */
final class BardingPack {

    private BardingPack() {
    }

    /** 絵を写し取るとき、ここに当たった光線は透ける。どの個体も使わない素材を当てる。 */
    private static final Finish BARE = EYEBALL;

    static AttireBaker of(Attire attire) {
        AttireBaker.Palette palette = AttirePack.palette(attire);
        AttireBaker baker = new AttireBaker(attire.id() + "_horse",
                (finish, color) -> finish == BARE ? new Tone(AttireBaker.Channel.OWN, 0) : palette.tone(finish, color));
        Dress dress = switch (attire) {
            case KNIGHT -> new Knight();
            case HOLLOW_GUARD -> new Guard();
            case MAD_KING -> new King();
            case PILGRIM -> new Pilgrim();
            case WEAVER -> new Weaver();
            case ATTENDANT -> new Attendant();
        };
        baker.add(new Solid("plates", List.of(placed(KnightSculpture.build(dress::trunk))), Vec3.ZERO, 1, false, 5));

        Placed trunk = placed(KnightSculpture.build(s -> {
            s.box(BARE, -4.9, 10.5, -9.9, 4.9, 20.9, 11.9);
            dress.lining(s);
            dress.trunk(s);
        }));
        Placed head = placed(KnightSculpture.build(s -> {
            s.box(BARE, -2.9, 5.5, -4.9, 2.9, 10.9, 1.9);
            s.box(BARE, -1.9, 5.5, 1.9, 1.9, 10.9, 6.9);
            // 目の穴
            s.both(() -> s.box(BARE, 2.9, 8.2, -1.6, 9, 10.3, 0.7));
            dress.head(s);
        }));
        Placed neck = placed(KnightSculpture.build(s -> {
            s.box(BARE, -1.9, -6, -4.9, 1.9, 6, 1.9);
            dress.neck(s);
        }));
        Placed crest = placed(KnightSculpture.build(s -> {
            s.box(BARE, -0.9, -5, -6.9, 0.9, 11, -5.1);
            dress.crest(s);
        }));
        Placed leg = placed(KnightSculpture.build(s -> {
            s.box(BARE, -1.9, 0, -1.9, 1.9, 11, 1.9);
            dress.leg(s);
        }));
        wrap(baker, 0, 32, 10, 10, 22, trunk, 0, 21, 1, 5, 11);
        wrap(baker, 0, 13, 6, 5, 7, head, 0, 11, -1.5, 3, 3.5);
        wrap(baker, 0, 25, 4, 5, 5, head, 0, 11, 4.5, 2, 2.5);
        wrap(baker, 0, 35, 4, 12, 7, neck, 0, 6, -1.5, 2, 3.5);
        wrap(baker, 56, 36, 2, 16, 2, crest, 0, 11, -6, 1, 1);
        wrap(baker, 48, 21, 4, 11, 4, leg, 0, 11, 0, 2, 2);
        return baker;
    }

    private static Placed placed(Sculpture shape) {
        return new Placed(shape, Vec3.ZERO, Vec3.ZERO, 1);
    }

    private static void wrap(AttireBaker baker, int u, int v, int w, int h, int d, Placed shape,
                             double x, double top, double z, double halfX, double halfZ) {
        baker.wrap(AttireBaker.HORSE, u, v, w, h, d, new Band(0, h, List.of(shape),
                new Vec3(x, top, z), new Vec3(x, top - h, z), halfX, halfZ, null));
    }

    // ------------------------------------------------------------------ 部品の型

    private static double[] p(double x, double y, double z) {
        return Sculpture.p(x, y, z);
    }

    /** 体の面の上の位置と高さから、場所を決める。 */
    private interface Surface {
        double[] at(double a, double b, double h);
    }

    /** 左の横腹。{@code (z, y)}。下へ行くほど外へ開く。 */
    private static Surface side(double flare) {
        return (z, y, h) -> p(5 + Math.max(0, 17 - y) * flare + h, y, z);
    }

    /** 胸の前。{@code (x, y)}。脇へ回り込む。 */
    private static final Surface BREAST = (x, y, h) -> p(x, y, 12 + h - x * x * 0.035);
    /** 背の上。{@code (x, z)}。背骨が高い。 */
    private static final Surface BACK = (x, z, h) -> p(x, 21 + h - Math.abs(x) * 0.10, z);
    /** 尻の後ろ。{@code (x, y)}。 */
    private static final Surface RUMP = (x, y, h) -> p(x, y, -10 - h + x * x * 0.02);
    /** 顔の上。{@code (x, z)}。 */
    private static final Surface BROW = (x, z, h) -> p(x, 11 + h - Math.abs(x) * 0.10, z);
    /** 頬。{@code (z, y)}。 */
    private static final Surface CHEEK = (z, y, h) -> p(3 + h, y, z);
    /** 鼻づらの横。{@code (z, y)}。 */
    private static final Surface MUZZLE = (z, y, h) -> p(2 + h, y, z);
    /** 首の横。{@code (z, y)}。 */
    private static final Surface NECK = (z, y, h) -> p(2 + h, y, z);

    /** 縁を落とした板。輪郭は凸であること。 */
    private static void slab(Sculpture s, Finish finish, double thick, double bevel, Surface on, double... ab) {
        int count = ab.length / 2;
        double ca = 0;
        double cb = 0;
        for (int i = 0; i < count; i++) {
            ca += ab[i * 2] / count;
            cb += ab[i * 2 + 1] / count;
        }
        double[][] points = new double[count * 3][];
        for (int i = 0; i < count; i++) {
            double a = ab[i * 2];
            double b = ab[i * 2 + 1];
            double keep = Math.max(0.3, 1 - bevel * 1.3 / Math.max(0.1, Math.hypot(a - ca, b - cb)));
            points[i * 3] = on.at(a, b, 0);
            points[i * 3 + 1] = on.at(a, b, thick * 0.45);
            points[i * 3 + 2] = on.at(ca + (a - ca) * keep, cb + (b - cb) * keep, thick);
        }
        s.hull(finish, points);
    }

    /** 折れ線に沿う細い縁。 */
    private static void rim(Sculpture s, Finish finish, double radius, Surface on, double lift, double... ab) {
        double[][] path = new double[ab.length / 2][];
        double[] radii = new double[path.length];
        for (int i = 0; i < path.length; i++) {
            path[i] = on.at(ab[i * 2], ab[i * 2 + 1], lift);
            radii[i] = radius;
        }
        s.tube(finish, 4, radii, path);
    }

    /** 根元から先へ細くなる棘。 */
    private static void spike(Sculpture s, Finish finish, double radius, double[] from, double[] to) {
        s.cone(finish, 4, from, radius, to, 0);
    }

    /** 左の横腹に下げる布。裾は不揃いに尖る。 */
    private static void drape(Sculpture s, Finish finish, double flare, double z0, double z1, double top,
                              double... hems) {
        Surface on = side(flare);
        double step = (z1 - z0) / hems.length;
        for (int i = 0; i < hems.length; i++) {
            double a = z0 + step * i;
            double lift = i % 2 == 0 ? 0.25 : 0.55;
            double[][] points = new double[10][];
            double[][] outline = {{a - 0.1, top}, {a + step + 0.1, top}, {a + step + 0.2, hems[i] + 2.4},
                    {a + step * (i % 3 == 0 ? 0.3 : 0.65), hems[i]}, {a - 0.2, hems[i] + 1.6}};
            for (int k = 0; k < 5; k++) {
                points[k * 2] = on.at(outline[k][0], outline[k][1], lift);
                points[k * 2 + 1] = on.at(outline[k][0], outline[k][1], lift + 0.3);
            }
            s.hull(finish, points);
        }
    }

    /** 個体ごとの仕立て。 */
    private abstract static class Dress {
        /** 胴の鎧。立体にもなる。 */
        abstract void trunk(Sculpture s);

        /** 鎧の隙間に見える下地。絵にだけ描く。 */
        abstract void lining(Sculpture s);

        abstract void head(Sculpture s);

        abstract void neck(Sculpture s);

        /** たてがみを挟む、首の背の稜。 */
        abstract void crest(Sculpture s);

        abstract void leg(Sculpture s);

        /** 下地の布。腹は空ける。 */
        static void pad(Sculpture s, Finish finish, double bottom) {
            s.box(finish, -5.05, bottom, -10.05, 5.05, 21.05, 12.05);
        }

        /** 面甲の基本の形。額・鼻筋・頬・鼻先。 */
        static void chanfron(Sculpture s, Finish plate, Finish edge) {
            slab(s, plate, 0.9, 0.5, BROW, -2.9, -4.9, 2.9, -4.9, 3.1, -0.4, 2.1, 2.1, -2.1, 2.1, -3.1, -0.4);
            slab(s, plate, 0.8, 0.4, BROW, -2.0, 1.9, 2.0, 1.9, 1.7, 5.2, 0, 6.9, -1.7, 5.2);
            s.both(() -> {
                slab(s, plate, 0.6, 0.35, CHEEK, -4.9, 11, -1.7, 11, -1.7, 8.0, -2.6, 6.4, -4.9, 7.0);
                slab(s, plate, 0.6, 0.3, CHEEK, -1.9, 8.1, 2.0, 8.1, 2.0, 7.0, -1.9, 6.6);
                slab(s, plate, 0.6, 0.3, CHEEK, 0.7, 11, 2.0, 11, 2.0, 8.0, 0.7, 8.0);
                slab(s, plate, 0.55, 0.35, MUZZLE, 1.9, 11, 5.4, 11, 4.6, 9.2, 1.9, 8.4);
                rim(s, edge, 0.22, CHEEK, 0.5, -1.7, 10.5, -1.7, 8.1, 0.8, 8.1, 0.8, 10.5);
            });
        }

        /** 首を覆う、重ねた板。うなじ側へ寄せ、喉は空ける。 */
        static void crinet(Sculpture s, Finish plate, Finish edge, int count, double front) {
            double step = 11.6 / count;
            s.both(() -> {
                for (int i = 0; i < count; i++) {
                    double y = 5.9 - i * step;
                    double f = front + i * 0.35;
                    slab(s, plate, 0.9 - i * 0.02, 0.35, NECK, -5, y, f - 0.5, y, f, y - step * 0.6, f - 1.2, y - step - 0.5,
                            -5, y - step - 0.1);
                    if (edge != null) {
                        rim(s, edge, 0.16, NECK, 0.55, -5, y - step, f - 1.3, y - step - 0.3, f - 0.1, y - step * 0.6);
                    }
                }
            });
        }

        /** たてがみの根元に並ぶ、首の背の板。 */
        static void ridge(Sculpture s, Finish plate, int count, double tip) {
            double step = 15.6 / count;
            for (int i = 0; i < count; i++) {
                double y = 10.8 - i * step;
                s.hull(plate, p(-1.1, y, -4.6), p(1.1, y, -4.6), p(-1.1, y - step * 0.75, -4.6), p(1.1, y - step * 0.75, -4.6),
                        p(-0.9, y - 0.2, -6.4), p(0.9, y - 0.2, -6.4), p(0, y + tip * 0.3, -7.2 - tip * 0.2),
                        p(0, y - step * 0.7, -6.9));
            }
        }

        /** 腿当てと、蹄の上の輪。膝から下は馬の脚を見せる。 */
        static void cuisse(Sculpture s, Finish plate, Finish edge) {
            s.hull(plate, p(-2.2, 11.2, 2.2), p(2.2, 11.2, 2.2), p(-2.1, 7.4, 2.3), p(2.1, 7.4, 2.3), p(0, 6.0, 2.5),
                    p(0, 11.2, 3.0), p(0, 8.0, 3.1));
            s.both(() -> s.hull(plate, p(2.0, 11.2, 2.3), p(2.0, 11.2, -1.4), p(2.0, 8.0, 2.3), p(2.0, 8.8, -1.2),
                    p(2.7, 10.8, 1.8), p(2.7, 10.8, -0.8), p(2.7, 8.4, 1.6), p(2.7, 9.2, -0.6)));
            s.both(() -> s.box(edge, 1.9, 1.6, -2.2, 2.3, 2.5, 2.2));
            s.box(edge, -2.2, 1.6, 1.9, 2.2, 2.5, 2.3);
            s.box(edge, -2.2, 1.6, -2.3, 2.2, 2.5, -1.9);
        }
    }

    // ------------------------------------------------------------------ 反骨裂きの騎士

    /** 象牙色の重ね板。前へ反る棘と、裂けた布。 */
    private static class Knight extends Dress {
        @Override
        void trunk(Sculpture s) {
            s.both(() -> {
                drape(s, CLOTH, 0.10, -4.6, 4.6, 9.6, 4.6, 6.2, 3.4, 5.4);
                drape(s, CLOTH, 0.12, -11.2, -5.2, 10.6, 3.0, 5.0, 4.0);
                // 胸甲
                slab(s, IVORY, 1.5, 0.7, BREAST, 0.25, 17.6, 4.6, 18.6, 5.9, 15.0, 4.6, 11.4, 0.25, 10.0);
                slab(s, IVORY, 1.0, 0.5, BREAST, 0.25, 10.6, 4.6, 11.8, 4.2, 8.6, 0.25, 6.6);
                // 肩
                slab(s, IVORY, 1.5, 0.8, side(0.05), 12.4, 18.8, 7.0, 20.4, 4.9, 17.6, 5.6, 13.0, 9.2, 10.6, 12.4, 12.0);
                slab(s, IVORY, 1.0, 0.5, side(0.08), 12.0, 12.6, 6.0, 13.4, 6.6, 9.6, 9.4, 7.4, 11.8, 9.4);
                // 脇甲
                slab(s, IVORY, 0.9, 0.5, side(0.05), -5.0, 13.6, 4.8, 13.6, 4.4, 10.2, -4.6, 10.2);
                slab(s, IVORY, 0.9, 0.5, side(0.10), -4.4, 10.8, 4.2, 10.8, 2.8, 8.2, -0.2, 7.0, -3.4, 8.2);
                // 尻甲
                slab(s, IVORY, 1.1, 0.7, BACK, 0.3, -5.4, 5.2, -5.4, 5.4, -10.4, 0.3, -11.0);
                slab(s, IVORY, 1.4, 0.8, side(0.05), -5.4, 20.4, -10.2, 20.2, -11.0, 15.4, -8.6, 12.4, -5.2, 14.0);
                slab(s, IVORY, 1.0, 0.6, side(0.08), -5.2, 14.6, -10.8, 14.6, -10.2, 10.4, -7.6, 8.4, -5.0, 11.0);
                slab(s, IVORY, 0.9, 0.5, RUMP, 1.9, 19.6, 5.2, 19.6, 5.4, 14.0, 3.6, 10.2, 1.9, 12.0);
                // 裂け目の帯
                rim(s, BAND, 0.30, side(0.05), 0.9, 5.2, 13.3, 9.2, 11.0, 12.2, 12.4);
                // 棘
                spike(s, IVORY, 1.0, p(5.8, 17.4, 9.4), p(10.4, 20.6, 11.6));
                spike(s, IVORY, 0.8, p(5.8, 14.6, 10.6), p(9.4, 15.4, 14.0));
                spike(s, IVORY, 0.9, p(5.6, 18.4, -8.0), p(9.6, 21.0, -11.4));
            });
            s.hull(IVORY, p(-0.9, 18.0, 12.4), p(0.9, 18.0, 12.4), p(-0.8, 8.2, 12.4), p(0.8, 8.2, 12.4), p(0, 16.6, 15.4),
                    p(0, 11.6, 14.9), p(0, 6.0, 13.0));
            spike(s, IVORY, 0.9, p(0, 15.0, 14.0), p(0, 17.0, 19.0));
            for (int i = 0; i < 3; i++) {
                spike(s, IVORY, 0.9 - i * 0.12, p(0, 21.6, -5.9 - i * 1.9), p(0, 25.0 - i * 0.8, -8.4 - i * 2.1));
            }
        }

        @Override
        void lining(Sculpture s) {
            pad(s, FRAME, 11.6);
        }

        @Override
        void head(Sculpture s) {
            chanfron(s, IVORY, EYE);
            s.hull(IVORY, p(-0.6, 11.6, -4.6), p(0.6, 11.6, -4.6), p(-0.3, 11.5, 6.6), p(0.3, 11.5, 6.6), p(0, 13.0, -2), p(0, 12.4, 5));
            s.both(() -> slab(s, BAND, 1.0, 0.1, BROW, 0.9, 0.6, 2.6, -1.2, 2.7, -0.7, 1.1, 1.1));
        }

        @Override
        void neck(Sculpture s) {
            s.box(FRAME, -2.05, -6, -5, 2.05, 6, -0.6);
            crinet(s, IVORY, null, 5, 0.4);
        }

        @Override
        void crest(Sculpture s) {
            ridge(s, IVORY, 6, 1.5);
        }

        @Override
        void leg(Sculpture s) {
            cuisse(s, IVORY, BAND);
        }
    }

    // ------------------------------------------------------------------ 虚刃の衛士

    /** 後ろへ流れる鋭い板と、継ぎ目の光。剣は別の飾りとして浮かべる。 */
    private static class Guard extends Dress {
        @Override
        void trunk(Sculpture s) {
            s.both(() -> {
                // 胸甲。下へ尖る
                slab(s, IVORY, 1.6, 0.7, BREAST, 0.5, 18.2, 4.8, 19.2, 5.8, 15.4, 3.4, 11.0, 0.5, 7.4);
                slab(s, VOID, 0.8, 0.3, BREAST, 0, 17.6, 0.7, 17.0, 0.7, 9.0, 0, 7.8);
                // 肩から脇へ、矢羽のように重ねる
                for (int i = 0; i < 3; i++) {
                    double z = 12.4 - i * 2.6;
                    double y = 19.8 - i * 0.4;
                    slab(s, IVORY, 1.7 - i * 0.35, 0.6, side(0.05), z, y - 1.2, z - 3.2, y, z - 5.4, y - 6.4, z - 2.4, y - 9.8, z, y - 7.0);
                    rim(s, EYE, 0.20, side(0.05), 1.1 - i * 0.2, z - 3.3, y - 0.4, z - 5.3, y - 6.4, z - 2.6, y - 9.5);
                }
                // 脇甲
                slab(s, IVORY, 0.9, 0.5, side(0.06), -5.2, 13.4, 3.0, 13.4, 1.4, 9.4, -5.4, 10.6);
                slab(s, IVORY, 0.8, 0.4, side(0.10), -5.4, 11.0, 0.8, 10.0, -1.6, 7.0, -5.6, 8.0);
                rim(s, EYE, 0.18, side(0.07), 0.7, 2.6, 13.0, 1.2, 9.6, -5.4, 10.8);
                // 尻甲
                slab(s, IVORY, 1.2, 0.7, BACK, 0.7, -5.2, 5.0, -5.8, 5.4, -10.6, 0.7, -11.6);
                slab(s, VOID, 0.9, 0.2, BACK, 0, -5.2, 0.8, -5.2, 0.8, -11.0, 0, -11.4);
                slab(s, IVORY, 1.5, 0.8, side(0.05), -5.2, 20.2, -10.4, 20.2, -12.4, 15.0, -9.6, 10.0, -5.6, 13.6);
                slab(s, IVORY, 1.0, 0.5, side(0.09), -5.6, 14.2, -9.8, 11.4, -11.4, 6.2, -7.6, 8.0);
                rim(s, EYE, 0.20, side(0.06), 1.0, -5.4, 13.7, -9.7, 10.3, -12.2, 14.8);
                slab(s, IVORY, 0.9, 0.5, RUMP, 1.9, 19.8, 5.2, 19.6, 5.6, 14.6, 2.6, 9.6);
            });
            s.hull(VOID, p(-0.9, 16.2, 13.2), p(0.9, 16.2, 13.2), p(0, 18.2, 13.2), p(0, 13.4, 13.2), p(0, 16.0, 14.6));
        }

        @Override
        void lining(Sculpture s) {
            pad(s, FRAME, 11.6);
        }

        @Override
        void head(Sculpture s) {
            chanfron(s, IVORY, EYE);
            slab(s, VOID, 1.05, 0.1, BROW, -0.6, -4.9, 0.6, -4.9, 0.45, 5.4, 0, 6.4, -0.45, 5.4);
            s.both(() -> rim(s, EYE, 0.16, BROW, 0.9, 0.9, -4.6, 1.0, 0.4, 2.0, 2.0));
        }

        @Override
        void neck(Sculpture s) {
            s.box(FRAME, -2.05, -6, -5, 2.05, 6, -0.6);
            crinet(s, IVORY, EYE, 4, 0.6);
        }

        @Override
        void crest(Sculpture s) {
            ridge(s, IVORY, 4, 2.0);
        }

        @Override
        void leg(Sculpture s) {
            cuisse(s, IVORY, EYE);
        }
    }

    // ------------------------------------------------------------------ 覇権の狂王

    /** 黒い甲冑に金の縁。茨の棘と、王の長衣を裁った馬衣。 */
    private static class King extends Dress {
        @Override
        void trunk(Sculpture s) {
            s.both(() -> {
                drape(s, TATTER, 0.14, -5.4, 11.4, 9.8, 4.2, 6.0, 3.0, 5.2, 4.0, 6.4);
                drape(s, TATTER, 0.16, -11.6, -4.8, 15.0, 2.2, 4.0, 2.8);
                slab(s, CUIRASS, 1.7, 0.8, BREAST, 0.1, 18.0, 4.6, 19.4, 6.0, 15.4, 3.8, 11.6, 0.1, 8.6);
                // 花弁のように開く肩の板
                slab(s, OBSIDIAN, 1.9, 0.9, side(0.04), 12.6, 17.8, 8.6, 21.0, 4.8, 18.6, 5.8, 14.0, 9.6, 11.6, 12.6, 13.4);
                slab(s, OBSIDIAN, 1.3, 0.7, side(0.10), 12.0, 13.8, 6.2, 14.6, 6.8, 9.4, 9.0, 6.4, 11.4, 9.8);
                slab(s, OBSIDIAN, 0.9, 0.5, side(0.08), -5.0, 13.8, 4.8, 13.8, 3.6, 10.0, -0.2, 8.2, -4.0, 10.0);
                slab(s, OBSIDIAN, 1.2, 0.7, BACK, 0.2, -5.2, 5.2, -5.4, 5.6, -10.4, 0.2, -11.6);
                slab(s, OBSIDIAN, 1.8, 0.9, side(0.04), -5.0, 20.4, -10.0, 21.0, -12.0, 16.6, -9.4, 12.2, -5.4, 13.6);
                slab(s, OBSIDIAN, 1.2, 0.7, side(0.10), -5.4, 14.4, -10.8, 15.0, -10.6, 10.0, -8.0, 6.6, -5.4, 10.2);
                slab(s, OBSIDIAN, 1.0, 0.6, RUMP, 1.9, 20.0, 5.4, 20.0, 5.8, 15.0, 3.4, 10.0, 1.9, 12.4);
                rim(s, BRONZE, 0.28, BREAST, 1.2, 0, 9.2, 3.8, 12.0, 5.8, 15.4, 4.6, 19.0);
                rim(s, BRONZE, 0.26, side(0.04), 1.3, 12.2, 13.8, 9.6, 12.0, 6.0, 14.2, 5.0, 18.4, 8.6, 20.6);
                rim(s, BRONZE, 0.26, side(0.04), 1.2, -5.2, 14.0, -9.4, 12.6, -11.6, 16.6, -10.0, 20.6);
                // 茨
                spike(s, STEEL, 0.9, p(6.0, 18.6, 9.0), p(8.8, 25.4, 9.8));
                spike(s, STEEL, 0.8, p(6.2, 17.6, 7.0), p(9.8, 22.4, 5.4));
                spike(s, STEEL, 0.7, p(6.2, 15.2, 10.8), p(10.0, 17.0, 14.2));
                spike(s, STEEL, 0.9, p(5.6, 19.6, -7.6), p(8.2, 25.6, -10.4));
                spike(s, STEEL, 0.8, p(6.0, 17.0, -9.8), p(9.6, 20.0, -14.0));
            });
            s.hull(AURUM, p(-0.7, 15.6, 13.4), p(0.7, 15.6, 13.4), p(0, 17.6, 13.2), p(0, 12.4, 13.2), p(0, 15.4, 14.6));
            for (int i = 0; i < 3; i++) {
                spike(s, BRONZE, 0.8, p(0, 21.8, -5.8 - i * 2.1), p(0, 26.4 - i * 1.1, -7.0 - i * 2.9));
            }
        }

        @Override
        void lining(Sculpture s) {
            pad(s, SHROUD, 11.2);
        }

        @Override
        void head(Sculpture s) {
            chanfron(s, OBSIDIAN, BRONZE);
            // 額の王冠
            for (int i = -2; i <= 2; i++) {
                double x = i * 1.15;
                s.hull(BRONZE, p(x - 0.5, 11.4, -3.6), p(x + 0.5, 11.4, -3.6), p(x, 12.2, -3.6), p(x, 12.0, 0.4 - Math.abs(i) * 0.9),
                        p(x, 11.4, 0.6 - Math.abs(i) * 0.9));
            }
            s.box(BRONZE, -3.2, 11.3, -4.5, 3.2, 12.3, -3.5);
            s.hull(AURUM, p(-0.45, 11.5, 2.6), p(0.45, 11.5, 2.6), p(0, 11.5, 1.4), p(0, 11.5, 4.6), p(0, 12.3, 2.8));
        }

        @Override
        void neck(Sculpture s) {
            s.box(SHROUD, -2.05, -6, -5, 2.05, 6, 0.4);
            crinet(s, OBSIDIAN, BRONZE, 4, 0.8);
        }

        @Override
        void crest(Sculpture s) {
            ridge(s, BRONZE, 7, 2.2);
        }

        @Override
        void leg(Sculpture s) {
            cuisse(s, OBSIDIAN, BRONZE);
        }
    }

    // ------------------------------------------------------------------ 不帰の巡礼者

    /** 編んだ小札と黒い絹の馬衣。胸懸と尻懸に鈴を下げ、尻に笠の飾りを据える。 */
    private static class Pilgrim extends Dress {
        private static void bell(Sculpture s, double x, double y, double z, double size) {
            s.cone(BRASS, 6, p(x, y, z), 0.45 * size, p(x, y - 0.7 * size, z), 0.95 * size);
            s.cone(BRASS, 6, p(x, y - 0.7 * size, z), 0.95 * size, p(x, y - 2.1 * size, z), 1.25 * size);
        }

        /** 横に編んだ小札を縦に吊った板。 */
        private static void lamellae(Sculpture s, Surface on, double a0, double a1, double top, double bottom, int rows) {
            double step = (top - bottom) / rows;
            for (int i = 0; i < rows; i++) {
                double y = top - i * step;
                slab(s, WICKER, 0.9 + 0.12 * i, 0.3, on, a0, y, a1, y, a1, y - step - 0.25, a0, y - step - 0.25);
            }
        }

        @Override
        void trunk(Sculpture s) {
            s.both(() -> {
                drape(s, JADE, 0.04, -5.2, 5.2, 10.0, 4.2, 3.4, 4.6);
                drape(s, ROBE, 0.08, -5.2, 5.2, 10.0, 5.0, 4.2, 5.4);
                drape(s, ROBE, 0.10, -11.0, -5.0, 14.0, 3.6, 4.6);
                drape(s, ROBE, 0.08, 5.4, 12.2, 13.0, 5.6, 4.8);
                lamellae(s, BREAST, 0, 5.0, 17.6, 9.4, 4);
                lamellae(s, side(0.05), 5.4, 12.4, 19.4, 10.4, 4);
                lamellae(s, side(0.06), -4.8, 4.8, 13.4, 8.8, 2);
                lamellae(s, side(0.05), -10.8, -5.4, 20.0, 9.8, 4);
                lamellae(s, RUMP, 1.9, 5.2, 19.6, 12.0, 3);
                slab(s, WICKER, 1.0, 0.4, BACK, 0, -5.2, 5.0, -5.2, 5.2, -10.6, 0, -10.8);
                // 胸懸と尻懸
                rim(s, GILT, 0.34, side(0.05), 1.5, 5.2, 17.0, 9.0, 15.4, 12.4, 14.6);
                rim(s, GILT, 0.34, side(0.05), 1.5, -5.0, 17.2, -8.0, 15.4, -11.0, 14.4);
                bell(s, 2.6, 13.6, 13.9, 0.9);
                bell(s, 5.0, 14.0, 13.0, 0.8);
                bell(s, 7.0, 15.0, 9.2, 0.9);
                bell(s, 7.0, 15.0, -8.2, 0.9);
                bell(s, 6.6, 14.2, -10.6, 0.8);
                slab(s, JADE, 0.5, 0.1, side(0.07), -5.2, 9.4, 5.2, 9.2, 5.2, 8.2, -5.2, 8.2);
                rim(s, JADE, 0.30, side(0.05), 1.4, 5.6, 19.2, 5.6, 10.6, 12.2, 10.6);
                rim(s, JADE, 0.30, side(0.05), 1.4, -5.6, 19.8, -5.6, 10.0, -10.6, 10.0);
            });
            rim(s, GILT, 0.34, BREAST, 1.5, -5, 14.8, -2.6, 14.0, 0, 13.7, 2.6, 14.0, 5, 14.8);
            bell(s, 0, 13.5, 14.3, 1.15);
            // 尻の笠と、その上の珠
            s.cone(WICKER, 10, p(0, 21.6, -8.8), 4.4, p(0, 24.0, -8.8), 1.0);
            s.cone(GILT, 6, p(0, 23.6, -8.8), 1.1, p(0, 24.8, -8.8), 0.5);
            s.cone(JADE, 6, p(0, 24.6, -8.8), 0.8, p(0, 26.6, -8.8), 0);
        }

        @Override
        void lining(Sculpture s) {
            pad(s, ROBE, 11.2);
        }

        @Override
        void head(Sculpture s) {
            chanfron(s, WICKER, GILT);
            s.both(() -> rim(s, GILT, 0.2, BROW, 0.9, 0.3, 1.6, 1.8, 1.2, 2.9, -0.6));
            s.cone(GILT, 8, p(0, 11.4, -1.2), 1.2, p(0, 12.6, -1.2), 0.7);
            s.cone(JADE, 6, p(0, 12.3, -1.2), 0.6, p(0, 13.2, -1.2), 0.2);
        }

        @Override
        void neck(Sculpture s) {
            s.box(ROBE, -2.05, -6, -5, 2.05, 6, 1.0);
            crinet(s, WICKER, GILT, 6, 0.2);
        }

        @Override
        void crest(Sculpture s) {
            ridge(s, GILT, 5, 0.4);
        }

        @Override
        void leg(Sculpture s) {
            cuisse(s, WICKER, GILT);
        }
    }

    // ------------------------------------------------------------------ 追憶の近衛

    /** 王宮の馬鎧。唐草を彫った丸い板を真鍮で縁取り、赤い組紐を渡す。 */
    private static class Attendant extends Dress {
        @Override
        void trunk(Sculpture s) {
            s.both(() -> {
                drape(s, LAMELLAR, 0.10, -4.8, 4.8, 9.8, 6.0, 5.2, 6.0, 5.2);
                drape(s, PALL, 0.12, -11.4, -5.2, 10.8, 4.2, 5.4, 3.6);
                // 胸甲。山形に重ねる
                for (int i = 0; i < 3; i++) {
                    double y = 18.4 - i * 3.6;
                    slab(s, i == 0 ? ENGRAVED : PLATED, 1.5 - i * 0.25, 0.5, BREAST, 0.1, y - 1.6, 4.9, y, 5.6, y - 3.4, 0.1, y - 6.0);
                    rim(s, LATTEN, 0.24, BREAST, 1.3 - i * 0.2, 5.5, y - 3.4, 2.8, y - 4.8, 0, y - 6.0);
                }
                // 肩の丸い板
                slab(s, ENGRAVED, 2.0, 0.9, side(0.05), 12.6, 17.0, 10.6, 20.0, 7.0, 20.4, 4.8, 17.4, 5.4, 13.4, 8.6, 11.4, 11.8, 13.2);
                rim(s, LATTEN, 0.34, side(0.05), 1.0, 12.6, 17.0, 10.6, 20.0, 7.0, 20.4, 4.8, 17.4, 5.4, 13.4, 8.6, 11.4, 11.8, 13.2, 12.6, 17.0);
                slab(s, PLATED, 1.1, 0.5, side(0.08), 11.8, 12.6, 5.6, 12.6, 6.4, 9.4, 9.0, 8.2, 11.4, 9.4);
                // 脇甲
                slab(s, PLATED, 0.9, 0.5, side(0.05), -5.0, 13.8, 4.6, 13.8, 4.4, 10.0, -4.6, 10.0);
                rim(s, LATTEN, 0.22, side(0.06), 0.8, 4.6, 10.2, 0, 9.6, -4.8, 10.2);
                // 尻甲
                slab(s, PLATED, 1.1, 0.7, BACK, 0.3, -5.4, 5.2, -5.4, 5.4, -10.4, 0.3, -11.0);
                slab(s, ENGRAVED, 1.5, 0.8, side(0.05), -5.2, 19.6, -9.8, 20.0, -11.4, 16.0, -9.6, 12.2, -5.6, 12.8);
                rim(s, LATTEN, 0.30, side(0.05), 0.8, -5.2, 19.6, -9.8, 20.0, -11.4, 16.0, -9.6, 12.2, -5.6, 12.8, -5.2, 19.6);
                slab(s, PLATED, 1.0, 0.5, side(0.08), -5.4, 12.6, -10.4, 12.6, -9.4, 9.0, -6.0, 9.0);
                slab(s, PLATED, 0.9, 0.5, RUMP, 1.9, 19.6, 5.2, 19.6, 5.4, 14.0, 3.6, 10.2, 1.9, 12.0);
                // 肩から尻へ渡した組紐
                rim(s, PLAIT, 0.30, side(0.10), 1.9, 9.6, 12.2, 5.0, 9.4, 0, 8.4, -5.0, 9.6, -8.4, 12.8);
            });
            s.hull(LATTEN, p(-1.0, 16.4, 13.0), p(1.0, 16.4, 13.0), p(0, 18.6, 13.0), p(0, 12.8, 13.0), p(0, 15.8, 15.4));
        }

        @Override
        void lining(Sculpture s) {
            pad(s, LAMELLAR, 11.6);
        }

        @Override
        void head(Sculpture s) {
            chanfron(s, PLATED, LATTEN);
            s.hull(LATTEN, p(-0.9, 11.6, -3.4), p(0.9, 11.6, -3.4), p(0, 11.6, 0.6), p(0, 11.6, -5.0), p(0, 12.9, -2.6));
            s.both(() -> rim(s, LATTEN, 0.18, BROW, 0.9, 0.9, -4.6, 1.2, 0.4, 2.0, 2.0));
        }

        @Override
        void neck(Sculpture s) {
            s.box(MAIL, -2.05, -6, -5, 2.05, 6, -0.6);
            crinet(s, PLATED, LATTEN, 5, 0.4);
        }

        @Override
        void crest(Sculpture s) {
            ridge(s, PLATED, 5, 1.2);
        }

        @Override
        void leg(Sculpture s) {
            cuisse(s, ENGRAVED, LATTEN);
        }
    }

    // ------------------------------------------------------------------ 綻びの織女

    /** 節のある黒い殻。赤い裏地の裾と、縫い目の金糸。蜘蛛の脚は別の飾りにする。 */
    private static class Weaver extends Dress {
        /** 横腹へ回り込む殻の節。 */
        private static void segment(Sculpture s, double z0, double z1, double bottom, double swell) {
            double m = (z0 + z1) / 2;
            s.hull(CHITIN, p(0.1, 21.0, z0), p(0.1, 21.0, z1), p(0.1, 21.8 + swell, m), p(3.6, 21.0, z0), p(3.6, 21.0, z1),
                    p(3.8, 21.4 + swell, m), p(5.0, 19.6, z0), p(5.0, 19.6, z1), p(5.8 + swell, 19.4, m));
            s.hull(CHITIN, p(5.0, 20.0, z0), p(5.0, 20.0, z1), p(5.8 + swell, 19.6, m), p(5.0, 15.0, z0), p(5.0, 15.0, z1),
                    p(6.2 + swell, 15.4, m));
            s.hull(CHITIN, p(5.0, 15.4, z0), p(5.0, 15.4, z1), p(6.2 + swell, 15.2, m), p(5.2, bottom + 2, z0 - 0.3),
                    p(5.2, bottom + 2, z1 + 0.3), p(6.2, bottom, m));
        }

        @Override
        void trunk(Sculpture s) {
            s.both(() -> {
                drape(s, CRIMSON, 0.12, -5.0, 11.8, 12.6, 5.4, 4.2, 5.8, 4.6, 5.0, 6.4);
                drape(s, CRIMSON, 0.16, -11.4, -4.8, 13.0, 3.0, 2.2, 3.6);
                // 前の節。首の付け根は空ける
                for (int i = 0; i < 3; i++) {
                    double z = 11.6 - i * 2.4;
                    s.hull(CHITIN, p(5.0, 20.6, z), p(5.0, 20.6, z - 2.6), p(5.9, 19.0, z - 1.3), p(5.0, 14.6, z), p(5.0, 14.6, z - 2.6),
                            p(6.5, 15.4, z - 1.3));
                    s.hull(CHITIN, p(5.0, 15.0, z), p(5.0, 15.0, z - 2.6), p(6.5, 15.0, z - 1.3), p(5.2, 10.4, z), p(5.2, 10.4, z - 2.6),
                            p(6.0, 8.4, z - 1.3));
                }
                slab(s, CHITIN, 1.6, 0.9, BREAST, 0.1, 18.0, 4.4, 19.4, 5.8, 15.4, 4.2, 12.2, 0.1, 11.2);
                slab(s, CHITIN, 1.1, 0.7, BREAST, 0.1, 11.8, 4.2, 12.8, 3.6, 9.0, 0.1, 7.2);
                rim(s, THREAD, 0.20, BREAST, 1.3, 0, 11.3, 4.0, 12.4, 5.6, 15.4, 4.4, 19.0);
                slab(s, CHITIN, 0.9, 0.5, side(0.06), -5.0, 13.6, 4.6, 13.6, 4.0, 10.6, -0.2, 9.4, -4.4, 10.6);
                rim(s, THREAD, 0.18, side(0.06), 0.7, 4.4, 13.4, 3.9, 10.8, -0.2, 9.7, -4.3, 10.8, -4.8, 13.4);
                segment(s, -5.2, -7.4, 10.4, 0.7);
                segment(s, -7.2, -9.4, 9.6, 1.0);
                segment(s, -9.2, -11.2, 10.8, 0.5);
                slab(s, CHITIN, 0.9, 0.5, RUMP, 1.9, 19.8, 5.0, 19.8, 5.4, 14.4, 2.8, 10.6);
                // 赤い花
                for (int i = 0; i < 5; i++) {
                    double a = Math.toRadians(i * 72 + 18);
                    s.hull(PETAL, p(6.9, 17.2, 9.0), p(7.3, 17.2 + Math.sin(a) * 1.5 - Math.cos(a) * 0.7, 9.0 + Math.cos(a) * 1.5 + Math.sin(a) * 0.7),
                            p(7.3, 17.2 + Math.sin(a) * 1.5 + Math.cos(a) * 0.7, 9.0 + Math.cos(a) * 1.5 - Math.sin(a) * 0.7),
                            p(7.7, 17.2 + Math.sin(a) * 2.3, 9.0 + Math.cos(a) * 2.3), p(6.6, 17.2 + Math.sin(a) * 1.4, 9.0 + Math.cos(a) * 1.4));
                }
                s.cone(THREAD, 5, p(6.6, 17.2, 9.0), 0.6, p(7.8, 17.2, 9.0), 0.3);
            });
            s.hull(RUBY, p(-0.8, 15.6, 13.3), p(0.8, 15.6, 13.3), p(0, 17.2, 13.3), p(0, 13.6, 13.3), p(0, 15.4, 14.8));
        }

        @Override
        void lining(Sculpture s) {
            pad(s, COURT, 11.2);
        }

        @Override
        void head(Sculpture s) {
            chanfron(s, CHITIN, THREAD);
            // 額に並ぶ、蜘蛛の赤い目
            s.both(() -> {
                for (double[] eye : new double[][] {{0.7, 0.4, 0.55}, {1.7, -0.4, 0.42}, {0.8, -1.6, 0.36}, {1.9, -2.0, 0.3}}) {
                    s.cone(RUBY, 6, p(eye[0], 11.3, eye[1]), eye[2], p(eye[0], 12.3, eye[1]), eye[2] * 0.5);
                }
            });
            rim(s, THREAD, 0.16, BROW, 0.8, 0, 1.6, 0, 6.4);
        }

        @Override
        void neck(Sculpture s) {
            s.box(CRIMSON, -2.05, -6, -5, 2.05, 6, 0.6);
            crinet(s, CHITIN, THREAD, 5, 0.3);
        }

        @Override
        void crest(Sculpture s) {
            ridge(s, CHITIN, 8, 1.0);
        }

        @Override
        void leg(Sculpture s) {
            cuisse(s, CHITIN, THREAD);
        }
    }
}
