package jp.mcserver.core.raid;

/**
 * 不帰の巡礼者の放つ、もやの弾（`raid_species.md` §4「魂弾」「葬送」）。1tickずつ動きを決める。
 */
public final class Wisp {

    /** 弾の種類。 */
    public enum Kind {
        /** 魂弾。紫のもや。歩きより少し遅く、向きを少しずつ変えながら追う。 */
        SOUL("魂弾", 30, 10, 0.20, 0, 0.20, 3.5, 180, 0.75),
        /** 葬送。青いもや。放ったときの向きのまま、だんだん速くなる。 */
        FUNERAL("葬送", 23, 12, 0.30, 0.045, 1.60, 0, 60, 0.70);

        private final String title;
        private final double damage;
        private final int interval;
        private final double speed;
        private final double gain;
        private final double fastest;
        private final double turn;
        private final int life;
        private final double radius;

        Kind(String title, double damage, int interval, double speed, double gain, double fastest,
             double turn, int life, double radius) {
            this.title = title;
            this.damage = damage;
            this.interval = interval;
            this.speed = speed;
            this.gain = gain;
            this.fastest = fastest;
            this.turn = turn;
            this.life = life;
            this.radius = radius;
        }

        public String title() {
            return title;
        }

        /** 1発のダメージ。 */
        public double damage() {
            return damage;
        }

        /** 続けて放つ間隔（tick）。 */
        public int interval() {
            return interval;
        }

        /** 放った瞬間の速さと、最も速いとき（ブロック/tick）。 */
        public double speed() {
            return speed;
        }

        public double fastest() {
            return fastest;
        }

        /** 1tickに曲がれる角度（度）。 */
        public double turn() {
            return turn;
        }

        /** 消えるまで（tick）。 */
        public int life() {
            return life;
        }

        /** 当たる太さ（中心から、ブロック）。 */
        public double radius() {
            return radius;
        }

        /** 1回に放つ数。段階で増える。 */
        public int count(Litany.Movement movement, java.util.random.RandomGenerator random) {
            return switch (movement) {
                case DISTANT -> this == SOUL ? 2 : 5;
                case PROCESSION -> this == SOUL ? 3 : 6 + random.nextInt(2);
                case NO_RETURN -> this == SOUL ? 4 : 8;
            };
        }
    }

    private final Kind kind;
    private Vec3 at;
    private Vec3 heading;
    private double speed;
    private int age;

    public Wisp(Kind kind, Vec3 from, Vec3 toward) {
        this.kind = kind;
        this.at = from;
        Vec3 way = toward.minus(from);
        this.heading = way.length() < 1e-6 ? new Vec3(0, 0, 1) : way.unit();
        this.speed = kind.speed;
    }

    /**
     * 1tick 進み、動いた先を返す。
     *
     * @param target 追う相手の胸の位置。いなければ null（まっすぐ進む）
     */
    public Vec3 step(Vec3 target) {
        if (kind.turn > 0 && target != null) {
            Vec3 way = target.minus(at);
            if (way.length() > 1e-6) {
                heading = toward(heading, way.unit(), Math.toRadians(kind.turn));
            }
        }
        at = at.plus(heading.times(speed));
        speed = Math.min(kind.fastest, speed + kind.gain);
        age++;
        return at;
    }

    /** 単位ベクトルを、最大 {@code most} ラジアンだけ相手の向きへ回す。 */
    private static Vec3 toward(Vec3 from, Vec3 to, double most) {
        double angle = Math.acos(Math.max(-1, Math.min(1, from.dot(to))));
        if (angle <= most) {
            return to;
        }
        Vec3 side = to.minus(from.times(from.dot(to)));
        // 真後ろのときは、水平のどちらかへ回り始める
        side = side.length() < 1e-6 ? new Vec3(from.z(), 0, -from.x()).length() < 1e-6 ? new Vec3(1, 0, 0)
                : new Vec3(from.z(), 0, -from.x()).unit() : side.unit();
        return from.times(Math.cos(most)).plus(side.times(Math.sin(most))).unit();
    }

    public Kind kind() {
        return kind;
    }

    public Vec3 at() {
        return at;
    }

    public Vec3 heading() {
        return heading;
    }

    public double speed() {
        return speed;
    }

    public boolean spent() {
        return age >= kind.life;
    }

    /** 直前の1tickで通った線分と、立っている人の体（足元から {@code height} の柱）との距離。 */
    public static double gap(Vec3 from, Vec3 to, Vec3 feet, double height) {
        double best = Double.MAX_VALUE;
        int steps = Math.max(1, (int) Math.ceil(to.minus(from).length() / 0.2));
        for (int i = 0; i <= steps; i++) {
            Vec3 q = from.lerp(to, (double) i / steps);
            double y = Math.max(feet.y(), Math.min(feet.y() + height, q.y()));
            best = Math.min(best, q.minus(new Vec3(feet.x(), y, feet.z())).length());
        }
        return best;
    }
}
