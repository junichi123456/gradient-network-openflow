package jp.mcserver.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import jp.mcserver.core.raid.Facing;
import jp.mcserver.core.raid.MadKingDefinition;
import jp.mcserver.core.raid.PartTracker;
import jp.mcserver.core.raid.PhantomArmy;
import jp.mcserver.core.raid.RoyalField;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * 狂王の「覇権」——幻の軍勢を呼び出す系統（`raid_species.md` §3）。
 *
 * <p>王の技とは別に進む。寸法・時間・当たりの式は {@link PhantomArmy} が持ち、ここは
 * 狙う相手の割り振りと見せ方を受け持つ。兵は1回だけ動いて消える（取り巻きではない）。
 */
final class PhantomTrack {

    /** 呼び出した1組。 */
    private abstract class Unit {
        final List<PropDisplay> props = new ArrayList<>();
        final Set<UUID> struck = new HashSet<>();
        int tick;

        /** @return 役目を終えたか */
        abstract boolean advance();

        PropDisplay prop(Location at, int modelId) {
            PropDisplay prop = new PropDisplay(at, modelId);
            props.add(prop);
            return prop;
        }

        void vanish() {
            props.forEach(PropDisplay::remove);
            props.clear();
        }

        /** 途中で終わらせるとき、役目を終えた兵として崩れさせるもの。 */
        void release() {
            vanish();
        }

        /** 兵を、崩れて消える側へ渡す。 */
        void crumble(List<PropDisplay> soldiers, List<Integer> stages) {
            soldiers.forEach(soldier -> fading.add(new Fading(soldier, stages)));
            props.removeAll(soldiers);
        }
    }

    /** 役目を終え、崩れて消えていく兵。当たり判定は無い。 */
    private final class Fading {
        private final PropDisplay soldier;
        private final List<Integer> stages;
        private int tick;

        Fading(PropDisplay soldier, List<Integer> stages) {
            this.soldier = soldier;
            this.stages = stages;
        }

        boolean advance() {
            int stage = PhantomArmy.fadeStage(tick, stages.size());
            if (tick == 0 || stage != PhantomArmy.fadeStage(tick - 1, stages.size())) {
                soldier.show(stages.get(stage));
            }
            if (tick == 0 && !soldier.authored()) {
                soldier.shrink(PhantomArmy.FADE_TICKS);
            }
            if (tick % 5 == 0) {
                boss.particles(Particle.SOUL, soldier.location().add(0, 0.9, 0), 1, 0.35);
            }
            return ++tick > PhantomArmy.FADE_TICKS;
        }
    }

    /** 兵の足元の魔法陣。開いて、回りながら光り、閉じる。 */
    private final class Circle {
        private static final int OPEN_TICKS = 6;

        private final Location at;
        private final double size;
        private final PropDisplay disc;
        private int tick;

        Circle(Location foot, double size, int index) {
            // 隣の陣と重なっても、同じ高さでちらつかないようにする
            this.at = foot.clone().add(0, 0.03 + 0.004 * (index % 4), 0);
            this.size = size;
            this.disc = MadKingDefinition.authoredModels()
                    ? new PropDisplay(at, MadKingDefinition.CIRCLE_MODEL) : null;
            if (disc != null) {
                disc.morph(0.01, 0, 0);
            }
        }

        boolean advance() {
            tick++;
            if (disc == null) {
                if (tick % 4 == 1) {
                    boss.circle(at, size / 2, 10, Particle.WITCH);
                }
            } else if (tick == 2) {
                disc.morph(size, 50, OPEN_TICKS - 2);
            } else if (tick == OPEN_TICKS) {
                disc.morph(size, 200, PhantomArmy.CIRCLE_TICKS - 2 * OPEN_TICKS);
            } else if (tick == PhantomArmy.CIRCLE_TICKS - OPEN_TICKS) {
                disc.morph(0.01, 250, OPEN_TICKS);
            }
            return tick >= PhantomArmy.CIRCLE_TICKS;
        }

        void remove() {
            if (disc != null) {
                disc.remove();
            }
        }
    }

    /** 第二形態からは、兵の足元に魔法陣を出す。 */
    private boolean conjure(List<Location> feet, double size) {
        if (!PhantomArmy.circled(boss.phaseName())) {
            return false;
        }
        for (int i = 0; i < feet.size(); i++) {
            circles.add(new Circle(feet.get(i), size, i));
        }
        return true;
    }

