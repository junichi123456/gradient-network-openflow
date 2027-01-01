package jp.mcserver.core.raid;

/**
 * プレイヤーの体の向き。
 *
 * <p><b>体の向きは通信で届かない。</b>見る側のクライアントが、頭の向きと動いた方向から毎tick
 * 組み立てている。背に負う飾りを体に合わせるため、同じ計算をここで行う。
 */
public final class BodyYaw {

    /** 頭と体がこれより大きくずれると、体が引かれて回る（度）。 */
    private static final double MAX_TWIST = 50;

    private double body;
    private double x;
    private double z;

    public BodyYaw(double headYaw, double x, double z) {
        this.body = headYaw;
        this.x = x;
        this.z = z;
    }

    /**
     * 1tick進める。
     *
     * @param swinging 腕を振っているか。振るあいだ、体は頭の向きを向く
     * @return 体の向き（度）
     */
    public double tick(double headYaw, double newX, double newZ, boolean swinging) {
        double dx = newX - x;
        double dz = newZ - z;
        x = newX;
        z = newZ;
        double goal = body;
        if (dx * dx + dz * dz > 0.0025) {
            double heading = Math.toDegrees(Math.atan2(dz, dx)) - 90;
            double off = Math.abs(wrap(headYaw) - wrap(heading));
            // 後ずさりのときは、背中の側へ進んでいるものとして扱う
            goal = off > 95 && off < 265 ? heading - 180 : heading;
        }
        if (swinging) {
            goal = headYaw;
        }
        body += wrap(goal - body) * 0.3;
        double twist = wrap(headYaw - body);
        if (Math.abs(twist) > MAX_TWIST) {
            body += twist - Math.signum(twist) * MAX_TWIST;
        }
        return body;
    }

    /**
     * 馬などに乗っているあいだの1tick。体は乗り物の向きを向き、首が大きく回ると少しつられる。
     *
     * @return 体の向き（度）
     */
    public double ride(double headYaw, double newX, double newZ, double mountYaw) {
        x = newX;
        z = newZ;
        double twist = Math.clamp(wrap(headYaw - mountYaw), -85, 85);
        body = wrap(headYaw - twist + (Math.abs(twist) > 50 ? twist * 0.2 : 0));
        return body;
    }

    /** −180〜180 に収める。 */
    public static double wrap(double degrees) {
        double turned = degrees % 360;
        return turned >= 180 ? turned - 360 : turned < -180 ? turned + 360 : turned;
    }
}
