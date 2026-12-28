package jp.mcserver.plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import jp.mcserver.core.raid.Animation;
import jp.mcserver.core.raid.Facing;
import jp.mcserver.core.raid.Litany;
import jp.mcserver.core.raid.PilgrimDefinition;
import jp.mcserver.core.raid.PilgrimRoute;
import jp.mcserver.core.raid.Procession;
import jp.mcserver.core.raid.RaidSpecies;
import jp.mcserver.core.raid.Toll;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * 不帰の巡礼者（`raid_species.md` §4）。
 *
 * <p>自ら襲わず、人を追わない。進み方は {@link Litany}（呼び → 返し → 間）がすべて決め、
 * このクラスは<b>歩く・鳴らす・判定する</b>の3つを、その拍に合わせて行う。
 * 後ろに続く葬列は {@link FuneralLine} が受け持つ。
 *
 * <p><b>返しのあいだは、彼も葬列も止まる。</b>「動かない」を求められた人を列が轢かないためである。
 */
final class PilgrimBoss extends RaidBossBase {

    private static final Tuning TUNING = new Tuning(0, 0, PilgrimDefinition.PLAYER_HEIGHT,
            PilgrimDefinition.ATTACK_RANGE_BLOCKS, PilgrimDefinition.MAX_TURN_DEGREES, 0, 1, "巡礼者");

    private static final double STEP = PilgrimDefinition.MOVE_SPEED / 20;

    /** 鈴ごとの色。色だけに頼らないよう、必ず輪の動きと印を添える。 */
    private static final Color GOLD = Color.fromRGB(0xFF, 0xC8, 0x3C);
    private static final Color JADE = Color.fromRGB(0x2F, 0xD8, 0xA8);
    private static final Color CRACK = Color.fromRGB(0xF0, 0x58, 0x4C);
    private static final Color MIST = Color.fromRGB(0x7E, 0xA8, 0xA0);

    /** 返しの輪が、拍の何tick前から動き始めるか。 */
    private static final int RING_LEAD = 14;

    /** 名呼びで流れる、戦没者の名。敵味方を問わない。 */
    private static final List<String> NAMES = List.of("門番 オルド", "槍持ち レム", "旗手 ハーゲン",
            "弓兵 シーラ", "名も無き伝令", "鍛冶屋の三男 ロイ", "敵兵 カザン", "敵兵 ユルゲン", "看護人 メリル",
            "渡し守 トト", "炊事番 ギル", "見習い サナ", "敵将 ヴァルド", "羊飼い ノーマ", "双子の兄 エド",
            "双子の弟 テオ", "葬司 ベルナ", "葬司 イサク", "石工 ドナ", "名の読めない鈴");

    private final Random random = new Random();
    private final Litany litany = new Litany(random);
    private final FuneralLine line = new FuneralLine(this);
    private final Map<Toll, Animation> answers = new HashMap<>();
    private final Map<Toll, Animation> calls = new HashMap<>();
    private final Animation walk;
    private final Animation idle;
    private final Animation bared = PilgrimDefinition.bared();

    private PilgrimRoute route = PilgrimRoute.CIRCLE;
    /** 道の上の、起点からの長さ。道へ向かっている途中は null。 */
    private Double along;
    private double heading;
    private boolean started;
    private Litany.Part before = Litany.Part.REST;

    /** 返しの出来。返しの直前に戦場にいた人の分だけ作る。 */
    private final Map<UUID, Score> scores = new HashMap<>();
    /** 影を3つ送ったあと、次の間で開く弱点。 */
    private boolean owedExposure;
    private int clock;

    /** 霧渡りの行き先（道の上の長さ）と、現れるまでの残り。 */
    private Double crossing;
    private int crossingIn;

    /** 杖の跡。 */
    private final List<Location> prints = new ArrayList<>();

    /** 1人ぶんの返しの出来。 */
    private static final class Score {
        private final boolean[] met;
        private final boolean[] broken;
        private final boolean[] settled;
        private int wounds;
        private Location last;

        private Score(int beats, Location at) {
            met = new boolean[beats];
            broken = new boolean[beats];
            settled = new boolean[beats];
            last = at;
        }

        private boolean ok(int beat) {
            return met[beat] && !broken[beat];
        }

