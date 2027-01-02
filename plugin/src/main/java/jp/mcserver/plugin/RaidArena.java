package jp.mcserver.plugin;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.random.RandomGenerator;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.Plugin;

/**
 * レイド専用次元（§12.1 の会場）。
 *
 * <p><b>寸法はワールドの実物から読んだ値である。</b>作った側の説明と実物が食い違う箇所は
 * 実物に合わせてある（説明では赤いネザーレンガが半径36から燃えるとあるが、実際に火が
 * 置かれているのは半径35からである）。
 *
 * <table>
 *   <tr><th>場所</th><th>高さ・半径</th><th>中身</th></tr>
 *   <tr><td>床</td><td>y=0 の天面（立つのは y=1）</td><td>安山岩・丸石・赤いネザーレンガ</td></tr>
 *   <tr><td>安全域</td><td>半径 0〜34</td><td>火が無い</td></tr>
 *   <tr><td>炎上域</td><td>半径 35〜100</td><td>y=1 に火。逃げ回る場所ではない</td></tr>
 *   <tr><td>壁</td><td>半径 101、y=1〜20</td><td>バリア</td></tr>
 *   <tr><td>天井</td><td>y=19</td><td>バリア</td></tr>
 * </table>
 *
 * <p><b>戦場（{@code Stage} の半径30）は安全域の内側に収まる。</b>回旋突進も半径30の
 * 円周を回るため、火に触れずに成立する。余裕は4ブロックである。
 *
 * <p>ブロックの設置と破壊は禁じる。作った側の計画どおりである。それでもバケツや爆発や
 * コマンドでは変わりうるため、<b>個体を出すたびに {@link ArenaField} が最初の姿へ戻す。</b>
 */
final class RaidArena implements Listener {

    /** ワールドのフォルダ名。<b>level.dat の LevelName（knight）ではなくフォルダ名で引く。</b> */
    static final String WORLD = "raidboss";

    /** 配布ワールドが無いときに自前で作る会場の名前。 */
    static final String BUILT_WORLD = "raid_arena";

    /** 自前の会場の時刻。日が沈んだ直後で、暗すぎず、光る技が映える。 */
    private static final long BUILT_TIME = 12800;

    /** 立つ高さ。床の天面は y=0 である。 */
    static final int FLOOR_Y = 1;

    /** 火の無い半径。ここまでが戦える場所である。 */
    static final double SAFE_RADIUS = 34;

    /** 火が置かれている内側の半径。 */
    static final double FIRE_RADIUS = 35;

    /** バリアの壁の半径。 */
    static final double WALL_RADIUS = 101;

    /** バリアの天井の高さ。<b>頭上に使えるのは 19−1=18 ブロックである。</b> */
    static final int CEILING_Y = 19;

    /** 参加者を降ろす範囲の半径（中心から）。 */
    static final double ENTRY_RADIUS = 13;

    /** 参加者を降ろす高さ。 */
    static final int ENTRY_Y = 2;

    /** 個体が落ちてくる高さ（床からの差）。<b>自由落下で地表面に到達する。</b> */
    static final double DROP_HEIGHT = 3;

    /** 参加者を降ろしてから個体が出るまで（tick）。20秒である。 */
    static final int SPAWN_DELAY_TICKS = 20 * 20;

    /** 個体の向き。<b>常に北向きで出す。</b>体の向きは 0 が南なので 180 が北である。 */
    static final double FACING_NORTH = 180;

    private RaidArena() {
    }

    /** 事象の購読用。 */
    static RaidArena guard() {
        return new RaidArena();
    }

    /**
     * 会場のワールド。
     *
     * <p>配布ワールドが置かれていればそれを使い、無ければ同じ寸法の会場を自前で作る。
     * <b>{@value #WORLD} が会場の形をしているかを必ず確かめる。</b>フォルダが無いまま読み込むと
     * 普通の地形が作られ、参加者を地中へ送ってしまうためである（実際に起きた）。
     *
     * <p><b>難易度を上げる。</b>配布されたワールドはピースフルで保存されているため、
     * そのままでは自然回復が速すぎて手応えが変わる。
     */
    static World world(Plugin plugin) {
        World arena = distributed(plugin);
        if (arena == null) {
            arena = plugin.getServer().getWorld(BUILT_WORLD);
        }
        if (arena == null) {
            arena = build(plugin);
        }
        if (arena != null && arena.getDifficulty() == Difficulty.PEACEFUL) {
            arena.setDifficulty(Difficulty.NORMAL);
            plugin.getLogger().info("会場の難易度をノーマルへ上げました（保存値はピースフル）");
        }
        return arena;
    }

    /** すでに会場があるなら、起動時に読み込む。まだ無ければ、最初に使うときに作る。 */
    static void preload(Plugin plugin) {
        if (stored(plugin, WORLD) || stored(plugin, BUILT_WORLD)) {
            world(plugin);
        }
    }

    /** 会場の形をしていないと分かった {@value #WORLD} を、何度も読み込み直さないための印。 */
    private static boolean rejected;

    /** 配布されたワールド。置かれていないか、会場の形をしていなければ null。 */
    private static World distributed(Plugin plugin) {
        World loaded = plugin.getServer().getWorld(WORLD);
        if (loaded == null && !rejected && stored(plugin, WORLD)) {
            loaded = plugin.getServer().createWorld(new WorldCreator(WORLD));
        }
        if (loaded == null || shaped(loaded)) {
            return loaded;
        }
        rejected = true;
        plugin.getLogger().warning("ワールド " + WORLD + " は会場の形をしていないため使いません。"
                + "代わりの会場 " + BUILT_WORLD + " を使います");
        if (loaded.getPlayers().isEmpty()) {
            plugin.getServer().unloadWorld(loaded, false);
        }
        return null;
    }

