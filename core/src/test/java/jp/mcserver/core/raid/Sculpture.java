package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;

/**
 * 部位1つぶんの彫刻。凸な塊（点の集まりの凸包）を足し合わせて形を作る（`raid_model_spec.md` §8）。
 *
 * <p>長さの単位は<b>1ブロック16単位</b>、原点は部位の原点（中心または付け根）である。
 * +Z が正面、+Y が上、+X が個体の左。右側の部位は x が負になる。
 *
 * <p><b>箱ではなく凸包で作る。</b>Minecraft のモデルは直方体しか持てないが、厚みの無い面を
 * 任意の角度で置き、面の輪郭を絵の透明部分で切り抜けば、どんな平らな多角形も描ける
 * （{@link SculptureBaker}）。そのため斜めの装甲・円錐のトゲ・角錐の槍を段差なしで作れる。
 */
final class Sculpture {

    /** 素材。色と模様の付け方が変わる（{@link SculptureBaker}）。 */
    enum Finish {
        /** 象牙色の装甲。石目と細かなひびを持つ。 */
        IVORY,
        /** 黒い機械骨格。 */
        FRAME,
        /** 継ぎ目の帯。骨格より明るい灰色。 */
        BAND,
        /** 足元の石。 */
        STONE,
        /** 破れた外套。 */
        CLOTH,
        /** 青紫に光る目。影の影響を受けない。 */
        EYE,
        /** 虚刃の衛士の腹や剣の芯。暗い紫の結晶。 */
        VOID,
        /** 剣の光る縁。 */
        EDGE,
        /** 浮遊剣の芯（半透明）。 */
        GHOST,
        /** 浮遊剣の縁（半透明）。 */
        GHOST_EDGE,
        /** 盾を割る斧の縁。金色に光る。 */
        GOLD;

        boolean glows() {
            return this == EYE || this == EDGE || this == GHOST || this == GHOST_EDGE
                    || this == GOLD;
        }

        boolean translucent() {
            return this == GHOST || this == GHOST_EDGE;
        }
    }

    /** 凸な塊。面はそれぞれ外向きの法線を持つ。 */
    record Solid(Finish finish, List<Face> faces, double[] center, double radius) {

        /** 点が塊の内側にあるか。{@code margin} だけ内側へ入っていることを求める。 */
        boolean contains(double[] p, double margin) {
            for (Face face : faces) {
                if (dot(face.normal, p) - face.offset > -margin) {
                    return false;
                }
            }
            return true;
        }
    }

    /** 平らな凸多角形。頂点は外から見て反時計回り。 */
    record Face(Finish finish, double[] normal, double offset, List<double[]> corners) {
    }