        private boolean perfect() {
            for (int i = 0; i < met.length; i++) {
                if (!ok(i)) {
                    return false;
                }
            }
            return true;
        }
    }

    PilgrimBoss(RaidPlugin plugin, Location origin) {
        this(plugin, origin, 0, false);
    }

    /**
     * 向きと登場の仕方を指定して出す。
     *
     * @param facingYaw 体の向き（度）。0 が南、180 が北
     * @param dropIn    true なら渡された高さから自由落下して地表面に到達する
     */
    PilgrimBoss(RaidPlugin plugin, Location origin, double facingYaw, boolean dropIn) {
        super(plugin, PilgrimDefinition.boss(), TUNING, origin, facingYaw, dropIn);
        heading = facingYaw;
        for (Toll toll : Toll.values()) {
            answers.put(toll, PilgrimDefinition.answer(toll));
            calls.put(toll, PilgrimDefinition.call(toll));
        }
        RaidSpecies.Behavior behavior = PilgrimDefinition.boss().phaseAt(100).behavior();
        walk = behavior.walkAnimation().orElseThrow();
        idle = behavior.idleAnimation().orElseThrow();
    }

    // ------------------------------------------------------------ 進み

    @Override
    protected boolean conducts() {
        return true;
    }

    @Override
    protected void conduct() {
        if (!started) {
            begin();
        }
        clock++;
        litany.tick(enraged());
        if (litany.part() != before) {
            before = litany.part();
            if (before == Litany.Part.REST) {
                conclude();
            }
        }
        boolean walking = walking();
        if (walking) {
            advance();
        }
        gesture(walking);
        line.tick(clock, walking);
        ringBells(walking);
        judge();
        cross();
        leaveMarks(walking);
        if (clock % 4 == 0 || litany.sinceBeat() == 0) {
            showMarks();
        }
    }

    private void begin() {
        started = true;
        Location here = origin();
        Procession.Step goal = route.at(route.nearest(here.getX() - centerX(), here.getZ() - centerZ()));
        double dx = goal.x() + centerX() - here.getX();
        double dz = goal.z() + centerZ() - here.getZ();
        double far = Math.max(1e-3, Math.hypot(dx, dz));
        heading = Facing.of(dx, dz);
        line.lay(back -> new double[] {here.getX() - dx / far * back, here.getZ() - dz / far * back});
        line.muster(Procession.size(litany.movement()), true);
        announce("§3鈴の音が聞こえる。§7決して走らず、振り返らず、彼は葬列を連れて歩いている");
    }

    double centerX() {
        return stageCenter().getX();
    }

    double centerZ() {
        return stageCenter().getZ();
    }

    /** 歩いてよいときか。返し・名呼び・弱点の露わなあいだは立ち止まる。 */
    private boolean walking() {
        return !exposed() && !litany.namingNext() && !litany.naming()
                && litany.part() != Litany.Part.ANSWER;
    }

    /** 道に沿って1tickぶん進む。道の外にいれば、まず道へまっすぐ向かう。 */
    private void advance() {
        Location here = origin();
        double x = here.getX() - centerX();
        double z = here.getZ() - centerZ();
        Procession.Step next;
        if (along == null) {
            double goal = route.nearest(x, z);
            Procession.Step at = route.at(goal);
            double dx = at.x() - x;
            double dz = at.z() - z;
            double far = Math.hypot(dx, dz);
            if (far <= STEP) {
                along = goal;
                next = at;
            } else {
                next = new Procession.Step(x + dx / far * STEP, z + dz / far * STEP, dx / far, dz / far);
            }
        } else {
            along += STEP;
            next = route.at(along);
        }
        heading = Facing.of(next.dx(), next.dz());
        Location to = here.clone();
        to.setX(next.x() + centerX());
        to.setZ(next.z() + centerZ());
        to.setY(groundY(to));
        moveBody(to);
        line.follow(to.getX(), to.getZ());
    }

    @Override
    protected Double ownYaw() {
        return started ? heading : null;
    }

