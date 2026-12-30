package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Sculpture.p;

import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 綻びの織女の技に使う、骨格に属さない飾り（星・月・体を覆う糸。`raid_species.md` §5）。
 *
 * <p>原点は、星と月では中心、体を覆う糸では足元の床である。大きさは当たりの太さに合わせてある。
 */
final class WeaverProps {

    private WeaverProps() {
    }

    /** 書き出す飾り。 */
    enum Prop {
        STAR(WeaverDefinition.STAR_MODEL, "sky_star", 6),
        MOON(WeaverDefinition.MOON_MODEL, "sky_moon", 4),
        COCOON(WeaverDefinition.COCOON_MODEL, "sky_cocoon", 6);

        final int id;
        final String file;
        final int density;

        Prop(int id, String file, int density) {
            this.id = id;
            this.file = file;
            this.density = density;
        }
    }

    static Sculpture of(Prop prop) {
        return KnightSculpture.build(switch (prop) {
            case STAR -> WeaverProps::star;
            case MOON -> WeaverProps::moon;
            case COCOON -> WeaverProps::cocoon;
        });
    }

    /** 長い棘6本と短い棘8本を、中心から放つ。 */
    private static void star(Sculpture s) {
        double reach = Luminary.Kind.STAR.radius() * 16;
        for (int axis = 0; axis < 3; axis++) {
            for (int way = -1; way <= 1; way += 2) {
                double[] tip = new double[3];
                tip[axis] = way * reach;
                spike(s, tip, 2.7);
            }
        }
        for (int i = 0; i < 8; i++) {
            double k = reach * 0.34;
            spike(s, p((i & 1) == 0 ? k : -k, (i & 2) == 0 ? k : -k, (i & 4) == 0 ? k : -k), 2.0);
        }
    }

    private static void spike(Sculpture s, double[] tip, double half) {
        double[] way = Sculpture.normalize(tip);
        double[] side = Sculpture.normalize(Sculpture.cross(way, Math.abs(way[1]) > 0.9 ? p(1, 0, 0) : p(0, 1, 0)));
        double[] other = Sculpture.cross(way, side);
        double[][] points = new double[5][];
        for (int i = 0; i < 4; i++) {
            double a = i % 2 == 0 ? half : 0;
            double b = i % 2 == 1 ? half : 0;
            int sign = i < 2 ? 1 : -1;
            points[i] = p(sign * (a * side[0] + b * other[0]), sign * (a * side[1] + b * other[1]),
                    sign * (a * side[2] + b * other[2]));
        }
        points[4] = tip;
        s.hull(Finish.STARRY, points);
    }

    /** 満月。国図の糸が3本、巻き付いている。 */
    private static void moon(Sculpture s) {
        double radius = Luminary.Kind.MOON.radius() * 16;
        int around = 14;
        int rows = 8;
        double[][] points = new double[around * (rows - 1) + 2][];
        int n = 0;
        points[n++] = p(0, radius, 0);
        points[n++] = p(0, -radius, 0);
        for (int row = 1; row < rows; row++) {
            double polar = Math.PI * row / rows;
            for (int i = 0; i < around; i++) {
                double turn = 2 * Math.PI * i / around;
                points[n++] = p(radius * Math.sin(polar) * Math.cos(turn), radius * Math.cos(polar),
                        radius * Math.sin(polar) * Math.sin(turn));
            }
        }
        s.hull(Finish.LUNAR, points);
        double[][] tilts = {{62, 20}, {-48, 75}, {18, -50}};
        for (double[] tilt : tilts) {
            s.at(0, 0, 0, tilt[0], tilt[1], 0, () -> {
                double[][] ring = new double[16][];
                for (int i = 0; i < ring.length; i++) {
                    double turn = 2 * Math.PI * i / ring.length;
                    ring[i] = p((radius + 0.5) * Math.cos(turn), 0, (radius + 0.5) * Math.sin(turn));
                }
                s.loop(Finish.THREAD, 3, 0.55, ring);
            });
        }
    }

    /** 体を覆う糸。左巻きと右巻きを重ねた、紡錘形の籠である。 */
    private static void cocoon(Sculpture s) {
        int steps = 13;
        int strands = 7;
        for (int way = -1; way <= 1; way += 2) {
            for (int i = 0; i < strands; i++) {
                double[][] path = new double[steps + 1][];
                double[] thick = new double[steps + 1];
                for (int k = 0; k <= steps; k++) {
                    double t = (double) k / steps;
                    double wide = 1.5 + 19 * Math.pow(Math.sin(Math.PI * Math.min(1, 0.12 + 0.88 * t)), 0.62)
                            * (1 - 0.30 * t);
                    double turn = way * 2 * Math.PI * (t * 0.85) + 2 * Math.PI * (i + (way < 0 ? 0.5 : 0)) / strands;
                    path[k] = p(Math.cos(turn) * wide, 0.6 + 69 * t, Math.sin(turn) * wide);
                    thick[k] = 0.34;
                }
                s.tube(Finish.STARRY, 3, thick, path);
            }
        }
    }
}
