package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.IntToDoubleFunction;

/**
 * 騎士型の定義（§12.7 / raid_species.md）。
 *
 * <p>検証とシミュレーションで共有する。実運用ではデータファイルから読み込む。
 *
 * <p>見た目はリソースパックを配布する前提だが、それが無い状態でも体型が分かるよう
 * バニラの素材で組んである（{@link Appearance}）。白〜アイボリーの装甲に
 * 機械関節が覗く配色を、コンクリート・骨ブロック・磨かれた安山岩で表している。
 */
public final class KnightDefinition {

    private KnightDefinition() {}

    /** 基準体力（参加1名）。 */
    public static final long BASE_HEALTH = 600;

    /** 頭の弱点倍率。パリイ・妨害・空振りの直後だけ開く。 */
    public static final double HEAD_VULNERABILITY = 2.5;

    /** 槍の当たり判定の分割数。細長い部位を軸に沿った直方体の連なりで表す。 */
    public static final int SPEAR_SEGMENTS = 5;

    /** 槍の手元の太さ（ブロック）。16分の1ブロック単位で 12 ピクセル。 */
    public static final double SPEAR_GRIP = 12.0 / 16.0;

    /** 槍の先端の太さ（ブロック）。16分の1ブロック単位で 2 ピクセル。 */
    public static final double SPEAR_TIP = 2.0 / 16.0;

    /** 槍の先端の細さ。手元の断面に対する比率。 */
    public static final double SPEAR_TAPER = SPEAR_TIP / SPEAR_GRIP;

    /**
     * 武器の周りに取る判定の余裕（ブロック）。
     *
     * <p>間合いは<b>足元からではなく武器そのものから</b>測る。プレイヤーは足元から
     * {@link #PLAYER_HEIGHT} までの縦の線分として扱うため、槍が高い位置を薙いでも、
     * 真下に立っていれば当たる。
     */
    public static final double WEAPON_REACH = 2.2;

    /** プレイヤーの背丈（ブロック）。当たり判定を縦の線分として扱うための高さ。 */
    public static final double PLAYER_HEIGHT = 1.8;

    /**
     * 接近を止める距離（ブロック）。
     *
     * <p><b>密着まで踏み込まない。</b>踏み込むと、槍がプレイヤーの頭上を越えて
     * 空を突くうえ、向きの計算が不安定になって個体が震える。
     */
    public static final double STANDOFF_BLOCKS = 3.5;

    /**
     * すべての攻撃に乗せる押し出し（1tickあたりのブロック数）。
     *
     * <p>技ごとの押し出し（{@link MotionSpec.Knockback}）とは別に、<b>当たったこと自体</b>に
     * 付ける最小限の反動である。手応えを出しつつ、間合いを崩しきらない量に留める。
     * 技ごとの押し出しがある場合はその上に足す。
     */
    public static final double BASE_KNOCKBACK = 0.1;

    /** 回旋突進が回る周回数。 */
    public static final double ORBIT_LAPS = 1.5;

    /** 回旋の初速（毎秒のブロック数）。 */
    public static final double ORBIT_START_SPEED = 15.0;

    /** 回旋の最高速（毎秒のブロック数）。突進の初速もここを引き継ぐ。 */
    public static final double ORBIT_TOP_SPEED = 20.0;

    /** 最高速に達するまでの周回数。最初の半周で乗せきる。 */
    public static final double ORBIT_ACCELERATION_LAPS = 0.5;

    /** 回旋突進の突進の最高速（毎秒のブロック数）。 */
    public static final double ORBIT_CHARGE_TOP_SPEED = 24.0;

    /** 回旋突進の走破距離（ブロック）。 */
    public static final double ORBIT_CHARGE_DISTANCE = 41.0;

    /**
     * 突進が追尾する角度（片側の度数）。
     *
     * <p>進行方向から左右この角度以内にいるプレイヤーのうち<b>最も手前</b>を毎tick追う。
     * 外へ出れば追われない。<b>横へ抜けることが回避になる</b>という形にするための幅である。
     */
    public static final double CHARGE_HOMING_DEGREES = 8.0;

    /**
     * 回旋突進が必ず通る、中心からの距離（ブロック）。<b>直径 40 の回廊</b>である。
     *
     * <p>外周から走り出す技であるため、放っておくと戦場の端だけで完結してしまう。
     * <b>必ず中央を通らせる</b>ことで、散った集団を一度は横切る。
     *
     * <p>外周（半径 {@value Stage#DEFAULT_RADIUS}）から回廊を通る経路は、最も浅く
     * かすめても弦の長さが 44.7 ブロックある。走破距離 41 ブロックはそれより短いため、
     * <b>突進は必ず戦場の内側で終わる</b>。
     */
    public static final double CHARGE_CENTER_CORRIDOR = 20.0;

    /**
     * 攻撃を受け付ける距離（ブロック）。
     *
     * <p><b>個体からこの距離より遠くで放たれた攻撃は通らない。</b>矢であれば射手の
     * 現在位置ではなく<b>発射地点</b>で見る。遠くから一方的に削る組み立てを成立させない
     * ためであり、削るには近づく必要がある。近づけば個体の攻撃も届く。
     */
    public static final double ATTACK_RANGE_BLOCKS = 10.0;

    /** 1回の姿勢更新で変えられる向きの上限（度）。密着時の振動を防ぐ。 */
    public static final double MAX_TURN_DEGREES = 15.0;

