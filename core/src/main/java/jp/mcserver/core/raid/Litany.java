package jp.mcserver.core.raid;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.random.RandomGenerator;

/**
 * 不帰の巡礼者の、鈴の並び（`raid_species.md` §4）。
 *
 * <p>迎鈴か還鳴のひと続きのあとには、必ず冥響が続く。時計は {@link #tick()} を
 * 1tickに1回呼ぶことで進み、{@link Toll#BEAT_TICKS} ごとに次の鈴へ移る。
 */
public final class Litany {

    /** 段階。葬列の人数と、技の激しさを決める。 */
    public enum Movement {
        /** 遠鈴。 */
        DISTANT,
        /** 葬列。 */
        PROCESSION,
        /** 不帰。 */
        NO_RETURN
    }

    /** 人を動かす鈴が、同じ種類で続いてよいひと続きの数。偏りすぎを防ぐ。 */
    public static final int MAX_SAME_RUNS = 2;

    private final RandomGenerator random;
    private final Deque<Toll> coming = new ArrayDeque<>();
    private Toll current = Toll.UNDERTONE;
    private Toll lastBell;
    private int sameRuns;
    private int tick = -1;

    public Litany(RandomGenerator random) {
        this.random = random;
        // 始まりは冥響だけを鳴らし、拍を覚える時間にする
        add(Toll.UNDERTONE);
        current = coming.poll();
    }

    /** 1tick 進める。 */
    public void tick() {
        tick++;
        if (tick >= Toll.BEAT_TICKS) {
            tick = 0;
            current = coming.poll();
        }
        if (coming.isEmpty()) {
            compose();
        }
    }

    private void compose() {
        Toll bell = random.nextBoolean() ? Toll.WELCOME : Toll.RETURN;
        if (bell == lastBell && sameRuns >= MAX_SAME_RUNS) {
            bell = bell == Toll.WELCOME ? Toll.RETURN : Toll.WELCOME;
        }
        sameRuns = bell == lastBell ? sameRuns + 1 : 1;
        lastBell = bell;
        add(bell);
        add(Toll.UNDERTONE);
    }

    private void add(Toll toll) {
        int beats = toll.least() + random.nextInt(toll.most() - toll.least() + 1);
        for (int i = 0; i < beats; i++) {
            coming.add(toll);
        }
    }

    /** 拍の頭からの長さ（tick）。0 の tick に鳴る。 */
    public int sinceBeat() {
        return Math.max(0, tick);
    }

    /** いまの拍の鈴。 */
    public Toll toll() {
        return current;
    }

    /** 次の拍の鈴。身振りの備えに使う。 */
    public Toll next() {
        return coming.isEmpty() ? Toll.UNDERTONE : coming.peek();
    }
}
