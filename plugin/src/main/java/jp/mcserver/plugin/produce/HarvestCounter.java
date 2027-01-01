package jp.mcserver.plugin.produce;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import jp.mcserver.core.produce.Crop;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.CaveVinesPlant;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import com.destroystokyo.paper.event.block.BlockDestroyEvent;

/**
 * 収穫量（§14.5）。実った作物から出た品を数える。
 *
 * <p>人の手による収穫は、実際に落ちた品を数える。水流・ピストン・村人などによる収穫は、落ちた品を
 * 直接は受け取れないため、同じ戦利品表を引いた数で数える（個々の数は違っても、合計は一致していく）。
 * 育ち切っていない作物と、人が置いたスイカ・カボチャは収穫に数えない。
 */
final class HarvestCounter implements Listener {

    private final NamespacedKey placed;
    private final Predicate<World> counts;
    private final long[] pieces;

    HarvestCounter(JavaPlugin plugin, Predicate<World> counts, long[] pieces) {
        this.placed = new NamespacedKey(plugin, "placed_gourds");
        this.counts = counts;
        this.pieces = pieces;
    }

    // ------------------------------------------------------------ 人の手

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        Crop crop = ripe(event.getBlock(), event.getBlockState().getBlockData());
        if (crop != null) {
            add(crop, event.getItems().stream().map(Item::getItemStack).toList());
        }
        forget(event.getBlock(), event.getBlockState().getType());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPick(PlayerHarvestBlockEvent event) {
        Crop crop = ripe(event.getHarvestedBlock(), event.getHarvestedBlock().getBlockData());
        if (crop != null && event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            add(crop, event.getItemsHarvested());
        }
    }

    // ------------------------------------------------------------ 人の手によらない収穫

    /** 水に流された・支えを失った・村人が刈ったなど。 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDestroy(BlockDestroyEvent event) {
        if (event.willDrop()) {
            roll(event.getBlock());
        }
        forget(event.getBlock(), event.getBlock().getType());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPush(BlockPistonExtendEvent event) {
        for (Block block : event.getBlocks()) {
            roll(block);
            forget(block, block.getType());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent event) {
        roll(event.getBlock());
    }

    private void roll(Block block) {
        Crop crop = ripe(block, block.getBlockData());
        if (crop != null) {
            add(crop, block.getDrops());
        }
    }

    // ------------------------------------------------------------ 実っているか

    private Crop ripe(Block block, BlockData data) {
        if (!counts.test(block.getWorld())) {
            return null;
        }
        return switch (data.getMaterial()) {
            case WHEAT -> grown(data) ? Crop.WHEAT : null;
            case CARROTS -> grown(data) ? Crop.CARROT : null;
            case POTATOES -> grown(data) ? Crop.POTATO : null;
            case BEETROOTS -> grown(data) ? Crop.BEETROOT : null;
            case SWEET_BERRY_BUSH -> ((Ageable) data).getAge() >= 2 ? Crop.SWEET_BERRIES : null;
            case CAVE_VINES, CAVE_VINES_PLANT -> ((CaveVinesPlant) data).hasBerries() ? Crop.GLOW_BERRIES : null;
            case MELON -> isPlaced(block) ? null : Crop.MELON;
            case PUMPKIN -> isPlaced(block) ? null : Crop.PUMPKIN;
            case OAK_LEAVES, DARK_OAK_LEAVES -> Crop.APPLE;
            default -> null;
        };
    }

    private static boolean grown(BlockData data) {
        Ageable crop = (Ageable) data;
        return crop.getAge() >= crop.getMaximumAge();
    }

    private void add(Crop crop, Collection<ItemStack> items) {
        for (ItemStack item : items) {
            Crop.Share share = Crop.of(item.getType().name());
            if (share != null && share.crop() == crop) {
                pieces[crop.ordinal()] += (long) item.getAmount() * share.pieces();
            }
        }
    }

    // ------------------------------------------------------------ 人が置いたスイカとカボチャ

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (gourd(block.getType()) && counts.test(block.getWorld())) {
            List<Integer> marks = marks(block.getChunk());
            marks.add(key(block));
            save(block.getChunk(), marks);
        }
    }

    /** 印の残った場所に実がなったら、印を外す。 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGrow(BlockGrowEvent event) {
        forget(event.getBlock(), event.getNewState().getType());
    }

    private static boolean gourd(Material type) {
        return type == Material.MELON || type == Material.PUMPKIN;
    }

    private boolean isPlaced(Block block) {
        return marks(block.getChunk()).contains(key(block));
    }

    private void forget(Block block, Material type) {
        if (!gourd(type)) {
            return;
        }
        List<Integer> marks = marks(block.getChunk());
        if (marks.remove((Integer) key(block))) {
            save(block.getChunk(), marks);
        }
    }

    private List<Integer> marks(Chunk chunk) {
        int[] saved = chunk.getPersistentDataContainer().get(placed, PersistentDataType.INTEGER_ARRAY);
        List<Integer> marks = new ArrayList<>();
        for (int i = 0; saved != null && i < saved.length; i++) {
            marks.add(saved[i]);
        }
        return marks;
    }

    private void save(Chunk chunk, List<Integer> marks) {
        if (marks.isEmpty()) {
            chunk.getPersistentDataContainer().remove(placed);
        } else {
            chunk.getPersistentDataContainer().set(placed, PersistentDataType.INTEGER_ARRAY,
                    marks.stream().distinct().mapToInt(Integer::intValue).toArray());
        }
    }

    private static int key(Block block) {
        return block.getY() << 8 | (block.getZ() & 15) << 4 | block.getX() & 15;
    }
}