    /**
     * 待機中に相手を追う向きの遅れ（tick）。
     *
     * <p>待機中の個体は<b>相手のこのtick数ぶん前の位置</b>を向く。張り付くように
     * 向き直られると重さが無く、横へ回り込む動きにも意味が出ない。
     *
     * <p>攻撃中・接近中は遅らせない。技の狙いが鈍ると当たらなくなる。
     */
    public static final int IDLE_TRACKING_DELAY_TICKS = 10;

    /** 1回目のパリイに要する累積ダメージ。 */
    public static final double PARRY_BASE_DAMAGE = 10.0;

    /**
     * パリイ1回ごとに増える必要ダメージ。
     *
     * <p>1回目 10、2回目 20、3回目 30 と重くなる。<b>止め続けることはできない</b>。
     * 個体の体力に比例させないのは、人数が増えるほど成立しにくくなる形を避けるためである。
     */
    public static final double PARRY_DAMAGE_INCREASE = 10.0;

    /** 突進の前の後ずさり（ブロック / tick）。 */
    public static final double BACKSTEP_BLOCKS = 0.5;
    public static final int BACKSTEP_TICKS = 10;

    /** 突進の到達速度（20tickあたりのブロック数）と、そこまでの加速時間。 */
    public static final double CHARGE_TOP_SPEED = 18.0;
    public static final int CHARGE_ACCELERATION_TICKS = 30;

    /** 突進が走り切る距離。パリイされない限りここまで止まらない。 */
    public static final double CHARGE_DISTANCE = 20.0;

    // 大ジャンプ衝撃波
    /** 沈み込みに要する時間（tick）。ここから跳び上がる。 */
    public static final int LEAP_START_TICK = 15;
    /** 滞空時間（tick）。 */
    public static final int LEAP_FLIGHT_TICKS = 60;
    /**
     * 弧の頂点の高さ（ブロック）。
     *
     * <p><b>会場の頭上に収める。</b>レイド専用次元は床 y=1・天井 y=19 で頭上18ブロック
     * しかないため、20 では天井を抜けてしまう。余裕を3ブロック残して 15 とした。
     * バリアは透明で表示エンティティは当たり判定を持たないため動作は破綻しないが、
     * 封鎖された会場という設計から外れる。
     */
    public static final double LEAP_APEX_BLOCKS = 15.0;
    /** 着地の衝撃波の半径（ブロック）。 */
    public static final double LEAP_WAVE_RADIUS = 10.0;
    /** 着地の衝撃波の高さ（ブロック）。 */
    public static final double LEAP_WAVE_HEIGHT = 0.3;
    /** 衝撃波が広がる速さ（毎秒のブロック数）。 */
    public static final double LEAP_WAVE_SPEED = 10.0;
    /** 着地の衝撃波のダメージ。 */
    public static final double LEAP_WAVE_DAMAGE = 35.0;
    /** 着地後の待機モーションの長さ（tick）。 */
    public static final int LEAP_IDLE_MIN = 60;
    public static final int LEAP_IDLE_MAX = 100;

    /** 前足の太さ。 */
    public static final double FORE_LEG = 0.34;

    /** 後足の太さ。前足の 1.2 倍とし、後脚に重心があることを見た目で示す。 */
    public static final double HIND_LEG = FORE_LEG * 1.2;

    /** 人胴の奥行き。正面はこの半分だけ前に出る。 */
    private static final double TORSO_DEPTH = 0.62;

    /** 馬胴の奥行き。 */
    private static final double HORSE_DEPTH = 2.60;

    /**
     * 馬胴の中心の前後位置（人胴から見た相対）。
     *
     * <p><b>人胴の正面と馬胴の正面を揃える。</b>正面の位置は人胴の奥行きの半分であり、
     * 馬胴の中心はそこから馬胴の奥行きの半分だけ後ろへ下がる。
     */
    private static final double HORSE_BODY_Z = TORSO_DEPTH / 2 - HORSE_DEPTH / 2;

    /** 両形態を持つ騎士型。 */
    public static RaidSpecies boss() {
        return new RaidSpecies("knight", "騎士", BASE_HEALTH, knightRig(),
                List.of(knightPhaseOne(), knightPhaseTwo()));
    }

    // ------------------------------------------------------------ 骨格

    /**
     * リソースパックで描いたモデルを使うか（既定）。
     *
     * <p>false のあいだはバニラの素材を寸法どおりに引き伸ばして体型を示す。
     * 描いたモデルを使うと、描画側は拡大率1でモデルをそのまま出すようになり、
     * 寸法の宣言は当たり判定にだけ使われる。
     */
    public static final boolean AUTHORED_MODELS_DEFAULT = false;

    /**
     * いま描いたモデルを使うか。<b>実行中に切り替えられる。</b>
     *
     * <p>テクスチャを塗り直しながら見た目を確かめるのに、ビルドし直すのは重い。
     * 検証用プラグインの {@code /raid model authored|vanilla} から切り替え、
     * 出し直した個体に効かせる。すでに出ている個体は作り直すまで変わらない。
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
     * 槍の見た目（バニラ素材での宣言）。<b>方式の切り替えを通す前の形</b>である。
     *
     * <p>{@link #look} を通すと素材と絞りの情報が落ちるため、絞りの検証はここを見る。
     */
    public static Appearance spearLook(double length) {
        return Appearance.limb(SHAFT, SPEAR_GRIP, length, SPEAR_GRIP).taperedTo(SPEAR_TAPER);
    }

    /** 角の見た目（バニラ素材での宣言）。 */
    public static Appearance hornLook(double thickness, double length) {
        return Appearance.limb(SHAFT, thickness, length, thickness).asDecoration();
    }

