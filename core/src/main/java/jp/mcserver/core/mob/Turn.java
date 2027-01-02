package jp.mcserver.core.mob;

import jp.mcserver.core.raid.Vec3;

/** 回転（四元数）。表示エンティティへそのまま渡せる形で姿勢を計算するために使う。 */
public record Turn(double x, double y, double z, double w) {

    public static final Turn NONE = new Turn(0, 0, 0, 1);

    /** 軸まわりの回転（度）。軸は長さ1。 */
    public static Turn about(double ax, double ay, double az, double degrees) {
        double half = Math.toRadians(degrees) / 2;
        double s = Math.sin(half);
        return new Turn(ax * s, ay * s, az * s, Math.cos(half));
    }

    /** Z・Y・X の順に回す（度）。 */
    public static Turn xyz(Vec3 degrees) {
        return about(1, 0, 0, degrees.x()).then(about(0, 1, 0, degrees.y()))
                .then(about(0, 0, 1, degrees.z()));
    }

    /** この回転の内側に {@code inner} を重ねる（先に {@code inner} で回る）。 */
    public Turn then(Turn inner) {
        return new Turn(
                w * inner.x + x * inner.w + y * inner.z - z * inner.y,
                w * inner.y - x * inner.z + y * inner.w + z * inner.x,
                w * inner.z + x * inner.y - y * inner.x + z * inner.w,
                w * inner.w - x * inner.x - y * inner.y - z * inner.z);
    }

    /** 点を回す。 */
    public Vec3 apply(Vec3 p) {
        Vec3 q = new Vec3(x, y, z);
        Vec3 t = q.cross(p).times(2);
        return p.plus(t.times(w)).plus(q.cross(t));
    }
}
