package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import jp.mcserver.core.raid.DuelPose.Field;

/**
 * ひと続きの立ち回りを、tick の時間軸に直接書くための部品（`raid_species.md` §6「振り付けの決まり」）。
 *
 * <p>{@link DuelScript} は原作の技を1つずつ並べる。こちらは<b>技と技のつなぎまで含めて1つの流れとして</b>書く。
 * 前の振りの終わりが、そのまま次の溜めになる。
 *
 * <p>姿勢の差分だけを書けば、次の3つは自動で付く。
 * <ul>
 *   <li><b>遅れ</b> — 足と腰が先に動き、胴、腕、切っ先の順に続く</li>
 *   <li><b>行き過ぎと戻り</b> — 振り切った勢いで少し行き過ぎてから、落ち着く</li>
 *   <li><b>踏み出し</b> — 足の置き場所が変わるとき、床を擦らずに持ち上がる</li>
 * </ul>
 */
final class DuelPhrase {

    /** 溜めのうち、勢いよく引く時間の割合。残りは、じりじりと引き絞り続ける。 */
    private static final double SNAP = 0.55;
    /** 勢いよく引く分で進む割合。 */
    private static final double SNAPPED = 0.80;
    /** 振り切ったあと、行き過ぎる大きさ（最後の1tickの動きに対する割合）。 */
    private static final double OVERSHOOT = 0.30;
    /** 足を踏み出すとき、持ち上げる高さの上限。 */
    private static final double STEP_LIFT = 0.20;

    private record Span(double from, double to, DoubleFunction<DuelPose> pose) {
    }

    private final DuelPose.Style style;
    private final List<Span> spans = new ArrayList<>();
    private final List<MotionSpec.DamageWindow> windows = new ArrayList<>();
    private DuelPose last;
    /** 最後の1tickで動いた向き。行き過ぎに使う。 */
    private DuelPose before;
    private int end;

    DuelPhrase(DuelPose.Style style) {
        this.style = style;
        this.last = style.base;
        this.before = last;
    }

    int end() {
        return end;
    }

    List<MotionSpec.DamageWindow> windows() {
        return List.copyOf(windows);
    }

    /** 溜める。はじめに勢いよく引き、そのあとも止まらずに引き絞り続ける。 */
    DuelPhrase coil(int ticks, String changes) {
        DuelPose from = last;
        DuelPose goal = last.with(changes);
        return add(ticks, t -> from.toward(goal, t < SNAP ? SNAPPED * DuelMove.Ease.OUT.apply(t / SNAP)
                : SNAPPED + (1 - SNAPPED) * (t - SNAP) / (1 - SNAP)), goal);
    }

    /** なめらかに移る。 */
    DuelPhrase flow(int ticks, String changes) {
        return toward(ticks, last.with(changes), DuelMove.Ease.SMOOTH);
    }

    /** だんだん速く移る。落下や、締めへ向かう加速に使う。 */
    DuelPhrase fall(int ticks, String changes) {
        return toward(ticks, last.with(changes), DuelMove.Ease.IN);
    }

    /** 一定の速さで通り抜ける。判定は持たない。 */
    DuelPhrase pass(int ticks, String changes) {
        return toward(ticks, last.with(changes), DuelMove.Ease.LINEAR);
    }

    /** 斬る。{@code poses} を1tickずつ通り抜ける。判定は、動き出してから振り切るまで続く。 */
    DuelPhrase cut(Hit hit, String... poses) {
        int from = end + 1;
        for (String pose : poses) {
            pass(1, pose);
        }
        return struck(hit, from, end);
    }

    /** 判定だけを足す。 */
    DuelPhrase struck(Hit hit, int from, int to) {
        for (String hand : hit.hands()) {
            windows.add(new MotionSpec.DamageWindow(hand, from, to, hit.damage()));
        }
        return this;
    }

    /** 振り切った勢いで行き過ぎ、戻って落ち着く。止まって見えないよう、終わりまでわずかに動き続ける。 */
    DuelPhrase settle(int ticks) {
        return settle(ticks, OVERSHOOT);
    }

    DuelPhrase settle(int ticks, double overshoot) {
        DuelPose held = last;
        DuelPose past = before;
        DuelPose rest = swung(past, held, 0.06);
        int span = ticks;
        return add(ticks, t -> {
            double tick = t * span;
            double wave = overshoot * Math.sin(Math.min(Math.PI, tick * Math.PI / 4)) * Math.exp(-tick / 5);
            return swung(past, held, wave + 0.06 * t);
        }, rest);
    }

