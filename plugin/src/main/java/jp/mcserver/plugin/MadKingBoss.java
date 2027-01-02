package jp.mcserver.plugin;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import jp.mcserver.core.raid.MadKingDefinition;
import jp.mcserver.core.raid.MotionSpec;
import jp.mcserver.core.raid.RaidSpecies;
import jp.mcserver.core.raid.RoyalDecree;
import jp.mcserver.core.raid.RoyalField;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;

/**
 * 覇権の狂王（`raid_species.md` §3）。
 *
 * <p>王自身の近接技は {@link RaidBossBase} が進める。このクラスが足すのは、並行して進む
 * 2つの系統——幻の軍勢（{@link PhantomTrack}）と布陣（{@link RoyalGround}）——と、
 * 玉座落とし・勅命・遷都の独自の進行である。
 *
 * <p><b>遷都と勅命のあいだは、軍勢も布陣も止める。</b>1つの判断に集中させるためである。
 */
final class MadKingBoss extends RaidBossBase {

    private static final Tuning TUNING = new Tuning(
            MadKingDefinition.WEAPON_REACH,
            MadKingDefinition.STANDOFF_BLOCKS,
            MadKingDefinition.PLAYER_HEIGHT,
            MadKingDefinition.ATTACK_RANGE_BLOCKS,
            MadKingDefinition.MAX_TURN_DEGREES,
            MadKingDefinition.BASE_KNOCKBACK,
            MadKingDefinition.IDLE_TRACKING_DELAY_TICKS,
            "狂王");

    /** 宙から降りる速さ（1tickのブロック数）。 */
    private static final double DESCENT = 0.5;

    private final FieldBlocks ledger;
    private final Random random = new Random();
    private RoyalGround ground;
    private PhantomTrack army;

    private PropDisplay throne;
    private RoyalDecree decree;
    private Location glideFrom;
    private Location glideTo;
    /** 遷都の波がすでに当たった者。 */
    private final Set<UUID> washed = new HashSet<>();

    MadKingBoss(RaidPlugin plugin, Location origin) {
        this(plugin, origin, 0, false);
    }

    /**
     * 向きと登場の仕方を指定して出す。
     *
     * @param facingYaw 体の向き（度）。0 が南、180 が北
     * @param dropIn    true なら渡された高さから自由落下して地表面に到達する
     */
    MadKingBoss(RaidPlugin plugin, Location origin, double facingYaw, boolean dropIn) {
        super(plugin, MadKingDefinition.boss(), TUNING, origin, facingYaw, dropIn);
        this.ledger = plugin.fieldBlocks();
    }

    // ------------------------------------------------------------ 並行する系統

    @Override
    protected void tickSpecial() {
        if (entering()) {
            return;
        }
        if (ground == null) {
            Location center = stageCenter();
            ground = new RoyalGround(this, ledger, center, groundY(center));
            army = new PhantomTrack(this, ground);
        }
        boolean solemn = solemn();
        ground.tick(solemn);
        army.tick(solemn);
    }

    /** 1つの判断に集中させる技の最中か。 */
    private boolean solemn() {
        MotionSpec motion = running();
        return motion != null && (motion.name().equals(MadKingDefinition.DECREE)
                || motion.name().equals(MadKingDefinition.RELOCATION));
    }

    boolean cavalryRunning() {
        return army != null && army.cavalryRunning();
    }

    PhantomTrack army() {
        return army;
    }

    @Override
    protected void onPhaseTransition(RaidSpecies.Phase from, RaidSpecies.Phase to) {
        begin(MadKingDefinition.relocation());
    }

    @Override
    protected String phaseChangeWords() {
        return "王が戦場を建て直す";
    }

    // ------------------------------------------------------------ 技の進行

    @Override
    protected void onMotionStart(MotionSpec started) {
        decree = null;
        glideFrom = origin();
        glideTo = null;
        if (ground == null) {
            return;
        }
        switch (started.name()) {
            case MadKingDefinition.DECREE -> {
                army.clear();
                ground.releaseTemporary();
                decree = RoyalDecree.pick(lastDecree, random);
                lastDecree = decree;
                Location stand = decree.fromCenter() ? ground.onFloor(0.5, 0.5) : origin();
                stand.setY(ground.floor() + RoyalDecree.FLOAT_HEIGHT);
                glideTo = stand;
            }
            case MadKingDefinition.RELOCATION -> {
                army.clear();
                ground.releaseTemporary();
                washed.clear();
                glideTo = ground.onFloor(0.5, 0.5);
            }
            default -> { }
        }
    }

