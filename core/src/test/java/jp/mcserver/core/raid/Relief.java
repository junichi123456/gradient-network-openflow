package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Sculpture.p;

import java.util.function.DoubleUnaryOperator;
import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 曲面の装甲と、その上に載せる彫金（`raid_model_spec.md` §8）。
 *
 * <p>体を縦の軸のまわりの曲面とみなし、<b>角度と高さの割合</b>で場所を指す。板・縁取り・鋲・
 * 渦巻きのどれも同じ座標で置けるため、曲面に沿ってぴったり載る。
 *
 * <p>角度は度で、0 が正面（+Z）、90 が左（+X）、180 が背中。高さの割合は 0 が最初の段、1 が最後の段。
 */
final class Relief {

    /** 段。{@code y, 横の半径, 奥行きの半径, 奥行きの中心, 正面の稜線の高さ} の順（後ろ2つは省略可）。 */
    private final double[][] rows;
    /** 断面の丸さ。1 で楕円、小さいほど角張る。 */
    private final double round;
    private final Sculpture s;

    Relief(Sculpture s, double round, double[]... rows) {
        this.s = s;
        this.round = round;
        this.rows = rows;
    }

    private double value(int row, int column) {
        return column < rows[row].length ? rows[row][column] : 0;
    }

    private double[] row(double t) {
        double at = t * (rows.length - 1);
        int i = Math.max(0, Math.min(rows.length - 2, (int) Math.floor(at)));
        double k = at - i;
        double[] r = new double[5];
        for (int c = 0; c < 5; c++) {
            r[c] = value(i, c) * (1 - k) + value(i + 1, c) * k;
        }
        return r;
    }

    /** 表面の点。{@code lift} だけ外へ浮かせる。 */
    double[] at(double degrees, double t, double lift) {
        double[] q = raw(degrees, t);
        if (lift == 0) {
            return q;
        }
        double[] n = normal(degrees, t);
        return p(q[0] + n[0] * lift, q[1] + n[1] * lift, q[2] + n[2] * lift);
    }

    private double[] raw(double degrees, double t) {
        double[] r = row(t);
        double a = Math.toRadians(degrees);
        double sin = Math.sin(a);
        double cos = Math.cos(a);
        double off = Math.abs(((degrees + 180) % 360 + 360) % 360 - 180);
        double keel = r[4] * Math.max(0, 1 - off / 34);
        return p(Math.signum(sin) * Math.pow(Math.abs(sin), round) * r[1], r[0],
                Math.signum(cos) * Math.pow(Math.abs(cos), round) * r[2] + r[3] + keel);
    }

    double[] normal(double degrees, double t) {
        double low = Math.max(0, t - 0.02);
        double high = Math.min(1, t + 0.02);
        double[] n = Sculpture.cross(
                Sculpture.subtract(raw(degrees + 2, t), raw(degrees - 2, t)),
                Sculpture.subtract(raw(degrees, high), raw(degrees, low)));
        double length = Math.sqrt(Sculpture.dot(n, n));
        return length < 1e-9 ? p(0, 1, 0) : Sculpture.scale(n, 1 / length);
    }

    /** 1点を中心にした、横 {@code x}・縦 {@code y}（単位）の位置。 */
    private double[] near(double degrees, double t, double x, double y) {
        double wide = Sculpture.distance(raw(degrees + 3, t), raw(degrees - 3, t)) / 6;
        double tall = Sculpture.distance(raw(degrees, Math.max(0, t - 0.05)),
                raw(degrees, Math.min(1, t + 0.05)))
                / (Math.min(1, t + 0.05) - Math.max(0, t - 0.05));
        return new double[] {degrees + x / Math.max(0.02, wide), t + y / Math.max(0.1, tall)};
    }

    // ------------------------------------------------------------------ 板

    /** 端が角度で決まる板。 */
    Relief plate(Finish finish, double a0, double a1, double t0, double t1, int across, int up,
                 double thick) {
        return plate(finish, t -> a0, t -> a1, t0, t1, across, up, thick, 0);
    }

    /** 端の角度が高さで変わる板。{@code lift} だけ浮かせる。 */
    Relief plate(Finish finish, DoubleUnaryOperator from, DoubleUnaryOperator to, double t0,
                 double t1, int across, int up, double thick, double lift) {
        double[][][] grid = new double[up + 1][across + 1][];
        for (int v = 0; v <= up; v++) {
            double t = t0 + (t1 - t0) * v / up;
            for (int u = 0; u <= across; u++) {
                double a = from.applyAsDouble(t)
                        + (to.applyAsDouble(t) - from.applyAsDouble(t)) * u / across;
                grid[v][u] = at(a, t, lift);
            }
        }
        s.shell(finish, grid, thick, false, false);
        return this;
    }

