package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 武器の軌道から、それを握る腕の曲げ方を逆算する（§12.6）。
 *
 * <p>攻撃モーションは腕を平行移動させて武器を突き出している。軌道としては正しいが、
 * そのまま描くと<b>腕が肩から外れて宙に浮く</b>。ここで肩と手を結ぶように肘の曲げを解き直し、
 * 腕の長さで届かないぶんは体ごと踏み込ませる。
 *
 * <p><b>武器の位置と向きは変えない。</b>先に元のモーションでの武器の姿勢を求め、
 * 解き直した前腕から見た相対姿勢として書き戻す。したがって武器の当たり判定の軌道は
 * 元のモーションと一致する。
 *
 * <p>結果は 1 tick ごとのキーフレームになる。実行時の計算は増えない。
 */
final class ArmSolver {

    /** 腕を伸ばしきっても届かないとき、関節の隙間として許す伸び。これを超えるぶんを踏み込む。 */
    private static final double SLACK = 1.06;

    private ArmSolver() {
    }

    /**
     * @param body    腕の親（骨格の根）
     * @param upper   二の腕
     * @param forearm 前腕
     * @param weapon  武器（前腕の子）
     */
    static Animation attach(Rig rig, Animation motion, String body, String upper,
                            String forearm, String weapon) {
        return attach(rig, motion, body, upper, forearm, weapon, rig.part(upper).base());
    }

    /**
     * @param origin 武器の軌道を求めるときの、腕の付け根。見た目の都合で骨格の付け根を
     *               動かしても、武器の軌道はここを基準にしたまま変わらない
     */
    static Animation attach(Rig rig, Animation motion, String body, String upper,
                            String forearm, String weapon, Transform origin) {
        double upperLength = -rig.part(forearm).base().translation().y();
        double lowerLength = -rig.part(weapon).base().translation().y();
        double reach = (upperLength + lowerLength) * SLACK;
        Map<String, List<Animation.Keyframe>> solved = new LinkedHashMap<>();
        for (String part : List.of(body, upper, forearm, weapon)) {
            solved.put(part, new ArrayList<>());
        }
        Map<String, Vec3> previous = new LinkedHashMap<>();
        for (int tick = 0; tick <= motion.durationTicks(); tick++) {
            Transform bodyMotion = sample(motion, body, tick);
            Skeleton.Mat4 torso = Skeleton.local(rig.part(body).base(), bodyMotion);
            Skeleton.Mat4 grip = new Skeleton.Mat4(torso)
                    .mul(Skeleton.local(origin, sample(motion, upper, tick)))
                    .mul(Skeleton.local(rig.part(forearm).base(), sample(motion, forearm, tick)))
                    .mul(Skeleton.local(rig.part(weapon).base(), sample(motion, weapon, tick)));
            Vec3 hand = grip.position();

            Vec3 joint = rig.part(upper).base().translation();
            Vec3 shoulder = new Skeleton.Mat4(torso)
                    .translate(joint.x(), joint.y(), joint.z()).position();
            Vec3 step = step(shoulder, hand, reach);
            shoulder = plus(shoulder, step);
            Transform stepped = new Transform(plus(bodyMotion.translation(), step),
                    bodyMotion.rotationDeg(), bodyMotion.scale());
            Skeleton.Mat4 moved = Skeleton.local(rig.part(body).base(), stepped);

            // 肩・肘・手の3点を決める
            Vec3 line = minus(hand, shoulder);
            double distance = Math.max(1e-6, length(line));
            Vec3 along = times(line, 1 / distance);
            double stretch = Math.max(1, distance / (upperLength + lowerLength));
            double a = upperLength * stretch;
            double b = lowerLength * stretch;
            double span = Math.max(distance, Math.abs(a - b) + 1e-6);
            double onLine = (a * a - b * b + span * span) / (2 * span);
            double off = Math.sqrt(Math.max(0, a * a - onLine * onLine));
            // 肘は体の後ろ・外側・下へ逃がす
            Vec3 pole = plus(times(moved.axis(2), -1), plus(times(moved.axis(1), -0.35),
                    times(moved.axis(0), 0.45 * Math.signum(joint.x()))));
            Vec3 bend = perpendicular(pole, along, moved.axis(1));
            Vec3 elbow = plus(shoulder, plus(times(along, onLine), times(bend, off)));

            // 肘の内側（曲がる側）を部位の正面（+Z）に向ける
            Vec3 upperY = unit(minus(shoulder, elbow));
            Vec3 upperZ = perpendicular(times(bend, -1), upperY, moved.axis(2));
            Skeleton.Mat4 upperWorld = Skeleton.Mat4.of(
                    cross(upperY, upperZ), upperY, upperZ, shoulder);
            // 拳は柄を巻く。前腕の +Z を柄の先の側へ向ける
            Vec3 lowerY = unit(minus(elbow, hand));
            Vec3 lowerZ = perpendicular(times(grip.axis(1), -1), lowerY, upperZ);
            Skeleton.Mat4 lowerWorld = Skeleton.Mat4.of(
                    cross(lowerY, lowerZ), lowerY, lowerZ, elbow);

            solved.get(body).add(key(tick, stepped));
            put(solved, previous, rig, upper, tick, moved, upperWorld);
            put(solved, previous, rig, forearm, tick, upperWorld, lowerWorld);
            put(solved, previous, rig, weapon, tick, lowerWorld, grip);
        }
        return motion.replacing(solved);
    }

