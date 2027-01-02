package jp.mcserver.core.raid;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntFunction;
import jp.mcserver.core.raid.AttendantDefinition.Arm;
import jp.mcserver.core.raid.DuelPhrase.Hit;

/**
 * 追憶の近衛の技（`raid_species.md` §6）。武器ごとに、連撃1つと単発の技をいくつか持つ。
 *
 * <p>姿勢の書き方は {@link DuelPose} と同じである。二刀は gx〜wz が右手、lx〜wy が左手を表す。
 * 武器の向きは、wz（左手は wy）を<b>方位</b>として書く。0 が前、90 が外、180 が後ろ、負なら体の内側を越えた反対側。
 *
 * <p>振り付けの決まり（§6「振り付けの決まり」）:
 * <ol>
 *   <li>斬る前に、必ず逆向きへ深くひねり、腰を落とす</li>
 *   <li>二刀は片手が先に走り、もう片手が1tick遅れて追う。同時に動くのは、締めの一撃だけ</li>
 *   <li>腕だけで振らない。体ごと回り、踏み込み、跳ぶ</li>
 *   <li>前の振りの終わりを、そのまま次の溜めに使う</li>
 *   <li>連撃は後ろほど手数が増え、締めの前で一度止まる</li>
 *   <li>締めのあとは、反動を受けた姿で長く止まる</li>
 * </ol>
 */
final class AttendantMotions {

    /** 連撃で詰め寄るときの歩幅の周期（tick）。 */
    private static final double CHASE_STRIDE_TICKS = 12;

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

    private static final String RIGHT = "剣";
    private static final String LEFT = DuelRig.SECOND;

    /** 両手の武器がそれぞれ当たる。 */
    private static Hit both(double min, double max) {
        return new Hit(new MotionSpec.Damage(min, max), RIGHT, LEFT);
    }

    private static Hit right(double min, double max) {
        return new Hit(new MotionSpec.Damage(min, max), RIGHT);
    }

    private DuelPhrase phrase() {
        return new DuelPhrase(arm.style);
    }

    private Animation bake(String name, DuelPhrase phrase, IntFunction<DuelRig.Footing> feet) {
        return duel.bake(name, phrase.end(), false, phrase::at, feet);
    }

    /**
     * 連撃。振りと振りのあいだは、相手を追って詰め寄る（{@link AttendantDefinition#closing}）。
     *
     * <p>走る足は、詰め寄っているあいだだけ見せる。斬る瞬間は、書いたとおりの踏み込みになる。
     */
    private MotionSpec combo(String name, MotionSpec.Usage usage, DuelPhrase phrase) {
        List<MotionSpec.DamageWindow> windows = phrase.windows();
        int close = windows.get(windows.size() - 1).fromTick();
        IntFunction<DuelRig.Footing> feet = tick -> {
            double stride = CHASE_STRIDE * KnightDefinition.ramp((tick - 3) / 3.0);
            for (MotionSpec.DamageWindow window : windows) {
                double apart = tick < window.fromTick() ? window.fromTick() - 3 - tick : tick - window.toTick() - 1;
                stride = Math.min(stride, CHASE_STRIDE * KnightDefinition.ramp(apart / 2.5));
            }
            return tick >= close ? DuelRig.Footing.PLANTED
                    : DuelRig.Footing.run(stride, 2 * Math.PI * tick / CHASE_STRIDE_TICKS);
        };
        return spec(bake(name, phrase, feet), windows, null, null, new MotionSpec.Knockback(0.2, 1.2), null, usage);
    }

    /** その場で打つ、単発の技。 */
    private MotionSpec single(String name, double up, double back, MotionSpec.Usage usage, DuelPhrase phrase) {
        return spec(bake(name, phrase, tick -> DuelRig.Footing.PLANTED), phrase.windows(), null, null,
                new MotionSpec.Knockback(up, back), null, usage);
    }

    /** 走る技の、走り始めから走り終わりまで（tick）。 */
    private static MotionSpec.Charge run(int start, double speed, double blocks) {
        return MotionSpec.Charge.steady(start, speed, blocks);
    }

    /** 一気に詰めて斬り抜ける技。向きは走り出しに決まり、途中では曲がらない。 */
    private MotionSpec dash(String name, MotionSpec.Charge run, boolean legs, MotionSpec.Usage usage, DuelPhrase phrase) {
        IntFunction<DuelRig.Footing> feet = tick -> legs
                ? KnightDefinition.running(tick, run.startTick(), run.endTick() - 3, KnightDefinition.CHARGE_STRIDE_TICKS)
                : new DuelRig.Footing(0, 0, 0, tick > run.startTick() && tick < run.endTick() ? 0.03 : 0.004, 0, 0);
        return spec(bake(name, phrase, feet), phrase.windows(), run, null, new MotionSpec.Knockback(0.5, 4.0), null, usage);
    }

    /** 跳んで叩きつけ、床を走る波を起こす技。波は跳べば越えられる。 */
    private MotionSpec slam(String name, MotionSpec.Leap leap, MotionSpec.Damage wave, double radius, MotionSpec.Usage usage,
                            String crouch, String rising, String falling, String struck) {
        var area = new MotionSpec.AreaEffect(radius, AttendantDefinition.WAVE_HEIGHT, wave, AttendantDefinition.WAVE_SPEED);
        int landing = leap.landingTick();
        int up = (landing - leap.startTick()) / 2 - 1;
        DuelPhrase phrase = phrase().coil(leap.startTick(), crouch).flow(up, rising)
                .pass(landing - 3 - leap.startTick() - up, falling).pass(3, struck)
                .struck(new Hit(wave, RIGHT), landing - 3, landing).settle(Math.max(10, area.ticksToFullRadius()), 0.12)
                .recover(18);
        return spec(bake(name, phrase, tick -> DuelRig.Footing.airborne(
                        KnightDefinition.ramp((tick - leap.startTick()) / 3.0) * KnightDefinition.ramp((landing - tick) / 3.0))),
                phrase.windows(), null, leap, new MotionSpec.Knockback(2.0, 3.5), area, usage);
    }

    private MotionSpec spec(Animation animation, List<MotionSpec.DamageWindow> windows, MotionSpec.Charge run,
                            MotionSpec.Leap leap, MotionSpec.Knockback knockback, MotionSpec.AreaEffect area,
                            MotionSpec.Usage usage) {
        return new MotionSpec(animation.name(), animation, MotionSpec.Idle.of(idle), Optional.empty(), windows,
                Optional.empty(), Optional.ofNullable(run), Optional.empty(), Optional.of(knockback),
                Optional.ofNullable(area), true, usage, Optional.ofNullable(leap));
    }

    // ------------------------------------------------------------ 二刀の型

    private static String flip(String changes) {
        return DuelPhrase.mirrored(changes);
    }

    /** 両の剣を右後ろへ引き絞り、獣のように沈む。 */
    private static final String COIL_LOW = "hy 0.80 lean 22 tw 86 hx -0.16 hd -12 rx -0.68 kx 0.46 "
            + "gx -0.30 gy 1.22 gz 0.78 wa 30 wz 122 lx 0.46 ly 1.20 lz 0.02 wb 6 wy -34";

