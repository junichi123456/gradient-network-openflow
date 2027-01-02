package jp.mcserver.core.mob;

import static jp.mcserver.core.mob.PixelModel.Finish.CHITIN;
import static jp.mcserver.core.mob.PixelModel.Finish.FUR;
import static jp.mcserver.core.mob.PixelModel.Finish.GLOW;
import static jp.mcserver.core.mob.PixelModel.Finish.MOUTH;
import static jp.mcserver.core.mob.PixelModel.Finish.MUSCLE;
import static jp.mcserver.core.mob.PixelModel.Finish.PLATE;
import static jp.mcserver.core.mob.PixelModel.Finish.STRIPE;
import static jp.mcserver.core.mob.PixelModel.Finish.THIGH;
import static jp.mcserver.core.mob.PixelModel.Finish.TOOTH;
import static jp.mcserver.core.mob.PixelModel.Finish.WING;

import jp.mcserver.core.mob.GuardBeeBody.Part;

/** 番蜂の部位の形（`minecraft_server_spec.md` §1.5）。左の部位として書き、右は裏返して使う。 */
final class GuardBeeSculpture {

    private GuardBeeSculpture() {
    }

    static PixelModel of(Part part) {
        PixelModel m = new PixelModel(part.name().endsWith("RIGHT") ? -1 : 1);
        switch (part) {
            case TORSO -> torso(m);
            case HEAD -> {
                head(m);
                m.scale(0.87);
            }
            case JAW -> {
                jaw(m);
                m.scale(0.87);
            }
            case ANTENNAE -> antennae(m);
            case ARM_LEFT, ARM_RIGHT -> arm(m);
            case FOREARM_LEFT, FOREARM_RIGHT -> forearm(m);
            case THIGH_LEFT, THIGH_RIGHT -> thigh(m);
            case SHIN_LEFT, SHIN_RIGHT -> shin(m);
            case ABDOMEN -> abdomen(m);
            case WING_LEFT, WING_RIGHT -> m.sheet(WING, 9.5, 1, 0, 20, 7, 0, 0, 0);
            case HINDWING_LEFT, HINDWING_RIGHT -> m.sheet(WING, 6.5, 0, 0, 14, 5, 0, 0, 0);
        }
        return m;
    }

    private static void torso(PixelModel m) {
        m.box(CHITIN, 0, -0.4, -0.2, 6.6, 3, 4.6)
                .box(PLATE, 0, -0.6, 1.9, 3, 3.4, 1.6, 14, 0, 0)
                .box(MUSCLE, 0, 3, 0, 6, 4.4, 4.4)
                .box(MUSCLE, 0, 6.4, 0.3, 8.6, 4, 5.4)
                .box(MUSCLE, 0, 9.4, 0.4, 11.4, 4.4, 6.4);
        // 胸の上から背中までを覆う、ひとかたまりの毛。前は胸の中央へ向けて下がる
        m.box(FUR, 0, 13, -1, 12.6, 5.6, 9.2)
                .box(FUR, 0, 15.6, -1.8, 10, 4, 8, -8, 0, 0)
                .box(FUR, 0, 17.2, -2, 6.4, 2.6, 5.6, -12, 0, 0)
                .pair(FUR, 4.7, 14, 0.2, 4.8, 6, 8, 0, 0, -24)
                .box(FUR, 0, 13, 3.4, 9, 5, 3.6, 10, 0, 0)
                .box(FUR, 0, 8.8, -2.9, 9.4, 7, 4, 7, 0, 0)
                .box(FUR, 0, 5, -2.7, 6.2, 4.4, 3, 10, 0, 0);
        m.sheet(FUR, 0, 9.8, 4.9, 6, 4.4, -6, 0, 0)
                .pair(FUR, 4, 10.6, 4.6, 5, 4, 0, -4, 18, 16)
                .pair(FUR, 6.5, 9.4, -0.4, 8, 4, 0, 0, 90, 0)
                .sheet(FUR, 0, 5, -5.2, 9, 5, 12, 0, 0)
                .sheet(FUR, 0, 2.2, -4.4, 6, 4, 14, 0, 0);
        // 逆立った毛。上向きに裏返して置く
        m.sheet(FUR, 0, 18.9, -3, 6.6, 3.4, 150, 0, 0)
                .sheet(FUR, 0, 18, 0.6, 8, 3, 174, 0, 0)
                .sheet(FUR, 0, 16.6, -6.2, 9.4, 4, 132, 0, 0)
                .pair(FUR, 6, 17.2, -1, 8, 3.4, 0, 180, 90, -30);
    }

