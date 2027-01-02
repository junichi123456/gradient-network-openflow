package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.PilgrimPose.placed;
import static jp.mcserver.core.raid.PilgrimPose.turned;
import static jp.mcserver.core.raid.PilgrimPose.v;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 綻びの織女の姿勢（`raid_species.md` §5）。
 *
 * <p>本人の両足と、背から伸びる蜘蛛の脚8本で立つ。<b>手と脚の先の置き場所</b>で姿勢を書き、関節は解いて求める。
 * 手は体に付いて回るが、蜘蛛の脚の先は床に置いたままなので、体が揺れても滑らない。
 *
 * <p>長さは<b>1ブロック16単位</b>。床が 0、+Y が上、+Z が正面、+X が個体の左である。
 */
final class WeaverPose {

    // ------------------------------------------------------------ 体の寸法（単位）

    static final Vec3 BODY = v(0, 42, 0);
    /** 頭の中心。 */
    static final Vec3 HEAD = v(0, 54.4, 0.9);
    static final Vec3 SHOULDER = v(4.7, 47.0, -0.2);
    static final double UPPER_ARM = 9.2;
    /** 肘から手のひらの中ほどまで。 */
    static final double FOREARM = 10.2;
    /** 右手は頬に添え、左手は腿の上に置く。人だったころの癖である。 */
    static final Vec3 RIGHT_HAND = v(-3.7, 49.5, 5.0);
    static final Vec3 LEFT_HAND = v(3.4, 30.8, 6.6);
    /** 蜘蛛の胴の中心と、金の衣の付け根。 */
    static final Vec3 ABDOMEN = v(0, 37, -7.6);
    static final Vec3 GOLD = v(0, 40, -8.5);
    static final Vec3 GOWN = v(0, 34, 0);
    /** 膝。右足を半歩前へ出す。 */
    static final Vec3 RIGHT_KNEE = v(-1.9, 17.0, 1.3);
    static final Vec3 LEFT_KNEE = v(1.8, 17.0, 0.3);

    /** 蜘蛛の脚1本。立ち姿での付け根・膝・先。 */
    record Limb(String name, Vec3 root, Vec3 elbow, Vec3 tip) {
        double upper() {
            return elbow.minus(root).length();
        }

        double lower() {
            return tip.minus(elbow).length();
        }

        /** 床に着かず、宙で探る前の1対か。 */
        boolean raised() {
            return tip.y() > 1;
        }
    }

    /** 前から後ろへ、右と左を交互に並べる。長さはわずかに不揃いである。 */
    static final Limb[] LIMBS = {
            new Limb("第一脚", v(-2.8, 40.5, -7.0), v(-18.5, 52.5, -9.5), v(-32.0, 25.0, 6.0)),
            new Limb("第二脚", v(2.8, 40.5, -7.0), v(20.5, 54.5, -9.0), v(33.0, 29.0, 7.0)),
            new Limb("第三脚", v(-4.2, 38.5, -6.5), v(-22.5, 43.0, -3.0), v(-31.0, 0.0, 12.0)),
            new Limb("第四脚", v(4.2, 38.5, -6.5), v(23.5, 42.0, -2.5), v(32.0, 0.0, 12.5)),
            new Limb("第五脚", v(-4.6, 36.0, -7.5), v(-19.0, 34.5, -7.0), v(-25.5, 0.0, 0.5)),
            new Limb("第六脚", v(4.6, 36.0, -7.5), v(18.0, 35.5, -7.0), v(25.0, 0.0, -0.5)),
            new Limb("第七脚", v(-3.6, 34.5, -9.5), v(-13.0, 31.5, -20.0), v(-18.0, 0.0, -21.0)),
            new Limb("第八脚", v(3.6, 34.5, -9.5), v(14.0, 32.0, -20.0), v(19.5, 0.0, -20.0))};

    // ------------------------------------------------------------ 姿勢