    private final MadKingBoss boss;
    private final RoyalGround ground;
    private final Random random = new Random();
    private final List<Unit> units = new ArrayList<>();
    private final List<Fading> fading = new ArrayList<>();
    private final List<Circle> circles = new ArrayList<>();
    private PhantomArmy.Kind last;
    private int countdown = 100;

    PhantomTrack(MadKingBoss boss, RoyalGround ground) {
        this.boss = boss;
        this.ground = ground;
    }

    void tick(boolean paused) {
        for (Unit unit : List.copyOf(units)) {
            unit.tick++;
            if (unit.advance()) {
                unit.vanish();
                units.remove(unit);
            }
        }
        fading.removeIf(gone -> {
            boolean done = gone.advance();
            if (done) {
                gone.soldier.remove();
            }
            return done;
        });
        circles.removeIf(circle -> {
            boolean done = circle.advance();
            if (done) {
                circle.remove();
            }
            return done;
        });
        if (paused || --countdown > 0) {
            return;
        }
        List<Player> players = new ArrayList<>(boss.playersInStage());
        if (players.isEmpty()) {
            countdown = 20;
            return;
        }
        Collections.shuffle(players, random);
        String phase = boss.phaseName();
        countdown = PhantomArmy.interval(phase);
        PhantomArmy.Kind kind = PhantomArmy.pick(last, phase, ground.warning(),
                ground.anyStanding(), random);
        last = kind;
        summon(kind, players);
    }

    /** 指定した攻撃をいま出す。 */
    void summon(PhantomArmy.Kind kind, List<Player> players) {
        boss.announceMotion(kind.label());
        boss.sound("entity.evoker.prepare_summon", 1.2f, 0.7f);
        int groups = Math.min(players.size(), PhantomArmy.groups(boss.participants()));
        switch (kind) {
            case SPEARS -> {
                for (int i = 0; i < groups; i++) {
                    units.add(new Spears(players.get(i)));
                }
            }
            case VOLLEY -> {
                for (int i = 0; i < groups; i++) {
                    units.add(new Volley(players.get(i)));
                }
            }
            case CAVALRY -> units.add(new Cavalry(players.get(0)));
            case STONES -> stones(players);
        }
    }

    /** 高台の上にいる者を先に狙う。余りは狙った相手の近くへばらけさせる。 */
    private void stones(List<Player> players) {
        players.sort(java.util.Comparator.comparing((Player player) ->
                ground.heightAt(player.getLocation().getX(), player.getLocation().getZ()) == 0));
        int count = PhantomArmy.Stones.count(boss.participants());
        for (int i = 0; i < count; i++) {
            Location at = players.get(i % players.size()).getLocation();
            double spread = i < players.size() ? 0 : 5;
            double angle = random.nextDouble() * Math.PI * 2;
            units.add(new Stone(at.getX() + Math.cos(angle) * spread,
                    at.getZ() + Math.sin(angle) * spread));
        }
    }

    boolean cavalryRunning() {
        return units.stream().anyMatch(unit -> unit instanceof Cavalry);
    }

    int activeCount() {
        return units.size();
    }

    /** 何も残さずに片付ける。個体が消えるときに使う。 */
    void discard() {
        units.forEach(Unit::vanish);
        units.clear();
        dropCircles();
        fading.forEach(gone -> gone.soldier.remove());
        fading.clear();
    }

    private void dropCircles() {
        circles.forEach(Circle::remove);
        circles.clear();
    }

    /** いま出ている攻撃を止め、次の間隔を数え直す。槍兵と弓兵は崩れて消える。 */
    void clear() {
        units.forEach(Unit::release);
        units.forEach(Unit::vanish);
        units.clear();
        dropCircles();
        countdown = PhantomArmy.interval(boss.phaseName());
    }

    // ------------------------------------------------------------ 補助

    private Vector randomDirection() {
        double angle = random.nextDouble() * Math.PI * 2;
        return new Vector(Math.cos(angle), 0, Math.sin(angle));
    }

    /** 魔法陣が開いてから、兵がせり上がり始めるまでと、上がりきるまで（tick）。 */
    private static final int RISE_TICK = 6;
    private static final int RISE_TICKS = 10;

