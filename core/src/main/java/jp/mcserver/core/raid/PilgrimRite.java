package jp.mcserver.core.raid;

import java.util.random.RandomGenerator;

/**
 * 不帰の巡礼者が技を放つ順番（`raid_species.md` §4「技の一覧」）。
 *
 * <p>間 → 続けて放つ → 間、を繰り返す。間は、最後の1発から次の技の1発めまでで、構えはその終わりに含む。
 */
public final class PilgrimRite {

    /** 構えに入ってから、最初の1発まで（tick）。拍の切れ目を待っても、1拍かけて手を掲げ切れる長さにする。 */
    public static final int WINDUP_TICKS = 2 * Toll.BEAT_TICKS;
    /** 同じ技が続いてよい上限。 */
    public static final int MAX_SAME = 2;

    private final RandomGenerator random;
    private int wait;
    private Wisp.Kind kind;
    private Wisp.Kind last;
    private int same;
    private int left;
    private int next;

    public PilgrimRite(RandomGenerator random, Litany.Movement movement) {
        this.random = random;
        this.wait = delay(movement, false) - WINDUP_TICKS;
    }

    /** 技と技のあいだ（tick）。3〜6秒で、段階が進むほど短い。 */
    public static int delay(Litany.Movement movement, boolean enraged) {
        if (enraged) {
            return 60;
        }
        return switch (movement) {
            case DISTANT -> 120;
            case PROCESSION -> 90;
            case NO_RETURN -> 60;
        };
    }

    /**
     * 1tick 進める。
     *
     * @param ready 技を始めてよいか（狙う相手がいるか）
     * @return この tick に放つ弾。放たなければ null
     */
    public Wisp.Kind tick(Litany.Movement movement, boolean enraged, boolean ready) {
        if (kind == null) {
            if (wait > 0) {
                wait--;
            }
            if (wait == 0 && ready) {
                kind = random.nextBoolean() ? Wisp.Kind.SOUL : Wisp.Kind.FUNERAL;
                if (kind == last && same >= MAX_SAME) {
                    kind = kind == Wisp.Kind.SOUL ? Wisp.Kind.FUNERAL : Wisp.Kind.SOUL;
                }
                same = kind == last ? same + 1 : 1;
                last = kind;
                left = kind.count(enraged ? Litany.Movement.NO_RETURN : movement, random);
                next = WINDUP_TICKS;
            }
            return null;
        }
        if (--next > 0) {
            return null;
        }
        Wisp.Kind shot = kind;
        next = kind.interval();
        if (--left == 0) {
            kind = null;
            wait = delay(movement, enraged) - WINDUP_TICKS;
        }
        return shot;
    }

    /** 弱点が開いたときなどに、構えと残りの弾を取りやめる。 */
    public void interrupt(Litany.Movement movement, boolean enraged) {
        kind = null;
        left = 0;
        wait = delay(movement, enraged) - WINDUP_TICKS;
    }

    /** 構えているか放っている技。間なら null。 */
    public Wisp.Kind casting() {
        return kind;
    }

    /** 次の1発までの tick。 */
    public int waiting() {
        return kind == null ? wait + WINDUP_TICKS : next;
    }
}
