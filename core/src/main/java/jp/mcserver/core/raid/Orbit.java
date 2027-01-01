package jp.mcserver.core.raid;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 織女のまわりを常に巡る月（`raid_species.md` §5「巡る月」）。
 *
 * <p>戦いのあいだ消えない。織女が歩けば、月も中心ごと付いていく。大きさと威力は、糸を渡る月と同じである。
 */
public final class Orbit {

    /** 織女からの距離（ブロック）。 */
    public static final double RADIUS = 4;
    /** 1回転の長さ（6秒）。 */
    public static final int TURN_TICKS = 120;
    /** 月の中心の、床からの高さ（ブロック）。 */
    public static final double HEIGHT = 1.5;

    private final Set<Object> touching = new HashSet<>();
    private double angle;
    private Vec3 at;
    private List<Vec3> passed = List.of();

    /** {@code feet} は織女の足元。 */
    public Orbit(Vec3 feet) {
        at = place(feet, 0);
    }

    private static Vec3 place(Vec3 feet, double angle) {
        return feet.plus(new Vec3(Math.cos(angle) * RADIUS, HEIGHT, Math.sin(angle) * RADIUS));
    }

    /** 1tick 進める。 */
    public void step(Vec3 feet) {
        angle = (angle + 2 * Math.PI / TURN_TICKS) % (2 * Math.PI);
        Vec3 last = at;
        at = place(feet, angle);
        passed = List.of(last, at);
    }

    /**
     * 直前の {@link #step} で、その人に当たったか。
     *
     * <p>触れた瞬間の1回だけを数える。離れるまでは、触れ続けても当たらない。
     */
    public boolean strikes(Object who, Vec3 feet, double height) {
        boolean near = passed.size() == 2 && Wisp.gap(passed.get(0), passed.get(1), feet, height)
                <= Luminary.Kind.MOON.radius() + Luminary.BODY_HALF;
        return near ? touching.add(who) : touching.remove(who) && false;
    }

    public Vec3 at() {
        return at;
    }

    /** これから通る所。{@code ticks} 後の位置で、行き先の予告に使う。 */
    public Vec3 ahead(Vec3 feet, int ticks) {
        return place(feet, angle + 2 * Math.PI * ticks / TURN_TICKS);
    }
}
