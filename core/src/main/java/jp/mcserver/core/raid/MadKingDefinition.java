package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 覇権の狂王（`raid_species.md` §3）。レイド個体の3種目、出現順は5番目。
 *
 * <p><b>戦場そのものが王の体の延長である。</b>本体の近接攻撃は {@link MotionSpec} でこのクラスが持ち、
 * 並行して進む2つの系統——幻の軍勢（{@link PhantomArmy}）と地形の作り変え
 * （{@link RoyalField}・{@link Bulwark}）——は、寸法と規則だけを core に置き、
 * 駆動は plugin 側（{@code MadKingBoss}）が行う。
 *
 * <p><b>数値はすべて仮である。</b>実機で遊んでから調整する。
 */
public final class MadKingDefinition {

    private MadKingDefinition() {
    }

    // ------------------------------------------------------------ 基準値

    /** 種の識別子。 */
    public static final String ID = "mad_king";

    /** 基準体力（参加1名）。 */
    public static final long BASE_HEALTH = 700;

    /** 武器の判定に足す余裕（ブロック）。 */
    public static final double WEAPON_REACH = 2.0;

    /** 密着せず止まる距離（ブロック）。 */
    public static final double STANDOFF_BLOCKS = 3.0;

    /** 移動速度（ブロック / 20tick）。<b>歩いて追う力は弱い。</b>追い詰めるのは地形の役目である。 */
    public static final double MOVE_SPEED = 1.6;

    /** 高さ（ブロック）。王冠の先まで。 */
    public static final double HEIGHT = 3.3;

    /** 幅（ブロック）。 */
    public static final double WIDTH = 1.4;

    /** 王笏の握りから先端までの長さ（ブロック）。柄は手の後ろへさらに 1.0 伸びる。 */
    public static final double SCEPTRE_LENGTH = 2.1;

    public static final double PLAYER_HEIGHT = 1.8;

    /** 攻撃を受け付ける距離（ブロック）。 */
    public static final double ATTACK_RANGE_BLOCKS = 10.0;

    /** 1回の姿勢更新で回れる角度の上限（度）。 */
    public static final double MAX_TURN_DEGREES = 12.0;

    public static final double BASE_KNOCKBACK = 0.1;

    public static final int IDLE_TRACKING_DELAY_TICKS = 10;

    /** 王笏に当てたときに通す割合。的として大きいので、衛士の剣と同じく免疫にはしない。 */
    public static final double SCEPTRE_DAMAGE_MULTIPLIER = 0.8;

    /** 露出中の頭の倍率。 */
    public static final double HEAD_MULTIPLIER = 2.5;

    /** 第二・第三形態へ入る体力の割合（%）。 */
    public static final int SIEGE_THRESHOLD = 70;
    public static final int COLLAPSE_THRESHOLD = 35;

    /** 形態の名前。 */
    public static final String AUDIENCE = "第一形態「謁見」";
    public static final String SIEGE = "第二形態「籠城」";
    public static final String COLLAPSE = "第三形態「落城」";

    /** 技の名前。plugin 側が進行を見分けるために使う。 */
    public static final String SWEEP = "王笏薙ぎ";
    public static final String THRUST = "断罪突き";
    public static final String THRONE_DROP = "玉座落とし";
    public static final String DECREE = "勅命";
    public static final String RELOCATION = "遷都";

    /** 玉座落とし。跳び上がる tick・滞空・頂点・着地点が光り始める tick。 */
    public static final int DROP_LEAP_TICK = 24;
    public static final int DROP_FLIGHT_TICKS = 28;
    public static final double DROP_APEX = 8.0;
    public static final int DROP_WARNING_TICKS = 40;
    /** 直撃の半径（ブロック）。 */
    public static final double DROP_DIRECT_RADIUS = 3.0;
    /** 波の半径・高さ・速さ（毎秒のブロック数）。 */
    public static final double DROP_WAVE_RADIUS = 12.0;
    public static final double WAVE_HEIGHT = 1.5;
    public static final double WAVE_SPEED = 10.0;