    private void gesture(boolean walking) {
        int beatTick = litany.sinceBeat();
        int middle = (beatTick + Toll.BEAT_TICKS / 2) % Toll.BEAT_TICKS;
        Toll toll = litany.gesture();
        if (exposed()) {
            play(bared, clock);
        } else if (litany.part() == Litany.Part.REST && toll == Toll.EMPTY) {
            play(walking ? walk : idle, walking ? beatTick : clock);
        } else if (walking) {
            play(calls.get(toll), middle);
        } else {
            play(answers.get(toll), middle);
        }
    }

    // ------------------------------------------------------------ 鈴

    /** 呼びの音と輪、返しの音と足元の輪。 */
    private void ringBells(boolean walking) {
        Litany.Part part = litany.part();
        int since = litany.sinceBeat();
        if (part == Litany.Part.REST) {
            if (since == 0 && walking && litany.movement().audible()) {
                // 歩みに合わせて、小さく鳴り続ける
                bell("block.bell.use", 0.25f, 1.7f);
            }
            return;
        }
        Toll toll = litany.tollAt(litany.beat());
        if (since == 0) {
            sing(toll);
            if (part == Litany.Part.CALL && litany.naming()) {
                String name = NAMES.get(random.nextInt(NAMES.size()));
                for (Player player : playersInStage()) {
                    player.sendTitle("", "§3" + name, 2, 14, 4);
                }
            }
        }
        if (part == Litany.Part.CALL && toll.asks() && since <= 10 && since % 2 == 0) {
            Location at = origin().add(0, 0.15, 0);
            double t = since / 10.0;
            for (Player player : playersInStage()) {
                ring(player, at, toll, t, 1.0, 5.0, 40, 1.4f);
            }
        }
    }

    private void sing(Toll toll) {
        if (!litany.movement().audible() && !litany.naming()) {
            return;
        }
        float volume = litany.part() == Litany.Part.CALL ? 0.8f : 1.2f;
        switch (toll) {
            case HIGH -> {
                bell("block.note_block.bell", volume, 1.8f);
                bell("block.bell.use", volume * 0.6f, 1.9f);
            }
            case LOW -> {
                bell("block.bell.use", volume, 0.5f);
                bell("block.bell.resonate", volume * 0.5f, 0.6f);
            }
            case STILL -> bell("block.amethyst_cluster.break", volume, 0.6f);
            case EMPTY -> bell("block.note_block.bell", volume * 0.25f, 1.0f);
        }
    }

    /** 名を呼ぶ声は、距離に関係なく本人に届く。どこにいても同じ大きさで、同時に鳴らす。 */
    private void bell(String key, float volume, float pitch) {
        for (Player player : playersInStage()) {
            player.playSound(player.getLocation(), "minecraft:" + key, volume, pitch);
        }
    }

    /**
     * 輪を描く。高い鈴は外へ広がり、低い鈴は内へ縮み、止むは割れたまま動かない。
     *
     * @param t 0 から 1。輪の動きの進み
     */
    private void ring(Player viewer, Location center, Toll toll, double t, double small, double large,
                      int points, float size) {
        double radius = switch (toll) {
            case HIGH -> small + (large - small) * t;
            case LOW -> large - (large - small) * t;
            default -> (small + large) / 2;
        };
        Color color = toll == Toll.HIGH ? GOLD : toll == Toll.LOW ? JADE : CRACK;
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        for (int i = 0; i < points; i++) {
            // 止むの輪は4つに割れている
            if (toll == Toll.STILL && i * 8 / points % 2 == 1) {
                continue;
            }
            double angle = 2 * Math.PI * i / points;
            viewer.spawnParticle(Particle.DUST, center.clone().add(Math.cos(angle) * radius, 0,
                    Math.sin(angle) * radius), 1, 0, 0, 0, 0, dust);
        }
    }

    // ------------------------------------------------------------ 返しの判定

    /** 返しの最初の拍を 0 とした時刻。返しの外では {@link Integer#MIN_VALUE}。 */
    private int answerTick() {
        return switch (litany.part()) {
            case ANSWER -> litany.elapsed();
            case CALL -> litany.remaining() <= RING_LEAD ? -litany.remaining() : Integer.MIN_VALUE;
            case REST -> Integer.MIN_VALUE;
        };
    }

