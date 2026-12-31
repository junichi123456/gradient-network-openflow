package jp.mcserver.plugin;

import java.util.ArrayList;
import java.util.List;
import jp.mcserver.core.raid.Attire;
import jp.mcserver.core.raid.RaidDrop;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * ドロップ品を実際の品に組み立てる（§12.4）。
 *
 * <p><b>品の正体は付け札（PersistentDataContainer）で持つ。</b>見た目に使うバニラの品を
 * 差し替えても、複製の禁止や配布の処理は書き換えずに済む。
 *
 * <p><b>品の土台にはバニラの品を借りている。</b>鍛治型は「静寂」の装飾の型を土台にし、
 * 絵だけを差し替えてある。使い道（外装を変える）は {@link AttireForge} が受け持つ。
 * 旗模様はまだ借り物の絵のままで、本物の模様を足すにはデータパックが要る。
 */
final class RaidLoot {

    private RaidLoot() {
    }

    /** 付け札の名前。値はドロップ品の識別子である。 */
    static final String TAG = "raid_drop";

    /** 許可証がどの個体に挑むものかを示す付け札の名前。 */
    static final String SPECIES_TAG = "raid_species";

    static NamespacedKey key(Plugin plugin) {
        return new NamespacedKey(plugin, TAG);
    }

    /**
     * 見た目に借りるバニラの品。
     *
     * <p>版のあいだで消えない品だけを選んである。新しい版で足された品を使うと、
     * 手元のサーバーの版によってはビルドが通らない。
     */
    private static Material base(String id, String species) {
        return switch (id) {
            case "banner_pattern" -> Material.SKULL_BANNER_PATTERN;
            case "smithing_template" -> Material.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE;
            case "solo_permit" -> Material.PAPER;
            // 「通常と同等」なので、性能はバニラの馬鎧そのままである
            case "horse_armor" -> Material.DIAMOND_HORSE_ARMOR;
            // 騎士は骨である。虚刃の衛士と狂王は生前が人間だったため、人の頭を借りる
            // 不帰の巡礼者は顔を見せないので、頭の代わりに編笠を落とす
            case "trophy_head" -> switch (species) {
                case "knight" -> Material.WITHER_SKELETON_SKULL;
                case "pilgrim" -> Material.LEATHER_HELMET;
                case null, default -> Material.PLAYER_HEAD;
            };
            default -> Material.PAPER;
        };
    }

    /** 品の説明。性能を持たないことが分かるようにする。 */
    private static List<String> lore(String id, String species) {
        String proof = "§7" + RaidDrop.bossName(species) + "の討伐の証";
        return switch (id) {
            case "banner_pattern" -> List.of(proof, "§8旗に織り込める");
            case "smithing_template" -> List.of(proof,
                    "§7鍛冶台で防具と染料に合わせると、外装が変わる",
                    "§8地の色は防具の素材、飾りの色は染料で決まる。性能は変わらない",
                    "§c複製できない", "§84部位を揃えるには4度討たねばならない");
            case "solo_permit" -> List.of("§7" + RaidDrop.bossName(species) + "への単身討伐に挑める",
                    "§8開催期間の外でも使える／ソロ限定");
            case "horse_armor" -> List.of(proof, "§8性能は通常の馬鎧と同等");
            case "trophy_head" -> List.of(proof, "§8装飾。性能は持たない");
            default -> List.of(proof);
        };
    }

    /** 1つぶんの品を組み立てる。 */
    static ItemStack build(RaidDrop.Grant grant, String species, Plugin plugin) {
        ItemStack stack = new ItemStack(base(grant.id(), species), grant.amount());
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.setDisplayName("§6" + grant.displayName());
        meta.setLore(new ArrayList<>(lore(grant.id(), species)));
        meta.getPersistentDataContainer()
                .set(key(plugin), PersistentDataType.STRING, grant.id());
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, SPECIES_TAG),
                PersistentDataType.STRING, species);
        if (grant.id().equals("smithing_template")) {
            Attire.of(species).ifPresent(attire ->
                    meta.setItemModel(new NamespacedKey("raid", attire.templateModel())));
        }
        stack.setItemMeta(meta);
        return stack;
    }

    /** その品を落とした個体の識別子。付け札の無い古い品では null。 */
    static String speciesOf(ItemStack stack, Plugin plugin) {
        ItemMeta meta = stack == null ? null : stack.getItemMeta();
        return meta == null ? null : meta.getPersistentDataContainer()
                .get(new NamespacedKey(plugin, SPECIES_TAG), PersistentDataType.STRING);
    }

    /** その品がドロップ品なら識別子を返す。違えば null。 */
    static String idOf(ItemStack stack, Plugin plugin) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return null;
        }
        return meta.getPersistentDataContainer()
                .get(key(plugin), PersistentDataType.STRING);
    }

    /**
     * 渡す。<b>持ち物が満杯でも落とす</b>。
     *
     * <p>確定贈与であるため、受け取れずに消えることがあってはならない。
     */
    static void give(Player player, ItemStack stack) {
        player.getInventory().addItem(stack).values()
                .forEach(left -> player.getWorld().dropItemNaturally(
                        player.getLocation(), left));
    }
}