    /**
     * 見た目を、その時点の方式（バニラの素材 / 描いたモデル）に合わせる。
     *
     * @param modelScale 描いたモデルを戻す倍率。モデルの座標は −16〜32（3ブロック）しか
     *                   取れないため、角や外套のように原点から遠くまで伸びる部位は縮めて描く
     */
    private static Appearance look(Appearance vanilla, double modelScale) {
        return authoredModels ? vanilla.authoredAs(MODEL_ITEM, modelScale) : vanilla;
    }

    private static Appearance look(Appearance vanilla) {
        return look(vanilla, 2.0);
    }

    /**
     * 描いたモデルの縮小率のうち最大のもの。槍（柄の先から石突まで 4.1 ブロック）に使う。
     */
    public static final double LONG_PART_MODEL_SCALE = 4.0;

    /** 素材。白装甲・骨・機械関節・発光する槍。 */
    private static final String ARMOR = "WHITE_CONCRETE";
    private static final String PLATE = "QUARTZ_BLOCK";
    private static final String BONE = "BONE_BLOCK";
    private static final String JOINT = "POLISHED_ANDESITE";
    /**
     * 柄と角の素材。
     *
     * <p><b>フルキューブでなければならない。</b>エンドロッドのように 1×1×1 を埋めない
     * ブロックを使うと、モデルの隙間がそのまま拡大され、飛び飛びの箱に見える。
     */
    public static final String SHAFT = "SMOOTH_QUARTZ";
    private static final String BLADE = "NETHERITE_SWORD";
    private static final String CREST = "NETHERITE_AXE";

    /** 外套の素材（バニラ素材での宣言）。 */
    private static final String CAPE = "PURPLE_CONCRETE";

    /** 腕の付け根から肘、足の付け根から膝までの割合。残りが前腕・すねになる。 */
    private static final double JOINT_RATIO = 0.5;

    /**
     * 第一形態の骨格。
     *
     * <p>寸法は足元を 0 とした積み上げで決めてある。
     * 足 1.20（0〜1.20）→ 胴 1.20（1.20〜2.40）→ 頭 0.68（2.40〜3.08）→ 角で 3.50。
     * 幅は胴 0.95 に肩を x=±0.52 で置き、外縁が ±0.80 になって 1.60 に収まる。
     *
     * <p><b>肘と膝で曲がる。</b>前腕・すね・外套は見た目だけの部位で、当たり判定は
     * 腕と足が元の長さのまま持つ（{@link Rig.Part#hitShape}）。
     *
     * <p>角・頭飾り・穂先は、描いたモデルでは頭と槍のモデルに含めてある。
     * 動かない部位に表示実体を使わないためであり、バニラの素材で示すときだけ別の部位になる。
     *
     * <p><b>x の符号は Minecraft の座標系に合わせてある。</b>個体の正面は +Z であり、
     * +Z を向いた実体から見て右は −X である。したがって「右」の部位は x が負になる。
     */
    public static Rig knightRig() {
        List<Rig.Part> parts = new ArrayList<>();
        parts.add(part("胴", null, pos(0, 1.80, 0), 2001)
                .looks(look(Appearance.box(ARMOR, 0.95, 1.20, 0.62))));
        parts.add(part("頭", "胴", pos(0, 0.94, 0), 2002)
                .looks(look(Appearance.box(BONE, 0.68, 0.68, 0.68)))
                .weakPoint(HEAD_VULNERABILITY, Rig.Gate.ON_EXPOSURE));
        if (!authoredModels) {
            parts.add(part("右角", "頭", posRot(-0.20, 0.20, 0.20, -130, 0, -14), 2003)
                    .looks(hornLook(0.11, 0.72)));
            parts.add(part("左角", "頭", posRot(0.20, 0.20, 0.20, -130, 0, 14), 2004)
                    .looks(hornLook(0.11, 0.72)));
            parts.add(part("頭飾り", "頭", posRot(0, 0.30, -0.34, 0, 0, 90), 2005)
                    .looks(Appearance.item(CREST, 0.60).asDecoration()));
        }
        parts.add(part("右肩", "胴", pos(-0.52, 0.45, 0), 2006)
                .looks(look(Appearance.box(PLATE, 0.55, 0.42, 0.60))));
        parts.add(part("左肩", "胴", pos(0.52, 0.45, 0), 2007)
                .looks(look(Appearance.box(PLATE, 0.55, 0.42, 0.60))));
        limb(parts, "右腕", "右前腕", "胴", pos(-0.52, 0.45, 0), ARMOR, 0.40, 1.10, 2008, 2014);
        limb(parts, "左腕", "左前腕", "胴", pos(0.52, 0.45, 0), ARMOR, 0.40, 1.10, 2009, 2015);
        limb(parts, "右足", "右すね", "胴", pos(-0.26, -0.60, 0), JOINT, 0.44, 1.20, 2010, 2016);
        limb(parts, "左足", "左すね", "胴", pos(0.26, -0.60, 0), JOINT, 0.44, 1.20, 2011, 2017);
        spear(parts, 3.40, 2012, 2013, 0.35);
        cape(parts, "胴", pos(0, 0.50, -0.26), 2018, 2019);
        return new Rig(parts, 3.5, 1.6);
    }

