package jp.mcserver.plugin;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.DyedItemColor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import jp.mcserver.core.raid.Attire;
import jp.mcserver.core.raid.BodyYaw;
import jp.mcserver.core.raid.Vec3;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 外装の胸当てが連れてくる飾り（{@link Attire.Ornament}）を、着ている人の背に描く。
 *
 * <p>飾りは<b>表示だけの実体</b>（ItemDisplay）で、当たり判定を持たない。着ている人へ乗せるので、
 * 位置の遅れは出ない。体の向きは通信で届かないため、{@link BodyYaw} で組み立てて向きだけを送る。
 *
 * <p>防具立てとマネキンは動かないので、乗せずにその場へ置く。
 */
public final class AttireWearer implements Listener {

    /** 着替えを見に行く間隔（tick）。 */
    private static final int LOOK = 5;

    /** 防具立てを見に行く間隔（tick）。 */
    private static final int LOOK_STANDS = 20;

    /** 腕を振る長さ（tick）。 */
    private static final int SWING = 6;

    /** 視界をふさがなくなってから、本人に見せ直すまで（tick）。見回すあいだの点滅を防ぐ。 */
    private static final int TUCK = 20;

    /** 飾りの実体に付ける札。 */
    static final String MARK = "raid_attire";

    /**
     * 1人の体の向き。<b>着ていないあいだも追い続ける。</b>着た瞬間から数え始めると、
     * 首を回したまま着替えたときに、次に動くまで飾りが体とずれる。
     */
    private static final class Stance {
        private final BodyYaw body;
        private int swing;
        private float yaw;

        private Stance(Location at) {
            body = new BodyYaw(at.getYaw(), at.getX(), at.getZ());
        }
    }

    /** 1人ぶんの飾り。 */
    private static final class Worn {
        private Attire attire;
        private ItemStack chest;
        private final List<ItemDisplay> displays = new ArrayList<>();
        private double x;
        private double z;
        private double speed;
        private boolean crouch;
        /** 飾りごとの、本人に見せ直すまでの残り（tick）。0 なら見せている。 */
        private int[] tucked;
        private long next;
    }

    private final Plugin plugin;
    private final AttireForge forge;
    private final Map<UUID, Stance> stances = new HashMap<>();
    private final Map<UUID, Worn> players = new HashMap<>();
    private final Map<UUID, Worn> stands = new HashMap<>();
    private BukkitTask task;
    private long tick;

    AttireWearer(Plugin plugin, AttireForge forge) {
        this.plugin = plugin;
        this.forge = forge;
    }

