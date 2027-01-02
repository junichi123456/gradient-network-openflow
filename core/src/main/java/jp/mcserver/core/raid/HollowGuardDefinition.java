package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 虚刃の衛士（`raid_species.md` §2）。レイド個体の2種目。
 *
 * <p><b>実体（本体の近接攻撃）は {@link MotionSpec} でこのクラスが持つ。</b>特殊
 * （浮遊する剣、第二形態から）は独立した系統として並行に進む設計であり、単一の
 * {@code MotionSpec} では表せない——浮遊剣の軌道・生成間隔・当たり判定は
 * {@link SwordRain}・{@link SpatialSlash}・{@link GroundSpike}・{@link GrandWhirl} の
 * 4クラスが持ち、駆動は plugin 側（{@code HollowGuardBoss} の {@code tickSpecial()}）が行う。
 *
 * <p><b>第一・第二・第三の3形態</b>を持つ。第二形態は実体の技に加えて特殊系統が解禁され、
 * 第三形態では特殊4種それぞれに金のオノが1本ずつ（全域大旋回だけは別の式で）加わる
 * （{@link GoldenAxe}）。
 */
public final class HollowGuardDefinition {

    private HollowGuardDefinition() {
    }

    // ------------------------------------------------------------ 基準値

    /** 基準体力（参加1名）。**仮の値。** 騎士型（600）と同じ値を暫定で置く。実測で調整する。 */
    public static final long BASE_HEALTH = 600;

    /** 武器のリーチ（ブロック）。武器が3倍サイズであることを踏まえ、騎士型（2.2）より長く取る。**仮の値。** */
    public static final double WEAPON_REACH = 4.5;

    /** 密着せず止まる距離（ブロック）。リーチが長いぶん、騎士型（3.5）より遠くで止まる。 */
    public static final double STANDOFF_BLOCKS = 4.0;

    /**
     * 実体系統の待機（tick）。**約10秒。** 特殊系統（{@link #SPECIAL_IDLE_TICKS}、約6秒）とは別の値を持つ。
     * 2系統が独立して並行に進むため、体感の手数は待ち時間の長さだけでは決まらない。
     */
    public static final int PHYSICAL_IDLE_TICKS = 200;

    /** 移動速度（ブロック / 20tick）。**仮の値。** 騎士型（6.0）と同じ値を暫定で置く。 */
    public static final double MOVE_SPEED = 6.0;

    /** 全長（ブロック）。ネザースケルトン相当（プレイヤーよりやや高い程度）。 */
    public static final double HEIGHT = 2.4;

    /** 幅（ブロック）。太さを倍にした実機調整を反映（§2「体型」）。 */
    public static final double WIDTH = 2.0;

    /** 剣の長さ（ブロック）。通常のプレイヤー用武器のおよそ3倍。 */
    public static final double SWORD_LENGTH = 3.0;

    /** プレイヤーの立ち姿の高さ（ブロック）。当たり判定の縦の線分に使う。 */
    public static final double PLAYER_HEIGHT = 1.8;

    /** 攻撃を受け付ける距離（ブロック）。個体からこれより遠くで放たれた攻撃は通らない。 */
    public static final double ATTACK_RANGE_BLOCKS = 10.0;

    /** 1回の姿勢更新で回れる角度の上限（度）。震えを抑える。 */
    public static final double MAX_TURN_DEGREES = 15.0;

    /** どの攻撃にも乗る最小の押し出し（ブロック）。 */
    public static final double BASE_KNOCKBACK = 0.1;

    /**
     * 待機中に相手を追う向きの遅れ（tick）。騎士型と同じ10tickを暫定で置く
     * （§12.6の共通の規約。個体ごとに変える理由が無ければ揃える）。
     */
    public static final int IDLE_TRACKING_DELAY_TICKS = 10;

    /**
     * 特殊系統の待機（tick）。**約6秒（仮の値）。** 実体系統（{@link #PHYSICAL_IDLE_TICKS}）とは
     * 別に、独立して並行に進む（§2「待ち時間」）。
     */
    public static final int SPECIAL_IDLE_TICKS = 120;

    // ------------------------------------------------------------ 素材

