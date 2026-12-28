package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 狂王が呼び出す幻の軍勢（`raid_species.md` §3「覇権」）。
 *
 * <p><b>取り巻きではない（§12.3）。</b>幻の兵は攻撃の見た目であって敵ではなく、1回だけ動いて消え、
 * 殴れず、体力も持たない。ここは4種の寸法・時間・当たり判定の式だけを持つ。
 */
public final class PhantomArmy {

    private PhantomArmy() {
    }

    /** 4種の攻撃。 */
    public enum Kind {
        /** 足元に槍兵が並んで突き上げる。 */
        SPEARS("槍衾"),
        /** 帯へ斜めに矢が降る。城壁の陰には届かない。 */
        VOLLEY("斉射"),
        /** 騎兵が戦場を横切る。城壁で止まる。 */
        CAVALRY("騎馬の列"),
        /** 石が落ちる。城壁と高台を壊す。 */
        STONES("投石");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** 次の攻撃までの間隔（tick）。 */
    public static int interval(String phase) {
        return MadKingDefinition.AUDIENCE.equals(phase) ? 160
                : MadKingDefinition.SIEGE.equals(phase) ? 130 : 100;
    }

    /** 地形を作り変える間隔（tick）。 */
    public static int fieldInterval(String phase) {
        return MadKingDefinition.AUDIENCE.equals(phase) ? 400
                : MadKingDefinition.SIEGE.equals(phase) ? 360 : 300;
    }

    /**
     * 次の攻撃を選ぶ。同じものは続けない。
     *
     * @param warning   召し上げの予告中か。逃げる先をふさぐため、騎馬の列を出さない
     * @param structure 城壁か高台が立っているか。無ければ投石を出さない
     */
    public static Kind pick(Kind last, String phase, boolean warning, boolean structure,
                            RandomGenerator random) {
        List<Kind> options = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            boolean allowed = switch (kind) {
                case SPEARS, VOLLEY -> true;
                case CAVALRY -> !warning;
                case STONES -> structure && !MadKingDefinition.AUDIENCE.equals(phase);
            };
            if (allowed && kind != last) {
                options.add(kind);
                if (kind == Kind.CAVALRY) {
                    options.add(kind);   // 攻略の主な契機なので、ほかの倍の割合で出す
                }
            }
        }
        return options.get(random.nextInt(options.size()));
    }

    /** 役目を終えた槍兵と弓兵が、崩れて消えるまでの時間（tick）。当たり判定は無い。 */
    public static final int FADE_TICKS = 40;

    /** 足元の魔法陣が出ている時間（tick）。 */
    public static final int CIRCLE_TICKS = 40;

    /** 兵が足元の魔法陣から現れるか。第二形態から。 */
    public static boolean circled(String phase) {
        return !MadKingDefinition.AUDIENCE.equals(phase);
    }

    /** 消え始めてから {@code tick} 後の見た目。{@code stages} 段のうち何段目か（0 始まり）。 */
    public static int fadeStage(int tick, int stages) {
        return Math.max(0, Math.min(stages - 1, tick * stages / FADE_TICKS));
    }

    /** 槍衾の列・斉射の帯の数。 */
    public static int groups(int participants) {
        return participants >= 9 ? 3 : participants >= 5 ? 2 : 1;
    }

    /** ある点から見た、向き（単位ベクトル）に沿った距離と、横へ外れた距離。 */
    private static double[] local(double dx, double dz, double ux, double uz) {
        return new double[] {dx * ux + dz * uz, -dx * uz + dz * ux};
    }

    /** 槍衾。 */
    public static final class Spears {

        private Spears() {
        }

        public static final double DAMAGE = 30;
        public static final int WARNING_TICKS = 30;
        /** 突き上げた穂先が当たっている時間（tick）。 */
        public static final int ACTIVE_TICKS = 5;
        public static final int LINGER_TICKS = 10;
        public static final double WIDTH = 9;
        public static final double DEPTH = 3;
        public static final int SOLDIERS = 5;
        /** 穂先の高さ。高台の下から突く槍は台の上へ届かない。 */
        public static final double REACH_HEIGHT = 2.0;

