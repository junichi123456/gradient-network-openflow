package jp.mcserver.plugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import jp.mcserver.core.raid.Animation;
import jp.mcserver.core.raid.Facing;
import jp.mcserver.core.raid.Litany;
import jp.mcserver.core.raid.PilgrimDefinition;
import jp.mcserver.core.raid.PilgrimRite;
import jp.mcserver.core.raid.PilgrimRoute;
import jp.mcserver.core.raid.Procession;
import jp.mcserver.core.raid.RaidSpecies;
import jp.mcserver.core.raid.Toll;
import jp.mcserver.core.raid.Vec3;
import jp.mcserver.core.raid.Wisp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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
 * <p>杖で殴らず、人を追わず、決まった道を歩き続ける。進み方は3つの時計が決める。
 * 絶え間ない鈴（{@link Litany}）、技の順番（{@link PilgrimRite}）、後ろに続く葬列（{@link FuneralLine}）である。
 * 足を止めるのは、弱点が開いているあいだだけである。
 */
final class PilgrimBoss extends RaidBossBase {

    private static final Tuning TUNING = new Tuning(0, 0, PilgrimDefinition.PLAYER_HEIGHT,
            PilgrimDefinition.ATTACK_RANGE_BLOCKS, PilgrimDefinition.MAX_TURN_DEGREES, 0, 1, "巡礼者");

    private static final double STEP = PilgrimDefinition.MOVE_SPEED / 20;

    /** 鈴ごとの色。色だけに頼らないよう、必ず輪の動きと印を添える。 */
    private static final Color GOLD = Color.fromRGB(0xFF, 0xC8, 0x3C);
    private static final Color JADE = Color.fromRGB(0x2F, 0xD8, 0xA8);
    private static final Color MIST = Color.fromRGB(0x7E, 0xA8, 0xA0);

    /** 魂弾と葬送のもや。濃い芯と、薄く広い裾。 */
    private static final Color SOUL_CORE = Color.fromRGB(0xB0, 0x78, 0xF0);
    private static final Color SOUL_HAZE = Color.fromRGB(0x5E, 0x2E, 0x96);
    private static final Color FUNERAL_CORE = Color.fromRGB(0x8C, 0xC8, 0xFF);
    private static final Color FUNERAL_HAZE = Color.fromRGB(0x28, 0x5C, 0xC8);

    private final Random random = new Random();
    private final Litany litany = new Litany(random);
    private final FuneralLine line = new FuneralLine(this);
    private final Map<PilgrimDefinition.Arm, Map<Toll, Animation>> gestures = new EnumMap<>(PilgrimDefinition.Arm.class);
    private final Animation bared = PilgrimDefinition.bared();

    private PilgrimRoute route = PilgrimRoute.CIRCLE;
    /** 道の上の、起点からの長さ。道へ向かっている途中は null。 */
    private Double along;
    private double heading;
    private boolean started;
    private Litany.Movement movement = Litany.Movement.DISTANT;
    private PilgrimRite rite = new PilgrimRite(random, movement);
    private PilgrimDefinition.Arm arm = PilgrimDefinition.Arm.DOWN;
    /** いまの技で、次に狙う相手。人が複数いれば順に分ける。 */
    private int aim;
    private final List<Flying> flying = new ArrayList<>();
    /** 人の高さと、直前の1tickで上下した量。跳んでいる人を横へ動かすとき、跳躍を打ち消さないために使う。 */
    private Map<UUID, double[]> heights = new HashMap<>();
    private int clock;

    /** 杖の跡。 */
    private final List<Location> prints = new ArrayList<>();

    /** 飛んでいる弾と、追う相手。 */
    private record Flying(Wisp wisp, UUID target) {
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
        for (PilgrimDefinition.Arm each : PilgrimDefinition.Arm.values()) {
            Map<Toll, Animation> tolls = new EnumMap<>(Toll.class);
            for (Toll toll : Toll.values()) {
                tolls.put(toll, PilgrimDefinition.gesture(toll, each));
            }
            gestures.put(each, tolls);
        }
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
        litany.tick();
        boolean walking = !exposed();
        if (walking) {
            advance();
        }
        cast();
        gesture();
        line.tick(clock, walking);
        if (clock % Procession.RETURN_INTERVAL == 0) {
            line.grow(Procession.size(movement));
        }
        ringBells();
        fly();
        leaveMarks(walking);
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
        line.muster(Procession.size(movement), true);
        announce("§3鈴の音が聞こえる。§7決して走らず、振り返らず、彼は葬列を連れて歩いている");
    }

