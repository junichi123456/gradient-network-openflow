package jp.mcserver.plugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import jp.mcserver.core.raid.Animation;
import jp.mcserver.core.raid.Eminence;
import jp.mcserver.core.raid.Facing;
import jp.mcserver.core.raid.Loom;
import jp.mcserver.core.raid.Luminary;
import jp.mcserver.core.raid.Orbit;
import jp.mcserver.core.raid.RaidSpecies;
import jp.mcserver.core.raid.Stage;
import jp.mcserver.core.raid.Strand;
import jp.mcserver.core.raid.Vec3;
import jp.mcserver.core.raid.WeaverDefinition;
import jp.mcserver.core.raid.WeaverRite;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;

/**
 * 綻びの織女（`raid_species.md` §5）。
 *
 * <p>糸を張り、その糸を星と月に走らせる。技の順番は {@link WeaverRite}、糸と走る道は {@link Loom} が決め、
 * ここは表示・当たり・硬直だけを受け持つ。糸と星は絶えず出続け、本人は人のそばを歩いて場所を変える。
 * まわりを常に1つの月が巡る（{@link Orbit}）。
 */
final class WeaverBoss extends RaidBossBase {

    private static final Tuning TUNING = new Tuning(0, 0, WeaverDefinition.PLAYER_HEIGHT,
            WeaverDefinition.ATTACK_RANGE_BLOCKS, WeaverDefinition.MAX_TURN_DEGREES, 0, 1, "織女");

    /** 歩いていく先の、狙う相手からの距離（ブロック）。 */
    private static final double KEEP = 5;
    /** 戦場の端から離れておく幅（ブロック）。 */
    private static final double MARGIN = 5;
    /** 着いてから、人の方を向いて立ち止まる長さ（tick）。 */
    private static final int PAUSE_TICKS = 45;

    private final Random random = new Random();
    private final Loom loom = new Loom(random);
    private final WeaverRite rite = new WeaverRite(random);
    private final Map<Eminence, Animation> gestures = new EnumMap<>(Eminence.class);
    private final List<Map<Eminence, Animation>> strides = new ArrayList<>();
    private final Animation idle = WeaverDefinition.idle();
    private final Animation bared = WeaverDefinition.bared();
    private final Animation[] glides = {WeaverDefinition.glide(0), WeaverDefinition.glide(1), WeaverDefinition.glide(2)};

    private int form;
    private int clock;
    /** 歩いていく先。立ち止まっているあいだは null。 */
    private double[] goal;
    private double heading;
    private int walked;

    private final Map<Integer, StrandDisplay> threads = new HashMap<>();
    private final List<StrandDisplay> fading = new ArrayList<>();
    private final Map<Luminary, Flight> flights = new HashMap<>();
    /** まわりを巡る月。戦いが始まってから、片付けるまで消えない。 */
    private Orbit orbit;
    private PropDisplay moon;
    private PropDisplay cocoon;
    /** いまのスポットライトに、だれかが攻撃を当てたか。 */
    private boolean taken;

    /** 硬直が解ける時刻と、星と月に当たらない期限（{@link #clock}）。 */
    private final Map<UUID, Integer> stunned = new HashMap<>();
    private final Map<UUID, Integer> spared = new HashMap<>();
    private final Map<UUID, double[]> steps = new HashMap<>();
    private final NamespacedKey stunKey;

    /** 走っている星か月1つの表示。 */
    private static final class Flight {
        final PropDisplay body;
        final List<StrandDisplay> guides;
        final Set<UUID> struck = new HashSet<>();
        float spin;

        Flight(PropDisplay body, List<StrandDisplay> guides) {
            this.body = body;
            this.guides = guides;
        }
    }

    WeaverBoss(RaidPlugin plugin, Location origin) {
        this(plugin, origin, 0, false);
    }

