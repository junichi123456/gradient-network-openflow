package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 綻びの織女が技を出す拍（`raid_species.md` §5「技の拍」）。
 *
 * <p>すべてが1つの時計で動く。
 * <ul>
 *   <li>糸を張る技: {@link #LAY_TICKS} ごとに、無作為に1つ</li>
 *   <li>星: 糸が出た瞬間に走る糸が光り、1秒後（{@link Luminary.Kind#warn}）に走る。毎回かならず出る</li>
 *   <li>糸を渡る月: 第二形態から、{@link #MOON_EVERY} 回に1回、星と一緒に出る</li>
 *   <li>スポットライト: 糸を {@link #LURE_EVERY} 回張るごとに1回、星が走り出したあとに構える</li>
 * </ul>
 */
public final class WeaverRite {

    /** 糸を張る間隔（3秒）。 */
    public static final int LAY_TICKS = 60;
    /** 糸を渡る月が加わる間隔（回）。 */
    public static final int MOON_EVERY = 3;
    /** スポットライトを挟む間隔（回）と、糸が出てから構えるまで（tick）。 */
    public static final int LURE_EVERY = 8;
    public static final int LURE_DELAY = 24;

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

        /** 身振りを見せる優先の度合い。役の重い順（誘う・走らせる・張る）で、月は星より先に見せる。 */
        int weight() {
            return skill.role().ordinal() * 2 + (skill == Eminence.MOONLIGHT ? 1 : 0);
        }
    }

    private final RandomGenerator random;
    private final List<Cast> casts = new ArrayList<>();
    private int layIn = LAY_TICKS;
    private int lureIn = -1;
    private int laid;

    public WeaverRite(RandomGenerator random) {
        this.random = random;
    }

    private static List<Eminence> lays(int form) {
        return form == 0 ? List.of(Eminence.SUNLIGHT, Eminence.TWILIGHT)
                : List.of(Eminence.SUNLIGHT, Eminence.TWILIGHT, Eminence.NIGHTLIGHT, Eminence.DAYLIGHT);
    }

    /**
     * 1tick 進める。
     *
     * @param ready 狙う相手がいるか。いなければ時計は止まる
     * @return この tick に起きたこと。糸が出た直後に、星（と月）の発動が続く
     */
    public List<Beat> tick(int form, boolean ready) {
        List<Beat> beats = new ArrayList<>();
        boolean out = false;
        for (Iterator<Cast> each = casts.iterator(); each.hasNext();) {
            Cast cast = each.next();
            cast.tick++;
            if (cast.tick == cast.skill.release()) {
                beats.add(new Beat(cast.skill, true));
                out |= cast.skill.role() == Eminence.Role.LAY;
            }
            if (cast.tick >= cast.skill.length()) {
                each.remove();
            }
        }
        if (out) {
            laid++;
            if (form > 0 && laid % MOON_EVERY == 0) {
                // 月は遅く長く残る。星より先に糸を選ばせ、逃げ場の勘定に入れる
                begin(Eminence.MOONLIGHT, beats);
            }
            begin(Eminence.STARLIGHT, beats);
            if (laid % LURE_EVERY == 0) {
                lureIn = LURE_DELAY;
            }
        }
        if (!ready) {
            return beats;
        }
        if (--layIn <= 0) {
            layIn = LAY_TICKS;
            List<Eminence> choice = lays(form);
            begin(choice.get(random.nextInt(choice.size())), beats);
        }
        if (lureIn >= 0 && lureIn-- == 0) {
            begin(Eminence.SPOTLIGHT, beats);
        }
        return beats;
    }

    private void begin(Eminence skill, List<Beat> beats) {
        casts.add(new Cast(skill));
        beats.add(new Beat(skill, false));
    }

    /** 弱点が開いたときに、出しかけの技を取りやめる。時計は、開いているあいだ止めておく。 */
    public void drop() {
        casts.clear();
    }

    /** 段階が変わったときに、時計をはじめへ戻す。{@code rest} だけ糸が止む。 */
    public void restart(int rest) {
        casts.clear();
        layIn = rest;
        lureIn = -1;
        laid = 0;
    }

    private Cast shown() {
        Cast best = null;
        for (Cast cast : casts) {
            if (best == null || cast.weight() >= best.weight()) {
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

    /** 次に糸を張るまで（tick）。 */
    public int layIn() {
        return layIn;
    }

    /** この段階で、糸を張った回数。 */
    public int laid() {
        return laid;
    }
}