    /**
     * 第二形態の骨格。
     *
     * <p>足 1.50（0〜1.50）→ 馬胴 0.90（1.50〜2.40）→ 人胴 1.15（2.40〜3.55）
     * → 頭 0.68（3.55〜4.23）→ 角で 4.60。
     * 馬胴は<b>前後に 2.60</b> あり、四足は前後 ±1.00 に置く。
     * 足を人胴より長くとることで、四足獣としての体型になる。
     */
    public static Rig centaurRig() {
        List<Rig.Part> parts = new ArrayList<>();
        parts.add(part("人胴", null, pos(0, 2.975, 0), 2101)
                .looks(look(Appearance.box(ARMOR, 1.00, 1.15, TORSO_DEPTH))));
        parts.add(part("頭", "人胴", pos(0, 0.915, 0), 2102)
                .looks(look(Appearance.box(BONE, 0.68, 0.68, 0.68)))
                .weakPoint(HEAD_VULNERABILITY, Rig.Gate.ON_EXPOSURE));
        if (!authoredModels) {
            parts.add(part("右角", "頭", posRot(-0.20, 0.20, 0.20, -130, 0, -14), 2103)
                    .looks(hornLook(0.12, 0.78)));
            parts.add(part("左角", "頭", posRot(0.20, 0.20, 0.20, -130, 0, 14), 2104)
                    .looks(hornLook(0.12, 0.78)));
            parts.add(part("頭飾り", "頭", posRot(0, 0.32, -0.36, 0, 0, 90), 2105)
                    .looks(Appearance.item(CREST, 0.68).asDecoration()));
        }
        parts.add(part("右肩", "人胴", pos(-0.66, 0.425, 0), 2106)
                .looks(look(Appearance.box(PLATE, 0.65, 0.48, 0.62))));
        parts.add(part("左肩", "人胴", pos(0.66, 0.425, 0), 2107)
                .looks(look(Appearance.box(PLATE, 0.65, 0.48, 0.62))));
        limb(parts, "右腕", "右前腕", "人胴", pos(-0.66, 0.425, 0), ARMOR, 0.42, 1.10, 2108, 2117);
        limb(parts, "左腕", "左前腕", "人胴", pos(0.66, 0.425, 0), ARMOR, 0.42, 1.10, 2109, 2118);
        spear(parts, 3.80, 2110, 2111, 0.38);
        parts.add(part("馬胴", "人胴", pos(0, -1.025, HORSE_BODY_Z), 2112)
                .looks(look(Appearance.box(ARMOR, 1.15, 0.90, HORSE_DEPTH)))
                .segments(2));
        limb(parts, "右前足", "右前脛", "馬胴", pos(-0.38, -0.45, 1.00), JOINT,
                FORE_LEG, 1.50, 2113, 2119);
        limb(parts, "左前足", "左前脛", "馬胴", pos(0.38, -0.45, 1.00), JOINT,
                FORE_LEG, 1.50, 2114, 2120);
        limb(parts, "右後足", "右後脛", "馬胴", pos(-0.38, -0.45, -1.00), JOINT,
                HIND_LEG, 1.50, 2115, 2121);
        limb(parts, "左後足", "左後脛", "馬胴", pos(0.38, -0.45, -1.00), JOINT,
                HIND_LEG, 1.50, 2116, 2122);
        cape(parts, "人胴", pos(0, 0.475, -0.26), 2123, 2124);
        parts.add(part("尾", "馬胴", posRot(0, 0.30, -1.28, 38, 0, 0), 2125)
                .looks(look(Appearance.limb(BONE, 0.24, 1.20, 0.18).asDecoration())));
        return new Rig(parts, 4.6, 2.0);
    }

    /**
     * 関節で2つに分かれる手足。
     *
     * <p>付け根側が元の長さの当たり判定を持ち、先の側は見た目だけになる。
     */
    private static void limb(List<Rig.Part> parts, String upper, String lower, String parent,
                             Transform base, String material, double thickness, double length,
                             int upperId, int lowerId) {
        double joint = length * JOINT_RATIO;
        parts.add(part(upper, parent, base, upperId)
                .looks(look(Appearance.limb(material, thickness, joint, thickness)))
                .hitShape(Appearance.limb(material, thickness, length, thickness)));
        parts.add(part(lower, upper, pos(0, -joint, 0), lowerId)
                .looks(look(Appearance.limb(material, thickness, length - joint, thickness)
                        .asDecoration())));
    }

    /** 槍。右手（腕の付け根から 1.00 下）に握り、普段は正面へ向く。 */
    private static void spear(List<Rig.Part> parts, double length, int spearId, int tipId,
                              double tipSize) {
        parts.add(part("槍", "右前腕", posRot(0, -1.00 + 1.10 * JOINT_RATIO, 0, -90, 0, 0), spearId)
                .looks(look(spearLook(length), LONG_PART_MODEL_SCALE))
                .segments(SPEAR_SEGMENTS)
                .immune());
        if (!authoredModels) {
            parts.add(part("穂先", "槍", posRot(0, 0.05 - length, 0, 0, 0, 45), tipId)
                    .looks(Appearance.item(BLADE, tipSize).asDecoration()));
        }
    }

    /** 外套。背から下がる上半分と、遅れて揺れる裾の2つに分ける。 */
    private static void cape(List<Rig.Part> parts, String torso, Transform base,
                             int capeId, int hemId) {
        Vec3 at = base.translation();
        parts.add(part("外套", torso, posRot(at.x(), at.y(), at.z(), 20, 0, -14), capeId)
                .looks(look(Appearance.limb(CAPE, 0.90, CAPE_LENGTH, 0.06).asDecoration(), 4)));
        parts.add(part("外套裾", "外套", posRot(0, -CAPE_LENGTH, 0, 12, 0, 0), hemId)
                .looks(look(Appearance.limb(CAPE, 1.20, CAPE_LENGTH, 0.06).asDecoration(), 4)));
    }

