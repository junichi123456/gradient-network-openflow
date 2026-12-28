package jp.mcserver.core.raid;

import java.util.function.DoubleFunction;

/**
 * 巡礼路（`raid_species.md` §4「葬列」）。戦場の中心を原点とする、閉じた道である。
 *
 * <p>人を追わず、段階ごとに決まった道を同じ速さで歩く。
 */
public enum PilgrimRoute {

    /** 円。 */
    CIRCLE(t -> {
        double a = 2 * Math.PI * t;
        return new double[] {14 * Math.sin(a), 14 * Math.cos(a)};
    }),
    /** 8の字。 */
    EIGHT(t -> {
        double a = 2 * Math.PI * t;
        return new double[] {19 * Math.sin(a), 12 * Math.sin(2 * a)};
    }),
    /** 渦。外から中央へ寄り、また外へ戻る。 */
    SPIRAL(t -> {
        double a = 2 * Math.PI * 4 * t;
        double r = 13 + 9 * Math.cos(2 * Math.PI * t);
        return new double[] {r * Math.sin(a), r * Math.cos(a)};
    });

    private static final int SAMPLES = 1440;

    private final double[][] points = new double[SAMPLES + 1][];
    private final double[] along = new double[SAMPLES + 1];

    PilgrimRoute(DoubleFunction<double[]> curve) {
        for (int i = 0; i <= SAMPLES; i++) {
            points[i] = curve.apply((double) i / SAMPLES);
            along[i] = i == 0 ? 0 : along[i - 1]
                    + Math.hypot(points[i][0] - points[i - 1][0], points[i][1] - points[i - 1][1]);
        }
    }

    public static PilgrimRoute of(Litany.Movement movement) {
        return values()[movement.ordinal()];
    }

    /** 1周の長さ（ブロック）。 */
    public double length() {
        return along[SAMPLES];
    }

    /** 起点から {@code distance} ブロック進んだ点。 */
    public Procession.Step at(double distance) {
        double at = ((distance % length()) + length()) % length();
        int low = 0;
        int high = SAMPLES;
        while (high - low > 1) {
            int middle = (low + high) / 2;
            if (along[middle] <= at) {
                low = middle;
            } else {
                high = middle;
            }
        }
        double gap = along[high] - along[low];
        double t = (at - along[low]) / gap;
        double dx = (points[high][0] - points[low][0]) / gap;
        double dz = (points[high][1] - points[low][1]) / gap;
        return new Procession.Step(points[low][0] + dx * gap * t, points[low][1] + dz * gap * t, dx, dz);
    }

    /** その場所から最も近い、道の上の位置（起点からの長さ）。 */
    public double nearest(double x, double z) {
        int best = 0;
        for (int i = 1; i < SAMPLES; i++) {
            if (Math.hypot(points[i][0] - x, points[i][1] - z)
                    < Math.hypot(points[best][0] - x, points[best][1] - z) - 1e-9) {
                best = i;
            }
        }
        return along[best];
    }
}