    private static final String BODY = "GRAY_CONCRETE";
    private static final String SWORD = "IRON_BLOCK";

    /**
     * 剣に攻撃を当てたときに通す割合。**実機で確認して決定**——剣の当たり判定が体に比べて
     * 大きく、ほとんどの攻撃が剣へ吸われてしまうため、免疫（0%）ではなく20%軽減とした
     * （§2「実装上の注意」）。
     */
    public static final double SWORD_DAMAGE_MULTIPLIER = 0.8;

    // ------------------------------------------------------------ 見た目の方式（騎士型と同じ仕組み）

    /**
     * リソースパックで描いたモデルを使うか（既定）。{@link KnightDefinition} と同じ仕組み。
     *
     * <p>false のあいだはバニラの素材を寸法どおりに引き伸ばして体型を示す。
     */
    public static final boolean AUTHORED_MODELS_DEFAULT = false;

    /**
     * いま描いたモデルを使うか。<b>実行中に切り替えられる。</b>
     * 検証用プラグインの {@code /raid model authored|vanilla} から切り替える
     * （騎士型と共通の1つのスイッチ。§2 参照）。
     */
    private static boolean authoredModels = AUTHORED_MODELS_DEFAULT;

    /** 描いたモデルを使っているか。 */
    public static boolean authoredModels() {
        return authoredModels;
    }

    /** 描いたモデルを使うかを切り替える。次に組む骨格から効く。 */
    public static void useAuthoredModels(boolean authored) {
        authoredModels = authored;
    }

    /** 描いたモデルを載せるアイテム。 */
    public static final String MODEL_ITEM = "PAPER";

    /**
     * 描いたモデルの縮小率。モデルの座標が −16〜32（3ブロック）に収まらない部位は、
     * この率で縮めて描き、描画側で戻す。剣（長さ3.0）だけが該当する
     * （{@link KnightDefinition#LONG_PART_MODEL_SCALE} と同じ考え方・同じ値）。
     */
    public static final double LONG_PART_MODEL_SCALE = 4.0;

    /**
     * 浮遊剣のモデルを描く縮尺の分母。<b>描画側は戻さない</b>——全長 48 単位を 1/3 で描くため、
     * 倍率1で全長1ブロックになり、表示の倍率がそのまま全長になる。
     */
    public static final double PHANTOM_MODEL_SCALE = 3.0;

    /**
     * 浮遊剣の素材に対応する、描いたモデルの識別子。技ごとに輪郭を変えて見分けられるようにする。
     *
     * @param material バニラの素材で表すときのアイテム名
     * @return モデル識別子。対応するモデルが無ければ 0
     */
    public static int phantomModelId(String material) {
        return switch (material) {
            case "IRON_SWORD" -> 3101;
            case "WOODEN_SWORD" -> 3102;
            case "DIAMOND_SWORD" -> 3103;
            case "NETHERITE_SWORD" -> 3104;
            case "GOLDEN_SWORD" -> 3105;
            case "GOLDEN_AXE" -> 3106;
            default -> 0;
        };
    }

    /**
     * 見た目を、その時点の方式（バニラの素材 / 描いたモデル）に合わせる
     * （{@link KnightDefinition} と同じ考え方）。
     */
    private static Appearance look(Appearance vanilla, double modelScale) {
        return authoredModels ? vanilla.authoredAs(MODEL_ITEM, modelScale) : vanilla;
    }

    private static Appearance look(Appearance vanilla) {
        return look(vanilla, 2.0);
    }

    // ------------------------------------------------------------ 骨格

