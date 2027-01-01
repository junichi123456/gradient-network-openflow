package jp.mcserver.plugin.arena;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jp.mcserver.plugin.Glide;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 飛び道具・亡者・糸など、対戦のあいだだけ出る物の表示。
 *
 * <p>描くたびに「いまある物」をすべて言い直してもらい、言われなかった物は隠して次に使い回す。
 * 呼ぶ側は出し入れの後始末をしなくてよい。
 */
final class Props {

    private static final class Prop {
        final String shape;
        final Display entity;
        boolean used;

        Prop(String shape, Display entity) {
            this.shape = shape;
            this.entity = entity;
        }
    }

    private final Location origin;
    private final Map<Object, Prop> shown = new HashMap<>();
    private final Map<String, List<Prop>> spare = new HashMap<>();

    Props(Location origin) {
        this.origin = origin;
    }

    /** これから「いまある物」を言い直す。 */
    void begin() {
        shown.values().forEach(p -> p.used = false);
    }

    /** 言われなかった物を隠す。 */
    void end() {
        for (var it = shown.values().iterator(); it.hasNext(); ) {
            Prop p = it.next();
            if (!p.used) {
                it.remove();
                hide(p);
            }
        }
    }

    private void hide(Prop p) {
        if (p.entity instanceof TextDisplay text) {
            text.setBackgroundColor(Color.fromARGB(0));
        }
        p.entity.setGlowing(false);
        Glide.to(p.entity, new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(),
                new Quaternionf()), 0);
        spare.computeIfAbsent(p.shape, k -> new ArrayList<>()).add(p);
    }

    private Display take(Object key, String shape, java.util.function.Supplier<Display> fresh,
                         Transformation to) {
        Prop p = shown.get(key);
        if (p != null && !p.shape.equals(shape)) {
            shown.remove(key);
            hide(p);
            p = null;
        }
        boolean first = p == null;
        if (first) {
            List<Prop> left = spare.get(shape);
            p = left == null || left.isEmpty() ? new Prop(shape, fresh.get()) : left.removeLast();
            shown.put(key, p);
        }
        p.used = true;
        // 出したときは、前の場所から滑ってこないようにその場へ置く
        Glide.to(p.entity, to, first ? 0 : 1);
        return p.entity;
    }

    /** リソースパックのモデルを置く。 */
    Display model(Object key, int model, double x, double y, double z, Quaternionf turn,
                  double sx, double sy, double sz) {
        return take(key, "m" + model, () -> Body.display(origin, model), new Transformation(
                new Vector3f((float) x, (float) y, (float) z), turn,
                new Vector3f((float) sx, (float) sy, (float) sz), new Quaternionf()));
    }

    /** ブロックの直方体を、中心と寸法で置く。 */
    void block(Object key, Material material, double x, double y, double z, double sx, double sy,
               double sz) {
        take(key, material.name(), () -> origin.getWorld().spawn(origin, BlockDisplay.class, e -> {
            e.setBlock(material.createBlockData());
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(13, 15));
            e.setViewRange(4);
            e.setInterpolationDuration(1);
        }), new Transformation(new Vector3f((float) (x - sx / 2), (float) (y - sy / 2),
                (float) (z - sz / 2)), new Quaternionf(),
                new Vector3f((float) sx, (float) sy, (float) sz), new Quaternionf()));
    }

    /** 光る帯を、2点の間に張る。 */
    void band(Object key, double x0, double y0, double x1, double y1, double z, double width,
              int color, double alpha) {
        double angle = Math.atan2(y1 - y0, x1 - x0);
        double length = Math.hypot(x1 - x0, y1 - y0);
        int a = (int) (255 * alpha);
        if (length < .01 || a < 26) {
            return; // 薄すぎる色は描かれない
        }
        // 空白1文字の背景を、左下の角から 長さ×幅 の四角形へ合わせる
        double side = .4 * length;
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);
        TextDisplay e = (TextDisplay) take(key, "band", () -> origin.getWorld()
                .spawn(origin, TextDisplay.class, t -> {
                    t.text(Component.text(" "));
                    t.setPersistent(false);
                    t.setBrightness(new Display.Brightness(15, 15));
                    t.setViewRange(4);
                    t.setBackgroundColor(Color.fromARGB(0));
                    t.setInterpolationDuration(1);
                }), new Transformation(new Vector3f((float) (x0 + cos * side + sin * width / 2),
                (float) (y0 + sin * side - cos * width / 2), (float) z),
                new Quaternionf().rotateZ((float) angle),
                new Vector3f((float) (length * 8), (float) (width * 4), 1), new Quaternionf()));
        Color to = Color.fromARGB(Math.min(a, 255) << 24 | color);
        if (!to.equals(e.getBackgroundColor())) {
            e.setBackgroundColor(to);
        }
    }

    /** ぼんやりした光の玉。菱形を2枚重ねる。 */
    void orb(Object key, double x, double y, double z, double wide, double high, double turn,
             int color, double alpha) {
        for (int n = 0; n < 2; n++) {
            double a = turn + Math.PI / 4 * n;
            double lx = Math.cos(a) * wide / 2;
            double ly = Math.sin(a) * high / 2;
            band(List.of(key, n), x - lx, y - ly, x + lx, y + ly, z + n * .01,
                    Math.min(wide, high) * .9, color, alpha);
        }
    }

    void clear() {
        begin();
        end();
    }

    void remove() {
        shown.values().forEach(p -> p.entity.remove());
        shown.clear();
        spare.values().forEach(list -> list.forEach(p -> p.entity.remove()));
        spare.clear();
    }

    int size() {
        return shown.size() + spare.values().stream().mapToInt(List::size).sum();
    }
}