    /** そのワールドがすでに保存されているか。無いのに読み込むと、普通の地形が作られる。 */
    static boolean stored(Plugin plugin, String name) {
        Path root = plugin.getServer().getWorldContainer().toPath();
        String level = plugin.getServer().getWorlds().get(0).getName();
        return Files.isRegularFile(root.resolve(name).resolve("level.dat"))
                || Files.isDirectory(root.resolve(level).resolve("dimensions")
                        .resolve("minecraft").resolve(name));
    }

    /** 床があり、頭上が空き、バリアの天井があるか。中心と、参加者を降ろす範囲の四方で見る。 */
    private static boolean shaped(World world) {
        int reach = (int) ENTRY_RADIUS;
        for (int[] at : new int[][] {{0, 0}, {reach, 0}, {-reach, 0}, {0, reach}, {0, -reach}}) {
            if (!world.getBlockAt(at[0], FLOOR_Y - 1, at[1]).getType().isSolid()
                    || !world.getBlockAt(at[0], FLOOR_Y + 1, at[1]).isPassable()
                    || !world.getBlockAt(at[0], FLOOR_Y + 2, at[1]).isPassable()
                    || world.getBlockAt(at[0], CEILING_Y, at[1]).getType() != Material.BARRIER) {
                return false;
            }
        }
        return true;
    }

    private static World build(Plugin plugin) {
        World built = plugin.getServer().createWorld(new WorldCreator(BUILT_WORLD)
                .generator(new RaidArenaGenerator()).generateStructures(false));
        if (built == null) {
            return null;
        }
        built.setDifficulty(plugin.getServer().getWorlds().get(0).getDifficulty());
        built.setGameRule(GameRules.SPAWN_MOBS, false);
        built.setGameRule(GameRules.ADVANCE_TIME, false);
        built.setGameRule(GameRules.ADVANCE_WEATHER, false);
        built.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        built.setTime(BUILT_TIME);
        plugin.getLogger().info("会場 " + BUILT_WORLD + " を用意しました");
        return built;
    }

    /** 会場の中心（床の上）。 */
    static Location center(World world) {
        return new Location(world, 0.5, FLOOR_Y, 0.5);
    }

    /** 個体を出す位置。床より {@value #DROP_HEIGHT} ブロック高い中心である。 */
    static Location bossDrop(World world) {
        return new Location(world, 0.5, FLOOR_Y + DROP_HEIGHT, 0.5);
    }

    /**
     * 参加者を降ろす点。中心から半径 {@value #ENTRY_RADIUS} 以内に散らす。
     *
     * <p>1点に重ねると押し出しで弾かれるため、円板上に一様に散らす。
     * 平方根を取るのは、そうしないと中心に偏るためである。
     */
    static Location entryPoint(World world, RandomGenerator random) {
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = ENTRY_RADIUS * Math.sqrt(random.nextDouble());
        Location at = new Location(world,
                Math.cos(angle) * distance + 0.5, ENTRY_Y,
                Math.sin(angle) * distance + 0.5);
        // 中心を向かせる。降りた瞬間に個体が視界に入る
        at.setDirection(center(world).toVector().subtract(at.toVector()));
        return at;
    }

    /** その場所が会場のワールドか。 */
    static boolean isArena(Location at) {
        return at != null && at.getWorld() != null
                && (at.getWorld().getName().equals(WORLD)
                        || at.getWorld().getName().equals(BUILT_WORLD));
    }

    /** 中心からの距離。 */
    static double distanceFromCenter(Location at) {
        return Math.hypot(at.getX(), at.getZ());
    }

    /** 火の上に立っているか。案内に使う。 */
    static boolean inFire(Location at) {
        return isArena(at) && distanceFromCenter(at) >= FIRE_RADIUS;
    }

    /**
     * 終わったあとの落下物を片付ける。
     *
     * <p>地形とほかの実体は、次に個体を出すときに {@link ArenaField} が戻す。
     *
     * @return 片付けた数
     */
    static int sweep(World world) {
        int swept = 0;
        for (Item item : world.getEntitiesByClass(Item.class)) {
            item.remove();
            swept++;
        }
        return swept;
    }

    // ------------------------------------------------------------ 保護

    /**
     * 設置を禁じる。
     *
     * <p>作った側の計画どおりである。
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!isArena(event.getBlock().getLocation())) {
            return;
        }
        event.setCancelled(true);
        event.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text(
                "レイド次元ではブロックを置けません"));
    }

    /** 破壊を禁じる。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (!isArena(event.getBlock().getLocation())) {
            return;
        }
        event.setCancelled(true);
        event.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text(
                "レイド次元ではブロックを壊せません"));
    }

    /**
     * 景色の戸や植木鉢を触らせない。手に持った物（盾・弓・食べ物）はそのまま使える。
     * 畑や感圧板を踏んだときも同じ。
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onTouch(PlayerInteractEvent event) {
        if (event.getClickedBlock() != null && isArena(event.getClickedBlock().getLocation())
                && event.getAction() != Action.LEFT_CLICK_BLOCK) {
            event.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    /** PvP を禁じる（§0 の全体規定）。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player hurt)
                || !(event.getDamager() instanceof Player)) {
            return;
        }
        if (isArena(hurt.getLocation())) {
            event.setCancelled(true);
        }
    }
}