    /**
     * 骨格。積み上げは足元を 0 として、足 0〜1.0・胴 1.0〜1.9（中心1.45）・頭 1.9〜2.4（中心2.15）。
     * 剣は右腕の子で、騎士型の槍と同じ「腕が下がった姿勢で正面へ水平に構える」基準回転を持つ。
     *
     * <p><b>体（胴・頭・両腕・両足）の太さは2倍にしてある</b>（実機で確認して調整）。
     * 縦（Y、身長・手足の長さ）はそのままで、横（X・Z、太さ）だけを倍にした——
     * 「太くする」であって「大きくする／高くする」ではないため、全長（{@link #HEIGHT}）は
     * 変わらない。腕・足の付け根の横方向のずらしも、胴が太くなった分だけ倍にして、
     * 胴に埋もれないようにしてある。剣（武器）は体ではないため対象外。
     *
     * <p><b>剣に攻撃を当てると、通常の{@link #SWORD_DAMAGE_MULTIPLIER}（80%）だけ個体へ通る</b>
     * （{@link Rig.Part#reducedDamage}）。騎士型の槍は免疫（{@link Rig.Part#immune()}）だが、
     * 虚刃の衛士の剣は当たり判定が大きく、免疫のままだとほとんどの攻撃が素通りしてしまうため、
     * 完全な免疫ではなく軽減にしてある。
     */
    public static Rig rig() {
        List<Rig.Part> parts = new ArrayList<>();
        parts.add(part("胴", null, pos(0, 1.45, 0), 3001)
                .looks(look(Appearance.box(BODY, 1.40, 0.90, 0.90))));
        parts.add(part("頭", "胴", pos(0, 0.70, 0), 3002)
                .looks(look(Appearance.box(BODY, 0.90, 0.45, 0.90))));
        limb(parts, "右腕", "右前腕", pos(-ARM_X, 0.35, 0), 0.70, 3003, 3008);
        limb(parts, "左腕", "左前腕", pos(ARM_X, 0.35, 0), 0.70, 3004, 3009);
        limb(parts, "右足", "右すね", pos(-LEG_X, -0.45, 0), 0.80, 3005, 3010);
        limb(parts, "左足", "左すね", pos(LEG_X, -0.45, 0), 0.80, 3006, 3011);
        parts.add(part("剣", "右前腕", posRot(0, -0.50, 0, -90, 0, 0), 3007)
                .looks(look(Appearance.limb(SWORD, 0.30, SWORD_LENGTH, 0.30),
                        LONG_PART_MODEL_SCALE))
                .reducedDamage(SWORD_DAMAGE_MULTIPLIER));
        parts.add(part("外套", "胴", posRot(0, 0.34, -0.32, 16, 0, 0), 3012)
                .looks(look(Appearance.limb(CAPE, 1.00, CAPE_LENGTH, 0.06).asDecoration(), 4)));
        parts.add(part("外套裾", "外套", posRot(0, -CAPE_LENGTH, 0, 14, 0, 0), 3013)
                .looks(look(Appearance.limb(CAPE, 1.30, CAPE_LENGTH, 0.06).asDecoration(), 4)));
        if (authoredModels) {
            // 周囲に浮かぶ剣の群れ。何本あっても1つのモデルにまとめ、表示実体は1つで済ませる。
            // 飾りであり、当たり判定も攻撃も持たない（特殊系統の浮遊剣とは別物）
            parts.add(part("剣陣", "胴", pos(0, 0, 0), 3014)
                    .looks(look(Appearance.box(SWORD, 1, 1, 1).asDecoration(), 6)));
        }
        return new Rig(parts, HEIGHT, WIDTH);
    }

    /** 腕と足の付け根の横の位置。太さの宣言（判定）は変えず、体の中心へ寄せてある。 */
    private static final double ARM_X = 0.66;
    private static final double LEG_X = 0.31;

    /** 外套の素材と、上半分の長さ。 */
    private static final String CAPE = "PURPLE_CONCRETE";
    private static final double CAPE_LENGTH = 0.62;

    /** 肘・膝で曲がる手足（長さ 1.00）。判定は付け根側が元の長さのまま持つ。 */
    private static void limb(List<Rig.Part> parts, String upper, String lower, Transform base,
                             double thickness, int upperId, int lowerId) {
        parts.add(part(upper, "胴", base, upperId)
                .looks(look(Appearance.limb(BODY, thickness, 0.50, thickness)))
                .hitShape(Appearance.limb(BODY, thickness, 1.00, thickness)));
        parts.add(part(lower, upper, pos(0, -0.50, 0), lowerId)
                .looks(look(Appearance.limb(BODY, thickness, 0.50, thickness).asDecoration())));
    }

    // ------------------------------------------------------------ 個体