    /**
     * 向きと登場の仕方を指定して出す。
     *
     * @param facingYaw 体の向き（度）。0 が南、180 が北
     * @param dropIn    true なら渡された高さから自由落下して地表面に到達する
     */
    WeaverBoss(RaidPlugin plugin, Location origin, double facingYaw, boolean dropIn) {
        super(plugin, WeaverDefinition.boss(), TUNING, origin, facingYaw, dropIn);
        heading = facingYaw;
        stunKey = new NamespacedKey(plugin, "weaver_stun");
        for (Eminence skill : Eminence.values()) {
            gestures.put(skill, WeaverDefinition.gesture(skill));
        }
        for (int stage = 0; stage < 3; stage++) {
            Map<Eminence, Animation> walking = new EnumMap<>(Eminence.class);
            for (Eminence skill : Eminence.values()) {
                walking.put(skill, WeaverDefinition.gesture(skill, stage));
            }
            strides.add(walking);
        }
    }

    // ------------------------------------------------------------ 進み

    @Override
    protected boolean conducts() {
        return true;
    }

    @Override
    protected void conduct() {
        if (clock++ == 0) {
            announce("§6糸を繰る音がする。§7彼女は、もう無い国の地図を縫い続けている");
        }
        watch();
        thaw();
        fly();
        circle();
        loom.tick();
        if (exposed()) {
            goal = null;
            play(bared, clock);
        } else {
            cast();
            move();
        }
        syncThreads();
    }

    private Loom.Field field() {
        Location center = stageCenter();
        return new Loom.Field(new Vec3(center.getX(), origin().getY(), center.getZ()), Stage.DEFAULT_RADIUS);
    }

    private static Vec3 vec(Location at) {
        return new Vec3(at.getX(), at.getY(), at.getZ());
    }

    private Location at(Vec3 point) {
        return new Location(origin().getWorld(), point.x(), point.y(), point.z());
    }

    /** 人の進む向きを覚える。垂直の糸の2本めを、進む先へ置くために使う。 */
    private void watch() {
        Map<UUID, double[]> now = new HashMap<>();
        for (Player player : playersInStage()) {
            Location here = player.getLocation();
            double[] last = steps.get(player.getUniqueId());
            double dx = last == null ? 0 : here.getX() - last[0];
            double dz = last == null ? 0 : here.getZ() - last[1];
            double far = Math.hypot(dx, dz);
            Vector view = here.getDirection().setY(0);
            if (far < 0.03) {
                // 立ち止まっていれば、向いている方へ進むとみなす
                dx = view.getX();
                dz = view.getZ();
                far = Math.hypot(dx, dz);
            }
            now.put(player.getUniqueId(), far < 1e-4 ? new double[] {here.getX(), here.getZ(), 1, 0}
                    : new double[] {here.getX(), here.getZ(), dx / far, dz / far});
        }
        steps.clear();
        steps.putAll(now);
    }

    private List<Loom.Target> targets() {
        List<Loom.Target> found = new ArrayList<>();
        double floor = origin().getY();
        for (double[] step : steps.values()) {
            found.add(new Loom.Target(new Vec3(step[0], floor, step[1]), new Vec3(step[2], 0, step[3])));
        }
        return found;
    }

    // ------------------------------------------------------------ 技

    private void cast() {
        for (WeaverRite.Beat beat : rite.tick(form, !steps.isEmpty())) {
            if (!beat.released()) {
                begin(beat.skill());
            } else if (beat.skill().role() == Eminence.Role.LAY) {
                loom.lay(beat.skill(), form, field(), vec(origin()), targets());
                ring("block.tripwire.attach", 1.2f, 0.7f);
                ring("item.crossbow.shoot", 0.7f, 1.7f);
            }
        }
        Eminence skill = rite.casting();
        if (skill == Eminence.SPOTLIGHT) {
            goal = null;
            spotlight(rite.castTick());
        } else if (skill != null && skill.role() == Eminence.Role.LAY && rite.castTick() < skill.release()
                && clock % 3 == 0) {
            lit(origin().add(0, 2.2, 0), Particle.WAX_ON, 3, 0.9);
        }
    }