    /** 中心の点から、{@code u} に沿った長さと横幅の長方形の縁を光らせる。 */
    private void rectangle(Location center, Vector u, double length, double width,
                           Particle particle) {
        Vector v = new Vector(-u.getZ(), 0, u.getX());
        for (double a = -0.5; a <= 0.5001; a += 1 / Math.max(2, Math.ceil(length))) {
            for (int side = -1; side <= 1; side += 2) {
                dot(center, u.clone().multiply(a * length).add(v.clone().multiply(side * width / 2)),
                        particle);
            }
        }
        for (double a = -0.5; a <= 0.5001; a += 1 / Math.max(2, Math.ceil(width))) {
            for (int side = -1; side <= 1; side += 2) {
                dot(center, v.clone().multiply(a * width).add(u.clone().multiply(side * length / 2)),
                        particle);
            }
        }
    }

    private void dot(Location center, Vector offset, Particle particle) {
        center.getWorld().spawnParticle(particle, center.clone().add(offset).add(0, 0.25, 0),
                1, 0, 0, 0, 0);
    }

    // ------------------------------------------------------------ 槍衾

    private final class Spears extends Unit {
        private final Location center;
        private final Vector u;
        private final List<Location> feet = new ArrayList<>();

        Spears(Player target) {
            Location at = target.getLocation();
            center = ground.onFloor(ground.relativeX(at), ground.relativeZ(at));
            Vector away = at.toVector().subtract(boss.origin().toVector()).setY(0);
            u = away.lengthSquared() < 0.01 ? randomDirection() : away.normalize();
            Vector v = new Vector(-u.getZ(), 0, u.getX());
            int count = PhantomArmy.Spears.SOLDIERS;
            double gap = PhantomArmy.Spears.WIDTH / count;
            for (int i = 0; i < count; i++) {
                feet.add(center.clone().add(v.clone().multiply((i - (count - 1) / 2.0) * gap)));
            }
            conjure(feet, 1.75);
        }

        @Override
        void release() {
            crumble(List.copyOf(props), MadKingDefinition.SPEARMAN_FADES);
        }

        @Override
        boolean advance() {
            int strike = PhantomArmy.Spears.WARNING_TICKS;
            if (tick < strike && tick % 5 == 1) {
                rectangle(center, u, PhantomArmy.Spears.DEPTH, PhantomArmy.Spears.WIDTH,
                        Particle.SOUL_FIRE_FLAME);
            }
            if (tick == strike - 8) {
                // 地面の下に出しておき、突き上げに合わせてせり上げる
                for (Location foot : feet) {
                    prop(foot.clone().add(0, -2.4, 0), MadKingDefinition.SPEARMAN_MODEL)
                            .face(Facing.of(u.getX(), u.getZ()));
                }
            }
            if (tick == strike - 4) {
                glideAll(0, 4);
            }
            if (tick == strike) {
                boss.soundAt(center, "item.trident.throw", 1.4f, 0.6f);
            }
            if (tick >= strike && tick < strike + PhantomArmy.Spears.ACTIVE_TICKS) {
                for (Player player : boss.playersInStage()) {
                    Location at = player.getLocation();
                    double height = at.getY() - ground.floor();
                    if (height > -2 && height < PhantomArmy.Spears.REACH_HEIGHT
                            && PhantomArmy.Spears.hits(at.getX() - center.getX(),
                                    at.getZ() - center.getZ(), u.getX(), u.getZ())
                            && struck.add(player.getUniqueId())) {
                        boss.independentHit(player, center, PhantomArmy.Spears.DAMAGE, 0, 2.0, true);
                    }
                }
            }
            int end = strike + PhantomArmy.Spears.ACTIVE_TICKS + PhantomArmy.Spears.LINGER_TICKS;
            if (tick >= end) {
                release();
            }
            return tick >= end;
        }

        private void glideAll(double height, int ticks) {
            for (int i = 0; i < props.size(); i++) {
                props.get(i).glide(feet.get(i).clone().add(0, height, 0), ticks);
            }
        }
    }

    // ------------------------------------------------------------ 斉射

    private final class Volley extends Unit {
        /** 弓兵が並ぶ数。 */
        private static final int ARCHERS = 4;

        private final Location center;
        private final Vector u = randomDirection();
        /** 降ってくる向き。 */
        private final Vector fall;
        private final List<PropDisplay> arrows = new ArrayList<>();
        private final List<Location> feet = new ArrayList<>();
        private final List<PropDisplay> archers = new ArrayList<>();
        /** 魔法陣の中からせり上がるか。 */
        private final boolean rising;
        private final List<Location> landings = new ArrayList<>();