    /** 骨格に属さない飾り（玉座・幻の兵・矢・石）のモデル識別子と縮尺の分母。 */
    public static final int THRONE_MODEL = 4101;
    public static final int SPEARMAN_MODEL = 4102;
    public static final int ARCHER_MODEL = 4103;
    public static final int RIDER_MODEL = 4104;
    public static final int ARROW_MODEL = 4105;
    public static final int STONE_MODEL = 4106;
    public static final double PROP_MODEL_SCALE = 4.0;
    /** 駆ける騎兵の4コマ。1コマ目は {@link #RIDER_MODEL} である。 */
    public static final List<Integer> RIDER_FRAMES = List.of(RIDER_MODEL, 4107, 4108, 4109);
    /** 兵の足元の魔法陣。直径1ブロックの板として描いてある。 */
    public static final int CIRCLE_MODEL = 4110;
    /** 消えていく槍兵と弓兵。後ろのものほど多く欠けている。 */
    public static final List<Integer> SPEARMAN_FADES = List.of(4111, 4112, 4113, 4114);
    public static final List<Integer> ARCHER_FADES = List.of(4115, 4116, 4117, 4118);

    // ------------------------------------------------------------ 見た目の方式

    private static boolean authoredModels = false;

    /** 描いたモデルを使っているか（{@link KnightDefinition} と同じ仕組み）。 */
    public static boolean authoredModels() {
        return authoredModels;
    }

    public static void useAuthoredModels(boolean authored) {
        authoredModels = authored;
    }

    /** 描いたモデルを載せるアイテム。 */
    public static final String MODEL_ITEM = "PAPER";

    private static Appearance look(Appearance vanilla, double modelScale) {
        return authoredModels ? vanilla.authoredAs(MODEL_ITEM, modelScale) : vanilla;
    }

    // ------------------------------------------------------------ 骨格

    private static final String ARMOR = "SMOOTH_QUARTZ";
    private static final String FRAME = "BLACK_CONCRETE";
    private static final String GOLD = "GOLD_BLOCK";
    private static final String CLOTH = "PURPLE_CONCRETE";
    private static final String GLOW = "AMETHYST_BLOCK";

    /** 腕（肩から肘・肘から握り）と足（腿・すね）の長さ。 */
    private static final double UPPER_ARM = 0.53;
    private static final double FOREARM = 0.53;
    private static final double THIGH = 0.76;

    /** 足の付け根の高さと、胴の中心の高さ。 */
    private static final double HIP = THIGH * 2;
    private static final double TORSO = 2.08;

    /** 外套の1枚ぶんの長さ。 */
    static final double CAPE_LENGTH = 1.17;

    /**
     * 部位ごとの、彫刻に対する大きさ。
     *
     * <p>顔と胸の模様は彫刻の中の位置で描くため、彫刻の座標は変えずに、表示するときの縮尺で
     * 大きさを決める。<b>体型（頭身）はここと骨格の長さで決まる。</b>
     */
    static double size(String part) {
        return switch (part) {
            case "頭", "王冠" -> 0.64;
            case "襟" -> 0.84;
            case "右肩", "左肩" -> 0.96;
            case "胴", "右腕", "左腕", "右前腕", "左前腕" -> 1.06;
            default -> 1;
        };
    }

    /**
     * 顎の先から頭頂までの長さ（ブロック）。頭頂は王冠の帯の上端で、尖塔は含めない。
     *
     * <p>{@link #crownOfHead()} をこれで割ったものが頭身である。
     */
    static double headLength() {
        return (4.75 + 0.85) / 16 * size("頭") + CROWN_RISE;
    }

    /** 直立したときの、床から頭頂までの高さ（ブロック）。 */
    static double crownOfHead() {
        return TORSO + NECK + CROWN_RISE + 0.85 / 16 * size("王冠");
    }