    double centerX() {
        return stageCenter().getX();
    }

    double centerZ() {
        return stageCenter().getZ();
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

    /** 身振りの、いまの拍の中での位置。拍の頭が真ん中に来る。 */
    private int gestureTick() {
        return (litany.sinceBeat() + PilgrimDefinition.HEAD) % Toll.BEAT_TICKS;
    }

    private void gesture() {
        int tick = gestureTick();
        if (tick == 0) {
            boolean casting = rite.casting() != null;
            boolean raised = arm == PilgrimDefinition.Arm.RISING || arm == PilgrimDefinition.Arm.HELD;
            arm = casting ? raised ? PilgrimDefinition.Arm.HELD : PilgrimDefinition.Arm.RISING
                    : raised ? PilgrimDefinition.Arm.FALLING : PilgrimDefinition.Arm.DOWN;
        }
        if (exposed()) {
            play(bared, clock);
            return;
        }
        // 拍の半ばから、次の鈴の備えに入る
        Toll toll = litany.sinceBeat() < Toll.BEAT_TICKS - PilgrimDefinition.HEAD ? litany.toll() : litany.next();
        play(gestures.get(arm).get(toll), tick);
    }

    // ------------------------------------------------------------ 鈴

    /** 戦いのあいだ止まない鈴。拍の頭に鳴り、迎鈴は引き寄せ、還鳴は引き離す。 */
    private void ringBells() {
        Toll toll = litany.toll();
        int since = litany.sinceBeat();
        Map<UUID, double[]> now = new HashMap<>();
        for (Player player : playersInStage()) {
            double y = player.getLocation().getY();
            double[] last = heights.get(player.getUniqueId());
            now.put(player.getUniqueId(), new double[] {y, last == null ? 0 : y - last[0]});
        }
        heights = now;
        if (since == 0) {
            sing(toll);
            for (Player player : playersInStage()) {
                shift(player, toll);
                player.sendActionBar(Component.text(toll.mark() + " " + toll.title(), tint(toll))
                        .append(Component.text(switch (toll) {
                            case WELCOME -> "  引き寄せられる";
                            case RETURN -> "  引き離される";
                            case UNDERTONE -> "";
                        }, NamedTextColor.GRAY)));
            }
        }
        if (toll.moves() && since <= 9 && since % 3 == 0) {
            ring(origin().add(0, 0.15, 0), toll, since / 9.0);
        }
    }

    /** 床の摩擦（0.546）で止まるまでに、およそ2.2倍の距離を滑る。宙にいるあいだは摩擦が無い。 */
    private static final double SLIDE_GROUND = 2.2;
    private static final double SLIDE_AIR = 4.5;

    private void shift(Player player, Toll toll) {
        if (!toll.moves()) {
            return;
        }
        Vector away = player.getLocation().toVector().subtract(origin().toVector()).setY(0);
        double far = away.length();
        double shift = toll.shift(far, PilgrimDefinition.PULL_STOP);
        if (far < 1e-3 || Math.abs(shift) < 0.05) {
            return;
        }
        boolean ground = ((org.bukkit.entity.Entity) player).isOnGround();
        double speed = shift / (ground ? SLIDE_GROUND : SLIDE_AIR);
        player.setVelocity(away.multiply(speed / far).setY(ground ? 0 : heights.get(player.getUniqueId())[1]));
    }

    private void sing(Toll toll) {
        switch (toll) {
            case RETURN -> {
                bell("block.note_block.bell", 1.0f, 1.8f);
                bell("block.bell.use", 0.7f, 1.9f);
            }
            case WELCOME -> {
                bell("block.bell.use", 1.1f, 0.5f);
                bell("block.bell.resonate", 0.5f, 0.6f);
            }
            case UNDERTONE -> {
                bell("block.stone.place", 0.9f, 0.5f);
                bell("block.wood.hit", 0.8f, 0.6f);
            }
        }
    }

    /** 鈴の音は、距離に関係なく届く。どこにいても同じ大きさで、同時に鳴らす。 */
    private void bell(String key, float volume, float pitch) {
        for (Player player : playersInStage()) {
            player.playSound(player.getLocation(), "minecraft:" + key, volume, pitch);
        }
    }

    /** 足元の輪。還鳴は外へ広がり、迎鈴は内へ縮む。 */
    private void ring(Location center, Toll toll, double t) {
        double radius = toll == Toll.RETURN ? 1 + 4 * t : 5 - 4 * t;
        Particle.DustOptions dust = new Particle.DustOptions(toll == Toll.RETURN ? GOLD : JADE, 1.4f);
        for (int i = 0; i < 24; i++) {
            double angle = 2 * Math.PI * i / 24;
            center.getWorld().spawnParticle(Particle.DUST, center.clone().add(Math.cos(angle) * radius, 0,
                    Math.sin(angle) * radius), 1, 0, 0, 0, 0, dust);
        }
    }

    private static NamedTextColor tint(Toll toll) {
        return switch (toll) {
            case RETURN -> NamedTextColor.GOLD;
            case WELCOME -> NamedTextColor.AQUA;
            case UNDERTONE -> NamedTextColor.DARK_GRAY;
        };
    }

    // ------------------------------------------------------------ 魂弾と葬送

    /** 技を進め、放つ番が来たら左手から1発放つ。 */
    private void cast() {
        if (exposed()) {
            return;
        }
        List<Player> players = playersInStage();
        Wisp.Kind before = rite.casting();
        Wisp.Kind shot = rite.tick(movement, enraged(), !players.isEmpty());
        if (before == null && rite.casting() != null) {
            announceMotion(rite.casting().title());
            bell(rite.casting() == Wisp.Kind.SOUL ? "entity.allay.ambient_without_item"
                    : "block.respawn_anchor.charge", 0.9f, 0.6f);
            aim = random.nextInt(players.size());
        }
        if (rite.casting() != null && clock % 2 == 0) {
            haze(palm(), rite.casting(), 0.6);
        }
        if (shot == null || players.isEmpty()) {
            return;
        }
        Player target = players.get(Math.floorMod(aim++, players.size()));
        Location from = palm();
        Location chest = chest(target);
        // 魂弾は広がって放たれ、そのあと追い始める
        double spread = shot == Wisp.Kind.SOUL ? 3.0 : 0;
        Vec3 toward = new Vec3(chest.getX() + (random.nextDouble() - 0.5) * spread, chest.getY() + spread * 0.3,
                chest.getZ() + (random.nextDouble() - 0.5) * spread);
        flying.add(new Flying(new Wisp(shot, new Vec3(from.getX(), from.getY(), from.getZ()), toward),
                target.getUniqueId()));
        from.getWorld().playSound(from, shot == Wisp.Kind.SOUL ? "minecraft:entity.vex.charge"
                : "minecraft:entity.breeze.shoot", 1.4f, shot == Wisp.Kind.SOUL ? 0.6f : 0.8f);
    }

    /** 掲げた左の手のひら。 */
    private Location palm() {
        double yaw = Math.toRadians(bodyYaw());
        double side = 0.52;
        double ahead = 0.95;
        return origin().add(side * Math.cos(yaw) - ahead * Math.sin(yaw), 1.95,
                side * Math.sin(yaw) + ahead * Math.cos(yaw));
    }

    private static Location chest(Player player) {
        return player.getLocation().add(0, player.getHeight() * 0.6, 0);
    }

    /** 弾を1tick進める。当たるか、壁に触れるか、時間が来ると消える。 */
    private void fly() {
        List<Player> players = playersInStage();
        for (Iterator<Flying> each = flying.iterator(); each.hasNext();) {
            Flying one = each.next();
            Wisp wisp = one.wisp();
            Vec3 aimed = null;
            for (Player player : players) {
                if (player.getUniqueId().equals(one.target())) {
                    Location chest = chest(player);
                    aimed = new Vec3(chest.getX(), chest.getY(), chest.getZ());
                }
            }
            Vec3 from = wisp.at();
            Vec3 to = wisp.step(aimed);
            Location at = origin();
            at.set(to.x(), to.y(), to.z());
            Player struck = null;
            for (Player player : players) {
                Location feet = player.getLocation();
                if (Wisp.gap(from, to, new Vec3(feet.getX(), feet.getY(), feet.getZ()), player.getHeight())
                        <= wisp.kind().radius()) {
                    struck = player;
                    break;
                }
            }
            if (struck != null) {
                wound(struck, wisp.kind().damage() * damageMultiplier());
                playHitEffect(struck.getLocation());
            }
            if (struck != null || wisp.spent() || solidAt(at)) {
                burst(at, wisp.kind());
                each.remove();
                continue;
            }
            trail(from, to, wisp.kind());
        }
    }

    /** 通った道のりを、もやで埋める。速い弾ほど点の数が要るが、上限を置く。 */
    private void trail(Vec3 from, Vec3 to, Wisp.Kind kind) {
        int points = Math.min(2, Math.max(1, (int) Math.ceil(to.minus(from).length() / 0.6)));
        for (int i = 1; i <= points; i++) {
            Vec3 q = from.lerp(to, (double) i / points);
            Location at = origin();
            at.set(q.x(), q.y(), q.z());
            haze(at, kind, 1);
        }
    }

    private void haze(Location at, Wisp.Kind kind, double size) {
        boolean soul = kind == Wisp.Kind.SOUL;
        at.getWorld().spawnParticle(Particle.DUST, at, 1, 0.05, 0.05, 0.05, 0,
                new Particle.DustOptions(soul ? SOUL_CORE : FUNERAL_CORE, (float) (1.6 * size)));
        if (soul && clock % 2 != 0) {
            return;   // 遅い弾は粒が重なるので、裾は1tickおきでよい
        }
        at.getWorld().spawnParticle(Particle.DUST, at, 1, 0.20 * size, 0.20 * size, 0.20 * size, 0,
                new Particle.DustOptions(soul ? SOUL_HAZE : FUNERAL_HAZE, (float) (2.4 * size)));
    }

    private void burst(Location at, Wisp.Kind kind) {
        at.getWorld().spawnParticle(Particle.DUST, at, 12, 0.35, 0.35, 0.35, 0,
                new Particle.DustOptions(kind == Wisp.Kind.SOUL ? SOUL_HAZE : FUNERAL_HAZE, 2.4f));
        at.getWorld().playSound(at, "minecraft:particle.soul_escape", 1.0f, 1.2f);
    }

    private void open(int ticks, String message) {
        if (enraged()) {
            announce("§7笠は上がらない — 激昂しているあいだ、弱点は閉じている");
            return;
        }
        rite.interrupt(movement, false);
        exposeWeakPoint(ticks, message);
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
            send(attacker, from);
            return true;
        }
        return super.handleHit(hitEntity, attacker, from, ranged, weapon);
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
        int sent = line.sendTail();
        calm();
        bell("block.note_block.chime", 1.0f, 1.2f);
        int left = Procession.SENDS_TO_EXPOSE - sent % Procession.SENDS_TO_EXPOSE;
        if (left < Procession.SENDS_TO_EXPOSE) {
            announce("§b" + attacker.getName() + " が死者を1人送った §7— あと " + left + " 人で笠が上がる");
            return;
        }
        open(PilgrimDefinition.EXPOSURE_TICKS, "§e死者を送った — 笠が上がり、弱点が露出");
    }