    /** 一周する板。 */
    Relief ring(Finish finish, double t0, double t1, int around, int up, double thick) {
        double[][][] grid = new double[up + 1][around][];
        for (int v = 0; v <= up; v++) {
            for (int u = 0; u < around; u++) {
                grid[v][u] = at(360.0 * u / around, t0 + (t1 - t0) * v / up, 0);
            }
        }
        s.shell(finish, grid, thick, true, false);
        return this;
    }

    // ------------------------------------------------------------------ 彫金

    /** 折れ線に沿う細い縁取り。{@code path} は {@code 角度, 高さの割合} の並び。 */
    Relief trim(Finish finish, double width, double height, boolean closed, double[]... path) {
        int n = path.length;
        double[][][] sections = new double[n][4][];
        for (int i = 0; i < n; i++) {
            double[] q = at(path[i][0], path[i][1], 0);
            double[] normal = normal(path[i][0], path[i][1]);
            double[] ahead = path[closed ? (i + 1) % n : Math.min(n - 1, i + 1)];
            double[] behind = path[closed ? (i + n - 1) % n : Math.max(0, i - 1)];
            double[] along = Sculpture.subtract(raw(ahead[0], ahead[1]), raw(behind[0], behind[1]));
            double[] side = Sculpture.normalize(Sculpture.cross(normal, along));
            double w = width / 2;
            sections[i][0] = mix(q, side, -w, normal, -0.06);
            sections[i][1] = mix(q, side, -w * 0.55, normal, height);
            sections[i][2] = mix(q, side, w * 0.55, normal, height);
            sections[i][3] = mix(q, side, w, normal, -0.06);
        }
        s.ribbon(finish, sections, closed, true);
        return this;
    }

    private static double[] mix(double[] q, double[] a, double ka, double[] b, double kb) {
        return p(q[0] + a[0] * ka + b[0] * kb, q[1] + a[1] * ka + b[1] * kb,
                q[2] + a[2] * ka + b[2] * kb);
    }

    /** 同じ高さを横へ走る縁取り。 */
    Relief band(Finish finish, double a0, double a1, double t, int pieces, double width,
                double height) {
        double[][] path = new double[pieces + 1][];
        for (int i = 0; i <= pieces; i++) {
            path[i] = new double[] {a0 + (a1 - a0) * i / pieces, t};
        }
        return trim(finish, width, height, false, path);
    }

    /** 一周する縁取り。 */
    Relief hoop(Finish finish, double t, int pieces, double width, double height) {
        double[][] path = new double[pieces][];
        for (int i = 0; i < pieces; i++) {
            path[i] = new double[] {360.0 * i / pieces, t};
        }
        return trim(finish, width, height, true, path);
    }

    /** 縦に走る縁取り。 */
    Relief rail(Finish finish, DoubleUnaryOperator angle, double t0, double t1, int pieces,
                double width, double height) {
        double[][] path = new double[pieces + 1][];
        for (int i = 0; i <= pieces; i++) {
            double t = t0 + (t1 - t0) * i / pieces;
            path[i] = new double[] {angle.applyAsDouble(t), t};
        }
        return trim(finish, width, height, false, path);
    }

    /** 板の四辺をぐるりと囲む縁取り。 */
    Relief frame(Finish finish, double a0, double a1, double t0, double t1, int across, int up,
                 double width, double height) {
        double[][] path = new double[(across + up) * 2][];
        int i = 0;
        for (int k = 0; k < across; k++) {
            path[i++] = new double[] {a0 + (a1 - a0) * k / across, t0};
        }
        for (int k = 0; k < up; k++) {
            path[i++] = new double[] {a1, t0 + (t1 - t0) * k / up};
        }
        for (int k = 0; k < across; k++) {
            path[i++] = new double[] {a1 + (a0 - a1) * k / across, t1};
        }
        for (int k = 0; k < up; k++) {
            path[i++] = new double[] {a0, t1 + (t0 - t1) * k / up};
        }
        return trim(finish, width, height, true, path);
    }

