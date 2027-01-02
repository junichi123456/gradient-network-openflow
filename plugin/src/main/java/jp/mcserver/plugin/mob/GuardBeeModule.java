package jp.mcserver.plugin.mob;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import jp.mcserver.core.mob.FlightPath;
import jp.mcserver.core.mob.GuardBee;
import jp.mcserver.core.mob.GuardBee.Refusal;
import jp.mcserver.core.raid.Vec3;
import org.bukkit.Chunk;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 番蜂の湧き・ドロップ・命令（`minecraft_server_spec.md` §1.5）。
 *
 * <p>巣との紐づけは、生きている個体の側が持つ。個体はサーバーの再起動やチャンクの読み込みが
 * 外れたときに消えるので、紐づけを保存する必要がない。
 */
public final class GuardBeeModule implements Listener, CommandExecutor {

    /** 巣を見回る間隔（tick）。 */
    private static final int PATROL = 200;

    private static final int CHUNKS = (int) Math.ceil(GuardBee.MAX_PLAYER_DISTANCE / 16);

    private static final Predicate<Block> NEST = block -> block.getType() == Material.BEE_NEST;

    private final JavaPlugin plugin;
    private final List<GuardBeeEntity> bees = new ArrayList<>();
    private int time;

    public GuardBeeModule(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getPluginCommand("mob").setExecutor(this);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    public void disable() {
        bees.forEach(GuardBeeEntity::remove);
        bees.clear();
    }

    private void tick() {
        bees.removeIf(bee -> !bee.tick());
        if (++time % PATROL == 0) {
            for (World world : plugin.getServer().getWorlds()) {
                patrol(world);
            }
        }
    }

    // ------------------------------------------------------------------ 湧き

    private void patrol(World world) {
        if (!hosts(world) || !GuardBee.night(world.getTime())) {
            return;
        }
        for (Block nest : nests(world)) {
            if (ThreadLocalRandom.current().nextDouble() >= GuardBee.SPAWN_CHANCE) {
                continue;
            }
            Location at = perch(nest);
            if (at != null && refusal(nest, at) == Refusal.NONE) {
                GuardBeeEntity bee = GuardBeeEntity.spawn(nest, at, CreatureSpawnEvent.SpawnReason.NATURAL);
                if (bee != null) {
                    bees.add(bee);
                }
            }
        }
    }

    /** 敵対モブが湧く地上か。 */
    private static boolean hosts(World world) {
        return world.getEnvironment() == World.Environment.NORMAL
                && world.getDifficulty() != Difficulty.PEACEFUL
                && Boolean.TRUE.equals(world.getGameRuleValue(GameRules.SPAWN_MOBS))
                && Boolean.TRUE.equals(world.getGameRuleValue(GameRules.SPAWN_MONSTERS));
    }

    /** プレイヤーの近くで読み込まれている巣。 */
    private static List<Block> nests(World world) {
        Set<Long> seen = new HashSet<>();
        List<Block> nests = new ArrayList<>();
        for (Player player : world.getPlayers()) {
            int px = player.getLocation().getBlockX() >> 4;
            int pz = player.getLocation().getBlockZ() >> 4;
            for (int x = px - CHUNKS; x <= px + CHUNKS; x++) {
                for (int z = pz - CHUNKS; z <= pz + CHUNKS; z++) {
                    if (seen.add((long) x << 32 | z & 0xFFFFFFFFL) && world.isChunkLoaded(x, z)) {
                        Chunk chunk = world.getChunkAt(x, z);
                        for (BlockState state : chunk.getTileEntities(NEST, false)) {
                            nests.add(state.getBlock());
                        }
                    }
                }
            }
        }
        return nests;
    }

    /** 巣のそばで、体が収まる場所。見つからなければ null。 */
    private static Location perch(Block nest) {
        World world = nest.getWorld();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 24; i++) {
            int x = nest.getX() + random.nextInt(-GuardBee.NEST_RANGE, GuardBee.NEST_RANGE + 1);
            int y = nest.getY() + random.nextInt(-3, 2);
            int z = nest.getZ() + random.nextInt(-GuardBee.NEST_RANGE, GuardBee.NEST_RANGE + 1);
            Vec3 at = new Vec3(x + 0.5, y + 0.2, z + 0.5);
            if (FlightPath.fits((bx, by, bz) -> {
                Block block = world.getBlockAt(bx, by, bz);
                return block.isPassable() && !block.isLiquid();
            }, at)) {
                return new Location(world, at.x(), at.y(), at.z(), random.nextFloat() * 360, 0);
            }
        }
        return null;
    }

    private Refusal refusal(Block nest, Location at) {
        double nearest = Double.MAX_VALUE;
        for (Player player : at.getWorld().getPlayers()) {
            nearest = Math.min(nearest, player.getLocation().distance(at));
        }
        boolean taken = bees.stream().anyMatch(bee -> nest.equals(bee.nest()) && !bee.isDying());
        int crowd = (int) bees.stream().filter(bee -> bee.body().getWorld().equals(at.getWorld())
                && bee.body().getLocation().distance(at) < GuardBee.MAX_PLAYER_DISTANCE).count();
        return GuardBee.refusal(at.getWorld().getTime(), at.getBlock().getLightLevel(), taken, nearest, crowd);
    }

    // ------------------------------------------------------------------ 戦い

    private GuardBeeEntity of(Entity entity) {
        for (GuardBeeEntity bee : bees) {
            if (bee.owns(entity)) {
                return bee;
            }
        }
        return null;
    }