    /** 胴の中心から頭の原点、頭の原点から王冠の原点までの高さ。 */
    private static final double NECK = 0.74;
    private static final double CROWN_RISE = 0.27 * 0.64;

    /**
     * 骨格。<b>7頭身半。</b>足 0〜1.52・胴 1.52〜2.63・頭 2.63〜3.03・王冠の先 3.30。
     *
     * <p>被弾するのは胴・頭・両肩・両腕・両足・王笏の9部位で、判定は計11個である
     * （王笏だけ3つに分ける）。
     */
    public static Rig rig() {
        List<Rig.Part> parts = new ArrayList<>();
        solid(parts, "胴", null, pos(0, TORSO, 0), 4001, Appearance.box(ARMOR, 0.80, 1.12, 0.56), 2.5);
        parts.add(part("頭", "胴", pos(0, NECK, 0.02), 4002)
                .looks(look(Appearance.box(ARMOR, 0.46, 0.46, 0.46), 2 * size("頭")))
                .weakPoint(HEAD_MULTIPLIER, Rig.Gate.ON_EXPOSURE));
        solid(parts, "王冠", "頭", pos(0, CROWN_RISE, 0), 4003,
                Appearance.box(GOLD, 0.44, 0.24, 0.44).asDecoration(), 2);
        solid(parts, "襟", "胴", pos(0, 0.47, -0.10), 4004,
                Appearance.box(CLOTH, 0.84, 0.45, 0.20).asDecoration(), 2);
        solid(parts, "光輪", "胴", pos(0, 0.96, -0.50), 4005,
                Appearance.box(GLOW, 0.20, 0.20, 0.10).asDecoration(), 2.5);
        solid(parts, "右肩", "胴", pos(-0.47, 0.40, 0), 4006,
                Appearance.box(ARMOR, 0.40, 0.40, 0.44), 2);
        solid(parts, "左肩", "胴", pos(0.47, 0.40, 0), 4007,
                Appearance.box(ARMOR, 0.40, 0.40, 0.44), 2);
        limb(parts, "右腕", "右前腕", pos(-0.45, 0.35, 0), 0.28, UPPER_ARM, UPPER_ARM + FOREARM,
                4008, 4010);
        limb(parts, "左腕", "左前腕", pos(0.45, 0.35, 0), 0.28, UPPER_ARM, UPPER_ARM + FOREARM,
                4009, 4011);
        limb(parts, "右足", "右すね", pos(-0.18, HIP - TORSO, 0), 0.32, THIGH, HIP, 4012, 4014);
        limb(parts, "左足", "左すね", pos(0.18, HIP - TORSO, 0), 0.32, THIGH, HIP, 4013, 4015);
        parts.add(part("王笏", "右前腕", posRot(0, -FOREARM, 0, -90, 0, 0), 4016)
                .looks(look(Appearance.limb(GOLD, 0.16, SCEPTRE_LENGTH, 0.16), 4))
                .reducedDamage(SCEPTRE_DAMAGE_MULTIPLIER).segments(3));
        solid(parts, "外套", "胴", posRot(0, 0.45, -0.31, 14, 0, 0), 4017,
                Appearance.limb(CLOTH, 0.84, CAPE_LENGTH, 0.06).asDecoration(), 4);
        solid(parts, "外套裾", "外套", posRot(0, -CAPE_LENGTH, 0, 12, 0, 0), 4018,
                Appearance.limb(CLOTH, 1.18, CAPE_LENGTH, 0.06).asDecoration(), 4);
        return new Rig(parts, HEIGHT, WIDTH);
    }

    /** 特別な性質を持たない部位。 */
    private static void solid(List<Rig.Part> parts, String name, String parent, Transform base,
                              int modelId, Appearance look, double modelScale) {
        parts.add(part(name, parent, base, modelId).looks(look(look, modelScale * size(name))));
    }

