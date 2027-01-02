package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * 不帰の巡礼者の姿勢（`raid_species.md` §4）。
 *
 * <p>騎士や狂王と違い、体のほとんどが布で隠れる。そのため関節の角度ではなく、
 * <b>手足の置き場所と、布・鈴の揺れ</b>で姿勢を書き、部位の置き場所をまとめて解く。
 *
 * <p>長さは<b>1ブロック16単位</b>、足元が原点。+Y が上、+Z が正面、+X が個体の左である。
 */
final class PilgrimPose {

    // ------------------------------------------------------------ 体の寸法（単位）

    static final Vec3 BODY = v(0, 33, 0);
    static final Vec3 NECK = v(0, 43.35, 0.55);
    static final Vec3 HAT = v(0, 43.35, 0.2);
    static final Vec3 SHOULDER = v(5.8, 37.6, 0);
    static final double UPPER_ARM = 7.6;
    static final double FOREARM = 7.8;
    static final Vec3 HIP = v(2.0, 25.6, 0);
    static final double THIGH = 12.4;
    /** 立ち姿での、杖を握る右手と、下ろした左手。 */
    static final Vec3 RIGHT_HAND = v(-10.8, 36.3, 8.4);
    static final Vec3 LEFT_HAND = v(9.2, 27.2, 2.4);
    static final Vec3 SKIRT = v(0, 31, 0);
    /** 羽織の前身頃と後ろ身頃を吊るす点。 */
    static final Vec3 COAT_SIDE = v(4, 38, 0);
    static final Vec3 COAT_BACK = v(0, 38.5, -2);
    /** 握りから見た、鈴を吊るす段の高さ（下から）。 */
    static final double[] TIERS = {4.8, 8.1, 11.7, 15.2};
    /** 握りから杖の下の端まで。 */
    static final double SHAFT = 20.4;

    // ------------------------------------------------------------ 姿勢

    /** 腰の上下と左右、前傾（度）、ひねり（度。正で左へ向く）。 */
    double rise;
    double sway;
    /** 腰を残したまま、胴だけをずらす量。 */
    Vec3 torso = Vec3.ZERO;
    double lean = 1;
    double twist;
    /** うつむき（度）と、笠の前後・左右の傾き（度）。 */
    double nod = 4;
    double hatPitch = 9;
    double hatRoll = -5;
    /** 杖を握る右手と、下ろした左手。 */
    Vec3 right = RIGHT_HAND;
    Vec3 left = LEFT_HAND;
    /** 杖の上の端の向き。 */
    Vec3 staff = v(-0.19, 1, -0.05);
    /** 足首の位置。 */
    Vec3 rightFoot = v(-2.5, 1.9, -2.2);
    Vec3 leftFoot = v(1.7, 1.9, 2.8);
    /** 布の揺れ（度）。正で裾が前へ出る。 */
    double coatRight;
    double coatLeft;
    double coatBack;
    double skirt;
    double sleeves;
    /** 鈴の段ごとの傾き（度）。前後と左右。 */
    double[] ringPitch = new double[TIERS.length];
    double[] ringRoll = new double[TIERS.length];

    static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    // ------------------------------------------------------------ 解く

    /** 部位ごとの姿勢（世界座標、単位）。 */
    Map<String, Skeleton.Mat4> solve() {
        Map<String, Skeleton.Mat4> parts = new LinkedHashMap<>();
        Skeleton.Mat4 body = placed(turned(lean, twist, 0), BODY.plus(v(sway, rise, 0)).plus(torso));
        parts.put("胴", body);
        Skeleton.Mat4 head = new Skeleton.Mat4(body).mul(placed(turned(nod, -twist * 0.6, 0),
                NECK.minus(BODY)));
        parts.put("頭", head);
        parts.put("編笠", new Skeleton.Mat4(head).mul(placed(turned(hatPitch - nod, 0, hatRoll),
                HAT.minus(NECK))));

        Vec3 grip = right.plus(v(sway, rise, 0));
        Vec3 up = staff.unit();
        arm(parts, body, "右", grip, up.times(-1));
        arm(parts, body, "左", left.plus(v(sway, rise, 0)), v(0, 0, 1));
        sleeve(parts, body, "右", grip, STANCE_RIGHT);
        sleeve(parts, body, "左", left.plus(v(sway, rise, 0)), STANCE_LEFT);

        // 杖の正面は、できるだけ体の正面へ向ける
        Vec3 front = v(0, 0, 1).perpendicularTo(up, v(0, 1, 0));
        parts.put("鈴杖", Skeleton.Mat4.of(up.cross(front), up, front, grip));
        for (int i = 0; i < TIERS.length; i++) {
            parts.put("鈴" + (i + 1), placed(turned(ringPitch[i], 0, ringRoll[i]),
                    grip.plus(up.times(TIERS[i]))));
        }

        Skeleton.Mat4 hips = placed(turned(lean * 0.3 + skirt, twist * 0.5, 0),
                SKIRT.plus(v(sway, rise, 0)));
        parts.put("裳", hips);
        hang(parts, body, "右身頃", v(-COAT_SIDE.x(), COAT_SIDE.y(), COAT_SIDE.z()), coatRight);
        hang(parts, body, "左身頃", COAT_SIDE, coatLeft);
        hang(parts, body, "背身頃", COAT_BACK, coatBack);
        leg(parts, "右", rightFoot);
        leg(parts, "左", leftFoot);
        return parts;
    }