    /** 外套の上半分の長さ。裾もおおむね同じ長さになる。 */
    private static final double CAPE_LENGTH = 0.80;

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

    // ------------------------------------------------------------ モーション

    /** 四足形態（人胴を根とする骨格）のモーションか。 */
    private static boolean quadruped(String body) {
        return body.equals("人胴");
    }

    /** 白槍の騎士（格闘ゲーム版）の動きを、その形態の骨格へ移す。 */
    private static DuelRig duel(String body) {
        return new DuelRig(quadruped(body) ? centaurRig() : knightRig(), DuelPose.Style.LANCE);
    }

    private static DuelScript script() {
        return new DuelScript(DuelPose.Style.LANCE);
    }

    /** その場で踏ん張って打つ技。 */
    private static Animation planted(String name, DuelScript script, String body) {
        return duel(body).bake(name, script, tick -> DuelRig.Footing.PLANTED);
    }

    /** 台本の {@code index} 番目の振りに合わせた、槍の判定区間。 */
    private static MotionSpec.DamageWindow spearWindow(DuelScript script, int index,
                                                       MotionSpec.Damage damage) {
        int[] window = script.window(index);
        return new MotionSpec.DamageWindow("槍", window[0], window[1], damage);
    }

    /** 押し出しのほかに特別な性質を持たない槍の技。 */
    private static MotionSpec strike(Animation animation, List<MotionSpec.DamageWindow> windows,
                                     Optional<MotionSpec.Interrupt> interrupt,
                                     Optional<MotionSpec.Knockback> knockback, boolean tracks,
                                     MotionSpec.Usage usage) {
        return new MotionSpec(animation.name(), animation,
                MotionSpec.Idle.of(MotionSpec.DEFAULT_IDLE_TICKS), Optional.empty(), windows,
                interrupt, Optional.empty(), Optional.empty(), knockback, Optional.empty(),
                tracks, usage);
    }

    /** 0〜1 へ収める。 */
    static double ramp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    /**
     * 区間のあいだ駆ける脚。両端で踏ん張った構えとなめらかに入れ替わる。
     *
     * @param period 脚が1往復する時間（tick）
     */
    static DuelRig.Footing running(int tick, int from, int to, double period) {
        double stride = Math.min(ramp((tick - from) / 4.0), ramp((to + 3 - tick) / 4.0));
        return DuelRig.Footing.run(stride, 2 * Math.PI * (tick - from) / period);
    }

    /**
     * 突進切り上げ。後ずさってから加速し、20ブロックを走り切る。
     *
     * <p>走り出したら<b>パリイされない限り止まらない</b>。槍を叩いても中断しないため、
     * 避けるか、踏み込んで打ち返すかの二択になる。避け切られた場合は空振りとして
     * 弱点が露出する（§12.6）。
     */
    static MotionSpec charge(MotionSpec.Damage damage, double back, String body) {
        var run = new MotionSpec.Charge(0, BACKSTEP_BLOCKS, BACKSTEP_TICKS, 0,
                CHARGE_TOP_SPEED, CHARGE_ACCELERATION_TICKS, CHARGE_DISTANCE);
        int end = run.endTick();
        DuelMove lance = DuelMove.LANCE_SSPECIAL;
        DuelScript script = script().ready(BACKSTEP_TICKS, lance.at(lance.windupFrame()))
                .to(BACKSTEP_TICKS + 4, lance.at(lance.followFrame()), DuelMove.Ease.SMOOTH)
                .hold(end - 10)
                .strike(end - 2, DuelMove.LANCE_UTILT)
                .recover(1, 3);
        Animation animation = duel(body).bake("突進切り上げ", script,
                tick -> running(tick, BACKSTEP_TICKS, end, CHARGE_STRIDE_TICKS));
        return new MotionSpec("突進切り上げ", animation,
                MotionSpec.Idle.of(MotionSpec.DEFAULT_IDLE_TICKS),
                Optional.of(new MotionSpec.Parry(run.runFromTick(), end,
                        PARRY_BASE_DAMAGE, PARRY_DAMAGE_INCREASE)),
                List.of(new MotionSpec.DamageWindow("槍", run.runFromTick() + 2, end, damage)),
                Optional.empty(),
                Optional.of(run), Optional.empty(),
                Optional.of(new MotionSpec.Knockback(3, back)), Optional.empty(), false,
                new MotionSpec.Usage(0, 30.0, 0, 25, 120, 2, false));
    }

    /**
     * なぎ払い。腰を落として槍を右へ引き、足元を右から左へ約160度薙ぐ。
     *
     * <p>溜めて止まってから一気に振る。<b>後ろへ下がるか、振りの出どころ（個体の右）と
     * 反対へ回り込めば外れる。</b>
     */
    static MotionSpec sweep(MotionSpec.Damage damage, String body) {
        DuelScript script = script().strike(10, DuelMove.LANCE_DTILT).recover(2, 5);
        return strike(planted("なぎ払い", script, body), List.of(spearWindow(script, 0, damage)),
                Optional.empty(), Optional.empty(), false, MotionSpec.Usage.at(0, 6.5, 30, 60));
    }

