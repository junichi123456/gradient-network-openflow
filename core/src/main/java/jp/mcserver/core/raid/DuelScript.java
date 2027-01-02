package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;

/**
 * 格闘ゲーム版の技を tick の時間軸へ並べたもの（§12.6）。
 *
 * <p><b>振りは原作の速さのまま、構えだけを延ばす。</b>原作は最速0.1秒で当たるため、
 * そのまま写すと見てから避けられない。構えきって<b>止まる</b>時間を作り、
 * そこから一気に振ることで、予告と速さを両立させる。
 *
 * <p>時間軸は切れ目なく前から順に積む。
 */
final class DuelScript {

    /** 1tickあたりの原作のフレーム数（毎秒60フレーム ÷ 毎秒20tick）。 */
    static final double FRAMES_PER_TICK = 3;

    /** 構えに使う時間のうち、動いている割合。残りは構えきった姿勢で溜める。 */
    private static final double READY_RATIO = 0.6;

    /** 溜めているあいだに、さらに引き絞る割合。完全に止まると置物に見える。 */
    private static final double DRAW = 0.06;

    private record Span(int from, int to, DoubleFunction<DuelPose> pose) {
    }

    private final DuelPose.Style style;
    private final List<Span> spans = new ArrayList<>();
    private final List<int[]> windows = new ArrayList<>();
    private DuelPose last;
    private int end;

    DuelScript(DuelPose.Style style) {
        this.style = style;
        this.last = style.base;
    }

    /** いまの終わりの tick。 */
    int end() {
        return end;
    }

    /** 武器が当たる区間（tick）。{@link #strike} と {@link #spin} が1つずつ足す。 */
    int[] window(int index) {
        return windows.get(index);
    }

    /** 指定した姿勢へ移る。 */
    DuelScript to(int until, DuelPose target, DuelMove.Ease ease) {
        DuelPose from = last;
        DuelPose goal = target.near(from);
        return add(until, t -> from.toward(goal, ease.apply(t)), goal);
    }

    /** いまの姿勢を保つ。 */
    DuelScript hold(int until) {
        DuelPose held = last;
        return add(until, t -> held, held);
    }

    /** 構えて溜める。{@code until} で振り始める。 */
    DuelScript ready(int until, DuelPose target) {
        DuelPose from = last;
        DuelPose goal = target.near(from);
        DuelPose drawn = from.toward(goal, 1 + DRAW);
        return add(until, t -> t < READY_RATIO
                ? from.toward(goal, DuelMove.Ease.OUT.apply(t / READY_RATIO))
                : goal.toward(drawn, (t - READY_RATIO) / (1 - READY_RATIO)), drawn);
    }

    /** 技を構え、{@code start} から原作の速さで振り、振り切った姿勢を保つ。 */
    DuelScript strike(int start, DuelMove move) {
        int windup = move.windupFrame();
        DuelPose ready = move.at(windup).near(last);
        double offset = ready.get(DuelPose.Field.WA) - move.at(windup).get(DuelPose.Field.WA);
        double other = ready.get(DuelPose.Field.WB) - move.at(windup).get(DuelPose.Field.WB);
        ready(start, move.at(windup));
        DuelPose drawn = last;
        int until = start + ticks(Math.max(move.followFrame(), move.hitTo()) - windup);
        int from = start;
        add(until, t -> {
            double frame = windup + t * (until - from) * FRAMES_PER_TICK;
            DuelPose pose = turned(move.at(frame), offset, other);
            // 引き絞ったぶんは、振り始めの1tickで解く
            double release = Math.max(0, 1 - t * (until - from));
            return pose.toward(drawn, release);
        }, turned(move.at(windup + (until - start) * FRAMES_PER_TICK), offset, other));
        windows.add(new int[] {
                start + Math.max(1, (int) ((move.hitFrom() - windup) / FRAMES_PER_TICK)),
                start + ticks(move.hitTo() - windup)});
        return this;
    }

    /**
     * 技を構え、{@code start} から体ごと {@code turns} 回転しながら振り切る。
     *
     * <p>原作は0.2秒で2回転するが、毎秒20回しか姿勢を送れないサーバーでは1回の更新で
     * 半回転に達し、逆回りに見えてしまう。<b>回る技だけは振りも延ばす。</b>
     */
    DuelScript spin(int start, DuelMove move, int turns, int ticks) {
        ready(start, move.at(move.windupFrame()));
        DuelPose from = last;
        DuelPose goal = move.at(move.followFrame()).with(DuelPose.Field.SPIN, 360 * turns);
        // 終わり際だけ緩める
        add(start + ticks, t -> from.toward(goal, 1 - Math.pow(1 - t, 1.25)), goal);
        windows.add(new int[] {start + 1, start + ticks - 1});
        return this;
    }

    /** 振り切った姿勢を {@code hold} tick 見せてから構えへ戻り、終わる。 */
    DuelScript recover(int hold, int ticks) {
        hold(end + hold);
        return to(end + ticks, style.base, DuelMove.Ease.SMOOTH);
    }

    /** 指定した tick の姿勢。 */
    DuelPose at(int tick) {
        for (Span span : spans) {
            if (tick <= span.to()) {
                return span.pose().apply((double) (tick - span.from()) / (span.to() - span.from()));
            }
        }
        return last;
    }

    private DuelScript add(int until, DoubleFunction<DuelPose> pose, DuelPose finish) {
        if (until < end) {
            throw new IllegalArgumentException("時間軸が戻っている: " + end + " → " + until);
        }
        if (until > end) {
            spans.add(new Span(end, until, pose));
        }
        end = until;
        last = finish;
        return this;
    }

    private static DuelPose turned(DuelPose pose, double offset, double other) {
        return pose.with(DuelPose.Field.WA, pose.get(DuelPose.Field.WA) + offset)
                .with(DuelPose.Field.WB, pose.get(DuelPose.Field.WB) + other);
    }

    private static int ticks(double frames) {
        return Math.max(1, (int) Math.ceil(frames / FRAMES_PER_TICK - 1e-9));
    }
}
