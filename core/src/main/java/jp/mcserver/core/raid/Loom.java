package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * 織女が張った糸の全体（`raid_species.md` §5「糸の決まり」）。
 *
 * <p>どこへ張るか、どの糸を星と月が走るかを決める。走る糸を選ぶときは、どの人にも
 * <b>逃げ場</b>が残ることを確かめ、残らない糸は選ばない。
 */
public final class Loom {

    /** 上空の端の高さと、地上の端の高さ（床から、ブロック）。 */
    public static final double SKY = 14;
    /** 水平の糸の高さと、伸びる上限（ブロック）。 */
    public static final double LEVEL = 1.0;
    public static final double REACH = 24;
    /** 水平の糸のうち、相手をはさむ2本が開く角度（度）。 */
    public static final double SPREAD_DEGREES = 30;
    /** 斜めの糸の、真上・真下からの傾き（度）。 */
    public static final double TILT_MIN = 20;
    public static final double TILT_MAX = 55;
    /** 走らないままの糸が消えるまで（tick）。 */
    public static final int LIFE_TICKS = 600;
    /** 糸が交わったとみなす近さ（ブロック）。 */
    public static final double CROSSING = 1.0;
    /** 段階が変わってすべての糸を星が走るときの予告（tick）。数が多いので、ふだんより長く取る。 */
    public static final int SWEEP_WARN = 30;
    /** 逃げ場とみなす、走る糸からの距離と、人からの距離（ブロック）。 */
    public static final double CLEAR = 3.0;
    public static final double DODGE = 6.0;

    /** 戦場。中心の高さが床である。 */
    public record Field(Vec3 center, double radius) {
        boolean holds(double x, double z, double margin) {
            return Math.hypot(x - center.x(), z - center.z()) <= radius - margin;
        }
    }

    /** 戦っている人の、足元と進む向き（水平、長さ1。立ち止まっていれば向いている方）。 */
    public record Target(Vec3 feet, Vec3 heading) {
    }

    private final RandomGenerator random;
    private final Map<Integer, Strand> strands = new LinkedHashMap<>();
    private final Map<Integer, Integer> ages = new LinkedHashMap<>();
    private final List<Luminary> running = new ArrayList<>();
    private int next = 1;

    public Loom(RandomGenerator random) {
        this.random = random;
    }

    /** 同時に残る糸の上限。 */
    public static int capacity(int form) {
        return 8 + 4 * form;
    }

    // ------------------------------------------------------------ 張る

    /** 糸を張る。上限を超えたぶんは、走っていない古いものから消える。 */
    public List<Strand> lay(Eminence skill, int form, Field field, Vec3 weaver, List<Target> targets) {
        if (targets.isEmpty()) {
            return List.of();
        }
        List<Target> order = new ArrayList<>(targets);
        java.util.Collections.shuffle(order, java.util.Random.from(random));
        Target target = order.get(0);
        List<Strand> laid = new ArrayList<>();
        int count = skill.count(form);
        // 人を狙う糸は、1人1本で全体の半分まで。残りは無作為に散らす
        int aimed = Math.min(targets.size(), count / 2);
        for (int i = 0; i < count; i++) {
            Vec3[] ends = switch (skill) {
                case SUNLIGHT -> slanted(field, order.get(i % order.size()), targets, i < aimed, true, laid);
                case DAYLIGHT -> slanted(field, order.get(i % order.size()), targets, i < aimed, false, laid);
                case TWILIGHT -> level(field, weaver, target, i, count);
                case NIGHTLIGHT -> i < 2 ? upright(field, target, i)
                        : scattered(field, order.get((i - 1) % order.size()), targets, i - 1 < aimed, laid);
                default -> throw new IllegalArgumentException("糸を張る技ではない: " + skill);
            };
            Strand strand = new Strand(next++, skill, ends[0], ends[1]);
            strands.put(strand.id(), strand);
            ages.put(strand.id(), 0);
            laid.add(strand);
        }
        for (Strand old : idle()) {
            if (strands.size() <= capacity(form)) {
                break;
            }
            drop(old.id());
        }
        return laid;
    }

    /**
     * 斜めの糸。{@code aimed} なら相手の足元へ来て、そうでなければ誰からも離れた所に立つ。
     *
     * <p>1人のそばに立つのは1本までとする。足元に置くと2本めになる人がいるときは、離れた所へ回す。
     */
    private Vec3[] slanted(Field field, Target target, List<Target> all, boolean aimed, boolean falling,
                           List<Strand> laid) {
        Vec3 foot = spot(field, target, all, aimed, laid);
        double turn = random.nextDouble() * 2 * Math.PI;
        double tilt = Math.toRadians(TILT_MIN + random.nextDouble() * (TILT_MAX - TILT_MIN));
        double lean = SKY * Math.tan(tilt);
        Vec3 top = foot.plus(new Vec3(Math.cos(turn) * lean, SKY, Math.sin(turn) * lean));
        return falling ? new Vec3[] {top, foot} : new Vec3[] {foot, top};
    }