    private final List<Solid> solids = new ArrayList<>();
    private double[] matrix = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};

    List<Solid> solids() {
        return solids;
    }

    // ------------------------------------------------------------------ 座標の入れ子

    /** 平行移動してから回転（度、X→Y→Z の順に右から掛ける）した座標の中で作る。 */
    Sculpture at(double x, double y, double z, double rx, double ry, double rz, Runnable body) {
        double[] saved = matrix;
        matrix = multiply(matrix, compose(x, y, z, rx, ry, rz));
        body.run();
        matrix = saved;
        return this;
    }

    Sculpture at(double x, double y, double z, Runnable body) {
        return at(x, y, z, 0, 0, 0, body);
    }

    /** 軸ごとに伸び縮みさせた座標の中で作る。書いた形の比率だけを変えるときに使う。 */
    Sculpture scaled(double x, double y, double z, Runnable body) {
        double[] saved = matrix;
        matrix = multiply(matrix, new double[] {x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0});
        body.run();
        matrix = saved;
        return this;
    }

    /** 左右を入れ替えた座標の中で作る。左用に書いた形を右へ写す。 */
    Sculpture mirrored(Runnable body) {
        double[] saved = matrix;
        matrix = multiply(matrix, new double[] {-1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0});
        body.run();
        matrix = saved;
        return this;
    }

    /** 左（+X）側に書いた形を、左右の両方へ置く。 */
    Sculpture both(Runnable body) {
        body.run();
        return mirrored(body);
    }

    // ------------------------------------------------------------------ 形

    /** 点の集まりの凸包。 */
    Sculpture hull(Finish finish, double[]... points) {
        List<double[]> placed = new ArrayList<>();
        for (double[] p : points) {
            double[] q = apply(matrix, p);
            boolean duplicate = false;
            for (double[] other : placed) {
                duplicate |= distance(other, q) < 1e-4;
            }
            if (!duplicate) {
                placed.add(q);
            }
        }
        List<Face> faces = hullFaces(finish, placed);
        double[] center = new double[3];
        for (double[] p : placed) {
            for (int i = 0; i < 3; i++) {
                center[i] += p[i] / placed.size();
            }
        }
        double radius = 0;
        for (double[] p : placed) {
            radius = Math.max(radius, distance(center, p));
        }
        solids.add(new Solid(finish, faces, center, radius));
        return this;
    }

    /** 直方体。 */
    Sculpture box(Finish finish, double x0, double y0, double z0,
                  double x1, double y1, double z1) {
        return taper(finish, y0, x0, x1, z0, z1, y1, x0, x1, z0, z1);
    }

    /** 下面と上面の大きさが違う台。 */
    Sculpture taper(Finish finish, double y0, double ax0, double ax1, double az0, double az1,
                    double y1, double bx0, double bx1, double bz0, double bz1) {
        return hull(finish,
                p(ax0, y0, az0), p(ax1, y0, az0), p(ax1, y0, az1), p(ax0, y0, az1),
                p(bx0, y1, bz0), p(bx1, y1, bz0), p(bx1, y1, bz1), p(bx0, y1, bz1));
    }

    /** 稜線を落とした直方体。 */
    Sculpture chamfer(Finish finish, double x0, double y0, double z0,
                      double x1, double y1, double z1, double c) {
        List<double[]> points = new ArrayList<>();
        double[][] ends = {{x0, x1}, {y0, y1}, {z0, z1}};
        for (int corner = 0; corner < 8; corner++) {
            double[] at = {ends[0][corner & 1], ends[1][corner >> 1 & 1], ends[2][corner >> 2]};
            for (int keep = 0; keep < 3; keep++) {
                double[] q = new double[3];
                for (int axis = 0; axis < 3; axis++) {
                    double inward = at[axis] == ends[axis][0] ? c : -c;
                    q[axis] = axis == keep ? at[axis] : at[axis] + inward;
                }
                points.add(q);
            }
        }
        return hull(finish, points.toArray(double[][]::new));
    }

    /**
     * 正面（+Z）を向く装甲板。輪郭を押し出し、表の縁だけを斜めに落とす。
     *
     * @param back  裏面の z
     * @param front 表面の z
     * @param bevel 縁を落とす幅
     * @param xy    輪郭の頂点（x, y の並び。凸であること）
     */
    Sculpture plate(Finish finish, double back, double front, double bevel, double... xy) {
        List<double[]> points = new ArrayList<>();
        double cx = 0;
        double cy = 0;
        int count = xy.length / 2;
        for (int i = 0; i < count; i++) {
            cx += xy[i * 2] / count;
            cy += xy[i * 2 + 1] / count;
        }
        double shoulder = front - Math.signum(front - back)
                * Math.min(bevel * 0.8, Math.abs(front - back) * 0.6);
        for (int i = 0; i < count; i++) {
            double x = xy[i * 2];
            double y = xy[i * 2 + 1];
            double reach = Math.hypot(x - cx, y - cy);
            double keep = Math.max(0.2, 1 - bevel * 1.25 / reach);
            points.add(p(x, y, back));
            points.add(p(x, y, shoulder));
            points.add(p(cx + (x - cx) * keep, cy + (y - cy) * keep, front));
        }
        return hull(finish, points.toArray(double[][]::new));
    }

    /** 錐台。底と先の半径を決め、間を {@code sides} 角形でつなぐ。先の半径 0 で角錐になる。 */
    Sculpture cone(Finish finish, int sides, double[] base, double baseRadius,
                   double[] tip, double tipRadius) {
        double[] axis = normalize(subtract(tip, base));
        double[] side = normalize(cross(axis, Math.abs(axis[1]) > 0.9 ? p(0, 0, 1) : p(0, 1, 0)));
        double[] other = cross(axis, side);
        List<double[]> points = new ArrayList<>();
        for (int i = 0; i < sides; i++) {
            double angle = Math.PI * 2 * (i + 0.5) / sides;
            for (int end = 0; end < 2; end++) {
                double[] from = end == 0 ? base : tip;
                double radius = end == 0 ? baseRadius : tipRadius;
                points.add(p(
                        from[0] + (side[0] * Math.cos(angle) + other[0] * Math.sin(angle)) * radius,
                        from[1] + (side[1] * Math.cos(angle) + other[1] * Math.sin(angle)) * radius,
                        from[2] + (side[2] * Math.cos(angle) + other[2] * Math.sin(angle)) * radius));
            }
        }
        return hull(finish, points.toArray(double[][]::new));
    }

    static double[] p(double x, double y, double z) {
        return new double[] {x, y, z};
    }

    // ------------------------------------------------------------------ 凸包

    private static List<Face> hullFaces(Finish finish, List<double[]> points) {
        List<Face> faces = new ArrayList<>();
        int n = points.size();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                for (int k = j + 1; k < n; k++) {
                    double[] normal = cross(subtract(points.get(j), points.get(i)),
                            subtract(points.get(k), points.get(i)));
                    double length = Math.sqrt(dot(normal, normal));
                    if (length < 1e-6) {
                        continue;
                    }
                    normal = scale(normal, 1 / length);
                    double offset = dot(normal, points.get(i));
                    int above = 0;
                    int below = 0;
                    for (double[] q : points) {
                        double d = dot(normal, q) - offset;
                        above += d > 1e-3 ? 1 : 0;
                        below += d < -1e-3 ? 1 : 0;
                    }
                    if (above > 0 && below > 0) {
                        continue;
                    }
                    if (above > 0) {
                        normal = scale(normal, -1);
                        offset = -offset;
                    }
                    addFace(faces, finish, points, normal, offset);
                }
            }
        }
        return faces;
    }

    private static void addFace(List<Face> faces, Finish finish, List<double[]> points,
                                double[] normal, double offset) {
        for (Face face : faces) {
            if (dot(face.normal, normal) > 1 - 1e-6 && Math.abs(face.offset - offset) < 2e-3) {
                return;
            }
        }
        List<double[]> on = new ArrayList<>();
        double[] middle = new double[3];
        for (double[] q : points) {
            if (Math.abs(dot(normal, q) - offset) < 2e-3) {
                on.add(q);
                for (int i = 0; i < 3; i++) {
                    middle[i] += q[i];
                }
            }
        }
        middle = scale(middle, 1.0 / on.size());
        double[] v = up(normal);
        double[] u = cross(v, normal);
        double[] origin = middle;
        on.sort((a, b) -> Double.compare(
                Math.atan2(dot(subtract(a, origin), v), dot(subtract(a, origin), u)),
                Math.atan2(dot(subtract(b, origin), v), dot(subtract(b, origin), u))));
        faces.add(new Face(finish, normal, offset, on));
    }

    /** 面の中で上に当たる向き。石目を水平に揃えるため、できるだけ +Y に寄せる。 */
    static double[] up(double[] normal) {
        double[] guide = Math.abs(normal[1]) > 0.95 ? p(0, 0, -Math.signum(normal[1])) : p(0, 1, 0);
        return normalize(subtract(guide, scale(normal, dot(guide, normal))));
    }

    // ------------------------------------------------------------------ 計算

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double[] cross(double[] a, double[] b) {
        return p(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
    }

    static double[] subtract(double[] a, double[] b) {
        return p(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
    }

    static double[] scale(double[] a, double k) {
        return p(a[0] * k, a[1] * k, a[2] * k);
    }

    static double[] normalize(double[] a) {
        return scale(a, 1 / Math.sqrt(dot(a, a)));
    }

    static double distance(double[] a, double[] b) {
        double[] d = subtract(a, b);
        return Math.sqrt(dot(d, d));
    }

    /** 平行移動と XYZ 順の回転を合成した 3×4 行列（行優先）。骨格（{@link Skeleton}）と同じ規約。 */
    static double[] compose(double x, double y, double z, double rx, double ry, double rz) {
        double a = Math.toRadians(rx);
        double b = Math.toRadians(ry);
        double c = Math.toRadians(rz);
        double[] m = {1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z};
        m = multiply(m, new double[] {1, 0, 0, 0,
                0, Math.cos(a), -Math.sin(a), 0, 0, Math.sin(a), Math.cos(a), 0});
        m = multiply(m, new double[] {Math.cos(b), 0, Math.sin(b), 0,
                0, 1, 0, 0, -Math.sin(b), 0, Math.cos(b), 0});
        return multiply(m, new double[] {Math.cos(c), -Math.sin(c), 0, 0,
                Math.sin(c), Math.cos(c), 0, 0, 0, 0, 1, 0});
    }

    static double[] multiply(double[] a, double[] b) {
        double[] r = new double[12];
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 4; column++) {
                r[row * 4 + column] = a[row * 4] * b[column] + a[row * 4 + 1] * b[4 + column]
                        + a[row * 4 + 2] * b[8 + column] + (column == 3 ? a[row * 4 + 3] : 0);
            }
        }
        return r;
    }

    static double[] apply(double[] m, double[] q) {
        return p(m[0] * q[0] + m[1] * q[1] + m[2] * q[2] + m[3],
                m[4] * q[0] + m[5] * q[1] + m[6] * q[2] + m[7],
                m[8] * q[0] + m[9] * q[1] + m[10] * q[2] + m[11]);
    }
}