    double rise;
    double sway;
    /** 体の前傾・ひねり・横の傾き（度）。 */
    double lean;
    double twist;
    double roll;
    /** 頭のうつむき・向き・かしげ（度）。右手のある側へ傾ける。 */
    double nod = 7;
    double glance = 5;
    double tilt = 9;
    Vec3 right = RIGHT_HAND;
    Vec3 left = LEFT_HAND;
    /** 蜘蛛の脚の先の、立ち姿からのずれ。 */
    final Vec3[] tips = new Vec3[LIMBS.length];
    /** 金の衣の揺れ（度）。正で前へ倒れる。右・左・内の順。 */
    final double[] wave = new double[3];
    final double[] veer = new double[3];
    /** ドレスと、右・左の打掛の裾の揺れ（度）。正で裾が前へ出る。 */
    double gown;
    final double[] swing = new double[2];
    final double[] drift = new double[2];
    /** 右・左の膝から下の曲げ（度）。正で爪先が後ろへ引く。 */
    final double[] knee = new double[2];

    {
        java.util.Arrays.fill(tips, Vec3.ZERO);
    }

    /** 2つの姿勢のあいだ。{@code t} が 0 なら a、1 なら b。 */
    static WeaverPose mix(WeaverPose a, WeaverPose b, double t) {
        WeaverPose pose = new WeaverPose();
        pose.rise = mix(a.rise, b.rise, t);
        pose.sway = mix(a.sway, b.sway, t);
        pose.lean = mix(a.lean, b.lean, t);
        pose.twist = mix(a.twist, b.twist, t);
        pose.roll = mix(a.roll, b.roll, t);
        pose.nod = mix(a.nod, b.nod, t);
        pose.glance = mix(a.glance, b.glance, t);
        pose.tilt = mix(a.tilt, b.tilt, t);
        pose.gown = mix(a.gown, b.gown, t);
        pose.right = a.right.lerp(b.right, t);
        pose.left = a.left.lerp(b.left, t);
        for (int i = 0; i < LIMBS.length; i++) {
            pose.tips[i] = a.tips[i].lerp(b.tips[i], t);
        }
        for (int i = 0; i < 3; i++) {
            pose.wave[i] = mix(a.wave[i], b.wave[i], t);
            pose.veer[i] = mix(a.veer[i], b.veer[i], t);
        }
        for (int i = 0; i < 2; i++) {
            pose.swing[i] = mix(a.swing[i], b.swing[i], t);
            pose.drift[i] = mix(a.drift[i], b.drift[i], t);
            pose.knee[i] = mix(a.knee[i], b.knee[i], t);
        }
        return pose;
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** 左右を入れ替えた姿勢。 */
    WeaverPose mirrored() {
        WeaverPose pose = mix(this, this, 0);
        pose.sway = -sway;
        pose.twist = -twist;
        pose.roll = -roll;
        pose.glance = -glance;
        pose.tilt = -tilt;
        pose.right = flip(left);
        pose.left = flip(right);
        for (int i = 0; i < LIMBS.length; i++) {
            pose.tips[i] = flip(tips[i ^ 1]);
        }
        for (int i = 0; i < 3; i++) {
            int other = i < 2 ? 1 - i : i;
            pose.wave[i] = wave[other];
            pose.veer[i] = -veer[other];
        }
        for (int i = 0; i < 2; i++) {
            pose.swing[i] = swing[1 - i];
            pose.drift[i] = -drift[1 - i];
            pose.knee[i] = knee[1 - i];
        }
        return pose;
    }

    private static Vec3 flip(Vec3 v) {
        return v(-v.x(), v.y(), v.z());
    }

    // ------------------------------------------------------------ 解く

    static final String[] GOLDS = {"金衣右", "金衣左", "金衣内"};
    static final String[] TRAINS = {"裾右", "裾左"};

    /** 部位ごとの姿勢（世界座標、単位）。 */
    Map<String, Skeleton.Mat4> solve() {
        Skeleton.Mat4 body = placed(turned(lean, twist, roll), BODY.plus(v(sway, rise, 0)));
        Map<String, Skeleton.Mat4> still = new LinkedHashMap<>();
        still.put("胴", placed(new Skeleton.Mat4(), BODY));
        still.put("頭", placed(turned(nod, glance, tilt), HEAD));
        still.put("蜘蛛の胴", placed(new Skeleton.Mat4(), ABDOMEN));
        limb(still, "右腕", "右前腕", v(-SHOULDER.x(), SHOULDER.y(), SHOULDER.z()), right, UPPER_ARM, FOREARM,
                v(-0.55, -1, -0.05), v(-0.25, 0, -1));
        limb(still, "左腕", "左前腕", SHOULDER, left, UPPER_ARM, FOREARM, v(0.8, -0.2, -0.75), v(-1, 0.1, 0.35));
        Skeleton.Mat4 skirt = placed(turned(-gown, 0, 0), GOWN);
        still.put("ドレス", skirt);
        for (int i = 0; i < 2; i++) {
            Vec3 at = PilgrimPose.point(skirt, (i == 0 ? RIGHT_KNEE : LEFT_KNEE).minus(GOWN));
            still.put(i == 0 ? "右足" : "左足", placed(turned(knee[i] - gown, 0, 0), at));
            still.put(TRAINS[i], placed(turned(-swing[i], 0, drift[i]), GOWN));
        }
        for (int i = 0; i < 3; i++) {
            still.put(GOLDS[i], placed(turned(wave[i], 0, veer[i]), GOLD));
        }
        Map<String, Skeleton.Mat4> parts = new LinkedHashMap<>();
        Skeleton.Mat4 back = placed(new Skeleton.Mat4(), BODY.times(-1));
        still.forEach((name, at) -> parts.put(name, new Skeleton.Mat4(body).mul(back).mul(at)));
        // 蜘蛛の脚だけは、付け根が体に、先が床に付く
        Skeleton.Mat4 whole = new Skeleton.Mat4(body).mul(back);
        for (int i = 0; i < LIMBS.length; i++) {
            Limb limb = LIMBS[i];
            Vec3 root = PilgrimPose.point(whole, limb.root());
            Vec3 pole = PilgrimPose.point(whole, limb.elbow()).minus(root);
            limb(parts, limb.name(), limb.name() + "先", root, limb.tip().plus(tips[i]), limb.upper(), limb.lower(),
                    pole, null);
        }
        return parts;
    }

    /**
     * 付け根から先までの2節を解く。
     *
     * @param pole  肘を出す向き
     * @param front 先の節の正面。null なら、+X が曲がりの外側を向くように両方の節をそろえる
     */
    private static void limb(Map<String, Skeleton.Mat4> parts, String upper, String lower, Vec3 from, Vec3 to,
                             double a, double b, Vec3 pole, Vec3 front) {
        Vec3 line = to.minus(from);
        double distance = Math.max(Math.abs(a - b) + 0.05, Math.min((a + b) * 0.998, line.length()));
        Vec3 axis = line.unit();
        to = from.plus(axis.times(distance));
        double along = (a * a - b * b + distance * distance) / (2 * distance);
        double off = Math.sqrt(Math.max(0, a * a - along * along));
        Vec3 middle = from.plus(axis.times(along)).plus(pole.perpendicularTo(axis, v(0, 1, 0)).times(off));
        Vec3 high = from.minus(middle).unit();
        Vec3 low = middle.minus(to).unit();
        Vec3 plane = low.cross(high);
        plane = plane.length() < 1e-6 ? v(0, 0, 1) : plane.unit();
        Vec3 z = (front == null ? plane : v(0, 0, 1)).perpendicularTo(high, v(0, 1, 0));
        parts.put(upper, Skeleton.Mat4.of(high.cross(z), high, z, from));
        Vec3 w = (front == null ? plane : front).perpendicularTo(low, z);
        parts.put(lower, Skeleton.Mat4.of(low.cross(w), low, w, middle));
    }
}
