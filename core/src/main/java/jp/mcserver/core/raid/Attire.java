package jp.mcserver.core.raid;

import java.util.List;
import java.util.Optional;

/**
 * 鍛治型で仕立てる装い（§12.4）。防具の見た目だけを、討った個体を思わせる外装へ変える。
 *
 * <p>作り方はバニラの鎧装飾と同じで、<b>鍛治型＋防具＋染料</b>を鍛冶台に置く。
 * <b>地の色は防具の素材</b>（{@link Plate}）、<b>飾りの色は染料</b>が決める。性能・耐久・
 * エンチャント・当たり判定は変えない。
 *
 * <ul>
 *   <li>胸当て・脚・靴は、体に沿う絵を差し替える</li>
 *   <li>兜は立体のモデルを頭にかぶせる。頭の一部として描かれるので、動きに遅れない</li>
 *   <li>胸当ては、背負う飾り（{@link Ornament}）も連れてくる</li>
 * </ul>
 *
 * <p>飾りの長さの単位は、プレイヤーの体の1画素である。原点は首の付け根、+Z が正面、
 * +X が本人の左を指す。
 */
public enum Attire {
    /** 角の兜・棘の肩・破れた外套。 */
    KNIGHT("knight", List.of(
            new Ornament("shoulders", new Vec3(0, 0, 0), Vec3.ZERO, Motion.STILL),
            new Ornament("cape", new Vec3(0, -0.6, -3.2), Vec3.ZERO, Motion.CAPE))),
    /** 角の兜と、背に浮かぶ5本の剣。剣は染料の色に光る。 */
    HOLLOW_GUARD("hollow_guard", List.of(
            new Ornament("blade_great", new Vec3(0, 8.0, -9.0), new Vec3(0, 0, 0), Motion.FLOAT),
            new Ornament("blade_broad", new Vec3(-9.0, 4.5, -8.0), new Vec3(0, 0, 16), Motion.FLOAT),
            new Ornament("blade_hooked", new Vec3(9.0, 4.5, -8.0), new Vec3(0, 0, -16), Motion.FLOAT),
            new Ornament("blade_slim", new Vec3(-15.5, -2.5, -6.5), new Vec3(0, 0, 32), Motion.FLOAT),
            new Ornament("blade_short", new Vec3(15.5, -2.5, -6.5), new Vec3(0, 0, -32), Motion.FLOAT))),
    /** 茨の王冠・立ち襟・肩当て・光輪・外套。 */
    MAD_KING("mad_king", List.of(
            new Ornament("shoulders", new Vec3(0, 0, 0), Vec3.ZERO, Motion.STILL),
            new Ornament("halo", new Vec3(0, 6.5, -7.0), Vec3.ZERO, Motion.FLOAT),
            new Ornament("cape", new Vec3(0, -0.6, -3.2), Vec3.ZERO, Motion.CAPE))),
    /** 編笠と、背に負った鈴の杖。 */
    PILGRIM("pilgrim", List.of(
            new Ornament("staff", new Vec3(0, -6.0, -4.6), new Vec3(0, 0, 38), Motion.STILL))),
    /** 茨と花の冠・蜘蛛の脚・上へたなびく衣。裾は描かない。 */
    WEAVER("weaver", List.of(
            new Ornament("robe", new Vec3(0, -4.5, -4.0), Vec3.ZERO, Motion.DRIFT),
            new Ornament("legs_right", new Vec3(0, -6.0, -3.5), Vec3.ZERO, Motion.CREEP_RIGHT),
            new Ornament("legs_left", new Vec3(0, -6.0, -3.5), Vec3.ZERO, Motion.CREEP_LEFT))),
    /** 翼飾りの兜・丸い肩当て・腰から下げた外套。組紐は染料の色になる。 */
    ATTENDANT("attendant", List.of(
            new Ornament("shoulders", new Vec3(0, 0, 0), Vec3.ZERO, Motion.STILL),
            new Ornament("cape", new Vec3(0, -9.4, -2.8), Vec3.ZERO, Motion.CAPE)));

    /** 部位。 */
    public enum Piece {
        HEAD("helmet"), CHEST("chestplate"), LEGS("leggings"), FEET("boots"),
        /** 馬鎧。 */
        BODY("horse_armor");

        private final String suffix;

        Piece(String suffix) {
            this.suffix = suffix;
        }

        /** 品の名前の後ろ半分。 */
        public String suffix() {
            return suffix;
        }
    }

