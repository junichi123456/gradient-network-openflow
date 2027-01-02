package jp.mcserver.core.raid;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntFunction;
import jp.mcserver.core.raid.AttendantDefinition.Arm;
import jp.mcserver.core.raid.DuelMove.Ease;

/**
 * 追憶の近衛の技（`raid_species.md` §6）。武器ごとに、連撃1つと単発の技をいくつか持つ。
 *
 * <p>姿勢の書き方は {@link DuelPose} と同じである。二刀は gx〜wz が右手、lx〜wy が左手を表す。
 */
final class AttendantMotions {

    /** 当たり始めるまでの構え（tick）。 */
    private static final int READY = 12;

    /** 連撃の、振りから次の振りまで（tick）。前の判定が消えてから0.5秒を割らない。 */
    private static final int BEAT = 14;

    /** 連撃で詰め寄るときの歩幅の周期（tick）。 */
    private static final double CHASE_STRIDE_TICKS = 14;

    /** 詰め寄るときの歩幅（走りに対する割合）。 */
    private static final double CHASE_STRIDE = 0.55;

    private final Arm arm;
    private final DuelRig duel;
    private final int idle;

    private AttendantMotions(Arm arm, boolean hooded, int idle) {
        this.arm = arm;
        this.duel = new DuelRig(AttendantDefinition.rig(hooded, arm), arm.style);
        this.idle = idle;
    }

    /** その武器で出す技。 */
    static List<MotionSpec> of(Arm arm, boolean hooded, int idle) {
        AttendantMotions set = new AttendantMotions(arm, hooded, idle);
        return switch (arm) {
            case TWIN -> set.twin();
            case SABER -> set.saber();
            case AXE -> set.axe();
            case MAUL -> set.maul();
            case GREAT -> set.great();
        };
    }

    // ------------------------------------------------------------ 組み立ての部品

    /** 1振り。{@code windup} まで引き、{@code follow} まで3tickで振り抜く。 */
    private static DuelMove cut(DuelPose.Style style, String name, boolean wide, String windup, String follow) {
        return DuelMove.move(style, name, 34, 6, 14, wide,
                DuelMove.key(5, Ease.SMOOTH, windup), DuelMove.key(14, Ease.OUT, follow),
                DuelMove.key(20, Ease.SMOOTH, ""), DuelMove.key(34, Ease.SMOOTH, DuelMove.BACK));
    }

    /** 重い1振り。引ききるまでが長く、振り抜きは4tickかかる。 */
    private static DuelMove heavy(DuelPose.Style style, String name, boolean wide, String windup, String follow) {
        return DuelMove.move(style, name, 60, 16, 26, wide,
                DuelMove.key(15, Ease.SMOOTH, windup), DuelMove.key(26, Ease.IN, follow),
                DuelMove.key(38, Ease.SMOOTH, ""), DuelMove.key(60, Ease.SMOOTH, DuelMove.BACK));
    }

    private DuelScript script() {
        return new DuelScript(arm.style);
    }

    private static final String RIGHT = "剣";
    private static final String LEFT = DuelRig.SECOND;

    /** 連撃の1打。どちらの手の武器が当たるか。 */
    private record Blow(DuelMove move, double damage, int gap, String... hands) {
    }

    private static Blow right(DuelMove move, double damage) {
        return new Blow(move, damage, BEAT, RIGHT);
    }

    private static Blow left(DuelMove move, double damage) {
        return new Blow(move, damage, BEAT, LEFT);
    }

    /** 締めの1打。ほかより長く溜める。 */
    private static Blow last(DuelMove move, double damage, int gap, String... hands) {
        return new Blow(move, damage, gap, hands);
    }