    private RoyalDecree lastDecree;

    @Override
    protected void onMotionTick(MotionSpec running, int tick) {
        if (ground == null) {
            return;
        }
        switch (running.name()) {
            case MadKingDefinition.THRONE_DROP -> throneDrop(tick);
            case MadKingDefinition.DECREE -> decree(tick);
            case MadKingDefinition.RELOCATION -> relocation(tick);
            default -> { }
        }
    }

    /** 落ちる先を決めて光らせる。跳び上がったあとは変えない。 */
    private void throneDrop(int tick) {
        int landing = MadKingDefinition.DROP_LEAP_TICK + MadKingDefinition.DROP_FLIGHT_TICKS;
        int warned = landing - MadKingDefinition.DROP_WARNING_TICKS;
        if (tick == warned) {
            List<Player> players = playersInStage();
            Location at = players.isEmpty() ? origin()
                    : players.get(random.nextInt(players.size())).getLocation();
            double dx = ground.relativeX(at);
            double dz = ground.relativeZ(at);
            // 失われた床の上へは落ちない
            double reach = MadKingDefinition.COLLAPSE.equals(phaseName())
                    ? RoyalField.INNER_RADIUS - 2 : RoyalField.OUTER_RADIUS - 3;
            double far = Math.max(1, Math.hypot(dx, dz) / reach);
            glideTo = ground.onFloor(dx / far, dz / far);
            leapTo(glideTo);
        }
        if (glideTo != null && tick >= warned && tick < landing && tick % 4 == 0) {
            circle(glideTo, MadKingDefinition.DROP_DIRECT_RADIUS, 24, Particle.FLAME);
            circle(glideTo, MadKingDefinition.DROP_WAVE_RADIUS, 60, Particle.SOUL_FIRE_FLAME);
        }
    }

    @Override
    protected void onLeapLanded(Location at) {
        if (ground == null) {
            return;
        }
        ground.collapseNear(at, MadKingDefinition.DROP_DIRECT_RADIUS);
        double damage = MadKingDefinition.directDropDamage(phaseName());
        for (Player player : playersInStage()) {
            Location feet = player.getLocation();
            if (Math.hypot(feet.getX() - at.getX(), feet.getZ() - at.getZ())
                    <= MadKingDefinition.DROP_DIRECT_RADIUS && feet.getY() - at.getY() < 3) {
                independentHit(player, at, damage, 4, 3, false);
                markLanded();
            }
        }
    }

    /** 玉座落としだけは、当たらなければ弱点が開く。 */
    @Override
    protected boolean exposesOnWhiff(MotionSpec finished) {
        return finished.name().equals(MadKingDefinition.THRONE_DROP);
    }

    /** 波は地を走る。高台の上には届かない。 */
    @Override
    protected boolean waveReaches(Player target) {
        return ground == null
                || RoyalField.waveReaches(target.getLocation().getY() - ground.floor());
    }

    /** 勅命。浮かんで命令を出し、従っていない者だけを打つ。 */
    private void decree(int tick) {
        glide(tick, RoyalDecree.FLOAT_TICKS);
        if (decree == null) {
            return;
        }
        if (tick == 1) {
            sound("entity.elder_guardian.curse", 1.2f, 0.7f);
            for (Player player : playersInStage()) {
                player.sendTitle("§5§l" + decree.words(), "§f" + decree.hint(), 4,
                        RoyalDecree.JUDGE_TICK - 14, 8);
            }
            announce("§d勅命「" + decree.words() + "」 — " + decree.hint());
        }
        if (tick % 10 == 0 && tick < RoyalDecree.JUDGE_TICK) {
            if (decree != RoyalDecree.KNEEL) {
                Location foot = origin();
                foot.setY(ground.floor());
                circle(foot, RoyalDecree.DISTANCE, 72, Particle.SOUL_FIRE_FLAME);
            }
            for (Player player : playersInStage()) {
                player.sendActionBar(net.kyori.adventure.text.Component.text(
                        obeys(player) ? "従っている" : "従っていない — " + decree.hint()));
            }
        }
        if (tick == RoyalDecree.JUDGE_TICK) {
            sound("entity.warden.sonic_boom", 1.4f, 0.8f);
            for (Player player : playersInStage()) {
                if (!obeys(player)) {
                    player.getWorld().strikeLightningEffect(player.getLocation());
                    independentHit(player, origin(), RoyalDecree.DAMAGE, 3, 1, false);
                }
            }
        }
    }