    public static RaidSpecies boss() {
        return new RaidSpecies("hollow_guard", "虚刃の衛士", BASE_HEALTH, rig(),
                List.of(phaseOne(), phaseTwo(), phaseThree()));
    }

    /** 第一形態（体力100〜67%）。**実体の大剣のみ**を使う。特殊系統はまだ解禁されない。 */
    public static RaidSpecies.Phase phaseOne() {
        var behavior = new RaidSpecies.Behavior(PHYSICAL_IDLE_TICKS, 20, MOVE_SPEED,
                idle(), walk());
        return new RaidSpecies.Phase("第一形態", 100,
                physicalMotions(),
                "実体の大剣のみ。特殊系統（浮遊する剣）は未解禁",
                null, behavior, rig());
    }

    /**
     * 第二形態（体力66%以下）。実体の技はそのまま、**特殊系統（浮遊する剣）が解禁される**
     * （§2「段階構成」）。特殊系統のモーションそのものは {@code MotionSpec} を使わず、
     * plugin 側の並行した状態機械（{@code tickSpecial()}）が駆動する——ここでの違いは
     * 段階の閾値だけであり、実体の技の内容は第一形態と同じである。
     */
    public static RaidSpecies.Phase phaseTwo() {
        var behavior = new RaidSpecies.Behavior(PHYSICAL_IDLE_TICKS, 20, MOVE_SPEED,
                idle(), walk());
        return new RaidSpecies.Phase("第二形態", 66,
                physicalMotions(),
                "実体の大剣 + 浮遊する剣。特殊系統（弾幕）が解禁",
                null, behavior, rig());
    }

    /**
     * 第三形態（体力33%以下）。実体の技・特殊系統は第二形態のまま、**特殊4種それぞれに
     * 金のオノが加わる**（{@link GoldenAxe}）。降り注ぐ刃・空間斬撃・串刺しはそれぞれの技の
     * 発動ごとに1本、全域大旋回だけは並び（金・銅・鉄・ダイヤモンド・ネザライト）に
     * オノが加わって周期が5→6になるぶん本数も増える（{@link GrandWhirl#totalCount}）。
     * オノは通常のオノと同じく、命中すると相手の盾を一時的に使えなくする。
     */
    public static RaidSpecies.Phase phaseThree() {
        var behavior = new RaidSpecies.Behavior(PHYSICAL_IDLE_TICKS, 20, MOVE_SPEED,
                idle(), walk());
        return new RaidSpecies.Phase("第三形態", 33,
                physicalMotions(),
                "実体の大剣 + 浮遊する剣・斧。特殊4種すべてに金のオノが加わる",
                null, behavior, rig());
    }

    // ------------------------------------------------------------ モーション

    /** 実体の大剣の技。3形態で共通である。 */
    private static List<MotionSpec> physicalMotions() {
        return List.of(throwSweep(), upper(), shieldMash(), greatCleave(), twinMoon(),
                skyWheel(), phantomDash(), tripleSlash());
    }

    /** 幻影剣の騎士（格闘ゲーム版）の動きを骨格へ移す。 */
    private static DuelRig duel() {
        return new DuelRig(rig(), DuelPose.Style.SWORD);
    }

    private static DuelScript script() {
        return new DuelScript(DuelPose.Style.SWORD);
    }

    /** その場で踏ん張って打つ技。 */
    private static Animation planted(String name, DuelScript script) {
        return duel().bake(name, script, tick -> DuelRig.Footing.PLANTED);
    }

    /** 台本の {@code index} 番目の振りに合わせた、剣の判定区間。 */
    private static MotionSpec.DamageWindow swordWindow(DuelScript script, int index,
                                                       MotionSpec.Damage damage) {
        int[] window = script.window(index);
        return new MotionSpec.DamageWindow("剣", window[0], window[1], damage);
    }

    private static MotionSpec strike(Animation animation, List<MotionSpec.DamageWindow> windows,
                                     Optional<MotionSpec.Charge> advance,
                                     Optional<MotionSpec.Knockback> knockback, boolean tracks,
                                     MotionSpec.Usage usage) {
        return new MotionSpec(animation.name(), animation,
                MotionSpec.Idle.of(PHYSICAL_IDLE_TICKS), Optional.empty(), windows,
                Optional.empty(), advance, Optional.empty(), knockback, Optional.empty(),
                tracks, usage);
    }

