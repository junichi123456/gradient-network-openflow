package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * 覇権の狂王の戦場（`raid_species.md` §3「布陣」）。
 *
 * <p>半径30の円を13の区画に分ける。中央の円（半径8）、内側の輪（8〜19）を6等分、
 * 外側の輪（19〜30）を6等分したものである。座標はすべて<b>戦場の中心からの相対</b>で受け取る。
 *
 * <p>「召し上げ」で奪う区画の選び方もここが持つ。<b>中央は決して奪わず、隣り合う区画を同時に
 * 奪わず、残った足場は必ず地続きになる。</b>
 */
public final class RoyalField {

    private RoyalField() {
    }

    /** 中央の円の半径。 */
    public static final double CENTER_RADIUS = 8;
    /** 内側の輪の外周。第三形態で使えるのはここまでである。 */
    public static final double INNER_RADIUS = 19;
    /** 外側の輪の外周（＝戦場の半径）。 */
    public static final double OUTER_RADIUS = Stage.DEFAULT_RADIUS;
    /** 輪を分ける数。 */
    public static final int SECTORS = 6;

    /** 召し上げの予告と、奪われている時間（tick）。 */
    public static final int WARNING_TICKS = 60;
    public static final int TAKEN_TICKS = 200;
    /** 奪われた床に乗っているあいだ、この間隔（tick）ごとに受けるダメージ。防具では減らない。 */
    public static final int BURN_INTERVAL_TICKS = 20;
    public static final double BURN_DAMAGE = 3;
    /** 床からこの高さより上にいれば、奪われた床に触れていない（高台は浮き島として残る）。 */
    public static final double BURN_HEIGHT = 1.6;

    /** 区画。 */
    public enum Cell {
        CENTER(0, 0),
        INNER_0(1, 0), INNER_1(1, 1), INNER_2(1, 2), INNER_3(1, 3), INNER_4(1, 4), INNER_5(1, 5),
        OUTER_0(2, 0), OUTER_1(2, 1), OUTER_2(2, 2), OUTER_3(2, 3), OUTER_4(2, 4), OUTER_5(2, 5);

        private final int ring;
        private final int sector;

        Cell(int ring, int sector) {
            this.ring = ring;
            this.sector = sector;
        }

        public boolean outer() {
            return ring == 2;
        }

        /** 地続きか（自分自身は含まない）。角だけで接する区画は含めない。 */
        public boolean touches(Cell other) {
            if (other == this) {
                return false;
            }
            if (this == CENTER || other == CENTER) {
                return ring + other.ring == 1;
            }
            if (ring == other.ring) {
                int apart = Math.floorMod(sector - other.sector, SECTORS);
                return apart == 1 || apart == SECTORS - 1;
            }
            return sector == other.sector;
        }

        private static Cell of(int ring, int sector) {
            return values()[1 + (ring - 1) * SECTORS + sector];
        }
    }

    /** その位置の区画。戦場の外なら null。 */
    public static Cell cellAt(double dx, double dz) {
        double radius = Math.hypot(dx, dz);
        if (radius <= CENTER_RADIUS) {
            return Cell.CENTER;
        }
        if (radius > OUTER_RADIUS) {
            return null;
        }
        double degrees = Math.toDegrees(Math.atan2(dz, dx));
        int sector = Math.floorMod((int) Math.floor(degrees / (360.0 / SECTORS)), SECTORS);
        return Cell.of(radius <= INNER_RADIUS ? 1 : 2, sector);
    }

    /** 外側の輪のすべて。 */
    public static Set<Cell> outerRing() {
        Set<Cell> cells = EnumSet.noneOf(Cell.class);
        for (Cell cell : Cell.values()) {
            if (cell.outer()) {
                cells.add(cell);
            }
        }
        return cells;
    }

    /** 段階ごとに同時に奪う区画の数。激昂中は1つ増える。 */
    public static int takenCount(String phase, boolean enraged) {
        int normal = MadKingDefinition.SIEGE.equals(phase) ? 3
                : MadKingDefinition.COLLAPSE.equals(phase) ? 2 : 0;
        return normal == 0 ? 0 : normal + (enraged ? 1 : 0);
    }

    /** その区画を奪ってよいか。中央を含まず、隣り合わず、残った足場が地続きである。 */
    public static boolean fair(Collection<Cell> taken, Collection<Cell> lost) {
        for (Cell a : taken) {
            if (a == Cell.CENTER || lost.contains(a)) {
                return false;
            }
            for (Cell b : taken) {
                if (a.touches(b)) {
                    return false;
                }
            }
        }
        Set<Cell> safe = EnumSet.allOf(Cell.class);
        safe.removeAll(taken);
        safe.removeAll(lost);
        return connected(safe);
    }

    private static boolean connected(Set<Cell> safe) {
        List<Cell> open = new ArrayList<>(List.of(Cell.CENTER));
        Set<Cell> seen = new HashSet<>(open);
        while (!open.isEmpty()) {
            Cell at = open.remove(open.size() - 1);
            for (Cell next : safe) {
                if (at.touches(next) && seen.add(next)) {
                    open.add(next);
                }
            }
        }
        return seen.containsAll(safe);
    }