    /** 構えへ戻る。 */
    DuelPhrase recover(int ticks) {
        return toward(ticks, style.base.near(last), DuelMove.Ease.SMOOTH);
    }

    private DuelPhrase toward(int ticks, DuelPose goal, DuelMove.Ease ease) {
        DuelPose from = last;
        return add(ticks, t -> from.toward(goal, ease.apply(t)), goal);
    }

    /** {@code from} から {@code to} への動きを、{@code to} を越えて {@code more} だけ続けた姿勢。足と浮きは動かさない。 */
    private static DuelPose swung(DuelPose from, DuelPose to, double more) {
        DuelPose pose = from.toward(to, 1 + more);
        for (Field field : new Field[] {Field.RX, Field.RY, Field.KX, Field.KY, Field.UP, Field.PITCH}) {
            pose = pose.with(field, to.get(field));
        }
        return pose;
    }

    private DuelPhrase add(int ticks, DoubleFunction<DuelPose> pose, DuelPose finish) {
        if (ticks < 1) {
            throw new IllegalArgumentException("長さは1tick以上: " + ticks);
        }
        spans.add(new Span(end, end + ticks, pose));
        before = pose.apply(1 - 1.0 / ticks);
        end += ticks;
        last = finish;
        return this;
    }

    // ------------------------------------------------------------ 読み出し

    /** 切っ先より、どれだけ先に動くか（tick）。 */
    private static double lead(Field field) {
        return switch (field) {
            case RX, RY, KX, KY -> 1.2;
            case HX, HY -> 0.9;
            case TW, LEAN -> 0.7;
            case GX, GY, GZ, LX, LY, LZ -> 0.25;
            default -> 0;
        };
    }

    /** 指定した tick の姿勢。 */
    DuelPose at(int tick) {
        DuelPose pose = raw(tick);
        for (Field field : Field.values()) {
            double lead = lead(field);
            if (lead > 0) {
                pose = pose.with(field, raw(tick + lead).get(field));
            }
        }
        return pose.with(Field.RY, pose.get(Field.RY) + lift(tick, Field.RX))
                .with(Field.KY, pose.get(Field.KY) + lift(tick, Field.KX));
    }

    private double lift(int tick, Field foot) {
        double at = tick + lead(foot);
        double speed = Math.abs(raw(at + 0.7).get(foot) - raw(at - 0.7).get(foot));
        return Math.min(STEP_LIFT, speed * 0.6);
    }

    private DuelPose raw(double tick) {
        double at = Math.max(0, Math.min(end, tick));
        for (Span span : spans) {
            if (at <= span.to()) {
                return span.pose().apply((at - span.from()) / (span.to() - span.from()));
            }
        }
        return last;
    }

    // ------------------------------------------------------------ 左右を入れ替える

    private static final java.util.Map<String, String> MIRROR = java.util.Map.ofEntries(
            java.util.Map.entry("gx", "lx"), java.util.Map.entry("gy", "ly"), java.util.Map.entry("gz", "lz"),
            java.util.Map.entry("lx", "gx"), java.util.Map.entry("ly", "gy"), java.util.Map.entry("lz", "gz"),
            java.util.Map.entry("wa", "wb"), java.util.Map.entry("wz", "wy"), java.util.Map.entry("wb", "wa"),
            java.util.Map.entry("wy", "wz"), java.util.Map.entry("rx", "kx"), java.util.Map.entry("ry", "ky"),
            java.util.Map.entry("kx", "rx"), java.util.Map.entry("ky", "ry"));

    /** 左右を入れ替えた差分。二刀だけに使う。 */
    static String mirrored(String changes) {
        String[] words = changes.isBlank() ? new String[0] : changes.trim().split("\\s+");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < words.length; i += 2) {
            String name = words[i];
            String value = words[i + 1];
            if (List.of("gz", "lz", "tw", "spin", "roll").contains(name)) {
                boolean more = value.startsWith("~");
                double flipped = -Double.parseDouble(more ? value.substring(1) : value);
                value = (more ? "~" : "") + flipped;
            }
            out.append(MIRROR.getOrDefault(name, name)).append(' ').append(value).append(' ');
        }
        return out.toString();
    }

    /** 1回の当たり。同じ振りで複数の武器が当たるときは、武器ごとに {@code damage} を受ける。 */
    record Hit(MotionSpec.Damage damage, String... hands) {
    }
}