    /**
     * 3段突き。突き → 二段突き → 踏み込む払い突き。3回目だけ 10 tick のディレイが入る。
     *
     * <p>そのディレイは予備動作を見せる時間であり、同時に<b>咎める時間</b>でもある。
     * 3段目が出る前（65 tick まで）に槍を叩けば止められ、弱点が露出する。
     */
    static MotionSpec tripleThrust(double perHit, String body) {
        var damage = MotionSpec.Damage.of(perHit);
        DuelScript script = script().strike(14, DuelMove.LANCE_JAB).hold(20)
                .strike(34, DuelMove.LANCE_JAB2).hold(40)
                .strike(64, DuelMove.LANCE_JAB3).recover(1, 3);
        return strike(planted("3段突き", script, body),
                List.of(spearWindow(script, 0, damage), spearWindow(script, 1, damage),
                        spearWindow(script, 2, damage)),
                Optional.of(new MotionSpec.Interrupt("槍", 65, 100)), Optional.empty(), true,
                MotionSpec.Usage.at(0, 5.5, 20, 90));
    }

    /**
     * 追従4連切り。突き → 足元の薙ぎ → 踏み込み突き → 下から背後への切り上げ。
     */
    static MotionSpec fourHit(double a, double b, double c, double d, String body) {
        DuelScript script = script().strike(14, DuelMove.LANCE_COUNTER).hold(18)
                .strike(29, DuelMove.LANCE_DTILT).hold(33)
                .strike(44, DuelMove.LANCE_FTILT).hold(48)
                .strike(59, DuelMove.LANCE_UTILT).recover(0, 3);
        return strike(planted("追従4連切り", script, body),
                List.of(spearWindow(script, 0, MotionSpec.Damage.of(a)),
                        spearWindow(script, 1, MotionSpec.Damage.of(b)),
                        spearWindow(script, 2, MotionSpec.Damage.of(c)),
                        spearWindow(script, 3, MotionSpec.Damage.of(d))),
                Optional.empty(), Optional.empty(), true, MotionSpec.Usage.at(0, 7.5, 20, 110));
    }

    /**
     * 一閃突き。腰を落として1秒溜め、大きく踏み込んで突き切る。
     *
     * <p>単発では最も重い槍の技である。<b>溜めが長いぶん、横へ外れる時間がある。</b>
     */
    static MotionSpec heavyThrust(MotionSpec.Damage damage, String body) {
        DuelScript script = script().strike(20, DuelMove.LANCE_FSMASH).recover(5, 12);
        return strike(planted("一閃突き", script, body), List.of(spearWindow(script, 0, damage)),
                Optional.empty(), Optional.of(new MotionSpec.Knockback(0.5, 5)), false,
                MotionSpec.Usage.at(2.5, 7.5, 15, 160));
    }

    /**
     * 旋風槍。槍を伸ばしたまま体ごと2回転し、周囲をすべて薙ぐ。
     *
     * <p>背後に回っても当たる。<b>構えを見て離れるか、盾で受けるかの二択になる。</b>
     */
    static MotionSpec whirl(MotionSpec.Damage damage, String body) {
        DuelScript script = script().spin(14, DuelMove.LANCE_DSMASH, 2, SPIN_TICKS)
                .recover(2, 10);
        return strike(planted("旋風槍", script, body), List.of(spearWindow(script, 0, damage)),
                Optional.empty(), Optional.of(new MotionSpec.Knockback(1, 4)), false,
                MotionSpec.Usage.at(0, 6.0, 15, 180));
    }

    /**
     * 天貫。沈み込んでから真上へ突き上げる。
     *
     * <p>槍が体の前に立つため届くのは懐だけである。<b>密着し続ける相手への答え</b>であり、
     * 当たると高く打ち上げる。
     */
    static MotionSpec skyPierce(MotionSpec.Damage damage, String body) {
        DuelScript script = script().strike(14, DuelMove.LANCE_USMASH.adjusted(SKY_PIERCE_STEP))
                .recover(4, 10);
        return strike(planted("天貫", script, body), List.of(spearWindow(script, 0, damage)),
                Optional.empty(), Optional.of(new MotionSpec.Knockback(4, 1)), false,
                MotionSpec.Usage.at(0,
                        quadruped(body) ? SKY_PIERCE_RANGE_CENTAUR : SKY_PIERCE_RANGE, 25, 140));
    }

    /**
     * 回旋突進。<b>戦場の外周</b>を 1.5 周してから最短距離のプレイヤーへ突進する。
     *
     * <p>回る円は戦場そのもの（中心から半径 {@value Stage#DEFAULT_RADIUS} ブロック）である。
     * 毎秒 15 ブロックで走り出し、<b>最初の半周で</b>毎秒 20 ブロックに達する。
     * 1.5 周は約 283 ブロックあり、15 秒近くかかる。
     * <b>長い予告そのものが技である。</b>そのあいだ個体は遠く、戦場の中央は空く。
     *
     * <p>突進は<b>回旋の速さをそのまま引き継いで</b>毎秒 20 ブロックから始まり、
     * 20 tick で毎秒 24 ブロックに達し、41 ブロック走る。
     * 走っているあいだは進行方向の左右 {@value #CHARGE_HOMING_DEGREES} 度以内にいる
     * 最も手前のプレイヤーを毎tick追う。<b>横へ抜けることが回避になる。</b>
     *
     * <p>ただし<b>中心から {@value #CHARGE_CENTER_CORRIDOR} ブロック以内を必ず通る</b>。
     * 追尾は回廊を外れない範囲でしか効かず、回廊に入ったあとは自由に追う。
     * 外周だけで戦いが完結しないようにするための拘束である。
     */
    static MotionSpec orbitCharge() {
        MotionSpec.Orbit orbit = new MotionSpec.Orbit(Stage.DEFAULT_RADIUS * 2, ORBIT_LAPS,
                ORBIT_START_SPEED, ORBIT_TOP_SPEED, ORBIT_ACCELERATION_LAPS);
        MotionSpec.Charge charge = new MotionSpec.Charge(orbit.ticks(), 0, 0,
                ORBIT_TOP_SPEED, ORBIT_CHARGE_TOP_SPEED, 20, ORBIT_CHARGE_DISTANCE,
                CHARGE_HOMING_DEGREES, CHARGE_CENTER_CORRIDOR);
        int duration = charge.endTick();
        DuelMove lance = DuelMove.LANCE_SSPECIAL;
        DuelScript script = script()
                .to(12, DuelPose.gait(DuelPose.Style.LANCE, 0).with(ORBIT_CARRY),
                        DuelMove.Ease.SMOOTH)
                .hold(orbit.ticks() - 12)
                .ready(orbit.ticks(), lance.at(lance.windupFrame()))
                .to(orbit.ticks() + 4, lance.at(lance.followFrame()), DuelMove.Ease.SMOOTH)
                .hold(duration);
        Animation animation = duel("人胴").bake("回旋突進", script,
                tick -> running(tick, 2, duration, CHARGE_STRIDE_TICKS).banked(18
                        * Math.min(ramp(tick / 20.0), ramp((orbit.ticks() - tick) / 12.0))));
        return new MotionSpec("回旋突進", animation,
                MotionSpec.Idle.of(MotionSpec.DEFAULT_IDLE_TICKS), Optional.empty(),
                List.of(new MotionSpec.DamageWindow("槍", charge.runFromTick(), duration,
                        MotionSpec.Damage.of(40))),
                Optional.empty(), Optional.of(charge), Optional.of(orbit),
                Optional.of(new MotionSpec.Knockback(3, 7)), Optional.empty(), false,
                MotionSpec.Usage.at(6.0, 40.0, 25, duration + 200));
    }

