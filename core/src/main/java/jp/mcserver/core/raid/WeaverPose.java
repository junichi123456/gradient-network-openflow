package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.PilgrimPose.placed;
import static jp.mcserver.core.raid.PilgrimPose.turned;
import static jp.mcserver.core.raid.PilgrimPose.v;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 綻びの織女の姿勢（`raid_species.md` §5）。
 *
 * <p>糸に吊られて浮くため、足は無い。<b>手と針の先の置き場所</b>で姿勢を書き、関節は解いて求める。
 * 手も針も体に付いて回る（体ごと逆さになっても、同じ書き方のまま使える）。
 *
 * <p>長さは<b>1ブロック16単位</b>。旗布の裾の先が 0、+Y が上、+Z が正面、+X が個体の左である。
 */
final class WeaverPose {

    // ------------------------------------------------------------ 体の寸法（単位）

    static final Vec3 BODY = v(0, 42, 0);
    /** 頭の中心。顎の先は 3.6 下、髪の頂は 3.6 上。 */
    static final Vec3 HEAD = v(0, 55.9, 0.9);
    static final Vec3 SHOULDER = v(5.0, 47.0, -0.2);
    static final double UPPER_ARM = 9.2;
    /** 肘から手のひらの中ほどまで。 */
    static final double FOREARM = 10.2;
    /** 右手は頬に当て、左手は裾の前に添える。人だったころの癖である。 */
    static final Vec3 RIGHT_HAND = v(-4.3, 50.4, 4.9);
    static final Vec3 LEFT_HAND = v(4.2, 31.6, 7.4);
    /** 背負った織り枠の、輪の中心。 */
    static final Vec3 FRAME = v(0, 55, -8.5);
    static final Vec3 BANNER = v(0, 34, 0);

    /**
     * 背の腕1本。立ち姿での付け根・肘・先。
     *
     * <p>繕い続けるうちに継ぎ足した腕なので、長さも曲がり方もそろっていない。
     */
    record Limb(String name, Vec3 root, Vec3 elbow, Vec3 tip) {
        double upper() {
            return elbow.minus(root).length();
        }

        double lower() {
            return tip.minus(elbow).length();
        }
    }

    /** 上の段の右から、{@code raid_species.md} §5 の番号とは別に、置き場所の順で並べる。 */
    static final Limb[] LIMBS = {
            new Limb("第一腕", v(-2.2, 46.5, -5.6), v(-19.5, 61.5, -8.5), v(-35.0, 38.0, 3.0)),
            new Limb("第二腕", v(-2.4, 39.6, -5.0), v(-17.5, 33.5, -4.5), v(-21.5, 4.0, 7.0)),
            new Limb("第三腕", v(2.8, 43.0, -5.6), v(24.5, 50.0, -7.0), v(33.5, 24.5, 6.5)),
            new Limb("第四腕", v(-2.8, 43.0, -5.6), v(-23.5, 47.0, -5.5), v(-29.5, 20.5, 9.0)),
            new Limb("第五腕", v(2.4, 39.6, -5.0), v(18.5, 36.0, -5.5), v(23.0, 7.5, 7.5)),
            new Limb("第六腕", v(2.2, 46.5, -5.6), v(16.5, 64.5, -7.5), v(29.5, 45.0, 9.5))};

    // ------------------------------------------------------------ 姿勢

    /** 裾の先の、床からの高さ。 */
    double hover = WeaverDefinition.HOVER * 16;
    double rise;
    double sway;
    /** 体の前傾・ひねり・横の傾き（度）。 */
    double lean;
    double twist;
    double roll;
    /** 頭のうつむき・向き・かしげ（度）。右手のある側へ、わずかに傾ける。 */
    double nod = 9;
    double glance = 4;
    double tilt = 5;
    Vec3 right = RIGHT_HAND;
    Vec3 left = LEFT_HAND;
    /** 背の腕の先の、立ち姿からのずれ。 */
    final Vec3[] tips = {Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO};
    /** 織り枠の横の揺れ（度）。 */
    double frame;
    /** 旗布の揺れ（度）。正で裾が前へ出る。黒・赤・白の順。 */
    final double[] swing = new double[3];
    final double[] drift = new double[3];

    // ------------------------------------------------------------ 解く

    /** 部位ごとの姿勢（世界座標、単位）。 */
    Map<String, Skeleton.Mat4> solve() {
        Skeleton.Mat4 body = placed(turned(lean, twist, roll), BODY.plus(v(sway, rise + hover, 0)));
        Map<String, Skeleton.Mat4> still = new LinkedHashMap<>();
        still.put("胴", placed(new Skeleton.Mat4(), BODY));
        still.put("頭", placed(turned(nod, glance, tilt), HEAD));
        still.put("織り枠", placed(turned(0, 0, frame), FRAME));
        limb(still, "右腕", "右前腕", v(-SHOULDER.x(), SHOULDER.y(), SHOULDER.z()), right, UPPER_ARM, FOREARM,
                v(-0.55, -1, -0.05), v(-0.25, 0, -1));
        limb(still, "左腕", "左前腕", SHOULDER, left, UPPER_ARM, FOREARM, v(0.8, -0.2, -0.75), v(-1, 0.1, 0.35));
        for (int i = 0; i < LIMBS.length; i++) {
            Limb limb = LIMBS[i];
            limb(still, limb.name(), limb.name() + "先", limb.root(), limb.tip().plus(tips[i]), limb.upper(),
                    limb.lower(), limb.elbow().minus(limb.root()), null);
        }
        for (int i = 0; i < 3; i++) {
            still.put(BANNERS[i], placed(turned(-swing[i], 0, drift[i]), BANNER));
        }
        Map<String, Skeleton.Mat4> parts = new LinkedHashMap<>();
        Skeleton.Mat4 back = placed(new Skeleton.Mat4(), BODY.times(-1));
        still.forEach((name, at) -> parts.put(name, new Skeleton.Mat4(body).mul(back).mul(at)));
        return parts;
    }

    static final String[] BANNERS = {"黒旗", "赤旗", "白旗"};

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