    /**
     * 投げ払い。大剣を右へ大きく引き、体ごと一回転しながら周囲を一掃する。
     *
     * <p>「横薙ぎ」に一回転を重ねてある。剣は1周半ほど回り、背後にも当たる。
     */
    static MotionSpec throwSweep() {
        DuelScript script = script().spin(10, DuelMove.SWORD_FTILT, 1, 7).recover(3, 12);
        return strike(planted("投げ払い", script),
                List.of(swordWindow(script, 0, new MotionSpec.Damage(24, 30))),
                Optional.empty(), Optional.empty(), false,
                MotionSpec.Usage.crowd(6.0, 1, 25, 60));
    }

    /**
     * アッパー。2ブロック前進しながら大剣を下から上へ振り上げる。強いノックバック。
     *
     * <p>前進は {@link MotionSpec.Charge} を流用する。加速はせず、振り上げの区間で
     * ちょうど2ブロック進む一定速度にしてある。突進のような「止まらない」性質は持たない
     * （このモーションに {@link MotionSpec.Parry} は無い）。
     */
    static MotionSpec upper() {
        DuelScript script = script().strike(10, DuelMove.SWORD_UTILT).recover(3, 8);
        var advance = MotionSpec.Charge.steady(10, 13.4, 2.0);
        return strike(planted("アッパー", script),
                List.of(swordWindow(script, 0, new MotionSpec.Damage(26, 32))),
                Optional.of(advance), Optional.of(new MotionSpec.Knockback(2.5, 4.0)), false,
                MotionSpec.Usage.at(0, 5.0, 30, 50));
    }

    /**
     * シールドマッシュ。剣を縦に構えて5ブロック体当たりする。剣は{@link Rig.Part#immune()}
     * であり、殴っても個体にダメージは通らない（騎士型の槍と同じ扱い）。
     *
     * <p><b>ダメージは軽く、主目的はノックバックによる押しのけである。</b>正面へ構えた剣が
     * 盾のように機能し、それ自体が判定源として当たったプレイヤーを押し出す。
     */
    static MotionSpec shieldMash() {
        var advance = MotionSpec.Charge.steady(10, 7.0, 5.0);
        int end = advance.endTick();
        DuelPose shield = DuelPose.Style.SWORD.base.with("hy 0.86 lean 12 tw 20 gx 0.55 gy 1.25 "
                + "gz 0.3 wa 82 wz 0 lx 0.45 ly 1.35 lz -0.2 rx -0.42 kx 0.36");
        DuelScript script = script().ready(10, shield).hold(end).recover(0, 8);
        Animation animation = duel().bake("シールドマッシュ", script,
                tick -> KnightDefinition.running(tick, 10, end,
                        KnightDefinition.WALK_STRIDE_TICKS));
        return strike(animation, List.of(new MotionSpec.DamageWindow("剣", 10, end,
                        new MotionSpec.Damage(10, 14))),
                Optional.of(advance), Optional.of(new MotionSpec.Knockback(0.5, 6.0)), false,
                MotionSpec.Usage.at(2.0, 8.0, 20, 70));
    }

    /**
     * 巨剣断。大剣を背へ担いで1秒溜め、踏み込みながら叩きつける。
     *
     * <p>実体の技では最も重い。縦の振りなので、<b>左右どちらへ動いても外れる。</b>
     */
    static MotionSpec greatCleave() {
        DuelScript script = script().strike(20, DuelMove.SWORD_FSMASH).recover(6, 14);
        return strike(planted("巨剣断", script),
                List.of(swordWindow(script, 0, new MotionSpec.Damage(30, 36))),
                Optional.empty(), Optional.of(new MotionSpec.Knockback(1.0, 5.0)), false,
                MotionSpec.Usage.at(1.5, 7.0, 15, 120));
    }

