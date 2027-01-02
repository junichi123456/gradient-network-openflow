package jp.mcserver.core.raid;

/**
 * 織女が張った糸1本（`raid_species.md` §5）。糸そのものは無害で、当たり判定を持たない。
 *
 * @param source 張った技
 * @param from   星と月が走り出す側の端
 */
public record Strand(int id, Eminence source, Vec3 from, Vec3 to) {

    public double length() {
        return to.minus(from).length();
    }

    /**
     * もう1本の糸との、最も近い所。
     *
     * @param here この糸の上の位置（0から1）
     * @param there 相手の糸の上の位置（0から1）
     * @param gap 2本のあいだの距離（ブロック）
     */
    public record Crossing(double here, double there, double gap) {
    }

    public Crossing crossing(Strand other) {
        Vec3 u = to.minus(from);
        Vec3 v = other.to.minus(other.from);
        Vec3 w = from.minus(other.from);
        double a = u.dot(u);
        double b = u.dot(v);
        double c = v.dot(v);
        double d = u.dot(w);
        double e = v.dot(w);
        double flat = a * c - b * b;
        double s = flat < 1e-9 * a * c ? 0.5 : clamp((b * e - c * d) / flat);
        double t = clamp((b * s + e) / c);
        s = clamp((b * t - d) / a);
        return new Crossing(s, t, from.lerp(to, s).minus(other.from.lerp(other.to, t)).length());
    }

    private static double clamp(double t) {
        return Math.max(0, Math.min(1, t));
    }
}