    /** 防具の素材。地の色を決める。 */
    public enum Plate {
        LEATHER("leather", 0xA06540), COPPER("copper", 0xE08A62), CHAINMAIL("chainmail", 0x9A9CA6),
        IRON("iron", 0xE2E2E6), GOLD("golden", 0xFFD84A), DIAMOND("diamond", 0x5CE8DA),
        NETHERITE("netherite", 0x5A5058), TURTLE("turtle", 0x55B85A);

        private final String prefix;
        private final int tint;

        Plate(String prefix, int tint) {
            this.prefix = prefix;
            this.tint = tint;
        }

        /** 品の名前の前半分。 */
        public String prefix() {
            return prefix;
        }

        /** 地の色（赤緑青）。 */
        public int tint() {
            return tint;
        }

        /** その素材に、その部位の防具があるか。カメの甲羅は兜だけで、鎖の馬鎧は無い。 */
        public boolean makes(Piece piece) {
            return this == TURTLE ? piece == Piece.HEAD : this != CHAINMAIL || piece != Piece.BODY;
        }
    }

    /** 飾りの動き方。 */
    public enum Motion {
        /** 体に固定する。 */
        STILL,
        /** 1つずつ拍をずらして、ゆっくり上下する。 */
        FLOAT,
        /** 走ると後ろへ持ち上がる。 */
        CAPE,
        /** わずかに揺れる。 */
        DRIFT,
        /** 脚を開いたり閉じたりする。 */
        CREEP_RIGHT, CREEP_LEFT
    }

    /**
     * 胸当てが連れてくる飾り1つ。
     *
     * @param model    モデルの名前
     * @param at       置く場所（体の画素。首の付け根から）
     * @param leanDeg  据え付けの傾き（度、XYZ 順）
     * @param motion   動き方
     */
    public record Ornament(String model, Vec3 at, Vec3 leanDeg, Motion motion) {

        /**
         * 画面の外にあるかを描画側が見分けるための、箱の高さ（ブロック）。原点（{@link #MOUNT}）から測り、
         * <b>負なら下へ</b>伸びる。箱は片側にしか伸ばせないので、頭より上に広がる飾りだけ上へ取る。
         */
        public double reach() {
            return at.y() > 6 ? REACH_UP : -REACH_DOWN;
        }
    }

    /** 飾りの原点の高さ（ブロック。首の付け根から）。人に乗せると、体の頂上になる。 */
    public static final double MOUNT = 1.8 - 24 * 0.9375 / 16;

    /** 画面の外かを見分ける箱の幅（ブロック）。 */
    public static final double REACH_WIDTH = 2.6;
    private static final double REACH_UP = 1.4;
    private static final double REACH_DOWN = 2.1;

    /**
     * ある瞬間の飾りの姿勢。
     *
     * @param at      首の付け根からの位置（体の画素）
     * @param turnDeg 向き（度、XYZ 順）
     */
    public record Pose(Vec3 at, Vec3 turnDeg) {
    }

    /**
     * その飾りが、着ている本人の視界に入り込むか。
     *
     * <p>肩の飾りは目のすぐ脇にあるため、体に対して首を回すか、少し見下ろすと画面に入る。
     * 背の飾りは首をいっぱいに回しても入らないが、足元を見ると画面の下の端に入る。
     * そのあいだだけ、本人には見せない。
     *
     * @param twist 体に対する頭の向き（度）
     * @param pitch 見下ろす角度（度）。下が正
     */
    public static boolean blocksView(Ornament ornament, double twist, double pitch) {
        return pitch > 50 || ornament.model().equals("shoulders")
                && (Math.abs(twist) > 15 && pitch > -30 || pitch > 14);
    }

    /** 首の付け根の高さ（体の画素。足元から）。 */
    public static final double NECK = 24;

    /** 体の1画素の長さ（ブロック）。プレイヤーの体は、モデルを 0.9375 倍して描かれる。 */
    public static final double PIXEL = 0.9375 / 16;

    /** 表示するときの拡大率。モデルはこの逆数で縮めて描いてある。 */
    public static final double DISPLAY_SCALE = 4;

    /** 姿勢を送り直す間隔（tick）。間は描画側が埋める。 */
    public static final int BEAT = 10;

    /** 染めていないときの飾りの色。 */
    public static final int PLAIN = 0xF9FFFE;

    /** しゃがんだときの、体の前への傾き（度）。 */
    private static final double CROUCH = 28.6;

    private final String id;
    private final List<Ornament> ornaments;