    /** 連撃。振りと振りのあいだは、相手を追って詰め寄る（{@link AttendantDefinition#closing}）。 */
    private MotionSpec combo(String name, MotionSpec.Usage usage, Blow... blows) {
        DuelScript script = script();
        List<MotionSpec.DamageWindow> windows = new java.util.ArrayList<>();
        int start = 0;
        for (int i = 0; i < blows.length; i++) {
            Blow blow = blows[i];
            start += i == 0 ? READY + 2 : blow.gap();
            script.strike(start, blow.move());
            int[] window = script.window(i);
            for (String hand : blow.hands()) {
                windows.add(new MotionSpec.DamageWindow(hand, window[0], window[1],
                        MotionSpec.Damage.of(blow.damage())));
            }
        }
        int end = start;
        script.recover(6, 14);
        IntFunction<DuelRig.Footing> feet = tick -> DuelRig.Footing.run(
                CHASE_STRIDE * KnightDefinition.ramp(tick / 5.0) * KnightDefinition.ramp((end - tick) / 5.0),
                2 * Math.PI * tick / CHASE_STRIDE_TICKS);
        return spec(duel.bake(name, script, feet), windows, null, null, new MotionSpec.Knockback(0.2, 1.2), null, usage);
    }

    /** その場で踏ん張って打つ、単発の技。 */
    private MotionSpec single(String name, int start, DuelMove move, MotionSpec.Damage damage, double up, double back,
                              MotionSpec.Usage usage, String... hands) {
        DuelScript script = script().strike(start, move).recover(5, 14);
        return spec(duel.bake(name, script, tick -> DuelRig.Footing.PLANTED), windows(script, damage, hands), null, null,
                new MotionSpec.Knockback(up, back), null, usage);
    }

    /** 体ごと回る技。 */
    private MotionSpec whirl(String name, int start, DuelMove move, int turns, int ticks, MotionSpec.Damage damage,
                             MotionSpec.Usage usage, String... hands) {
        DuelScript script = script().spin(start, move, turns, ticks).recover(4, 14);
        return spec(duel.bake(name, script, tick -> DuelRig.Footing.PLANTED), windows(script, damage, hands), null, null,
                new MotionSpec.Knockback(1.0, 4.0), null, usage);
    }

    /** 一気に詰めて斬り抜ける技。向きは走り出しに決まり、途中では曲がらない。 */
    private MotionSpec dash(String name, int start, DuelMove move, double speed, double blocks, MotionSpec.Damage damage,
                            MotionSpec.Usage usage, String... hands) {
        var run = MotionSpec.Charge.steady(start, speed, blocks);
        DuelScript script = script().ready(start, move.at(move.windupFrame())).hold(run.endTick() - 3);
        script.strike(run.endTick() - 3, move);
        int[] window = script.window(0);
        script.recover(6, 14);
        List<MotionSpec.DamageWindow> windows = new java.util.ArrayList<>();
        for (String hand : hands) {
            windows.add(new MotionSpec.DamageWindow(hand, start + 2, window[1], damage));
        }
        return spec(duel.bake(name, script, tick -> KnightDefinition.running(tick, start, run.endTick() - 2,
                        KnightDefinition.CHARGE_STRIDE_TICKS)),
                windows, run, null, new MotionSpec.Knockback(0.5, 4.0), null, usage);
    }

    /** 跳んで叩きつけ、床を走る波を起こす技。波は跳べば越えられる。 */
    private MotionSpec slam(String name, int start, int flight, double apex, String raised, String struck,
                            MotionSpec.Damage wave, double radius, MotionSpec.Usage usage) {
        int landing = start + flight;
        DuelPose up = arm.style.base.with(raised);
        DuelPose down = up.with(struck);
        var leap = new MotionSpec.Leap(start, flight, apex);
        var area = new MotionSpec.AreaEffect(radius, AttendantDefinition.WAVE_HEIGHT, wave, AttendantDefinition.WAVE_SPEED);
        DuelScript script = script().ready(start, arm.style.base.with("hy 0.78 lean 18 hd -8")).to(start + 6, up, Ease.SMOOTH)
                .hold(landing - 4).to(landing, down, Ease.IN);
        script.hold(landing + area.ticksToFullRadius()).to(script.end() + 16, arm.style.base, Ease.SMOOTH);
        return spec(duel.bake(name, script, tick -> DuelRig.Footing.airborne(
                        KnightDefinition.ramp((tick - start) / 3.0) * KnightDefinition.ramp((landing - tick) / 3.0))),
                List.of(new MotionSpec.DamageWindow(RIGHT, landing - 3, landing, wave)), null, leap,
                new MotionSpec.Knockback(2.0, 3.5), area, usage);
    }

