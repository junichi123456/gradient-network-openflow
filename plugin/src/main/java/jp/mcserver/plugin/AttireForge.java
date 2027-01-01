package jp.mcserver.plugin;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.DyedItemColor;
import io.papermc.paper.datacomponent.item.Equippable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import jp.mcserver.core.raid.Attire;
import jp.mcserver.core.raid.RaidDrop;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.SmithingInventory;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * 鍛治型で防具の外装を変える（§12.4）。
 *
 * <p>鍛冶台に<b>鍛治型＋防具か馬鎧＋染料</b>を置くと、性能・耐久・エンチャント・名前はそのままに、
 * 見た目だけが変わった防具ができる。バニラの鎧装飾と同じく、鍛治型は1つ使うごとに無くなる。
 *
 * <p>見た目は品の部品（data component）だけで変えている。プラグインを外しても品は残り、
 * 防具としてそのまま使える。
 */
final class AttireForge implements Listener {

    /** 外装の付け札。値は個体の識別子である。 */
    private static final String TAG = "raid_attire";

    /** 品の説明に足す行の頭。外すときの目印にもする。 */
    private static final String LINE = "§7外装: §6";

    private final Plugin plugin;

    AttireForge(Plugin plugin) {
        this.plugin = plugin;
    }

    /** 鍛冶台が染料を受け付けるよう、組み合わせを登録する。出来上がりは {@link #onSmith} が決める。 */
    void register() {
        List<Material> armor = new ArrayList<>();
        List<Material> dyes = new ArrayList<>();
        for (Material material : Material.values()) {
            if (material.isLegacy() || !material.isItem()) {
                continue;
            }
            if (garment(material).isPresent()) {
                armor.add(material);
            }
        }
        for (DyeColor color : DyeColor.values()) {
            dyes.add(Material.valueOf(color.name() + "_DYE"));
        }
        NamespacedKey key = new NamespacedKey(plugin, "attire");
        plugin.getServer().removeRecipe(key);
        plugin.getServer().addRecipe(new SmithingTransformRecipe(key,
                new ItemStack(Material.IRON_CHESTPLATE),
                new RecipeChoice.MaterialChoice(Material.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE),
                new RecipeChoice.MaterialChoice(armor), new RecipeChoice.MaterialChoice(dyes)));
    }

    void unregister() {
        plugin.getServer().removeRecipe(new NamespacedKey(plugin, "attire"));
    }

    private static Optional<Attire.Garment> garment(Material material) {
        return Attire.garment(material.getKey().getKey());
    }

    /** 染料の色。染料でなければ null。 */
    static Color dye(ItemStack stack) {
        String name = stack == null ? "" : stack.getType().name();
        if (!name.endsWith("_DYE")) {
            return null;
        }
        return DyeColor.valueOf(name.substring(0, name.length() - 4)).getColor();
    }

