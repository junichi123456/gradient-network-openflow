package jp.mcserver.plugin.arena;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.joml.Matrix4f;

/**
 * 光る板で描く演出（武器の軌跡・当たった火花・輪・光の柱）。
 *
 * <p>文字表示の背景は好きな色と透明度の四角形になる。これを並べて使い回す。数に上限があり、
 * 足りなければ古いものから使う。
 */
final class Sparks {

    private static final int LIMIT = 128;

    /** 空白1文字の背景を、原点から 1×1 の四角形へ合わせる。 */
    private static final Matrix4f UNIT = new Matrix4f().translate(.4f, 0, 0).scale(8, 4, 1);

    private static final class Quad {
        TextDisplay entity;
        double x;
        double y;
        double z;
        double ux;
        double uy;
        double vx;
        double vy;
        double dx;
        double dy;
        double grow;
        double thin;
        int age;
        int life;
        int color;
        double alpha;
        boolean live;
        boolean ring;
    }

    private final Location origin;
    private final List<Quad> quads = new ArrayList<>();
    private int next;

    Sparks(Location origin) {
        this.origin = origin;
    }

    /**
     * 板を1枚出す。中心 (x,y)、長さの向き (ux,uy)、幅の向き (vx,vy)。どれも差し渡しで渡す。
     *
     * @param grow 1コマごとに長さへ掛ける倍率
     * @param thin 1コマごとに幅へ掛ける倍率
     */
    private Quad add(double x, double y, double z, double ux, double uy, double vx, double vy,
                     int color, double alpha, int life, double grow, double thin) {
        Quad q;
        if (quads.size() < LIMIT && quads.stream().allMatch(o -> o.live)) {
            q = new Quad();
            q.entity = origin.getWorld().spawn(origin, TextDisplay.class, e -> {
                e.text(net.kyori.adventure.text.Component.text(" "));
                e.setPersistent(false);
                e.setBrightness(new Display.Brightness(15, 15));
                e.setViewRange(4);
                e.setBackgroundColor(Color.fromARGB(0));
                e.setTransformationMatrix(new Matrix4f().scale(0));
            });
            quads.add(q);
        } else {
            do {
                q = quads.get(next++ % quads.size());
            } while (q.live && quads.stream().anyMatch(o -> !o.live));
        }
        // 裏向きの板は描かれない。表がカメラを向く順に並べる
        boolean back = ux * vy - uy * vx < 0;
        q.x = x;
        q.y = y;
        q.z = z;
        q.ux = back ? -ux : ux;
        q.uy = back ? -uy : uy;
        q.vx = vx;
        q.vy = vy;
        q.dx = 0;
        q.dy = 0;
        q.grow = grow;
        q.thin = thin;
        q.age = 0;
        q.life = life;
        q.color = color;
        q.alpha = alpha;
        q.live = true;
        q.ring = false;
        return q;
    }

    /** 武器が通った跡。前のコマの線 (a→b) と今のコマの線 (c→d) の間を塗る。 */
    void trail(double ax, double ay, double bx, double by, double cx, double cy, double dx,
               double dy, int color) {
        double ux = (bx - ax + dx - cx) / 2;
        double uy = (by - ay + dy - cy) / 2;
        // 先端の動きを幅にする。根元は重なるが、根元ほど動かないので目立たない
        double vx = (cx - ax + dx - bx) / 2;
        double vy = (cy - ay + dy - by) / 2;
        if (Math.abs(ux * vy - uy * vx) < .004) {
            return;
        }
        add((ax + bx + cx + dx) / 4, (ay + by + cy + dy) / 4, .06, ux, uy, vx * 1.04, vy * 1.04,
                color, .5, 11, 1, 1);
    }

    /** 放射状の火花。 */
    void burst(double x, double y, int color, int count, double length, int life) {
        double turn = Math.random() * Math.PI;
        for (int n = 0; n < count; n++) {
            double a = turn + Math.PI * 2 * n / count + (Math.random() - .5) * .5;
            double l = length * (.6 + Math.random() * .8);
            Quad q = line(x + Math.cos(a) * l * .5, y + Math.sin(a) * l * .5, a, l, l * .05 + .02,
                    color, .95, life);
            q.dx = Math.cos(a) * l * .09;
            q.dy = Math.sin(a) * l * .09;
        }
    }

