package jp.mcserver.core.raid;

/** 3成分のベクトル。位置・回転（度）・拡縮に用いる。 */
public record Vec3(double x, double y, double z) {

    public static final Vec3 ZERO = new Vec3(0, 0, 0);
    public static final Vec3 ONE = new Vec3(1, 1, 1);

    /** 線形補間。 */
    public Vec3 lerp(Vec3 to, double t) {
        return new Vec3(x + (to.x - x) * t, y + (to.y - y) * t, z + (to.z - z) * t);
    }

    public Vec3 plus(Vec3 other) {
        return new Vec3(x + other.x, y + other.y, z + other.z);
    }

    public Vec3 minus(Vec3 other) {
        return new Vec3(x - other.x, y - other.y, z - other.z);
    }

    public Vec3 times(double k) {
        return new Vec3(x * k, y * k, z * k);
    }

    public double dot(Vec3 other) {
        return x * other.x + y * other.y + z * other.z;
    }

    public Vec3 cross(Vec3 other) {
        return new Vec3(y * other.z - z * other.y, z * other.x - x * other.z,
                x * other.y - y * other.x);
    }

    public double length() {
        return Math.sqrt(dot(this));
    }

    /** 長さ1の同じ向き。長さが0なら {@link #ZERO} のまま返す。 */
    public Vec3 unit() {
        double length = length();
        return length < 1e-12 ? ZERO : times(1 / length);
    }

    /** {@code axis}（長さ1）に直交する成分の向き。平行なら {@code fallback} を使う。 */
    public Vec3 perpendicularTo(Vec3 axis, Vec3 fallback) {
        Vec3 flat = minus(axis.times(dot(axis)));
        return flat.length() < 1e-3
                ? fallback.minus(axis.times(fallback.dot(axis))).unit() : flat.unit();
    }
}