    /** 肘・膝で曲がる手足。判定は付け根側が全長のまま持つ。 */
    private static void limb(List<Rig.Part> parts, String upper, String lower, Transform base,
                             double thickness, double half, double whole, int upperId, int lowerId) {
        parts.add(part(upper, "胴", base, upperId)
                .looks(look(Appearance.limb(FRAME, thickness, half, thickness), 2 * size(upper)))
                .hitShape(Appearance.limb(FRAME, thickness, whole, thickness)));
        parts.add(part(lower, upper, pos(0, -half, 0), lowerId)
                .looks(look(Appearance.limb(ARMOR, thickness, whole - half, thickness)
                        .asDecoration(), 2 * size(lower))));
    }

    // ------------------------------------------------------------ 個体

    public static RaidSpecies boss() {
        return new RaidSpecies(ID, "覇権の狂王", BASE_HEALTH, rig(),
                List.of(phaseOne(), phaseTwo(), phaseThree()));
    }

    /** 謁見。床はすべて無事。城壁が立つ。 */
    public static RaidSpecies.Phase phaseOne() {
        return new RaidSpecies.Phase(AUDIENCE, 100, List.of(
                sweep(new MotionSpec.Damage(26, 30), false, 60),
                thrust(new MotionSpec.Damage(30, 34), 60)),
                "城壁を盾にせよ。騎兵を城壁へ誘えば王がよろめく", null,
                new RaidSpecies.Behavior(60, 60, MOVE_SPEED, idle(), walk()), rig());
    }

    /** 籠城。床が奪われ、高台がせり上がる。 */
    public static RaidSpecies.Phase phaseTwo() {
        return new RaidSpecies.Phase(SIEGE, SIEGE_THRESHOLD, List.of(
                sweep(new MotionSpec.Damage(28, 32), true, 50),
                thrust(new MotionSpec.Damage(32, 36), 50),
                throneDrop(MotionSpec.Damage.of(30), 50)),
                "光る床から離れよ。波は高台でかわせる", null,
                new RaidSpecies.Behavior(50, 40, MOVE_SPEED, idle(), walk()), rig());
    }

    /** 落城。外側の床が戻らなくなり、勅命が下る。 */
    public static RaidSpecies.Phase phaseThree() {
        return new RaidSpecies.Phase(COLLAPSE, COLLAPSE_THRESHOLD, List.of(
                sweep(new MotionSpec.Damage(30, 34), true, 40),
                thrust(new MotionSpec.Damage(34, 38), 40),
                throneDrop(MotionSpec.Damage.of(32), 40),
                decree(40)),
                "外側の床は戻らない。勅命には従うか、王笏を打って止めよ", null,
                new RaidSpecies.Behavior(40, 40, MOVE_SPEED, idle(), walk()), rig());
    }

    /** 玉座落としの直撃のダメージ。 */
    public static double directDropDamage(String phase) {
        return COLLAPSE.equals(phase) ? 45 : 42;
    }

    // ------------------------------------------------------------ 技

    private static final DuelPose.Style STYLE = DuelPose.Style.SCEPTRE;

    /** 最初の一振り。体が高いので、人の胸の高さまで王笏を下げて払う。 */
    private static final DuelMove LOW_SWEEP = DuelMove.move(STYLE, "低薙ぎ", 40, 8, 18, true,
            DuelMove.key(7, DuelMove.Ease.SMOOTH,
                    "gx 0 gy 1.22 gz 0.55 wa -4 wz 105 tw 72 hx -0.1"),
            DuelMove.key(13, DuelMove.Ease.IN,
                    "gx 0.78 gy 1.00 gz 0.24 wa -10 wz 8 tw 10 lean 16 hx 0.26 kx 0.6 hy 0.95"),
            DuelMove.key(19, DuelMove.Ease.OUT,
                    "gx 0.52 gy 0.98 gz -0.02 wa -10 wz -84 tw -45 lean 18 hx 0.28 kx 0.6 hy 0.94"),
            DuelMove.key(24, DuelMove.Ease.SMOOTH, ""),
            DuelMove.key(40, DuelMove.Ease.SMOOTH, DuelMove.BACK));