    void enable() {
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    void disable() {
        if (task != null) {
            task.cancel();
        }
        players.values().forEach(AttireWearer::clear);
        stands.values().forEach(AttireWearer::clear);
        players.clear();
        stands.clear();
    }

    /**
     * 人を転送する。
     *
     * <p><b>何かを乗せたままでは、別の次元への転送が断られる。</b>先に飾りを外しておく。
     * 外装を着ていれば、着いた先で次のtickに付け直される。
     */
    public static boolean move(Player player, Location to) {
        for (Entity rider : player.getPassengers()) {
            if (rider.getScoreboardTags().contains(MARK)) {
                rider.remove();
            }
        }
        return player.teleport(to);
    }

    /** 飾りを外す。 */
    private void shed(Player player) {
        Worn worn = players.remove(player.getUniqueId());
        if (worn != null) {
            clear(worn);
        }
    }

    private static void clear(Worn worn) {
        worn.displays.forEach(Entity::remove);
        worn.displays.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        shed(event.getPlayer());
        stances.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        shed(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent event) {
        Stance stance = stances.get(event.getPlayer().getUniqueId());
        if (stance != null) {
            stance.swing = SWING;
        }
    }

    private void tick() {
        tick++;
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            Location at = player.getLocation();
            Stance stance = stances.computeIfAbsent(player.getUniqueId(), id -> new Stance(at));
            stance.yaw = (float) (player.getVehicle() instanceof LivingEntity mount
                    ? stance.body.ride(at.getYaw(), at.getX(), at.getZ(), mount.getBodyYaw())
                    : stance.body.tick(at.getYaw(), at.getX(), at.getZ(), stance.swing > 0));
            stance.swing = Math.max(0, stance.swing - 1);
            follow(player, at, stance.yaw);
        }
        if (tick % LOOK_STANDS == 0) {
            lookAtStands();
        }
    }

    // ------------------------------------------------------------------ プレイヤー

    private void follow(Player player, Location at, float yaw) {
        Worn worn = players.get(player.getUniqueId());
        if (tick % LOOK == 0 || worn != null && !shown(player)) {
            ItemStack chest = player.getInventory().getChestplate();
            Attire attire = shown(player) ? forge.of(chest) : null;
            if (attire == null) {
                shed(player);
                return;
            }
            if (worn == null || !chest.equals(worn.chest)) {
                shed(player);
                worn = new Worn();
                worn.attire = attire;
                worn.chest = chest.clone();
                players.put(player.getUniqueId(), worn);
            }
        }
        if (worn == null) {
            return;
        }
        // 次元を移ったり、ほかの仕組みに降ろされたりしたら作り直す
        for (ItemDisplay display : worn.displays) {
            if (!display.isValid() || display.getVehicle() != player) {
                clear(worn);
                break;
            }
        }
        if (worn.displays.isEmpty()) {
            worn.x = at.getX();
            worn.z = at.getZ();
            spawn(worn, at, scale(player));
            worn.displays.forEach(player::addPassenger);
            worn.next = tick;
        }
        double moved = Math.hypot(at.getX() - worn.x, at.getZ() - worn.z);
        worn.x = at.getX();
        worn.z = at.getZ();
        // 転送は速さに数えない
        worn.speed += ((moved > 2 ? 0 : moved) - worn.speed) * 0.25;
        for (ItemDisplay display : worn.displays) {
            if (display.getYaw() != yaw) {
                display.setRotation(yaw, 0);
            }
        }
        tuck(player, worn, BodyYaw.wrap(at.getYaw() - yaw), at.getPitch());
        boolean crouch = player.getPose() == org.bukkit.entity.Pose.SNEAKING;
        if (tick >= worn.next || crouch != worn.crouch) {
            int duration = crouch != worn.crouch || tick == worn.next && worn.next == 0 ? 2 : Attire.BEAT;
            worn.crouch = crouch;
            worn.next = tick + duration;
            double size = scale(player);
            // 乗る位置は体の頂上である。そこから首の付け根まで下げる
            Vec3 neck = new Vec3(0, crouch ? 1.094 - 1.5 : Attire.NECK * Attire.PIXEL - 1.8,
                    crouch ? 0.02 : 0);
            pose(worn, tick + duration, duration, neck.times(size), Attire.PIXEL * size, size);
        }
    }

    /** 視界をふさぐ飾りを、本人にだけ隠す。ほかの人には見えたままである。 */
    private void tuck(Player player, Worn worn, double twist, double pitch) {
        for (int i = 0; i < worn.displays.size(); i++) {
            if (Attire.blocksView(worn.attire.ornaments().get(i), twist, pitch)) {
                if (worn.tucked[i] == 0) {
                    player.hideEntity(plugin, worn.displays.get(i));
                }
                worn.tucked[i] = TUCK;
            } else if (worn.tucked[i] > 0 && --worn.tucked[i] == 0) {
                player.showEntity(plugin, worn.displays.get(i));
            }
        }
    }

    /** 飾りを見せてよい姿勢か。体が寝る姿勢では、背の飾りが宙に浮いて見えるため外す。 */
    private static boolean shown(Player player) {
        return !player.isDead() && player.getGameMode() != org.bukkit.GameMode.SPECTATOR
                && !player.isInvisible()
                && switch (player.getPose()) {
                    case STANDING, SNEAKING -> true;
                    default -> false;
                };
    }

    static double scale(LivingEntity entity) {
        AttributeInstance scale = entity.getAttribute(Attribute.SCALE);
        return scale == null ? 1 : scale.getValue();
    }

    // ------------------------------------------------------------------ 防具立てとマネキン

    private void lookAtStands() {
        Map<UUID, LivingEntity> seen = new HashMap<>();
        for (World world : plugin.getServer().getWorlds()) {
            for (LivingEntity entity : world.getEntitiesByClass(ArmorStand.class)) {
                seen.put(entity.getUniqueId(), entity);
            }
            for (LivingEntity entity : world.getEntitiesByClass(Mannequin.class)) {
                seen.put(entity.getUniqueId(), entity);
            }
        }
        for (Iterator<Map.Entry<UUID, Worn>> i = stands.entrySet().iterator(); i.hasNext();) {
            Map.Entry<UUID, Worn> entry = i.next();
            if (!seen.containsKey(entry.getKey())) {
                clear(entry.getValue());
                i.remove();
            }
        }
        for (LivingEntity entity : seen.values()) {
            EntityEquipment equipment = entity.getEquipment();
            ItemStack chest = equipment == null ? null : equipment.getChestplate();
            Attire attire = entity.isInvisible() && !(entity instanceof ArmorStand) ? null : forge.of(chest);
            Worn worn = stands.get(entity.getUniqueId());
            if (worn != null && (attire == null || !chest.equals(worn.chest)
                    || worn.displays.stream().anyMatch(display -> !display.isValid()))) {
                clear(worn);
                stands.remove(entity.getUniqueId());
                worn = null;
            }
            if (attire == null) {
                continue;
            }
            boolean stand = entity instanceof ArmorStand;
            double size = scale(entity) * (stand && ((ArmorStand) entity).isSmall() ? 0.5 : 1);
            // 防具立ての体は、プレイヤーと違って縮めずに描かれる
            double pixel = (stand ? 1.0 / 16 : Attire.PIXEL) * size;
            boolean crouch = entity.getPose() == org.bukkit.entity.Pose.SNEAKING;
            Location at = entity.getLocation();
            at.setYaw(stand ? at.getYaw() : entity.getBodyYaw());
            at.setPitch(0);
            // 原点は、人に乗せたときと同じだけ首から上げる（画面の外かを見分ける箱が共通になる）
            double lift = Attire.MOUNT * pixel / Attire.PIXEL;
            at.add(0, (crouch ? 1.094 * size : Attire.NECK * pixel) + lift, 0);
            if (worn == null) {
                worn = new Worn();
                worn.attire = attire;
                worn.chest = chest.clone();
                stands.put(entity.getUniqueId(), worn);
                spawn(worn, at, pixel / Attire.PIXEL);
            }
            for (ItemDisplay display : worn.displays) {
                if (!display.getLocation().equals(at)) {
                    display.teleport(at);
                }
            }
            worn.crouch = crouch;
            pose(worn, tick + LOOK_STANDS, LOOK_STANDS, new Vec3(0, -lift, 0), pixel, pixel / Attire.PIXEL);
        }
    }

    // ------------------------------------------------------------------ 描く

    /** @param size 飾りの大きさの倍率 */
    private void spawn(Worn worn, Location at, double size) {
        worn.tucked = new int[worn.attire.ornaments().size()];
        Location place = at.clone();
        place.setPitch(0);
        for (Attire.Ornament ornament : worn.attire.ornaments()) {
            worn.displays.add(display(place, worn.attire.ornamentModel(ornament), worn.chest,
                    Attire.REACH_WIDTH * size, ornament.reach() * size, 1));
        }
    }

    /**
     * 飾り1つの実体。
     *
     * @param model  モデルの名前（{@code raid:} の中）
     * @param source 色を写す元の防具
     * @param width  画面の外かを見分ける箱の幅
     * @param height 同じ箱の高さ。負なら下へ伸びる
     * @param glide  動かしたとき、描画側が間を埋める長さ（tick）
     */
    static ItemDisplay display(Location place, String model, ItemStack source, double width, double height,
                               int glide) {
        ItemStack item = new ItemStack(Material.PAPER);
        item.setData(DataComponentTypes.ITEM_MODEL, new NamespacedKey("raid", model));
        // 色は防具からそのまま写す（素材の色と染料の色）
        CustomModelData plate = source.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
        if (plate != null) {
            item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, plate);
        }
        DyedItemColor dye = source.getData(DataComponentTypes.DYED_COLOR);
        if (dye != null) {
            item.setData(DataComponentTypes.DYED_COLOR, dye);
        }
        return place.getWorld().spawn(place, ItemDisplay.class, entity -> {
            entity.setItemStack(item);
            entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            entity.setPersistent(false);
            entity.addScoreboardTag(MARK);
            entity.setTeleportDuration(glide);
            // 大きさを伝えないと、画面の外にあっても毎コマ描かれる
            entity.setDisplayWidth((float) width);
            entity.setDisplayHeight((float) height);
        });
    }