    private boolean obeys(Player player) {
        Location at = player.getLocation();
        Location king = origin();
        return decree.obeyed(player.isSneaking(),
                Math.hypot(at.getX() - king.getX(), at.getZ() - king.getZ()));
    }

    /** 遷都。中央で王笏を突き、高台をせり上げ、戦場の端まで波を走らせる。 */
    private void relocation(int tick) {
        glide(tick, RoyalField.Relocation.GATHER_TICKS);
        if (tick == RoyalField.Relocation.STRIKE_TICK) {
            sound("item.mace.smash_ground_heavy", 2.0f, 0.5f);
            particles(Particle.EXPLOSION, origin(), 6, 1.4);
            ground.relocate();
            for (Player player : playersInStage()) {
                player.sendTitle("§5§l遷都", "§f高台へ登れ — 波が来る", 4, 50, 8);
            }
        }
        int since = tick - RoyalField.Relocation.WAVE_TICK;
        if (since == 0) {
            sound("item.mace.smash_ground_heavy", 2.0f, 0.4f);
            sound("entity.warden.sonic_boom", 1.6f, 0.5f);
        }
        if (since >= 0 && tick <= RoyalField.Relocation.ARRIVAL_TICK) {
            wash(RoyalField.waveRadius(since), since);
        }
        if (tick == RoyalField.Relocation.END_TICK
                && MadKingDefinition.COLLAPSE.equals(phaseName())) {
            ground.loseOuterRing();
            announce("§d外側の床が失われる — 中央へ寄れ");
        }
    }

    private void wash(double radius, int since) {
        if (since % 2 == 0 && radius > 0) {
            for (double height = 0.2; height < MadKingDefinition.WAVE_HEIGHT; height += 0.6) {
                circle(ground.onFloor(0, 0).add(0, height, 0), radius,
                        (int) Math.max(12, radius * 5), Particle.SOUL_FIRE_FLAME);
            }
        }
        for (Player player : playersInStage()) {
            Location at = player.getLocation();
            double distance = Math.hypot(ground.relativeX(at), ground.relativeZ(at));
            // 走って波へ向かう者がすり抜けないよう、1tickぶんより厚く取る
            if (distance <= radius && distance > radius - 1.2 && waveReaches(player)
                    && washed.add(player.getUniqueId())) {
                independentHit(player, ground.onFloor(0, 0), RoyalField.Relocation.WAVE_DAMAGE,
                        3, 2, false);
            }
        }
    }

    /** 決めた位置へ、決めた時間で滑って移る。 */
    private void glide(int tick, int ticks) {
        if (glideTo == null || tick > ticks) {
            return;
        }
        double t = (double) tick / ticks;
        double eased = t * t * (3 - 2 * t);
        Location at = glideFrom.clone();
        at.add(glideTo.toVector().subtract(glideFrom.toVector()).multiply(eased));
        moveBody(at);
    }

    @Override
    protected void onTickEnd() {
        if (ground == null) {
            return;
        }
        MotionSpec motion = running();
        String name = motion == null ? "" : motion.name();
        settle(name);
        seat(motion, name);
    }