    /** 右下から左上へ、右が先に走り、左が追う。 */
    private static final String[] RISE = {
            "tw 42 hx 0.02 gx 0.26 gy 0.84 gz 0.72 wa -16 wz 78 lx 0.34 ly 0.98 lz 0.20 wb -12 wy -84",
            "tw -6 hx 0.20 hy 0.86 lean 20 kx 0.78 gx 0.82 gy 1.16 gz 0.18 wa 6 wz 6 lx 0.34 ly 0.92 lz 0.10 wb -20 wy -76",
            "tw -48 hx 0.28 hy 0.98 lean 8 gx 0.52 gy 1.72 gz -0.24 wa 46 wz -66 lx 0.82 ly 1.18 lz -0.16 wb 6 wy -4",
            "tw -72 hy 1.06 lean -4 gx 0.10 gy 1.86 gz -0.30 wa 62 wz -116 lx 0.44 ly 1.82 lz -0.56 wb 52 wy 66"};

    /** 左上へ抜けた剣を、そのまま頭の後ろへ回して溜める。 */
    private static final String COIL_HIGH = "hy 0.94 lean -10 tw -88 hx -0.06 hd -4 rx 0.34 kx -0.44 "
            + "lx -0.10 ly 1.84 lz -0.58 wb 44 wy 138 gx 0.24 gy 1.42 gz -0.34 wa 24 wz -128";

    /** 左上から右下へ、左が先に走り、右が裏拳のように追う。 */
    private static final String[] FALL = {
            "tw -38 hx 0.06 lx 0.40 ly 1.66 lz -0.62 wb 30 wy 62 gx 0.26 gy 1.38 gz -0.36 wa 20 wz -124",
            "tw 10 hx 0.22 hy 0.86 lean 20 rx 0.74 lx 0.84 ly 1.12 lz -0.06 wb -2 wy 0 gx 0.50 gy 1.34 gz -0.12 wa 12 wz -62",
            "tw 56 hx 0.26 hy 0.78 lean 28 lx 0.50 ly 0.84 lz 0.34 wb -20 wy -74 gx 0.84 gy 1.10 gz 0.34 wa -4 wz 12",
            "tw 84 hy 0.76 lean 28 lx 0.18 ly 0.86 lz 0.34 wb -16 wy -116 gx 0.28 gy 0.96 gz 0.84 wa -14 wz 104"};

    /** 両腕を翼のように広げた、回転の姿。 */
    private static final String WINGS = "gx 0.16 gy 1.34 gz 0.92 wa 0 wz 84 lx 0.16 ly 1.22 lz -0.92 wb 0 wy 104 tw 0";

    private static final String[] WEAVE = {
            "gx 0.02 gy 1.80 gz 0.62 wa 64 wz 64", "gx 0.84 gy 1.24 gz 0.10 wa 0 wz 0",
            "gx 0.48 gy 0.92 gz -0.36 wa -22 wz -78", "gx 0.78 gy 1.46 gz 0.14 wa 30 wz -4"};
    private static final int[] WEAVE_TWIST = {42, 4, -42, -4};

    /** 乱舞の1刻み。両手が八の字を描き、半周ずれて追い合う。 */
    private static String weave(int beat) {
        return WEAVE[beat % 4] + " " + flip(WEAVE[(beat + 2) % 4]) + " tw " + WEAVE_TWIST[beat % 4]
                + " hy " + (beat % 2 == 0 ? 0.80 : 0.87) + " lean " + (beat % 2 == 0 ? 20 : 26) + " hx ~0.03";
    }

    /** 乱舞。{@code beats} は1刻みの長さ（tick）。だんだん短くする。 */
    private static DuelPhrase flurry(DuelPhrase phrase, Hit hit, int... beats) {
        int from = phrase.end() + 1;
        for (int i = 0; i < beats.length; i++) {
            phrase.pass(beats[i], weave(i));
        }
        return phrase.struck(hit, from, phrase.end());
    }

    // ------------------------------------------------------------ 双直剣：王宮の中庭