    /**
     * @param base  表示の原点から首の付け根まで（ブロック）
     * @param pixel 体の1画素の長さ（ブロック）
     * @param size  飾りの大きさの倍率
     */
    private void pose(Worn worn, long when, int duration, Vec3 base, double pixel, double size) {
        for (int i = 0; i < worn.displays.size(); i++) {
            Attire.Pose pose = worn.attire.pose(i, when, worn.speed, worn.crouch);
            place(worn.displays.get(i), pose, base, pixel, size, duration);
        }
    }

    /** 飾り1つを、{@code duration} をかけてその姿勢へ動かす。 */
    static void place(ItemDisplay display, Attire.Pose pose, Vec3 base, double pixel, double size, int duration) {
        Matrix4f placed = new Matrix4f()
                .translate((float) (base.x() + pose.at().x() * pixel),
                        (float) (base.y() + pose.at().y() * pixel),
                        (float) (base.z() + pose.at().z() * pixel))
                .rotateXYZ((float) Math.toRadians(pose.turnDeg().x()),
                        (float) Math.toRadians(pose.turnDeg().y()),
                        (float) Math.toRadians(pose.turnDeg().z()));
        BossRig.compensate(placed);
        float scale = (float) (Attire.DISPLAY_SCALE * size);
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(duration);
        display.setTransformation(new Transformation(placed.getTranslation(new Vector3f()),
                placed.getNormalizedRotation(new Quaternionf()),
                new Vector3f(scale, scale, scale), new Quaternionf()));
    }
}