    /** 返しの一振り。左へ振り切ったところから、右へ払い戻す。 */
    private static final DuelMove RETURN_SWEEP = DuelMove.move(STYLE, "返し薙ぎ", 40, 8, 18, true,
            DuelMove.key(7, DuelMove.Ease.SMOOTH,
                    "gx 0.42 gy 1.08 gz -0.20 wa -6 wz -100 tw -58 lean 12 hx 0.12 kx 0.45 rx -0.35"),
            DuelMove.key(13, DuelMove.Ease.IN,
                    "gx 0.80 gy 1.00 gz 0.26 wa -10 wz -6 tw 0 lean 16 hx 0.28 kx 0.55 hy 0.95"),
            DuelMove.key(19, DuelMove.Ease.OUT,
                    "gx 0.46 gy 0.98 gz 0.62 wa -10 wz 85 tw 52 lean 18 hx 0.28 kx 0.55 hy 0.94"),
            DuelMove.key(24, DuelMove.Ease.SMOOTH, ""),
            DuelMove.key(40, DuelMove.Ease.SMOOTH, DuelMove.BACK));

    private static DuelRig duel() {
        return new DuelRig(rig(), STYLE);
    }

    private static DuelScript script() {
        return new DuelScript(STYLE);
    }

    private static MotionSpec.DamageWindow window(DuelScript script, int index,
                                                  MotionSpec.Damage damage) {
        int[] window = script.window(index);
        return new MotionSpec.DamageWindow("王笏", window[0], window[1], damage);
    }

    /** 王笏薙ぎ。前方を大きく払う。第二形態からは返しの2段目が付く。 */
    static MotionSpec sweep(MotionSpec.Damage damage, boolean twice, int idle) {
        DuelScript script = script().strike(14, LOW_SWEEP);
        if (twice) {
            script.hold(script.end() + 2).strike(script.end() + 12, RETURN_SWEEP);
        }
        script.recover(4, 12);
        List<MotionSpec.DamageWindow> windows = twice
                ? List.of(window(script, 0, damage), window(script, 1, damage))
                : List.of(window(script, 0, damage));
        Animation animation = duel().bake(SWEEP, script, tick -> DuelRig.Footing.PLANTED);
        return new MotionSpec(SWEEP, animation, MotionSpec.Idle.of(idle), Optional.empty(), windows,
                Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.of(new MotionSpec.Knockback(0.8, 4.0)), Optional.empty(), true,
                MotionSpec.Usage.at(0, 5.0, 40, 30));
    }

    /** 断罪突き。長く構えてから3ブロック踏み込んで突く。構えのあいだに打ち込めば止められる。 */
    static MotionSpec thrust(MotionSpec.Damage damage, int idle) {
        DuelScript script = script().strike(24, DuelMove.LANCE_FSMASH).recover(6, 14);
        var step = MotionSpec.Charge.steady(24, 15.0, 3.0);
        Animation animation = duel().bake(THRUST, script, tick -> DuelRig.Footing.PLANTED);
        return new MotionSpec(THRUST, animation, MotionSpec.Idle.of(idle),
                Optional.of(new MotionSpec.Parry(0, 24, KnightDefinition.PARRY_BASE_DAMAGE,
                        KnightDefinition.PARRY_DAMAGE_INCREASE)),
                List.of(window(script, 0, damage)), Optional.empty(), Optional.of(step),
                Optional.empty(), Optional.of(new MotionSpec.Knockback(0.5, 5.0)),
                Optional.empty(), false, MotionSpec.Usage.at(2.0, 8.0, 30, 60));
    }