    private static List<MotionSpec.DamageWindow> windows(DuelScript script, MotionSpec.Damage damage, String... hands) {
        int[] window = script.window(0);
        return java.util.Arrays.stream(hands)
                .map(hand -> new MotionSpec.DamageWindow(hand, window[0], window[1], damage)).toList();
    }

    private MotionSpec spec(Animation animation, List<MotionSpec.DamageWindow> windows, MotionSpec.Charge run,
                            MotionSpec.Leap leap, MotionSpec.Knockback knockback, MotionSpec.AreaEffect area,
                            MotionSpec.Usage usage) {
        return new MotionSpec(animation.name(), animation, MotionSpec.Idle.of(idle), Optional.empty(), windows,
                Optional.empty(), Optional.ofNullable(run), Optional.empty(), Optional.of(knockback),
                Optional.ofNullable(area), true, usage, Optional.ofNullable(leap));
    }

    // ------------------------------------------------------------ 双直剣：王宮の中庭

    private static final DuelPose.Style T = DuelPose.Style.TWIN;

    private static final DuelMove T_RIGHT = cut(T, "右袈裟", true,
            "gx 0.06 gy 1.78 gz 0.42 wa 78 wz 52 tw 48 lx 0.40 ly 1.02 lz -0.42 wb -18 wy 22 lean 0",
            "gx 0.72 gy 0.98 gz 0.02 wa -22 wz -46 tw -34 lx -0.05 ly 1.00 lz -0.66 wb -30 wy 40 lean 15 hx 0.12 hy 0.96");
    private static final DuelMove T_LEFT = cut(T, "左袈裟", true,
            "lx 0.06 ly 1.78 lz -0.42 wb 78 wy 52 tw -48 gx 0.40 gy 1.02 gz 0.42 wa -18 wz 22 lean 0",
            "lx 0.72 ly 0.98 lz -0.02 wb -22 wy -46 tw 34 gx -0.05 gy 1.00 gz 0.66 wa -30 wz 40 lean 15 hx 0.12 hy 0.96");
    private static final DuelMove T_RIGHT_UP = cut(T, "右逆袈裟", true,
            "gx 0.22 gy 0.78 gz 0.66 wa -34 wz 62 tw 46 lx 0.40 ly 1.10 lz -0.40 wb 10 wy 10 lean 14 hy 0.90",
            "gx 0.64 gy 1.62 gz 0.00 wa 40 wz -44 tw -32 lx 0.00 ly 1.00 lz -0.66 wb -25 wy 40 lean 4 hy 1.02 hx 0.14");
    private static final DuelMove T_LEFT_UP = cut(T, "左逆袈裟", true,
            "lx 0.22 ly 0.78 lz -0.66 wb -34 wy 62 tw -46 gx 0.40 gy 1.10 gz 0.40 wa 10 wz 10 lean 14 hy 0.90",
            "lx 0.64 ly 1.62 lz 0.00 wb 40 wy -44 tw 32 gx 0.00 gy 1.00 gz 0.66 wa -25 wz 40 lean 4 hy 1.02 hx 0.14");
    private static final DuelMove T_CROSS = cut(T, "交差", true,
            "gx 0.10 gy 1.92 gz 0.34 wa 104 wz 34 lx 0.10 ly 1.92 lz -0.34 wb 104 wy 34 tw 0 lean -10 hx -0.08",
            "gx 0.74 gy 0.94 gz -0.06 wa -20 wz -30 lx 0.74 ly 0.94 lz 0.06 wb -20 wy -30 tw 0 lean 24 hx 0.26 hy 0.90 kx 0.60");
    private static final DuelMove T_CROSS_HEAVY = heavy(T, "大交差", true,
            "gx -0.10 gy 1.96 gz 0.36 wa 124 wz 40 lx -0.10 ly 1.96 lz -0.36 wb 124 wy 40 tw 0 lean -14 hx -0.16 hy 0.96",
            "gx 0.80 gy 0.88 gz -0.08 wa -22 wz -28 lx 0.80 ly 0.88 lz 0.08 wb -22 wy -28 tw 0 lean 30 hx 0.38 hy 0.84 kx 0.80 rx -0.5");
    private static final DuelMove T_THRUST = cut(T, "双突", false,
            "gx -0.24 gy 1.18 gz 0.40 wa 0 wz -2 lx -0.24 ly 1.18 lz -0.40 wb 0 wy -2 tw 0 lean 16 hy 0.88 hx -0.06",
            "gx 0.96 gy 1.26 gz 0.16 wa 0 wz -2 lx 0.96 ly 1.26 lz -0.16 wb 0 wy -2 tw 0 lean 26 hx 0.34 kx 0.70 rx -0.5 hy 0.90");
    private static final DuelMove T_WHEEL = DuelMove.move(T, "輪舞", 50, 10, 21, true,
            DuelMove.key(9, Ease.SMOOTH, "gx 0.30 gy 1.06 gz 0.80 wa -4 wz 52 lx 0.10 ly 1.06 lz -0.80 wb -4 wy 110 tw 24 "
                    + "hy 0.90 lean 6 spin -40"),
            DuelMove.key(23, Ease.OUT, "spin 690"), DuelMove.key(50, Ease.SMOOTH, DuelMove.BACK));