    private List<MotionSpec> twin() {
        DuelPhrase six = phrase()
                // 一・二: 昇りと返し
                .coil(13, COIL_LOW).cut(both(4, 4), RISE).settle(3)
                .coil(8, COIL_HIGH).cut(both(5, 5), FALL).settle(2)
                // 三: 低く沈んでから、跳び上がって一回転
                .coil(9, "hy 0.72 lean 30 tw 88 spin ~-36 hx -0.10 rx -0.40 kx 0.52 gx -0.20 gy 1.10 gz 0.80 wa 16 wz 112 "
                        + "lx 0.44 ly 1.08 lz 0.06 wb 2 wy -44")
                .cut(both(5, 5), WINGS + " spin ~70 up 0.18 hy 0.94 lean 12 rx -0.1 kx 0.1 ry 0.10 ky 0.22",
                        "spin ~72 up 0.40 roll 12 hy 1.0 ry 0.20 ky 0.30", "spin ~72 up 0.44 roll 14", "spin ~70 up 0.28 roll 6",
                        "spin ~60 up 0.06 roll 0 hy 0.84 lean 24 ry 0 ky 0",
                        "spin ~52 up 0 hy 0.74 lean 30 tw -40 kx 0.66 rx -0.52 gx 0.44 gy 0.96 gz -0.10 wa -8 wz -70 "
                                + "lx -0.16 ly 0.98 lz -0.74 wb -14 wy 140")
                .settle(3)
                // 四: 胸の前で交差させ、乱舞
                .coil(8, "hy 0.90 lean 4 tw 30 hx -0.10 kx 0.40 rx -0.44 gx 0.40 gy 1.46 gz -0.20 wa 70 wz -42 "
                        + "lx 0.40 ly 1.46 lz 0.20 wb 70 wy -42")
                .pass(1, "tw 42 gx 0.06 gy 1.78 gz 0.60 wa 64 wz 60");
        flurry(six, both(4, 4), 2, 2, 1, 1, 1, 1, 1, 1, 1, 1).settle(2)
                // 五: 沈み、跳び、錐揉みから交差斬り
                .coil(5, "hy 0.64 lean 38 tw 40 hx -0.18 rx -0.40 kx 0.44 gx 0.10 gy 0.92 gz 0.20 wa -10 wz 160 "
                        + "lx 0.10 ly 0.92 lz -0.20 wb -10 wy 160")
                .flow(5, "up 0.95 hy 1.04 lean -14 tw 0 spin ~180 pitch 10 ry 0.5 ky 0.3 rx -0.2 kx 0.1 gx 0.00 gy 2.02 gz 0.34 "
                        + "wa 128 wz 24 lx 0.00 ly 2.02 lz -0.34 wb 128 wy 24")
                .pass(2, "up 0.90 spin ~140 pitch 18 wa 138 wb 138")
                .cut(both(8, 8), "up 0.50 spin ~40 pitch 8 gx 0.62 gy 1.76 gz 0.18 wa 66 wz -6 lx 0.62 ly 1.76 lz -0.18 wb 66 wy -6",
                        "up 0.10 pitch 0 lean 26 hy 0.80 ry 0 ky 0 kx 0.84 rx -0.56 gx 0.84 gy 1.16 gz -0.02 wa 4 wz -18 "
                                + "lx 0.84 ly 1.16 lz 0.02 wb 4 wy -18 hx 0.22",
                        "up 0 hy 0.66 lean 42 hx 0.30 gx 0.62 gy 0.74 gz -0.24 wa -22 wz -52 lx 0.62 ly 0.74 lz 0.24 wb -22 wy -52")
                .settle(7)
                // 六: 止まる。ゆっくり引き、双突
                .coil(11, "hy 0.78 lean 12 tw 0 hx -0.26 hd -10 kx 0.50 rx -0.62 gx -0.34 gy 1.28 gz 0.44 wa 0 wz -4 "
                        + "lx -0.34 ly 1.28 lz -0.44 wb 0 wy -4")
                .cut(both(8, 8), "hx 0.20 lean 22 kx 1.00 gx 0.50 gy 1.28 gz 0.24 lx 0.10 ly 1.28 lz -0.34",
                        "hx 0.52 hy 0.74 lean 34 rx -0.70 gx 1.04 gy 1.26 gz 0.12 lx 0.96 ly 1.26 lz -0.14",
                        "hx 0.58 lean 36 gx 1.08 lx 1.08")
                .settle(9, 0.5)
                // 血振り。反動で胸を反らし、見下ろす
                .flow(7, "hy 1.02 lean -10 tw 12 hx 0.10 hd 10 kx 0.40 rx -0.30 gx 0.20 gy 0.96 gz 0.80 wa -34 wz 76 "
                        + "lx 0.20 ly 0.96 lz -0.80 wb -34 wy 76").settle(9, 0.2).recover(16);
        DuelPhrase second = phrase()
                // 左の腰で鞘走らせるように交差し、抜き打ち。続けて低く一回転
                .coil(13, "hy 0.84 lean 20 tw -84 hx -0.10 hd -8 rx 0.50 kx -0.52 gx 0.14 gy 0.98 gz -0.34 wa -10 wz -142 "
                        + "lx -0.20 ly 0.98 lz -0.60 wb -16 wy 150")
                .cut(both(5, 6), "tw -30 gx 0.44 gy 1.14 gz -0.20 wa 0 wz -62 hx 0.10",
                        "tw 24 rx 0.78 hx 0.24 gx 0.86 gy 1.32 gz 0.30 wa 12 wz 14 lx 0.34 ly 0.92 lz -0.60 wb -14 wy 74",
                        "tw 62 lean 10 hy 0.94 gx 0.40 gy 1.60 gz 0.86 wa 30 wz 92 lx 0.84 ly 1.14 lz -0.02 wb 0 wy -6",
                        "tw 84 gx -0.10 gy 1.56 gz 0.80 wa 26 wz 138 lx 0.44 ly 1.28 lz 0.34 wb 10 wy -84")
                .settle(2)
                .coil(9, "hy 0.70 lean 30 tw 90 spin ~-40 gx -0.20 gy 1.04 gz 0.80 wa 12 wz 114 lx 0.44 ly 1.00 lz 0.06 wb 0 wy -46")
                .cut(both(5, 6), WINGS + " gy 1.02 ly 0.92 spin ~84 hy 0.70 lean 16", "spin ~88", "spin ~84", "spin ~80",
                        "spin ~64 tw -50 hy 0.76 lean 24 kx 0.62 rx -0.56 gx 0.40 gy 1.00 gz -0.16 wa -6 wz -76 "
                                + "lx -0.20 ly 1.04 lz -0.72 wb -8 wy 142")
                .settle(7).recover(15);
        var drill = run(17, 28, 7.0);
        DuelPhrase thrust = phrase()
                .coil(15, "hy 0.66 lean 40 tw 50 hx -0.24 hd -16 rx -0.74 kx 0.40 gx 0.06 gy 1.00 gz 0.22 wa 0 wz 150 "
                        + "lx 0.06 ly 1.00 lz -0.22 wb 0 wy 150")
                .pass(2, "pitch 62 up 0.26 hy 1.02 lean 8 tw 0 hx 0 hd -30 rx -0.06 kx 0.06 gx 0.16 gy 2.20 gz 0.16 wa 86 wz 0 "
                        + "lx 0.16 ly 2.20 lz -0.16 wb 86 wy 0 spin ~60")
                .pass(1, "pitch 78 spin ~80");
        int from = thrust.end() + 1;
        for (int i = 0; i < drill.endTick() - 20; i++) {
            thrust.pass(1, "spin ~80");
        }
        // 錐揉みのまま突き抜け、両足で床を削って止まる
        double done = 80 * (drill.endTick() - 20) + 140;
        thrust.pass(1, "pitch 40 up 0.48 lean 20 hy 0.86 spin ~" + (Math.ceil(done / 360) * 360 - done) * 0.6
                        + " kx 0.5 rx -0.3 gx 0.60 gy 1.80 wa 40 lx 0.60 ly 1.80 wb 40")
                .pass(1, "pitch 0 up 0 spin ~" + (Math.ceil(done / 360) * 360 - done) * 0.4 + " hy 0.66 lean 38 hx 0.24 kx 0.92 rx -0.66 "
                        + "gx 1.00 gy 1.10 gz 0.20 wa -4 wz -4 lx 1.00 ly 1.10 lz -0.20 wb -4 wy -4 hd -12")
                .struck(both(12, 14), from, thrust.end()).settle(8, 0.35)
                .flow(6, "hy 0.94 lean 2 tw 24 hx 0.06 gx 0.30 gy 0.92 gz 0.80 wa -34 wz 60 lx 0.30 ly 0.92 lz -0.80 wb -34 wy 60")
                .recover(14);
        DuelPhrase cross = phrase()
                // 爪先立ちまで伸び上がり、背中で剣を交差させて止まる
                .coil(12, "hy 1.05 lean -18 tw 0 hx -0.20 hd 10 rx -0.34 kx 0.30 gx -0.24 gy 1.96 gz 0.24 wa 150 wz -24 "
                        + "lx -0.24 ly 1.96 lz -0.24 wb 150 wy -24")
                .flow(5, "up 0.34 lean -24 hx -0.14 ry 0.30 ky 0.20 wa 158 wb 158")
                .pass(2, "up 0.40 lean -20")
                .cut(both(15, 17), "up 0.24 lean 4 hx 0.10 kx 0.60 gx 0.50 gy 1.90 gz 0.30 wa 84 wz 20 lx 0.50 ly 1.90 lz -0.30 wb 84 wy 20",
                        "up 0.04 lean 26 hx 0.34 kx 1.00 ry 0 ky 0 hy 0.82 gx 0.92 gy 1.30 gz 0.02 wa 14 wz -12 lx 0.92 ly 1.30 lz -0.02 wb 14 wy -12",
                        "up 0 hy 0.64 lean 44 hx 0.44 rx -0.70 gx 0.66 gy 0.70 gz -0.30 wa -20 wz -58 lx 0.66 ly 0.70 lz 0.30 wb -20 wy -58")
                .settle(12, 0.4)
                .flow(8, "hy 0.96 lean -6 hx 0.10 gx 0.24 gy 0.92 gz 0.80 wa -36 wz 70 lx 0.24 ly 0.92 lz -0.80 wb -36 wy 70")
                .settle(5, 0.2).recover(14);
        DuelPhrase wheel = phrase()
                .coil(14, "hy 0.68 lean 32 tw 88 spin ~-60 hx -0.06 hd -6 rx -0.44 kx 0.50 gx -0.20 gy 1.10 gz 0.82 wa 18 wz 110 "
                        + "lx 0.44 ly 1.04 lz 0.06 wb 0 wy -46");
        int around = wheel.end() + 1;
        wheel.pass(1, WINGS + " gy 1.04 ly 0.94 hy 0.72 lean 14 spin ~60").pass(3, "spin ~222 roll -10")
                .pass(2, "spin ~148 roll 8 up 0.30 hy 0.98 ry 0.20 ky 0.30 gy 1.44 ly 1.30").pass(2, "spin ~146 roll 14 up 0.42")
                .pass(2, "spin ~132 roll 0 up 0.10 ry 0 ky 0 hy 0.86")
                .pass(1, "up 0 spin ~72 hy 0.70 lean 30 tw -46 kx 0.66 rx -0.56 gx 0.42 gy 0.98 gz -0.14 wa -6 wz -74 "
                        + "lx -0.18 ly 1.00 lz -0.72 wb -10 wy 142")
                .struck(both(12, 14), around, wheel.end()).settle(8).recover(15);
        return List.of(
                combo("王宮六連", MotionSpec.Usage.at(0, 7.0, 34, 110), six),
                combo("二の太刀", MotionSpec.Usage.at(0, 5.5, 26, 40), second),
                dash("双突", drill, false, MotionSpec.Usage.at(4.5, 13, 28, 90), thrust),
                single("大交差", 1.0, 4.0, MotionSpec.Usage.at(0, 5.0, 18, 120), cross),
                single("輪舞", 1.0, 4.0, MotionSpec.Usage.crowd(5.0, 1, 18, 120), wheel));
    }

