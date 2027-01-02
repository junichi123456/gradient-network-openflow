package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jp.mcserver.core.arena.Fighter;
import jp.mcserver.core.arena.FighterType;
import jp.mcserver.core.arena.State;

/** 二本足で、武器を片手に持つ体。白槍の騎士・幻影剣の騎士・覇権の狂王。近衛は {@link ArenaAttendant}。 */
class ArenaKnight extends ArenaFigure {

    private static final String THRONE = "玉座";

    /** 原作の体格。 */
    private static final double WAIST = 0.13;
    private static final double SHOULDER_Y = 0.54;
    private static final double SHOULDER_X = 0.42;
    private static final double ARM = 0.87;

    private final double size;
    private final double leg;
    private final double weaponLength;
    private final double secondGrip;
    private final String weapon;
    private final double armLength;
    private final double legLength;

    /** 狂王の玉座が現れた度合い。狂王でなければ使わない。 */
    private double throne;
    private double tipped;

    ArenaKnight(Rig rig, double size, String weapon, FighterType type,
                        double secondGrip) {
        super(rig, type);
        this.size = size;
        this.weapon = weapon;
        this.weaponLength = type.len;
        this.secondGrip = secondGrip;
        this.armLength = -at("右前腕").y() - at(weapon).y();
        this.legLength = -at("右すね").y() * 2;
        // 腰の高さは、肩を原作の高さに合わせた残りで決まる。足がちょうど地面へ届く長さにする
        double hip = 1 + WAIST + SHOULDER_Y - size * (at("右腕").y() - at("右足").y());
        this.leg = hip / legLength * 1.02;
    }

    /** 白槍の騎士。騎士の第一形態の体を使う。 */
    static ArenaKnight lance(FighterType type) {
        return new ArenaKnight(authored(KnightDefinition::knightRig), 0.76, "槍", type, 0.42);
    }

    /** 幻影剣の騎士。虚刃の衛士の体を使う。 */
    static ArenaKnight sword(FighterType type) {
        return new ArenaKnight(authored(HollowGuardDefinition::rig), 0.90, "剣", type, 0.16);
    }

    /** 覇権の狂王。 */
    static ArenaKnight king(FighterType type) {
        return new ArenaKnight(authored(MadKingDefinition::rig), 0.74, "王笏", type, 0.16);
    }

    @Override
    public List<Piece> pieces() {
        List<Piece> pieces = new ArrayList<>(super.pieces());
        // 周囲に浮かぶ剣の群れは、対戦では相手と重なって読みにくいので出さない
        pieces.removeIf(piece -> piece.name().equals("剣陣"));
        if (king()) {
            pieces.add(new Piece(THRONE, MadKingDefinition.THRONE_MODEL));
        }
        return pieces;
    }

    private boolean king() {
        return type.id == 3;
    }

    @Override
    public int weaponModel() {
        return rig.part(weapon).modelId();
    }

    @Override
    public double weaponScale(double length) {
        return rig.part(weapon).appearance().modelScale() * length
                / rig.part(weapon).hitLook().scale().y();
    }

    @Override
    public void reset() {
        super.reset();
        throne = 0;
    }

    @Override
    public void step(Fighter f, float[] p, double time) {
        super.step(f, p, time);
        if (!king()) {
            return;
        }
        // 宙に浮くあいだと、上必殺技・下空中攻撃では玉座に座る
        boolean drop = f.state == State.ATTACK && f.move.id.equals("dair") && f.sf > 5 && f.sf < 50;
        boolean on = drop || f.state == State.FLOAT || f.state == State.WIN && f.sf > 10
                || f.state == State.ATTACK && f.move.id.equals("uspecial") && f.sf > 6 && f.sf < 50;
        throne += ((on ? 1 : 0) - throne) * 0.3;
        throne = throne < 0.02 ? 0 : throne;
        tipped = drop ? 3 : 0;
    }

    @Override
    public List<Placed> solve(float[] p, int face) {
        Map<String, Skeleton.Mat4> parts = new LinkedHashMap<>();
        Map<String, Vec3> scales = new LinkedHashMap<>();
        double lean = Math.toRadians(p[2]);
        double twist = Math.toRadians(-p[3]);
        Skeleton.Mat4 pelvis = placed(new Skeleton.Mat4().rotateXYZ(lean * 0.35, 0, 0)
                .rotateXYZ(0, twist * 0.5, 0), new Vec3(0, p[1], p[0]));
        Skeleton.Mat4 facing = new Skeleton.Mat4().rotateXYZ(lean * 1.35, 0, 0)
                .rotateXYZ(0, twist * 0.5 + twist, 0);
        Skeleton.Mat4 chest = placed(facing, point(pelvis, new Vec3(0, WAIST, 0)));

        // 胴は、肩の高さが原作と重なるように置く
        Vec3 neckLine = point(chest, new Vec3(0, SHOULDER_Y, 0));
        Skeleton.Mat4 torso = placed(facing, neckLine.minus(rotate(facing,
                new Vec3(0, at("右腕").y() * size, 0))));
        put(parts, scales, rig.root().name(), torso, size);
        put(parts, scales, "頭", placed(new Skeleton.Mat4()
                .rotateXYZ(lean * 0.6 + Math.toRadians(p[4]), 0, 0)
                .rotateXYZ(0, twist * 0.35, 0), point(torso, at("頭").times(size))), size);
        for (String shoulder : List.of("右肩", "左肩")) {
            if (rig.partNames().contains(shoulder)) {
                put(parts, scales, shoulder, placed(facing,
                        point(torso, at(shoulder).times(size))), size);
            }
        }

        Hands hands = hold(parts, scales, p);
        arm(parts, scales, "右腕", "右前腕", chest, -SHOULDER_X, torso, hands.right, hands.rightFront);
        arm(parts, scales, "左腕", "左前腕", chest, SHOULDER_X, torso, hands.left, hands.leftFront);
        foot(parts, scales, "右足", "右すね", torso, p[14], p[15]);
        foot(parts, scales, "左足", "左すね", torso, p[16], p[17]);
        cape(parts, scales, torso, at("外套"), size);

        if (king()) {
            put(parts, scales, THRONE, placed(new Skeleton.Mat4().rotateXYZ(Math.toRadians(tipped), 0, 0),
                    pelvis.position().plus(new Vec3(0, -0.72, 0.18))), throne * 0.72);
            attach(parts, scales, size);
        }
        return mirrored(parts, scales, p, face);
    }

