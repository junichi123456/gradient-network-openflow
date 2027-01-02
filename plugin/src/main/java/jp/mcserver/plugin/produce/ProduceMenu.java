package jp.mcserver.plugin.produce;

import java.util.ArrayList;
import java.util.List;
import jp.mcserver.core.produce.Crop;
import jp.mcserver.core.produce.Sale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * 売却の画面。作物の絵を押すと、手持ちからそのまま引き取る。
 *
 * <p>画面へ品を移さないので、途中で閉じても落ちても品は失われない。
 */
final class ProduceMenu implements Listener {

    private static final int FIRST = 9;
    private static final int ALL = 22;
    private static final int STACK = 64;

    private final ProduceModule module;

    ProduceMenu(ProduceModule module) {
        this.module = module;
    }

    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    void open(Player player) {
        Holder holder = new Holder();
        holder.inventory = Bukkit.createInventory(holder, 27, Component.text("世界政府 作物買取所"));
        draw(player, holder.inventory);
        player.openInventory(holder.inventory);
    }

    private void draw(Player player, Inventory view) {
        int room = module.room(player);
        view.setItem(4, icon(Material.EXPERIENCE_BOTTLE, "今日の買取",
                line("受け取れる残り " + String.format("%,d", room) + " / " + String.format("%,d", Sale.DAILY_CAP) + " exp", NamedTextColor.GREEN),
                line("次の価格改定 " + module.nextText(), NamedTextColor.GRAY)));
        int worth = 0;
        for (Crop crop : Crop.values()) {
            Hold hold = Hold.of(player, crop);
            Sale one = plan(player, crop, hold, STACK);
            Sale all = plan(player, crop, hold, Integer.MAX_VALUE);
            worth += all.exp();
            List<Component> lore = new ArrayList<>();
            lore.add(line(String.format("1個 %.2f exp", module.price(crop)), NamedTextColor.GOLD).append(module.trend(crop)));
            if (crop == Crop.MELON) {
                lore.add(line("薄切りは9つで1個", NamedTextColor.DARK_GRAY));
            } else if (crop == Crop.WHEAT) {
                lore.add(line("干し草の俵は1つで9個", NamedTextColor.DARK_GRAY));
            }
            if (all.empty()) {
                lore.add(line(room == 0 ? "今日の上限に届きました" : "売れる手持ちがありません", NamedTextColor.DARK_GRAY));
            } else {
                lore.add(line("左クリック: " + one.units() + "個売る（" + String.format("%,d", one.exp()) + " exp）", NamedTextColor.WHITE));
                lore.add(line("右クリック: 全部売る（" + String.format("%,d", all.units()) + "個 / " + String.format("%,d", all.exp()) + " exp）", NamedTextColor.WHITE));
            }
            view.setItem(FIRST + crop.ordinal(), icon(picture(crop), crop.title(), lore.toArray(Component[]::new)));
        }
        view.setItem(ALL, icon(Material.HOPPER, "作物をすべて売る",
                line("最大 " + String.format("%,d", Math.min(worth, room)) + " exp", NamedTextColor.WHITE)));
    }

    private static Material picture(Crop crop) {
        return Material.valueOf(crop.name());
    }

    private static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack icon(Material type, String title, Component... lore) {
        ItemStack item = new ItemStack(type);
        item.editMeta(meta -> {
            meta.displayName(line(title, NamedTextColor.YELLOW));
            meta.lore(List.of(lore));
        });
        return item;
    }

    // ------------------------------------------------------------ 手持ち

    /** 売れる手持ちの数。名前や形質の付いた品は、間違って売らないよう数えない。 */
    private record Hold(int loose, int packed) {

        static Hold of(Player player, Crop crop) {
            int loose = 0;
            int packed = 0;
            for (ItemStack item : player.getInventory().getStorageContents()) {
                Crop.Share share = share(item);
                if (share != null && share.crop() == crop) {
                    if (share.pieces() > 1) {
                        packed += item.getAmount();
                    } else {
                        loose += item.getAmount();
                    }
                }
            }
            return new Hold(loose, packed);
        }
    }

    private static Crop.Share share(ItemStack item) {
        return item == null || item.isEmpty() || item.hasItemMeta() ? null : Crop.of(item.getType().name());
    }

    private Sale plan(Player player, Crop crop, Hold hold, int limit) {
        return Sale.plan(crop, hold.loose(), hold.packed(), limit, module.price(crop), module.room(player));
    }

    private int sell(Player player, Crop crop, int limit) {
        Sale sale = plan(player, crop, Hold.of(player, crop), limit);
        if (sale.empty() || !module.record(player, crop, sale)) {
            return 0;
        }
        take(player, crop, sale);
        player.giveExp(sale.exp(), false);
        player.sendMessage(Component.text(crop.title() + " " + String.format("%,d", sale.units()) + "個を "
                + String.format("%,d", sale.exp()) + " exp で売りました", NamedTextColor.GREEN));
        return sale.exp();
    }

    private static void take(Player player, Crop crop, Sale sale) {
        int loose = sale.loose();
        int packed = sale.packed();
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            Crop.Share share = share(contents[i]);
            if (share == null || share.crop() != crop) {
                continue;
            }
            int cut = Math.min(contents[i].getAmount(), share.pieces() > 1 ? packed : loose);
            if (share.pieces() > 1) {
                packed -= cut;
            } else {
                loose -= cut;
            }
            contents[i] = cut == contents[i].getAmount() ? null : contents[i].asQuantity(contents[i].getAmount() - cut);
        }
        player.getInventory().setStorageContents(contents);
    }

    // ------------------------------------------------------------ 操作

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != holder.inventory
                || !(event.isLeftClick() || event.isRightClick())) {
            return;
        }
        int slot = event.getSlot();
        int got = 0;
        if (slot == ALL) {
            for (Crop crop : Crop.values()) {
                got += sell(player, crop, Integer.MAX_VALUE);
            }
        } else if (slot >= FIRST && slot < FIRST + Crop.values().length) {
            got = sell(player, Crop.values()[slot - FIRST], event.isRightClick() ? Integer.MAX_VALUE : STACK);
        } else {
            return;
        }
        player.playSound(player.getLocation(), got > 0 ? "entity.experience_orb.pickup" : "entity.villager.no", 0.6f, 1);
        draw(player, holder.inventory);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Holder) {
            event.setCancelled(true);
        }
    }
}