    /** 肩から吊るした布。体の前傾には付き合わず、まっすぐ垂れる。 */
    private void hang(Map<String, Skeleton.Mat4> parts, Skeleton.Mat4 body, String name,
                      Vec3 at, double swing) {
        parts.put(name, placed(turned(lean * 0.3 - swing, twist * 0.8, 0),
                point(body, at.minus(BODY))));
    }

    private void arm(Map<String, Skeleton.Mat4> parts, Skeleton.Mat4 body, String side, Vec3 hand,
                     Vec3 front) {
        double sign = side.equals("左") ? 1 : -1;
        Vec3 shoulder = shoulder(body, sign);
        Vec3 reach = hand.minus(shoulder);
        double limit = (UPPER_ARM + FOREARM) * 0.995;
        if (reach.length() > limit) {
            hand = shoulder.plus(reach.unit().times(limit));
        }
        limb(parts, side + "腕", side + "前腕", shoulder, hand, UPPER_ARM, FOREARM,
                v(sign * 0.7, -1, -0.35), front);
    }

    static Vec3 shoulder(Skeleton.Mat4 body, double sign) {
        return point(body, v(sign * SHOULDER.x(), SHOULDER.y(), SHOULDER.z()).minus(BODY));
    }

    /** 立ち姿での、肩から手への向き。袖はここからのずれだけ回る。 */
    private static final Vec3 STANCE_RIGHT = RIGHT_HAND.minus(v(-5.8, 37.6, 0));
    private static final Vec3 STANCE_LEFT = LEFT_HAND.minus(v(5.8, 37.6, 0));

    /**
     * 袖。肩を支点に、手の動いた向きへ付いて回る。袖は1枚の彫刻なので、
     * 立ち姿の形のまま向きだけを変える。
     */
    private void sleeve(Map<String, Skeleton.Mat4> parts, Skeleton.Mat4 body, String side,
                        Vec3 hand, Vec3 stance) {
        Vec3 shoulder = shoulder(body, side.equals("左") ? 1 : -1);
        Vec3 from = stance.unit();
        Vec3 to = hand.minus(shoulder).unit();
        Vec3 axis = from.cross(to);
        double angle = Math.atan2(axis.length(), from.dot(to));
        Skeleton.Mat4 follow = axis.length() < 1e-9 ? new Skeleton.Mat4()
                : about(axis.unit(), angle);
        parts.put(side + "袖", placed(new Skeleton.Mat4(follow).mul(turned(-sleeves, 0, 0)),
                shoulder));
    }

    private void leg(Map<String, Skeleton.Mat4> parts, String side, Vec3 ankle) {
        double sign = side.equals("左") ? 1 : -1;
        Vec3 hip = v(sign * HIP.x() + sway, HIP.y() + rise, 0);
        Vec3 line = ankle.minus(hip);
        double limit = THIGH * 2 * 0.998;
        if (line.length() > limit) {
            ankle = hip.plus(line.unit().times(limit));
        }
        limb(parts, side + "足", side + "すね", hip, ankle, THIGH, THIGH, v(sign * 0.12, 0.2, 1),
                v(sign * 0.12, 0, 1));
    }

