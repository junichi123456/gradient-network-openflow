package jp.mcserver.core.mob;

import java.util.ArrayList;
import java.util.List;
import jp.mcserver.core.raid.Vec3;

/**
 * 箱を積んで作る、バニラのモブと同じ作りの部位モデル。
 *
 * <p>レイドの個体に使う彫刻とは違い、一般のモブは箱と粗い画素で作る。
 * 長さの単位は1ブロック16単位、原点は部位の関節である。
 */
final class PixelModel {

    /** 素材。色と模様の付け方が変わる（{@link GuardBeePack}）。 */
    enum Finish {
        FUR, MUSCLE, CHITIN, PLATE, STRIPE, MOUTH, TOOTH, GLOW, WING, THIGH;

        boolean glows() {
            return this == GLOW;
        }
    }

    /** 箱の面。{@code normal} は箱の中での向き、{@code u}・{@code v} は絵の右と上。 */
    enum Side {
        SOUTH("south", 0, 0, 1, 1, 0, 0, 0, 1, 0),
        NORTH("north", 0, 0, -1, -1, 0, 0, 0, 1, 0),
        EAST("east", 1, 0, 0, 0, 0, -1, 0, 1, 0),
        WEST("west", -1, 0, 0, 0, 0, 1, 0, 1, 0),
        UP("up", 0, 1, 0, 1, 0, 0, 0, 0, -1),
        DOWN("down", 0, -1, 0, 1, 0, 0, 0, 0, 1);

        final String label;
        final Vec3 normal;
        final Vec3 u;
        final Vec3 v;

        Side(String label, double nx, double ny, double nz, double ux, double uy, double uz,
             double vx, double vy, double vz) {
            this.label = label;
            this.normal = new Vec3(nx, ny, nz);
            this.u = new Vec3(ux, uy, uz);
            this.v = new Vec3(vx, vy, vz);
        }
    }

    /**
     * 箱1つ。{@code flat} なら厚みの無い板で、絵の透明なところは抜ける。
     *
     * @param turn 中心まわりの回転（度）。X → Y → Z の順に掛かる
     */
    record Box(Finish finish, Vec3 middle, Vec3 size, Vec3 turn, boolean flat, boolean mirrored) {

        Turn rotation() {
            return Turn.about(0, 0, 1, turn.z()).then(Turn.about(0, 1, 0, turn.y()))
                    .then(Turn.about(1, 0, 0, turn.x()));
        }

        /** 箱の中の点を、部位の座標へ移す。 */
        Vec3 place(Vec3 local) {
            return middle.plus(rotation().apply(local));
        }

        double width(Side side) {
            return Math.abs(side.u.dot(size));
        }

        double height(Side side) {
            return Math.abs(side.v.dot(size));
        }

        List<Side> sides() {
            return flat ? List.of(Side.SOUTH, Side.NORTH) : List.of(Side.values());
        }
    }

    final List<Box> boxes = new ArrayList<>();
    private final int sign;

    /** @param sign 右の部位なら −1。左の部位として書いた形を、左右だけ裏返す */
    PixelModel(int sign) {
        this.sign = sign;
    }

    PixelModel box(Finish finish, double x, double y, double z, double w, double h, double d) {
        return box(finish, x, y, z, w, h, d, 0, 0, 0);
    }

    PixelModel box(Finish finish, double x, double y, double z, double w, double h, double d,
                   double rx, double ry, double rz) {
        return add(finish, x, y, z, w, h, d, rx, ry, rz, false);
    }

    /** 厚みの無い板。下の端（上向きに置けば上の端）が毛羽立つ。 */
    PixelModel sheet(Finish finish, double x, double y, double z, double w, double h,
                     double rx, double ry, double rz) {
        return add(finish, x, y, z, w, h, 0, rx, ry, rz, true);
    }

    private PixelModel add(Finish finish, double x, double y, double z, double w, double h,
                           double d, double rx, double ry, double rz, boolean flat) {
        boxes.add(new Box(finish, new Vec3(x * sign, y, z), new Vec3(w, h, d),
                new Vec3(rx, ry * sign, rz * sign), flat, sign < 0));
        return this;
    }

    /** 左右に1つずつ。 */
    PixelModel pair(Finish finish, double x, double y, double z, double w, double h, double d,
                    double rx, double ry, double rz) {
        boxes.add(new Box(finish, new Vec3(x, y, z), new Vec3(w, h, d), new Vec3(rx, ry, rz),
                d == 0, false));
        boxes.add(new Box(finish, new Vec3(-x, y, z), new Vec3(w, h, d), new Vec3(rx, -ry, -rz),
                d == 0, true));
        return this;
    }

    /** 2点を結ぶ角棒。 */
    PixelModel rod(Finish finish, double thick, double x0, double y0, double z0,
                   double x1, double y1, double z1) {
        Vec3 way = new Vec3(x1 - x0, y1 - y0, z1 - z0);
        double length = way.length();
        // 棒の縦（+Y）を way へ向ける。先に X、次に Z で傾ける
        double rx = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, way.z() / length))));
        double rz = Math.toDegrees(Math.atan2(-way.x(), way.y()));
        return box(finish, (x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, thick, length, thick,
                rx, 0, rz);
    }

    /** 折れ線に沿って、先細りの棒をつなぐ。 */
    PixelModel limb(Finish finish, double from, double to, double[]... points) {
        for (int i = 1; i < points.length; i++) {
            double k = points.length == 2 ? 0 : (i - 1.0) / (points.length - 2);
            double[] a = points[i - 1];
            double[] b = points[i];
            rod(finish, from + (to - from) * k, a[0], a[1], a[2], b[0], b[1], b[2]);
        }
        return this;
    }

    /** 全体を関節のまわりで縮める。 */
    PixelModel scale(double k) {
        boxes.replaceAll(box -> new Box(box.finish(), box.middle().times(k), box.size().times(k), box.turn(),
                box.flat(), box.mirrored()));
        return this;
    }
}
