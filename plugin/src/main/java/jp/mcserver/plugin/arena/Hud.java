package jp.mcserver.plugin.arena;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 画面に貼り付いた文字。1人にだけ見える。
 *
 * <p>カメラに乗せた文字表示を「いつもカメラを向く」設定にすると、位置のずらしがカメラの座標で
 * 効く。これで画面の決まった場所に置ける。座標は、画面の中央が 0、上下の端が ±1 である。
 */
final class Hud {

    /** 置き場所。x・y は位置、line は1行の高さ、wide は折り返しの幅（ドット）。 */
    enum Place {
        TIMER(0, .84, .10, 400),
        ONE(-.62, -.86, .19, 400), TWO(.62, -.86, .19, 400),
        ONE_NAME(-.62, -.97, .062, 400), TWO_NAME(.62, -.97, .062, 400),
        BANNER(0, .16, .34, 600), NOTE(0, .06, .085, 600),
        INFO(-1.22, .30, .058, 260), HINT(0, -.99, .052, 700), PANEL(0, 0, .072, 700),
        /** 結果の画面。勝った人を隠さないよう右へ寄せる。 */
        SIDE(.72, 0, .072, 700);

        private boolean boxed() {
            return this == PANEL || this == SIDE || this == INFO;
        }

        private final double x;
        private final double y;
        private final double line;
        private final int wide;

        Place(double x, double y, double line, int wide) {
            this.x = x;
            this.y = y;
            this.line = line;
            this.wide = wide;
        }
    }

    private static final double DEPTH = 1;
    /** 文字表示の1行の高さ（等倍・ブロック）。 */
    private static final double LINE = .25;

    private final Map<Place, TextDisplay> texts = new EnumMap<>(Place.class);
    private final Map<Place, Component> shown = new EnumMap<>(Place.class);
    private double half;

    Hud(Plugin plugin, Player player, Entity camera, double fov) {
        this.half = DEPTH * Math.tan(Math.toRadians(fov / 2));
        Location at = camera.getLocation();
        for (Place place : Place.values()) {
            TextDisplay text = at.getWorld().spawn(at, TextDisplay.class, e -> {
                e.setVisibleByDefault(false);
                e.setPersistent(false);
                e.setBillboard(Display.Billboard.CENTER);
                e.setBrightness(new Display.Brightness(15, 15));
                e.setLineWidth(place.wide);
                e.setShadowed(!place.boxed() || place == Place.INFO);
                e.setBackgroundColor(place == Place.INFO ? Color.fromARGB(0x780b0e1a)
                        : place.boxed() ? Color.fromARGB(0xd80b0e1a) : Color.fromARGB(0));
                e.setAlignment(place.boxed()
                        ? TextDisplay.TextAlignment.LEFT : TextDisplay.TextAlignment.CENTER);
            });
            camera.addPassenger(text);
            player.showEntity(plugin, text);
            texts.put(place, text);
            settle(place, 1);
        }
    }

    /** 視野の設定が変わったので、同じ見た目の大きさになるよう置き直す。 */
    void fov(double fov) {
        half = DEPTH * Math.tan(Math.toRadians(fov / 2));
        for (Place place : Place.values()) {
            settle(place, 1);
        }
        shown.clear();
    }

    private void settle(Place place, int lines) {
        // 空の枠が残らないよう、中身が無いときは潰す
        float scale = lines == 0 ? 0 : (float) (place.line * half / LINE);
        double y = place.y - (place.boxed() ? lines * place.line / 2 : 0);
        texts.get(place).setTransformation(new Transformation(
                new Vector3f((float) (place.x * half), (float) (y * half), (float) -DEPTH),
                new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
    }

    /** 文字を出す。null で消す。同じ内容なら何も送らない。 */
    void show(Place place, Component text) {
        show(place, text, 1);
    }

    void show(Place place, Component text, int lines) {
        if (shown.containsKey(place) && Objects.equals(shown.get(place), text)) {
            return;
        }
        shown.put(place, text);
        TextDisplay e = texts.get(place);
        if (place.boxed()) {
            settle(place, text == null ? 0 : lines);
        }
        e.text(text == null ? Component.empty() : text);
    }

    void clear() {
        for (Place place : Place.values()) {
            show(place, null);
        }
    }

    void remove() {
        texts.values().forEach(Entity::remove);
    }
}
