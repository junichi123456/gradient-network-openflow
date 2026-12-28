package jp.mcserver.core.raid;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 * 不帰の巡礼者に従う葬列（`raid_species.md` §4）。
 *
 * <p>亡者は、巡礼者の<b>歩いた跡をそのままたどる</b>。跡（{@link Trail}）を覚えておき、
 * 1体ごとに決まった長さだけ後ろの点へ置く。体は動かない。
 */
public final class Procession {

    private Procession() {
    }

    /** 前の者との間隔（ブロック）。 */
    public static final double SPACING = 1.7;
    /** 巡礼者と、先頭の亡者との間隔（ブロック）。 */
    public static final double LEAD = 2.0;

    /** 段階ごとの、もとの人数。長さはおよそ 8 / 14 / 20 ブロックになる。 */
    public static int size(Litany.Movement movement) {
        return switch (movement) {
            case DISTANT -> 5;
            case PROCESSION -> 8;
            case NO_RETURN -> 12;
        };
    }

    /** 先頭から {@code index} 番めの亡者が、巡礼者の何ブロック後ろにいるか。 */
    public static double behind(int index) {
        return LEAD + SPACING * index;
    }

    /** 触れたときのダメージと、次に当たるまでの間（tick）。 */
    public static final double TOUCH_DAMAGE = 30;
    public static final int TOUCH_INTERVAL = 20;
    /** 列の太さ（中心から、ブロック）。 */
    public static final double TOUCH_RADIUS = 0.7;
    /** 列の高さ（ブロック）。跳び越えられない。 */
    public static final double TOUCH_HEIGHT = 2.0;

    /** 影を送れる幅。拍の前後それぞれ何tickか。 */
    public static final int SEND_WINDOW = 4;
    /** 1人送ってから、次の者を送れるようになるまで（tick）。列がひと息に消えないようにする。 */
    public static final int SEND_INTERVAL = 3 * Toll.BEAT_TICKS;
    /** 返しが1回終わるごとに、列へ戻る人数。もとの人数を超えない。 */
    public static final int RETURNING = 2;
    /** これだけ送ると弱点が開く。 */
    public static final int SENDS_TO_EXPOSE = 3;

    /** 送れる瞬間か。 */
    public static boolean onBeat(int sinceBeat, int pingMillis) {
        return sinceBeat <= SEND_WINDOW + Toll.windowAfter(pingMillis) - Toll.WINDOW
                || sinceBeat >= Toll.BEAT_TICKS - SEND_WINDOW;
    }

    /** 葬列の亡者。並ぶ順でもある。1体が1つのモデルで、体は動かない。 */
    public enum Shade {
        MONK(5101, "monk"), VEILED(5102, "veiled"), WARRIOR(5103, "warrior"), UNBOUND(5104, "unbound"),
        ELDER(5105, "elder"), CHILD(5106, "child"), MAIDEN(5107, "maiden"), NOBLE(5108, "noble"),
        TRAVELLER(5109, "traveller"), BANDAGED(5110, "bandaged");

        /** 消えていく絵の枚数。 */
        public static final int FADES = 2;

        private final int model;
        private final String file;

        Shade(int model, String file) {
            this.model = model;
            this.file = file;
        }

        public int model() {
            return model;
        }

        public String file() {
            return file;
        }

        /** 送られて消えていくときの見た目。早い順。 */
        public List<Integer> fades() {
            return List.of(model + 20, model + 40);
        }

        /** 加わった順で {@code index} 番めの亡者。 */
        public static Shade at(int index) {
            return values()[Math.floorMod(index, values().length)];
        }
    }

    /** 床の上の1点と、そこでの進む向き（長さ1）。 */
    public record Step(double x, double z, double dx, double dz) {
    }

    /** 歩いた跡。新しい点を足すと、必要な長さより古い点は忘れる。 */
    public static final class Trail {

        private final Deque<double[]> points = new ArrayDeque<>();
        private final double length;

        public Trail(double length) {
            this.length = length;
        }

        /** いまの場所を足す。 */
        public void push(double x, double z) {
            double[] last = points.peekFirst();
            if (last != null && Math.hypot(x - last[0], z - last[1]) < 1e-4) {
                return;
            }
            points.addFirst(new double[] {x, z});
            double sum = 0;
            int keep = 1;
            double[] before = null;
            for (double[] at : points) {
                if (before != null) {
                    keep++;
                    sum += Math.hypot(at[0] - before[0], at[1] - before[1]);
                    if (sum > length) {
                        break;
                    }
                }
                before = at;
            }
            while (points.size() > keep) {
                points.removeLast();
            }
        }

        public void clear() {
            points.clear();
        }

        /** いまの場所から {@code back} ブロック戻った点。跡が足りなければ、いちばん古い点とする。 */
        public Step back(double back) {
            Iterator<double[]> all = points.iterator();
            if (!all.hasNext()) {
                throw new IllegalStateException("まだ歩いていない");
            }
            double[] ahead = all.next();
            double dx = 0;
            double dz = 1;
            double left = back;
            while (all.hasNext()) {
                double[] behind = all.next();
                double gap = Math.hypot(ahead[0] - behind[0], ahead[1] - behind[1]);
                dx = (ahead[0] - behind[0]) / gap;
                dz = (ahead[1] - behind[1]) / gap;
                if (gap >= left) {
                    return new Step(ahead[0] - dx * left, ahead[1] - dz * left, dx, dz);
                }
                left -= gap;
                ahead = behind;
            }
            return new Step(ahead[0], ahead[1], dx, dz);
        }
    }

    /** 点から線分までの距離。 */
    public static double distance(double x, double z, Step a, Step b) {
        double dx = b.x() - a.x();
        double dz = b.z() - a.z();
        double square = dx * dx + dz * dz;
        double t = square < 1e-9 ? 0
                : Math.max(0, Math.min(1, ((x - a.x()) * dx + (z - a.z()) * dz) / square));
        return Math.hypot(x - a.x() - dx * t, z - a.z() - dz * t);
    }
}
