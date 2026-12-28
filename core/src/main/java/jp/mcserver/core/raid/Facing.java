package jp.mcserver.core.raid;

/**
 * 体の向き（度）の寄せ方（§12.6）。0 が南、90 が西で、時計回りに増える。
 */
public final class Facing {

    private Facing() {
    }

    /** 水平の移動から向きを求める。 */
    public static double of(double dx, double dz) {
        return Math.toDegrees(Math.atan2(-dx, dz));
    }

    /**
     * 目標へ寄せる。残りが大きいうちは上限の速さで回り、近づくほど遅くなる。
     *
     * @param ratio 残り角度のうち1回で寄せる割合
     */
    public static double toward(double yaw, double target, double maxStep, double minStep,
                                double ratio) {
        double delta = normalize(target - yaw);
        if (Math.abs(delta) <= minStep) {
            return normalize(target);
        }
        double magnitude = Math.max(minStep, Math.min(Math.abs(delta) * ratio, maxStep));
        return normalize(yaw + Math.copySign(magnitude, delta));
    }

    /**
     * 曲がり続ける進行方向を追う。
     *
     * <p>{@link #toward} だけで追うと、寄せた分だけ目標が逃げて<b>いつまでも遅れて付いていく</b>
     * （体が斜めのまま滑って見える）。前回から目標が曲がった分を先に足して、遅れを消す。
     *
     * @param before 前回の進行方向
     */
    public static double follow(double yaw, double heading, double before, double maxStep,
                                double minStep, double ratio) {
        double turned = yaw + normalize(heading - before);
        double step = normalize(toward(turned, heading, maxStep, minStep, ratio) - yaw);
        return normalize(yaw + Math.max(-maxStep, Math.min(maxStep, step)));
    }

    /** −180〜180 度へ収める。 */
    public static double normalize(double degrees) {
        double folded = degrees % 360;
        if (folded > 180) {
            folded -= 360;
        }
        if (folded < -180) {
            folded += 360;
        }
        return folded;
    }
}