    private void judge() {
        int now = answerTick();
        if (now == Integer.MIN_VALUE) {
            return;
        }
        List<Toll> pattern = litany.pattern();
        if (now == -RING_LEAD) {
            scores.clear();
            for (Player player : playersInStage()) {
                scores.put(player.getUniqueId(), new Score(pattern.size(), player.getLocation()));
            }
        }
        for (Player player : playersInStage()) {
            Score score = scores.get(player.getUniqueId());
            if (score == null) {
                continue;
            }
            Location at = player.getLocation();
            double moved = at.getWorld() == score.last.getWorld() ? at.distance(score.last) : 1;
            score.last = at;
            boolean airborne = !((org.bukkit.entity.Entity) player).isOnGround() && !player.isInWater();
            int after = Toll.windowAfter(player.getPing());
            for (int beat = 0; beat < pattern.size(); beat++) {
                Toll toll = pattern.get(beat);
                int off = now - beat * Toll.BEAT_TICKS;
                if (toll.asks() && off >= -RING_LEAD && off <= 0 && off % 2 == 0) {
                    ring(player, at.clone().add(0, 0.12, 0), toll, 1 + (double) off / RING_LEAD, 0.5, 2.3,
                            18, 1.0f);
                }
                if (off >= -Toll.WINDOW && off <= after && toll.obeyed(airborne, player.isSneaking(), moved)) {
                    score.met[beat] = true;
                }
                if (off == after && !score.settled[beat]) {
                    settle(player, score, beat, toll);
                }
            }
        }
    }

    /** 1拍の判定を確かめる。しくじると、突き飛ばされずに葬列のほうへ引き寄せられる。 */
    private void settle(Player player, Score score, int beat, Toll toll) {
        score.settled[beat] = true;
        if (!toll.asks()) {
            score.met[beat] = true;
            score.broken[beat] = false;
            return;
        }
        if (score.ok(beat)) {
            player.playSound(player.getLocation(), "minecraft:block.amethyst_block.chime", 0.8f, 1.4f);
            return;
        }
        int limit = litany.naming() ? PilgrimDefinition.NAMING_LIMIT : PilgrimDefinition.ANSWER_LIMIT;
        player.playSound(player.getLocation(), "minecraft:block.bell.use", 1.0f, 0.5f);
        if (score.wounds >= limit) {
            return;
        }
        score.wounds++;
        double damage = litany.naming() ? PilgrimDefinition.NAMING_DAMAGE
                : PilgrimDefinition.answerDamage(litany.movement());
        wound(player, damage * damageMultiplier());
        particles(Particle.SOUL, player.getLocation().add(0, 1, 0), 10, 0.4);
        playHitEffect(player.getLocation());
        Location nearest = line.nearest(player.getLocation());
        if (nearest == null) {
            return;
        }
        Vector toward = nearest.toVector().subtract(player.getLocation().toVector()).setY(0);
        double far = toward.length();
        if (far > 0.3) {
            // 床の摩擦（0.546）で止まるまでに、およそ2.2倍の距離を滑る
            player.setVelocity(toward.multiply(Math.min(far, PilgrimDefinition.PULL_BLOCKS) / far / 2.2)
                    .setY(0.08));
        }
    }

    /** 止むの拍で殴ったことを覚える。 */
    private void struckDuringSilence(Player player) {
        Score score = scores.get(player.getUniqueId());
        int now = answerTick();
        if (score == null || now == Integer.MIN_VALUE) {
            return;
        }
        for (int beat = 0; beat < litany.pattern().size(); beat++) {
            int off = now - beat * Toll.BEAT_TICKS;
            if (litany.pattern().get(beat) == Toll.STILL && off >= -Toll.WINDOW
                    && off <= Toll.windowAfter(player.getPing())) {
                score.broken[beat] = true;
            }
        }
    }

    /** 返しが終わった。揃っていれば弱点が開く。 */
    private void conclude() {
        boolean named = litany.pattern().size() == Litany.NAMING_BEATS;
        int present = 0;
        int perfect = 0;
        for (Player player : playersInStage()) {
            Score score = scores.get(player.getUniqueId());
            if (score == null) {
                continue;
            }
            present++;
            if (score.perfect()) {
                perfect++;
            }
        }
        scores.clear();
        line.grow(Procession.size(litany.movement()));
        if (Litany.united(present, perfect)) {
            open(named ? PilgrimDefinition.NAMING_EXPOSURE_TICKS : PilgrimDefinition.EXPOSURE_TICKS,
                    named ? "§e名呼びが揃った — 笠が上がり、弱点が露出" : "§e返しが揃った — 笠が上がり、弱点が露出");
        } else if (owedExposure) {
            open(PilgrimDefinition.EXPOSURE_TICKS, "§e死者を送った — 笠が上がり、弱点が露出");
        } else if (litany.movement() != Litany.Movement.DISTANT) {
            // 弱点の開かなかった返しのあとは、霧を渡って道の別の場所へ移る
            planCrossing();
        }
        owedExposure = false;
    }