    /** 両手の位置と、前腕の正面を向ける先。 */
    record Hands(Vec3 right, Vec3 rightFront, Vec3 left, Vec3 leftFront) {
    }

    /** 武器を置き、それを握る手の位置を返す。原作の握りと向きをそのまま使う。 */
    Hands hold(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, float[] p) {
        Skeleton.Mat4 held = weapon(p);
        Vec3 grip = held.position();
        Vec3 blade = held.axis(1).times(-1);
        parts.put(weapon, held);
        double length = weaponLength / rig.part(weapon).hitLook().scale().y();
        double thick = Math.max(length, size * 0.8);
        scales.put(weapon, new Vec3(thick, length, thick));
        return new Hands(grip, blade, free(p, grip, blade, secondGrip), FORWARD);
    }

    /** 左手の位置。両手で握るほど、柄の下の方へ寄せる。 */
    static Vec3 free(float[] p, Vec3 grip, Vec3 blade, double secondGrip) {
        return new Vec3(-p[12], p[11], p[10])
                .lerp(grip.minus(blade.times(secondGrip)), Math.max(0, Math.min(1, p[13])));
    }

    private void arm(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String upper,
                     String lower, Skeleton.Mat4 chest, double side, Skeleton.Mat4 torso,
                     Vec3 hand, Vec3 front) {
        // 付け根はモデルの肩に置く。届かないぶんは腕を少し伸ばして繋ぐ
        Vec3 from = point(torso, at(upper).times(size))
                .lerp(point(chest, new Vec3(side, SHOULDER_Y, 0)), 0.5);
        double length = ARM / armLength;
        double reach = hand.minus(from).length();
        double stretch = Math.max(1, reach / (ARM * 0.995));
        // 肘は後ろ下へ曲げる。腕そのものが後ろ下を向くと曲げる向きが定まらず、肘が1コマで
        // 反対側へ跳ねるので、近づくほど外側へ逃がす
        Vec3 pole = new Vec3(Math.signum(side) * 0.35, -0.6, -0.75);
        double along = hand.minus(from).unit().dot(pole.unit());
        pole = pole.plus(new Vec3(Math.signum(side), 0, 0).times(Math.max(0, along - 0.3) * 4));
        limb(parts, scales, upper, lower, from, hand, ARM / 2 * stretch, pole, FORWARD, front,
                length * stretch);
    }

    private void foot(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String thigh,
                      String shin, Skeleton.Mat4 torso, double forward, double lift) {
        Vec3 from = point(torso, at(thigh).times(size));
        double side = Math.signum(at(thigh).x());
        Vec3 sole = new Vec3(side * 0.22, lift, forward);
        double half = legLength * leg / 2;
        double stretch = Math.max(1, sole.minus(from).length() / (half * 2 * 0.995));
        // 倒れた姿勢などで大きく離れるときは、伸ばしすぎず手前で止める
        if (stretch > 1.12) {
            sole = from.plus(sole.minus(from).unit().times(half * 2 * 1.11));
            stretch = 1.12;
        }
        limb(parts, scales, thigh, shin, from, sole, half * stretch,
                new Vec3(side * 0.12, 0.25, 1), FORWARD, FORWARD, leg * stretch);
    }

    private void limb(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String upper,
                      String lower, Vec3 from, Vec3 to, double half, Vec3 pole, Vec3 upperFront,
                      Vec3 lowerFront, double length) {
        Vec3 line = to.minus(from);
        double distance = Math.max(1e-3, line.length());
        double along = distance / 2;
        double off = Math.sqrt(Math.max(0, half * half - along * along));
        Vec3 axis = line.unit();
        Vec3 middle = from.plus(axis.times(along)).plus(pole.perpendicularTo(axis, UP).times(off));
        Vec3 y = from.minus(middle).unit();
        Vec3 z = upperFront.perpendicularTo(y, UP);
        parts.put(upper, Skeleton.Mat4.of(y.cross(z), y, z, from));
        Vec3 lowerY = middle.minus(to).unit();
        Vec3 lowerZ = lowerFront.perpendicularTo(lowerY, z);
        parts.put(lower, Skeleton.Mat4.of(lowerY.cross(lowerZ), lowerY, lowerZ, middle));
        Vec3 scale = new Vec3(size, length, size);
        scales.put(upper, scale);
        scales.put(lower, scale);
    }
}