    // ------------------------------------------------------------ 双曲刀：隣の国の花屋

    private List<MotionSpec> saber() {
        String tuck = "hy 0.66 lean 36 tw 0 hx -0.16 hd -10 rx -0.36 kx 0.40 gx 0.30 gy 0.82 gz 0.36 wa -40 wz 20 "
                + "lx 0.30 ly 0.82 lz -0.36 wb -40 wy 20";
        DuelPhrase storm = phrase()
                // 一: 床すれすれを、片膝を折って払う
                .coil(13, "hy 0.66 lean 30 tw 88 hx -0.20 hd -14 rx -0.84 kx 0.40 gx -0.16 gy 0.96 gz 0.84 wa 20 wz 116 "
                        + "lx 0.46 ly 1.10 lz -0.40 wb 2 wy 4")
                .cut(both(5, 5), "tw 44 hx 0.00 gx 0.34 gy 0.70 gz 0.72 wa -4 wz 84", "tw -4 hx 0.24 kx 0.86 gx 0.86 gy 0.84 gz 0.20 wa -4 wz 6 "
                                + "lx 0.30 ly 1.16 lz 0.10 wb 16 wy -80",
                        "tw -50 hx 0.30 gx 0.48 gy 1.00 gz -0.34 wa 4 wz -84 lx 0.84 ly 1.14 lz -0.16 wb 4 wy -2",
                        "tw -80 hy 0.74 lean 20 gx 0.10 gy 1.10 gz -0.36 wa 10 wz -134 lx 0.40 ly 1.20 lz -0.76 wb 8 wy 84")
                .settle(2)
                // 二: 独楽のように軸を傾けて跳び、回りながら斬り上げる
                .coil(9, "hy 0.76 lean 18 tw -90 spin ~44 hx -0.06 kx -0.46 rx 0.44 lx -0.18 ly 1.12 lz -0.80 wb 20 wy 112 "
                        + "gx 0.44 gy 1.10 gz -0.04 wa 6 wz -44")
                .cut(both(5, 5), flip(WINGS) + " spin ~-76 up 0.24 hy 0.98 lean 6 roll -18 rx 0 kx 0 ry 0.34 ky 0.14", "spin ~-80 up 0.50 roll -26",
                        "spin ~-80 up 0.56 roll -22", "spin ~-72 up 0.34 roll -10", "spin ~-56 up 0.08 roll 0 hy 0.84 ry 0 ky 0",
                        "spin ~-40 up 0 hy 0.74 lean 24 tw 46 rx 0.66 kx -0.52 lx 0.42 ly 1.00 lz 0.14 wb 0 wy -76 "
                                + "gx -0.18 gy 1.02 gz 0.74 wa -8 wz 142")
                .settle(3)
                // 三: 乱舞
                .coil(8, "hy 0.92 lean -2 tw 40 hx -0.12 kx 0.40 rx -0.46 gx -0.04 gy 1.72 gz 0.66 wa 50 wz 96 "
                        + "lx 0.44 ly 1.10 lz 0.28 wb -12 wy -70");
        flurry(storm, both(5, 5), 2, 1, 2, 1, 1, 1, 1, 1, 1, 1).settle(2)
                // 四: 弧を描いて、後ろへ宙返りしながら斬り上げる
                .coil(9, tuck)
                .cut(both(8, 8), "hx 0.14 hy 0.96 lean 4 up 0.20 gx 0.88 gy 1.04 gz 0.30 wa 0 wz -4 lx 0.88 ly 1.04 lz -0.30 wb 0 wy -4",
                        "up 0.70 pitch -40 lean -8 gx 0.72 gy 1.76 wa 60 lx 0.72 ly 1.76 wb 60 ry 0.3 ky 0.3",
                        "up 1.00 pitch -100 gx 0.20 gy 2.00 wa 110 lx 0.20 ly 2.00 wb 110 ry 0.5 ky 0.5 hy 0.90")
                .pass(1, "up 1.05 pitch -170").pass(1, "up 0.90 pitch -240")
                .pass(3, "up 0.36 pitch -342 ry 0.1 ky 0.1 wa 60 wb 60 lean 10")
                .pass(1, "up 0 pitch -360 hy 0.66 lean 30 ry 0 ky 0 kx 0.40 rx -0.50 gx 0.16 gy 1.00 gz 0.60 wa 6 wz 110 "
                        + "lx 0.16 ly 1.00 lz -0.60 wb 6 wy 110")
                .settle(4)
                // 五: 止まってから、前へ宙返りして花を落とす
                .coil(6, "hy 0.62 lean 40 hx -0.20 wz 150 wy 150")
                .flow(4, "up 0.90 hy 1.0 lean -10 pitch 60 hx 0 ry 0.5 ky 0.5 rx 0 kx 0 gx -0.06 gy 1.98 gz 0.34 wa 140 wz 8 "
                        + "lx -0.06 ly 1.98 lz -0.34 wb 140 wy 8")
                .pass(2, "up 1.10 pitch 210")
                .cut(both(9, 9), "up 0.70 pitch 300 gx 0.50 gy 1.90 wa 90 lx 0.50 ly 1.90 wb 90",
                        "up 0.14 pitch 356 lean 24 ry 0 ky 0 kx 0.80 rx -0.50 hx 0.20 hy 0.84 gx 0.90 gy 1.26 gz 0.20 wa 10 wz -6 "
                                + "lx 0.90 ly 1.26 lz -0.20 wb 10 wy -6",
                        "up 0 pitch 360 hy 0.62 lean 44 hx 0.28 gx 0.72 gy 0.70 gz 0.24 wa -22 wz 4 lx 0.72 ly 0.70 lz -0.24 wb -22 wy 4")
                .settle(10, 0.4)
                .flow(7, "hy 1.0 lean -6 tw 30 hx 0.04 gx 0.10 gy 1.10 gz 0.84 wa -10 wz 110 lx 0.50 ly 1.30 lz -0.40 wb 20 wy 10")
                .settle(7, 0.2).recover(15);
        DuelPhrase moon = phrase().coil(16, tuck)
                .cut(both(12, 14), "hx 0.20 hy 0.98 lean 4 kx 0.50 up 0.16 gx 0.90 gy 1.02 gz 0.30 wa -2 wz -4 lx 0.90 ly 1.02 lz -0.30 wb -2 wy -4",
                        "up 0.66 pitch -36 lean -8 gx 0.74 gy 1.74 wa 58 lx 0.74 ly 1.74 wb 58 ry 0.3 ky 0.3",
                        "up 1.02 pitch -96 gx 0.20 gy 2.00 wa 110 lx 0.20 ly 2.00 wb 110 ry 0.5 ky 0.5 hy 0.90", "up 1.12 pitch -165")
                .pass(3, "up 0.70 pitch -290").pass(2, "up 0.06 pitch -352 ry 0 ky 0 wa 40 wb 40 lean 14")
                .pass(1, "up 0 pitch -360 hy 0.64 lean 34 kx 0.42 rx -0.56 gx 0.10 gy 0.94 gz 0.66 wa 2 wz 112 "
                        + "lx 0.10 ly 0.94 lz -0.66 wb 2 wy 112")
                .settle(9, 0.3).recover(15);
        var slide = run(17, 30, 8.0);
        DuelPhrase slip = phrase()
                .coil(15, "hy 0.72 lean 34 tw 88 hx -0.24 hd -16 rx -0.80 kx 0.36 gx -0.22 gy 1.00 gz 0.82 wa 18 wz 118 "
                        + "lx 0.50 ly 1.20 lz -0.06 wb 10 wy -22")
                // 仰向けに近いほど体を寝かせ、床を滑る
                .pass(2, "hy 0.58 lean -22 tw 66 hx -0.10 hd 20 kx 1.00 rx -0.30 gx 0.10 gy 0.86 gz 0.80 wa 0 wz 84")
                .pass(slide.endTick() - 21, "lean -26 gx 0.50 wz 48");
        int cutting = 19;
        slip.pass(1, "spin ~70 tw 10 hy 0.66 lean 10 hx 0.34 gx 0.96 gy 1.06 gz 0.34 wz 16")
                .pass(1, "spin ~90 tw -40 hy 0.76 lean 14 kx 0.30 gx 0.60 gy 1.16 gz 0.40 wz 20 lx 0.10 ly 1.16 lz -0.86 wb 0 wy 90")
                .pass(1, "spin ~100 hy 0.84 wz 50").pass(1, "spin ~60 tw -20 hx 0.38 gx 0.98 gz 0.24 wz 24").pass(1, "spin ~40 tw -60 hy 0.80 lean 22 kx 0.74 rx -0.54 hx 0.42 gx 0.60 gy 1.10 gz -0.24 wa 2 wz -72 "
                        + "lx -0.20 ly 1.06 lz -0.74 wb 0 wy 140")
                .struck(right(22, 26), cutting, slip.end()).settle(8, 0.35).recover(15);
        DuelPhrase rend = phrase()
                // 自分を抱くように深く交差し、縮こまってから、胸を開いて引き裂く
                .coil(14, "hy 0.66 lean 42 tw 0 hx -0.22 hd -18 rx -0.70 kx 0.40 gx 0.24 gy 1.16 gz -0.44 wa 10 wz -136 "
                        + "lx 0.24 ly 1.02 lz 0.44 wb 10 wy -136")
                .pass(4, "hy 0.62 lean 46 hx -0.26")
                .pass(2, "hy 0.66 hx -0.10 lean 40")
                .cut(both(15, 17), "up 0.14 hy 0.92 lean 20 hx 0.20 kx 0.90 gx 0.72 gy 1.28 gz -0.14 wa 6 wz -50 lx 0.72 ly 1.12 lz 0.14 wb 6 wy -50",
                        "up 0.16 hy 1.02 lean 0 hx 0.40 gx 0.84 gy 1.34 gz 0.46 wa 4 wz 24 lx 0.84 ly 1.28 lz -0.46 wb 4 wy 24",
                        "up 0 hy 0.98 lean -16 hx 0.44 rx -0.60 gx 0.20 gy 1.52 gz 1.00 wa 14 wz 98 lx 0.20 ly 1.48 lz -1.00 wb 14 wy 98")
                .settle(13, 0.45).recover(18);
        DuelPhrase petals = phrase()
                .coil(14, "hy 0.66 lean 34 tw -88 spin ~60 hx -0.06 hd -6 kx -0.44 rx 0.50 lx -0.20 ly 1.08 lz -0.82 wb 22 wy 110 "
                        + "gx 0.44 gy 1.04 gz -0.04 wa 4 wz -46");
        int around = petals.end() + 1;
        petals.pass(1, flip(WINGS) + " gy 0.98 ly 1.06 hy 0.76 lean 8 spin ~-60").pass(2, "spin ~-148 roll 16 up 0.20 hy 0.98 ry 0.3 ky 0.1")
                .pass(3, "spin ~-226 roll -24 up 0.52 gy 1.40 ly 1.44").pass(3, "spin ~-222 roll 18 up 0.34").pass(1, "spin ~-70 roll 0 up 0.06 ry 0 ky 0")
                .pass(1, "up 0 spin ~-54 hy 0.68 lean 30 tw 46 rx 0.66 kx -0.56 lx 0.42 ly 0.96 lz 0.14 wb -4 wy -74 "
                        + "gx -0.18 gy 1.00 gz 0.72 wa -6 wz 142")
                .struck(both(12, 14), around, petals.end()).settle(8).recover(15);
        return List.of(
                combo("花嵐", MotionSpec.Usage.at(0, 7.0, 34, 110), storm),
                single("弧月", 3.0, 1.5, MotionSpec.Usage.at(0, 4.5, 22, 80), moon),
                dash("滑り斬り", slide, false, MotionSpec.Usage.at(4.5, 14, 28, 80), slip),
                single("引き裂き", 0.6, 4.5, MotionSpec.Usage.at(0, 5.0, 18, 110), rend),
                single("散華", 1.0, 4.0, MotionSpec.Usage.crowd(5.0, 1, 18, 120), petals));
    }