    private void begin(Eminence skill) {
        if (rite.casting() == skill) {
            replay();
        }
        // 技は絶えず出るので、会話欄には流さない。攻撃の知らせは、糸を張る知らせで上書きしない
        boolean quiet = rite.casting() != skill;
        String hint = switch (skill.role()) {
            case LAY -> "  糸が張られる（1秒後に星が走る）";
            case RUN -> skill == Eminence.STARLIGHT ? "  白く光る糸を、星が走る" : "  青く光る糸を、月が渡る";
            case LURE -> "  手を止めろ";
        };
        NamedTextColor color = switch (skill.role()) {
            case LAY -> NamedTextColor.GOLD;
            case RUN -> skill == Eminence.STARLIGHT ? NamedTextColor.WHITE : NamedTextColor.AQUA;
            case LURE -> NamedTextColor.RED;
        };
        for (Player player : quiet ? List.<Player>of() : playersInStage()) {
            player.sendActionBar(Component.text(skill.title(), color).append(Component.text(hint, NamedTextColor.GRAY)));
        }
        switch (skill) {
            case STARLIGHT -> {
                ring("block.amethyst_block.resonate", 1.2f, 1.6f);
                launch(Luminary.Kind.STAR, skill);
            }
            case MOONLIGHT -> {
                ring("block.beacon.power_select", 1.0f, 0.6f);
                launch(Luminary.Kind.MOON, skill);
            }
            case SPOTLIGHT -> {
                taken = false;
                ring("block.note_block.chime", 1.4f, 0.6f);
                ring("item.armor.equip_chain", 1.4f, 0.6f);
            }
            default -> ring("block.wool.place", 1.2f, 0.6f);
        }
    }

    // ------------------------------------------------------------ 星と月

    private void launch(Luminary.Kind kind, Eminence skill) {
        show(loom.launch(kind, skill.count(form), form > 0, field(), targets()));
    }

    /** 走り始める星と月を、光る糸と一緒に表示する。 */
    private void show(List<Luminary> launched) {
        for (Luminary one : launched) {
            boolean star = one.kind() == Luminary.Kind.STAR;
            List<StrandDisplay> guides = new ArrayList<>();
            for (int i = 0; i + 1 < one.path().size(); i++) {
                Vec3 from = one.path().get(i);
                Vec3 to = one.path().get(i + 1);
                if (to.minus(from).length() > 0.05) {
                    guides.add(new StrandDisplay(origin().getWorld(), from, to,
                            star ? StrandDisplay.Look.STAR : StrandDisplay.Look.MOON));
                }
            }
            PropDisplay body = new PropDisplay(at(one.at()),
                    star ? WeaverDefinition.STAR_MODEL : WeaverDefinition.MOON_MODEL);
            flights.put(one, new Flight(body, guides));
        }
    }

    /** 星と月を1tick進める。予告のあいだは、走る道に沿って光の粒だけが先に流れる。 */
    private void fly() {
        List<Player> players = playersInStage();
        for (Luminary one : loom.running()) {
            Flight flight = flights.get(one);
            List<Vec3> passed = one.step();
            Location here = at(one.at());
            flight.guides.forEach(StrandDisplay::tick);
            turn(one, flight);
            if (passed.size() < 2) {
                foretell(one);
                continue;
            }
            flight.body.move(here);
            boolean star = one.kind() == Luminary.Kind.STAR;
            if (one.age() == one.warn() + 1) {
                sing(here, star ? "entity.firework_rocket.launch" : "block.beacon.activate", 1.6f, star ? 1.5f : 0.5f);
            }
            if (star) {
                lit(at(passed.get(0).lerp(one.at(), 0.5)), Particle.END_ROD, 2, 0.12);
            } else if (clock % 3 == 0) {
                lit(here, Particle.SOUL_FIRE_FLAME, 3, 1.3);
            }
            for (Player player : players) {
                if (safe(player) || flight.struck.contains(player.getUniqueId())
                        || !one.touches(passed, vec(player.getLocation()), player.getHeight())) {
                    continue;
                }
                flight.struck.add(player.getUniqueId());
                strike(player, one.kind(), one.heading());
            }
            if (one.done()) {
                here.getWorld().spawnParticle(Particle.END_ROD, here, star ? 10 : 24, 0.3, 0.3, 0.3, star ? 0.08 : 0.12);
                sing(here, "block.amethyst_block.break", 1.2f, star ? 1.6f : 0.6f);
            }
        }
        flights.entrySet().removeIf(each -> {
            if (!each.getKey().done()) {
                return false;
            }
            retire(each.getValue());
            return true;
        });
    }