    Attire(String id, List<Ornament> ornaments) {
        this.id = id;
        this.ornaments = ornaments;
    }

    /** 個体の識別子。鍛治型の付け札と同じである。 */
    public String id() {
        return id;
    }

    public List<Ornament> ornaments() {
        return ornaments;
    }

    /** 外装の名前。 */
    public String title() {
        return RaidDrop.bossName(id).equals("騎士型") ? "反骨裂きの騎士" : RaidDrop.bossName(id);
    }

    public static Optional<Attire> of(String id) {
        for (Attire attire : values()) {
            if (attire.id.equals(id)) {
                return Optional.of(attire);
            }
        }
        return Optional.empty();
    }

    /** 体に沿う絵の名前（{@code raid:} の中）。 */
    public String asset(Plate plate) {
        return asset(plate, Piece.CHEST);
    }

    /** 体に沿う絵の名前。馬鎧だけは別の絵を使う。 */
    public String asset(Plate plate, Piece piece) {
        return id + (piece == Piece.BODY ? "_horse_" : "_") + plate.prefix();
    }

    /** 品の絵の名前（{@code raid:} の中）。兜は、かぶると立体になる。 */
    public String itemModel(Plate plate, Piece piece) {
        return "attire/" + id + "/" + plate.prefix() + "_" + piece.suffix();
    }

    /** 飾りのモデルの名前（{@code raid:} の中）。 */
    public String ornamentModel(Ornament ornament) {
        return "attire/" + id + "/" + ornament.model();
    }

    // ------------------------------------------------------------------ 馬鎧

    /** 馬鎧の立体の名前。ほかの飾りは、人の外装のものを使い回す。 */
    private static final String PLATES = "plates";

    /**
     * 馬鎧が連れてくる飾り。位置は<b>馬の体の画素</b>で、馬の足元から測る。
     * 最初の1つは胴の鎧で、残りが個体らしさを足す。
     */
    public List<Ornament> tack() {
        Ornament plates = new Ornament(PLATES, Vec3.ZERO, Vec3.ZERO, Motion.STILL);
        return switch (this) {
            case KNIGHT, PILGRIM, ATTENDANT -> List.of(plates);
            case HOLLOW_GUARD -> List.of(plates,
                    new Ornament("blade_slim", new Vec3(8.5, 25.5, -8), new Vec3(118, 0, -12), Motion.FLOAT),
                    new Ornament("blade_slim", new Vec3(-8.5, 25.5, -8), new Vec3(118, 0, 12), Motion.FLOAT),
                    new Ornament("blade_short", new Vec3(11, 18.5, -10), new Vec3(106, 0, -14), Motion.FLOAT),
                    new Ornament("blade_short", new Vec3(-11, 18.5, -10), new Vec3(106, 0, 14), Motion.FLOAT));
            case MAD_KING -> List.of(plates,
                    new Ornament("halo", new Vec3(0, 27, 16), new Vec3(-52, 0, 0), Motion.STILL));
            case WEAVER -> List.of(plates,
                    new Ornament("legs_right", new Vec3(0, 21.5, -7), Vec3.ZERO, Motion.CREEP_RIGHT),
                    new Ornament("legs_left", new Vec3(0, 21.5, -7), Vec3.ZERO, Motion.CREEP_LEFT));
        };
    }

    /** 馬鎧の飾りのモデルの名前（{@code raid:} の中）。 */
    public String tackModel(Ornament ornament) {
        return ornament.model().equals(PLATES) ? "attire/" + id + "_horse/" + PLATES : ornamentModel(ornament);
    }

    /** 個体そのものの地の色に近い素材。落とした馬鎧は、もとの素材によらずこの色で渡す。 */
    public Plate ownPlate() {
        return this == KNIGHT || this == HOLLOW_GUARD || this == ATTENDANT ? Plate.IRON : Plate.NETHERITE;
    }

    /** 個体そのものの飾りの色。落とした馬鎧に使う。 */
    public int ownDye() {
        return switch (this) {
            case KNIGHT -> 0x3C44AA;
            case HOLLOW_GUARD -> 0x8932B8;
            case MAD_KING -> 0xFED83D;
            case PILGRIM -> 0x169C9C;
            case WEAVER, ATTENDANT -> 0xB02E26;
        };
    }

    /** 馬の体の1画素の長さ（ブロック）。馬は 1.1 倍で描かれるが、ゾンビホースとスケルトンホースは等倍である。 */
    public static double horsePixel(boolean undead) {
        return (undead ? 1 : 1.1) / 16;
    }