    private void open(int ticks, String message) {
        if (enraged()) {
            announce("§7笠は上がらない — 激昂しているあいだ、弱点は閉じている");
            return;
        }
        crossing = null;
        exposeWeakPoint(ticks, message);
        litany.linger(ticks);
    }

    // ------------------------------------------------------------ 画面下の印

    private void showMarks() {
        Litany.Part part = litany.part();
        if (part == Litany.Part.REST) {
            return;
        }
        boolean calling = part == Litany.Part.CALL;
        List<Toll> pattern = litany.pattern();
        for (Player player : playersInStage()) {
            Score score = scores.get(player.getUniqueId());
            TextComponent.Builder text = Component.text();
            text.append(Component.text(calling ? "呼び  " : "返し  ",
                    calling ? NamedTextColor.GRAY : NamedTextColor.WHITE));
            for (int i = 0; i < pattern.size(); i++) {
                Toll toll = pattern.get(i);
                if (calling && i > litany.beat()) {
                    text.append(Component.text(" ＿ ", NamedTextColor.DARK_GRAY));
                    continue;
                }
                boolean now = i == litany.beat();
                boolean judged = !calling && score != null && score.settled[i] && toll.asks();
                Component mark = Component.text(" " + toll.mark()
                        + (now && toll.asks() ? toll.action() : "")
                        + (judged ? score.ok(i) ? "○" : "×" : "") + " ", judged
                        ? score.ok(i) ? NamedTextColor.GREEN : NamedTextColor.DARK_RED : tint(toll));
                text.append(now ? mark.decorate(TextDecoration.BOLD, TextDecoration.UNDERLINED) : mark);
            }
            player.sendActionBar(text.build());
        }
    }

    private static NamedTextColor tint(Toll toll) {
        return switch (toll) {
            case HIGH -> NamedTextColor.GOLD;
            case LOW -> NamedTextColor.AQUA;
            case STILL -> NamedTextColor.RED;
            case EMPTY -> NamedTextColor.GRAY;
        };
    }

    // ------------------------------------------------------------ 霧渡り

    /** 現れる場所を決める。彼も列も、人から離れた場所だけを選ぶ。見つからなければ渡らない。 */
    private void planCrossing() {
        List<Player> players = playersInStage();
        int size = Procession.size(litany.movement());
        for (int tried = 0; tried < 40; tried++) {
            double goal = random.nextDouble() * route.length();
            boolean clear = true;
            for (int i = -1; i < size && clear; i++) {
                Location at = onRoute(goal - (i < 0 ? 0 : Procession.behind(i)));
                for (Player player : players) {
                    clear &= Math.hypot(player.getLocation().getX() - at.getX(),
                            player.getLocation().getZ() - at.getZ()) > PilgrimDefinition.MIST_CLEARANCE;
                }
            }
            if (clear && onRoute(goal).distance(origin()) > 10) {
                crossing = goal;
                crossingIn = PilgrimDefinition.MIST_WARNING_TICKS;
                announce("§7彼は霧に入る — 霧の濃くなる場所から、離れて待て");
                bell("ambient.soul_sand_valley.mood", 0.7f, 1.2f);
                return;
            }
        }
    }

    private Location onRoute(double distance) {
        Procession.Step at = route.at(distance);
        Location location = stageCenter();
        location.setX(centerX() + at.x());
        location.setZ(centerZ() + at.z());
        location.setY(groundY(location));
        return location;
    }