    /** 床から上へ伸びる垂直の糸。置き場所の選び方は、斜めの糸と同じである。 */
    private Vec3[] scattered(Field field, Target target, List<Target> all, boolean aimed, List<Strand> laid) {
        Vec3 foot = spot(field, target, all, aimed, laid);
        return new Vec3[] {foot, foot.plus(new Vec3(0, SKY, 0))};
    }

    /** 糸の足を置く場所。 */
    private Vec3 spot(Field field, Target target, List<Target> all, boolean aimed, List<Strand> laid) {
        double x = field.center().x();
        double z = field.center().z();
        double widest = -1;
        for (int tries = 0; tries < 60; tries++) {
            boolean close = aimed && tries < 20;
            double angle = random.nextDouble() * 2 * Math.PI;
            double far = close ? random.nextDouble() * 1.5 : 3.5 + random.nextDouble() * 9;
            double px = target.feet().x() + Math.cos(angle) * far;
            double pz = target.feet().z() + Math.sin(angle) * far;
            if (!field.holds(px, pz, 1)) {
                continue;
            }
            // 近くてはいけない人のうち、いちばん近い人までの距離
            double room = Double.MAX_VALUE;
            for (Target each : all) {
                if (!close || laid.stream().anyMatch(one -> ground(one).minus(each.feet()).length() < CLEAR)) {
                    room = Math.min(room, Math.hypot(each.feet().x() - px, each.feet().z() - pz));
                }
            }
            if (close && room < CLEAR) {
                continue;
            }
            if (room > widest) {
                widest = room;
                x = px;
                z = pz;
            }
            if (room >= CLEAR) {
                break;
            }
        }
        return new Vec3(x, field.center().y(), z);
    }

    /** 糸の、地上の側の端。 */
    private static Vec3 ground(Strand strand) {
        return strand.from().y() < strand.to().y() ? strand.from() : strand.to();
    }

    /**
     * 織女から水平に伸びる糸。戦場の端で止まる。
     *
     * <p>1本めと最後の糸が狙った相手をはさみ、残りはその外側を等間隔に埋める。
     */
    private Vec3[] level(Field field, Vec3 weaver, Target target, int index, int count) {
        double toward = Math.atan2(target.feet().z() - weaver.z(), target.feet().x() - weaver.x())
                + Math.toRadians(SPREAD_DEGREES / 2 + index * (360 - SPREAD_DEGREES) / (count - 1));
        double dx = Math.cos(toward);
        double dz = Math.sin(toward);
        double y = field.center().y() + LEVEL;
        double length = 2;
        while (length < REACH && field.holds(weaver.x() + dx * (length + 0.5), weaver.z() + dz * (length + 0.5), 0)) {
            length += 0.5;
        }
        return new Vec3[] {new Vec3(weaver.x() + dx * 0.8, y, weaver.z() + dz * 0.8),
                new Vec3(weaver.x() + dx * length, y, weaver.z() + dz * length)};
    }

    /** 垂直の糸。1本めは足元から上へ、2本めは進む先へ上から下りる。 */
    private Vec3[] upright(Field field, Target target, int index) {
        double ahead = index == 0 ? 0 : 5;
        double x = target.feet().x() + target.heading().x() * ahead;
        double z = target.feet().z() + target.heading().z() * ahead;
        if (!field.holds(x, z, 1)) {
            x = target.feet().x() - target.heading().x() * ahead;
            z = target.feet().z() - target.heading().z() * ahead;
        }
        Vec3 low = new Vec3(x, field.center().y(), z);
        Vec3 high = new Vec3(x, field.center().y() + SKY, z);
        return index == 0 ? new Vec3[] {low, high} : new Vec3[] {high, low};
    }

    // ------------------------------------------------------------ 走らせる