    /** その品にかかっている外装。無ければ null。 */
    Attire of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        String id = stack.getPersistentDataContainer()
                .get(new NamespacedKey(plugin, TAG), PersistentDataType.STRING);
        return id == null ? null : Attire.of(id).orElse(null);
    }

    /** 防具に外装をかける。防具でなければ null。すでに別の外装があれば置き換える。 */
    ItemStack dress(ItemStack armor, Attire attire, Color dye) {
        return garment(armor.getType()).map(garment -> dress(armor, garment, attire, dye)).orElse(null);
    }

    /**
     * 個体が落とした馬鎧に、その個体の外装をかける。ほかの品はそのまま返す。
     *
     * <p>性能はもとの馬鎧のままだが、地の色だけは個体の色にする。「個体の馬鎧」として渡す品なので、
     * ダイヤの色をしていると誰の馬鎧か分からない。鍛治型で仕立て直すと、素材の色に戻る。
     */
    ItemStack trophy(ItemStack stack) {
        if (!"horse_armor".equals(RaidLoot.idOf(stack, plugin))) {
            return stack;
        }
        return Attire.of(String.valueOf(RaidLoot.speciesOf(stack, plugin)))
                .map(attire -> dress(stack, new Attire.Garment(attire.ownPlate(), Attire.Piece.BODY), attire,
                        Color.fromRGB(attire.ownDye()))).orElse(stack);
    }

    private ItemStack dress(ItemStack armor, Attire.Garment garment, Attire attire, Color dye) {
        ItemStack made = undress(armor);
        made.setAmount(1);
        ItemMeta meta = made.getItemMeta();
        List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        lore.add(LINE + attire.title());
        meta.setLore(lore);
        meta.getPersistentDataContainer()
                .set(new NamespacedKey(plugin, TAG), PersistentDataType.STRING, attire.id());
        made.setItemMeta(meta);

        Equippable worn = made.getData(DataComponentTypes.EQUIPPABLE);
        if (worn != null) {
            // 兜は体に沿う絵を外す。絵が無いと、クライアントは品のモデルそのものを頭にかぶせて描く
            made.setData(DataComponentTypes.EQUIPPABLE, worn.toBuilder().assetId(
                    worn.slot() == EquipmentSlot.HEAD ? null : raid(attire.asset(garment.plate(), garment.piece()))));
        }
        made.setData(DataComponentTypes.ITEM_MODEL, raid(attire.itemModel(garment.plate(), garment.piece())));
        made.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                .addColor(Color.fromRGB(garment.plate().tint())));
        if (dye != null) {
            made.setData(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(dye));
        }
        made.unsetData(DataComponentTypes.TRIM);
        return made;
    }

    /** 外装を外し、もとの見た目へ戻した写しを返す。外装が無ければ写しだけを返す。 */
    private ItemStack undress(ItemStack stack) {
        ItemStack made = stack.clone();
        if (of(stack) == null) {
            return made;
        }
        made.resetData(DataComponentTypes.EQUIPPABLE);
        made.resetData(DataComponentTypes.ITEM_MODEL);
        made.resetData(DataComponentTypes.CUSTOM_MODEL_DATA);
        if (!made.getType().name().startsWith("LEATHER_")) {
            made.resetData(DataComponentTypes.DYED_COLOR);
        }
        ItemMeta meta = made.getItemMeta();
        if (meta.hasLore()) {
            List<String> lore = new ArrayList<>(meta.getLore());
            lore.removeIf(line -> line.startsWith(LINE));
            meta.setLore(lore.isEmpty() ? null : lore);
        }
        meta.getPersistentDataContainer().remove(new NamespacedKey(plugin, TAG));
        made.setItemMeta(meta);
        return made;
    }

    private static NamespacedKey raid(String path) {
        return new NamespacedKey("raid", path);
    }

    /**
     * 鍛冶台の出来上がりを決める。
     *
     * <ul>
     *   <li>鍛治型＋防具＋染料 … 外装をかける</li>
     *   <li>鍛治型＋鉱石 … 何もできない。見た目に借りている「静寂」の装飾が付くのを防ぐ</li>
     *   <li>ふつうの「静寂」の型＋染料 … 何もできない</li>
     *   <li>外装のある防具にふつうの装飾を付ける … 外装が外れて装飾が付く</li>
     *   <li>外装のあるダイヤの防具をネザライトにする … 外装も染料も保ち、地の色が変わる</li>
     * </ul>
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onSmith(PrepareSmithingEvent event) {
        SmithingInventory table = event.getInventory();
        ItemStack template = table.getInputTemplate();
        ItemStack armor = table.getInputEquipment();
        Color dye = dye(table.getInputMineral());
        boolean ours = "smithing_template".equals(RaidLoot.idOf(template, plugin));
        if (ours || dye != null) {
            Attire attire = ours ? Attire.of(String.valueOf(RaidLoot.speciesOf(template, plugin))).orElse(null)
                    : null;
            event.setResult(attire == null || dye == null || armor == null ? null
                    : dress(armor, attire, dye));
            return;
        }
        ItemStack result = event.getResult();
        Attire worn = of(result);
        if (worn == null) {
            return;
        }
        if (result.hasData(DataComponentTypes.TRIM)) {
            event.setResult(undress(result));
        } else {
            DyedItemColor color = result.getData(DataComponentTypes.DYED_COLOR);
            event.setResult(dress(result, worn, color == null ? null : color.color()));
        }
    }

    // ------------------------------------------------------------------ 確認用

    /** その個体の鍛治型。 */
    ItemStack template(Attire attire, int amount) {
        ItemStack made = RaidLoot.build(RaidDrop.roll(new java.util.Random(), attire.id()).stream()
                .filter(grant -> grant.id().equals("smithing_template")).findFirst().orElseThrow(),
                attire.id(), plugin);
        made.setAmount(amount);
        return made;
    }

    /** その個体が落とす馬鎧。 */
    ItemStack trophy(Attire attire) {
        java.util.Random random = new java.util.Random();
        return trophy(RaidLoot.build(java.util.stream.Stream.generate(() -> RaidDrop.roll(random, attire.id()))
                .flatMap(List::stream).filter(grant -> grant.id().equals("horse_armor")).findFirst().orElseThrow(),
                attire.id(), plugin));
    }

    /** 4部位の一式（兜・胸当て・脚・靴の順）。素材の名前が違えば null。 */
    ItemStack[] suit(Attire attire, String plate, Color dye) {
        ItemStack[] made = new ItemStack[4];
        for (int i = 0; i < made.length; i++) {
            made[i] = made(attire, plate, Attire.Piece.values()[i], dye);
            if (made[i] == null) {
                return null;
            }
        }
        return made;
    }

    /** 仕立て済みの1品。その素材に、その部位の品が無ければ null。 */
    ItemStack made(Attire attire, String plate, Attire.Piece piece, Color dye) {
        Material material = Material.matchMaterial((plate + "_" + piece.suffix()).toUpperCase(Locale.ROOT));
        return material == null || garment(material).isEmpty() ? null
                : dress(new ItemStack(material), attire, dye);
    }
}