    /**
     * 唐草の渦巻き。根元から伸びて、先が巻く。
     *
     * @param size 全体の大きさ（単位）
     * @param lean 伸びる向き（度。0 で右、90 で上）
     * @param hand 巻く向き。1 で左巻き、-1 で右巻き
     */
    Relief scroll(Finish finish, double degrees, double t, double size, double lean, int hand,
                  int pieces, double width) {
        double[][] path = new double[pieces + 1][];
        double x = 0;
        double y = 0;
        double heading = Math.toRadians(lean);
        double step = size * 1.9 / pieces;
        for (int i = 0; i <= pieces; i++) {
            path[i] = near(degrees, t, x, y);
            double k = (double) i / pieces;
            x += Math.cos(heading) * step * (1 - 0.55 * k);
            y += Math.sin(heading) * step * (1 - 0.55 * k);
            heading += hand * (0.10 + 1.15 * k * k) * 11 / pieces;
        }
        return trim(finish, width, 0.24, false, path);
    }

    /** 鋲。六角の頭。 */
    Relief rivet(Finish finish, double degrees, double t, double radius) {
        double[] q = at(degrees, t, -0.05);
        double[] n = normal(degrees, t);
        s.cone(finish, 6, q, radius, mix(q, n, radius * 0.75, n, 0), radius * 0.5);
        return this;
    }

    /** 横に並べた鋲。 */
    Relief rivets(Finish finish, double a0, double a1, double t, int count, double radius) {
        for (int i = 0; i < count; i++) {
            rivet(finish, count == 1 ? a0 : a0 + (a1 - a0) * i / (count - 1), t, radius);
        }
        return this;
    }

    /** 金の座に嵌めた宝石。座は爪が4本。 */
    Relief gem(double degrees, double t, double radius) {
        double[] q = at(degrees, t, -0.05);
        double[] n = normal(degrees, t);
        jewel(s, q, n, radius);
        return this;
    }

    static void jewel(Sculpture s, double[] q, double[] n, double radius) {
        s.cone(Finish.BRONZE, 8, q, radius * 1.5, mix(q, n, radius * 0.5, n, 0), radius * 1.18);
        s.cone(Finish.AMETHYST, 8, mix(q, n, radius * 0.35, n, 0), radius * 1.02,
                mix(q, n, radius * 0.95, n, 0), radius * 0.55);
        double[] v = Sculpture.up(n);
        double[] u = Sculpture.cross(v, n);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI * (i + 0.5) / 2;
            double[] out = p(u[0] * Math.cos(a) + v[0] * Math.sin(a),
                    u[1] * Math.cos(a) + v[1] * Math.sin(a), u[2] * Math.cos(a) + v[2] * Math.sin(a));
            s.cone(Finish.BRONZE, 4, mix(q, out, radius * 1.25, n, 0.1), radius * 0.26,
                    mix(q, out, radius * 0.72, n, radius * 0.95), radius * 0.08);
        }
    }

    /** 曲面から生える棘。{@code pull} は先を引く向き。 */
    Relief spike(Finish finish, double degrees, double t, double radius, double length, int sides,
                 double[] pull) {
        double[] n = normal(degrees, t);
        double[] q = at(degrees, t, -0.25);
        double[] middle = mix(q, n, length * 0.5, pull, 0.22);
        double[] tip = mix(q, n, length, pull, 1);
        s.tube(finish, sides, new double[] {radius, radius * 0.62, 0}, q, middle, tip);
        return this;
    }

    /** 鱗を並べた帷子。1段おきに半分ずらす。 */
    Relief scales(Finish finish, Finish other, double a0, double a1, double t0, double t1,
                  int across, int up, double size) {
        for (int v = 0; v < up; v++) {
            double t = t1 + (t0 - t1) * (v + 0.5) / up;
            for (int u = 0; u < across; u++) {
                double a = a0 + (a1 - a0) * (u + (v % 2 == 0 ? 0.5 : 0.0)) / across;
                double[] top = near(a, t, 0, size * 0.75);
                double[] low = near(a, t, 0, -size * 0.8);
                double[] left = near(a, t, -size * 0.56, 0);
                double[] right = near(a, t, size * 0.56, 0);
                s.hull((u + v) % 5 == 0 ? other : finish,
                        at(top[0], clamp(top[1]), 0.02), at(left[0], left[1], 0.16),
                        at(right[0], right[1], 0.16), at(low[0], clamp(low[1]), 0.30),
                        at(a, t, 0.46), at(a, t, -0.15));
            }
        }
        return this;
    }

    private static double clamp(double t) {
        return Math.max(0, Math.min(1, t));
    }
}
