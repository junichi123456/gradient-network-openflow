package jp.mcserver.plugin.arena;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jp.mcserver.core.arena.Fighter;
import jp.mcserver.core.arena.Poses;
import jp.mcserver.core.arena.State;
import jp.mcserver.core.raid.ArenaFigure;
import jp.mcserver.core.raid.Vec3;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** ファイター1人の体。部品ごとに表示用の実体を1つ持ち、毎tick置き直す。 */
final class Body {

    /** 表示用アイテムは、描くときにモデルが半回転する。それを打ち消す。 */
    private static final Quaternionf BACK = new Quaternionf().rotateY((float) Math.PI);
    private static final int WA = 8;
    private static final int SPIN = 18;
    private static final int ROLL = 19;

    private final ArenaFigure figure;
    private final Map<String, ItemDisplay> parts = new HashMap<>();
    private float[] shown;
    private float[] from;
    private String key = "";
    private int blend;
    private int blendLength;
    private int lastFrame;
    private double time;
    private boolean hidden = true;
    private Color glow;

    Body(Location origin, int chr) {
        figure = figure(chr);
        for (ArenaFigure.Piece piece : figure.pieces()) {
            parts.put(piece.name(), display(origin, piece.model()));
        }
    }

    /** そのキャラの体の組み立て方。見た目があるのは、いまのところ2人だけである。 */
    static ArenaFigure figure(int chr) {
        double length = jp.mcserver.core.arena.FighterType.ALL[chr].len;
        return switch (chr) {
            case 0 -> ArenaFigure.lance(length);
            case 1 -> ArenaFigure.sword(length);
            default -> throw new IllegalArgumentException("まだ体の無いキャラ: " + chr);
        };
    }

    static ItemDisplay display(Location origin, int model) {
        ItemStack stack = new ItemStack(Material.PAPER);
        ItemMeta meta = stack.getItemMeta();
        meta.setCustomModelData(model);
        stack.setItemMeta(meta);
        return origin.getWorld().spawn(origin, ItemDisplay.class, e -> {
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(4);
            e.setInterpolationDuration(1);
            hide(e);
        });
    }

    static void hide(ItemDisplay e) {
        e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(),
                new Quaternionf()));
    }

    /** 1コマぶん姿勢を進める。切り替わりは数コマかけて混ぜる。 */
    void step(Fighter f) {
        time += 1 / 60.0;
        String now = f.state + (f.move == null ? "" : f.move.id);
        float[] to = Poses.of(f);
        if (shown == null) {
            shown = to;
        }
        if (!now.equals(key) || f.move != null && f.sf <= 1 && lastFrame > 2) {
            key = now;
            from = shown.clone();
            blend = 0;
            blendLength = switch (f.state) {
                case ATTACK -> 3;
                case HIT, HELD, THROW, STEP -> 2;
                case WIN, LOSE -> 1;
                default -> 6;
            };
        }
        lastFrame = f.sf;
        if (blend < blendLength) {
            if (f.hitlag == 0) {
                blend++;
            }
            for (int n : new int[] {WA, SPIN, ROLL}) {
                from[n] = (float) (to[n] + Math.IEEEremainder(from[n] - to[n], 360));
            }
            shown = Poses.mix(from, to, blend / (double) blendLength);
        } else {
            shown = to;
        }
        figure.sway((f.x - f.px) * f.face, f.y - f.py, shown[2], time);
    }

    /** 武器の線。軌跡を描くのに使う。 */
    float[] pose() {
        return shown;
    }

    /** いまの姿勢を画面へ送る。 */
    void draw(Fighter f, boolean shakes) {
        boolean gone = f.state == State.DEAD || f.state == State.ATTACK
                && f.move.blinkMode != null && f.sf >= f.move.blinkA && f.sf <= f.move.blinkB;
        if (gone) {
            if (!hidden) {
                parts.values().forEach(e -> {
                    e.setInterpolationDuration(0);
                    hide(e);
                });
                hidden = true;
            }
            return;
        }
        if (hidden) {
            figure.reset();
        }
        double shake = shakes && f.hitlag > 0 && f.state == State.HIT
                ? (f.hitlag / 3 % 2 == 0 ? .07 : -.07) : 0;
        List<ArenaFigure.Placed> placed = figure.solve(shown, f.face);
        for (ArenaFigure.Placed at : placed) {
            ItemDisplay e = parts.get(at.part());
            if (e == null) {
                continue;
            }
            // 消えていたあとは、前の場所から滑ってこないようにその場へ出す
            e.setInterpolationDuration(hidden ? 0 : 1);
            e.setInterpolationDelay(0);
            e.setTransformation(new Transformation(
                    new Vector3f((float) (f.x + shake + at.at().x()), (float) (f.y + at.at().y()),
                            (float) at.at().z()),
                    rotation(at.x(), at.y(), at.z()), vector(at.scale()), new Quaternionf()));
        }
        hidden = false;
    }

    static Quaternionf rotation(Vec3 x, Vec3 y, Vec3 z) {
        return new Quaternionf().setFromNormalized(new Matrix3f(vector(x), vector(y), vector(z)))
                .mul(BACK);
    }

    static Vector3f vector(Vec3 v) {
        return new Vector3f((float) v.x(), (float) v.y(), (float) v.z());
    }

    /** 輪郭を光らせる。null で消す。 */
    void glow(Color color) {
        if (java.util.Objects.equals(color, glow)) {
            return;
        }
        glow = color;
        for (ItemDisplay e : parts.values()) {
            e.setGlowColorOverride(color);
            e.setGlowing(color != null);
        }
    }

    int weaponModel() {
        return figure.weaponModel();
    }

    double weaponScale(double length) {
        return figure.weaponScale(length);
    }

    void remove() {
        parts.values().forEach(Entity::remove);
    }
}