    private List<MotionSpec> twin() {
        return List.of(
                combo("王宮六連", MotionSpec.Usage.at(0, 7.0, 34, 110),
                        right(T_RIGHT, 9), left(T_LEFT, 9), right(T_RIGHT_UP, 9), left(T_LEFT_UP, 9),
                        last(T_CROSS, 8, 17, RIGHT, LEFT), last(T_THRUST, 8, 18, RIGHT, LEFT)),
                combo("二の太刀", MotionSpec.Usage.at(0, 5.5, 26, 40), right(T_RIGHT_UP, 11), left(T_LEFT, 11)),
                dash("双突", 16, T_THRUST, 28, 7.0, new MotionSpec.Damage(12, 14), MotionSpec.Usage.at(4.5, 13, 28, 90),
                        RIGHT, LEFT),
                single("大交差", 20, T_CROSS_HEAVY, new MotionSpec.Damage(15, 17), 1.0, 4.0,
                        MotionSpec.Usage.at(0, 5.0, 18, 120), RIGHT, LEFT),
                whirl("輪舞", 14, T_WHEEL, 2, 11, new MotionSpec.Damage(12, 14), MotionSpec.Usage.crowd(5.0, 1, 18, 120),
                        RIGHT, LEFT));
    }

    // ------------------------------------------------------------ 双曲刀：隣の国の花屋

    private static final DuelPose.Style S = DuelPose.Style.SABER;

