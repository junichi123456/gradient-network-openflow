package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import jp.mcserver.core.arena.Fighter;
import jp.mcserver.core.arena.FighterType;
import jp.mcserver.core.arena.Poses;
import jp.mcserver.core.arena.State;

/**
 * 追憶の近衛の体。5種の武器をすべて部品として持ち、いま握っている物だけを見せる。
 *
 * <p>双直剣と双曲刀は左手にも持つ。斧と曲刀は刃が片側にしか無いので、振る向きへ刃を返す。
 */
final class ArenaAttendant extends ArenaKnight {

    private static final String BLADE = "剣";
    private static final double SIZE = 0.73;
    /** 刃を返す速さ（1コマあたりの度）。 */
    private static final double TURN = 24;
    /** これより速く動いていれば、振っているとみなす（1コマあたりの向きの変化）。 */
    private static final double SWING = 0.10;
    /** 構えているときは、刃を下へ向ける。 */
    private static final Vec3 RESTING = new Vec3(1, 0, 0);

    private final Map<FighterType.Arm, Rig> rigs = new EnumMap<>(FighterType.Arm.class);
    private FighterType.Arm arm = FighterType.Arm.TWIN;
    private Vec3 thin = RESTING;
    private Vec3 secondThin = RESTING;

    ArenaAttendant(FighterType type) {
        super(authored(() -> AttendantDefinition.rig(false, AttendantDefinition.Arm.TWIN)), SIZE, BLADE, type,
                FighterType.Arm.TWIN.secondGrip);
        for (FighterType.Arm each : FighterType.Arm.values()) {
            rigs.put(each, authored(() -> AttendantDefinition.rig(false, source(each))));
        }
    }

    /** レイドでの、同じ武器。 */
    static AttendantDefinition.Arm source(FighterType.Arm arm) {
        return AttendantDefinition.Arm.valueOf(arm.name());
    }

    /** 武器の部品の名前。 */
    static String held(FighterType.Arm arm, boolean second) {
        return arm.title + (second ? "・左" : "");
    }

    /** 部品が武器なら、その種類。体の部品なら null。 */
    static FighterType.Arm armOf(String part) {
        for (FighterType.Arm each : FighterType.Arm.values()) {
            if (part.startsWith(each.title)) {
                return each;
            }
        }
        return null;
    }

    @Override
    public List<Piece> pieces() {
        List<Piece> pieces = new ArrayList<>(super.pieces());
        pieces.removeIf(piece -> piece.name().equals(BLADE) || piece.name().equals(DuelRig.SECOND));
        for (FighterType.Arm each : FighterType.Arm.values()) {
            Rig held = rigs.get(each);
            pieces.add(new Piece(held(each, false), held.part(BLADE).modelId()));
            if (each.paired) {
                pieces.add(new Piece(held(each, true), held.part(DuelRig.SECOND).modelId()));
            }
        }
        return pieces;
    }

    @Override
    double modelScale(String name) {
        FighterType.Arm each = armOf(name);
        return each == null ? super.modelScale(name) : rigs.get(each).part(BLADE).appearance().modelScale();
    }

    @Override
    boolean keen(String name) {
        return armOf(name) != null;
    }

    @Override
    public void reset() {
        super.reset();
        thin = RESTING;
        secondThin = RESTING;
    }

    @Override
    public void step(Fighter f, float[] p, double time) {
        super.step(f, p, time);
        arm = f.arm;
        thin = turned(f, p, false, thin);
        secondThin = arm.paired ? turned(f, p, true, secondThin) : RESTING;
    }

    /** 武器の向きを、体ごとの回転も含めて求める。 */
    private static Vec3 swung(float[] p, boolean second) {
        return rotate(whole(p, 1), side(p, second));
    }

    private static Vec3 side(float[] p, boolean second) {
        return second ? blade(p[Poses.WB], -p[Poses.WY]) : blade(p[Poses.WA], p[Poses.WZ]);
    }

    /** 刃の厚みの向きを1コマぶん返す。これから振る向きを先に読んで、振り始めまでに返し終える。 */
    private static Vec3 turned(Fighter f, float[] p, boolean second, Vec3 before) {
        Vec3 blade = side(p, second);
        Vec3 wanted = RESTING;
        if (f.state == State.ATTACK && f.move != null) {
            Skeleton.Mat4 back = whole(p, 1).inverseRigid();
            wanted = before;
            for (int k = -1; k < 8; k++) {
                Vec3 axis = swung(Poses.eval(f.move, f.sf + k), second)
                        .cross(swung(Poses.eval(f.move, f.sf + k + 1), second));
                if (axis.length() > SWING) {
                    wanted = rotate(back, axis);
                    break;
                }
            }
        }
        Vec3 from = before.perpendicularTo(blade, UP);
        Vec3 to = wanted.perpendicularTo(blade, UP);
        double angle = Math.toDegrees(Math.atan2(from.cross(to).dot(blade), from.dot(to)));
        double turn = Math.toRadians(Math.max(-TURN, Math.min(TURN, angle)));
        return from.times(Math.cos(turn)).plus(blade.cross(from).times(Math.sin(turn))).unit();
    }

    @Override
    Hands hold(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, float[] p) {
        Vec3 blade = side(p, false);
        Vec3 grip = new Vec3(-p[Poses.GZ], p[Poses.GY], p[Poses.GX]);
        Vec3 left = arm.paired ? new Vec3(-p[Poses.LZ], p[Poses.LY], p[Poses.LX])
                : free(p, grip, blade, arm.secondGrip);
        Vec3 second = arm.paired ? side(p, true) : FORWARD;
        for (FighterType.Arm each : FighterType.Arm.values()) {
            double length = each == arm ? each.len / rigs.get(each).part(BLADE).hitLook().scale().y() : 0;
            put(parts, scales, held(each, false), weapon(blade, thin, grip), length);
            if (each.paired) {
                put(parts, scales, held(each, true), weapon(second, secondThin, left), length);
            }
        }
        return new Hands(grip, blade, left, second);
    }
}
