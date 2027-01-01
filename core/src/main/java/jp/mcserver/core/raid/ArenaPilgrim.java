package jp.mcserver.core.raid;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jp.mcserver.core.arena.Fighter;
import jp.mcserver.core.arena.FighterType;

/**
 * 不帰の巡礼者。
 *
 * <p>袖は左右で形が違うので、左を向くときは鏡写しにせず、杖を持つ手を左へ移して組み直す。
 */
final class ArenaPilgrim extends ArenaFigure {

    private static final double SIZE = 0.72;
    /** 彫刻の1単位の長さ。 */
    private static final double UNIT = SIZE / 16;
    /** 原作の、腰の高さと腰から胴の付け根まで。 */
    private static final double HIP = 1.02;
    private static final double WAIST = 0.13;
    /** 杖の太さと、長さの倍率。原作の杖の両端に届くよう、握りの位置をずらす。 */
    private static final double STAFF_WIDTH = 0.85;
    private static final double STAFF_LENGTH = 1.043;
    private static final double STAFF_SHIFT = 0.36;

    /** 鈴の段ごとの揺れ（度）。 */
    private final double[] pitch = new double[PilgrimPose.TIERS.length];
    private final double[] pitchV = new double[pitch.length];
    private final double[] roll = new double[pitch.length];
    private double gripX = Double.NaN;

    ArenaPilgrim(FighterType type) {
        super(authored(PilgrimDefinition::rig), type);
    }

    @Override
    public void reset() {
        super.reset();
        gripX = Double.NaN;
    }

    @Override
    public void step(Fighter f, float[] p, double time) {
        super.step(f, p, time);
        Vec3 staff = weapon(p).axis(1).times(-1);
        double moved = Double.isNaN(gripX) ? 0 : Math.max(-0.3, Math.min(0.3, p[5] - gripX));
        boolean fresh = Double.isNaN(gripX);
        gripX = p[5];
        // 吊られた鈴は、杖の傾きに半分だけ付いていき、動いた向きの逆へ遅れる
        Vec3 rest = staff.times(staff.y() < 0 ? 0.1 : 0.55).plus(UP.times(0.5));
        double want = Math.toDegrees(Math.atan2(rest.z(), rest.y())) + (ahead + moved) * 110
                + Math.sin(time * 2.1) * 3;
        for (int i = 0; i < pitch.length; i++) {
            pitchV[i] = (pitchV[i] + (want - pitch[i]) * (0.09 + i * 0.012)) * 0.86;
            pitch[i] = fresh ? want : Math.max(-80, Math.min(80, pitch[i] + pitchV[i]));
            roll[i] = -Math.toDegrees(Math.atan2(rest.x(), rest.y())) + Math.sin(time * 1.7 - i * 0.4) * 4;
        }
    }

    @Override
    public List<Placed> solve(float[] p, int face) {
        double lean = Math.toRadians(p[2]);
        // 胴は腰から曲がる。彫刻の中心は胸にあるので、そのぶん前へ出す
        double above = PilgrimPose.BODY.y() * UNIT - HIP - WAIST;
        PilgrimPose pose = new PilgrimPose();
        pose.rise = (p[1] - HIP) / UNIT;
        pose.lean = p[2];
        pose.twist = -p[3] * face;
        pose.torso = new Vec3(0, (Math.cos(lean) - 1) * above, Math.sin(lean) * above).times(1 / UNIT);
        pose.nod = 4 + p[4] - p[2] * 0.4;
        pose.hatPitch = 9 + p[4] - p[2] * 0.4;
        pose.hatRoll *= face;

        Skeleton.Mat4 held = weapon(p);
        Vec3 grip = units(held.position(), p[0], face);
        Vec3 staff = flip(held.axis(1).times(-1), face);
        Vec3 other = units(new Vec3(-p[12], p[11], p[10]), p[0], face)
                .lerp(grip.minus(staff.times(0.16 / UNIT)), Math.max(0, Math.min(1, p[13])));
        Vec3 up = new Vec3(0, pose.rise, 0);
        pose.staff = staff;
        pose.right = (face > 0 ? grip : other).minus(up);
        pose.left = (face > 0 ? other : grip).minus(up);
        Vec3 near = foot(p[14], p[15], p[0], -2.6 * face);
        Vec3 far = foot(p[16], p[17], p[0], 2.6 * face);
        pose.rightFoot = face > 0 ? near : far;
        pose.leftFoot = face > 0 ? far : near;

        // 布は進む向きの逆へなびき、出した足に押されて前へ開く
        double flow = Math.min(60, cape - 14);
        pose.coatBack = -flow * 0.75;
        pose.coatRight = -flow * 0.4 + Math.max(0, pose.rightFoot.z() * UNIT - 0.1) * 34;
        pose.coatLeft = -flow * 0.4 + Math.max(0, pose.leftFoot.z() * UNIT - 0.1) * 34;
        pose.skirt = -flow * 0.3 - (near.z() + far.z()) * UNIT * 12;
        pose.sleeves = -flow * 0.35;

        Map<String, Skeleton.Mat4> parts = new LinkedHashMap<>();
        Map<String, Vec3> scales = new LinkedHashMap<>();
        Map<String, Skeleton.Mat4> solved = pose.solve();
        Skeleton.Mat4 body = solved.get("胴");
        for (String side : List.of("右", "左")) {
            boolean holds = side.equals("右") == face > 0;
            double out = side.equals("左") ? 1 : -1;
            limb(solved, scales, side + "腕", side + "前腕", PilgrimPose.shoulder(body, out),
                    holds ? grip : other, PilgrimPose.UPPER_ARM, PilgrimPose.FOREARM,
                    new Vec3(out * 0.7, -1, -0.35), FORWARD, holds ? staff.times(-1) : FORWARD, SIZE);
        }
        Vec3 front = FORWARD.perpendicularTo(staff, UP);
        solved.put("鈴杖", Skeleton.Mat4.of(staff.cross(front), staff, front,
                grip.plus(staff.times(STAFF_SHIFT / UNIT))));
        scales.put("鈴杖", new Vec3(STAFF_WIDTH, STAFF_LENGTH, STAFF_WIDTH));
        for (int i = 0; i < pitch.length; i++) {
            solved.put("鈴" + (i + 1), placed(PilgrimPose.turned(pitch[i], 0, roll[i] * face),
                    grip.plus(staff.times((STAFF_SHIFT + PilgrimPose.TIERS[i] / 16 * STAFF_LENGTH) / UNIT))));
            scales.put("鈴" + (i + 1), new Vec3(STAFF_WIDTH, STAFF_WIDTH, STAFF_WIDTH));
        }
        solved.forEach((name, m) -> {
            if (rig.part(name).drawn()) {
                parts.put(name, placed(m, m.position().times(UNIT).plus(new Vec3(0, 0, p[0]))));
                scales.putIfAbsent(name, new Vec3(SIZE, SIZE, SIZE));
            }
        });
        return turned(parts, scales, p, face);
    }

    /** 足首の位置。 */
    private static Vec3 foot(double forward, double lift, double hip, double side) {
        return new Vec3(side, 1.9 + lift / UNIT, (forward - hip) / UNIT);
    }

    private static Vec3 units(Vec3 v, double hip, int face) {
        return flip(v.minus(new Vec3(0, 0, hip)), face).times(1 / UNIT);
    }

    private static Vec3 flip(Vec3 v, int face) {
        return new Vec3(v.x() * face, v.y(), v.z());
    }
}
