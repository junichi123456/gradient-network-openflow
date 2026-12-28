package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleBinaryOperator;
import java.util.random.RandomGenerator;

/**
 * 狂王がせり上げる地形（`raid_species.md` §3「布陣」）。城壁と高台の、ブロックの並びと置き場所。
 *
 * <p>座標は戦場の中心のブロックからの相対である。{@code y} は床のすぐ上を 0 とする。
 */
public final class Bulwark {

    private Bulwark() {
    }

    /** 種類。 */
    public enum Kind {
        /** 矢と騎兵を止める壁。 */
        WALL,
        /** 地を走る波をかわす台。 */
        PLATFORM
    }

    /** ブロック1つ。 */
    public record Cube(int x, int y, int z) {
    }

    /**
     * 置き場所。
     *
     * @param x      中心のブロック
     * @param z      中心のブロック
     * @param alongX 城壁が x 方向へ伸びるか。高台では使わない
     */
    public record Site(Kind kind, int x, int z, boolean alongX) {
    }

    public static final int WALL_LENGTH = 7;
    public static final int WALL_HEIGHT = 3;
    public static final int PLATFORM_HEIGHT = 2;
    public static final double PLATFORM_RADIUS = 3.3;
    /** 登るための、高さ1の段の外周。 */
    public static final double STEP_RADIUS = 4.4;
    /** 崩れずに残る時間（tick）。 */
    public static final int LIFE_TICKS = 600;
    /** 光ってからせり上がり始めるまでと、せり上がりにかかる時間（tick）。 */
    public static final int WARNING_TICKS = 30;
    public static final int RISE_TICKS = 6;
    /** 王がここまで近づくと、城壁は自分から崩れる（ブロック）。 */
    public static final double KING_CLEARANCE = 2.6;

    /** 同時に立てておく城壁と高台の数。 */
    public static int wallLimit(String phase) {
        return MadKingDefinition.AUDIENCE.equals(phase) ? 2 : 3;
    }

    public static int platformLimit(String phase) {
        return MadKingDefinition.AUDIENCE.equals(phase) ? 0 : 2;
    }

    /** ブロックの並び。下から順に積む。 */
    public static List<Cube> cubes(Site site) {
        List<Cube> cubes = new ArrayList<>();
        if (site.kind() == Kind.WALL) {
            int half = WALL_LENGTH / 2;
            for (int y = 0; y < WALL_HEIGHT; y++) {
                for (int i = -half; i <= half; i++) {
                    cubes.add(new Cube(site.x() + (site.alongX() ? i : 0), y,
                            site.z() + (site.alongX() ? 0 : i)));
                }
            }
            return cubes;
        }
        int reach = (int) Math.ceil(STEP_RADIUS);
        for (int y = 0; y < PLATFORM_HEIGHT; y++) {
            double radius = y == PLATFORM_HEIGHT - 1 ? PLATFORM_RADIUS : STEP_RADIUS;
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (Math.hypot(dx, dz) <= radius) {
                        cubes.add(new Cube(site.x() + dx, y, site.z() + dz));
                    }
                }
            }
        }
        return cubes;
    }

    /** 置いてよい場所を探す回数。 */
    private static final int TRIES = 60;

    /**
     * 置き場所を選ぶ。
     *
     * <p>城壁は中心を向いて立つ（騎馬の列は中心を通って走るため、その行く手をふさぐ向きになる）。
     *
     * @param standing いま立っている地形
     * @param closed   奪われている・奪われる予告の出ている・失われた区画
     * @param crowd    その位置（中心からの相対）から、人や王までの最短距離
     * @param maxReach 中心からの距離の上限。使える床の広さに合わせる
     * @return 見つからなければ null
     */
    public static Site choose(Kind kind, List<Site> standing, Set<RoyalField.Cell> closed,
                              DoubleBinaryOperator crowd, double maxReach, RandomGenerator random) {
        double nearest = kind == Kind.WALL ? 10 : 12;
        double room = kind == Kind.WALL ? 3 : 5;
        for (int i = 0; i < TRIES; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = nearest + random.nextDouble()
                    * Math.max(0, maxReach - room - nearest);
            int x = (int) Math.round(Math.cos(angle) * distance);
            int z = (int) Math.round(Math.sin(angle) * distance);
            Site site = new Site(kind, x, z, Math.abs(z) >= Math.abs(x));
            if (standing.stream().anyMatch(other -> Math.hypot(other.x() - x, other.z() - z) < 10)
                    || crowd.applyAsDouble(x + 0.5, z + 0.5) < 3 || blocked(site, closed)) {
                continue;
            }
            return site;
        }
        return null;
    }

    /** 奪う区画の中か、その縁から2ブロック以内に掛かっているか。逃げ道をふさがないため。 */
    public static boolean blocked(Site site, Set<RoyalField.Cell> closed) {
        if (closed.isEmpty()) {
            return false;
        }
        for (Cube cube : cubes(site)) {
            if (cube.y() > 0) {
                break;
            }
            for (int dx = -2; dx <= 2; dx += 2) {
                for (int dz = -2; dz <= 2; dz += 2) {
                    var cell = RoyalField.cellAt(cube.x() + 0.5 + dx, cube.z() + 0.5 + dz);
                    if (cell != null && closed.contains(cell)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
