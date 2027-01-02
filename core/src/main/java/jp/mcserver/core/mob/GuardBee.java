package jp.mcserver.core.mob;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntUnaryOperator;

/**
 * 番蜂の決まりごと（`minecraft_server_spec.md` §1.5）。夜のミツバチの巣を守る、一般の敵対モブである。
 */
public final class GuardBee {

    private GuardBee() {
    }

    /** 画面に出す名前。 */
    public static final String NAME = "番蜂";

    /** 命令やモデルの場所に使う名前。 */
    public static final String ID = "guard_bee";

    /** 当たり判定の幅と高さ（ブロック）。 */
    public static final double WIDTH = 0.95;
    public static final double HEIGHT = 2.3;

    public static final double HEALTH = 150;

    /** ウィザースケルトンと同じ攻撃力（ふつうの難易度で 8。難易度による増減は本体に任せる）。 */
    public static final double DAMAGE = 8;

    /** 強い拳のぶんの、追加のノックバック。エンチャント「ノックバック I」と同じ量である。 */
    public static final double KNOCKBACK = 1;

    /** 討伐で落ちる経験値。ふつうの敵対モブと同じ。 */
    public static final int EXPERIENCE = 5;

    /** 飛ぶ速さ（ブロック/tick）。クリーパーが歩く速さと同じ（{@link #walkingPace}）。 */
    public static final double SPEED = walkingPace(0.25);

    /** 速さが変わる上限（ブロック/tick²）。ノックバックを受けたときに、少しずつ立て直す。 */
    public static final double ACCELERATION = 0.035;

    /** 獲物を見つける距離と、見失う距離（ブロック）。見つける距離はウィザースケルトンと同じ。 */
    public static final double SIGHT = 16;
    public static final double LOSE = 28;

    /** 拳を振り始める間合いと、当たる間合い（中心どうしの水平距離）。 */
    public static final double REACH_START = 1.7;
    public static final double REACH_HIT = 2.2;

    /** 拳が届く高さの差（足元どうし）。 */
    public static final double REACH_HEIGHT = 1.9;

    /** 拳を振り始めてから当たるまでと、構えに戻るまで（tick）。 */
    public static final int PUNCH_HIT = 7;
    public static final int PUNCH_LENGTH = 17;

    /** 攻撃の間隔（tick）。ウィザースケルトンと同じ。 */
    public static final int PUNCH_INTERVAL = 20;

    /** 湧きの条件。 */
    public static final int MAX_LIGHT = 7;
    public static final double MIN_PLAYER_DISTANCE = 24;
    public static final double MAX_PLAYER_DISTANCE = 96;

    /** 巣から湧く場所までの、水平の距離の上限（ブロック）。 */
    public static final int NEST_RANGE = 4;

    /** 1回の見回りで、条件の揃った巣から湧く確率。見回りは10秒ごと。 */
    public static final double SPAWN_CHANCE = 0.1;

    /** 同じ場所の近くに居てよい数。巣が密集した花の森で、増えすぎないようにする。 */
    public static final int CROWD = 5;

    /** 夜の範囲（1日の中の tick）。 */
    private static final long NIGHT_FROM = 13_000;
    private static final long NIGHT_TO = 23_000;

    /** 花のうち落とさないもの。コーラスフラワーと、花の仲間に数えられている葉と苗木。 */
    private static final Set<String> NOT_DROPPED = Set.of("chorus_flower", "cherry_leaves",
            "flowering_azalea_leaves", "mangrove_propagule");

    /** 移動速度の属性から、歩く速さ（ブロック/tick）を求める。地面の摩擦と空気抵抗で決まる。 */
    static double walkingPace(double attribute) {
        // 入力は属性の2乗で加速になり、1tickごとに速さの 0.6×0.91 が残る
        return attribute * attribute / (1 - 0.6 * 0.91);
    }

    public static boolean night(long timeOfDay) {
        long time = Math.floorMod(timeOfDay, 24_000L);
        return time >= NIGHT_FROM && time < NIGHT_TO;
    }

    /** 湧けない理由。湧けるなら {@link #NONE}。 */
    public enum Refusal {
        NONE("湧ける"),
        DAY("夜ではない"),
        TAKEN("この巣の個体がまだ生きている"),
        NEAR("プレイヤーが24ブロック以内にいる"),
        FAR("プレイヤーが96ブロック以内にいない"),
        BRIGHT("明るさが7を超えている"),
        CROWDED("近くに5体いる");

        private final String label;

        Refusal(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /**
     * その巣から湧けるか。
     *
     * @param taken   同じ巣の個体が生きているか
     * @param nearest 湧く場所から一番近いプレイヤーまでの距離
     * @param crowd   近くに居る個体の数
     */
    public static Refusal refusal(long timeOfDay, int light, boolean taken, double nearest,
                                  int crowd) {
        if (!night(timeOfDay)) {
            return Refusal.DAY;
        }
        if (taken) {
            return Refusal.TAKEN;
        }
        if (nearest < MIN_PLAYER_DISTANCE) {
            return Refusal.NEAR;
        }
        if (nearest > MAX_PLAYER_DISTANCE) {
            return Refusal.FAR;
        }
        if (light > MAX_LIGHT) {
            return Refusal.BRIGHT;
        }
        return crowd >= CROWD ? Refusal.CROWDED : Refusal.NONE;
    }

    /** 本体が花に分類しているもののうち、落とす花か。 */
    public static boolean drops(String flower) {
        return !NOT_DROPPED.contains(flower);
    }

    /**
     * 落とす花を選ぶ。1〜3個で、1個ずつ別々に引く。
     *
     * @param random 0以上・指定未満の整数を返す乱数
     */
    public static <T> List<T> loot(List<T> flowers, IntUnaryOperator random) {
        List<T> dropped = new ArrayList<>();
        if (flowers.isEmpty()) {
            return dropped;
        }
        int count = 1 + random.applyAsInt(3);
        for (int i = 0; i < count; i++) {
            dropped.add(flowers.get(random.applyAsInt(flowers.size())));
        }
        return dropped;
    }
}