        Volley(Player target) {
            Location at = target.getLocation();
            center = ground.onFloor(ground.relativeX(at), ground.relativeZ(at));
            double angle = Math.toRadians(PhantomArmy.Volley.ANGLE_DEGREES);
            fall = u.clone().multiply(Math.cos(angle)).setY(-Math.sin(angle));
            Vector v = new Vector(-u.getZ(), 0, u.getX());
            for (int i = 0; i < ARCHERS; i++) {
                feet.add(center.clone().add(u.clone()
                        .multiply(-PhantomArmy.Volley.LENGTH / 2 - 2))
                        .add(v.clone().multiply((i - (ARCHERS - 1) / 2.0) * 1.7)));
            }
            rising = conjure(feet, 1.65);
            for (Location foot : feet) {
                archers.add(prop(foot.clone().add(0, rising ? -2.6 : 0, 0),
                        MadKingDefinition.ARCHER_MODEL).face(Facing.of(u.getX(), u.getZ())));
            }
        }

        @Override
        void release() {
            crumble(archers, MadKingDefinition.ARCHER_FADES);
        }

        @Override
        boolean advance() {
            if (rising && tick == RISE_TICK) {
                for (int i = 0; i < archers.size(); i++) {
                    archers.get(i).glide(feet.get(i), RISE_TICKS);
                }
            }
            if (tick < PhantomArmy.Volley.WARNING_TICKS && tick % 8 == 1) {
                rectangle(center, u, PhantomArmy.Volley.LENGTH, PhantomArmy.Volley.WIDTH,
                        Particle.SOUL_FIRE_FLAME);
            }
            for (int wave = 0; wave < PhantomArmy.Volley.WAVES; wave++) {
                int hit = PhantomArmy.Volley.WARNING_TICKS
                        + wave * PhantomArmy.Volley.WAVE_INTERVAL_TICKS;
                if (tick == hit - PhantomArmy.Volley.FLIGHT_TICKS - 2) {
                    loose();
                } else if (tick == hit - PhantomArmy.Volley.FLIGHT_TICKS) {
                    for (int i = 0; i < arrows.size(); i++) {
                        arrows.get(i).glide(landings.get(i), PhantomArmy.Volley.FLIGHT_TICKS);
                    }
                } else if (tick == hit) {
                    strike();
                }
            }
            boolean done = tick >= PhantomArmy.Volley.WARNING_TICKS + PhantomArmy.Volley.WAVES
                    * PhantomArmy.Volley.WAVE_INTERVAL_TICKS;
            if (done) {
                release();
            }
            return done;
        }

        /** 矢を空に出す。次のtickから、描画側に着地点まで動かさせる。 */
        private void loose() {
            arrows.forEach(PropDisplay::remove);
            props.removeAll(arrows);
            arrows.clear();
            landings.clear();
            Vector v = new Vector(-u.getZ(), 0, u.getX());
            for (int i = 0; i < PhantomArmy.Volley.ARROWS; i++) {
                Location land = center.clone()
                        .add(u.clone().multiply((random.nextDouble() - 0.5)
                                * PhantomArmy.Volley.LENGTH))
                        .add(v.clone().multiply((random.nextDouble() - 0.5)
                                * PhantomArmy.Volley.WIDTH));
                land = stopped(land);
                landings.add(land);
                arrows.add(prop(land.clone().subtract(fall.clone().multiply(16)),
                        MadKingDefinition.ARROW_MODEL).point(fall));
            }
            boss.soundAt(center, "entity.arrow.shoot", 1.6f, 0.6f);
        }

        /** 城壁や高台に遮られる矢は、そこで止めて見せる。 */
        private Location stopped(Location land) {
            Location at = land.clone().subtract(fall.clone().multiply(9));
            for (double t = 0; t < 9; t += 0.25) {
                if (boss.solidAt(at)) {
                    return at;
                }
                at.add(fall.clone().multiply(0.25));
            }
            return land.clone().subtract(fall.clone().multiply(0.4));
        }