    /** 玉座に腰かけた姿勢。 */
    private static final DuelPose SEATED = STYLE.base.with("hy 0.62 hx -0.12 lean -6 tw 4 gx 0.42 "
            + "gy 1.02 gz 0.60 wa 86 wz 6 lx 0.42 ly 0.98 lz -0.60 rx 0.42 kx 0.46");

    /** 玉座落とし。玉座ごと跳び上がり、狙った相手の位置へ落ちて波を起こす。 */
    static MotionSpec throneDrop(MotionSpec.Damage wave, int idle) {
        int landing = DROP_LEAP_TICK + DROP_FLIGHT_TICKS;
        DuelPose raised = SEATED.with("gx 0.30 gy 1.86 gz 0.52 wa 78 lean -12");
        DuelPose slam = SEATED.with("hy 0.56 gx 0.62 gy 0.86 gz 0.46 wa 68 lean 16");
        var leap = new MotionSpec.Leap(DROP_LEAP_TICK, DROP_FLIGHT_TICKS, DROP_APEX);
        var area = new MotionSpec.AreaEffect(DROP_WAVE_RADIUS, 0.3, wave, WAVE_SPEED);
        DuelScript script = script().to(10, SEATED, DuelMove.Ease.SMOOTH).hold(14)
                .to(DROP_LEAP_TICK, raised, DuelMove.Ease.OUT).hold(landing - 4)
                .to(landing, slam, DuelMove.Ease.IN);
        script.hold(landing + area.ticksToFullRadius()).to(script.end() + 14, STYLE.base,
                DuelMove.Ease.SMOOTH);
        Animation animation = duel().bake(THRONE_DROP, script, tick -> DuelRig.Footing.PLANTED);
        return new MotionSpec(THRONE_DROP, animation, MotionSpec.Idle.of(idle), Optional.empty(),
                List.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.of(new MotionSpec.Knockback(2.0, 4.0)), Optional.of(area), false,
                MotionSpec.Usage.at(6.0, 60.0, 30, 240), Optional.of(leap));
    }

    /** 勅命。玉座で浮かび、命令を下す。判定は {@link RoyalDecree}。 */
    static MotionSpec decree(int idle) {
        DuelPose raised = SEATED.with("gx 0.34 gy 1.92 gz 0.55 wa 88 wz 2 lx 0.72 ly 1.42 lz -0.50 "
                + "lean -4");
        DuelPose struck = SEATED.with("gx 0.72 gy 0.92 gz 0.46 wa 60 lean 14 lx 0.30");
        DuelScript script = script().to(16, SEATED, DuelMove.Ease.SMOOTH)
                .to(30, raised, DuelMove.Ease.OUT).hold(RoyalDecree.JUDGE_TICK - 3)
                .to(RoyalDecree.JUDGE_TICK, struck, DuelMove.Ease.IN)
                .hold(RoyalDecree.JUDGE_TICK + 10)
                .to(RoyalDecree.JUDGE_TICK + 24, STYLE.base, DuelMove.Ease.SMOOTH);
        Animation animation = duel().bake(DECREE, script, tick -> DuelRig.Footing.PLANTED);
        return new MotionSpec(DECREE, animation, MotionSpec.Idle.of(idle), Optional.empty(),
                List.of(), Optional.of(new MotionSpec.Interrupt("王笏",
                        RoyalDecree.INTERRUPT_TICK, 60)),
                Optional.empty(), Optional.empty(),
                Optional.of(new MotionSpec.Knockback(1.0, 3.0)), Optional.empty(), false,
                MotionSpec.Usage.at(0, 60.0, 30, 500));
    }

