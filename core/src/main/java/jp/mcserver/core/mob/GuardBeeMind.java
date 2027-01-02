package jp.mcserver.core.mob;

/**
 * 番蜂が何をするかの判断。1tickに1回 {@link #tick} を呼ぶ。
 *
 * <p>位置や地形は持たない。「獲物が見えるか」「どれだけ離れているか」だけを受け取り、
 * 追うか、拳を振るか、当てるかを決める。
 */
public final class GuardBeeMind {

    /** 見えなくなってから諦めるまでの時間（tick）。 */
    static final int PATIENCE = 200;

    /** その tick にすること。 */
    public enum Act {
        /** 巣のまわりを漂う。 */
        WANDER,
        /** 獲物を追う。 */
        CHASE,
        /** 拳を振り始めた。 */
        SWING,
        /** 拳が届く瞬間。間合いに居れば当てる。 */
        STRIKE,
        /** 獲物を諦めた。 */
        GIVE_UP
    }

    private int time;
    private int unseen;
    private int swing = -1;
    private int nextPunch;
    private boolean left;
    private double alert;

    /**
     * @param target  獲物がいるか
     * @param seen    獲物が見えているか
     * @param flat    獲物までの水平の距離
     * @param height  獲物との高さの差
     */
    public Act tick(boolean target, boolean seen, double flat, double height) {
        time++;
        alert += ((target ? 1 : 0) - alert) * 0.15;
        if (swing >= 0 && ++swing >= GuardBee.PUNCH_LENGTH) {
            swing = -1;
        }
        if (!target) {
            unseen = 0;
            return Act.WANDER;
        }
        unseen = seen ? 0 : unseen + 1;
        if (unseen > PATIENCE || flat > GuardBee.LOSE) {
            unseen = 0;
            return Act.GIVE_UP;
        }
        if (swing == GuardBee.PUNCH_HIT) {
            return seen && reaches(GuardBee.REACH_HIT, flat, height) ? Act.STRIKE : Act.CHASE;
        }
        if (swing < 0 && time >= nextPunch && seen
                && reaches(GuardBee.REACH_START, flat, height)) {
            swing = 0;
            left = !left;
            nextPunch = time + GuardBee.PUNCH_INTERVAL;
            return Act.SWING;
        }
        return Act.CHASE;
    }

    private static boolean reaches(double reach, double flat, double height) {
        return flat <= reach && Math.abs(height) <= GuardBee.REACH_HEIGHT;
    }

    /** いまの動き。 */
    public GuardBeeBody.Motion motion(double pace, double fallen) {
        return new GuardBeeBody.Motion(time, pace, alert, fallen >= 0 ? -1 : swing, left, fallen);
    }

    public int time() {
        return time;
    }

    /** 拳を振っている途中か。 */
    public boolean swinging() {
        return swing >= 0;
    }
}
