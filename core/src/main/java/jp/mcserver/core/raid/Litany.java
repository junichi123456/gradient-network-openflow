package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * 不帰の巡礼者の、拍と並びの進み（`raid_species.md` §4）。
 *
 * <p>呼び（並びを示す） → 返し（同じ並びで判定が来る） → 間（何も来ない）を繰り返す。
 * すべて {@link Toll#BEAT_TICKS} の拍に揃い、どの段階でも速さは変わらない。
 * 時計は {@link #tick()} を1tickに1回呼ぶことで進む。
 */
public final class Litany {

    /** いま何をしているか。 */
    public enum Part {
        /** 間。何も来ない。 */
        REST,
        /** 呼び。並びを示す。まだ危険は無い。 */
        CALL,
        /** 返し。並びのとおりに判定が来る。 */
        ANSWER
    }

    /** 段階ごとの鈴の使い方。 */
    public enum Movement {
        /** 遠鈴。4拍のうち2拍。高い鈴と、止む。 */
        DISTANT(2, EnumSet.of(Toll.HIGH, Toll.STILL), true),
        /** 葬列。4拍のうち3拍。低い鈴が加わる。 */
        PROCESSION(3, EnumSet.of(Toll.HIGH, Toll.LOW, Toll.STILL), true),
        /** 不帰。4拍すべて。鈴の音が消える。 */
        NO_RETURN(4, EnumSet.of(Toll.HIGH, Toll.LOW, Toll.STILL), false);

        private final int tolls;
        private final Set<Toll> kinds;
        private final boolean audible;

        Movement(int tolls, Set<Toll> kinds, boolean audible) {
            this.tolls = tolls;
            this.kinds = kinds;
            this.audible = audible;
        }

        /** 4拍のうち、判定の来る拍の数。 */
        public int tolls() {
            return tolls;
        }

        public Set<Toll> kinds() {
            return Set.copyOf(kinds);
        }

        /** 鈴の音が聞こえるか。 */
        public boolean audible() {
            return audible;
        }
    }

    /** ふだんの呼びと返しの長さ（拍）。 */
    public static final int BEATS = 4;
    /** 名呼びの長さと、そのうち判定の来る拍の数。 */
    public static final int NAMING_BEATS = 8;
    public static final int NAMING_TOLLS = 6;
    /** 間の長さ（拍）。 */
    public static final int REST_BEATS = 3;
    /** 名呼びの前に置く間（拍）。段階が変わったことを読む時間である。 */
    public static final int NAMING_REST_BEATS = 3;
    /** 同じ鈴が続いてよい上限。 */
    public static final int MAX_RUN = 2;

    private final RandomGenerator random;
    private Movement movement = Movement.DISTANT;
    private Part part = Part.REST;
    private int tick = -1;
    private int length = REST_BEATS * Toll.BEAT_TICKS;
    private List<Toll> pattern = List.of();
    private boolean naming;
    private boolean namingNext;
    private int rests;
    /** 次の呼びの並び。身振りの備えのため、呼びの半拍前に決める。 */
    private List<Toll> next;

    public Litany(RandomGenerator random) {
        this.random = random;
    }

    /**
     * 1tick 進める。
     *
     * @param enraged 激昂しているか。次の呼びから空の拍が無くなる
     */
    public void tick(boolean enraged) {
        tick++;
        if (part == Part.REST && next == null && remaining() <= Toll.BEAT_TICKS / 2) {
            next = namingNext
                    ? compose(NAMING_BEATS, NAMING_TOLLS, Movement.NO_RETURN.kinds, true, pattern)
                    : compose(BEATS, enraged ? BEATS : movement.tolls, movement.kinds, false, pattern);
        }
        if (tick < length) {
            return;
        }
        tick = 0;
        switch (part) {
            case REST -> {
                part = Part.CALL;
                naming = namingNext;
                namingNext = false;
                pattern = next;
                next = null;
                length = pattern.size() * Toll.BEAT_TICKS;
            }
            case CALL -> part = Part.ANSWER;
            case ANSWER -> rest(REST_BEATS);
        }
    }

    private void rest(int beats) {
        part = Part.REST;
        tick = 0;
        length = beats * Toll.BEAT_TICKS;
        rests++;
    }

    /** 段階が変わった。いまの並びを捨て、短い間のあと名呼びを始める。 */
    public void nameThem(Movement next) {
        this.movement = next;
        this.next = null;
        namingNext = true;
        rest(NAMING_REST_BEATS);
    }

    /** 間を、いまから少なくとも {@code ticks} 残るように延ばす。拍には揃えたままにする。 */
    public void linger(int ticks) {
        if (part != Part.REST) {
            return;
        }
        int needed = tick + ticks;
        int beats = (needed + Toll.BEAT_TICKS - 1) / Toll.BEAT_TICKS;
        length = Math.max(length, beats * Toll.BEAT_TICKS);
    }

    public Movement movement() {
        return movement;
    }

    public Part part() {
        return part;
    }

    /** いまの部分に入ってからの時間（tick）。0 が最初の拍の頭である。 */
    public int elapsed() {
        return Math.max(0, tick);
    }

    /** いまの部分の残り（tick）。 */
    public int remaining() {
        return length - elapsed();
    }

    /** 名呼びの呼びか返しの最中か。 */
    public boolean naming() {
        return naming && part != Part.REST;
    }

    /** 次の呼びが名呼びか。 */
    public boolean namingNext() {
        return namingNext;
    }

    /** これまでに終えた返しの数。 */
    public int rests() {
        return rests;
    }

    /** いまの並び。間のあいだは、終わったばかりの並びである。 */
    public List<Toll> pattern() {
        return pattern;
    }

    /** いま何拍めか（0 から）。 */
    public int beat() {
        return elapsed() / Toll.BEAT_TICKS;
    }

    /** 拍の頭から何tickか。 */
    public int sinceBeat() {
        return elapsed() % Toll.BEAT_TICKS;
    }

    /** いちばん近い拍の頭まで、前後何tickか。 */
    public int offBeat() {
        int since = sinceBeat();
        return Math.min(since, Toll.BEAT_TICKS - since);
    }

    /** {@code beat} 拍めに鳴る鈴。間では空の拍とする。 */
    public Toll tollAt(int beat) {
        return part == Part.REST || beat < 0 || beat >= pattern.size() ? Toll.EMPTY : pattern.get(beat);
    }

    /**
     * 体の動きを合わせる拍の鈴。拍の頭の半拍前から半拍後までを1つの動きとするため、
     * 間と呼びの最後の半拍からは、次の最初の鈴に備える。
     */
    public Toll gesture() {
        int nearest = (elapsed() + Toll.BEAT_TICKS / 2) / Toll.BEAT_TICKS;
        if (part == Part.REST) {
            return next != null && remaining() <= Toll.BEAT_TICKS / 2 ? next.get(0) : Toll.EMPTY;
        }
        return part == Part.CALL && nearest >= pattern.size() ? pattern.get(0) : tollAt(nearest);
    }

    /**
     * 並びを作る。<b>同じ鈴は {@link #MAX_RUN} 拍までしか続かず</b>、直前と同じ並びにはならない。
     *
     * @param every {@code kinds} をすべて1回は使うか
     */
    List<Toll> compose(int beats, int tolls, Set<Toll> kinds, boolean every, List<Toll> before) {
        List<Toll> usable = List.copyOf(EnumSet.copyOf(kinds));
        while (true) {
            List<Toll> made = new ArrayList<>();
            for (int i = 0; i < tolls; i++) {
                made.add(usable.get(random.nextInt(usable.size())));
            }
            for (int i = tolls; i < beats; i++) {
                made.add(random.nextInt(made.size() + 1), Toll.EMPTY);
            }
            if (fair(made) && !made.equals(before) && (!every || made.containsAll(kinds))) {
                return List.copyOf(made);
            }
        }
    }

    /** 同じ鈴が続きすぎないか。 */
    static boolean fair(List<Toll> pattern) {
        int run = 0;
        for (int i = 0; i < pattern.size(); i++) {
            run = i > 0 && pattern.get(i) == pattern.get(i - 1) ? run + 1 : 1;
            if (run > MAX_RUN && pattern.get(i).asks()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 返しが揃ったか。戦場にいる人の 2/3 以上が、すべての拍を合わせたか。
     *
     * @param present 返しの最後まで戦場にいた人数
     * @param perfect そのうち、すべての拍を合わせた人数
     */
    public static boolean united(int present, int perfect) {
        return present > 0 && perfect * 3 >= present * 2;
    }
}
