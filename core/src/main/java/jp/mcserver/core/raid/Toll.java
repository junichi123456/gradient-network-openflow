package jp.mcserver.core.raid;

/**
 * 不帰の巡礼者の鈴（`raid_species.md` §4「絶え間ない鈴」）。1拍に1つ鳴り、戦いのあいだ止まない。
 */
public enum Toll {

    /** 迎鈴。低い鈴。鳴ると彼のほうへ引き寄せられる。 */
    WELCOME("迎鈴", "▼", -1.5, 1, 4),
    /** 還鳴。高い鈴。鳴ると彼から引き離される。 */
    RETURN("還鳴", "▲", 2.0, 1, 3),
    /** 冥響。杖の先で床を叩く音。何も起きない。 */
    UNDERTONE("冥響", "・", 0, 2, 5);

    /** 1拍の長さ（tick）。最後まで変わらない。 */
    public static final int BEAT_TICKS = 25;

    private final String title;
    private final String mark;
    private final double push;
    private final int least;
    private final int most;

    Toll(String title, String mark, double push, int least, int most) {
        this.title = title;
        this.mark = mark;
        this.push = push;
        this.least = least;
        this.most = most;
    }

    public String title() {
        return title;
    }

    /** 画面下に出す印。形だけで見分けられる。 */
    public String mark() {
        return mark;
    }

    /** 1回鳴ると動かされる距離（ブロック）。正で彼から離れ、負で近づく。 */
    public double push() {
        return push;
    }

    /** 続けて鳴る拍の数の下限と上限。 */
    public int least() {
        return least;
    }

    public int most() {
        return most;
    }

    /** 人を動かす鈴か。 */
    public boolean moves() {
        return push != 0;
    }

    /**
     * その人が動かされる距離。引き寄せるときは、彼の体の手前（{@code stop} ブロック）で止める。
     *
     * @param far 彼と人との水平の距離（ブロック）
     */
    public double shift(double far, double stop) {
        return push >= 0 ? push : -Math.min(-push, Math.max(0, far - stop));
    }
}