    /** 巡る月を1tick進める。織女が歩けば、中心ごと付いていく。弱点が開いていても止まらない。 */
    private void circle() {
        Vec3 feet = vec(origin());
        if (orbit == null) {
            orbit = new Orbit(feet);
            moon = new PropDisplay(at(orbit.at()), WeaverDefinition.MOON_MODEL);
        }
        orbit.step(feet);
        Location here = at(orbit.at());
        moon.move(here);
        if (clock % 2 == 0) {
            float spin = clock * 0.025f;
            moon.spin(new Quaternionf().rotateY(spin).rotateX(spin * 0.6f), 2);
        }
        if (clock % 3 == 0) {
            lit(here, Particle.SOUL_FIRE_FLAME, 2, 1.3);
            // 1秒後に通る床を示す
            lit(at(orbit.ahead(feet, 20)).subtract(0, Orbit.HEIGHT - 0.15, 0), Particle.SOUL_FIRE_FLAME, 2, 0.15);
        }
        if (clock % 40 == 0) {
            sing(here, "block.beacon.ambient", 1.2f, 0.5f);
        }
        for (Player player : playersInStage()) {
            // 当たらない期限が切れたときに、まだ触れていれば当たる
            if (!safe(player) && orbit.strikes(player.getUniqueId(), vec(player.getLocation()), player.getHeight())) {
                strike(player, Luminary.Kind.MOON, null);
            }
        }
    }

    private void turn(Luminary one, Flight flight) {
        if (clock % 2 != 0) {
            return;
        }
        boolean star = one.kind() == Luminary.Kind.STAR;
        flight.spin += star ? 0.5f : 0.05f;
        flight.body.spin(new Quaternionf().rotateY(flight.spin).rotateX(flight.spin * 0.6f), 2);
    }

    /** 走り出す側から、道の上を粒が流れて行き先を示す。 */
    private void foretell(Luminary one) {
        if (!one.warning()) {
            return;
        }
        double whole = 0;
        for (int i = 0; i + 1 < one.path().size(); i++) {
            whole += one.path().get(i + 1).minus(one.path().get(i)).length();
        }
        double left = whole * ((one.age() % 12) / 12.0);
        for (int i = 0; i + 1 < one.path().size(); i++) {
            double leg = one.path().get(i + 1).minus(one.path().get(i)).length();
            if (left <= leg) {
                Vec3 at = one.path().get(i).lerp(one.path().get(i + 1), leg < 1e-6 ? 0 : left / leg);
                boolean star = one.kind() == Luminary.Kind.STAR;
                lit(at(at), star ? Particle.ELECTRIC_SPARK : Particle.SOUL_FIRE_FLAME, star ? 4 : 2, 0.06);
                return;
            }
            left -= leg;
        }
    }

    private void strike(Player player, Luminary.Kind kind, Vec3 heading) {
        wound(player, kind.damage() * damageMultiplier());
        playHitEffect(player.getLocation());
        spared.put(player.getUniqueId(), clock + WeaverDefinition.MERCY_TICKS);
        if (kind == Luminary.Kind.STAR) {
            hurl(player, heading);
        }
    }

    /**
     * 星の進む向きへ吹き飛ばす。上から来た星では、星から離れる向きにする。
     *
     * <p>浮かせて飛ばすと、宙で約6.8倍、着いてから約0.8倍の距離を滑る。
     */
    private void hurl(Player player, Vec3 way) {
        Vector push = new Vector(way.x(), 0, way.z());
        if (push.length() < 0.3) {
            push = player.getLocation().toVector().subtract(origin().toVector()).setY(0);
        }
        if (push.lengthSquared() < 1e-4) {
            push = new Vector(0, 0, 1);
        }
        player.setVelocity(push.normalize().multiply(Luminary.STAR_KNOCK_BLOCKS / 7.6).setY(0.36));
    }

    private void retire(Flight flight) {
        flight.body.remove();
        flight.guides.forEach(guide -> {
            guide.fade();
            fading.add(guide);
        });
    }

    // ------------------------------------------------------------ スポットライト