    private Quad line(double x, double y, double angle, double length, double width, int color,
                      double alpha, int life) {
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        return add(x, y, .5, c * length, s * length, -s * width, c * width, color, alpha, life,
                .97, .9);
    }

    /** 中心の光。菱形を2枚重ねる。 */
    void flash(double x, double y, int color, double size, int life) {
        for (int n = 0; n < 2; n++) {
            double a = Math.PI / 4 * n + Math.PI / 4;
            Quad q = line(x, y, a, size, size, color, .55, life);
            q.grow = .93;
            q.thin = .93;
        }
    }

    /** 広がる輪。 */
    void ring(double x, double y, int color, double radius, int life) {
        ring(x, y, color, radius, life, 1, 1.045);
    }

    /** 床に広がる輪。横から見た輪なので、縦につぶす。 */
    void floor(double x, double y, int color, double radius, int life) {
        ring(x, y, color, radius, life, .1, 1.045);
    }

    /** 外から集まってくる輪。 */
    void gather(double x, double y, int color, double radius, int life) {
        ring(x, y, color, radius * .1, life, 1, .91);
    }

    private void ring(double x, double y, int color, double radius, int life, double flat,
                      double grow) {
        int sides = 12;
        double start = radius / Math.pow(grow, life);
        for (int n = 0; n < sides; n++) {
            double a = Math.PI * 2 * n / sides;
            double side = 2 * start * Math.tan(Math.PI / sides);
            double ux = -Math.sin(a) * side;
            double uy = Math.cos(a) * side * flat;
            double length = Math.hypot(ux, uy);
            Quad q = add(x, y, .45, ux, uy, uy / length * .12 * Math.sqrt(flat),
                    -ux / length * .12 * Math.sqrt(flat), color, .8, life, grow, 1);
            // 中心からの隔たりも一緒に広げる
            q.ring = true;
            q.dx = Math.cos(a) * start;
            q.dy = Math.sin(a) * start * flat;
        }
    }

    /** 光の柱。場外へ飛ばされたときと、戻ってきたとき。 */
    void beam(double x, double y, double angle, double width, double length, int color, int life) {
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        for (int n = 0; n < 2; n++) {
            double w = width * (n == 0 ? 1 : .4);
            add(x + c * length / 2, y + s * length / 2, .3 + n * .05, c * length, s * length,
                    -s * w, c * w, n == 0 ? color : 0xffffff, n == 0 ? .5 : .8, life, 1, .965);
        }
    }

    /** コマを進める。 */
    void step(int frames) {
        for (Quad q : quads) {
            if (q.live) {
                q.age += frames;
            }
        }
    }

    /** 画面へ送る。1tickに1回でよい。 */
    void draw() {
        for (Quad q : quads) {
            if (!q.live) {
                continue;
            }
            if (q.age >= q.life) {
                q.live = false;
                q.entity.setBackgroundColor(Color.fromARGB(0));
                continue;
            }
            double grow = Math.pow(q.grow, q.age);
            double thin = Math.pow(q.thin, q.age);
            double x = q.x + (q.ring ? q.dx * grow : q.dx * q.age);
            double y = q.y + (q.ring ? q.dy * grow : q.dy * q.age);
            double ux = q.ux * grow;
            double uy = q.uy * grow;
            double vx = q.vx * thin;
            double vy = q.vy * thin;
            int alpha = (int) (255 * q.alpha * (1 - Math.pow(q.age / (double) q.life, 2)));
            q.entity.setBackgroundColor(Color.fromARGB(Math.clamp(alpha, 26, 255) << 24 | q.color));
            q.entity.setTransformationMatrix(new Matrix4f(
                    (float) ux, (float) uy, 0, 0,
                    (float) vx, (float) vy, 0, 0,
                    0, 0, 1, 0,
                    (float) (x - (ux + vx) / 2), (float) (y - (uy + vy) / 2), (float) q.z, 1)
                    .mul(UNIT));
        }
    }

    void clear() {
        for (Quad q : quads) {
            q.age = q.life;
        }
        draw();
    }

    void remove() {
        quads.forEach(q -> q.entity.remove());
        quads.clear();
    }

    /** 出している板の実体。負荷の確認に使う。 */
    int size() {
        return quads.size();
    }

    List<? extends Entity> entities() {
        return quads.stream().map(q -> q.entity).toList();
    }
}