    /** 殴る判定への攻撃を、中身への攻撃に置き換える。威力・クリティカル・エンチャントは本体が計算する。 */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        // 判定だけのエンティティは「攻撃できない相手」として、はじめから取り消された形で届く。
        // ほかの仕組みが止めたもの（willAttack が true なのに取り消し）だけを尊重する
        if (event.isCancelled() && event.willAttack()) {
            return;
        }
        GuardBeeEntity bee = of(event.getAttacked());
        if (bee == null) {
            return;
        }
        if (bee.isHitbox(event.getAttacked())) {
            event.setCancelled(true);
            event.getPlayer().attack(bee.body());
        } else {
            charge = event.getPlayer().getAttackCooldown();
        }
    }

    /** 矢は殴る判定を素通りさせ、中身に当てる。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProjectile(ProjectileHitEvent event) {
        if (event.getHitEntity() != null) {
            GuardBeeEntity bee = of(event.getHitEntity());
            if (bee != null && bee.isHitbox(event.getHitEntity())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && of(event.getEntity()) != null) {
            event.setCancelled(true);   // 飛んでいる
        }
    }

    /** いま振られた一撃の、溜まり具合（0〜1）。ダメージの計算時には、もう0へ戻されている。 */
    private float charge = 1;

    /** 虫なので、虫殺しが効く。中身の巨人は虫に数えられていないため、ここで足す。 */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSmite(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            return;
        }
        GuardBeeEntity bee = of(event.getEntity());
        if (event.getDamager() instanceof Player player && bee != null && !bee.isHitbox(event.getEntity())) {
            int level = player.getInventory().getItemInMainHand()
                    .getEnchantmentLevel(Enchantment.BANE_OF_ARTHROPODS);
            if (level > 0) {
                event.setDamage(event.getDamage() + 2.5 * level * charge);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        GuardBeeEntity bee = of(event.getEntity());
        if (bee == null || bee.isDying()) {
            return;
        }
        Entity source = event instanceof EntityDamageByEntityEvent by ? by.getDamager() : null;
        if (source instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            source = shooter;
        }
        bee.hurtBy(source instanceof LivingEntity living ? living : null);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDeath(EntityDeathEvent event) {
        GuardBeeEntity bee = of(event.getEntity());
        if (bee == null) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(event.getEntity().getKiller() == null ? 0 : GuardBee.EXPERIENCE);
        if (Boolean.TRUE.equals(bee.body().getWorld().getGameRuleValue(GameRules.MOB_DROPS))) {
            for (Material flower : GuardBee.loot(flowers(), ThreadLocalRandom.current()::nextInt)) {
                event.getDrops().add(new ItemStack(flower));
            }
        }
        bee.fall();
    }

    /** 落とす花。本体の分類から引くので、花が増えたら自動で加わる。 */
    static List<Material> flowers() {
        return Tag.ITEMS_FLOWERS.getValues().stream()
                .filter(flower -> GuardBee.drops(flower.getKey().getKey()))
                .sorted(Comparator.comparing(Material::name)).toList();
    }

    /** ボートやトロッコに乗せられない。 */
    @EventHandler(ignoreCancelled = true)
    public void onMount(EntityMountEvent event) {
        if (of(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(EntityPortalEvent event) {
        if (of(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ 命令

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("プレイヤーから実行してください");
            return true;
        }
        switch (args.length > 0 ? args[0] : "") {
            case "spawn" -> {
                double yaw = Math.toRadians(player.getLocation().getYaw());
                Location at = player.getLocation().add(-Math.sin(yaw) * 4, 0.3, Math.cos(yaw) * 4);
                at.setYaw(player.getLocation().getYaw() + 180);
                GuardBeeEntity bee = GuardBeeEntity.spawn(null, at, CreatureSpawnEvent.SpawnReason.COMMAND);
                if (bee == null) {
                    player.sendMessage("§c湧きが止められました");
                    return true;
                }
                bees.add(bee);
                player.sendMessage(GuardBee.NAME + "を出しました（体力 150）。クリエイティブのままだと襲われません");
            }
            case "nest" -> nest(player);
            case "clear" -> {
                player.sendMessage(GuardBee.NAME + "を " + bees.size() + " 体消しました");
                disable();
            }
            default -> {
                bees.forEach(bee -> player.sendMessage(GuardBee.NAME + ": " + bee.describe()));
                player.sendMessage("§e使い方: /mob spawn（目の前に出す）| /mob nest（近くの巣が湧ける状態かを見る）"
                        + "| /mob clear（すべて消す）");
            }
        }
        return true;
    }

    /** 近い順に5つまで、巣ごとに湧ける状態かを知らせる。 */
    private void nest(Player player) {
        if (!hosts(player.getWorld())) {
            player.sendMessage("§eこのワールドは、ピースフルか、敵対モブが湧かない設定です");
            return;
        }
        List<Block> nests = new ArrayList<>(nests(player.getWorld()));
        Location here = player.getLocation();
        nests.sort(Comparator.comparingDouble(nest -> nest.getLocation().distanceSquared(here)));
        player.sendMessage("近くのミツバチの巣: " + nests.size() + " 個");
        for (Block nest : nests.subList(0, Math.min(5, nests.size()))) {
            Location at = perch(nest);
            player.sendMessage(String.format("§7%d, %d, %d（%.0fブロック先）: §f%s", nest.getX(), nest.getY(),
                    nest.getZ(), nest.getLocation().distance(here), at == null ? "まわりに体の収まる場所がない"
                            : refusal(nest, at).label() + "（明るさ " + at.getBlock().getLightLevel() + "）"));
        }
    }
}
