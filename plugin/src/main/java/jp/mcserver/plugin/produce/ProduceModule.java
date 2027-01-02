package jp.mcserver.plugin.produce;

import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import jp.mcserver.core.produce.Crop;
import jp.mcserver.core.produce.CycleClock;
import jp.mcserver.core.produce.Forecast;
import jp.mcserver.core.produce.PriceRule;
import jp.mcserver.core.produce.PriceRule.Mark;
import jp.mcserver.core.produce.PriceRule.Tally;
import jp.mcserver.core.produce.Sale;
import jp.mcserver.plugin.produce.ProduceDatabase.Spot;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 世界政府の作物買取所（`minecraft_server_spec.md` §14.5）。
 *
 * <p>12時間ごとに世界全体の収穫・貯蔵・販売を締め、次の買取価格を決める。値動きの規則そのものは
 * {@link PriceRule} にあり、ここは数える・覚える・見せることを受け持つ。
 */
public final class ProduceModule implements Listener, CommandExecutor {

    private static final String COUNTER = "counter";
    private static final String UP = "up";
    private static final String DOWN = "down";
    private static final long SAVE_TICKS = 20 * 30;

    private final JavaPlugin plugin;
    private final Set<String> skipped;
    private final ZoneId zone = ZoneId.systemDefault();

    private ProduceDatabase database;
    private StockCounter stock;
    private ProduceMenu menu;
    private Map<Spot, String> fixtures;
    private Map<Crop, Forecast.Book> books;
    private final long[] harvest = StockCounter.empty();
    private final long[] sold = StockCounter.empty();
    private int cycle;
    private ZonedDateTime next;
    private boolean counting;

    /** @param skipped 集計に含めない世界の名前 */
    public ProduceModule(JavaPlugin plugin, Set<String> skipped) {
        this.plugin = plugin;
        this.skipped = skipped;
    }

    public void enable() {
        try {
            database = ProduceDatabase.open(plugin.getDataFolder());
            load();
        } catch (SQLException e) {
            plugin.getLogger().severe("produce.db を開けなかったため、作物買取所は無効のままにします: " + e.getMessage());
            database = null;
            return;
        }
        menu = new ProduceMenu(this);
        var manager = plugin.getServer().getPluginManager();
        manager.registerEvents(this, plugin);
        manager.registerEvents(menu, plugin);
        manager.registerEvents(stock, plugin);
        manager.registerEvents(new HarvestCounter(plugin, stock::counts, harvest), plugin);
        plugin.getServer().getPluginCommand("produce").setExecutor(this);
        Bukkit.getScheduler().runTaskTimer(plugin, this::watch, 100, 20);
        Bukkit.getScheduler().runTaskTimer(plugin, this::save, SAVE_TICKS, SAVE_TICKS);
        Bukkit.getScheduler().runTask(plugin, this::showAll);
        plugin.getLogger().info("作物買取所を有効化しました（" + cycle + "サイクル済み、次の価格改定 " + nextText() + "）");
    }

    public void disable() {
        if (database == null) {
            return;
        }
        stock.recountNow();
        save();
        try {
            database.close();
        } catch (SQLException e) {
            plugin.getLogger().warning("produce.db を閉じる際にエラー: " + e.getMessage());
        }
        database = null;
    }

    private void load() throws SQLException {
        cycle = (int) database.state("cycle", 0);
        long at = database.state("next", 0);
        next = at == 0 ? CycleClock.next(ZonedDateTime.now(zone)) : Instant.ofEpochSecond(at).atZone(zone);
        for (Crop crop : Crop.values()) {
            harvest[crop.ordinal()] = database.state("harvest_" + crop.name(), 0);
            sold[crop.ordinal()] = database.state("sold_" + crop.name(), 0);
        }
        if (cycle == 0) {
            database.together(() -> {
                for (Crop crop : Crop.values()) {
                    database.saveCycle(0, crop, new Mark(crop.basePrice(), 0), Tally.NONE);
                }
            });
        }
        books = database.history(cycle - PriceRule.MEDIAN_LONG);
        fixtures = database.fixtures();
        stock = new StockCounter(plugin, skipped, database.stock());
    }