        /**
         * 当たるか。
         *
         * @param dx 列の中心から見た相手の位置
         * @param ux 列の正面の向き（単位ベクトル）
         */
        public static boolean hits(double dx, double dz, double ux, double uz) {
            double[] at = local(dx, dz, ux, uz);
            return Math.abs(at[0]) <= DEPTH / 2 && Math.abs(at[1]) <= WIDTH / 2;
        }
    }

    /** 斉射。 */
    public static final class Volley {

        private Volley() {
        }

        public static final double DAMAGE = 14;
        public static final int WARNING_TICKS = 40;
        public static final int WAVES = 2;
        /** 1射目と2射目の間（tick）。無敵時間（10）より長くないと2射目が消える。 */
        public static final int WAVE_INTERVAL_TICKS = 12;
        public static final double WIDTH = 6;
        public static final double LENGTH = 24;
        /** 矢が降る角度（度）。 */
        public static final double ANGLE_DEGREES = 35;
        /** 矢が飛ぶ時間（tick）と、1射で見せる矢の数。 */
        public static final int FLIGHT_TICKS = 8;
        public static final int ARROWS = 12;

        public static boolean covers(double dx, double dz, double ux, double uz) {
            double[] at = local(dx, dz, ux, uz);
            return Math.abs(at[0]) <= LENGTH / 2 && Math.abs(at[1]) <= WIDTH / 2;
        }

        /** 高さ {@code height} の壁の陰になる距離（ブロック）。 */
        public static double shadow(double height) {
            return height / Math.tan(Math.toRadians(ANGLE_DEGREES));
        }
    }

    /** 騎馬の列。 */
    public static final class Cavalry {

        private Cavalry() {
        }

        public static final double DAMAGE = 38;
        public static final int WARNING_TICKS = 40;
        public static final double SPACING = 4;
        /** 1tickに進む距離（毎秒20ブロック）。 */
        public static final double BLOCKS_PER_TICK = 1.0;
        /** 脚の動き1コマの時間（tick）。4コマで1駆けする。 */
        public static final int FRAME_TICKS = 2;
        /** 馬の幅の半分と、体の長さの半分。 */
        public static final double HALF_WIDTH = 0.8;
        public static final double HALF_LENGTH = 1.3;
        public static final double HEIGHT = 2.6;
        /** 1回の列でこの数が城壁にぶつかると、王の弱点が開く。 */
        public static final int STAGGER_COUNT = 2;

        public static int riders(String phase) {
            return MadKingDefinition.COLLAPSE.equals(phase) ? 7 : 5;
        }

        /** {@code index} 番目の騎兵の、列の中央から横へのずれ。 */
        public static double offset(int index, int riders) {
            return (index - (riders - 1) / 2.0) * SPACING;
        }

        /**
         * 走る向き（度）。中心から見て狙った相手のいる方へ、戦場の反対の端から走る。
         * <b>どこに立つかで向きが決まる</b>ため、城壁へ誘い込める。
         *
         * @param fallback 相手が中央にいて向きが決まらないときの角度
         */
        public static double heading(double targetX, double targetZ, double fallback) {
            return Math.hypot(targetX, targetZ) < 2 ? fallback
                    : Math.toDegrees(Math.atan2(targetZ, targetX));
        }

        /** 走り切る距離。横へずれた列ほど、円の弦が短い。 */
        public static double run(double offset) {
            double half = RoyalField.OUTER_RADIUS;
            return 2 * Math.sqrt(Math.max(0, half * half - offset * offset));
        }

        /** 1tickぶん進んだ馬に触れるか。{@code dx}・{@code dz} は馬から見た相手の位置。 */
        public static boolean hits(double dx, double dz, double ux, double uz) {
            double[] at = local(dx, dz, ux, uz);
            return at[0] >= -HALF_LENGTH - BLOCKS_PER_TICK && at[0] <= HALF_LENGTH
                    && Math.abs(at[1]) <= HALF_WIDTH + 0.3;
        }
    }

    /** 投石。 */
    public static final class Stones {

        private Stones() {
        }

        public static final double DAMAGE = 35;
        public static final int WARNING_TICKS = 50;
        public static final double RADIUS = 3;
        /** 石が落ち始める高さ（床から）と、落ちる時間（tick）。会場の天井は 18 上にある。 */
        public static final double DROP_HEIGHT = 14;
        public static final int FALL_TICKS = 12;

        public static int count(int participants) {
            return 1 + (participants + 2) / 3;
        }
    }
}
