package jp.mcserver.plugin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import jp.mcserver.core.raid.MemoryScene;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

/**
 * 追憶の近衛が書き換える景色（`raid_species.md` §6「次元の移動」）。
 *
 * <p>{@link MemoryScene} の設計図を、会場の床の上へ<b>中心から外へ広がる順に</b>書く。元のブロックは
 * 初めて触ったときに控え、{@link #restore()} で必ず戻す。サーバーが途中で落ちて戻せなくても、
 * 次に個体を出すときの初期化（{@link ArenaField}）が最初の姿へ戻す。
 *
 * <p><b>会場の中でだけ使う。</b>ほかのワールドの地形は書き換えない。
 */
final class MemoryGround {

    /** 書き終えるまでの長さ（tick）。 */
    static final int SPREAD_TICKS = 16;

    /** ブロックの種類と状態の、読み取り済みの控え。 */
    private static final Map<String, BlockData> DATA = new HashMap<>();

    /** 置き換えた1マス。 */
    private record Change(MemoryScene.Cell cell, BlockData data, double distance) {
    }

    private final World world;
    private final int x;
    private final int y;
    private final int z;
    private final Map<MemoryScene.Cell, BlockData> originals = new HashMap<>();
    private final Set<MemoryScene.Cell> shown = new HashSet<>();
    private final Deque<Change> queue = new ArrayDeque<>();
    private final Set<UUID> skies = new HashSet<>();
    private MemoryScene scene;
    private int spreading;
    private int age;

    /** 5か所の設計図を裏で組み立てておく。最初の1か所を出すときに、サーバーを待たせない。 */
    static void prepare() {
        CompletableFuture.runAsync(() -> {
            for (MemoryScene scene : MemoryScene.values()) {
                scene.blocks();
            }
        });
    }

    /** @param center 会場の中心。足の下の面の高さを持つ */
    MemoryGround(Location center) {
        this.world = center.getWorld();
        this.x = center.getBlockX();
        this.y = (int) Math.round(center.getY()) - 1;
        this.z = center.getBlockZ();
    }

    /** 足の下の面の高さ。 */
    double floor() {
        return y + 1;
    }

    /** 景色を移す。書き込みは {@link #tick()} で少しずつ進む。 */
    void show(MemoryScene next) {
        scene = next;
        age = 0;
        spreading = 0;
        Map<MemoryScene.Cell, String> wanted = next.blocks();
        List<Change> changes = new ArrayList<>();
        wanted.forEach((cell, block) -> changes.add(change(cell, data(block))));
        for (MemoryScene.Cell cell : shown) {
            // 書き終える前に次の場所へ移ると、まだ手を付けていないマスが残る。元のままなので戻さなくてよい
            if (!wanted.containsKey(cell) && originals.containsKey(cell)) {
                changes.add(change(cell, originals.get(cell)));
            }
        }
        // まだ書き終えていなかった分は、新しい景色の分で置き換わる
        queue.clear();
        shown.clear();
        shown.addAll(wanted.keySet());
        changes.sort(Comparator.comparingDouble(Change::distance));
        queue.addAll(changes);
    }

    private static Change change(MemoryScene.Cell cell, BlockData data) {
        return new Change(cell, data, Math.hypot(cell.x(), cell.z()));
    }

    private static BlockData data(String block) {
        return DATA.computeIfAbsent(block, any -> Bukkit.createBlockData("minecraft:" + any));
    }

    /** 広がりを1tick進め、空の色と、壁に埋まった人の世話をする。 */
    void tick() {
        if (scene == null) {
            return;
        }
        age++;
        if (!queue.isEmpty()) {
            spreading++;
            // 外ほど広いので、面積がそろうように広げる
            double reach = MemoryScene.REACH * Math.sqrt((double) spreading / SPREAD_TICKS) + 0.5;
            while (!queue.isEmpty() && (queue.peek().distance() <= reach || spreading >= SPREAD_TICKS)) {
                write(queue.poll());
            }
        }
        if (age % 4 == 1) {
            people();
        }
    }

    private void write(Change change) {
        Block block = at(change.cell());
        BlockData now = block.getBlockData();
        originals.putIfAbsent(change.cell(), now);
        if (!now.equals(change.data())) {
            block.setBlockData(change.data(), false);
        }
    }

    private Block at(MemoryScene.Cell cell) {
        return world.getBlockAt(x + cell.x(), y + cell.y(), z + cell.z());
    }

    private void people() {
        for (Player player : world.getPlayers()) {
            Location at = player.getLocation();
            if (RaidArena.distanceFromCenter(at) >= RaidArena.WALL_RADIUS) {
                continue;
            }
            if (skies.add(player.getUniqueId()) || player.getPlayerTime() != scene.time()) {
                player.setPlayerTime(scene.time(), false);
            }
            if (player.getGameMode() != GameMode.SPECTATOR && !player.isDead()) {
                keepInside(player, at);
            }
        }
    }

    /** 景色の外に残された人と、家具や壁に埋まった人を、内側の空いた場所へ移す。 */
    private void keepInside(Player player, Location at) {
        double half = scene.half() + 0.5;
        double dx = at.getX() - x - 0.5;
        double dz = at.getZ() - z - 0.5;
        boolean outside = Math.abs(dx) > half || Math.abs(dz) > half;
        if (!outside && at.getY() >= floor() - 0.1 && !stuck(at)) {
            return;
        }
        double shrink = Math.min(1, (half - 1) / Math.max(1, Math.max(Math.abs(dx), Math.abs(dz))));
        for (double k = shrink; k > 0; k -= 0.06) {
            Location to = new Location(world, x + 0.5 + dx * k, floor(), z + 0.5 + dz * k, at.getYaw(), at.getPitch());
            if (!stuck(to)) {
                player.setFallDistance(0);
                AttireWearer.move(player, to);
                return;
            }
        }
        player.setFallDistance(0);
        AttireWearer.move(player, new Location(world, x + 0.5, floor(), z + 2.5, at.getYaw(), at.getPitch()));
    }

    /** 足元か頭が、ふさがっているか。 */
    private static boolean stuck(Location at) {
        Block feet = at.clone().add(0, 0.1, 0).getBlock();
        Block head = at.clone().add(0, 1.5, 0).getBlock();
        return head.getType().isOccluding() || feet.getType().isOccluding();
    }

    /** 個体が居てよい範囲へ収めた位置。 */
    Location inside(Location at, double margin) {
        if (scene == null) {
            return at;
        }
        double half = scene.half() - margin;
        Location kept = at.clone();
        kept.setX(x + 0.5 + Math.clamp(at.getX() - x - 0.5, -half, half));
        kept.setZ(z + 0.5 + Math.clamp(at.getZ() - z - 0.5, -half, half));
        return kept;
    }

    /** 元の会場へ戻す。個体を倒したとき・下げたときに呼ぶ。 */
    void restore() {
        queue.clear();
        shown.clear();
        scene = null;
        originals.forEach((cell, data) -> {
            Block block = at(cell);
            if (!block.getBlockData().equals(data)) {
                block.setBlockData(data, false);
            }
        });
        originals.clear();
        for (UUID id : skies) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                player.resetPlayerTime();
            }
        }
        skies.clear();
    }
}