    private void cross() {
        if (crossing == null) {
            return;
        }
        Location goal = onRoute(crossing);
        crossingIn--;
        double thick = 1 - (double) crossingIn / PilgrimDefinition.MIST_WARNING_TICKS;
        if (crossingIn % 2 == 0) {
            fog(goal, 1.2 + thick, (int) (4 + 12 * thick));
            fog(origin(), 1.2, (int) (2 + 10 * thick));
        }
        if (crossingIn > 0) {
            return;
        }
        double arrived = crossing;
        crossing = null;
        along = arrived;
        Procession.Step at = route.at(arrived);
        heading = Facing.of(at.dx(), at.dz());
        line.vanish();
        reappear(goal, heading);
        line.lay(back -> {
            Procession.Step step = route.at(arrived - back);
            return new double[] {step.x() + centerX(), step.z() + centerZ()};
        });
        line.appear();
        bell("block.bell.resonate", 0.8f, 1.2f);
    }

    private void fog(Location at, double wide, int count) {
        at.getWorld().spawnParticle(Particle.DUST, at.clone().add(0, 1.1, 0), count, wide * 0.6, 0.8,
                wide * 0.6, 0, new Particle.DustOptions(MIST, 3.0f));
        at.getWorld().spawnParticle(Particle.CLOUD, at.clone().add(0, 0.3, 0), count / 3, wide * 0.6, 0.2,
                wide * 0.6, 0.01);
    }

    // ------------------------------------------------------------ 足跡