    private void spotlight(int tick) {
        int release = Eminence.SPOTLIGHT.release();
        if (tick < release) {
            // 予兆。糸が足元から巻き上がる
            double t = (double) tick / release;
            for (int i = 0; i < 6; i++) {
                double angle = 2 * Math.PI * i / 6 + t * 4;
                lit(origin().add(Math.cos(angle) * 1.2, 3.8 * t, Math.sin(angle) * 1.2), Particle.END_ROD, 1, 0);
            }
            return;
        }
        if (tick == release) {
            cocoon = new PropDisplay(origin(), WeaverDefinition.COCOON_MODEL).face(bodyYaw());
            ring("block.trial_spawner.about_to_spawn_item", 0.6f, 1.6f);
            sound("entity.spider.ambient", 1.2f, 0.5f);
        }
        if (tick == release + Eminence.COVER_TICKS) {
            uncover();
            sound("block.wool.break", 1.4f, 0.6f);
            particles(Particle.END_ROD, origin().add(0, 2, 0), 24, 0.8);
            if (!taken) {
                open("§eだれも糸に触れなかった — 自分の糸に絡まり、弱点が露出");
            }
        }
    }

    private void uncover() {
        if (cocoon != null) {
            cocoon.remove();
            cocoon = null;
        }
    }

    @Override
    protected boolean wards(Player attacker) {
        if (stunned.containsKey(attacker.getUniqueId())) {
            return true;
        }
        if (cocoon == null) {
            return false;
        }
        taken = true;
        stun(attacker);
        return true;
    }