    /** 双月。低く構え、大剣を水平に伸ばしたまま体ごと2回転する。背後にも当たる。 */
    static MotionSpec twinMoon() {
        DuelScript script = script()
                .spin(14, DuelMove.SWORD_DSMASH, 2, KnightDefinition.SPIN_TICKS).recover(2, 12);
        return strike(planted("双月", script),
                List.of(swordWindow(script, 0, new MotionSpec.Damage(22, 28))),
                Optional.empty(), Optional.of(new MotionSpec.Knockback(1.0, 4.5)), false,
                MotionSpec.Usage.at(0, 6.0, 15, 120));
    }

    /**
     * 天輪。沈み込んでから、足元から頭上を越えて背後まで大きな円を描いて斬り上げる。
     *
     * <p>当たると高く打ち上げる。前後には広いが<b>横には狭い</b>。
     */
    static MotionSpec skyWheel() {
        DuelScript script = script().strike(14, DuelMove.SWORD_USMASH).recover(4, 10);
        return strike(planted("天輪", script),
                List.of(swordWindow(script, 0, new MotionSpec.Damage(24, 30))),
                Optional.empty(), Optional.of(new MotionSpec.Knockback(4.0, 1.5)), false,
                MotionSpec.Usage.at(0, 4.5, 15, 100));
    }

    /**
     * 幻影斬。剣を後ろへ引いて溜め、6ブロックを一気に詰めて斬り抜ける。
     *
     * <p>原作では姿を消して現れる技だが、表示と当たり判定を消さずに<b>高速の踏み込み</b>で表す。
     * 踏み込む向きは溜めの終わりに決まり、途中では曲がらない。
     */
    static MotionSpec phantomDash() {
        DuelScript script = script().strike(14, DuelMove.SWORD_SSPECIAL).recover(4, 12);
        var advance = MotionSpec.Charge.steady(14, 30.0, 6.0);
        Animation animation = duel().bake("幻影斬", script,
                tick -> KnightDefinition.running(tick, 14, advance.endTick() - 2,
                        KnightDefinition.CHARGE_STRIDE_TICKS));
        return strike(animation,
                List.of(swordWindow(script, 0, new MotionSpec.Damage(22, 28))),
                Optional.of(advance), Optional.of(new MotionSpec.Knockback(0.5, 4.0)), false,
                MotionSpec.Usage.at(4.5, 10.5, 25, 120));
    }

    /** 袈裟三連。袈裟斬り → 逆袈裟 → 大上段の振り下ろし。相手を向き続ける。 */
    static MotionSpec tripleSlash() {
        DuelScript script = script().strike(12, DuelMove.SWORD_JAB).hold(15)
                .strike(26, DuelMove.SWORD_JAB2).hold(29)
                .strike(42, DuelMove.SWORD_JAB3).recover(3, 10);
        return strike(planted("袈裟三連", script),
                List.of(swordWindow(script, 0, MotionSpec.Damage.of(9)),
                        swordWindow(script, 1, MotionSpec.Damage.of(9)),
                        swordWindow(script, 2, MotionSpec.Damage.of(14))),
                Optional.empty(), Optional.empty(), true, MotionSpec.Usage.at(0, 6.0, 25, 90));
    }

    // ------------------------------------------------------------ 待機と歩行

    /** 待機。剣陣だけは体と別に、ゆっくり漂わせる。 */
    static Animation idle() {
        Animation stance = KnightDefinition.stance(duel(), DuelPose.Style.SWORD);
        // 剣陣は描いたモデルのときだけ骨格にある
        return authoredModels
                ? stance.replacing(Map.of("剣陣",
                        List.of(drift(0, 0.10, 0), drift(20, -0.10, 3), drift(40, 0.10, 0))))
                : stance;
    }

    /** 上下に漂うキーフレーム。 */
    private static Animation.Keyframe drift(int tick, double y, double yaw) {
        return new Animation.Keyframe(tick,
                new Transform(new Vec3(0, y, 0), new Vec3(0, yaw, 0), Vec3.ONE));
    }

    static Animation walk() {
        return KnightDefinition.gait(duel(), DuelPose.Style.SWORD);
    }

    // ------------------------------------------------------------ 補助（KnightDefinition と同じ形）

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
