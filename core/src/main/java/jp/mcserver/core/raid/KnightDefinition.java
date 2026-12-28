package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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

    /** 打撃へ加速する区間。振りかぶりから当たるまでに使う。 */
    private static final Animation.Easing STRIKE = Animation.Easing.EASE_IN;

    /** 素早く構えて止まる区間。予備動作に使う。 */
    private static final Animation.Easing SET = Animation.Easing.EASE_OUT;

    /** 姿勢を保つ区間。静止やディレイに使う。 */
    private static final Animation.Easing HOLD = Animation.Easing.LINEAR;

    /** 回転だけのキーフレーム。緩急は既定（両端が緩やか）。 */
    private static Animation.Keyframe rot(int tick, double x, double y, double z) {
        return new Animation.Keyframe(tick, new Transform(Vec3.ZERO, new Vec3(x, y, z), Vec3.ONE));
    }

    /** 緩急を指定する回転のキーフレーム。 */
    private static Animation.Keyframe rot(int tick, double x, double y, double z,
                                          Animation.Easing easing) {
        return rot(tick, x, y, z).with(easing);
    }

    /** 平行移動だけのキーフレーム。 */
    private static Animation.Keyframe move(int tick, double x, double y, double z) {
        return new Animation.Keyframe(tick, new Transform(new Vec3(x, y, z), Vec3.ZERO, Vec3.ONE));
    }

    /** 平行移動と回転を持つキーフレーム。 */
    private static Animation.Keyframe at(int tick, double x, double y, double z,
                                         double rx, double ry, double rz) {
        return new Animation.Keyframe(tick,
                new Transform(new Vec3(x, y, z), new Vec3(rx, ry, rz), Vec3.ONE));
    }

    /**
     * 構えを保ちながら前後にわずかに揺れる待機のループ（40tick）。
     *
     * @param swing 揺れの最大（X軸、度）
     * @param peak  揺れが最大になる tick。部位ごとにずらすと全身が同期しない
     */
    static List<Animation.Keyframe> sway(double x, double y, double z, double swing, int peak) {
        return List.of(rot(0, x, y, z), rot(peak, x + swing, y, z), rot(40, x, y, z));
    }

    /** 歩行のループ（20tick）。{@link #sway} と同じ形である。 */
    static List<Animation.Keyframe> stride(double x, double y, double z, double swing,
                                           int peak) {
        return List.of(rot(0, x, y, z), rot(peak, x + swing, y, z), rot(20, x, y, z));
    }

    /** 奥行きの移動と X 軸の回転を持つキーフレーム。 */
    private static Animation.Keyframe pose(int tick, double tz, double rx) {
        return new Animation.Keyframe(tick,
                new Transform(new Vec3(0, 0, tz), new Vec3(rx, 0, 0), Vec3.ONE));
    }

    /** 緩急を指定する腕のキーフレーム。 */
    private static Animation.Keyframe pose(int tick, double tz, double rx,
                                           Animation.Easing easing) {
        return pose(tick, tz, rx).with(easing);
    }

    private static Animation animation(String name, int duration, boolean loop,
                                       Object... trackPairs) {
        Map<String, List<Animation.Keyframe>> tracks = new LinkedHashMap<>();
        for (int i = 0; i < trackPairs.length; i += 2) {
            @SuppressWarnings("unchecked")
            List<Animation.Keyframe> keys = (List<Animation.Keyframe>) trackPairs[i + 1];
            tracks.put((String) trackPairs[i], keys);
        }
        return new Animation(name, duration, loop, tracks);
    }

    /** 四足形態（人胴を根とする骨格）のモーションか。 */
    private static boolean quadruped(String body) {
        return body.equals("人胴");
    }

    /** 武器を持たない側の動きを足す。武器の軌道は変わらない。 */
    private static Animation brace(Animation animation, String body) {
        Animation held = grip(animation, body);
        return quadruped(body) ? Bracing.quadruped(held) : Bracing.biped(held);
    }

    /** 槍を握る腕を、槍の軌道に合わせて肩から繋ぎ直す。 */
    private static Animation grip(Animation animation, String body) {
        return ArmSolver.attach(quadruped(body) ? centaurRig() : knightRig(), animation, body,
                "右腕", "右前腕", "槍");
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
        int duration = end + 5;
        Animation animation = animation("突進切り上げ", duration, false,
                body, List.of(rot(0, 0, 0, 0), rot(BACKSTEP_TICKS, -12, 0, 0, SET),
                        rot(BACKSTEP_TICKS + 10, 10, 0, 0, STRIKE), rot(end - 2, 16, 0, 0, HOLD),
                        rot(duration, -8, 0, 0)),
                "頭", List.of(rot(0, 0, 0, 0), rot(BACKSTEP_TICKS, 6, 0, 0, SET),
                        rot(end, -14, 0, 0)),
                "右腕", List.of(pose(0, 0, 0), pose(BACKSTEP_TICKS, -0.45, 70, SET),
                        pose(BACKSTEP_TICKS + 10, 0.30, 65, STRIKE),
                        pose(end - 2, 0.40, 68, HOLD),
                        pose(end, 0.20, 30, STRIKE), pose(duration, 0.10, -15, STRIKE)));
        return new MotionSpec("突進切り上げ", Bracing.running(grip(animation, body), quadruped(body),
                BACKSTEP_TICKS, end), MotionSpec.Idle.of(MotionSpec.DEFAULT_IDLE_TICKS),
                Optional.of(new MotionSpec.Parry(run.runFromTick(), end,
                        PARRY_BASE_DAMAGE, PARRY_DAMAGE_INCREASE)),
                List.of(new MotionSpec.DamageWindow("槍", run.runFromTick() + 2, end, damage)),
                Optional.empty(),
                Optional.of(run), Optional.empty(),
                Optional.of(new MotionSpec.Knockback(3, back)), Optional.empty(), false,
                new MotionSpec.Usage(0, 30.0, 0, 25, 120, 2, false));
    }

    /**
     * なぎ払い。槍を左 210 度へ構え、5 tick 静止してから −30 度まで 240 度振る。
     */
    static MotionSpec sweep(MotionSpec.Damage damage, String body) {
        Animation animation = animation("なぎ払い", 18, false,
                body, List.of(rot(0, 0, 0, 0), rot(5, 0, 28, 0, SET), rot(10, 0, 28, 0, HOLD),
                        rot(18, 0, -38, 0, STRIKE)),
                "右腕", List.of(rot(0, 0, 0, 0), rot(5, -18, 120, 0, SET),
                        rot(10, -18, 120, 0, HOLD),
                        rot(18, -12, -120, 0, STRIKE)));
        return new MotionSpec("なぎ払い", brace(animation, body), MotionSpec.Idle.of(MotionSpec.DEFAULT_IDLE_TICKS), Optional.empty(),
                List.of(new MotionSpec.DamageWindow("槍", 10, 18, damage)),
                Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), false,
                MotionSpec.Usage.at(0, 6.5, 30, 60));
    }

    /**
     * 3段突き。3回目だけ 10 tick のディレイが入る。
     *
     * <p>そのディレイは予備動作を見せる時間であり、同時に<b>咎める時間</b>でもある。
     * 3段目が出る前（65 tick まで）に槍を叩けば止められ、弱点が露出する。
     */
    static MotionSpec tripleThrust(double perHit, String body) {
        var damage = MotionSpec.Damage.of(perHit);
        Animation animation = animation("3段突き", 70, false,
                body, List.of(rot(0, 0, 0, 0), rot(20, 6, 0, 0, STRIKE), rot(40, 6, 0, 0, HOLD),
                        rot(55, 2, 0, 0, SET), rot(70, 12, 0, 0, STRIKE)),
                "右腕", List.of(pose(0, 0, 0), pose(15, -0.35, 2, SET),
                        pose(20, 1.15, -2, STRIKE), pose(25, -0.35, 2),
                        pose(35, -0.35, 2, HOLD), pose(40, 1.15, -2, STRIKE),
                        pose(45, -0.35, 2), pose(55, -0.55, 6, SET),
                        pose(65, -0.55, 6, HOLD), pose(70, 1.35, -4, STRIKE)));
        return new MotionSpec("3段突き", brace(animation, body), MotionSpec.Idle.of(MotionSpec.DEFAULT_IDLE_TICKS), Optional.empty(),
                List.of(new MotionSpec.DamageWindow("槍", 15, 20, damage),
                        new MotionSpec.DamageWindow("槍", 35, 40, damage),
                        new MotionSpec.DamageWindow("槍", 65, 70, damage)),
                Optional.of(new MotionSpec.Interrupt("槍", 65, 100)),
                Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), true,
                MotionSpec.Usage.at(0, 5.5, 20, 90));
    }

    /**
     * 追従4連切り。突き → 振り下ろし → 真上からの突き → 振り下ろし。
     */
    static MotionSpec fourHit(double a, double b, double c, double d, String body) {
        Animation animation = animation("追従4連切り", 65, false,
                "頭", List.of(rot(0, 0, 0, 0), rot(35, 12, 0, 0), rot(65, 10, 0, 0)),
                body, List.of(rot(0, 0, 0, 0), rot(20, 5, 0, 0, STRIKE), rot(45, -8, 0, 0, SET),
                        rot(65, 10, 0, 0, STRIKE)),
                "右腕", List.of(pose(0, 0, 0), pose(15, -0.30, 5, SET),
                        pose(20, 1.00, 0, STRIKE), pose(30, 0, -70, SET),
                        pose(35, 0.30, 80, STRIKE), pose(45, 0, -95, SET),
                        pose(50, 0.90, -5, STRIKE), pose(60, 0, -70, SET),
                        pose(65, 0.30, 85, STRIKE)));
        return new MotionSpec("追従4連切り", brace(animation, body), MotionSpec.Idle.of(MotionSpec.DEFAULT_IDLE_TICKS), Optional.empty(),
                List.of(new MotionSpec.DamageWindow("槍", 15, 20, MotionSpec.Damage.of(a)),
                        new MotionSpec.DamageWindow("槍", 30, 35, MotionSpec.Damage.of(b)),
                        new MotionSpec.DamageWindow("槍", 45, 50, MotionSpec.Damage.of(c)),
                        new MotionSpec.DamageWindow("槍", 60, 65, MotionSpec.Damage.of(d))),
                Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), true,
                MotionSpec.Usage.at(0, 7.5, 20, 110));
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
        Animation animation = animation("回旋突進", duration, false,
                "人胴", List.of(rot(0, 0, 0, 0), rot(20, 0, 0, 18, SET),
                        rot(orbit.ticks(), 0, 0, 18, HOLD), rot(duration, 16, 0, 0, STRIKE)),
                "右腕", List.of(rot(0, 0, 0, 0), rot(20, 0, 0, 0, SET),
                        rot(orbit.ticks(), 0, 0, 0, HOLD), rot(duration, -8, 0, 0, STRIKE)));
        return new MotionSpec("回旋突進", Bracing.running(grip(animation, "人胴"), true, 4, duration), MotionSpec.Idle.of(MotionSpec.DEFAULT_IDLE_TICKS), Optional.empty(),
                List.of(new MotionSpec.DamageWindow("槍", charge.runFromTick(), duration,
                        MotionSpec.Damage.of(40))),
                Optional.empty(), Optional.of(charge), Optional.of(orbit),
                Optional.of(new MotionSpec.Knockback(3, 7)), Optional.empty(), false,
                MotionSpec.Usage.at(6.0, 40.0, 25, duration + 200));
    }

    /**
     * 大ジャンプ衝撃波。その場から20ブロック跳び上がり、弧を描いて<b>戦場の中心へ着地</b>する。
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
        Animation animation = animation("大ジャンプ衝撃波", duration, false,
                body, List.of(rot(0, 0, 0, 0), rot(LEAP_START_TICK, 25, 0, 0, SET),
                        rot(LEAP_START_TICK + 10, -15, 0, 0, STRIKE),
                        rot(landing - 20, -5, 0, 0, HOLD),
                        rot(landing, 30, 0, 0, STRIKE), rot(duration, 0, 0, 0)),
                "頭", List.of(rot(0, 0, 0, 0), rot(LEAP_START_TICK, 15, 0, 0, SET),
                        rot(landing, -10, 0, 0, STRIKE), rot(duration, 0, 0, 0)),
                "右腕", List.of(pose(0, 0, 0), pose(LEAP_START_TICK, -0.30, 110, SET),
                        pose(LEAP_START_TICK + 15, 0, -50, STRIKE),
                        pose(landing - 15, 0, -60, HOLD),
                        pose(landing, 0.20, 120, STRIKE), pose(duration, 0, 0)));
        return new MotionSpec("大ジャンプ衝撃波", Bracing.leaping(grip(animation, body), quadruped(body),
                LEAP_START_TICK, landing),
                MotionSpec.Idle.between(LEAP_IDLE_MIN, LEAP_IDLE_MAX), Optional.empty(),
                List.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.of(wave), false,
                MotionSpec.Usage.at(0, 120.0, 40, 200).outsideStage(), Optional.of(leap));
    }

    /** 踏みつけ。両前足を持ち上げて叩きつけ、半径10ブロックに衝撃波を出す。 */
    static MotionSpec stomp() {
        Animation animation = animation("踏みつけ", 20, false,
                "人胴", List.of(rot(0, 0, 0, 0), rot(12, -26, 0, 0, SET),
                        rot(20, 6, 0, 0, STRIKE)),
                "右前足", List.of(move(0, 0, 0, 0),
                        new Animation.Keyframe(12,
                                new Transform(new Vec3(0, 1.30, 0), new Vec3(-35, 0, 0), Vec3.ONE),
                                SET),
                        move(20, 0, 0, 0).with(STRIKE)),
                "左前足", List.of(move(0, 0, 0, 0),
                        new Animation.Keyframe(12,
                                new Transform(new Vec3(0, 1.30, 0), new Vec3(-35, 0, 0), Vec3.ONE),
                                SET),
                        move(20, 0, 0, 0).with(STRIKE)),
                "右前脛", List.of(rot(0, 0, 0, 0), rot(12, 78, 0, 0, SET),
                        rot(20, 0, 0, 0, STRIKE)),
                "左前脛", List.of(rot(0, 0, 0, 0), rot(12, 66, 0, 0, SET),
                        rot(20, 0, 0, 0, STRIKE)));
        return new MotionSpec("踏みつけ", Bracing.quadruped(animation), MotionSpec.Idle.of(MotionSpec.DEFAULT_IDLE_TICKS),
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

    /**
     * 二足形態の待機。呼吸と首の振りに加え、<b>両足へわずかな体重移動を足した</b>
     * （実機の指摘「待機モーションを生物らしく」を受けて追加。直立のまま静止する
     * 生き物はいない）。頭・腕・足のピークをずらし（tick 10・20・26などタイミングを
     * 分散させる）、全身が1つの時計にきっちり同期して動く機械的な見た目を避けている。
     */
    static Animation knightIdle() {
        return animation("待機", 40, true,
                "胴", List.of(at(0, 0, -0.06, 0, 2, -8, 0), at(20, 0, -0.01, 0, 0, -8, 0),
                        at(40, 0, -0.06, 0, 2, -8, 0)),
                "頭", List.of(rot(0, 4, 4, 0), rot(10, 3, 12, 0), rot(30, 5, -6, 0),
                        rot(40, 4, 4, 0)),
                "右腕", sway(26, -10, -18, 3, 20),
                "右前腕", sway(-58, 50, 0, -3, 22),
                "槍", sway(4.6, 0, 18, 0, 20),
                "左腕", sway(6, 0, 13, -4, 18),
                "左前腕", sway(-24, 0, -8, -3, 24),
                "右足", sway(-12, -14, -18, -1.5, 26),
                "右すね", sway(12, 0, 10, 1.5, 26),
                "左足", sway(4, 16, 17, 1.5, 12),
                "左すね", sway(6, 0, -10, -1.5, 12),
                "外套", sway(6, 8, -14, 5, 22),
                "外套裾", sway(4, 0, -4, 9, 30));
    }

    /** 二足形態の歩行。左右の足と腕を交互に振る。 */
    static Animation knightWalk() {
        return animation("歩行", 20, true,
                "右足", List.of(rot(0, 0, 0, -4), rot(5, -28, 0, -4), rot(10, 0, 0, -4),
                        rot(15, 24, 0, -4), rot(20, 0, 0, -4)),
                "右すね", List.of(rot(0, 26, 0, 3), rot(5, 8, 0, 3), rot(10, 4, 0, 3),
                        rot(15, 16, 0, 3), rot(20, 26, 0, 3)),
                "左足", List.of(rot(0, 0, 0, 4), rot(5, 24, 0, 4), rot(10, 0, 0, 4),
                        rot(15, -28, 0, 4), rot(20, 0, 0, 4)),
                "左すね", List.of(rot(0, 4, 0, -3), rot(5, 16, 0, -3), rot(10, 26, 0, -3),
                        rot(15, 8, 0, -3), rot(20, 4, 0, -3)),
                "右腕", stride(26, -10, -16, 6, 10),
                "右前腕", stride(-58, 50, 0, -4, 10),
                "槍", stride(4.6, 0, 18, 0, 10),
                "左腕", List.of(rot(0, 4, 0, 10), rot(5, -20, 0, 10), rot(10, 4, 0, 10),
                        rot(15, 24, 0, 10), rot(20, 4, 0, 10)),
                "左前腕", stride(-26, 0, -6, -8, 10),
                "胴", List.of(at(0, 0, 0, 0, 5, 0, 0), at(5, 0, 0.06, 0, 5, -4, 0),
                        at(10, 0, 0, 0, 5, 0, 0), at(15, 0, 0.06, 0, 5, 4, 0),
                        at(20, 0, 0, 0, 5, 0, 0)),
                "外套", stride(20, 4, -4, 8, 8),
                "外套裾", stride(14, 0, 0, 12, 12));
    }

    /**
     * 四足形態の待機。<b>後足にも体重移動を足し、前足と対角の組で動かす</b>
     * （{@link #centaurWalk} の対角歩様と同じ組み合わせ——右前足と左後足、左前足と右後足。
     * 4本の脚がばらばらに動く歩行と、待機で急に脚が地面へ固定される不自然さを避けた。
     * 実機の指摘「待機モーションを生物らしく」を受けて追加）。
     */
    static Animation centaurIdle() {
        return animation("待機", 40, true,
                "人胴", List.of(move(0, 0, -0.08, 0), move(20, 0, -0.02, 0), move(40, 0, -0.08, 0)),
                "頭", List.of(rot(0, 6, -10, 0), rot(10, 5, -2, 0), rot(30, 7, -20, 0),
                        rot(40, 6, -10, 0)),
                "右腕", sway(28, -6, -22, 3, 20),
                "右前腕", sway(-62, 50, 0, -3, 22),
                "槍", sway(14.9, 0, 6, 0, 20),
                "左腕", sway(-4, 0, 14, -4, 18),
                "左前腕", sway(-26, 0, -8, -3, 24),
                "右前足", sway(-14, -10, -13, -2, 20),
                "右前脛", sway(12, 0, 7, 2, 20),
                "左前足", sway(-24, 10, 19, 2, 20),
                "左前脛", sway(14, 0, -9, -2, 20),
                "右後足", sway(20, 8, -14, 2, 20),
                "右後脛", sway(-16, 0, 8, -2, 20),
                "左後足", sway(10, -8, 14, -2, 20),
                "左後脛", sway(-4, 0, -8, 2, 20),
                "外套", sway(24, 8, -10, 5, 22),
                "外套裾", sway(12, 0, -4, 9, 30),
                "尾", sway(-8, 0, 0, 6, 16));
    }

    /** 四足形態の歩行。対角の足が同時に出る。 */
    static Animation centaurWalk() {
        List<Animation.Keyframe> lead = List.of(rot(0, 0, 0, 0), rot(5, -30, 0, 0),
                rot(10, 0, 0, 0), rot(15, 26, 0, 0), rot(20, 0, 0, 0));
        List<Animation.Keyframe> trail = List.of(rot(0, 0, 0, 0), rot(5, 26, 0, 0),
                rot(10, 0, 0, 0), rot(15, -30, 0, 0), rot(20, 0, 0, 0));
        // 前へ振り出すあいだだけ膝を曲げ、蹄を地面から浮かせる
        List<Animation.Keyframe> leadKnee = List.of(rot(0, 34, 0, 0), rot(5, 10, 0, 0),
                rot(10, 0, 0, 0), rot(15, 12, 0, 0), rot(20, 34, 0, 0));
        List<Animation.Keyframe> trailKnee = List.of(rot(0, 0, 0, 0), rot(5, 12, 0, 0),
                rot(10, 34, 0, 0), rot(15, 10, 0, 0), rot(20, 0, 0, 0));
        return animation("歩行", 20, true,
                "右前足", lead, "右前脛", leadKnee, "左後足", lead, "左後脛", leadKnee,
                "左前足", trail, "左前脛", trailKnee, "右後足", trail, "右後脛", trailKnee,
                "右腕", stride(28, -6, -20, 5, 10),
                "右前腕", stride(-62, 50, 0, -4, 10),
                "槍", stride(14.9, 0, 6, 0, 10),
                "左腕", stride(6, 0, 12, 14, 10),
                "左前腕", stride(-28, 0, -6, -8, 10),
                "外套", stride(34, 4, -4, 8, 8),
                "外套裾", stride(16, 0, 0, 12, 12),
                "尾", stride(12, 0, 0, 10, 9));
    }

    // ------------------------------------------------------------ 段階

    public static RaidSpecies.Phase knightPhaseOne() {
        var behavior = new RaidSpecies.Behavior(MotionSpec.DEFAULT_IDLE_TICKS, 20, 6.0,
                knightIdle(), knightWalk());
        return new RaidSpecies.Phase("第一形態", 100,
                List.of(charge(new MotionSpec.Damage(25, 30), 5, "胴"),
                        sweep(new MotionSpec.Damage(22, 28), "胴"),
                        tripleThrust(20, "胴"),
                        fourHit(10.0, 14.0, 11.0, 16.0, "胴"),
                        leapSlam("胴")),
                "槍を叩いて突進を止め、パリイで頭を露出させる。露出中の頭だけが倍率の乗る的である",
                null, behavior, knightRig());
    }

    public static RaidSpecies.Phase knightPhaseTwo() {
        var behavior = new RaidSpecies.Behavior(MotionSpec.DEFAULT_IDLE_TICKS, 20, 7.0,
                centaurIdle(), centaurWalk());
        return new RaidSpecies.Phase("第二形態", 50,
                List.of(charge(new MotionSpec.Damage(28, 32), 5, "人胴"),
                        sweep(new MotionSpec.Damage(27, 32), "人胴"),
                        tripleThrust(24, "人胴"),
                        fourHit(12.0, 16.0, 13.0, 18.0, "人胴"),
                        leapSlam("人胴"),
                        orbitCharge(),
                        stomp()),
                "半身半獣に変身し全モーションが加速。回旋突進と踏みつけが加わる",
                null, behavior, centaurRig());
    }
}