    private void save() {
        Set<String> places = stock.takeChanged();
        try {
            database.together(() -> {
                database.saveState(numbers());
                database.saveStock(places, stock.stock());
            });
        } catch (SQLException e) {
            stock.putBack(places);
            plugin.getLogger().warning("作物買取所の記録を保存できなかった（次の保存でやり直します）: " + e.getMessage());
        }
    }

    private Map<String, Long> numbers() {
        Map<String, Long> values = new java.util.HashMap<>();
        values.put("cycle", (long) cycle);
        values.put("next", next.toEpochSecond());
        for (Crop crop : Crop.values()) {
            values.put("harvest_" + crop.name(), harvest[crop.ordinal()]);
            values.put("sold_" + crop.name(), sold[crop.ordinal()]);
        }
        return values;
    }

    // ------------------------------------------------------------ 締め

    private void watch() {
        if (!counting && !ZonedDateTime.now(zone).isBefore(next)) {
            tally(() -> { });
        }
    }

    /** 貯蔵を数え直し、価格を改める。 */
    private void tally(Runnable then) {
        counting = true;
        stock.recount(() -> {
            try {
                turn();
                showAll();
                Bukkit.broadcast(Component.text("［世界政府］作物の買取価格が改定されました。", NamedTextColor.GOLD));
                then.run();
            } catch (SQLException e) {
                plugin.getLogger().severe("作物の買取価格を改定できなかった（1分後にやり直します）: " + e.getMessage());
                next = ZonedDateTime.now(zone).plusMinutes(1);
            } finally {
                counting = false;
            }
        });
    }

    private void turn() throws SQLException {
        int now = cycle + 1;
        ZonedDateTime after = CycleClock.next(ZonedDateTime.now(zone));
        long[] total = stock.total();
        Map<Crop, Mark> marks = new java.util.EnumMap<>(Crop.class);
        Map<Crop, Tally> tallies = new java.util.EnumMap<>(Crop.class);
        for (Crop crop : Crop.values()) {
            int i = crop.ordinal();
            Tally tally = new Tally(crop.units(harvest[i]), crop.units(total[i]), sold[i]);
            List<Tally> recent = new ArrayList<>(books.get(crop).tallies());
            recent.add(tally);
            tallies.put(crop, tally);
            marks.put(crop, PriceRule.next(crop.basePrice(), books.get(crop).marks(), recent, now));
        }
        // 記録できてから切り替える。失敗したときは、数えた分を残したままやり直す
        database.together(() -> {
            for (Crop crop : Crop.values()) {
                database.saveCycle(now, crop, marks.get(crop), tallies.get(crop));
            }
            Map<String, Long> values = numbers();
            values.replaceAll((key, value) -> key.equals("cycle") ? now : key.equals("next") ? after.toEpochSecond() : 0L);
            database.saveState(values);
        });
        cycle = now;
        next = after;
        for (Crop crop : Crop.values()) {
            harvest[crop.ordinal()] = 0;
            sold[crop.ordinal()] = 0;
            Forecast.Book book = books.get(crop);
            book.marks().add(marks.get(crop));
            book.tallies().add(tallies.get(crop));
            if (book.marks().size() > PriceRule.MEDIAN_LONG + 1) {
                book.marks().remove(0);
            }
            if (book.tallies().size() > PriceRule.MEDIAN_LONG) {
                book.tallies().remove(0);
            }
        }
    }

    // ------------------------------------------------------------ 売却

    double price(Crop crop) {
        List<Mark> marks = books.get(crop).marks();
        return marks.get(marks.size() - 1).price();
    }

    /** 前のサイクルからの値動き。理由は出さない。 */
    Component trend(Crop crop) {
        List<Mark> marks = books.get(crop).marks();
        double before = marks.size() < 2 ? price(crop) : marks.get(marks.size() - 2).price();
        int percent = (int) Math.round((price(crop) / before - 1) * 100);
        return Component.text(percent == 0 ? "  →" : percent > 0 ? "  ▲" + percent + "%" : "  ▼" + -percent + "%",
                percent == 0 ? NamedTextColor.GRAY : percent > 0 ? NamedTextColor.RED : NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false);
    }

