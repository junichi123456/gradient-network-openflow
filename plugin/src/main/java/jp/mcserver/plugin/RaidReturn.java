package jp.mcserver.plugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

/**
 * 討伐のあと、会場に居る人を元のワールドへ帰す（§12.1）。
 *
 * <p>開催・単身討伐・{@code /raid warp} のどれで会場へ入っても、<b>入る直前に立っていた場所</b>を
 * 本人のデータへ書いておく。サーバーを入れ直しても失われない。
 */
final class RaidReturn implements Listener {

    /** 討伐から帰すまで（秒）。このあいだに落ちた品を拾える。 */
    static final int SECONDS = 10;

    private final RaidPlugin plugin;
    private final NamespacedKey key;
    private World world;
    private int left;
    private BukkitTask task;
    /** 帰る前に会場で接続を切った人。次に入ってきたときに帰す。 */
    private final Set<UUID> absent = new HashSet<>();
    private final Set<UUID> late = new HashSet<>();

    RaidReturn(RaidPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "raid_return");
    }

    /** 討伐した。会場でなければ何もしない（はじめから元のワールドに居る）。 */
    void begin(Location fallen) {
        if (!RaidArena.isArena(fallen)) {
            return;
        }
        cancel();
        world = fallen.getWorld();
        left = SECONDS;
        for (Player player : world.getPlayers()) {
            player.sendMessage("§6[レイド] §f" + SECONDS + " 秒後に元の場所へ戻ります");
        }
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::count, 20, 20);
    }

    private void count() {
        left--;
        if (left <= 0) {
            sendAll();
            return;
        }
        for (Player player : world.getPlayers()) {
            player.sendActionBar(net.kyori.adventure.text.Component.text("元の場所へ戻るまで " + left + " 秒"));
        }
    }

    /** 帰すのを待っているか。 */
    boolean pending() {
        return task != null;
    }

    /** 帰すのをやめる。次の個体を出すときに呼ぶ。 */
    void cancel() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    /** 待っている途中なら、いま帰す。次の開催が始まるときと、サーバーを止めるときに呼ぶ。 */
    void settle() {
        if (pending()) {
            sendAll();
        }
    }

    /** 会場に居る全員を、いま帰す。 */
    private void sendAll() {
        cancel();
        for (Player player : Set.copyOf(world.getPlayers())) {
            send(player);
        }
        late.addAll(absent);
        absent.clear();
    }

    /** 元の場所へ帰す。覚えが無いか、そのワールドが無ければ、寝床か最初のワールドへ送る。 */
    void send(Player player) {
        if (player.isDead()) {
            return; // 復活すれば、ふつうの決まりで会場の外へ出る
        }
        Location home = home(player);
        if (home == null) {
            home = player.getRespawnLocation();
        }
        if (home == null || home.getWorld() == null || RaidArena.isArena(home)) {
            home = Bukkit.getWorlds().get(0).getSpawnLocation();
        }
        player.setFallDistance(0);
        AttireWearer.move(player, home);
    }

    private Location home(Player player) {
        String text = player.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (text == null) {
            return null;
        }
        String[] at = text.split(" ");
        NamespacedKey name = NamespacedKey.fromString(at[0]);
        World back = name == null ? null : Bukkit.getWorld(name);
        return back == null ? null : new Location(back, Double.parseDouble(at[1]), Double.parseDouble(at[2]),
                Double.parseDouble(at[3]), Float.parseFloat(at[4]), Float.parseFloat(at[5]));
    }

    /** 会場の外から中へ移るとき、立っていた場所を覚える。 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnter(PlayerTeleportEvent event) {
        Location from = event.getFrom();
        if (!RaidArena.isArena(event.getTo()) || RaidArena.isArena(from)) {
            return;
        }
        event.getPlayer().getPersistentDataContainer().set(key, PersistentDataType.STRING,
                String.join(" ", from.getWorld().getKey().toString(), "" + from.getX(), "" + from.getY(),
                        "" + from.getZ(), "" + from.getYaw(), "" + from.getPitch()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (pending() && RaidArena.isArena(event.getPlayer().getLocation())) {
            absent.add(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        absent.remove(player.getUniqueId());
        if (late.remove(player.getUniqueId()) && RaidArena.isArena(player.getLocation())) {
            plugin.getServer().getScheduler().runTask(plugin, () -> send(player));
        }
    }
}