    /**
     * 大ジャンプ衝撃波。槍を真下へ構えて跳び上がり、弧を描いて<b>戦場の中心へ着地</b>する。
     *
     * <p>着地の衝撃波は即時ではなく<b>毎秒10ブロックで外へ広がる</b>。
     * 距離があれば見てから逃げられるが、近ければ間に合わない。
     *
     * <p>着地点が戦場の中心であるため、この技は<b>位置を戻す手段そのものである</b>。
     * したがって<b>戦場の外にいるときにしか選ばれない</b>。戻る必要がないときに
     * 中心へ跳んでも、間合いが崩れるだけで意味がない。
     */
    static MotionSpec leapSlam(String body) {
        var leap = new MotionSpec.Leap(LEAP_START_TICK, LEAP_FLIGHT_TICKS, LEAP_APEX_BLOCKS);
        var wave = new MotionSpec.AreaEffect(LEAP_WAVE_RADIUS, LEAP_WAVE_HEIGHT,
                MotionSpec.Damage.of(LEAP_WAVE_DAMAGE), LEAP_WAVE_SPEED);
        int landing = leap.landingTick();
        int duration = landing + wave.ticksToFullRadius();
        DuelPose base = DuelPose.Style.LANCE.base;
        // 跳んでいるあいだは流星槍の構え。両手で掲げた槍を真下へ向け、着地で突き立てる
        DuelScript script = script()
                .ready(LEAP_START_TICK, base.with("hy 0.62 lean 26 gy 0.8 gx 0.3 wa 30 tw 30 "
                        + "rx -0.4 kx 0.4"))
                .to(LEAP_START_TICK + 8,
                        DuelMove.LANCE_DAIR.at(DuelMove.LANCE_DAIR.windupFrame())
                                .with("ry 0 ky 0 hy 1.05"), DuelMove.Ease.OUT)
                .hold(landing - 3)
                .to(landing, base.with("hy 0.68 lean 34 gx 0.62 gy 0.95 gz 0.2 wa -58 wz 0 tw 0 "
                        + "two 1 rx -0.5 kx 0.5"), DuelMove.Ease.IN)
                .hold(landing + 8)
                .to(duration, base, DuelMove.Ease.SMOOTH);
        Animation animation = duel(body).bake("大ジャンプ衝撃波", script,
                tick -> DuelRig.Footing.airborne(Math.min(ramp((tick - LEAP_START_TICK) / 5.0),
                        ramp((landing - tick) / 4.0))));
        return new MotionSpec("大ジャンプ衝撃波", animation,
                MotionSpec.Idle.between(LEAP_IDLE_MIN, LEAP_IDLE_MAX), Optional.empty(),
                List.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.of(wave), false,
                MotionSpec.Usage.at(0, 120.0, 40, 200).outsideStage(), Optional.of(leap));
    }

    /** 踏みつけ。両前足を持ち上げて叩きつけ、半径10ブロックに衝撃波を出す。 */
    static MotionSpec stomp() {
        DuelPose base = DuelPose.Style.LANCE.base;
        DuelScript script = script()
                .ready(15, base.with("lean -14 gx 0.2 gy 1.6 wa 38 tw 40 lx 0.4 ly 1.4"))
                .to(20, base.with("lean 24 hy 0.88 gx 0.45 gy 1.05 wa 4 tw 10"),
                        DuelMove.Ease.IN);
        Animation animation = duel("人胴").bake("踏みつけ", script,
                tick -> DuelRig.Footing.rearing(tick <= 15
                        ? DuelMove.Ease.SMOOTH.apply(ramp(tick / 11.0))
                        : 1 - DuelMove.Ease.IN.apply((tick - 15) / 5.0)));
        return new MotionSpec("踏みつけ", animation,
                MotionSpec.Idle.of(MotionSpec.DEFAULT_IDLE_TICKS),
                Optional.of(new MotionSpec.Parry(0, 20, PARRY_BASE_DAMAGE,
                        PARRY_DAMAGE_INCREASE)),
                List.of(new MotionSpec.DamageWindow("右前足", 20, 20, MotionSpec.Damage.of(5)),
                        new MotionSpec.DamageWindow("左前足", 20, 20, MotionSpec.Damage.of(5))),
                Optional.of(new MotionSpec.Interrupt("頭", 20, 80)),
                Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.of(new MotionSpec.AreaEffect(10, 0.3, MotionSpec.Damage.of(28))), false,
                MotionSpec.Usage.crowd(9.0, 2, 30, 220));
    }

