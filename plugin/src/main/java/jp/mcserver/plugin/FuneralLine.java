package jp.mcserver.plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleFunction;
import jp.mcserver.core.raid.Facing;
import jp.mcserver.core.raid.Procession;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;

/**
 * 不帰の巡礼者に従う葬列（`raid_species.md` §4「葬列」）。
 *
 * <p>亡者は体力を持たず、人を狙わず、列から離れない。<b>体は動かさず</b>、巡礼者の歩いた跡を
 * たどって場所と向きだけが変わる。列は途切れない壁として扱い、体と体のあいだにも当たる。
 */
final class FuneralLine {

    /** 表示を送る間隔（tick）。そのあいだは描画側が滑らかに動かす。 */
    private static final int UPDATE = 4;
    /** 薄い姿から現れきるまでと、当たるようになるまで（tick）。 */
    private static final int APPEAR_TICKS = 12;
    private static final int SOLID_TICKS = 20;
    /** 送られて消えるまで（tick）。 */
    private static final int SEND_TICKS = 24;
    /** 新しい亡者が加わる間隔（tick）。 */
    private static final int JOIN_TICKS = 10;
    /** 最も長い列に足りるだけ、跡を覚えておく長さ（ブロック）。 */
    private static final double REMEMBERED = 26;

    private final PilgrimBoss owner;
    private final Procession.Trail trail = new Procession.Trail(REMEMBERED);
    private final List<Mourner> line = new ArrayList<>();
    private final List<Leaving> leaving = new ArrayList<>();
    private final Map<UUID, Integer> touched = new HashMap<>();
    private Interaction handle;
    private int wanted;
    private int joinIn;
    private int joined;
    private int sent;
    private int sentAt = -Procession.SEND_INTERVAL;
    private int clock;
    private boolean wasWalking;

    FuneralLine(PilgrimBoss owner) {
        this.owner = owner;
    }

    /** 列の1人。 */
    private static final class Mourner {
        private final Procession.Shade shade;
        private PropDisplay display;
        private double yaw;
        private int age;

        private Mourner(Procession.Shade shade) {
            this.shade = shade;
        }
    }

    /** 送られて消えていく1人。 */
    private static final class Leaving {
        private final Mourner mourner;
        private int ticks;

        private Leaving(Mourner mourner) {
            this.mourner = mourner;
        }
    }

    // ------------------------------------------------------------ 並び

    /** 歩いた跡を敷き直す。{@code place} は、先頭から戻った長さに対する場所（x, z）である。 */
    void lay(DoubleFunction<double[]> place) {
        trail.clear();
        for (double back = REMEMBERED - 1; back >= 0; back -= 0.25) {
            double[] at = place.apply(back);
            trail.push(at[0], at[1]);
        }
    }

    void follow(double x, double z) {
        trail.push(x, z);
    }

    /** 列の人数を決める。足りないぶんは、最後尾へ1人ずつ加わる。 */
    void muster(int size, boolean atOnce) {
        wanted = size;
        while (atOnce && line.size() < wanted) {
            join();
        }
    }

    /** 返しが終わるたびに、送られたぶんが少しずつ戻る。{@code most} は、もとの人数である。 */
    void grow(int most) {
        wanted = Math.max(wanted, Math.min(most, wanted + Procession.RETURNING));
    }

    int size() {
        return line.size();
    }

    int sent() {
        return sent;
    }

    private void join() {
        Mourner mourner = new Mourner(Procession.Shade.at(joined++));
        line.add(mourner);
        show(mourner, line.size() - 1);
    }

    private void show(Mourner mourner, int index) {
        Location at = place(index);
        mourner.age = 0;
        mourner.yaw = yaw(index);
        mourner.display = new PropDisplay(at, mourner.shade.fades().get(Procession.Shade.FADES - 1));
        mourner.display.face(mourner.yaw);
        owner.particles(Particle.SOUL, at.clone().add(0, 0.8, 0), 3, 0.3);
    }

    private Location place(int index) {
        Procession.Step step = trail.back(Procession.behind(index));
        Location at = owner.stageCenter();
        at.setX(step.x());
        at.setZ(step.z());
        at.setY(owner.groundY(at));
        return at;
    }

    private double yaw(int index) {
        Procession.Step step = trail.back(Procession.behind(index));
        return Facing.of(step.dx(), step.dz());
    }

    // ------------------------------------------------------------ 1tick

    void tick(int now, boolean walking) {
        clock = now;
        // 止まった直後にも1回だけ送り、足取りの途中で止まって見えないようにする
        boolean moving = walking ? now % UPDATE == 0 : wasWalking;
        wasWalking = walking;
        if (line.size() < wanted && --joinIn <= 0) {
            joinIn = JOIN_TICKS;
            join();
        }
        for (int i = 0; i < line.size(); i++) {
            Mourner mourner = line.get(i);
            mourner.age++;
            if (mourner.age == APPEAR_TICKS / 2) {
                mourner.display.show(mourner.shade.fades().get(0));
            } else if (mourner.age == APPEAR_TICKS) {
                mourner.display.show(mourner.shade.model());
            }
            if (moving) {
                Location at = place(i);
                mourner.display.glide(at, UPDATE);
                double yaw = yaw(i);
                if (Math.abs(Facing.normalize(yaw - mourner.yaw)) > 1) {
                    mourner.yaw = yaw;
                    mourner.display.turnTo(yaw, UPDATE);
                }
            }
            if (now % 6 == i % 6) {
                owner.mist(place(i));
            }
        }
        holdTail();
        touch();
        fade();
    }

