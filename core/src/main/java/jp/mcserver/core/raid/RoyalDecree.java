package jp.mcserver.core.raid;

import java.util.random.RandomGenerator;

/**
 * 狂王の「勅命」（`raid_species.md` §3）。画面に命令を出し、従っていない者だけを打つ。
 */
public enum RoyalDecree {

    /** しゃがむ。 */
    KNEEL("跪け", "しゃがめ"),
    /** 王から12ブロック以内へ入る。 */
    COME("寄れ", "王から12ブロック以内へ"),
    /** 王から12ブロックより外へ出る。 */
    LEAVE("退け", "王から12ブロックより外へ");

    /** 命令が出てから判定するまで（tick）。 */
    public static final int JUDGE_TICK = 80;
    /** この tick までに王笏へ当てれば止められる。 */
    public static final int INTERRUPT_TICK = 50;
    public static final double DISTANCE = 12;
    public static final double DAMAGE = 45;
    /** 王が浮かぶ高さと、浮き上がりきる tick。 */
    public static final double FLOAT_HEIGHT = 4;
    public static final int FLOAT_TICKS = 16;

    private final String words;
    private final String hint;

    RoyalDecree(String words, String hint) {
        this.words = words;
        this.hint = hint;
    }

    public String words() {
        return words;
    }

    public String hint() {
        return hint;
    }

    /**
     * 従っているか。
     *
     * @param distance 王の足元までの水平距離
     */
    public boolean obeyed(boolean sneaking, double distance) {
        return switch (this) {
            case KNEEL -> sneaking;
            case COME -> distance <= DISTANCE;
            case LEAVE -> distance > DISTANCE;
        };
    }

    /** 命令を選ぶ。前回と同じものは出さない。 */
    public static RoyalDecree pick(RoyalDecree last, RandomGenerator random) {
        RoyalDecree next = values()[random.nextInt(values().length)];
        return next == last ? values()[(next.ordinal() + 1) % values().length] : next;
    }

    /**
     * 浮かんだ王が水平に止まる位置（中心からの相対）。
     *
     * <p>「寄れ」では必ず中央へ行く。「退け」も中央で下す——戦場の端で下すと、反対側の足場が
     * 奪われているときに逃げ先が無くなるためである。「跪け」はその場でよい。
     */
    public boolean fromCenter() {
        return this != KNEEL;
    }
}