        private void strike() {
            boss.soundAt(center, "entity.arrow.hit", 1.6f, 0.7f);
            for (Player player : boss.playersInStage()) {
                Location at = player.getLocation();
                double height = at.getY() - ground.floor();
                if (height > -2 && height < 8 && PhantomArmy.Volley.covers(
                        at.getX() - center.getX(), at.getZ() - center.getZ(), u.getX(), u.getZ())
                        && !sheltered(at)) {
                    boss.independentHit(player, at.clone().subtract(u), PhantomArmy.Volley.DAMAGE,
                            0.5, 0, true);
                }
            }
        }

        /** 足元から矢の来る方へたどり、何かに遮られるか。 */
        private boolean sheltered(Location feet) {
            Location at = feet.clone().add(0, 0.15, 0);
            for (double t = 0; t < 9; t += 0.2) {
                at.subtract(fall.clone().multiply(0.2));
                if (boss.solidAt(at)) {
                    return true;
                }
            }
            return false;
        }
    }

    // ------------------------------------------------------------ 騎馬の列

    private final class Cavalry extends Unit {
        private final Vector u;
        private final Vector v;
        private final List<Rider> riders = new ArrayList<>();
        private final Set<RoyalGround.Structure> rammed = new HashSet<>();
        private final boolean rising;
        private int stopped;

        /** 走り出す前の、脚を体の下に揃えたコマ。 */
        private static final int STANDING = 2;

        private final class Rider {
            private final PropDisplay prop;
            private final double offset;
            private final double run;
            private final Location start;
            /** 列の全員の脚が揃わないようにずらす。 */
            private final int beat;
            private double along;
            private double height;

            Rider(double offset, int index, boolean rising) {
                this.offset = offset;
                this.beat = index * 3 % 4;
                this.run = PhantomArmy.Cavalry.run(offset);
                this.along = -run / 2;
                this.start = at();
                this.prop = prop(start.clone().add(0, rising ? -3.2 : 0, 0),
                        MadKingDefinition.RIDER_FRAMES.get(STANDING))
                        .face(Facing.of(u.getX(), u.getZ()));
            }

            /** 駆ける脚のコマを送る。 */
            void step() {
                if (tick % PhantomArmy.Cavalry.FRAME_TICKS == 0) {
                    prop.show(MadKingDefinition.RIDER_FRAMES.get(
                            (tick / PhantomArmy.Cavalry.FRAME_TICKS + beat) % 4));
                }
            }

            Location at() {
                return ground.onFloor(u.getX() * along + v.getX() * offset,
                        u.getZ() * along + v.getZ() * offset).add(0, height, 0);
            }
        }

        Cavalry(Player target) {
            Location at = target.getLocation();
            double heading = Math.toRadians(PhantomArmy.Cavalry.heading(ground.relativeX(at),
                    ground.relativeZ(at), random.nextDouble() * 360));
            u = new Vector(Math.cos(heading), 0, Math.sin(heading));
            v = new Vector(-u.getZ(), 0, u.getX());
            int count = PhantomArmy.Cavalry.riders(boss.phaseName());
            rising = PhantomArmy.circled(boss.phaseName());
            for (int i = 0; i < count; i++) {
                riders.add(new Rider(PhantomArmy.Cavalry.offset(i, count), i, rising));
            }
            conjure(riders.stream().map(rider -> rider.start).toList(), 3.4);
            boss.soundAt(riders.get(count / 2).at(), "entity.horse.angry", 2.0f, 0.6f);
        }

        @Override
        boolean advance() {
            if (tick <= PhantomArmy.Cavalry.WARNING_TICKS) {
                if (rising && tick == RISE_TICK) {
                    riders.forEach(rider -> rider.prop.glide(rider.start, RISE_TICKS));
                }
                if (tick % 8 == 1) {
                    for (Rider rider : riders) {
                        for (double a = -rider.run / 2; a <= rider.run / 2; a += 1.5) {
                            dot(ground.onFloor(0, 0), u.clone().multiply(a)
                                    .add(v.clone().multiply(rider.offset)), Particle.SOUL_FIRE_FLAME);
                        }
                    }
                }
                return false;
            }
            for (Rider rider : List.copyOf(riders)) {
                gallop(rider);
            }
            if (tick % 3 == 0 && !riders.isEmpty()) {
                boss.soundAt(riders.get(riders.size() / 2).at(), "entity.horse.gallop", 2.0f, 0.7f);
            }
            if (!riders.isEmpty()) {
                return false;
            }
            rammed.forEach(ground::collapse);
            if (stopped >= PhantomArmy.Cavalry.STAGGER_COUNT) {
                boss.exposeWeakPoint(PartTracker.EXPOSURE_TICKS,
                        "§a騎兵 " + stopped + " 騎が城壁に砕けた — 王がよろめき、弱点が露出");
            }
            return true;
        }