    private static void head(PixelModel m) {
        m.box(CHITIN, 0, 1.6, 1.2, 5.6, 6, 6)
                .pair(FUR, 3.4, 0.4, 0.2, 2.4, 7.6, 5, 0, 0, 6)
                .box(FUR, 0, 4.4, -0.8, 7, 2.6, 4);
        // 額から鼻先まで続く、つるりとした面
        m.box(PLATE, 0, 3.4, 3.8, 5.2, 4.6, 2, -24, 0, 0)
                .box(PLATE, 0, 1.3, 5, 4.2, 3, 2, -8, 0, 0)
                .box(PLATE, 0, 5, 1.6, 4.4, 1.2, 4.4, -4, 0, 0)
                .pair(PLATE, 2.5, 3.9, 4.4, 1.2, 2.2, 1.2, -20, 0, -16)
                .pair(PLATE, 2.7, 0.6, 3.5, 0.9, 4.2, 4, 0, -10, 6);
        m.pair(GLOW, 2.35, 1.5, 5.5, 1, 0.6, 1, 0, 0, 20);
        m.box(MOUTH, 0, -0.7, 3.4, 3.8, 1.4, 4)
                .pair(TOOTH, 1.5, -1.6, 5.3, 0.7, 2.4, 0.7, 6, 0, 0)
                .pair(TOOTH, 0.5, -1.2, 5.5, 0.5, 1.3, 0.5, 0, 0, 0)
                .pair(TOOTH, 1.8, -1.2, 3.8, 0.5, 1.2, 0.5, 0, 0, 0);
    }

    private static void jaw(PixelModel m) {
        m.box(CHITIN, 0, -1.5, 1.6, 4.2, 1.4, 4.6)
                .box(PLATE, 0, -1.9, 3.8, 2.6, 1.6, 1.6, 20, 0, 0)
                .pair(CHITIN, 2, -0.7, 0.9, 0.8, 2.2, 2.6, 14, 0, 0)
                .box(MOUTH, 0, -0.7, 1.7, 3, 0.4, 3.8)
                .pair(TOOTH, 1.4, -0.1, 3.5, 0.6, 1.8, 0.6, -6, 0, 0)
                .pair(TOOTH, 0.5, -0.4, 3.8, 0.5, 1.1, 0.5, 0, 0, 0);
        m.sheet(FUR, 0, -3.4, 0, 4, 3, 6, 0, 0);
    }

    private static void antennae(PixelModel m) {
        for (int s = -1; s <= 1; s += 2) {
            m.rod(CHITIN, 1, s * 1.5, -0.6, 0, s * 2.1, 2.2, 0.1);
            m.rod(CHITIN, 0.6, s * 2.1, 2, 0.1, s * 2.5, 4, -0.3);
            m.rod(CHITIN, 0.9, s * 2.5, 3.8, -0.2, s * 3.6, 6.2, -1.9);
            m.rod(CHITIN, 0.7, s * 3.6, 6, -1.8, s * 5, 8, -4.1);
            m.rod(CHITIN, 0.5, s * 5, 7.8, -4, s * 6.4, 9.1, -6.4);
        }
    }

    private static void arm(PixelModel m) {
        m.box(FUR, 0.8, 0, 0, 6.6, 5.4, 7.2, 0, 0, 16)
                .box(FUR, 1, 1.8, 0, 4.8, 4.6, 5.8, 0, 0, 36)
                .box(MUSCLE, 1, -5, 0, 4, 6.4, 4.4)
                .box(MUSCLE, 2, -5, 0.4, 3, 3.8, 3.8);
        m.sheet(FUR, 4.3, -2.6, 0, 7, 3.4, 0, 90, 12)
                .sheet(FUR, 1.2, -3, 3.5, 6.2, 3.4, -6, 0, 8)
                .sheet(FUR, 1.2, -3, -3.5, 6.2, 3.4, 6, 0, 8)
                .sheet(FUR, 4.4, 3.2, 0, 6.4, 3, 180, 90, -42);
    }

