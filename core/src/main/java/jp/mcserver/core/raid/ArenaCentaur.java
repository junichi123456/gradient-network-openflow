package jp.mcserver.core.raid;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jp.mcserver.core.arena.Fighter;
import jp.mcserver.core.arena.FighterType;

/** 反骨裂きの騎士。騎士の第二形態（半人半馬）の体を使う。 */
final class ArenaCentaur extends ArenaFigure {

    private static final double SIZE = 0.7;
    private static final Vec3 WAIST = new Vec3(0, 0.759, 0.719);

    private double tail = 10;
    private double tailV;

    ArenaCentaur(FighterType type) {
        super(authored(KnightDefinition::centaurRig), type);
    }

    @Override
    public int weaponModel() {
        return rig.part("槍").modelId();
    }

    @Override
    public double weaponScale(double length) {
        return rig.part("槍").appearance().modelScale() * length
                / rig.part("槍").hitLook().scale().y();
    }

    @Override
    public void reset() {
        super.reset();
        tail = 10;
        tailV = 0;
    }

    @Override
    public void step(Fighter f, float[] p, double time) {
        super.step(f, p, time);
        double flow = Math.max(-16, Math.min(52, ahead * 230)) + Math.max(-14, Math.min(48, -rising * 190));
        tailV = (tailV + (10 + Math.sin(time * 1.7) * 2 + flow * 0.7 - tail) * 0.06) * 0.84;
        tail = Math.max(-6, Math.min(80, tail + tailV));
    }

    @Override
    public List<Placed> solve(float[] p, int face) {
        Map<String, Skeleton.Mat4> parts = new LinkedHashMap<>();
        Map<String, Vec3> scales = new LinkedHashMap<>();
        double lean = Math.toRadians(p[2]);
        double twist = Math.toRadians(-p[3]);
        double pitch = -Math.toRadians(p[20]);
        Skeleton.Mat4 horse = placed(new Skeleton.Mat4().rotateXYZ(0, twist * 0.12, 0)
                .rotateXYZ(pitch, 0, 0), new Vec3(0, p[1], p[0]));
        Skeleton.Mat4 chest = placed(new Skeleton.Mat4().rotateXYZ(lean, twist, 0),
                point(horse, WAIST));
        put(parts, scales, "馬胴", horse, SIZE);
        put(parts, scales, "人胴", chest, SIZE);
        put(parts, scales, "頭", placed(new Skeleton.Mat4()
                .rotateXYZ(lean * 0.6 + Math.toRadians(p[4]), twist * 0.35, 0),
                point(chest, at("頭").times(SIZE))), SIZE);

        Skeleton.Mat4 spear = weapon(p);
        Vec3 blade = spear.axis(1).times(-1);
        parts.put("槍", spear);
        double length = type.len / rig.part("槍").hitLook().scale().y();
        scales.put("槍", new Vec3(SIZE, length, SIZE));
        arm(parts, scales, "右", chest, spear.position(), blade);
        arm(parts, scales, "左", chest, new Vec3(-p[12], p[11], p[10]), FORWARD);

        leg(parts, scales, "右前足", "右前脛", horse, p[14], p[15]);
        leg(parts, scales, "左前足", "左前脛", horse, p[16], p[17]);
        leg(parts, scales, "右後足", "右後脛", horse, p[21], p[22]);
        leg(parts, scales, "左後足", "左後脛", horse, p[23], p[24]);

        cape(parts, scales, chest, at("外套"), SIZE);
        put(parts, scales, "尾", placed(new Skeleton.Mat4()
                .rotateXYZ(pitch * 0.5 + Math.toRadians(tail + 14), 0, Math.sin(time * 1.4) * 0.08),
                point(horse, at("尾").times(SIZE))), SIZE);
        attach(parts, scales, SIZE);
        return mirrored(parts, scales, p, face);
    }

    private void arm(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String side,
                     Skeleton.Mat4 chest, Vec3 hand, Vec3 front) {
        double upper = -at("右前腕").y() * SIZE;
        // 握りは手首より少し手前にある
        double lower = -at("槍").y() * SIZE;
        double out = side.equals("右") ? -0.35 : 0.35;
        limb(parts, scales, side + "腕", side + "前腕", point(chest, at(side + "腕").times(SIZE)),
                hand, upper, lower, new Vec3(out, -0.6, -0.75), FORWARD, front, SIZE);
    }

    /** 前脚は膝を前へ、後脚は後ろへ曲げる。 */
    private void leg(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String thigh,
                     String shin, Skeleton.Mat4 horse, double forward, double lift) {
        Vec3 at = at(thigh);
        Vec3 from = point(horse, at.times(SIZE));
        double side = Math.signum(at.x());
        double half = -at(shin).y() * SIZE;
        limb(parts, scales, thigh, shin, from, new Vec3(from.x() + side * 0.02, lift, forward),
                half, half, new Vec3(side * 0.06, 0.1, Math.signum(at.z())), FORWARD, FORWARD, SIZE);
    }
}
