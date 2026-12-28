package jp.mcserver.plugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.plugin.Plugin;

/**
 * 狂王が一時的に置くブロックの台帳（`raid_species.md` §3「実装の前提」）。
 *
 * <p><b>空気だった場所にだけ置き、必ず元へ戻す。</b>置く前に台帳をファイルへ書くため、
 * サーバーが異常終了しても、次の起動時（そのワールドが読み込まれたとき）に戻せる。
 * 戻すのは<b>置いたものがそのまま残っている場所だけ</b>で、別のものに変わっていれば触らない。
 */
final class FieldBlocks implements Listener {

    private record Spot(String world, int x, int y, int z) {

        static Spot of(Block block) {
            return new Spot(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        }
    }

    private record Change(Material placed, Material before) {
    }

    private final Plugin plugin;
    private final Path file;
    private final Map<Spot, Change> changes = new LinkedHashMap<>();

    FieldBlocks(Plugin plugin) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve("raid_field_blocks.txt");
    }

    /** 起動時に、前回の戻し残しを片付ける。 */
    void recover() {
        load();
        int restored = 0;
        for (World world : plugin.getServer().getWorlds()) {
            restored += restore(world);
        }
        if (restored > 0) {
            plugin.getLogger().info("前回の戦場に残っていたブロックを " + restored + " 個片付けました");
        }
    }

    /**
     * 置く。空気でない場所は飛ばす。
     *
     * @return 実際に置いたブロック
     */
    List<Block> place(Map<Block, Material> wanted) {
        List<Block> free = new ArrayList<>();
        for (Map.Entry<Block, Material> entry : wanted.entrySet()) {
            Block block = entry.getKey();
            if (block.getType().isAir() && !changes.containsKey(Spot.of(block))) {
                changes.put(Spot.of(block), new Change(entry.getValue(), block.getType()));
                free.add(block);
            }
        }
        if (free.isEmpty()) {
            return free;
        }
        if (!save()) {
            // 台帳に残せないなら置かない。戻せなくなるためである
            free.forEach(block -> changes.remove(Spot.of(block)));
            return List.of();
        }
        free.forEach(block -> block.setType(wanted.get(block), false));
        return free;
    }

    /** 元へ戻す。 */
    void remove(Collection<Block> blocks) {
        for (Block block : blocks) {
            Change change = changes.remove(Spot.of(block));
            if (change != null) {
                undo(block, change);
            }
        }
        save();
    }

    /** すべて戻す。サーバーの停止時に呼ぶ。 */
    void restoreAll() {
        plugin.getServer().getWorlds().forEach(this::restore);
    }

    boolean placed(Block block) {
        return changes.containsKey(Spot.of(block));
    }

    private int restore(World world) {
        List<Spot> here = changes.keySet().stream()
                .filter(spot -> spot.world().equals(world.getName())).toList();
        int restored = 0;
        for (Spot spot : here) {
            if (undo(world.getBlockAt(spot.x(), spot.y(), spot.z()), changes.remove(spot))) {
                restored++;
            }
        }
        if (!here.isEmpty()) {
            save();
        }
        return restored;
    }

    private static boolean undo(Block block, Change change) {
        if (block.getType() != change.placed()) {
            return false;
        }
        block.setType(change.before(), false);
        return true;
    }

    // ------------------------------------------------------------ 台帳のファイル

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String[] at = line.split("\t");
                Material placed = at.length == 6 ? Material.getMaterial(at[4]) : null;
                Material before = at.length == 6 ? Material.getMaterial(at[5]) : null;
                if (placed != null && before != null) {
                    changes.put(new Spot(at[0], Integer.parseInt(at[1]), Integer.parseInt(at[2]),
                            Integer.parseInt(at[3])), new Change(placed, before));
                }
            }
        } catch (IOException | NumberFormatException failed) {
            plugin.getLogger().warning("戦場の台帳を読めませんでした: " + failed.getMessage());
        }
    }

    private boolean save() {
        try {
            if (changes.isEmpty()) {
                Files.deleteIfExists(file);
                return true;
            }
            Files.createDirectories(file.getParent());
            List<String> lines = new ArrayList<>();
            changes.forEach((spot, change) -> lines.add(String.join("\t", spot.world(),
                    String.valueOf(spot.x()), String.valueOf(spot.y()), String.valueOf(spot.z()),
                    change.placed().name(), change.before().name())));
            Path next = file.resolveSibling(file.getFileName() + ".new");
            Files.write(next, lines, StandardCharsets.UTF_8);
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException failed) {
            plugin.getLogger().warning("戦場の台帳を書けませんでした: " + failed.getMessage());
            return false;
        }
    }

    // ------------------------------------------------------------ 保護

    /** 後から読み込まれたワールド（会場など）の戻し残しを片付ける。 */
    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        restore(event.getWorld());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (placed(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::placed);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::placed);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::placed)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::placed)) {
            event.setCancelled(true);
        }
    }

    /** 置いたブロックの下で、草が土に変わらないようにする。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        if (placed(event.getBlock().getRelative(BlockFace.UP))) {
            event.setCancelled(true);
        }
    }

    /** エンダーマンなどが持ち去らないようにする。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChange(EntityChangeBlockEvent event) {
        if (placed(event.getBlock())) {
            event.setCancelled(true);
        }
    }
}