    /** 星か月を走らせる。逃げ場が残る糸だけを選ぶので、数は足りないことがある。 */
    public List<Luminary> launch(Luminary.Kind kind, int count, boolean hops, Field field, List<Target> targets) {
        List<Strand> choice = idle();
        java.util.Collections.shuffle(choice, java.util.Random.from(random));
        List<Luminary> launched = new ArrayList<>();
        Set<Integer> taken = new HashSet<>();
        for (Strand strand : choice) {
            if (launched.size() == count) {
                break;
            }
            if (taken.contains(strand.id())) {
                continue;
            }
            // 乗り移る星は糸を2本使う。残りの星のぶんが足りなくなるときは、乗り移らせない
            boolean spare = choice.size() - taken.size() - 2 >= count - launched.size() - 1;
            Luminary made = hops && spare && kind == Luminary.Kind.STAR ? hop(strand, choice, taken) : null;
            if (made == null || !leavesRefuge(made, field, targets)) {
                made = new Luminary(kind, List.of(strand.from(), strand.to()), List.of(strand.id()));
            }
            if (!leavesRefuge(made, field, targets)) {
                continue;
            }
            taken.addAll(made.strands());
            running.add(made);
            launched.add(made);
        }
        return launched;
    }

    /**
     * 空いているすべての糸に、星を1つずつ走らせる。段階が変わったときに使う。
     *
     * <p>数も逃げ場も選ばない。代わりに、予告を {@link #SWEEP_WARN} まで延ばす。
     */
    public List<Luminary> sweep() {
        List<Luminary> launched = idle().stream().map(strand -> new Luminary(Luminary.Kind.STAR,
                List.of(strand.from(), strand.to()), List.of(strand.id()), SWEEP_WARN)).toList();
        running.addAll(launched);
        return launched;
    }

    /** 交わる糸へ1回だけ乗り移る星。交わる糸が無ければ null。 */
    private static Luminary hop(Strand strand, List<Strand> choice, Set<Integer> taken) {
        for (Strand other : choice) {
            if (other.id() == strand.id() || taken.contains(other.id())) {
                continue;
            }
            Strand.Crossing at = strand.crossing(other);
            if (at.gap() > CROSSING || at.here() * strand.length() < 2) {
                continue;
            }
            Vec3 end = at.there() < 0.5 ? other.to() : other.from();
            return new Luminary(Luminary.Kind.STAR, List.of(strand.from(), strand.from().lerp(strand.to(), at.here()),
                    other.from().lerp(other.to(), at.there()), end), List.of(strand.id(), other.id()));
        }
        return null;
    }

    private boolean leavesRefuge(Luminary added, Field field, List<Target> targets) {
        List<Luminary> all = new ArrayList<>(running);
        all.add(added);
        return targets.stream().allMatch(target -> refuge(target.feet(), all, field) != null);
    }

    /** 走る糸のどれからも {@link #CLEAR} 以上離れた、{@link #DODGE} 以内の場所。無ければ null。 */
    public static Vec3 refuge(Vec3 feet, List<Luminary> all, Field field) {
        for (double far = 0; far <= DODGE; far += 1.5) {
            for (int i = 0; i < (far == 0 ? 1 : 24); i++) {
                double angle = 2 * Math.PI * i / 24;
                Vec3 spot = new Vec3(feet.x() + Math.cos(angle) * far, field.center().y(),
                        feet.z() + Math.sin(angle) * far);
                if (field.holds(spot.x(), spot.z(), 0.5) && all.stream().allMatch(each -> clear(each, spot))) {
                    return spot;
                }
            }
        }
        return null;
    }

    private static boolean clear(Luminary each, Vec3 spot) {
        List<Vec3> ahead = each.ahead();
        for (int i = 0; i + 1 < ahead.size(); i++) {
            if (Wisp.gap(ahead.get(i), ahead.get(i + 1), spot, 1.8) < CLEAR) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------ 進み

    /** 糸の寿命を進め、走り終えた星と月を、使った糸ごと片付ける。 */
    public void tick() {
        for (Iterator<Luminary> each = running.iterator(); each.hasNext();) {
            Luminary one = each.next();
            if (one.done()) {
                each.remove();
                one.strands().forEach(this::drop);
            }
        }
        Set<Integer> held = held();
        for (Strand strand : strands()) {
            if (ages.merge(strand.id(), 1, Integer::sum) >= LIFE_TICKS && !held.contains(strand.id())) {
                drop(strand.id());
            }
        }
    }

    private void drop(int id) {
        strands.remove(id);
        ages.remove(id);
    }

    private Set<Integer> held() {
        Set<Integer> held = new HashSet<>();
        running.forEach(each -> held.addAll(each.strands()));
        return held;
    }

    public List<Strand> strands() {
        return new ArrayList<>(strands.values());
    }

    /** まだ何も走っていない糸。古い順。 */
    public List<Strand> idle() {
        Set<Integer> held = held();
        return new ArrayList<>(strands.values().stream().filter(each -> !held.contains(each.id())).toList());
    }

    public List<Luminary> running() {
        return List.copyOf(running);
    }

    /** 糸も星も月もすべてほどく。 */
    public void unravel() {
        strands.clear();
        ages.clear();
        running.clear();
    }
}
