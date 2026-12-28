package jp.mcserver.core.raid;

/**
 * 角度の規約（§12.6）。
 *
 * <p><b>個体の正面から見て真右を 0 度、正面を 90 度</b>とする。したがって角度は
 * 正面を向いて反時計回りに増える。左は 180 度、真後ろは 270 度である。
 */
public final class Angles {

    private Angles() {}

    /** 真右。 */
    public static final double RIGHT = 0;

    /** 正面。 */
    public static final double FRONT = 90;

    /** 左。 */
    public static final double LEFT = 180;

    /** 真後ろ。 */
    public static final double BACK = 270;

    /**
     * 正面からの右向きのずれ（度）に変換する。回転値を組む際に用いる。
     *
     * <p>正面 90 度 → 0、真右 0 度 → +90、左 180 度 → −90。
     */
    public static double rightOffsetFromFront(double conventionDegrees) {
        return FRONT - conventionDegrees;
    }

    /** 2つの角度のあいだを振る量（度）。符号は向きを表す。 */
    public static double sweep(double fromDegrees, double toDegrees) {
        return toDegrees - fromDegrees;
    }

    /** 振り幅の絶対値（度）。 */
    public static double sweepMagnitude(double fromDegrees, double toDegrees) {
        return Math.abs(sweep(fromDegrees, toDegrees));
    }

    /**
     * 同じ回転を表す角（XYZ順、度）のうち、{@code reference} に最も近いもの。
     *
     * <p>姿勢の切り替え（{@link PoseTransition}）は角をそのまま補間するため、
     * 表し方が食い違うと、同じ姿勢へ戻るだけでも腕や体が一回転して見える。
     *
     * @param motion 基準の回転に足す角
     * @param base   基準の回転
     */
    static Vec3 nearest(Vec3 motion, Vec3 base, Vec3 reference) {
        Vec3 flipped = new Vec3(motion.x() + 180,
                180 - (motion.y() + base.y()) - base.y(), motion.z() + 180);
        Vec3 first = wrap(motion, reference);
        Vec3 second = wrap(flipped, reference);
        return first.minus(reference).length() <= second.minus(reference).length()
                ? first : second;
    }

    /**
     * 2つの姿勢の間を、最も短い回り方でつないだ角。
     *
     * <p>角の成分をそのまま補間すると、向きが大きく違う姿勢のあいだで遠回りする。
     *
     * @param from 基準の回転に足す角
     * @param to   基準の回転に足す角
     * @param base 基準の回転
     */
    static Vec3 blend(Vec3 from, Vec3 to, Vec3 base, double t) {
        Skeleton.Mat4 start = turn(from.plus(base));
        Skeleton.Mat4 step = start.inverseRigid().mul(turn(to.plus(base)));
        double cos = (step.axis(0).x() + step.axis(1).y() + step.axis(2).z() - 1) / 2;
        double angle = Math.acos(Math.max(-1, Math.min(1, cos)));
        Vec3 axis = new Vec3(step.axis(1).z() - step.axis(2).y(),
                step.axis(2).x() - step.axis(0).z(), step.axis(0).y() - step.axis(1).x());
        if (angle < 1e-6 || axis.length() < 1e-6) {
            // 向きが同じか、ちょうど正反対で回り方が決まらない
            return from.lerp(to, t);
        }
        Vec3 n = axis.unit();
        Vec3[] columns = new Vec3[3];
        double c = Math.cos(angle * t);
        double s = Math.sin(angle * t);
        for (int i = 0; i < 3; i++) {
            Vec3 e = new Vec3(i == 0 ? 1 : 0, i == 1 ? 1 : 0, i == 2 ? 1 : 0);
            columns[i] = e.times(c).plus(n.cross(e).times(s)).plus(n.times(n.dot(e) * (1 - c)));
        }
        Vec3 angles = start.mul(Skeleton.Mat4.of(columns[0], columns[1], columns[2], Vec3.ZERO))
                .eulerXYZDegrees();
        return nearest(angles.minus(base), base, to);
    }

    private static Skeleton.Mat4 turn(Vec3 degrees) {
        return new Skeleton.Mat4().rotateXYZ(Math.toRadians(degrees.x()),
                Math.toRadians(degrees.y()), Math.toRadians(degrees.z()));
    }

    private static Vec3 wrap(Vec3 angle, Vec3 near) {
        return new Vec3(wrap(angle.x(), near.x()), wrap(angle.y(), near.y()),
                wrap(angle.z(), near.z()));
    }

    private static double wrap(double angle, double near) {
        return angle - 360 * Math.rint((angle - near) / 360);
    }
}