        private void gallop(Rider rider) {
            Location at = rider.at();
            RoyalGround.Structure wall = ground.wallAhead(at.getX(), at.getZ(), u.getX(), u.getZ());
            if (wall != null) {
                stopped++;
                rammed.add(wall);
                boss.particles(Particle.EXPLOSION, at.clone().add(0, 1.2, 0), 3, 0.5);
                boss.soundAt(at, "entity.zombie.break_wooden_door", 1.4f, 0.6f);
                dismiss(rider);
                return;
            }
            rider.along += PhantomArmy.Cavalry.BLOCKS_PER_TICK;
            if (rider.along > rider.run / 2) {
                boss.particles(Particle.SOUL, at.clone().add(0, 1.0, 0), 12, 0.6);
                dismiss(rider);
                return;
            }
            // 高台は跳び越える。2ブロック先を見て上がり始める
            Location ahead = rider.at().add(u.clone().multiply(2));
            double wanted = Math.max(ground.heightAt(at.getX(), at.getZ()),
                    ground.heightAt(ahead.getX(), ahead.getZ()));
            rider.height += Math.max(-0.5, Math.min(1.0, wanted - rider.height));
            Location now = rider.at();
            rider.prop.move(now);
            rider.step();
            for (Player player : boss.playersInStage()) {
                Location feet = player.getLocation();
                double up = feet.getY() - now.getY();
                if (up < PhantomArmy.Cavalry.HEIGHT && up > -1.8
                        && PhantomArmy.Cavalry.hits(feet.getX() - now.getX(),
                                feet.getZ() - now.getZ(), u.getX(), u.getZ())
                        && struck.add(player.getUniqueId())) {
                    boss.independentHit(player, now, PhantomArmy.Cavalry.DAMAGE, 5, 2.5, true);
                }
            }
        }

        private void dismiss(Rider rider) {
            rider.prop.remove();
            props.remove(rider.prop);
            riders.remove(rider);
        }
    }

    // ------------------------------------------------------------ 投石

    private final class Stone extends Unit {
        private final Location mark;

        Stone(double x, double z) {
            double dx = x - ground.onFloor(0, 0).getX();
            double dz = z - ground.onFloor(0, 0).getZ();
            double far = Math.max(1, Math.hypot(dx, dz) / (RoyalField.OUTER_RADIUS - 1));
            mark = ground.onFloor(dx / far, dz / far);
            mark.add(0, ground.heightAt(mark.getX(), mark.getZ()), 0);
        }

        @Override
        boolean advance() {
            int land = PhantomArmy.Stones.WARNING_TICKS;
            if (tick < land && tick % 4 == 1) {
                boss.circle(mark, PhantomArmy.Stones.RADIUS, 24, Particle.FLAME);
            }
            if (tick == land - PhantomArmy.Stones.FALL_TICKS - 2) {
                prop(mark.clone().add(0, PhantomArmy.Stones.DROP_HEIGHT, 0),
                        MadKingDefinition.STONE_MODEL).face(random.nextInt(360));
            } else if (tick == land - PhantomArmy.Stones.FALL_TICKS) {
                props.get(0).glide(mark.clone().add(0, 0.6, 0), PhantomArmy.Stones.FALL_TICKS);
            } else if (tick == land) {
                boss.particles(Particle.EXPLOSION, mark.clone().add(0, 0.5, 0), 6, 1.2);
                boss.soundAt(mark, "entity.generic.explode", 1.6f, 0.7f);
                for (Player player : boss.playersInStage()) {
                    Location at = player.getLocation();
                    double up = at.getY() - mark.getY();
                    if (Math.hypot(at.getX() - mark.getX(), at.getZ() - mark.getZ())
                            <= PhantomArmy.Stones.RADIUS && up > -2.5 && up < 3) {
                        boss.independentHit(player, mark, PhantomArmy.Stones.DAMAGE, 3, 2, false);
                    }
                }
                ground.collapseNear(mark, PhantomArmy.Stones.RADIUS);
            }
            return tick >= land + 8;
        }
    }
}