    String nextText() {
        return next.format(DateTimeFormatter.ofPattern("M/d HH:mm", Locale.JAPAN));
    }

    private long today() {
        return CycleClock.day(ZonedDateTime.now(zone)).toEpochDay();
    }

    /** 今日まだ受け取れる exp。 */
    int room(Player player) {
        try {
            return Math.max(0, Sale.DAILY_CAP - database.earned(player.getUniqueId(), today()));
        } catch (SQLException e) {
            plugin.getLogger().warning("買取の記録を読めなかった: " + e.getMessage());
            return 0;
        }
    }

    /** 売却を記録する。記録できなければ売却そのものを取りやめる。 */
    boolean record(Player player, Crop crop, Sale sale) {
        if (player.getGameMode() == GameMode.CREATIVE) {
            player.sendMessage(Component.text("クリエイティブモードでは売れません", NamedTextColor.RED));
            return false;
        }
        try {
            long day = today();
            database.saveEarned(player.getUniqueId(), day, database.earned(player.getUniqueId(), day) + sale.exp());
        } catch (SQLException e) {
            plugin.getLogger().warning("売却を記録できなかったため取りやめた: " + e.getMessage());
            player.sendMessage(Component.text("いまは売却できません。時間をおいてお試しください", NamedTextColor.RED));
            return false;
        }
        sold[crop.ordinal()] += sale.units();
        return true;
    }

    // ------------------------------------------------------------ 窓口と看板