    /** 手が届かないぶんの踏み込み（水平方向）。 */
    private static Vec3 step(Vec3 shoulder, Vec3 hand, double reach) {
        double dx = hand.x() - shoulder.x();
        double dy = hand.y() - shoulder.y();
        double dz = hand.z() - shoulder.z();
        double flat = Math.hypot(dx, dz);
        double allowed = Math.sqrt(Math.max(0, reach * reach - dy * dy));
        if (flat <= allowed) {
            return Vec3.ZERO;
        }
        double k = (flat - allowed) / flat;
        return new Vec3(dx * k, 0, dz * k);
    }

    /** 親から見た姿勢を、基準の変換を差し引いたキーフレームとして足す。 */
    private static void put(Map<String, List<Animation.Keyframe>> solved,
                            Map<String, Vec3> previous, Rig rig, String part, int tick,
                            Skeleton.Mat4 parent, Skeleton.Mat4 world) {
        Skeleton.Mat4 relative = parent.inverseRigid().mul(world);
        Transform base = rig.part(part).base();
        Vec3 angle = minus(relative.eulerXYZDegrees(), base.rotationDeg());
        angle = nearest(angle, base.rotationDeg(), previous.getOrDefault(part, Vec3.ZERO));
        previous.put(part, angle);
        solved.get(part).add(key(tick, new Transform(
                minus(relative.position(), base.translation()), angle, Vec3.ONE)));
    }

    /**
     * 同じ回転を表す角のうち、直前の値に最も近いものを選ぶ。
     *
     * <p>姿勢の切り替え（{@link PoseTransition}）は角をそのまま補間するため、
     * 途中で表し方が飛ぶと腕が一回転して見える。
     */
    private static Vec3 nearest(Vec3 motion, Vec3 base, Vec3 previous) {
        Vec3 flipped = new Vec3(motion.x() + 180,
                180 - (motion.y() + base.y()) - base.y(), motion.z() + 180);
        Vec3 first = wrap(motion, previous);
        Vec3 second = wrap(flipped, previous);
        return length(minus(first, previous)) <= length(minus(second, previous)) ? first : second;
    }

    private static Vec3 wrap(Vec3 angle, Vec3 near) {
        return new Vec3(wrap(angle.x(), near.x()), wrap(angle.y(), near.y()),
                wrap(angle.z(), near.z()));
    }

    private static double wrap(double angle, double near) {
        return angle - 360 * Math.rint((angle - near) / 360);
    }

    private static Transform sample(Animation motion, String part, int tick) {
        return motion.animatedParts().contains(part) ? motion.sample(part, tick)
                : Transform.IDENTITY;
    }

    private static Animation.Keyframe key(int tick, Transform transform) {
        return new Animation.Keyframe(tick, transform, Animation.Easing.LINEAR);
    }

    // ------------------------------------------------------------ 計算

    /** {@code vector} のうち {@code axis} に直交する向き。平行なら {@code fallback} を使う。 */
    private static Vec3 perpendicular(Vec3 vector, Vec3 axis, Vec3 fallback) {
        Vec3 flat = minus(vector, times(axis, dot(vector, axis)));
        if (length(flat) < 1e-3) {
            flat = minus(fallback, times(axis, dot(fallback, axis)));
        }
        return unit(flat);
    }

    private static Vec3 plus(Vec3 a, Vec3 b) {
        return new Vec3(a.x() + b.x(), a.y() + b.y(), a.z() + b.z());
    }

    private static Vec3 minus(Vec3 a, Vec3 b) {
        return plus(a, times(b, -1));
    }

    private static Vec3 times(Vec3 a, double k) {
        return new Vec3(a.x() * k, a.y() * k, a.z() * k);
    }

    private static double dot(Vec3 a, Vec3 b) {
        return a.x() * b.x() + a.y() * b.y() + a.z() * b.z();
    }

    private static Vec3 cross(Vec3 a, Vec3 b) {
        return new Vec3(a.y() * b.z() - a.z() * b.y(), a.z() * b.x() - a.x() * b.z(),
                a.x() * b.y() - a.y() * b.x());
    }

    private static double length(Vec3 a) {
        return Math.sqrt(dot(a, a));
    }

    private static Vec3 unit(Vec3 a) {
        return times(a, 1 / length(a));
    }
}
