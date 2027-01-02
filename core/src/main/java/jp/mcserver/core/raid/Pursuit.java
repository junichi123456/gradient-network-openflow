package jp.mcserver.core.raid;

/**
 * 武器を振る技のあいだ、相手へほんの少しずつにじり寄る決まり（全種共通）。
 *
 * <p>足を止めて振る技は、半歩下がるだけで空を切る。構えから振り終わりまで少しずつ前へ出て、間合いを保つ。
 * 人の歩きの4分の1より遅いので、下がる・背中へ回るという避け方はそのまま通る。
 */
public final class Pursuit {

    /** にじり寄る速さ（ブロック毎tick）。1秒で1ブロックである。 */
    public static final double BLOCKS_PER_TICK = 0.05;

    /** 振っているあいだに向きを直してよい速さ（度毎tick）。 */
    public static final double TURN_DEGREES_PER_TICK = 1.0;

    /** 体の正面から左右へこの角度の内に居る相手へだけ、にじり寄る（度）。背中の相手へは後ずさりになる。 */
    public static final double FRONT_DEGREES = 75;

    private Pursuit() {
    }

    /**
     * このtickに前へ出る量（ブロック）。
     *
     * <p>走る・跳ぶ・回旋する技は自分の足で動くので足さない。振り終わったあとの隙では止まる。
     */
    public static double blocks(MotionSpec motion, int tick) {
        if (motion.charge().isPresent() || motion.leap().isPresent() || motion.orbit().isPresent()) {
            return 0;
        }
        int last = motion.damageWindows().stream().mapToInt(MotionSpec.DamageWindow::toTick).max().orElse(-1);
        return tick <= last ? BLOCKS_PER_TICK : 0;
    }
}
