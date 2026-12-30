package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 綻びの織女が技を出す拍（`raid_species.md` §5「技の拍」）。
 *
 * <p>糸を張る技と攻撃技は、<b>別々の時計</b>で自動的に出る。
 * <ul>
 *   <li>糸を張る技: {@link #LAY_TICKS} ごとに、無作為に1つ</li>
 *   <li>攻撃技: {@link #RUN_TICKS} ごと。発動のたびに {@link #CHAIN_CHANCE} で続くかを決め、続くなら
 *       {@link #CHAIN_TICKS} 後にもう一度。最大 {@link #CHAIN_LIMIT} 回で、最後の発動からまた数え直す</li>
 *   <li>{@link #CHAIN_LIMIT} 回まで続いたら、走り終えたところで手が止まる（{@link #exhausted}）</li>
 *   <li>スポットライト: 攻撃が {@link #LURE_EVERY} 巡するごとに、巡の終わりに1回</li>
 * </ul>
 */
public final class WeaverRite {

    /** 糸を張る技の間隔（3秒）。 */
    public static final int LAY_TICKS = 60;
    /** 攻撃技の、最後の発動から次の発動まで（5秒）。 */
    public static final int RUN_TICKS = 100;
    /** 連続する攻撃技の間隔（1.4秒）。 */
    public static final int CHAIN_TICKS = 28;
    public static final double CHAIN_CHANCE = 0.6;
    public static final int CHAIN_LIMIT = 4;
    /** スポットライトを挟む巡の間隔と、最後の発動から構えるまで。 */
    public static final int LURE_EVERY = 3;
    public static final int LURE_DELAY = 36;

    /** 出し切ってから手が止まるまで、星と月が走り終えるのを待つ上限（tick）。 */
    public static final int EXHAUST_LIMIT = 70;

    /** 技に起きたこと。{@code released} なら糸が出る・覆い始める瞬間、そうでなければ発動した瞬間。 */
    public record Beat(Eminence skill, boolean released) {
    }

    /** 発動した技1つ。身振りが隠れても、糸は決まった時に出る。 */
    private static final class Cast {
        final Eminence skill;
        int tick;

        Cast(Eminence skill) {
            this.skill = skill;
        }
    }

    private final RandomGenerator random;
    private final List<Cast> casts = new ArrayList<>();
    private int layIn = LAY_TICKS;
    private int runIn = RUN_TICKS;
    private int lureIn = -1;
    private int chain;
    private int rounds;
    private int sinceLast = -1;
    private boolean exhausted;

    public WeaverRite(RandomGenerator random) {
        this.random = random;
    }

    private static List<Eminence> lays(int form) {
        return form == 0 ? List.of(Eminence.SUNLIGHT, Eminence.TWILIGHT)
                : List.of(Eminence.SUNLIGHT, Eminence.TWILIGHT, Eminence.NIGHTLIGHT, Eminence.DAYLIGHT);
    }

    private static List<Eminence> runs(int form) {
        return form == 0 ? List.of(Eminence.STARLIGHT) : List.of(Eminence.STARLIGHT, Eminence.MOONLIGHT);
    }

    /**
     * 1tick 進める。
     *
     * @param ready 狙う相手がいるか。いなければ時計は止まる
     * @param idle  まだ何も走っていない糸の数。1本も無いあいだ、攻撃技は次の糸を待つ
     * @param busy  星か月が走っているか
     * @return この tick に起きたこと
     */
    public List<Beat> tick(int form, boolean ready, int idle, boolean busy) {
        List<Beat> beats = new ArrayList<>();
        for (Iterator<Cast> each = casts.iterator(); each.hasNext();) {
            Cast cast = each.next();
            cast.tick++;
            if (cast.tick == cast.skill.release()) {
                beats.add(new Beat(cast.skill, true));
            }
            if (cast.tick >= cast.skill.length()) {
                each.remove();
            }
        }
        if (sinceLast >= 0 && ++sinceLast > 1 && (!busy || sinceLast >= EXHAUST_LIMIT)) {
            sinceLast = -1;
            exhausted = true;
        }
        if (!ready) {
            return beats;
        }
        if (--layIn <= 0) {
            layIn = LAY_TICKS;
            begin(pick(lays(form)), beats);
        }
        runIn = Math.max(0, runIn - 1);
        if (runIn == 0 && idle > 0) {
            begin(pick(runs(form)), beats);
            chain++;
            boolean goesOn = chain < CHAIN_LIMIT && random.nextDouble() < CHAIN_CHANCE;
            runIn = goesOn ? CHAIN_TICKS : RUN_TICKS;
            if (chain == CHAIN_LIMIT) {
                // 出し切った巡は手が止まる。スポットライトとは重ねず、次の巡へ回す
                sinceLast = 0;
            } else if (!goesOn && ++rounds >= LURE_EVERY) {
                rounds = 0;
                lureIn = LURE_DELAY;
            }
            chain = goesOn ? chain : 0;
        }
        if (lureIn >= 0 && lureIn-- == 0) {
            begin(Eminence.SPOTLIGHT, beats);
        }
        return beats;
    }

    /** 攻撃を出し切って、手が止まったか。1回だけ true を返す。 */
    public boolean exhausted() {
        boolean now = exhausted;
        exhausted = false;
        return now;
    }

    private Eminence pick(List<Eminence> choice) {
        return choice.get(random.nextInt(choice.size()));
    }

    private void begin(Eminence skill, List<Beat> beats) {
        casts.add(new Cast(skill));
        beats.add(new Beat(skill, false));
    }

    /** 弱点が開いたときに、出しかけの技を取りやめる。時計は、開いているあいだ止めておく。 */
    public void drop() {
        casts.clear();
    }

    /** 段階が変わったときに、時計をはじめへ戻す。{@code rest} だけ、攻撃も糸も止む。 */
    public void restart(int rest) {
        casts.clear();
        layIn = rest;
        runIn = rest + RUN_TICKS - LAY_TICKS;
        lureIn = -1;
        chain = 0;
        rounds = 0;
        sinceLast = -1;
        exhausted = false;
    }

    private Cast shown() {
        Cast best = null;
        for (Cast cast : casts) {
            // 役の重い順（誘う・走らせる・張る）、同じなら新しいほうの身振りを見せる
            if (best == null || cast.skill.role().ordinal() >= best.skill.role().ordinal()) {
                best = cast;
            }
        }
        return best;
    }

    /** いま身振りを見せる技。なければ null。 */
    public Eminence casting() {
        Cast cast = shown();
        return cast == null ? null : cast.skill;
    }

    /** 見せている身振りの、発動してからの tick。 */
    public int castTick() {
        Cast cast = shown();
        return cast == null ? 0 : cast.tick;
    }

    /** 次に糸を張るまで、次に攻撃するまで（tick）と、いま何連続めまで出したか。 */
    public int layIn() {
        return layIn;
    }

    public int runIn() {
        return runIn;
    }

    public int chain() {
        return chain;
    }
}