    private static final DuelMove S_RIGHT = cut(S, "右払い", true,
            "gx 0.10 gy 1.30 gz 0.78 wa 2 wz 78 tw 62 lx 0.44 ly 1.10 lz -0.40 wb 0 wy 10 lean 6 hy 0.94",
            "gx 0.66 gy 1.12 gz -0.10 wa -4 wz -62 tw -44 lx -0.10 ly 1.04 lz -0.74 wb -14 wy 70 lean 14 hx 0.16");
    private static final DuelMove S_LEFT = cut(S, "左払い", true,
            "lx 0.10 ly 1.34 lz -0.78 wb 6 wy 96 tw -62 gx 0.44 gy 1.10 gz 0.40 wa 0 wz 10 lean 6 hy 0.94",
            "lx 0.66 ly 1.12 lz 0.10 wb -4 wy -62 tw 44 gx -0.10 gy 1.04 gz 0.74 wa -14 wz 70 lean 14 hx 0.16");
    private static final DuelMove S_RISE = cut(S, "弧月", false,
            "gx 0.62 gy 0.76 gz 0.40 wa -26 lx 0.62 ly 0.76 lz -0.40 wb -26 tw 4 hy 0.80 lean 24 hx 0.14",
            "gx 0.34 gy 1.96 gz 0.36 wa 104 lx 0.34 ly 1.96 lz -0.36 wb 104 tw 0 hy 1.02 lean 2 hx 0.46 kx 0.75 rx -0.4");
    private static final DuelMove S_REND = heavy(S, "引き裂き", true,
            "gx 0.62 gy 1.30 gz -0.14 wa 12 wz -46 lx 0.62 ly 1.14 lz 0.14 wb 12 wy -46 tw 0 lean 18 hy 0.84 hx -0.08",
            "gx 0.34 gy 1.20 gz 0.86 wa -4 wz 84 lx 0.34 ly 1.20 lz -0.86 wb -4 wy 84 tw 0 lean 2 hx 0.34 hy 0.94 kx 0.70 rx -0.5");
    private static final DuelMove S_DROP = cut(S, "花落とし", false,
            "gx 0.06 gy 1.96 gz 0.34 wa 122 lx 0.06 ly 1.96 lz -0.34 wb 122 tw 0 lean -12 hx -0.06",
            "gx 0.76 gy 0.92 gz 0.28 wa -24 lx 0.76 ly 0.92 lz -0.28 wb -24 tw 0 lean 28 hx 0.30 hy 0.86 kx 0.70");
    private static final DuelMove S_SLIDE = cut(S, "滑り斬り", true,
            "gx -0.02 gy 0.86 gz 0.68 wa 140 wz 20 lx 0.50 ly 0.92 lz -0.40 wb -10 wy 20 tw 62 lean 30 hy 0.74 rx -0.6 kx 0.6",
            "gx 0.80 gy 0.92 gz 0.04 wa 356 wz -56 lx -0.10 ly 1.00 lz -0.74 wb -20 wy 60 tw -44 lean 24 hy 0.80 hx 0.62 kx 0.95 rx -0.5");
    private static final DuelMove S_WHEEL = DuelMove.move(S, "花嵐", 50, 10, 21, true,
            DuelMove.key(9, Ease.SMOOTH, "gx 0.24 gy 1.16 gz 0.82 wa 0 wz 60 lx 0.06 ly 0.96 lz -0.82 wb -6 wy 116 tw 20 "
                    + "hy 0.86 lean 8 spin -40"),
            DuelMove.key(23, Ease.OUT, "spin 690"), DuelMove.key(50, Ease.SMOOTH, DuelMove.BACK));

    private List<MotionSpec> saber() {
        return List.of(
                combo("花嵐", MotionSpec.Usage.at(0, 7.0, 34, 110),
                        right(S_RIGHT, 10), left(S_LEFT, 10), right(S_RIGHT, 10), last(S_RISE, 8, 17, RIGHT, LEFT),
                        last(S_DROP, 9, 19, RIGHT, LEFT)),
                single("弧月", 16, S_RISE, new MotionSpec.Damage(12, 14), 3.0, 1.5, MotionSpec.Usage.at(0, 4.5, 22, 80),
                        RIGHT, LEFT),
                dash("滑り斬り", 16, S_SLIDE, 30, 8.0, new MotionSpec.Damage(22, 26), MotionSpec.Usage.at(4.5, 14, 28, 80),
                        RIGHT),
                single("引き裂き", 20, S_REND, new MotionSpec.Damage(15, 17), 0.6, 4.5, MotionSpec.Usage.at(0, 5.0, 18, 110),
                        RIGHT, LEFT),
                whirl("散華", 14, S_WHEEL, 2, 11, new MotionSpec.Damage(12, 14), MotionSpec.Usage.crowd(5.0, 1, 18, 120),
                        RIGHT, LEFT));
    }