    /** 宙に浮く技でなければ、地面へ降ろす。妨害されて途中で終わったときもここで降りる。 */
    private void settle(String name) {
        if (name.equals(MadKingDefinition.THRONE_DROP) || name.equals(MadKingDefinition.RELOCATION)
                || name.equals(MadKingDefinition.DECREE)
                        && motionTick() <= RoyalDecree.JUDGE_TICK + 10) {
            return;
        }
        Location at = origin();
        double floor = groundY(at);
        if (at.getY() - floor > 0.01) {
            at.setY(Math.max(floor, at.getY() - DESCENT));
            moveBody(at);
        }
    }

    /** 玉座は、腰かけているあいだだけ現れる。 */
    private void seat(MotionSpec motion, String name) {
        boolean seated = (name.equals(MadKingDefinition.THRONE_DROP)
                || name.equals(MadKingDefinition.DECREE))
                && motionTick() >= 3 && motionTick() < motion.animation().durationTicks() - 10;
        if (!seated) {
            if (throne != null) {
                throne.remove();
                throne = null;
                particles(Particle.WITCH, origin().add(0, 1, 0), 24, 0.7);
            }
            return;
        }
        if (throne == null) {
            throne = new PropDisplay(origin(), MadKingDefinition.THRONE_MODEL);
            sound("block.respawn_anchor.charge", 1.0f, 0.6f);
            particles(Particle.WITCH, origin().add(0, 1, 0), 24, 0.7);
        }
        throne.move(origin());
        throne.face(bodyYaw());
    }

    // ------------------------------------------------------------ ダメージ

    /**
     * 防具で軽減される攻撃として与える（`raid_species.md` §3「難しさの目安」）。
     * 相手を持たない {@code damage(量)} は防具を素通りするため、種類を明示する。
     */
    @Override
    protected void wound(Player target, double amount) {
        target.damage(amount, DamageSource.builder(DamageType.MOB_ATTACK).build());
    }

    // ------------------------------------------------------------ 片付けと表示

    @Override
    public String status() {
        return super.status() + (ground == null ? "" : " / " + ground.describe());
    }

    @Override
    public void despawn() {
        if (army != null) {
            army.discard();
            ground.clear();
        }
        if (throne != null) {
            throne.remove();
            throne = null;
        }
        super.despawn();
    }

    void soundAt(Location at, String key, float volume, float pitch) {
        at.getWorld().playSound(at, "minecraft:" + key, volume, pitch);
    }

    /** 床に円を描く。 */
    void circle(Location center, double radius, int points, Particle particle) {
        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            center.getWorld().spawnParticle(particle, center.clone().add(Math.cos(angle) * radius,
                    0.2, Math.sin(angle) * radius), 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------ 効果音・色

    @Override
    protected void playSpawnEffect() {
        sound("entity.wither.spawn", 1.0f, 0.7f);
        particles(Particle.END_ROD, origin().add(0, 1.5, 0), 40, 0.9);
    }

    @Override
    protected void playStepEffect() {
        sound("item.armor.equip_netherite", 0.8f, 0.6f);
    }

    @Override
    protected void playLandEffect() {
        sound("item.mace.smash_ground", 1.6f, 0.5f);
        particles(Particle.SOUL_FIRE_FLAME, origin(), 40, 1.4);
    }

    @Override
    protected void playHitEffect(Location targetLocation) {
        soundAt(targetLocation, "entity.player.attack.strong", 1.2f, 0.6f);
    }

    @Override
    protected void playChargeStartEffect() {
        sound("item.trident.riptide_1", 1.2f, 0.6f);
    }

    @Override
    protected void playEnrageEffect() {
        sound("entity.warden.roar", 1.4f, 0.8f);
        particles(Particle.SOUL_FIRE_FLAME, origin().add(0, 2.0, 0), 40, 0.9);
    }

    @Override
    protected void playDefeatEffect() {
        sound("entity.wither.death", 1.4f, 0.6f);
        particles(Particle.END_ROD, origin().add(0, 1.5, 0), 120, 1.5);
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
        return switch (motionName) {
            case MadKingDefinition.SWEEP -> "entity.player.attack.sweep";
            case MadKingDefinition.THRUST -> "item.trident.return";
            case MadKingDefinition.THRONE_DROP -> "entity.wither.shoot";
            case MadKingDefinition.RELOCATION -> "entity.wither.spawn";
            default -> "entity.evoker.cast_spell";
        };
    }
}