    /** 選べる組み合わせのすべて。 */
    public static List<Set<Cell>> fairSelections(int count, Collection<Cell> lost) {
        List<Set<Cell>> found = new ArrayList<>();
        extend(found, EnumSet.noneOf(Cell.class), 1, count, lost);
        return found;
    }

    private static void extend(List<Set<Cell>> found, Set<Cell> chosen, int from, int count,
                               Collection<Cell> lost) {
        if (chosen.size() == count) {
            if (fair(chosen, lost)) {
                found.add(EnumSet.copyOf(chosen));
            }
            return;
        }
        for (int i = from; i < Cell.values().length; i++) {
            Set<Cell> more = chosen.isEmpty() ? EnumSet.noneOf(Cell.class) : EnumSet.copyOf(chosen);
            more.add(Cell.values()[i]);
            extend(found, more, i + 1, count, lost);
        }
    }

    /**
     * 奪う区画を選ぶ。
     *
     * @param occupied 人が立っている区画。これを多く含む組み合わせを選ぶ
     *                 （誰もいない床を奪っても何も起きないため）
     * @return 選べる組み合わせが無ければ空
     */
    public static Set<Cell> choose(int count, Collection<Cell> lost, Collection<Cell> occupied,
                                   RandomGenerator random) {
        List<Set<Cell>> options = count <= 0 ? List.of() : fairSelections(count, lost);
        if (options.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Cell> best = null;
        long hits = -1;
        // 毎回必ず足元を奪うと読み切れてしまうため、3つ引いた中でいちばん多く含むものにする
        for (int i = 0; i < 3; i++) {
            Set<Cell> option = options.get(random.nextInt(options.size()));
            long touched = occupied.stream().filter(option::contains).count();
            if (touched > hits) {
                hits = touched;
                best = option;
            }
        }
        return best;
    }

    /**
     * 床に重ねる板1枚。x 方向に {@code width}、z 方向に {@code length} の長方形である。
     *
     * @param x 西端
     * @param z 北端
     */
    public record Strip(double x, double z, double width, double length) {
    }

    /** 区画を覆う板の並び。区画の境目がブロックの並びに沿うよう、列ごとに切る。 */
    public static List<Strip> strips(Cell cell, int width) {
        List<Strip> strips = new ArrayList<>();
        int edge = (int) OUTER_RADIUS;
        for (int x = -edge; x < edge; x += width) {
            int from = Integer.MIN_VALUE;
            for (int z = -edge; z <= edge; z++) {
                boolean inside = z < edge && cellAt(x + width / 2.0, z + 0.5) == cell;
                if (inside && from == Integer.MIN_VALUE) {
                    from = z;
                } else if (!inside && from != Integer.MIN_VALUE) {
                    strips.add(new Strip(x, from, width, z - from));
                    from = Integer.MIN_VALUE;
                }
            }
        }
        return strips;
    }

    /**
     * 遷都の進行（tick）。王笏を突くと古い地形が崩れて高台が4つせり上がり、
     * 登る時間を置いてから、中央から端まで波が広がる。
     */
    public static final class Relocation {

        private Relocation() {
        }

        /** 王が中央へ戻り切る。 */
        public static final int GATHER_TICKS = 22;
        /** 王笏を突く。 */
        public static final int STRIKE_TICK = 30;
        /** 高台がせり上がってから波が出るまで。 */
        public static final int CLIMB_TICKS = 70;
        public static final int WAVE_TICK = STRIKE_TICK + Bulwark.RISE_TICKS + CLIMB_TICKS;
        public static final double WAVE_DAMAGE = 40;
        /** 波が端へ届く。 */
        public static final int ARRIVAL_TICK = WAVE_TICK
                + (int) Math.ceil(OUTER_RADIUS / (MadKingDefinition.WAVE_SPEED / 20));
        public static final int END_TICK = ARRIVAL_TICK + 10;
        /** 第三形態で、外側の輪が失われるまでの予告。 */
        public static final int LOSS_WARNING_TICKS = 80;

        /** 高台を立てる中心からの距離と数。 */
        public static final double PLATFORM_DISTANCE = 15;
        public static final int PLATFORMS = 4;

        /** {@code index} 番目の高台の位置（中心からの相対、x・z）。 */
        public static double[] platform(int index, double startDegrees) {
            double angle = Math.toRadians(startDegrees + 360.0 * index / PLATFORMS);
            return new double[] {Math.cos(angle) * PLATFORM_DISTANCE,
                    Math.sin(angle) * PLATFORM_DISTANCE};
        }
    }

    /** 地を走る波の、経過 tick 時点での半径。 */
    public static double waveRadius(int ticksSince) {
        return Math.max(0, ticksSince) * MadKingDefinition.WAVE_SPEED / 20;
    }

    /** 波が届く高さか。足元が波より低いときだけ当たる（跳んでも 1.25 なので越えられない）。 */
    public static boolean waveReaches(double feetAboveFloor) {
        return feetAboveFloor < MadKingDefinition.WAVE_HEIGHT;
    }
}