    // ------------------------------------------------------------ 戦斧：城下町

    private static final DuelPose.Style A = DuelPose.Style.AXE;

    private static final DuelMove A_RIGHT = cut(A, "右断ち", true,
            "gx 0.06 gy 1.42 gz 0.66 wa 24 wz 92 tw 66 lean 2 hx -0.06",
            "gx 0.60 gy 1.06 gz 0.04 wa -8 wz -58 tw -42 lean 16 hx 0.18 kx 0.50 hy 0.94");
    private static final DuelMove A_LEFT = cut(A, "返し断ち", true,
            "gx 0.52 gy 1.30 gz -0.10 wa 20 wz -92 tw -46 lean 6",
            "gx 0.58 gy 1.08 gz 0.36 wa -6 wz 62 tw 46 lean 14 hx 0.20 hy 0.94");
    private static final DuelMove A_DOWN = heavy(A, "大断", false,
            "gx -0.10 gy 2.00 gz 0.36 wa 138 tw 34 lean -14 hx -0.18 hy 0.98",
            "gx 0.80 gy 0.90 gz 0.20 wa -30 tw -14 lean 32 hx 0.38 hy 0.80 kx 0.85 rx -0.5");
    private static final DuelMove A_WHEEL = DuelMove.move(A, "薙ぎ払い", 50, 10, 21, true,
            DuelMove.key(9, Ease.SMOOTH, "gx 0.50 gy 1.06 gz 0.30 wa -6 wz 30 tw 20 hy 0.86 lean 10 spin -50"),
            DuelMove.key(23, Ease.OUT, "spin 690"), DuelMove.key(50, Ease.SMOOTH, DuelMove.BACK));
    private static final DuelMove A_STEP = cut(A, "踏み込み断ち", false,
            "gx -0.06 gy 1.88 gz 0.40 wa 142 tw 40 lean 16 hy 0.90",
            "gx 0.78 gy 0.96 gz 0.22 wa -26 tw -12 lean 30 hx 0.32 hy 0.84 kx 0.80 rx -0.5");

    private List<MotionSpec> axe() {
        return List.of(
                combo("辻断ち", MotionSpec.Usage.at(0, 7.0, 34, 100),
                        last(A_RIGHT, 14, 18, RIGHT), last(A_LEFT, 14, 18, RIGHT), last(A_RIGHT, 14, 18, RIGHT),
                        last(A_DOWN, 20, 26, RIGHT)),
                single("大断", 24, A_DOWN, new MotionSpec.Damage(32, 36), 1.0, 5.0, MotionSpec.Usage.at(0, 5.5, 20, 110), RIGHT),
                whirl("薙ぎ払い", 16, A_WHEEL, 1, 9, new MotionSpec.Damage(24, 28), MotionSpec.Usage.at(0, 5.0, 20, 90), RIGHT),
                dash("踏み込み断ち", 18, A_STEP, 24, 7.0, new MotionSpec.Damage(26, 30), MotionSpec.Usage.at(4.5, 13, 28, 80),
                        RIGHT));
    }

    // ------------------------------------------------------------ 大槌：老人の茶の間

    private static final DuelPose.Style M = DuelPose.Style.MAUL;

