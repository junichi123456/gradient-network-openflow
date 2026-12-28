package jp.mcserver.core.raid;

/**
 * 不帰の巡礼者の鈴（`raid_species.md` §4「鈴の拍を読む」）。1拍に1つ鳴り、拍ごとに求める動きが変わる。
 */
public enum Toll {

    /** 高い鈴。拍の瞬間に地面から離れている。 */
    HIGH("▲", "跳ぶ"),
    /** 低い鈴。頭を垂れる。 */
    LOW("▼", "しゃがむ"),
    /** 止む。歩かず、殴らない。 */
    STILL("■", "動かない"),
    /** 空の拍。何も求めない。 */
    EMPTY("・", "自由");

    /** 1拍の長さ（tick）。最後まで変わらない。 */
    public static final int BEAT_TICKS = 20;

    /** 判定の幅。拍の前後それぞれ何tickか。 */
    public static final int WINDOW = 3;

    /** 通信の遅い人のために、拍のあとへ足す幅の上限（tick）。 */
    public static final int MAX_LATENCY_TICKS = 4;

    /** これより速く動いた tick は、止まっているとみなさない（ブロック/tick）。 */
    public static final double STILL_SPEED = 0.04;

    private final String mark;
    private final String action;

    Toll(String mark, String action) {
        this.mark = mark;
        this.action = action;
    }

    /** 画面下に出す印。形だけで見分けられる。 */
    public String mark() {
        return mark;
    }

    /** 求める動き。 */
    public String action() {
        return action;
    }

    /** 判定のある鈴か。 */
    public boolean asks() {
        return this != EMPTY;
    }

    /** その1tickが、正しい動きになっているか。 */
    public boolean obeyed(boolean airborne, boolean sneaking, double moved) {
        return switch (this) {
            case HIGH -> airborne;
            case LOW -> sneaking;
            case STILL -> moved < STILL_SPEED;
            case EMPTY -> true;
        };
    }

    /**
     * 拍のあと、何tickまで動きを見るか。遅れて届く入力のぶんだけ広げる。
     *
     * @param pingMillis 往復の遅れ（ミリ秒）
     */
    public static int windowAfter(int pingMillis) {
        return WINDOW + Math.min(MAX_LATENCY_TICKS, Math.max(0, (pingMillis + 25) / 50));
    }
}