    /** 乗った人の足元の高さ（ブロック。馬の足元から）。飾りも同じ所へ乗る。 */
    public static double horseSeat(boolean undead) {
        return undead ? 1.31875 : 1.44375;
    }

    /** 画面の外かを見分ける箱の幅（ブロック）。 */
    public static final double TACK_WIDTH = 3.4;

    /** 画面の外かを見分ける箱の高さ（ブロック。{@link #horseSeat} から。負なら下へ）。 */
    public static double tackReach(Ornament ornament) {
        return ornament.at().y() > 22 ? 1.0 : -1.5;
    }

    /** 後ろ脚で立ったとき、乗っている人の目の前へ来る飾りか。首より前の高い所にあるもの。 */
    public static boolean blocksRider(Ornament ornament) {
        return ornament.at().z() > 10 && ornament.at().y() > 22;
    }

    /** 後ろ脚で立つときの、胴の回る中心と角度。 */
    private static final Vec3 HAUNCH = new Vec3(0, 13, -5);
    private static final double REARING = -45;

    /**
     * 馬鎧の飾りの姿勢。
     *
     * @param rearing 後ろ脚で立っているか
     */
    public Pose poseTack(int index, long tick, boolean rearing) {
        Pose pose = sway(tack().get(index), index, tick, 0);
        if (!rearing) {
            return pose;
        }
        double a = Math.toRadians(REARING);
        Vec3 arm = pose.at().minus(HAUNCH);
        return new Pose(HAUNCH.plus(new Vec3(arm.x(), arm.y() * Math.cos(a) - arm.z() * Math.sin(a),
                arm.y() * Math.sin(a) + arm.z() * Math.cos(a))), pose.turnDeg().plus(new Vec3(REARING, 0, 0)));
    }

    /** 鍛治型の絵の名前（{@code raid:} の中）。 */
    public String templateModel() {
        return "attire/" + id + "/template";
    }

    /** 品の名前（{@code iron_chestplate} など）から素材と部位を読む。防具でなければ空。 */
    public static Optional<Garment> garment(String itemName) {
        for (Plate plate : Plate.values()) {
            for (Piece piece : Piece.values()) {
                if (plate.makes(piece) && itemName.equals(plate.prefix() + "_" + piece.suffix())) {
                    return Optional.of(new Garment(plate, piece));
                }
            }
        }
        return Optional.empty();
    }

    /** 防具1つの素材と部位。 */
    public record Garment(Plate plate, Piece piece) {
    }

    /**
     * 飾りの姿勢。
     *
     * @param index  飾りの番号。拍をずらすのに使う
     * @param tick   時刻
     * @param speed  進む速さ（1tickあたりのブロック）。走りはおよそ 0.28
     * @param crouch しゃがんでいるか
     */
    public Pose pose(int index, long tick, double speed, boolean crouch) {
        Pose pose = sway(ornaments.get(index), index, tick, speed);
        if (!crouch) {
            return pose;
        }
        double a = Math.toRadians(CROUCH);
        Vec3 at = pose.at();
        return new Pose(new Vec3(at.x(), at.y() * Math.cos(a) - at.z() * Math.sin(a),
                at.y() * Math.sin(a) + at.z() * Math.cos(a)), pose.turnDeg().plus(new Vec3(CROUCH, 0, 0)));
    }

    /** 飾りの動き方だけを反映した姿勢。 */
    private static Pose sway(Ornament ornament, int index, long tick, double speed) {
        Vec3 at = ornament.at();
        Vec3 turn = ornament.leanDeg();
        double wave = Math.sin(tick * 2 * Math.PI / 80 + index * 1.9);
        switch (ornament.motion()) {
            case FLOAT -> {
                at = at.plus(new Vec3(0, wave * 1.1, 0));
                turn = turn.plus(new Vec3(0, 0, Math.sin(tick * 2 * Math.PI / 130 + index) * 2.5));
            }
            case CAPE -> turn = turn.plus(new Vec3(7 + wave * 1.5 + Math.min(1, speed / 0.28) * 34, 0, 0));
            case DRIFT -> turn = turn.plus(new Vec3(wave * 1.6, 0, 0));
            case CREEP_RIGHT -> turn = turn.plus(new Vec3(0, wave * 3, wave * 2));
            case CREEP_LEFT -> turn = turn.plus(new Vec3(0, wave * 3, wave * 2));
            default -> {
            }
        }
        return new Pose(at, turn);
    }
}
