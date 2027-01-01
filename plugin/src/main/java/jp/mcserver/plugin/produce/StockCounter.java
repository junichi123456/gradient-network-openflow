package jp.mcserver.plugin.produce;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import jp.mcserver.core.produce.Crop;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.BlockInventoryHolder;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.loot.Lootable;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * 世界じゅうの貯蔵量（§14.5）。
 *
 * <p>読み込まれていない場所の中身は変わらない。そこで、チャンクが閉じる時とプレイヤーが抜ける時に
 * 中身を数えて覚えておき、集計のときは開いている場所だけを数え直す。閉じた場所を開き直すことはない。
 */
final class StockCounter implements Listener {

    /** 集計で1tickに使ってよい時間。 */
    private static final long BUDGET_NANOS = 2_000_000;

    private final JavaPlugin plugin;
    private final Set<String> skipped;
    /** 場所ごとの数。チャンクは {@code 世界:x:z:b}（置いた容器）と {@code :e}（乗り物や動物の荷）。 */
    private final Map<String, long[]> stock;
    private final Set<String> changed = new HashSet<>();

    StockCounter(JavaPlugin plugin, Set<String> skipped, Map<String, long[]> stock) {
        this.plugin = plugin;
        this.skipped = skipped;
        this.stock = stock;
    }

    boolean counts(World world) {
        return !skipped.contains(world.getName());
    }

    Map<String, long[]> stock() {
        return stock;
    }

    /** 前に保存してから変わった場所。呼ぶと空になる。 */
    Set<String> takeChanged() {
        Set<String> taken = new HashSet<>(changed);
        changed.clear();
        return taken;
    }

    /** 保存できなかったときに戻す。 */
    void putBack(Set<String> places) {
        changed.addAll(places);
    }

    // ------------------------------------------------------------ 覚える

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        if (counts(event.getWorld())) {
            blocks(event.getChunk());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        if (counts(event.getWorld())) {
            entities(event.getChunk(), event.getEntities());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        player(event.getPlayer());
    }

    /** いま開いている場所をすべて数え直し、終わったら {@code then} を呼ぶ。数tickに分ける。 */
    void recount(Runnable then) {
        Deque<Chunk> waiting = open();
        new BukkitRunnable() {
            @Override
            public void run() {
                long end = System.nanoTime() + BUDGET_NANOS;
                while (!waiting.isEmpty()) {
                    Chunk chunk = waiting.poll();
                    // 待つ間に閉じたチャンクは、閉じた時に数えてある
                    if (chunk.getWorld().isChunkLoaded(chunk.getX(), chunk.getZ())) {
                        chunk(chunk);
                    }
                    if (System.nanoTime() > end) {
                        return;
                    }
                }
                cancel();
                Bukkit.getOnlinePlayers().forEach(StockCounter.this::player);
                then.run();
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    /** 停止の直前に、開いている場所を一度に数える。 */
    void recountNow() {
        open().forEach(this::chunk);
        Bukkit.getOnlinePlayers().forEach(this::player);
    }

    private Deque<Chunk> open() {
        Deque<Chunk> found = new ArrayDeque<>();
        for (World world : Bukkit.getWorlds()) {
            if (counts(world)) {
                found.addAll(Arrays.asList(world.getLoadedChunks()));
            }
        }
        return found;
    }

    private void chunk(Chunk chunk) {
        blocks(chunk);
        if (chunk.isEntitiesLoaded()) {
            entities(chunk, Arrays.asList(chunk.getEntities()));
        }
    }

    private void blocks(Chunk chunk) {
        long[] counts = empty();
        for (BlockState state : chunk.getTileEntities(false)) {
            // まだ開けられていない宝箱は、覗くと中身が決まってしまうので触らない
            if (!(state instanceof BlockInventoryHolder holder) || state instanceof Lootable loot && loot.hasLootTable()) {
                continue;
            }
            add(counts, state instanceof Chest chest ? chest.getBlockInventory() : holder.getInventory());
        }
        remember(place(chunk) + ":b", counts);
    }

    private void entities(Chunk chunk, Collection<Entity> entities) {
        long[] counts = empty();
        for (Entity entity : entities) {
            if (entity instanceof Player || !(entity instanceof InventoryHolder holder)
                    || entity instanceof Lootable loot && loot.hasLootTable() && !(entity instanceof org.bukkit.entity.Mob)) {
                continue;
            }
            add(counts, holder.getInventory());
        }
        remember(place(chunk) + ":e", counts);
    }

    private void player(Player player) {
        long[] counts = empty();
        // 創造モードの手持ちは、いくらでも出せるので数えない
        if (player.getGameMode() != GameMode.CREATIVE) {
            add(counts, player.getInventory());
            add(counts, player.getEnderChest());
        }
        remember("player:" + player.getUniqueId(), counts);
    }

    private static String place(Chunk chunk) {
        return chunk.getWorld().getUID() + ":" + chunk.getX() + ":" + chunk.getZ();
    }

    private void remember(String place, long[] counts) {
        boolean none = Arrays.stream(counts).allMatch(count -> count == 0);
        long[] before = none ? stock.remove(place) : stock.put(place, counts);
        if (none ? before != null : !Arrays.equals(before, counts)) {
            changed.add(place);
        }
    }

    // ------------------------------------------------------------ 数える

    /** 世界全体の貯蔵量。作り直されて無くなった世界の分は含めない。 */
    long[] total() {
        Set<String> alive = new HashSet<>(Set.of("player"));
        for (World world : Bukkit.getWorlds()) {
            if (counts(world)) {
                alive.add(world.getUID().toString());
            }
        }
        long[] sum = empty();
        stock.forEach((place, counts) -> {
            if (alive.contains(place.substring(0, place.indexOf(':')))) {
                for (int i = 0; i < sum.length; i++) {
                    sum[i] += counts[i];
                }
            }
        });
        return sum;
    }

    static long[] empty() {
        return new long[Crop.values().length];
    }

    private static void add(long[] counts, Inventory inventory) {
        for (ItemStack item : inventory.getContents()) {
            add(counts, item);
        }
    }

    private static void add(long[] counts, ItemStack item) {
        if (item == null || item.isEmpty()) {
            return;
        }
        Crop.Share share = Crop.of(item.getType().name());
        if (share != null) {
            counts[share.crop().ordinal()] += (long) item.getAmount() * share.pieces();
        } else if (Tag.SHULKER_BOXES.isTagged(item.getType()) && item.hasItemMeta()) {
            if (item.getItemMeta() instanceof BlockStateMeta meta && meta.getBlockState() instanceof BlockInventoryHolder box) {
                add(counts, box.getInventory());
            }
        } else if (item.getType().name().endsWith("BUNDLE") && item.getItemMeta() instanceof BundleMeta bundle) {
            bundle.getItems().forEach(inner -> add(counts, inner));
        }
    }
}