    private static Spot spot(Block block) {
        return new Spot(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null) {
            return;
        }
        String kind = fixtures.get(spot(block));
        if (kind == null) {
            return;
        }
        event.setCancelled(true);
        if (kind.equals(COUNTER) && event.getHand() == EquipmentSlot.HAND) {
            menu.open(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (fixtures.containsKey(spot(event.getBlock()))) {
            event.setCancelled(true);
            if (event.getPlayer().hasPermission("produce.admin")) {
                event.getPlayer().sendMessage("§e買取所の設備です。外すには、見ながら /produce admin remove");
            }
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        fixtures.forEach((spot, kind) -> {
            if (spot.x() >> 4 == event.getChunk().getX() && spot.z() >> 4 == event.getChunk().getZ()
                    && spot.world().equals(event.getWorld().getName())) {
                show(spot, kind);
            }
        });
    }

    private void showAll() {
        fixtures.forEach(this::show);
    }

    private void show(Spot spot, String kind) {
        World world = Bukkit.getWorld(spot.world());
        if (kind.equals(COUNTER) || world == null || !world.isChunkLoaded(spot.x() >> 4, spot.z() >> 4)
                || !(world.getBlockAt(spot.x(), spot.y(), spot.z()).getState() instanceof Sign sign)) {
            return;
        }
        boolean up = kind.equals(UP);
        List<Forecast.Entry> entries = up ? Forecast.rising(books, cycle) : Forecast.falling(books);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.text(up ? "値上がり予測" : "値下がり注意", up ? NamedTextColor.DARK_RED : NamedTextColor.DARK_BLUE,
                TextDecoration.BOLD));
        for (Forecast.Entry entry : entries) {
            lines.add(Component.text(entry.crop().title() + (up ? "" : entry.percent() + "%"), NamedTextColor.BLACK));
        }
        if (entries.isEmpty()) {
            lines.add(Component.empty());
            lines.add(Component.text(cycle < Forecast.LOOK_BACK ? "集計中" : "該当なし", NamedTextColor.DARK_GRAY));
        }
        while (lines.size() < 4) {
            lines.add(Component.empty());
        }
        for (Side side : Side.values()) {
            for (int i = 0; i < 4; i++) {
                sign.getSide(side).line(i, lines.get(i));
            }
        }
        sign.setWaxed(true);
        sign.update();
    }

    // ------------------------------------------------------------ コマンド

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (database == null) {
            sender.sendMessage("§c作物買取所は無効になっています");
            return true;
        }
        String action = args.length == 0 ? "" : args[0];
        switch (action) {
            case "" -> prices(sender);
            case "sell" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("プレイヤーから実行してください");
                } else if (!player.hasPermission("produce.remote")) {
                    player.sendMessage("§e売却は Hub の買取窓口で受け付けています");
                } else {
                    menu.open(player);
                }
            }
            case "admin" -> {
                if (!sender.hasPermission("produce.admin")) {
                    sender.sendMessage("§c権限がありません");
                } else {
                    admin(sender, args);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void prices(CommandSender sender) {
        sender.sendMessage(Component.text("作物の買取価格（1個あたり）  次の改定 " + nextText(), NamedTextColor.GOLD));
        for (Crop crop : Crop.values()) {
            sender.sendMessage(Component.text(String.format("  %s  %.2f exp", crop.title(), price(crop))).append(trend(crop)));
        }
    }

    private void admin(CommandSender sender, String[] args) {
        String what = args.length < 2 ? "" : args[1];
        switch (what) {
            case "tally" -> {
                if (counting) {
                    sender.sendMessage("§e集計中です");
                } else {
                    tally(() -> sender.sendMessage("§a" + cycle + "サイクル目を締めました。次の改定は " + nextText()));
                }
            }
            case "report" -> report(sender);
            case COUNTER, "board", "remove" -> place(sender, what, args.length < 3 ? "" : args[2]);
            default -> sender.sendMessage("§e使い方: /produce admin counter|board up|board down|remove|tally|report");
        }
    }

    private void place(CommandSender sender, String what, String side) {
        Block block = sender instanceof Player player ? player.getTargetBlockExact(6) : null;
        if (block == null) {
            sender.sendMessage("§e設備にするブロックを見ながら実行してください");
            return;
        }
        String kind = what.equals("board") ? side : what.equals("remove") ? null : COUNTER;
        if (what.equals("board") && (!(block.getState() instanceof Sign) || !side.equals(UP) && !side.equals(DOWN))) {
            sender.sendMessage("§e看板を見ながら /produce admin board up（値上がり）または down（値下がり）");
            return;
        }
        Spot spot = spot(block);
        if (kind == null && !fixtures.containsKey(spot)) {
            sender.sendMessage("§eこれは買取所の設備ではありません");
            return;
        }
        try {
            database.saveFixture(spot, kind);
        } catch (SQLException e) {
            sender.sendMessage("§c保存できませんでした: " + e.getMessage());
            return;
        }
        if (kind == null) {
            fixtures.remove(spot);
            sender.sendMessage("§a買取所の設備から外しました");
        } else {
            fixtures.put(spot, kind);
            show(spot, kind);
            sender.sendMessage(kind.equals(COUNTER) ? "§a買取窓口にしました。右クリックで売却画面が開きます"
                    : "§a" + (kind.equals(UP) ? "値上がり予測" : "値下がり注意") + "の看板にしました");
        }
    }

    /** 運営だけに見せる、需給の内訳。貯蔵量は最後に数えた時点の値。 */
    private void report(CommandSender sender) {
        long[] total = stock.total();
        sender.sendMessage("§6" + (cycle + 1) + "サイクル目の途中経過（次の改定 " + nextText() + "）");
        for (Crop crop : Crop.values()) {
            int i = crop.ordinal();
            List<Tally> past = books.get(crop).tallies();
            String last = past.isEmpty() ? "なし" : String.format("収穫 %.0f / 貯蔵 %.0f / 販売 %.0f",
                    past.get(past.size() - 1).harvest(), past.get(past.size() - 1).stock(), past.get(past.size() - 1).sold());
            sender.sendMessage(String.format("§e%s§f %.2f｜収穫 %.1f 貯蔵 %.1f 販売 %d§7｜前回 %s", crop.title(), price(crop),
                    crop.units(harvest[i]), crop.units(total[i]), sold[i], last));
        }
    }
}