    /** 列に触れた人を打つ。1秒に1回まで。 */
    private void touch() {
        List<Procession.Step> solid = new ArrayList<>();
        for (int i = 0; i < line.size(); i++) {
            if (line.get(i).age >= SOLID_TICKS) {
                solid.add(trail.back(Procession.behind(i)));
            }
        }
        if (solid.isEmpty()) {
            return;
        }
        for (Player player : owner.playersInStage()) {
            Location at = player.getLocation();
            double height = at.getY() - owner.origin().getY();
            if (height < -1 || height >= Procession.TOUCH_HEIGHT || distance(solid, at) > Procession.TOUCH_RADIUS) {
                continue;
            }
            Integer last = touched.get(player.getUniqueId());
            if (last != null && clock - last < Procession.TOUCH_INTERVAL) {
                continue;
            }
            touched.put(player.getUniqueId(), clock);
            owner.wound(player, Procession.TOUCH_DAMAGE * owner.damageMultiplier());
            owner.playHitEffect(at);
            owner.particles(Particle.SOUL, at.clone().add(0, 1, 0), 12, 0.4);
        }
    }

    private static double distance(List<Procession.Step> line, Location at) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < line.size(); i++) {
            best = Math.min(best, Procession.distance(at.getX(), at.getZ(), line.get(Math.max(0, i - 1)),
                    line.get(i)));
        }
        return best;
    }

    /** その場所から最も近い亡者の位置。列が無ければ null。 */
    Location nearest(Location from) {
        Location best = null;
        for (int i = 0; i < line.size(); i++) {
            Location at = place(i);
            if (best == null || at.distanceSquared(from) < best.distanceSquared(from)) {
                best = at;
            }
        }
        return best;
    }

    // ------------------------------------------------------------ 最後尾と、送り

    /** 打てるのは最後尾の1人だけである。当たり判定も1つだけ置き、いつも最後尾に付ける。 */
    private void holdTail() {
        Location at = tail();
        if (at == null) {
            if (handle != null) {
                handle.remove();
                handle = null;
            }
            return;
        }
        if (handle == null || !handle.isValid()) {
            handle = at.getWorld().spawn(at, Interaction.class, entity -> {
                entity.setInteractionWidth(1.1f);
                entity.setInteractionHeight(2.1f);
                entity.setResponsive(true);
                entity.setPersistent(false);
            });
        } else {
            handle.teleport(at);
        }
        if (clock % 5 == 0 && ready()) {
            // 送れるようになった最後尾は、立ちのぼる魂で分かる
            owner.particles(Particle.SCULK_SOUL, at.clone().add(0, 1.9, 0), 1, 0.15);
        }
    }

    /** 最後尾を送れるか。1人送った直後は、次の者が追いつくまで待つ。 */
    boolean ready() {
        return clock - sentAt >= Procession.SEND_INTERVAL;
    }

    boolean isTail(UUID entity) {
        return handle != null && handle.getUniqueId().equals(entity);
    }

    Location tail() {
        return line.isEmpty() ? null : place(line.size() - 1);
    }

    /** 最後尾を送る。これまでに送った数を返す。 */
    int sendTail() {
        Mourner mourner = line.remove(line.size() - 1);
        wanted--;
        Location at = mourner.display.location();
        owner.particles(Particle.SOUL, at.clone().add(0, 1, 0), 16, 0.4);
        mourner.display.show(mourner.shade.fades().get(0));
        mourner.display.glide(at.clone().add(0, 1.2, 0), SEND_TICKS);
        leaving.add(new Leaving(mourner));
        sentAt = clock;
        return ++sent;
    }

    private void fade() {
        for (Iterator<Leaving> each = leaving.iterator(); each.hasNext();) {
            Leaving gone = each.next();
            gone.ticks++;
            if (gone.ticks == SEND_TICKS / 2) {
                gone.mourner.display.show(gone.mourner.shade.fades().get(1));
                if (!gone.mourner.display.authored()) {
                    gone.mourner.display.shrink(SEND_TICKS / 2);
                }
            } else if (gone.ticks >= SEND_TICKS) {
                gone.mourner.display.remove();
                each.remove();
            }
        }
    }

    // ------------------------------------------------------------ 霧渡り

    /** 霧に入る。表示だけを消し、並びは覚えておく。 */
    void vanish() {
        for (Mourner mourner : line) {
            mourner.display.remove();
        }
    }

    /** 敷き直した跡の上へ、同じ並びで現れる。 */
    void appear() {
        for (int i = 0; i < line.size(); i++) {
            show(line.get(i), i);
        }
    }

    // ------------------------------------------------------------ 片付け

    /** 討たれたとき、残った全員が魂になって立ちのぼる。 */
    void farewell() {
        for (int i = 0; i < line.size(); i++) {
            owner.particles(Particle.SOUL, place(i).add(0, 1, 0), 14, 0.4);
        }
    }

    void discard() {
        line.forEach(mourner -> mourner.display.remove());
        leaving.forEach(gone -> gone.mourner.display.remove());
        line.clear();
        leaving.clear();
        if (handle != null) {
            handle.remove();
            handle = null;
        }
    }
}