    /** 停滞とみなすのは「誰も彼にダメージを与えず、影も送らない」ことである。 */
    @Override
    protected void onDealt(Player attacker, double dealt) {
        calm();
    }

    @Override
    protected String[] enrageWords() {
        return new String[] {"§4激昂した — 弾が最も多くなり、弱点が閉じる",
                "§7彼を打つか、最後尾の死者を送れば鎮まる"};
    }

    // ------------------------------------------------------------ 段階

    @Override
    protected void onPhaseTransition(RaidSpecies.Phase from, RaidSpecies.Phase to) {
        movement = PilgrimDefinition.movement(to.name());
        rite.interrupt(movement, false);
        route = PilgrimRoute.of(movement);
        along = null;
        line.muster(Procession.size(movement), false);
    }

    @Override
    protected String phaseChangeWords() {
        return "葬列が伸び、放たれる魂が増える";
    }

    @Override
    protected String caption() {
        return started && rite.casting() != null ? rite.casting().title() : null;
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
        return super.status() + String.format(" / 鈴 %s 次 %s / 技 %s（次の1発まで %dtick）弾 %d / 葬列 %d 体（送った数 %d）",
                litany.toll().title(), litany.next().title(),
                rite.casting() == null ? "なし" : rite.casting().title(), rite.waiting(), flying.size(),
                line.size(), line.sent());
    }

    @Override
    public void despawn() {
        line.discard();
        flying.clear();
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