    private static final DuelMove M_SIDE = cut(M, "横殴り", true,
            "gx 0.02 gy 1.36 gz 0.66 wa 18 wz 100 tw 70 lean 0 hx -0.10",
            "gx 0.58 gy 1.10 gz 0.06 wa -6 wz -50 tw -40 lean 14 hx 0.22 kx 0.55 hy 0.94");
    private static final DuelMove M_BACK = cut(M, "返し殴り", true,
            "gx 0.50 gy 1.26 gz -0.10 wa 16 wz -96 tw -50 lean 6",
            "gx 0.56 gy 1.08 gz 0.36 wa -6 wz 54 tw 44 lean 14 hx 0.20 hy 0.94");
    private static final DuelMove M_RISE = heavy(M, "突き上げ", false,
            "gx 0.34 gy 0.74 gz 0.40 wa -34 tw 24 lean 24 hy 0.76 hx -0.06",
            "gx 0.22 gy 1.90 gz 0.28 wa 104 tw 0 lean -10 hy 1.06 hx 0.18 kx 0.5");
    private static final DuelMove M_DOWN = heavy(M, "叩きつけ", false,
            "gx -0.06 gy 1.98 gz 0.36 wa 140 tw 30 lean -12 hx -0.14",
            "gx 0.76 gy 0.94 gz 0.22 wa -28 tw -10 lean 32 hx 0.34 hy 0.80 kx 0.80 rx -0.5");

    private List<MotionSpec> maul() {
        return List.of(
                combo("三連槌", MotionSpec.Usage.at(0, 7.0, 34, 100),
                        last(M_SIDE, 16, 20, RIGHT), last(M_BACK, 16, 20, RIGHT), last(M_DOWN, 22, 28, RIGHT)),
                slam("床鳴らし", 20, 14, 2.4, "gx 0.00 gy 1.98 gz 0.34 wa 132 wz 0 tw 16 lean -14",
                        "gx 0.74 gy 0.86 wa -32 tw -6 lean 34 hy 0.74 kx 0.60 rx -0.45", MotionSpec.Damage.of(20), 9,
                        MotionSpec.Usage.at(3.0, 14, 26, 130)),
                single("横殴り", 18, M_SIDE, new MotionSpec.Damage(28, 32), 0.6, 6.0, MotionSpec.Usage.at(0, 5.0, 20, 70), RIGHT),
                single("突き上げ", 22, M_RISE, new MotionSpec.Damage(26, 30), 4.0, 1.0, MotionSpec.Usage.at(0, 4.5, 18, 100),
                        RIGHT));
    }

    // ------------------------------------------------------------ 大剣：次元のかなた

    private static final DuelPose.Style G = DuelPose.Style.GREAT;

    private static final DuelMove G_RIGHT = cut(G, "袈裟", true,
            "gx 0.00 gy 1.74 gz 0.52 wa 66 wz 76 tw 60 lean -4 hx -0.06",
            "gx 0.66 gy 1.00 gz 0.06 wa -18 wz -44 tw -36 lean 18 hx 0.18 kx 0.50 hy 0.94");
    private static final DuelMove G_LEFT = cut(G, "逆袈裟", true,
            "gx 0.46 gy 0.90 gz -0.06 wa -20 wz -84 tw -44 lean 14 hy 0.90",
            "gx 0.56 gy 1.50 gz 0.34 wa 26 wz 54 tw 42 lean 4 hx 0.18 hy 1.00");
    private static final DuelMove G_THRUST = cut(G, "突き", false,
            "gx -0.20 gy 1.14 gz 0.40 wa 0 tw 50 lean 8 hy 0.90 hx -0.10",
            "gx 0.84 gy 1.24 gz 0.20 wa 0 tw -26 lean 24 hx 0.36 kx 0.75 rx -0.5 hy 0.90");
    private static final DuelMove G_DOWN = heavy(G, "彼方落とし", false,
            "gx -0.14 gy 2.02 gz 0.36 wa 134 tw 36 lean -14 hx -0.18",
            "gx 0.80 gy 0.90 gz 0.20 wa -28 tw -14 lean 32 hx 0.40 hy 0.80 kx 0.85 rx -0.5");
    private static final DuelMove G_WHEEL = DuelMove.move(G, "大輪", 50, 10, 21, true,
            DuelMove.key(9, Ease.SMOOTH, "gx 0.56 gy 1.04 gz 0.20 wa -4 wz 20 tw 14 hy 0.84 lean 10 spin -50"),
            DuelMove.key(23, Ease.OUT, "spin 690"), DuelMove.key(50, Ease.SMOOTH, DuelMove.BACK));

