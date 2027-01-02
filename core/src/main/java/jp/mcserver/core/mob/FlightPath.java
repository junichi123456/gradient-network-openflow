package jp.mcserver.core.mob;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import jp.mcserver.core.raid.Vec3;

/**
 * 番蜂の飛ぶ道筋。歩くモブの経路探索は地面しか見ないため、自前で持つ。
 *
 * <p>体は縦3マスを占める。まっすぐ飛べるならそのまま向かい、塞がれているときだけ
 * 探索（A*）で回り道を探す。調べるマスの数には上限があり、重くならない。
 */
public final class FlightPath {

    /** 体が通れるマスか。 */
    @FunctionalInterface
    public interface Space {
        boolean open(int x, int y, int z);
    }

    /** 1回の探索で調べるマスの上限。 */
    static final int BUDGET = 900;

    private static final double HALF = GuardBee.WIDTH / 2;

    /** マスの中での足元の高さ。体が4マスめに掛からない。 */
    static final double FOOT = 0.2;

    private record Cell(int x, int y, int z) {
        double to(Cell other) {
            return Math.sqrt(Math.pow(x - other.x, 2) + Math.pow(y - other.y, 2)
                    + Math.pow(z - other.z, 2));
        }

        Vec3 middle() {
            return new Vec3(x + 0.5, y + FOOT, z + 0.5);
        }
    }

    private record Step(Cell cell, double cost) {
    }

    private FlightPath() {
    }

    /** 足元が {@code at} のとき、体がどのマスにも埋まらないか。 */
    public static boolean fits(Space space, Vec3 at) {
        int top = (int) Math.floor(at.y() + GuardBee.HEIGHT - 1e-6);
        for (int x = floor(at.x() - HALF); x <= floor(at.x() + HALF - 1e-6); x++) {
            for (int z = floor(at.z() - HALF); z <= floor(at.z() + HALF - 1e-6); z++) {
                for (int y = floor(at.y()); y <= top; y++) {
                    if (!space.open(x, y, z)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** まっすぐ飛べるか。 */
    public static boolean clear(Space space, Vec3 from, Vec3 to) {
        Vec3 way = to.minus(from);
        int steps = Math.max(1, (int) Math.ceil(way.length() / 0.4));
        for (int i = 1; i <= steps; i++) {
            if (!fits(space, from.plus(way.times((double) i / steps)))) {
                return false;
            }
        }
        return true;
    }

    /**
     * {@code to} へ向かう道筋。
     *
     * @return 順に通る点。まっすぐ行けるなら {@code to} だけ。届かないときは、一番近づける所まで。
     *         1歩も近づけなければ空
     */
    public static List<Vec3> find(Space space, Vec3 from, Vec3 to) {
        if (clear(space, from, to)) {
            return List.of(to);
        }
        Cell start = cell(from);
        Cell goal = cell(to);
        Map<Cell, Double> best = new HashMap<>();
        Map<Cell, Cell> origin = new HashMap<>();
        PriorityQueue<Step> queue = new PriorityQueue<>(Comparator.comparingDouble(Step::cost));
        best.put(start, 0.0);
        queue.add(new Step(start, start.to(goal)));
        Cell nearest = start;
        int looked = 0;
        while (!queue.isEmpty() && looked++ < BUDGET) {
            Cell here = queue.poll().cell();
            if (here.to(goal) < nearest.to(goal)) {
                nearest = here;
            }
            if (here.equals(goal)) {
                break;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int moved = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                        if (moved == 0 || moved == 3 || !passable(space, here, dx, dy, dz)) {
                            continue;
                        }
                        Cell next = new Cell(here.x + dx, here.y + dy, here.z + dz);
                        double cost = best.get(here) + Math.sqrt(moved);
                        if (cost < best.getOrDefault(next, Double.MAX_VALUE) - 1e-9) {
                            best.put(next, cost);
                            origin.put(next, here);
                            queue.add(new Step(next, cost + next.to(goal)));
                        }
                    }
                }
            }
        }
        Deque<Vec3> path = new ArrayDeque<>();
        for (Cell at = nearest; !at.equals(start); at = origin.get(at)) {
            path.addFirst(at.middle());
        }
        return new ArrayList<>(path);
    }

    /** 斜めに動くときは、角に引っ掛からないよう、途中のマスも空いていることを求める。 */
    private static boolean passable(Space space, Cell from, int dx, int dy, int dz) {
        if (!column(space, from.x + dx, from.y + dy, from.z + dz)) {
            return false;
        }
        if (dx != 0 && dz != 0) {
            return column(space, from.x + dx, from.y, from.z) && column(space, from.x, from.y, from.z + dz);
        }
        if (dy != 0 && (dx != 0 || dz != 0)) {
            return column(space, from.x, from.y + dy, from.z) && column(space, from.x + dx, from.y, from.z + dz);
        }
        return true;
    }

    private static boolean column(Space space, int x, int y, int z) {
        return space.open(x, y, z) && space.open(x, y + 1, z) && space.open(x, y + 2, z);
    }

    private static Cell cell(Vec3 at) {
        return new Cell(floor(at.x()), floor(at.y()), floor(at.z()));
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    /** いまの速さを、望む向きと速さへ少しだけ近づける。 */
    public static Vec3 steer(Vec3 velocity, Vec3 from, Vec3 to, double speed) {
        Vec3 way = to.minus(from);
        double distance = way.length();
        // 着く手前で緩め、行き過ぎて揺れないようにする
        Vec3 wanted = distance < 0.05 ? Vec3.ZERO
                : way.times(Math.min(speed, distance * 0.2) / distance);
        Vec3 change = wanted.minus(velocity);
        double size = change.length();
        return size <= GuardBee.ACCELERATION ? wanted
                : velocity.plus(change.times(GuardBee.ACCELERATION / size));
    }
}