    // ------------------------------------------------------------ 待機と歩行

    /** 待機のループの長さ（tick）。 */
    static final int IDLE_LOOP_TICKS = 40;

    /** 歩行のループの長さ（tick）。 */
    static final int WALK_LOOP_TICKS = 20;

    /**
     * 歩行で脚が1往復する時間（tick）。
     *
     * <p>歩幅と移動速度（毎秒6〜7ブロック）から決めてある。<b>足が地面を滑って見えない</b>
     * 値であり、速さを変えるときはここも合わせる。
     */
    static final int WALK_STRIDE_TICKS = 10;

    /** 突進で脚が1往復する時間（tick）。更新間隔（2tick）で動きがつぶれない下限に近い。 */
    static final int CHARGE_STRIDE_TICKS = 8;

    /** 2回転に使う時間（tick）。1tickで120度を超えない長さである。 */
    static final int SPIN_TICKS = 9;

    /**
     * 回旋で走るときの上半身。原作の走りは胸を右へひねるが、右は旋回の中心（相手のいる側）であり、
     * 相手を見ながら横走りしているように見えるため、まっすぐ前へ向ける。
     */
    private static final String ORBIT_CARRY = "tw 0";

    /** 天貫を使う距離（ブロック）。プレイヤーの剣が届く間合いである。 */
    static final double SKY_PIERCE_RANGE = 3.0;

    /** 第二形態で天貫を使う距離。槍を握る手が高いぶん、足元の相手には近くでしか届かない。 */
    static final double SKY_PIERCE_RANGE_CENTAUR = 2.5;

    /**
     * 天貫で槍を立てる位置。原作は空中の相手を狙うため体の真上へ突くが、
     * ここでは<b>目の前に立つ相手</b>へ当たるよう、1歩ぶん前で立てる。
     */
    private static final String SKY_PIERCE_STEP = "hx 0.32 gx 0.95 kx 0.55";

    /** 待機。格闘ゲーム版の構えで呼吸する。 */
    static Animation stance(DuelRig rig, DuelPose.Style style) {
        return rig.bake("待機", IDLE_LOOP_TICKS, true,
                tick -> DuelPose.breathing(style, 2 * Math.PI * tick / IDLE_LOOP_TICKS),
                tick -> DuelRig.Footing.PLANTED);
    }

    /** 歩行。格闘ゲーム版の走りである。 */
    static Animation gait(DuelRig rig, DuelPose.Style style) {
        IntToDoubleFunction phase = tick -> 2 * Math.PI * tick / WALK_STRIDE_TICKS;
        return rig.bake("歩行", WALK_LOOP_TICKS, true,
                tick -> DuelPose.gait(style, phase.applyAsDouble(tick)),
                tick -> DuelRig.Footing.run(1, phase.applyAsDouble(tick)));
    }

    // ------------------------------------------------------------ 段階

    public static RaidSpecies.Phase knightPhaseOne() {
        var behavior = new RaidSpecies.Behavior(MotionSpec.DEFAULT_IDLE_TICKS, 20, 6.0,
                stance(duel("胴"), DuelPose.Style.LANCE),
                gait(duel("胴"), DuelPose.Style.LANCE));
        return new RaidSpecies.Phase("第一形態", 100,
                List.of(charge(new MotionSpec.Damage(25, 30), 5, "胴"),
                        sweep(new MotionSpec.Damage(22, 28), "胴"),
                        tripleThrust(20, "胴"),
                        fourHit(10.0, 14.0, 11.0, 16.0, "胴"),
                        leapSlam("胴"),
                        heavyThrust(new MotionSpec.Damage(26, 32), "胴"),
                        whirl(new MotionSpec.Damage(20, 26), "胴"),
                        skyPierce(new MotionSpec.Damage(22, 28), "胴")),
                "槍を叩いて突進を止め、パリイで頭を露出させる。露出中の頭だけが倍率の乗る的である",
                null, behavior, knightRig());
    }

    public static RaidSpecies.Phase knightPhaseTwo() {
        var behavior = new RaidSpecies.Behavior(MotionSpec.DEFAULT_IDLE_TICKS, 20, 7.0,
                stance(duel("人胴"), DuelPose.Style.LANCE),
                gait(duel("人胴"), DuelPose.Style.LANCE));
        return new RaidSpecies.Phase("第二形態", 50,
                List.of(charge(new MotionSpec.Damage(28, 32), 5, "人胴"),
                        sweep(new MotionSpec.Damage(27, 32), "人胴"),
                        tripleThrust(24, "人胴"),
                        fourHit(12.0, 16.0, 13.0, 18.0, "人胴"),
                        leapSlam("人胴"),
                        orbitCharge(),
                        stomp(),
                        heavyThrust(new MotionSpec.Damage(32, 38), "人胴"),
                        whirl(new MotionSpec.Damage(26, 32), "人胴"),
                        skyPierce(new MotionSpec.Damage(28, 34), "人胴")),
                "半身半獣に変身し全モーションが加速。回旋突進と踏みつけが加わる",
                null, behavior, centaurRig());
    }
}