    /** 足跡は残らない。1拍ごとに杖の跡だけが光って残る。 */
    private void leaveMarks(boolean walking) {
        if (walking && litany.sinceBeat() == 0) {
            double yaw = Math.toRadians(bodyYaw());
            // 杖は体の右、少し前にある
            Location at = origin().add(-0.62 * Math.cos(yaw) - 0.5 * Math.sin(yaw), 0.06,
                    -0.62 * Math.sin(yaw) + 0.5 * Math.cos(yaw));
            prints.add(at);
            if (prints.size() > 10) {
                prints.remove(0);
            }
        }
        if (clock % 8 == 0) {
            Particle.DustOptions glow = new Particle.DustOptions(JADE, 0.7f);
            for (Location at : prints) {
                at.getWorld().spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, glow);
            }
        }
        if (clock % 4 == 0) {
            mist(origin());
        }
    }

    /** 裾に絡む霧。 */
    void mist(Location at) {
        at.getWorld().spawnParticle(Particle.DUST, at.clone().add(0, 0.15, 0), 1, 0.35, 0.08, 0.35, 0,
                new Particle.DustOptions(MIST, 1.8f));
    }

    // ------------------------------------------------------------ 影を送る

    @Override
    public boolean handleHit(UUID hitEntity, Player attacker, Location from, boolean ranged,
                             Material weapon) {
        if (line.isTail(hitEntity)) {
            struckDuringSilence(attacker);
            send(attacker, from);
            return true;
        }
        boolean handled = super.handleHit(hitEntity, attacker, from, ranged, weapon);
        if (handled) {
            struckDuringSilence(attacker);
        }
        return handled;
    }

    private void send(Player attacker, Location from) {
        Location tail = line.tail();
        if (tail == null || from.getWorld() != tail.getWorld()
                || from.distance(tail) > PilgrimDefinition.ATTACK_RANGE_BLOCKS) {
            return;
        }
        if (!line.ready()) {
            attacker.playSound(tail, "minecraft:entity.player.attack.nodamage", 0.8f, 0.7f);
            attacker.sendMessage("§7次の死者は、まだ順番を待っている — 魂が立ちのぼるのを待て");
            return;
        }
        if (!Procession.onBeat(litany.sinceBeat(), attacker.getPing())) {
            attacker.playSound(tail, "minecraft:entity.player.attack.nodamage", 0.8f, 0.7f);
            attacker.sendMessage("§7刃は影を素通りした — 拍の頭に合わせて打て");
            return;
        }
        int sent = line.sendTail();
        calm();
        bell("block.note_block.chime", 1.0f, 1.2f);
        int left = Procession.SENDS_TO_EXPOSE - sent % Procession.SENDS_TO_EXPOSE;
        if (left < Procession.SENDS_TO_EXPOSE) {
            announce("§b" + attacker.getName() + " が死者を1人送った §7— あと " + left + " 人で笠が上がる");
            return;
        }
        if (litany.part() == Litany.Part.REST && !litany.namingNext()) {
            open(PilgrimDefinition.EXPOSURE_TICKS, "§e死者を送った — 笠が上がり、弱点が露出");
        } else {
            owedExposure = true;
            announce("§b死者を送った §7— 次の間で笠が上がる");
        }
    }

    /** 停滞とみなすのは「誰も彼にダメージを与えず、影も送らない」ことである。 */
    @Override
    protected void onDealt(Player attacker, double dealt) {
        calm();
    }

    @Override
    protected String[] enrageWords() {
        return new String[] {"§4激昂した — 空の拍が無くなり、弱点が閉じる",
                "§7すべての拍に鈴が鳴る。並びを読み切れ"};
    }

    // ------------------------------------------------------------ 段階

    @Override
    protected void onPhaseTransition(RaidSpecies.Phase from, RaidSpecies.Phase to) {
        Litany.Movement movement = PilgrimDefinition.movement(to.name());
        litany.nameThem(movement);
        before = litany.part();
        scores.clear();
        crossing = null;
        owedExposure = false;
        route = PilgrimRoute.of(movement);
        along = null;
        line.muster(Procession.size(movement), false);
    }

    @Override
    protected String phaseChangeWords() {
        return "鈴がすべて鳴り、死者の名が呼ばれる";
    }

    @Override
    protected String caption() {
        if (!started) {
            return null;
        }
        if (litany.naming()) {
            return PilgrimDefinition.NAMING;
        }
        return switch (litany.part()) {
            case CALL -> "呼び";
            case ANSWER -> PilgrimDefinition.ANSWER;
            case REST -> crossing != null ? "霧渡り" : null;
        };
    }

    // ------------------------------------------------------------ ダメージ

    /** 防具で軽減される攻撃として与える。盾では防げず、突き飛ばさない。 */
    @Override
    protected void wound(Player target, double amount) {
        target.damage(amount, DamageSource.builder(DamageType.MOB_ATTACK).build());
    }

    // ------------------------------------------------------------ 片付けと表示

    @Override
    public String status() {
        StringBuilder marks = new StringBuilder();
        litany.pattern().forEach(toll -> marks.append(toll.mark()));
        return super.status() + String.format(" / %s%s %d/%dtick 並び %s / 葬列 %d 体（送った数 %d）",
                litany.naming() ? "名呼びの" : "", switch (litany.part()) {
                    case CALL -> "呼び";
                    case ANSWER -> "返し";
                    case REST -> "間";
                }, litany.elapsed(), litany.elapsed() + litany.remaining(), marks, line.size(), line.sent());
    }

    @Override
    public void despawn() {
        line.discard();
        super.despawn();
    }

    // ------------------------------------------------------------ 効果音・色

    @Override
    protected void playSpawnEffect() {
        sound("block.bell.use", 1.6f, 0.6f);
        sound("block.bell.resonate", 1.2f, 0.6f);
        fog(origin(), 1.6, 30);
    }

    @Override
    protected void playStepEffect() {
    }

    @Override
    protected void playLandEffect() {
        sound("block.bell.resonate", 1.4f, 0.6f);
        fog(origin(), 2.0, 40);
    }

    @Override
    protected void playHitEffect(Location targetLocation) {
        targetLocation.getWorld().playSound(targetLocation, "minecraft:particle.soul_escape", 1.6f, 0.7f);
    }

    @Override
    protected void playChargeStartEffect() {
    }

    @Override
    protected void playEnrageEffect() {
        sound("block.bell.use", 2.0f, 0.5f);
        particles(Particle.SOUL_FIRE_FLAME, origin().add(0, 2.0, 0), 40, 0.9);
    }

    /** 最後に、残った全員が送られていく。 */
    @Override
    protected void playDefeatEffect() {
        sound("block.bell.use", 1.6f, 1.0f);
        sound("block.bell.resonate", 1.6f, 1.2f);
        particles(Particle.SOUL, origin().add(0, 1.5, 0), 40, 0.8);
        line.farewell();
    }

    @Override
    protected Particle boundaryParticle() {
        return Particle.SOUL_FIRE_FLAME;
    }

    @Override
    protected Particle trailParticle() {
        return Particle.SOUL;
    }

    @Override
    protected String motionSound(String motionName) {
        return "block.bell.use";
    }
}