    private List<MotionSpec> great() {
        return List.of(
                combo("追想五連", MotionSpec.Usage.at(0, 8.0, 34, 110),
                        last(G_RIGHT, 12, 16, RIGHT), last(G_LEFT, 12, 16, RIGHT), last(G_RIGHT, 12, 16, RIGHT),
                        last(G_THRUST, 14, 18, RIGHT), last(G_DOWN, 18, 26, RIGHT)),
                dash("彼方断ち", 20, G_THRUST, 32, 11.0, new MotionSpec.Damage(26, 30), MotionSpec.Usage.at(5.0, 17, 28, 90),
                        RIGHT),
                whirl("大輪", 16, G_WHEEL, 2, 13, new MotionSpec.Damage(24, 28), MotionSpec.Usage.at(0, 5.5, 20, 100), RIGHT),
                slam("落星", 22, 18, 5.0, "gx 0.04 gy 1.98 gz 0.32 wa 128 wz 0 tw 14 lean -14",
                        "gx 0.76 gy 0.84 wa -32 tw -6 lean 34 hy 0.74 kx 0.60 rx -0.45", MotionSpec.Damage.of(22), 10,
                        MotionSpec.Usage.at(5.0, 18, 24, 140)));
    }

    // ------------------------------------------------------------ 次元送り

    private static final Map<String, MotionSpec> SHIFTS = new ConcurrentHashMap<>();

    /** 次元送り。武器を高く掲げて力をため、正面の空を斬り開く。攻撃の判定は持たない。 */
    static MotionSpec shift(Arm arm, boolean hooded) {
        return SHIFTS.computeIfAbsent(arm + " " + hooded + " " + AttendantDefinition.authoredModels(),
                any -> new AttendantMotions(arm, hooded, 10).shift());
    }

    private MotionSpec shift() {
        boolean paired = arm.paired();
        DuelPose gathered = arm.style.base.with("hy 0.88 lean 16 tw 0 hd 14 gx 0.36 gy 1.16 gz 0.16 wa 84 wz 0 rx -0.24 kx 0.24"
                + (paired ? " lx 0.36 ly 1.16 lz -0.16 wb 84 wy 0" : ""));
        DuelPose raised = gathered.with("hy 1.04 lean -12 hd -14 gx 0.06 gy 2.04 gz 0.30 wa 104"
                + (paired ? " lx 0.06 ly 2.04 lz -0.30 wb 104" : ""));
        DuelPose opened = raised.with("hy 0.86 lean 26 hd 0 gx 0.70 gy 0.96 gz 0.24 wa -24 hx 0.24 kx 0.60 rx -0.4"
                + (paired ? " lx 0.70 ly 0.96 lz -0.24 wb -24" : ""));
        DuelScript script = script().to(10, gathered, Ease.SMOOTH).ready(AttendantDefinition.SHIFT_CUT - 4, raised)
                .to(AttendantDefinition.SHIFT_CUT, opened, Ease.IN).hold(AttendantDefinition.SHIFT_CUT + 2);
        Animation animation = duel.bake(AttendantDefinition.SHIFT, script, tick -> DuelRig.Footing.PLANTED);
        return new MotionSpec(AttendantDefinition.SHIFT, animation, MotionSpec.Idle.of(idle), Optional.empty(), List.of(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), false,
                MotionSpec.Usage.ANY);
    }
}
