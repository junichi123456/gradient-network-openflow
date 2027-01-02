package jp.mcserver.plugin;

import jp.mcserver.core.raid.MadKingDefinition;
import jp.mcserver.core.raid.Procession;
import jp.mcserver.core.raid.WeaverDefinition;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 飾り1つぶんの表示（狂王の玉座・幻の兵・矢・石と、葬列の亡者）。骨格には属さず、自分の位置と
 * 向きだけを持つ。
 *
 * <p>描いたモデルを使わないとき（{@code /raid model vanilla}）は、バニラの品で代える。
 */
final class PropDisplay {

    /** 描いた矢の切っ先の向き。 */
    private static final Vector3f TIP = new Vector3f(0, -1, 0);

    private final ItemDisplay entity;
    private float scale;
    private Quaternionf facing = new Quaternionf();
    private final boolean authored = MadKingDefinition.authoredModels();

    PropDisplay(Location at, int modelId) {
        Vanilla vanilla = vanilla(modelId);
        this.scale = authored ? (float) MadKingDefinition.PROP_MODEL_SCALE : vanilla.scale();
        ItemStack stack = authored ? model(modelId) : new ItemStack(vanilla.material());
        this.entity = at.getWorld().spawn(BossRig.upright(at), ItemDisplay.class, e -> {
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setInterpolationDuration(1);
            e.setTeleportDuration(1);
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(2.0f);
        });
        turn(new Quaternionf());
    }

    private record Vanilla(Material material, float scale) {
    }

    private static Vanilla vanilla(int modelId) {
        return switch (modelId) {
            case MadKingDefinition.THRONE_MODEL -> new Vanilla(Material.GOLD_BLOCK, 1.2f);
            case MadKingDefinition.RIDER_MODEL -> new Vanilla(Material.SADDLE, 2.4f);
            case MadKingDefinition.ARROW_MODEL -> new Vanilla(Material.ARROW, 1.2f);
            case MadKingDefinition.STONE_MODEL -> new Vanilla(Material.COBBLESTONE, 2.0f);
            case WeaverDefinition.STAR_MODEL -> new Vanilla(Material.NETHER_STAR, 1.8f);
            case WeaverDefinition.MOON_MODEL -> new Vanilla(Material.PEARLESCENT_FROGLIGHT, 3.4f);
            case WeaverDefinition.COCOON_MODEL -> new Vanilla(Material.COBWEB, 3.6f);
            default -> modelId >= Procession.Shade.PLAIN.model()
                    ? new Vanilla(Material.SKELETON_SKULL, 1.6f)
                    : new Vanilla(MadKingDefinition.RIDER_FRAMES.contains(modelId)
                    ? Material.SADDLE : Material.WITHER_SKELETON_SKULL, 1.6f);
        };
    }

    private static ItemStack model(int modelId) {
        ItemStack stack = new ItemStack(Material.valueOf(MadKingDefinition.MODEL_ITEM));
        ItemMeta meta = stack.getItemMeta();
        meta.setCustomModelData(modelId);
        stack.setItemMeta(meta);
        return stack;
    }

    private void turn(Quaternionf facing) {
        this.facing = facing;
        Quaternionf rotation = authored
                ? BossRig.compensate(new Matrix4f().rotate(facing))
                        .getNormalizedRotation(new Quaternionf())
                : facing;
        entity.setTransformation(new Transformation(new Vector3f(), rotation,
                new Vector3f(scale, scale, scale), new Quaternionf()));
    }

    /** 正面（+Z）を向ける向き（度）。0 が南。 */
    PropDisplay face(double yawDegrees) {
        turn(new Quaternionf().rotateY((float) Math.toRadians(-yawDegrees)));
        return this;
    }

    /** 好きな向きへ、{@code ticks} かけて回す。 */
    void spin(Quaternionf to, int ticks) {
        entity.setInterpolationDelay(0);
        entity.setInterpolationDuration(ticks);
        turn(to);
    }

    /** 切っ先を向ける。 */
    PropDisplay point(Vector direction) {
        turn(new Quaternionf().rotationTo(TIP, new Vector3f((float) direction.getX(),
                (float) direction.getY(), (float) direction.getZ()).normalize()));
        return this;
    }

    /** 別のモデルへ差し替える。バニラの品のときは何もしない。 */
    void show(int modelId) {
        if (authored) {
            entity.setItemStack(model(modelId));
        }
    }

    /** 大きさと向きを、{@code ticks} かけて描画側に変えさせる。 */
    void morph(double size, double yawDegrees, int ticks) {
        entity.setInterpolationDelay(0);
        entity.setInterpolationDuration(ticks);
        scale = (float) size;
        turn(new Quaternionf().rotateY((float) Math.toRadians(-yawDegrees)));
    }

    /** 大きさを保ったまま、{@code ticks} かけて向きだけを変える。 */
    void turnTo(double yawDegrees, int ticks) {
        morph(scale, yawDegrees, ticks);
    }

    /** 向きを保ったまま、{@code ticks} かけて縮める。 */
    void shrink(int ticks) {
        entity.setInterpolationDelay(0);
        entity.setInterpolationDuration(ticks);
        scale = 0.01f;
        turn(facing);
    }

    boolean authored() {
        return authored;
    }

    Location location() {
        return entity.getLocation();
    }

    /** 毎tick動かす。 */
    void move(Location at) {
        entity.setTeleportDuration(1);
        entity.teleport(BossRig.upright(at));
    }

    /** 1回だけ送り、{@code ticks} かけて描画側に動かさせる。通信を増やさない。 */
    void glide(Location at, int ticks) {
        entity.setTeleportDuration(ticks);
        entity.teleport(BossRig.upright(at));
    }

    void remove() {
        entity.remove();
    }
}
