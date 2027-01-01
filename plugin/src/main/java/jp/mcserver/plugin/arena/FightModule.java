package jp.mcserver.plugin.arena;

import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import jp.mcserver.core.arena.KeyInput;
import jp.mcserver.core.arena.Pick;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** 闘技場の出入りと、対戦の組み合わせ。 */
public final class FightModule implements Listener, CommandExecutor {

    /** 傷を受けてからこの間は入れない。戦いから逃げる道具にしない。 */
    private static final long CALM_MILLIS = 10_000;

    private final JavaPlugin plugin;
    /** 入れない理由。入ってよければ null。 */
    private final Function<Player, String> refusal;
    private final Consumer<Player> checkPack;
    private final FightWorld world;
    private final Map<UUID, Seat> seats = new HashMap<>();
    private final List<Bout> bouts = new ArrayList<>();
    private final List<Seat> waiting = new ArrayList<>();
    private final Set<Seat> again = new HashSet<>();
    private final Map<UUID, Long> hurt = new HashMap<>();
    private final File folder;
    Sounds sounds;
    PadServer pads;

    public FightModule(JavaPlugin plugin, Function<Player, String> refusal,
                       Consumer<Player> checkPack) {
        this.plugin = plugin;
        this.refusal = refusal;
        this.checkPack = checkPack;
        this.world = new FightWorld(plugin);
        this.folder = new File(plugin.getDataFolder(), "arena");
    }