    // ------------------------------------------------------------ 両手の型

    /** 得物を右後ろの床すれすれへ寝かせて沈む。 */
    private static final String DRAG = "hy 0.78 lean 24 tw 90 hx -0.18 hd -12 rx -0.72 kx 0.50 gx -0.14 gy 0.94 gz 0.70 wa -12 wz 126";

    /** 頭の後ろまで振りかぶり、体を弓なりに反らす。 */
    private static final String HOIST = "hy 1.05 lean -22 tw 30 hx -0.24 hd 12 rx -0.46 kx 0.34 gx -0.24 gy 2.02 gz 0.24 wa 158 wz 0";

    /** 振り下ろして、床へめり込ませる。 */
    private static final String[] CLEAVE = {
            "lean 2 tw 8 hx 0.06 kx 0.60 gx 0.44 gy 2.02 gz 0.22 wa 88 wz -4",
            "lean 28 tw -12 hx 0.34 hy 0.82 kx 1.00 gx 0.92 gy 1.36 gz 0.16 wa 20 wz -8",
            "lean 46 tw -18 hx 0.46 hy 0.62 rx -0.72 gx 0.84 gy 0.76 gz 0.14 wa -30 wz -6"};

    /** 両手の武器の、跳び上がってからの振り下ろし。 */
    private static final String[] PLUNGE = {
            "up 0.60 lean 0 pitch 6 tw 6 gx 0.46 gy 2.02 gz 0.22 wa 86 wz -4 hx 0.06",
            "up 0.12 lean 28 pitch 0 tw -12 ry 0 ky 0 hx 0.30 hy 0.82 kx 0.96 rx -0.50 gx 0.92 gy 1.36 gz 0.16 wa 18 wz -8",
            "up 0 lean 46 tw -18 hx 0.42 hy 0.60 rx -0.70 gx 0.84 gy 0.74 gz 0.14 wa -32 wz -6"};

    // ------------------------------------------------------------ 戦斧：城下町