    private static void limb(Map<String, Skeleton.Mat4> parts, String upper, String lower,
                             Vec3 from, Vec3 to, double a, double b, Vec3 pole, Vec3 front) {
        Vec3 line = to.minus(from);
        double distance = Math.max(Math.abs(a - b) + 1e-3, line.length());
        double along = (a * a - b * b + distance * distance) / (2 * distance);
        double off = Math.sqrt(Math.max(0, a * a - along * along));
        Vec3 axis = line.unit();
        Vec3 middle = from.plus(axis.times(along))
                .plus(pole.perpendicularTo(axis, v(0, 1, 0)).times(off));
        Vec3 y = from.minus(middle).unit();
        Vec3 z = v(0, 0, 1).perpendicularTo(y, v(0, 1, 0));
        parts.put(upper, Skeleton.Mat4.of(y.cross(z), y, z, from));
        Vec3 low = middle.minus(to).unit();
        Vec3 lowFront = front.perpendicularTo(low, z);
        parts.put(lower, Skeleton.Mat4.of(low.cross(lowFront), low, lowFront, middle));
    }

    // ------------------------------------------------------------ 動きへ書き出す

    /** 1tickごとの姿勢を、骨格の基準からの差として並べる。 */
    static Animation bake(Rig rig, String name, int duration, boolean loop,
                          IntFunction<PilgrimPose> pose) {
        return record(rig, name, duration, loop, tick -> pose.apply(tick).solve());
    }

    /** @param pose tick から、部位ごとの姿勢（世界座標、単位）を引く */
    static Animation record(Rig rig, String name, int duration, boolean loop,
                            IntFunction<Map<String, Skeleton.Mat4>> pose) {
        Map<String, List<Animation.Keyframe>> tracks = new LinkedHashMap<>();
        Map<String, Vec3> before = new LinkedHashMap<>();
        for (int tick = 0; tick <= duration; tick++) {
            Map<String, Skeleton.Mat4> world = pose.apply(loop ? tick % duration : tick);
            for (String part : rig.partNames()) {
                Rig.Part declared = rig.part(part);
                Transform local = local(declared.parent(), part, world);
                Transform base = declared.base();
                Vec3 turn = Angles.nearest(local.rotationDeg().minus(base.rotationDeg()),
                        base.rotationDeg(), before.getOrDefault(part, Vec3.ZERO));
                before.put(part, turn);
                tracks.computeIfAbsent(part, key -> new ArrayList<>()).add(new Animation.Keyframe(
                        tick, new Transform(local.translation().minus(base.translation()), turn,
                        Vec3.ONE), Animation.Easing.LINEAR));
            }
        }
        return new Animation(name, duration, loop, tracks);
    }

    /** 親から見た姿勢（ブロック・度）。 */
    static Transform local(String parent, String part, Map<String, Skeleton.Mat4> world) {
        Skeleton.Mat4 relative = parent == null ? world.get(part)
                : world.get(parent).inverseRigid().mul(world.get(part));
        return new Transform(relative.position().times(1 / 16.0), relative.eulerXYZDegrees(),
                Vec3.ONE);
    }

    // ------------------------------------------------------------ 計算

    static Skeleton.Mat4 turned(double pitch, double yaw, double roll) {
        return new Skeleton.Mat4().rotateXYZ(Math.toRadians(pitch), Math.toRadians(yaw),
                Math.toRadians(roll));
    }

    private static Skeleton.Mat4 about(Vec3 axis, double angle) {
        Vec3[] columns = new Vec3[3];
        for (int i = 0; i < 3; i++) {
            Vec3 e = v(i == 0 ? 1 : 0, i == 1 ? 1 : 0, i == 2 ? 1 : 0);
            columns[i] = e.times(Math.cos(angle)).plus(axis.cross(e).times(Math.sin(angle)))
                    .plus(axis.times(axis.dot(e) * (1 - Math.cos(angle))));
        }
        return Skeleton.Mat4.of(columns[0], columns[1], columns[2], Vec3.ZERO);
    }

    static Skeleton.Mat4 placed(Skeleton.Mat4 rotation, Vec3 position) {
        return Skeleton.Mat4.of(rotation.axis(0), rotation.axis(1), rotation.axis(2), position);
    }

    static Vec3 point(Skeleton.Mat4 matrix, Vec3 local) {
        return matrix.axis(0).times(local.x()).plus(matrix.axis(1).times(local.y()))
                .plus(matrix.axis(2).times(local.z())).plus(matrix.position());
    }
}