    /**
     * 遷都。段階の移行でだけ使う。中央へ戻って王笏を突き、戦場を建て直す
     * （進行の tick は {@link RoyalField.Relocation}）。
     */
    public static MotionSpec relocation() {
        DuelPose raised = STYLE.base.with("gx 0.42 gy 1.95 gz 0.30 wa 88 wz 0 two 0.9 tw 4 lean -8 "
                + "hy 1.06");
        DuelPose planted = STYLE.base.with("gx 0.55 gy 1.00 gz 0.20 wa 90 wz 0 two 1 tw 0 lean 10 "
                + "hy 0.90 rx -0.30 kx 0.35");
        int strike = RoyalField.Relocation.STRIKE_TICK;
        DuelScript script = script().to(strike - 6, raised, DuelMove.Ease.SMOOTH)
                .hold(strike - 3).to(strike, planted, DuelMove.Ease.IN)
                .hold(RoyalField.Relocation.WAVE_TICK - 14)
                .to(RoyalField.Relocation.WAVE_TICK - 4, raised, DuelMove.Ease.SMOOTH)
                .to(RoyalField.Relocation.WAVE_TICK, planted, DuelMove.Ease.IN)
                .hold(RoyalField.Relocation.END_TICK - 14)
                .to(RoyalField.Relocation.END_TICK, STYLE.base, DuelMove.Ease.SMOOTH);
        return new MotionSpec(RELOCATION, duel().bake(RELOCATION, script,
                tick -> DuelRig.Footing.PLANTED), MotionSpec.Idle.of(40), Optional.empty(),
                List.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), false);
    }

    // ------------------------------------------------------------ 待機と歩行

    private static final int IDLE_LOOP_TICKS = 40;
    /** 右足と左足で1歩ずつ進む時間。足が床を滑って見えないよう、移動速度に合わせてある。 */
    private static final int WALK_STRIDE_TICKS = 24;

    static Animation idle() {
        Animation stance = duel().bake("待機", IDLE_LOOP_TICKS, true,
                tick -> DuelPose.breathing(STYLE, 2 * Math.PI * tick / IDLE_LOOP_TICKS),
                tick -> DuelRig.Footing.PLANTED);
        return stance.replacing(Map.of("光輪", List.of(turn(0, 0), turn(20, 4), turn(40, 0))));
    }

    /** 歩行。前へのめらず、王笏を立てたまま悠然と歩く。 */
    static Animation walk() {
        return duel().bake("歩行", WALK_STRIDE_TICKS, true, tick -> {
            double phase = 2 * Math.PI * tick / WALK_STRIDE_TICKS;
            double s = Math.sin(phase);
            return STYLE.base.with(DuelPose.Field.HY, 1.0 + 0.03 * Math.abs(s))
                    .with(DuelPose.Field.LEAN, 5).with(DuelPose.Field.TW, 10 + 5 * s)
                    .with(DuelPose.Field.GX, 0.36 + 0.05 * s)
                    .with(DuelPose.Field.WA, 78 + 3 * s)
                    .with(DuelPose.Field.LX, 0.16 + 0.14 * s)
                    .with(DuelPose.Field.RX, 0.20 * s).with(DuelPose.Field.RY, 0)
                    .with(DuelPose.Field.KX, -0.20 * s).with(DuelPose.Field.KY, 0);
        }, tick -> DuelRig.Footing.run(0.30, 2 * Math.PI * tick / WALK_STRIDE_TICKS));
    }

    /** 光輪だけは体と別に、ゆっくり傾いで漂う。 */
    private static Animation.Keyframe turn(int tick, double roll) {
        return new Animation.Keyframe(tick, new Transform(new Vec3(0, roll * 0.008, 0),
                new Vec3(0, 0, roll), Vec3.ONE));
    }

    // ------------------------------------------------------------ 補助

    private static Rig.Part part(String name, String parent, Transform base, int modelId) {
        return new Rig.Part(name, parent, base, modelId);
    }

    private static Transform pos(double x, double y, double z) {
        return new Transform(new Vec3(x, y, z), Vec3.ZERO, Vec3.ONE);
    }

    private static Transform posRot(double x, double y, double z,
                                    double rx, double ry, double rz) {
        return new Transform(new Vec3(x, y, z), new Vec3(rx, ry, rz), Vec3.ONE);
    }
}
