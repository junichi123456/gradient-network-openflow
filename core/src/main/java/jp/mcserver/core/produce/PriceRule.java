package jp.mcserver.core.produce;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 作物1種の買取価格を、1サイクル（実時間12時間）ごとに決める（§14.5）。
 *
 * <p>値動きは「段」で数え、1段は 1.1 倍（下げは 1/1.1 倍）。上げと下げが同じ幅なので、
 * 同じ回数だけ上下すれば元の値段に戻る。
 */
public final class PriceRule {

    private PriceRule() {}

    public static final double STEP = 1.1;
    /** 収穫量に対する貯蔵量。これ以上なら値下がり。 */
    public static final double GLUT = 3.0;
    /** 収穫量に対する貯蔵量。これを下回れば値上がり。 */
    public static final double SCARCE = 1.4;
    /** 収穫量に対する販売数。これを下回れば「販売が少ない」として値上がり。 */
    public static final double QUIET = 0.25;
    /** 販売に回す比率の、平均に対するばらつき（標準偏差）。この内なら「落ち着いた」とみなす。 */
    public static final double SETTLED = 0.20;
    public static final int SETTLE_CYCLES = 10;
    /** 同じ向きが続いてよい回数。 */
    public static final int STREAK = 3;
    public static final int BAND_CYCLES = 20;
    /** 直近 {@link #BAND_CYCLES} サイクルの最高値は、最安値のこの倍まで。 */
    public static final double BAND = 2.1;
    /** 長期の歯止め。初期値に対する下限と上限（1/2.1 倍〜2.1 倍）。 */
    public static final double FLOOR = 1 / BAND;
    public static final double CEILING = BAND;
    public static final int MEDIAN_SHORT = 50;
    public static final int MEDIAN_LONG = 100;

    /** 1サイクルの集計（作物の個数に直した値）。 */
    public record Tally(double harvest, double stock, double sold) {
        public static final Tally NONE = new Tally(0, 0, 0);

        boolean empty() {
            return harvest <= 0 && stock <= 0;
        }
    }

    /**
     * 需給だけから見た値動きの段数。
     *
     * @param recent 直近の集計。末尾が今回
     * @param cycle 今回が何サイクル目か（1から）
     */
    static int pressure(List<Tally> recent, int cycle) {
        Tally now = recent.get(recent.size() - 1);
        int steps = 0;
        if (!now.empty()) {
            if (now.stock() >= GLUT * now.harvest()) {
                // 余っている間は、販売が少なくても値上がりさせない
                steps--;
            } else {
                if (now.stock() < SCARCE * now.harvest()) {
                    steps++;
                }
                if (now.sold() < QUIET * now.harvest()) {
                    steps++;
                }
            }
        }
        if (cycle % SETTLE_CYCLES == 0 && settled(recent)) {
            steps--;
        }
        return steps;
    }

    /** 直近10サイクルの「収穫量のうち販売に回す比率」が、平均の±20%に落ち着いているか。 */
    static boolean settled(List<Tally> recent) {
        List<Double> ratios = new ArrayList<>();
        for (Tally t : tail(recent, SETTLE_CYCLES)) {
            if (t.harvest() > 0) {
                ratios.add(t.sold() / t.harvest());
            }
        }
        if (ratios.size() < SETTLE_CYCLES / 2) {
            return false;
        }
        double mean = ratios.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double spread = Math.sqrt(ratios.stream().mapToDouble(r -> (r - mean) * (r - mean)).average().orElse(0));
        return mean > 0 && spread <= SETTLED * mean;
    }

    /**
     * ある時点の価格と、そこへ動いたときの向き。
     *
     * <p>向きは「動こうとした向き」で持つ。上限に張り付いて動けなかったときも上げと数えるので、
     * 3回続けば次は必ず下がり、値段が上限や下限に止まり続けることはない。
     *
     * @param way 上げは 1、下げは -1、据え置きは 0
     */
    public record Mark(double price, int way) {}

    /**
     * 次の価格。
     *
     * @param base 初期値
     * @param marks これまでの価格。先頭が初期値、末尾が今の価格
     * @param recent 直近の集計。末尾が今回
     * @param cycle 今回が何サイクル目か（1から）
     */
    public static Mark next(double base, List<Mark> marks, List<Tally> recent, int cycle) {
        double now = marks.get(marks.size() - 1).price();
        double want;
        if (cycle % MEDIAN_LONG == 0) {
            want = median(tail(marks, MEDIAN_LONG));
        } else if (cycle % MEDIAN_SHORT == 0) {
            want = median(tail(marks, MEDIAN_SHORT));
        } else {
            int steps = pressure(recent, cycle);
            int run = streak(marks);
            if (run >= STREAK) {
                steps = Math.min(steps, -1);
            } else if (run <= -STREAK) {
                steps = Math.max(steps, 1);
            }
            want = now * Math.pow(STEP, steps);
        }
        double low = base * FLOOR;
        double high = base * CEILING;
        for (Mark mark : tail(marks, BAND_CYCLES - 1)) {
            low = Math.max(low, mark.price() / BAND);
            high = Math.min(high, mark.price() * BAND);
        }
        int way = Math.abs(want - now) < 1e-9 ? 0 : want > now ? 1 : -1;
        return new Mark(Math.max(low, Math.min(high, want)), way);
    }

    /** 同じ向きの値動きが何回続いているか。上げは正、下げは負。 */
    public static int streak(List<Mark> marks) {
        int run = 0;
        for (int i = marks.size() - 1; i > 0; i--) {
            int way = marks.get(i).way();
            if (way == 0 || run != 0 && Integer.signum(run) != way) {
                break;
            }
            run += way;
        }
        return run;
    }

    static double median(List<Mark> marks) {
        List<Double> sorted = new ArrayList<>();
        marks.forEach(mark -> sorted.add(mark.price()));
        Collections.sort(sorted);
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2;
    }

    static <T> List<T> tail(List<T> list, int count) {
        return list.subList(Math.max(0, list.size() - count), list.size());
    }
}