    private static void forearm(PixelModel m) {
        // 肘の毛
        m.box(FUR, 0.3, -0.6, -0.3, 5.6, 3, 5.8)
                .sheet(FUR, 3.3, 1.6, -0.2, 5.8, 3, 180, 90, -30)
                .sheet(FUR, 0.4, 1.4, -3.6, 5.8, 3, 148, 0, 0)
                .sheet(FUR, 0.3, -2.9, 2.7, 5.6, 2.6, -6, 0, 0)
                .sheet(FUR, 0.3, -2.9, -3.3, 5.6, 2.6, 6, 0, 0)
                .sheet(FUR, 3.2, -2.9, -0.3, 5.8, 2.6, 0, 90, 8);
        m.box(CHITIN, 0.2, -4.6, 0, 4.4, 6, 4.8)
                .box(PLATE, 1.5, -5, -0.2, 3, 7, 4, 0, 0, -6)
                .box(PLATE, 0.3, -4.4, 2.2, 3, 5.4, 1.4, 8, 0, 0);
        // 外へ反った棘
        m.limb(CHITIN, 1.5, 0.7, new double[] {2.4, -6.6, -0.6}, new double[] {4.5, -5, -1},
                        new double[] {5.1, -2.4, -1.2})
                .limb(CHITIN, 1, 0.6, new double[] {2, -8.2, -0.6}, new double[] {3.8, -7.9, -0.8},
                        new double[] {4.5, -6.6, -0.9});
        m.box(CHITIN, 0.1, -8.6, 0, 3.6, 2.2, 3.8)
                .box(PLATE, 0.3, -10.4, 0, 3.2, 2.6, 4.4, 0, 0, 4);
        for (int i = 0; i < 3; i++) {
            double z = (i - 1) * 1.6;
            double drop = i == 1 ? 0.5 : 0;
            m.rod(CHITIN, 1.2, 0.8, -11.4, z, 1.2, -13.6 - drop, z * 1.15);
            m.rod(PLATE, 0.8, 1.2, -13.4 - drop, z * 1.15, -0.4, -15.8 - drop, z * 1.2);
        }
        m.rod(CHITIN, 1.1, -0.8, -10.6, 1.4, -2.2, -12.4, 2);
        m.rod(PLATE, 0.7, -2.2, -12.2, 2, -1.8, -14, 2.2);
    }

    private static void thigh(PixelModel m) {
        m.box(THIGH, 0.5, -3.2, 0.1, 5.4, 7.6, 6.2, 0, 0, 3)
                .box(THIGH, 0.3, -0.6, -0.2, 4.6, 4.6, 5.4, 0, 0, 10)
                .box(CHITIN, -1.9, -2.6, 0, 1.6, 6, 4.4);
        m.sheet(THIGH, 0.6, -7.6, 3.2, 5.4, 3, -4, 0, 0)
                .sheet(THIGH, 0.6, -7.6, -3, 5.4, 3, 4, 0, 0)
                .sheet(THIGH, 3.3, -7.2, 0.1, 6, 3, 0, 90, 4)
                .sheet(THIGH, 3.2, 1.6, 0, 5, 2.6, 180, 90, -20);
    }

    private static void shin(PixelModel m) {
        m.box(PLATE, 0, -0.2, 0.5, 4.2, 3.6, 4.4, -12, 0, 0)
                .box(PLATE, 0, -0.9, 2.7, 1.2, 1.2, 1.6, -30, 0, 0);
        m.rod(CHITIN, 3.2, 0, -1, 0, 0, -4.4, -3.4)
                .rod(PLATE, 2, 0.5, -0.8, 1, 0.5, -4, -2.2)
                .box(PLATE, 0, -4.6, -3.4, 3.4, 2.4, 3)
                .limb(CHITIN, 1.1, 0.6, new double[] {0, -4.2, -4.6}, new double[] {0.4, -3.2, -6.2},
                        new double[] {0.5, -1.8, -6.8})
                .rod(CHITIN, 2.6, 0, -4.6, -3.4, 0, -9.4, -2)
                .box(PLATE, 0, -7.6, -1.4, 2, 3.4, 1.6, 16, 0, 0);
        m.box(CHITIN, 0, -9.7, -1, 3.6, 1.6, 3.4);
        for (int i = -1; i <= 1; i++) {
            m.rod(CHITIN, 1.3, i * 1.1, -9.6, 0.4, i * 2, -9.9, 3);
            m.rod(PLATE, 0.8, i * 2, -9.6, 2.9, i * 2.3, -10.4, 4.8);
        }
        m.rod(PLATE, 0.8, 0, -9.7, -2.4, 0, -10.4, -4.2);
    }

    private static void abdomen(PixelModel m) {
        m.box(CHITIN, 0, -0.6, 0, 4, 2.4, 4)
                .box(STRIPE, 0, -2.6, -0.2, 6.2, 3, 6)
                .box(STRIPE, 0, -5.6, -0.4, 7.8, 3.6, 7.6)
                .box(STRIPE, 0, -9, -0.4, 8, 3.8, 7.8)
                .box(STRIPE, 0, -12.2, -0.1, 6.8, 3.2, 6.6)
                .box(STRIPE, 0, -14.8, 0.3, 4.8, 2.6, 4.6)
                .box(CHITIN, 0, -16.6, 0.6, 2.6, 1.6, 2.6);
        m.rod(CHITIN, 1.3, 0, -17, 0.6, 0, -19.2, 1).rod(CHITIN, 0.7, 0, -19, 1, 0, -21.4, 1.8);
    }
}