    private List<MotionSpec> axe() {
        DuelPhrase street = phrase()
                // 一: 引きずった斧を、体ごと振り上げる
                .coil(15, DRAG)
                .cut(right(14, 14), "tw 46 hx 0.02 gx 0.32 gy 0.84 gz 0.58 wa -18 wz 82", "tw -4 hx 0.22 hy 0.88 kx 0.84 gx 0.80 gy 1.16 gz 0.20 wa 6 wz 8",
                        "tw -50 hy 1.02 lean 4 hx 0.28 gx 0.50 gy 1.72 gz -0.10 wa 48 wz -62", "tw -74 hy 1.06 lean -10 gx 0.10 gy 1.92 gz -0.10 wa 74 wz -124")
                .settle(3)
                // 二: 頭上で返した勢いのまま、体ごと一回転して薙ぐ
                .flow(5, "tw -20 hy 0.92 lean 6 gx -0.10 gy 1.94 gz 0.30 wa 84 wz 120 rx 0.3 kx -0.3")
                .coil(6, "tw 84 hy 0.74 lean 22 spin ~-40 hx -0.10 rx -0.50 kx 0.50 gx -0.10 gy 1.14 gz 0.68 wa 14 wz 122")
                .cut(right(14, 14), "spin ~70 tw 40 hy 0.80 gx 0.50 gy 1.10 gz 0.60 wz 64", "spin ~76 tw 10 up 0.14 gx 0.66 gz 0.50 wz 44 ry 0.2",
                        "spin ~76 up 0.20 tw 0", "spin ~72 up 0.10", "spin ~62 up 0 tw -20 wz 10 ry 0 hy 0.80",
                        "spin ~44 tw -62 hy 0.76 lean 26 hx 0.20 kx 0.70 rx -0.56 gx 0.46 gy 1.02 gz -0.06 wa -6 wz -86")
                .settle(3)
                // 三: 返す刃で逆に薙ぐ
                .coil(9, "tw -86 hy 0.82 lean 16 hx -0.10 rx 0.54 kx -0.44 gx 0.16 gy 1.10 gz -0.20 wa -4 wz -148")
                .cut(right(14, 14), "tw -36 hx 0.08 gx 0.46 gy 1.12 gz -0.16 wa 0 wz -74", "tw 14 rx 0.84 hx 0.26 hy 0.80 lean 24 gx 0.82 gy 1.16 gz 0.24 wa 4 wz 0",
                        "tw 58 gx 0.50 gy 1.24 gz 0.62 wa 10 wz 78", "tw 82 lean 12 gx 0.02 gy 1.38 gz 0.66 wa 20 wz 130")
                .settle(3)
                // 四: 担いで止まり、跳んで断つ
                .coil(9, "hy 0.66 lean 34 tw 50 hx -0.20 hd -12 rx -0.50 kx 0.40 gx -0.16 gy 1.30 gz 0.44 wa 150 wz 10")
                .flow(5, "up 0.95 hy 1.04 lean -24 tw 26 hx -0.06 hd 10 ry 0.5 ky 0.34 rx -0.3 kx 0.1 gx -0.24 gy 2.04 gz 0.24 wa 164 wz 0")
                .pass(2, "up 1.00 lean -20").cut(right(20, 20), PLUNGE).settle(13, 0.25)
                // めり込んだ刃を、体重を掛けて引き抜く
                .flow(5, "hy 0.72 lean 30 hx -0.10 gy 0.84 wa -26").flow(6, "hy 1.0 lean -4 tw 50 gx 0.20 gy 1.20 gz 0.50 wa 60 wz 40").recover(14);
        DuelPhrase sever = phrase()
                // 右で一度大きく回してから、振りかぶる
                .coil(9, DRAG).flow(7, "tw 40 hy 0.96 lean 0 hx -0.10 gx -0.20 gy 1.70 gz 0.56 wa 90 wz 90").coil(8, HOIST)
                .cut(right(32, 36), CLEAVE).settle(16, 0.25).flow(6, "hy 0.72 lean 30 hx 0.00 gy 0.84 wa -24").recover(18);
        DuelPhrase sweep = phrase().coil(16, "hy 0.70 lean 30 tw 90 spin ~-70 hx -0.12 hd -8 rx -0.60 kx 0.52 gx -0.10 gy 1.02 gz 0.70 wa 10 wz 120");
        int around = sweep.end() + 1;
        sweep.pass(1, "spin ~56 tw 44 gx 0.44 gy 1.04 gz 0.60 wa 0 wz 74").pass(1, "spin ~66 tw 10 gx 0.66 gz 0.48 wz 46 hy 0.80 roll -6")
                .pass(4, "spin ~270 roll 8").pass(1, "spin ~60 roll 0")
                .pass(1, "spin ~38 tw -50 hy 0.74 lean 26 hx 0.16 kx 0.70 rx -0.60 gx 0.50 gy 1.00 gz -0.04 wa -6 wz -76")
                .struck(right(24, 28), around, sweep.end()).settle(10, 0.35).recover(17);
        var rush = run(18, 24, 7.0);
        // 引きずった斧を、走り出しと同時に担ぎ上げて跳ぶ
        DuelPhrase step = phrase().coil(18, DRAG)
                .pass(3, "up 0.50 hy 1.04 lean -16 tw 30 gx -0.16 gy 2.02 gz 0.26 wa 150 wz 20 ry 0.4 ky 0.2 hx 0");
        int down = step.end() + 1;
        step.pass(1, "up 0.34 lean 2 tw 8 gx 0.46 gy 2.00 gz 0.22 wa 84 wz -4")
                .pass(1, "up 0.06 lean 30 tw -12 ry 0 ky 0 hx 0.30 hy 0.82 kx 0.96 rx -0.50 gx 0.92 gy 1.34 gz 0.16 wa 16 wz -8")
                .pass(1, "up 0 lean 46 tw -18 hx 0.42 hy 0.62 rx -0.70 gx 0.84 gy 0.76 gz 0.14 wa -32 wz -6")
                .struck(right(26, 30), rush.startTick() + 2, step.end()).settle(12, 0.25).recover(18);
        return List.of(
                combo("辻断ち", MotionSpec.Usage.at(0, 7.0, 34, 100), street),
                single("大断", 1.0, 5.0, MotionSpec.Usage.at(0, 5.5, 20, 110), sever),
                single("薙ぎ払い", 1.0, 4.0, MotionSpec.Usage.at(0, 5.0, 20, 90), sweep),
                dash("踏み込み断ち", rush, true, MotionSpec.Usage.at(4.5, 13, 28, 80), step));
    }

    // ------------------------------------------------------------ 大槌：老人の茶の間

