package jp.mcserver.core.raid;

import java.util.List;

/**
 * 糸をたどる星と月（`raid_species.md` §5）。走る道は、走り出す前にすべて決まっている。
 */
public final class Luminary {

    /** 星は速く、月は遅い。 */
    public enum Kind {
        /** 毎秒30ブロック。 */
        STAR(1.5, 0.9, 26, 20),
        /** 毎秒4ブロック。人の走りより遅い。 */
        MOON(0.2, 2.0, 44, 30);

        private final double speed;
        private final double radius;
        private final double damage;
        private final int warn;

        Kind(double speed, double radius, double damage, int warn) {
            this.speed = speed;
            this.radius = radius;
            this.damage = damage;
            this.warn = warn;
        }

        /** 1tickに進む距離（ブロック）。 */
        public double speed() {
            return speed;
        }

        /** 当たる太さ（中心から、ブロック）。 */
        public double radius() {
            return radius;
        }

        public double damage() {
            return damage;
        }

        /** 走る糸が光り始めてから、走り出すまで（tick）。 */
        public int warn() {
            return warn;
        }
    }

    /** 星が当たった相手を吹き飛ばす距離（ブロック）。 */
    public static final double STAR_KNOCK_BLOCKS = 6;
    /** 体の幅の半分。当たりの太さに足す。 */
    public static final double BODY_HALF = 0.3;

    private final Kind kind;
    private final List<Vec3> path;
    private final List<Integer> strands;
    private final int warn;
    private int age;
    private int leg;
    private Vec3 at;

    Luminary(Kind kind, List<Vec3> path, List<Integer> strands) {
        this(kind, path, strands, kind.warn);
    }

    Luminary(Kind kind, List<Vec3> path, List<Integer> strands, int warn) {
        this.warn = warn;
        this.kind = kind;
        this.path = List.copyOf(path);
        this.strands = List.copyOf(strands);
        this.at = path.get(0);
    }

    /**
     * 1tick 進む。予告のあいだは動かない。
     *
     * @return この tick に通った点の並び。動かなければ1点だけ
     */
    public List<Vec3> step() {
        age++;
        if (age <= warn || done()) {
            return List.of(at);
        }
        List<Vec3> passed = new java.util.ArrayList<>(List.of(at));
        double left = kind.speed;
        while (left > 0 && !done()) {
            Vec3 way = path.get(leg + 1).minus(at);
            double far = way.length();
            if (far <= left) {
                at = path.get(++leg);
                left -= far;
            } else {
                at = at.plus(way.times(left / far));
                left = 0;
            }
            passed.add(at);
        }
        return passed;
    }

    /** 直前の {@link #step} で、立っている人の体に触れたか。 */
    public boolean touches(List<Vec3> passed, Vec3 feet, double height) {
        for (int i = 0; i + 1 < passed.size(); i++) {
            if (Wisp.gap(passed.get(i), passed.get(i + 1), feet, height) <= kind.radius + BODY_HALF) {
                return true;
            }
        }
        return false;
    }

    public Kind kind() {
        return kind;
    }

    /** 走る道の折れ点。 */
    public List<Vec3> path() {
        return path;
    }

    /** これから通る道。走り終えた所は含まない。 */
    public List<Vec3> ahead() {
        List<Vec3> left = new java.util.ArrayList<>(List.of(at));
        left.addAll(path.subList(Math.min(leg + 1, path.size()), path.size()));
        return left;
    }

    /** 使っている糸の番号。 */
    public List<Integer> strands() {
        return strands;
    }

    public Vec3 at() {
        return at;
    }

    /** 光り始めてから走り出すまで（tick）。 */
    public int warn() {
        return warn;
    }

    public int age() {
        return age;
    }

    /** 糸だけが光っていて、まだ走っていないか。 */
    public boolean warning() {
        return age < warn;
    }

    /** いま進んでいる向き（長さ1）。 */
    public Vec3 heading() {
        int from = Math.min(leg, path.size() - 2);
        return path.get(from + 1).minus(path.get(from)).unit();
    }

    public boolean done() {
        return leg >= path.size() - 1;
    }
}