    public void enable() {
        if (!Wire.available()) {
            plugin.getLogger().warning("このサーバーでは闘技場を開けません: " + Wire.problem());
        }
        sounds = new Sounds(plugin);
        pads = new PadServer(plugin.getLogger());
        pads.start(plugin.getConfig().getInt("arena.pad-port", 25599),
                plugin.getConfig().getBoolean("arena.pad-open", false));
        world.preload();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getCommand("arena").setExecutor(this);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    public void disable() {
        for (Seat seat : List.copyOf(seats.values())) {
            leave(seat);
        }
        if (pads != null) {
            pads.stop();
        }
    }

    private void tick() {
        for (Bout bout : List.copyOf(bouts)) {
            if (bouts.contains(bout)) {
                try {
                    bout.tick();
                } catch (RuntimeException e) {
                    // 1つの対戦の失敗で、画面を奪ったまま置き去りにしない
                    plugin.getLogger().log(java.util.logging.Level.SEVERE,
                            "闘技場の対戦を打ち切りました", e);
                    for (Seat seat : bout.seats()) {
                        if (seats.containsKey(seat.player.getUniqueId())) {
                            leave(seat);
                            seat.player.sendMessage("§c闘技場で問題が起きたため、元の場所へ戻しました");
                        }
                    }
                }
            }
        }
        for (Seat seat : seats.values()) {
            // 離した知らせが届かなかったときのために、手を下ろしたかも見る
            if (!seat.player.isHandRaised() && seat.rightHeld()) {
                seat.hold(KeyInput.Key.RIGHT, false);
            }
        }
    }

    // ------------------------------------------------------------ 出入り

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("プレイヤーから実行してください");
            return true;
        }
        Seat seat = seats.get(player.getUniqueId());
        if (args.length > 0 && args[0].equals("leave")) {
            if (seat != null) {
                leave(seat);
            } else {
                player.sendMessage("闘技場にいません");
            }
            return true;
        }
        if (args.length > 0) {
            return false;
        }
        if (seat != null) {
            seat.bout.openMenu(seat);
        } else {
            enter(player);
        }
        return true;
    }

    private void enter(Player player) {
        String reason = !Wire.available() ? "このサーバーでは闘技場を開けません"
                : player.isDead() ? "いまは入れません" : refusal.apply(player);
        if (reason == null && System.currentTimeMillis()
                - hurt.getOrDefault(player.getUniqueId(), 0L) < CALM_MILLIS) {
            reason = "傷を受けてから10秒は入れません";
        }
        if (reason == null && world.open() == null) {
            reason = "闘技場の次元を開けませんでした";
        }
        if (reason != null) {
            player.sendMessage("§c" + reason);
            return;
        }
        checkPack.accept(player);
        folder.mkdirs();
        Settings settings = new Settings(folder, player.getUniqueId());
        FightWorld.Slot slot = world.take();
        slot.raise();
        Seat seat = new Seat(plugin, player, settings, pads.join(settings.code));
        try {
            seats.put(player.getUniqueId(), seat);
            if (!seat.enter(slot.box(0))) {
                throw new IOException("移動が取り消されました");
            }
        } catch (IOException e) {
            seats.remove(player.getUniqueId());
            pads.leave(settings.code);
            slot.release();
            player.sendMessage("§c闘技場へ移れませんでした");
            plugin.getLogger().warning(player.getName() + " を闘技場へ移せません: " + e.getMessage());
            return;
        }
        // はじめての人は、練習の画面で操作を決めるところから始まる
        start(new Bout(this, slot, Bout.Mode.PRACTICE, seat, null, pick(settings.chr),
                pick(settings.rival)));
        seat.open(settings.ready ? Pages.main(this, seat) : Pages.keys(this, seat, true));
    }

    private void start(Bout bout) {
        bouts.add(bout);
    }

    void save(Seat seat) {
        try {
            seat.settings.save();
        } catch (IOException e) {
            plugin.getLogger().warning("闘技場の設定を保存できません: " + e.getMessage());
        }
    }

    /** 対戦を畳む。舞台は残す。 */
    private void end(Bout bout) {
        bouts.remove(bout);
        bout.remove();
        for (Seat seat : bout.seats()) {
            again.remove(seat);
            waiting.remove(seat);
        }
    }

    /** 舞台を1人で使っている状態にして返す。2人対戦から抜けるときは、相手を練習へ戻す。 */
    private FightWorld.Slot alone(Seat seat) {
        Bout bout = seat.bout;
        end(bout);
        for (Seat other : bout.seats()) {
            if (other != seat && seats.containsKey(other.player.getUniqueId())) {
                FightWorld.Slot fresh = world.take();
                fresh.raise();
                other.move(fresh.box(0));
                start(new Bout(this, fresh, Bout.Mode.PRACTICE, other, null,
                        pick(other.settings.chr), pick(other.settings.rival)));
                other.open(null);
                other.player.sendMessage("§7対戦相手が抜けたので、練習へ戻りました");
            }
        }
        return bout.slot();
    }

    private static Pick pick(int choice) {
        return Pick.of(choice, ThreadLocalRandom.current());
    }

    /** @param next 移ったあとに開く画面。無ければ null */
    void practice(Seat seat, Supplier<Menu> next) {
        Bout from = seat.bout;
        boolean waits = waiting.contains(seat);
        FightWorld.Slot slot = alone(seat);
        Settings set = seat.settings;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        boolean same = from.practice != null;
        Bout to = new Bout(this, slot, Bout.Mode.PRACTICE, seat, null,
                same ? from.first.keep(set.chr, random) : pick(set.chr),
                same ? from.second.keep(set.rival, random) : pick(set.rival));
        if (from.practice != null) {
            to.practice.action = from.practice.action;
            to.practice.damage = from.practice.damage;
        }
        start(to);
        if (waits) {
            waiting.add(seat);
        }
        seat.open(next == null ? null : next.get());
    }

    void versusCpu(Seat seat) {
        start(new Bout(this, alone(seat), Bout.Mode.CPU, seat, null,
                pick(seat.settings.chr), pick(seat.settings.rival)));
        seat.open(null);
    }

    boolean waiting(Seat seat) {
        return waiting.contains(seat);
    }

    int waitingCount() {
        return waiting.size();
    }

    void toggleWait(Seat seat) {
        if (waiting.remove(seat)) {
            return;
        }
        if (waiting.isEmpty()) {
            waiting.add(seat);
            seat.open(null);
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (!player.equals(seat.player)) {
                    player.sendMessage("§e" + seat.player.getName()
                            + " が闘技場で対戦相手を待っています（/arena）");
                }
            }
            return;
        }
        match(waiting.remove(0), seat);
    }

    private void match(Seat one, Seat two) {
        FightWorld.Slot slot = alone(one);
        alone(two).release();
        two.move(slot.box(1));
        start(new Bout(this, slot, Bout.Mode.VERSUS, one, two,
                pick(one.settings.chr), pick(two.settings.chr)));
        one.open(null);
        two.open(null);
    }

    boolean again(Seat seat) {
        return again.contains(seat);
    }

    /** 対戦相手が、もう一度の用意を済ませたか。 */
    boolean rivalAgain(Seat seat) {
        for (Seat other : seat.bout.seats()) {
            if (other != seat && again.contains(other)) {
                return true;
            }
        }
        return false;
    }

    void cancelAgain(Seat seat) {
        again.remove(seat);
    }

    /** もう一度。2人とも選んだら始まる。 */
    void rematch(Seat seat) {
        if (!again.add(seat)) {
            return;
        }
        Bout bout = seat.bout;
        Seat[] both = bout.seats();
        if (again.contains(both[0]) && again.contains(both[1])) {
            end(bout);
            start(new Bout(this, bout.slot(), Bout.Mode.VERSUS, both[0], both[1],
                    pick(both[0].settings.chr), pick(both[1].settings.chr)));
            both[0].open(null);
            both[1].open(null);
        }
    }

    void leave(Seat seat) {
        vacate(seat);
        seat.leave(true);
    }

    /** 席と舞台を空ける。本人の移動はしない。 */
    private void vacate(Seat seat) {
        seats.remove(seat.player.getUniqueId());
        alone(seat).release();
        pads.leave(seat.settings.code);
        save(seat);
    }

    // ------------------------------------------------------------ 操作

    private Seat seat(Player player) {
        return seats.get(player.getUniqueId());
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        Seat seat = seat(event.getPlayer());
        if (seat != null) {
            seat.input(event.getInput());
        }
    }

    @EventHandler
    public void onSwing(PlayerArmSwingEvent event) {
        Seat seat = seat(event.getPlayer());
        if (seat != null) {
            event.setCancelled(true);
            seat.swing();
        }
    }

    /** 右クリックの押し始め。空中では、取り消された扱いで届く。 */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        Seat seat = seat(event.getPlayer());
        if (seat == null) {
            return;
        }
        event.setUseInteractedBlock(Event.Result.DENY);
        if (event.getAction() == Action.RIGHT_CLICK_AIR
                || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            event.setUseItemInHand(Event.Result.ALLOW);
            seat.pressRight();
        }
    }

    @EventHandler
    public void onRelease(PlayerStopUsingItemEvent event) {
        Seat seat = seat(event.getPlayer());
        if (seat != null) {
            seat.hold(KeyInput.Key.RIGHT, false);
        }
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent event) {
        Seat seat = seat(event.getPlayer());
        if (seat != null) {
            event.setCancelled(true);
            seat.tap(KeyInput.Key.F);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Seat seat = seat(event.getPlayer());
        if (seat != null) {
            event.setCancelled(true);
            seat.menuPressed();
        }
    }

    @EventHandler
    public void onNumber(PlayerItemHeldEvent event) {
        Seat seat = seat(event.getPlayer());
        if (seat == null) {
            return;
        }
        event.setCancelled(true);
        switch (event.getNewSlot()) {
            case 0 -> seat.bout.reposition(seat);
            case 1 -> seat.tap(KeyInput.Key.TWO);
            case 2 -> seat.tap(KeyInput.Key.THREE);
            case 6 -> seat.tap(KeyInput.Key.SEVEN);
            case 7 -> seat.tap(KeyInput.Key.EIGHT);
            case 8 -> seat.menuPressed();
            default -> { } // 4 と 6 はホイールと見分けられない
        }
    }

    // ------------------------------------------------------------ 中にいる間の保護

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        if (seat(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player && seat(player) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player && seat(player) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player && seat(player) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (seat(player) != null) {
            event.setCancelled(true);
        } else {
            hurt.put(player.getUniqueId(), System.currentTimeMillis());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHeal(EntityRegainHealthEvent event) {
        if (event.getEntity() instanceof Player player && seat(player) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && seat(player) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        if (seat(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (FightWorld.is(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (FightWorld.is(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    /** ほかのコマンドなどで連れ出されたとき。預かったものだけ返し、行き先はそのままにする。 */
    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        Seat seat = seat(player);
        if (seat != null && !FightWorld.is(player.getWorld())) {
            vacate(seat);
            seat.leave(false);
        }
    }

    /** 中で抜けたら、次に入ったときに元の場所へ返す。持ち物はこの場で戻しておく。 */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        hurt.remove(player.getUniqueId());
        Seat seat = seat(player);
        if (seat != null) {
            vacate(seat);
            seat.abandon();
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || seat(player) != null) {
                return;
            }
            Settings settings = new File(folder, player.getUniqueId() + ".yml").isFile()
                    ? new Settings(folder, player.getUniqueId()) : null;
            if (settings != null && settings.deposited()) {
                Seat.giveBack(plugin, player, settings, true);
                player.sendMessage("§7闘技場にいたため、元の場所へ戻しました");
            } else if (FightWorld.is(player.getWorld())) {
                Location spawn = plugin.getServer().getWorlds().get(0).getSpawnLocation();
                jp.mcserver.plugin.AttireWearer.move(player, spawn);
            }
        });
    }
}
