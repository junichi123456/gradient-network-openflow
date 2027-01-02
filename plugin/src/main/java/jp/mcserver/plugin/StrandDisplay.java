package jp.mcserver.plugin;

import jp.mcserver.core.raid.Vec3;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 綻びの織女の糸1本（`raid_species.md` §5）。2点のあいだに細く引き伸ばしたブロック1つで表す。
 *
 * <p>張るときは端から伸び、消すときは細くなって消える。伸び縮みは描画側の補間に任せ、毎tickは送らない。
 */
final class StrandDisplay {

    /** 糸の役ごとの見た目。色だけに頼らないよう、太さも変える。 */
    enum Look {
        /** 無害な糸。細く暗い金。 */
        PLAIN(Material.GOLD_BLOCK, 0.04f, 8, null),
        /** 星が走る糸。白く光る。 */
        STAR(Material.SNOW_BLOCK, 0.10f, 15, Color.fromRGB(0xFF, 0xFA, 0xE6)),
        /** 月が走る糸。青く光る。 */
        MOON(Material.PACKED_ICE, 0.20f, 15, Color.fromRGB(0x7A, 0xB4, 0xFF));

        private final Material material;
        private final float width;
        private final int light;
        /** 輪郭の光。null なら光らせない。 */
        private final Color glow;

        Look(Material material, float width, int light, Color glow) {
            this.material = material;
            this.width = width;
            this.light = light;
            this.glow = glow;
        }
    }

    /** 伸び切るまでと、細って消えるまで（tick）。 */
    private static final int GROW_TICKS = 5;
    private static final int FADE_TICKS = 4;

    private final BlockDisplay entity;
    private final Look look;
    private final Quaternionf turn;
    private final float length;
    private int age;
    private int fading = -1;

    StrandDisplay(World world, Vec3 from, Vec3 to, Look look) {
        this.look = look;
        Vec3 way = to.minus(from);
        this.length = (float) Math.max(0.05, way.length());
        Vec3 unit = way.unit();
        this.turn = new Quaternionf().rotationTo(new Vector3f(0, 1, 0),
                new Vector3f((float) unit.x(), (float) unit.y(), (float) unit.z()));
        this.entity = world.spawn(new Location(world, from.x(), from.y(), from.z(), 0, 0), BlockDisplay.class, e -> {
            e.setBlock(look.material.createBlockData());
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(look.light, look.light));
            e.setViewRange(2.0f);
            if (look.glow != null) {
                e.setGlowing(true);
                e.setGlowColorOverride(look.glow);
            }
            e.setInterpolationDuration(GROW_TICKS);
        });
        shape(look.width, 0.02f);
    }

    private void shape(float width, float long_) {
        Vector3f corner = new Vector3f(-width / 2, 0, -width / 2).rotate(turn);
        entity.setTransformation(new Transformation(corner, turn, new Vector3f(width, long_, width),
                new Quaternionf()));
    }

    /** @return 消え終わったか */
    boolean tick() {
        age++;
        if (fading >= 0) {
            if (++fading > FADE_TICKS + 1) {
                entity.remove();
                return true;
            }
            return false;
        }
        if (age == 2) {
            // 出した直後の tick に変えると、描画側が縮んだ姿を見ないまま伸び切ってしまう
            entity.setInterpolationDelay(0);
            shape(look.width, length);
        }
        return false;
    }

    /** 細くなって消える。 */
    void fade() {
        if (fading < 0) {
            fading = 0;
            entity.setInterpolationDelay(0);
            entity.setInterpolationDuration(FADE_TICKS);
            shape(0.001f, length);
        }
    }

    void remove() {
        entity.remove();
    }
}