    /** 動きと跳躍を止める。攻撃は {@link #wards} が受け付けない。その場で消える修飾なので、落ちても残らない。 */
    private void stun(Player player) {
        stunned.put(player.getUniqueId(), clock + WeaverDefinition.STUN_TICKS);
        spared.put(player.getUniqueId(), clock + WeaverDefinition.STUN_TICKS + WeaverDefinition.MERCY_TICKS);
        for (Attribute each : List.of(Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH)) {
            AttributeInstance value = player.getAttribute(each);
            if (value != null && value.getModifier(stunKey) == null) {
                value.addTransientModifier(new AttributeModifier(stunKey, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
            }
        }
        player.setVelocity(new Vector());
        player.sendActionBar(Component.text("糸に絡め取られた", NamedTextColor.RED));
        sing(player.getLocation(), "block.cobweb.place", 1.4f, 0.7f);
        player.getWorld().spawnParticle(Particle.BLOCK, player.getLocation().add(0, 1, 0), 24, 0.3, 0.6, 0.3, 0,
                Material.COBWEB.createBlockData());
    }

    private void free(Player player) {
        for (Attribute each : List.of(Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH)) {
            AttributeInstance value = player.getAttribute(each);
            if (value != null && value.getModifier(stunKey) != null) {
                value.removeModifier(stunKey);
            }
        }
    }

    private void thaw() {
        for (Iterator<Map.Entry<UUID, Integer>> each = stunned.entrySet().iterator(); each.hasNext();) {
            Map.Entry<UUID, Integer> one = each.next();
            if (clock >= one.getValue()) {
                each.remove();
                Player player = org.bukkit.Bukkit.getPlayer(one.getKey());
                if (player != null) {
                    free(player);
                }
            }
        }
        spared.values().removeIf(until -> clock >= until);
    }

    private boolean safe(Player player) {
        return spared.containsKey(player.getUniqueId());
    }

    // ------------------------------------------------------------ 弱点

    private void open(String message) {
        if (enraged()) {
            announce("§7糸は緩まない — 激昂しているあいだ、弱点は閉じている");
            return;
        }
        uncover();
        rite.drop();
        exposeWeakPoint(WeaverDefinition.EXPOSURE_TICKS, message);
    }

    @Override
    protected void onDealt(Player attacker, double dealt) {
        calm();
    }

    @Override
    protected String[] enrageWords() {
        return new String[] {"§4激昂した — 星と月が重くなり、弱点が閉じる", "§7彼女に一撃を入れれば鎮まる"};
    }

    // ------------------------------------------------------------ 歩み

    /** 歩いて場所を変える。技は歩みと別に出るので、身振りは歩みに重ねる。 */
    private void move() {
        Eminence skill = rite.casting();
        if (goal == null && walked <= clock && skill != Eminence.SPOTLIGHT) {
            goal = pick();
        }
        Location here = origin();
        double far = goal == null ? 0 : Math.hypot(goal[0] - here.getX(), goal[1] - here.getZ());
        double step = WeaverDefinition.speed(form) / 20;
        if (goal == null || far <= step) {
            if (goal != null) {
                goal = null;
                walked = clock + PAUSE_TICKS;
            }
            if (skill == null) {
                play(idle, clock);
            } else {
                play(gestures.get(skill), rite.castTick());
            }
            return;
        }
        double dx = (goal[0] - here.getX()) / far;
        double dz = (goal[1] - here.getZ()) / far;
        heading = Facing.of(dx, dz);
        // 向き直り切らないうちは進まない。横滑りして見えるため
        if (Math.abs(Facing.normalize(heading - bodyYaw())) < 35) {
            Location to = here.clone().add(dx * step, 0, dz * step);
            to.setY(groundY(to));
            moveBody(to);
        }
        if (skill == null) {
            play(glides[form], clock);
        } else {
            play(strides.get(form).get(skill), rite.castTick());
        }
    }

    /** 近い人から {@link #KEEP} ブロックの、戦場の内側の1点。人が離れていれば追う。 */
    private double[] pick() {
        Location here = origin();
        double[] near = null;
        for (double[] each : steps.values()) {
            if (near == null || Math.hypot(each[0] - here.getX(), each[1] - here.getZ())
                    < Math.hypot(near[0] - here.getX(), near[1] - here.getZ())) {
                near = each;
            }
        }
        if (near == null) {
            return null;
        }
        Location center = stageCenter();
        for (int tries = 0; tries < 12; tries++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            double x = near[0] + Math.cos(angle) * KEEP;
            double z = near[1] + Math.sin(angle) * KEEP;
            boolean inside = Math.hypot(x - center.getX(), z - center.getZ()) < Stage.DEFAULT_RADIUS - MARGIN;
            // 人を突き抜けて反対側へは行かない
            boolean clear = (near[0] - here.getX()) * (x - here.getX()) + (near[1] - here.getZ()) * (z - here.getZ())
                    < Math.pow(Math.hypot(near[0] - here.getX(), near[1] - here.getZ()), 2);
            if (inside && clear && Math.hypot(x - here.getX(), z - here.getZ()) > 1.5) {
                return new double[] {x, z};
            }
        }
        return null;
    }

    @Override
    protected Double ownYaw() {
        if (exposed()) {
            return bodyYaw();
        }
        return goal != null ? heading : null;
    }

    // ------------------------------------------------------------ 糸の表示

    private void syncThreads() {
        Set<Integer> alive = new HashSet<>();
        for (Strand strand : loom.strands()) {
            alive.add(strand.id());
            threads.computeIfAbsent(strand.id(), id -> new StrandDisplay(origin().getWorld(), strand.from(),
                    strand.to(), StrandDisplay.Look.PLAIN));
        }
        threads.entrySet().removeIf(each -> {
            if (alive.contains(each.getKey())) {
                each.getValue().tick();
                return false;
            }
            each.getValue().fade();
            fading.add(each.getValue());
            return true;
        });
        fading.removeIf(StrandDisplay::tick);
    }

    /** 糸も星も月も、すべてほどく。 */
    private void unravel() {
        loom.unravel();
        flights.values().forEach(this::retire);
        flights.clear();
        uncover();
    }

    // ------------------------------------------------------------ 段階

    @Override
    protected void onPhaseTransition(RaidSpecies.Phase from, RaidSpecies.Phase to) {
        form = WeaverDefinition.form(to.name());
        uncover();
        // 糸はほどかない。場に残るすべての糸を、星が走る
        show(loom.sweep());
        ring("block.amethyst_block.resonate", 1.6f, 0.8f);
        ring("block.bell.resonate", 1.2f, 1.6f);
        goal = null;
        rite.restart(WeaverDefinition.PHASE_REST_TICKS);
    }

    @Override
    protected String phaseChangeWords() {
        return "張られたすべての糸を、星が走る";
    }

    @Override
    protected String caption() {
        return rite.casting() == null ? null : rite.casting().title();
    }

    // ------------------------------------------------------------ ダメージ

    /** 防具で軽減される攻撃として与える。盾では防げない。 */
    @Override
    protected void wound(Player target, double amount) {
        target.damage(amount, DamageSource.builder(DamageType.MOB_ATTACK).build());
    }

    // ------------------------------------------------------------ 片付けと表示

    @Override
    public String status() {
        return super.status() + String.format(" / 技 %s（次の糸 %dtick 張った回数 %d）糸 %d 本（うち空き %d）/ 走っている星と月 %d",
                rite.casting() == null ? "なし" : rite.casting().title(), rite.layIn(), rite.laid(), loom.strands().size(),
                loom.idle().size(), loom.running().size());
    }

    @Override
    public void despawn() {
        unravel();
        if (moon != null) {
            moon.remove();
            moon = null;
            orbit = null;
        }
        threads.values().forEach(StrandDisplay::remove);
        threads.clear();
        fading.forEach(StrandDisplay::remove);
        fading.clear();
        for (UUID id : stunned.keySet()) {
            Player player = org.bukkit.Bukkit.getPlayer(id);
            if (player != null) {
                free(player);
            }
        }
        stunned.clear();
        super.despawn();
    }

    // ------------------------------------------------------------ 効果音・色

    /** 技の合図は、どこにいても同じ大きさで届く。 */
    private void ring(String key, float volume, float pitch) {
        for (Player player : playersInStage()) {
            player.playSound(player.getLocation(), "minecraft:" + key, volume, pitch);
        }
    }

    private static void sing(Location at, String key, float volume, float pitch) {
        at.getWorld().playSound(at, "minecraft:" + key, volume, pitch);
    }

    /** 暗い会場でも光って見える粒。色つきの粉は周りの明るさに従い、会場では黒く沈む。 */
    private static void lit(Location at, Particle kind, int count, double spread) {
        at.getWorld().spawnParticle(kind, at, count, spread, spread, spread, 0);
    }

    private static void dust(Location at, Color color, float size, int count, double spread) {
        at.getWorld().spawnParticle(Particle.DUST, at, count, spread, spread, spread, 0,
                new Particle.DustOptions(color, size));
    }

    @Override
    protected void playSpawnEffect() {
        sound("block.wool.place", 1.6f, 0.5f);
        sound("entity.spider.ambient", 1.4f, 0.5f);
        lit(origin().add(0, 2, 0), Particle.WAX_ON, 40, 1.0);
    }

    @Override
    protected void playStepEffect() {
    }

    @Override
    protected void playLandEffect() {
        sound("entity.spider.step", 1.8f, 0.5f);
        lit(origin().add(0, 0.3, 0), Particle.WAX_ON, 40, 1.4);
    }

    @Override
    protected void playHitEffect(Location targetLocation) {
        sing(targetLocation, "block.amethyst_cluster.break", 1.6f, 0.8f);
        targetLocation.getWorld().spawnParticle(Particle.CRIT, targetLocation.clone().add(0, 1, 0), 14, 0.3, 0.4, 0.3, 0.1);
    }

    @Override
    protected void playChargeStartEffect() {
    }

    @Override
    protected void playEnrageEffect() {
        sound("entity.spider.hurt", 2.0f, 0.5f);
        dust(origin().add(0, 2, 0), Color.fromRGB(0xB0, 0x18, 0x1C), 2.0f, 50, 1.0);
    }

    /** 金の糸がほどけ、縫われていた口が一言だけ開く。 */
    @Override
    protected void playDefeatEffect() {
        sound("block.wool.break", 2.0f, 0.5f);
        sound("block.bell.resonate", 1.4f, 1.4f);
        lit(origin().add(0, 2, 0), Particle.WAX_ON, 90, 1.3);
        particles(Particle.END_ROD, origin().add(0, 2, 0), 40, 1.0);
        announce("§7口の縫い目がほどけた。§f「……あの子は、帰ってきましたか」");
    }

    @Override
    protected Particle boundaryParticle() {
        return Particle.END_ROD;
    }

    @Override
    protected Particle trailParticle() {
        return Particle.END_ROD;
    }

    @Override
    protected String motionSound(String motionName) {
        return "block.wool.place";
    }
}