    private List<MotionSpec> maul() {
        DuelPhrase three = phrase()
                // 一: 重さに引かれ、遅れて付いてくる槌を、腰で振り抜く
                .coil(17, DRAG)
                .cut(right(16, 16), "tw 50 hx 0.04 gx 0.20 gy 0.96 gz 0.60 wa -10 wz 100", "tw 8 hx 0.24 kx 0.88 gx 0.70 gy 1.12 gz 0.40 wa -2 wz 30",
                        "tw -46 hx 0.30 lean 18 gx 0.64 gy 1.20 gz -0.04 wa 4 wz -52", "tw -82 hy 0.88 lean 8 gx 0.16 gy 1.34 gz -0.16 wa 14 wz -126")
                .settle(3)
                // 二: 槌に振り回されるように一回転し、逆から殴り返す
                .coil(11, "tw -92 hy 0.74 lean 20 spin ~46 hx -0.12 rx 0.54 kx -0.48 gx 0.12 gy 1.02 gz -0.20 wa -8 wz -152")
                .cut(right(16, 16), "spin ~-70 tw -40 gx 0.44 gy 1.08 gz -0.14 wa 0 wz -78", "spin ~-78 tw 0 up 0.12 hy 0.86 gx 0.66 gz 0.10 wz -30 ky 0.2",
                        "spin ~-78 up 0.14", "spin ~-74 up 0.04 wz -10", "spin ~-62 up 0 tw 20 rx 0.70 kx -0.40 ky 0 gx 0.76 gz 0.30 wz 10",
                        "spin ~-44 tw 80 hy 0.80 lean 20 hx 0.18 gx 0.26 gy 1.20 gz 0.64 wa 6 wz 108")
                .settle(4)
                // 三: 沈んで止まり、天井まで振りかぶって落とす
                .coil(12, "hy 0.62 lean 38 tw 64 hx -0.24 hd -14 rx -0.56 kx 0.40 gx -0.20 gy 1.10 gz 0.50 wa 170 wz 20")
                .flow(5, "up 0.90 hy 1.05 lean -26 tw 20 hx -0.06 hd 12 ry 0.5 ky 0.4 rx -0.3 kx 0.1 gx -0.20 gy 2.06 gz 0.22 wa 160 wz 0")
                .pass(3, "up 1.00 lean -22").cut(right(22, 22), PLUNGE).settle(18, 0.2)
                .flow(8, "hy 0.84 lean 14 tw 20 hx 0.00 gx 0.40 gy 1.00 gz 0.34 wa 10 wz 14").recover(16);
        DuelPhrase side = phrase()
                .coil(8, "hy 0.90 lean 8 tw -60 rx 0.30 kx -0.34 gx 0.20 gy 1.30 gz -0.10 wa 20 wz -120").coil(11, DRAG + " hy 0.72 spin ~-30")
                .cut(right(28, 32), "spin ~20 tw 40 hx 0.06 gx 0.30 gy 1.00 gz 0.60 wa -6 wz 86", "spin ~10 tw -6 hx 0.34 kx 1.00 gx 0.78 gy 1.18 gz 0.30 wa 2 wz 12",
                        "tw -60 hx 0.40 lean 14 gx 0.60 gy 1.34 gz -0.10 wa 14 wz -72", "tw -92 hy 0.90 lean 2 gx 0.10 gy 1.50 gz -0.16 wa 26 wz -140")
                // 勢いを殺しきれず、体が持っていかれる
                .flow(5, "spin ~60 tw -70 rx 0.44 kx -0.30 hy 0.80 lean 18 hx 0.10").settle(8, 0.3).recover(20);
        DuelPhrase rise = phrase()
                .coil(22, "hy 0.62 lean 40 tw 70 hx -0.20 hd -14 rx -0.66 kx 0.44 gx -0.06 gy 0.80 gz 0.60 wa -24 wz 122")
                .cut(right(26, 30), "tw 30 hx 0.10 hy 0.72 gx 0.36 gy 0.72 gz 0.46 wa -28 wz 60", "tw 0 hx 0.30 hy 0.92 lean 12 kx 0.70 gx 0.88 gy 1.10 gz 0.24 wa 2 wz 0",
                        "tw -10 up 0.24 hy 1.06 lean -12 gx 0.60 gy 1.86 gz 0.18 wa 64 wz -6", "up 0.44 lean -26 pitch -8 gx 0.06 gy 2.10 gz 0.16 wa 118 wz 0 ry 0.2 ky 0.3")
                .pass(3, "up 0.30").pass(2, "up 0 pitch 0 hy 0.78 lean -8 ry 0 ky 0 rx -0.50 kx 0.50 gx -0.14 gy 1.84 wa 146").settle(8, 0.3).recover(18);
        return List.of(
                combo("三連槌", MotionSpec.Usage.at(0, 7.0, 34, 100), three),
                slam("床鳴らし", new MotionSpec.Leap(20, 14, 2.4), MotionSpec.Damage.of(20), 9, MotionSpec.Usage.at(3.0, 14, 26, 130),
                        "hy 0.60 lean 42 tw 70 hx -0.20 hd -14 rx -0.50 kx 0.44 gx -0.12 gy 0.98 gz 0.66 wa 0 wz 130",
                        "hy 1.04 lean -26 tw 20 hx 0 hd 8 gx -0.18 gy 2.06 gz 0.22 wa 158 wz 0 pitch 0",
                        "pitch 322 lean -22", "pitch 360 hy 0.58 lean 48 tw -16 hx 0.30 kx 0.84 rx -0.66 gx 0.80 gy 0.72 gz 0.14 wa -32 wz -6"),
                single("横殴り", 0.6, 6.0, MotionSpec.Usage.at(0, 5.0, 20, 70), side),
                single("突き上げ", 4.0, 1.0, MotionSpec.Usage.at(0, 4.5, 18, 100), rise));
    }

    // ------------------------------------------------------------ 大剣：次元のかなた

    private List<MotionSpec> great() {
        DuelPhrase memory = phrase()
                // 一: 大上段の袈裟
                .coil(14, "hy 0.94 lean -12 tw 84 hx -0.18 hd 0 rx -0.60 kx 0.40 gx -0.24 gy 1.84 gz 0.52 wa 60 wz 140")
                .cut(right(12, 12), "tw 36 hx 0.06 gx 0.36 gy 1.78 gz 0.56 wa 46 wz 62", "tw -8 hx 0.26 hy 0.84 lean 22 kx 0.88 gx 0.84 gy 1.26 gz 0.18 wa 4 wz 4",
                        "tw -56 hx 0.32 hy 0.76 lean 30 gx 0.54 gy 0.86 gz -0.10 wa -18 wz -66", "tw -80 gx 0.16 gy 0.84 gz -0.16 wa -16 wz -124")
                .settle(2)
                // 二: 抜けた刃を背へ回し、跳び上がりながら逆袈裟
                .coil(9, "tw -92 hy 0.72 lean 26 spin ~40 hx -0.08 rx 0.50 kx -0.50 gx 0.06 gy 0.86 gz -0.18 wa -14 wz -156")
                .cut(right(12, 12), "spin ~-76 tw -40 hy 0.86 up 0.12 hx 0.10 gx 0.50 gy 1.00 gz -0.14 wa -6 wz -80", "spin ~-80 tw 0 up 0.30 hy 1.0 lean 10 hx 0.16 gx 0.84 gy 1.20 gz 0.10 wa 10 wz -26 ry 0.3 ky 0.2",
                        "spin ~-80 up 0.48 roll -14 gy 1.50 wa 22 wz -4", "spin ~-72 up 0.40 roll -8 gy 1.66 wa 32 wz 20", "spin ~-58 up 0.16 roll 0 tw 40 gx 0.44 gy 1.80 gz 0.50 wa 46 wz 76 ry 0 ky 0",
                        "spin ~-34 up 0 tw 84 hy 0.90 lean -4 rx -0.50 kx 0.50 gx -0.10 gy 1.84 gz 0.56 wa 54 wz 136")
                .settle(3)
                // 三: 沈み込み、床すれすれを大きく一回転
                .coil(9, "tw 90 hy 0.66 lean 32 spin ~-20 hx -0.12 rx -0.64 kx 0.52 gx -0.10 gy 0.98 gz 0.70 wa 8 wz 122")
                .cut(right(12, 12), "spin ~52 tw 44 gx 0.44 gy 0.94 gz 0.60 wa -2 wz 72", "spin ~78 tw 10 gx 0.68 gz 0.44 wz 44 hy 0.72", "spin ~78 tw 0", "spin ~72",
                        "spin ~60 tw -20 wz 10", "spin ~40 tw -66 hy 0.74 lean 26 hx 0.18 kx 0.72 rx -0.58 gx 0.46 gy 1.00 gz -0.08 wa -4 wz -90")
                .settle(3)
                // 四: 切っ先を相手へ据え、長く踏み込んで突く
                .coil(12, "tw 78 hy 0.80 lean 8 hx -0.30 hd -8 rx -0.74 kx 0.44 gx -0.34 gy 1.44 gz 0.40 wa 2 wz -2")
                .cut(right(14, 14), "tw 20 hx 0.16 kx 1.00 gx 0.40 gy 1.34 gz 0.28 wz 0", "tw -44 hx 0.52 hy 0.74 lean 34 rx -0.76 gx 1.04 gy 1.26 gz 0.10 wz -2", "hx 0.60 gx 1.10")
                .settle(4, 0.5)
                // 五: 引き抜いた勢いで跳び、彼方から落とす
                .coil(9, "tw 50 hy 0.62 lean 36 hx -0.20 kx 0.40 rx -0.46 gx -0.20 gy 1.00 gz 0.50 wa 176 wz 20")
                .flow(5, "up 1.10 hy 1.05 lean -26 tw 20 hx -0.04 hd 12 ry 0.5 ky 0.4 rx -0.3 kx 0.1 gx -0.22 gy 2.06 gz 0.22 wa 164 wz 0")
                .pass(3, "up 1.25 lean -22").cut(right(18, 18), PLUNGE).settle(16, 0.25)
                .flow(7, "hy 0.96 lean 0 tw 30 hx 0.04 gx 0.30 gy 1.04 gz 0.44 wa -20 wz 30").recover(15);
        var beyond = run(20, 32, 11.0);
        DuelPhrase sever = phrase()
                .coil(20, "tw 86 hy 0.72 lean 24 hx -0.30 hd -14 rx -0.84 kx 0.44 gx -0.38 gy 1.28 gz 0.44 wa 0 wz -2")
                .pass(2, "tw 20 hy 0.66 lean 40 hx 0.20 kx 1.00 rx -0.90 gx 0.70 gy 1.26 gz 0.24")
                .pass(beyond.endTick() - 25, "tw -40 lean 44 hx 0.30 gx 1.04 gy 1.22 gz 0.12");
        // 抜けざまに体を返し、背中越しに薙ぐ
        sever.pass(1, "spin ~70 tw 0 hy 0.76 lean 20 kx 0.40 gx 0.74 gy 1.20 gz 0.44 wa 2 wz 40").pass(1, "spin ~84").pass(1, "spin ~84 wz 30").pass(1, "spin ~72 tw -20 wz 10")
                .pass(1, "spin ~50 tw -60 hy 0.74 lean 28 hx 0.20 kx 0.74 rx -0.66 gx 0.48 gy 1.06 gz -0.06 wa -2 wz -84")
                .struck(right(26, 30), beyond.startTick() + 2, sever.end()).settle(11, 0.3).recover(17);
        DuelPhrase ring = phrase().coil(16, "hy 0.66 lean 32 tw 90 spin ~-70 hx -0.10 hd -8 rx -0.60 kx 0.52 gx -0.10 gy 1.00 gz 0.70 wa 10 wz 120");
        int around = ring.end() + 1;
        ring.pass(1, "spin ~60 tw 44 gx 0.44 gy 0.98 gz 0.60 wa 0 wz 72").pass(1, "spin ~72 tw 8 gx 0.68 gz 0.44 wz 44 hy 0.76 roll -8")
                .pass(3, "spin ~218 roll 8").pass(3, "spin ~218 roll -6 up 0.22 hy 0.96 gy 1.36 ry 0.2 ky 0.2").pass(2, "spin ~138 up 0.04 roll 0 ry 0 ky 0 hy 0.84")
                .pass(1, "spin ~54 up 0").pass(1, "spin ~30 tw -56 hy 0.74 lean 28 hx 0.18 kx 0.72 rx -0.60 gx 0.48 gy 1.00 gz -0.06 wa -6 wz -82")
                .struck(right(24, 28), around, ring.end()).settle(10, 0.3).recover(17);
        return List.of(
                combo("追想五連", MotionSpec.Usage.at(0, 8.0, 34, 110), memory),
                dash("彼方断ち", beyond, false, MotionSpec.Usage.at(5.0, 17, 28, 90), sever),
                single("大輪", 1.0, 4.0, MotionSpec.Usage.at(0, 5.5, 20, 100), ring),
                slam("落星", new MotionSpec.Leap(22, 18, 5.0), MotionSpec.Damage.of(22), 10, MotionSpec.Usage.at(5.0, 18, 24, 140),
                        "hy 0.58 lean 44 tw 60 hx -0.20 hd -14 rx -0.50 kx 0.44 gx -0.12 gy 0.98 gz 0.66 wa 0 wz 130",
                        "hy 1.04 lean -26 tw 20 hx 0 hd 8 gx -0.18 gy 2.06 gz 0.22 wa 160 wz 0 pitch 20",
                        "pitch 330 lean -22", "pitch 360 hy 0.56 lean 48 tw -16 hx 0.30 kx 0.84 rx -0.66 gx 0.80 gy 0.70 gz 0.14 wa -32 wz -6"));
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
        int cut = AttendantDefinition.SHIFT_CUT;
        // 胸の前へ引き寄せて屈み、天へ突き上げ、回りながら空を裂く
        DuelPhrase phrase = phrase()
                .coil(14, "hy 0.72 lean 34 tw 0 hd 16 hx -0.10 rx -0.34 kx 0.34 gx 0.34 gy 1.06 gz 0.10 wa 84 wz 0"
                        + (paired ? " gz -0.14 wa 66 wz -34 lx 0.34 ly 1.06 lz 0.14 wb 66 wy -34" : ""))
                .flow(7, "hy 1.06 lean -16 hd -18 gx 0.10 gy 2.14 gz 0.22 wa 92"
                        + (paired ? " gz -0.06 wa 84 wz -20 lx 0.10 ly 2.14 lz 0.06 wb 84 wy -20" : ""))
                .settle(cut - 36, 0.2)
                .coil(8, "hy 0.70 lean 24 tw 84 spin ~-40 hd -8 hx -0.16 rx -0.64 kx 0.50 gx -0.28 gy 1.00 gz 0.62 wa -8 wz 154"
                        + (paired ? " lx 0.20 ly 1.04 lz 0.20 wb -6 wy -126" : ""))
                .pass(2, "spin ~20 tw 40 gx 0.34 gy 1.10 gz 0.62 wa 0 wz 76" + (paired ? " wy -110" : ""))
                .pass(2, "spin ~10 tw -6 hx 0.24 kx 0.84 hy 0.86 gx 0.84 gy 1.40 gz 0.20 wa 16 wz 4" + (paired ? " lx 0.34 ly 1.10 lz 0.10 wb 4 wy -70" : ""))
                .pass(2, "spin ~10 tw -48 hy 1.0 lean 2 gx 0.48 gy 1.80 gz -0.14 wa 50 wz -70" + (paired ? " lx 0.84 ly 1.40 lz -0.16 wb 20 wy 0" : ""))
                .pass(1, "tw -70 hy 1.05 lean -8 gx 0.14 gy 1.90 gz -0.16 wa 66 wz -112" + (paired ? " lx 0.44 ly 1.84 lz -0.56 wb 52 wy 68" : ""))
                .settle(4);
        Animation animation = bake(AttendantDefinition.SHIFT, phrase, tick -> DuelRig.Footing.PLANTED);
        return new MotionSpec(AttendantDefinition.SHIFT, animation, MotionSpec.Idle.of(idle), Optional.empty(), List.of(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), false,
                MotionSpec.Usage.ANY);
    }
}
