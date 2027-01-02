package jp.mcserver.plugin;

import java.util.List;
import jp.mcserver.core.raid.AttendantDefinition;
import jp.mcserver.core.raid.Facing;
import jp.mcserver.core.raid.MemoryScene;
import jp.mcserver.core.raid.MotionSpec;
import jp.mcserver.core.raid.Pursuit;
import jp.mcserver.core.raid.RaidSpecies;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * 追憶の近衛（`raid_species.md` §6）。技と骨格は {@link AttendantDefinition}、景色は
 * {@link MemoryScene} と {@link MemoryGround} が持つ。ここでは次の3つを受け持つ。
 *
 * <ul>
 *   <li><b>次元の移動</b>: 決まった時間ごとに「次元送り」を出し、場所と武器を入れ替える</li>
 *   <li><b>連撃の詰め寄り</b>: 振りと振りのあいだだけ近づき、振る瞬間は向きを変えない</li>
 *   <li><b>弱点</b>: 連撃を最後まで誰も受けずにしのぐと、頭が開く</li>
 * </ul>
 */
final class AttendantBoss extends RaidBossBase {

    private static final Tuning TUNING = new Tuning(
            AttendantDefinition.WEAPON_REACH,
            AttendantDefinition.STANDOFF_BLOCKS,
            AttendantDefinition.PLAYER_HEIGHT,
            AttendantDefinition.ATTACK_RANGE_BLOCKS,
            AttendantDefinition.MAX_TURN_DEGREES,
            AttendantDefinition.BASE_KNOCKBACK,
            AttendantDefinition.IDLE_TRACKING_DELAY_TICKS,
            "追憶");

    /** 場所を移った直後、斬りかかってくるまでの長さ（tick）。周りを見る時間である。 */
    private static final int ARRIVAL_TICKS = 50;

    /** 振り出すどれだけ前に、切っ先が光るか（tick）。 */
    private static final int GLINT_TICKS = 7;

    /** これ以上続く判定は、ひと振りではなく乱舞や回転とみなす（tick）。 */
    private static final int FLURRY_TICKS = 9;

    /** 頭が開いたときに、膝をついて動けない長さ（tick）。 */
    private static final int STAGGER_TICKS = 70;

    private static final String FIRST_WORDS = "どんな人も、すべてのこと忘れちゃいないさ。";
    private static final String SECOND_WORDS = "思い出せないだけで。";

    /** 会場の外では null。景色は変えず、武器だけが変わる。 */
    private MemoryGround ground;
    private boolean opened;
    private int form = 1;
    private int stop;
    /** いまの場所に居る長さ（tick）。 */
    private int stayed;
    /** 空を斬り開き、移るのを待っているか。 */
    private boolean crossing;
    /** いまの技のあいだ、近くに人が居た長さ（tick）。 */
    private int faced;
    private Location landing;

    AttendantBoss(RaidPlugin plugin, Location origin) {
        this(plugin, origin, 0, false);
    }

    /**
     * 向きと登場の仕方を指定して出す。
     *
     * @param facingYaw 体の向き（度）。0 が南、180 が北
     * @param dropIn    true なら渡された高さから自由落下して地表面に到達する
     */
    AttendantBoss(RaidPlugin plugin, Location origin, double facingYaw, boolean dropIn) {
        super(plugin, AttendantDefinition.boss(), TUNING, origin, facingYaw, dropIn);
    }

    // ------------------------------------------------------------ 次元の移動

    private MemoryScene scene() {
        List<MemoryScene> route = AttendantDefinition.route(form);
        return route.get(stop % route.size());
    }

    private MemoryScene nextScene() {
        List<MemoryScene> route = AttendantDefinition.route(form);
        return route.get((stop + 1) % route.size());
    }

    @Override
    protected void tickSpecial() {
        if (entering()) {
            return;
        }
        if (!opened) {
            opened = true;
            Location center = stageCenter();
            if (RaidArena.isArena(center)) {
                center.setY(groundY(center));
                ground = new MemoryGround(center);
                moveInto("§f側近として仕えた場所");
            }
        }
        if (ground != null) {
            ground.tick();
        }
        ambience();
        stayed++;
        int limit = form == 2 ? AttendantDefinition.SECOND_STAY_TICKS : AttendantDefinition.THIRD_STAY_TICKS;
        if (form > 1 && stayed >= limit && running() == null && !exposed()) {
            stayed = 0;
            begin(AttendantDefinition.shift(scene().arm(), true));
        }
    }

    /** いまの {@link #scene()} の景色を出し、場所の名前を告げる。 */
    private void moveInto(String note) {
        MemoryScene scene = scene();
        if (ground != null) {
            ground.show(scene);
        }
        stayed = 0;
        sound("block.portal.travel", 0.35f, 1.7f);
        sound("entity.enderman.teleport", 1.6f, 0.6f);
        particles(Particle.REVERSE_PORTAL, origin().add(0, 1.6, 0), 160, 1.6);
        for (Player player : playersInStage()) {
            player.sendTitle("§d" + scene.title(), note, 4, 40, 12);
            // 景色が組み替わるあいだだけ視界を落とす。個体はこのあいだ斬りかからない
            player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 24, 0, false, false, false));
            particlesAt(player, Particle.REVERSE_PORTAL, 40);
        }
        announce("§d" + scene.title() + " — 得物は" + scene.arm().title());
    }

    private static void particlesAt(Player player, Particle particle, int count) {
        player.getWorld().spawnParticle(particle, player.getLocation().add(0, 1, 0), count, 0.5, 0.9, 0.5, 0.05);
    }

    /** その場所の空気。人の周りにだけ、わずかに漂わせる。 */
    private void ambience() {
        if (ground == null || stayed % 6 != 0) {
            return;
        }
        Particle dust = switch (scene()) {
            case PALACE -> Particle.END_ROD;
            case TOWN -> Particle.ASH;
            case STUDY -> Particle.WHITE_ASH;
            case FLORIST -> Particle.CHERRY_LEAVES;
            case BEYOND -> Particle.REVERSE_PORTAL;
        };
        int count = scene() == MemoryScene.PALACE ? 1 : 4;
        for (Player player : playersInStage()) {
            player.spawnParticle(dust, player.getLocation().add(0, 3, 0), count, 7, 2.5, 7, 0.01);
        }
    }

    @Override
    protected void onPhaseTransition(RaidSpecies.Phase from, RaidSpecies.Phase to) {
        form = AttendantDefinition.formAt(to.healthThreshold());
        stop = 0;
        crossing = false;
        opened = true;
        String words = form == 2 ? FIRST_WORDS : SECOND_WORDS;
        announce("§f「" + words + "」");
        if (ground == null && RaidArena.isArena(stageCenter())) {
            Location center = stageCenter();
            center.setY(groundY(center));
            ground = new MemoryGround(center);
        }
        moveInto("§f「" + words + "」");
        linger(ARRIVAL_TICKS);
    }

    @Override
    protected String phaseChangeWords() {
        return form == 1 ? FIRST_WORDS : SECOND_WORDS;
    }

    // ------------------------------------------------------------ 技の進行

    @Override
    protected void onMotionStart(MotionSpec started) {
        faced = 0;
        landing = null;
        if (started.name().equals(AttendantDefinition.SHIFT)) {
            MemoryScene next = nextScene();
            sound("block.end_portal.spawn", 0.5f, 1.6f);
            sound("block.respawn_anchor.charge", 1.6f, 0.5f);
            for (Player player : playersInStage()) {
                player.sendTitle("§5次元送り", "§f次は " + next.title() + " — " + next.arm().title(), 4, 34, 6);
            }
        }
    }

    /** 連撃の振りと振りのあいだは大きく詰め寄り、ほかはにじり寄る。 */
    @Override
    protected double creepBlocks(MotionSpec running, int tick) {
        return AttendantDefinition.closing(running, tick) ? AttendantDefinition.CHASE_BLOCKS_PER_TICK
                : super.creepBlocks(running, tick);
    }

    @Override
    protected void onMotionTick(MotionSpec running, int tick) {
        if (playersInRange(origin(), AttendantDefinition.FACED_RANGE).size() > 0) {
            faced++;
        }
        if (AttendantDefinition.closing(running, tick) && tick % 7 == 0) {
            playStepEffect();
        }
        int drawn = -1;
        for (MotionSpec.DamageWindow window : running.damageWindows()) {
            if (window.fromTick() - GLINT_TICKS == tick) {
                glint(running, window);
            }
            if (window.fromTick() == drawn) {
                // 両手の武器が同時に当たる振り。音と土煙は1回でよい
                continue;
            }
            drawn = window.fromTick();
            if (window.fromTick() == tick) {
                swish(running, window);
            } else if (window.durationTicks() >= FLURRY_TICKS && tick > window.fromTick() && tick < window.toTick()
                    && (tick - window.fromTick()) % 2 == 0) {
                sound("entity.player.attack.sweep", 0.9f, 1.3f + 0.05f * ((tick - window.fromTick()) / 2 % 8));
            }
            if (window.toTick() == tick && running.leap().isEmpty()) {
                plant(running, window);
            }
        }
        running.leap().ifPresent(leap -> aim(running, leap, tick));
        if (running.name().equals(AttendantDefinition.SHIFT)) {
            gather(tick);
        }
    }

    /** その技の締めの一撃か。単発の技では、どの振りも締めである。 */
    private static boolean closes(MotionSpec motion, MotionSpec.DamageWindow window) {
        return window.fromTick() == motion.damageWindows().get(motion.damageWindows().size() - 1).fromTick();
    }

    /** 振り出す直前、切っ先に光が走る。見てから避けるための合図である。締めの一撃は、光も音も重い。 */
    private void glint(MotionSpec motion, MotionSpec.DamageWindow window) {
        boolean last = closes(motion, window);
        Location tip = tipOf(weaponPoints(window.part()));
        particles(Particle.ELECTRIC_SPARK, tip, last ? 10 : 4, last ? 0.25 : 0.12);
        particles(Particle.END_ROD, tip, last ? 3 : 1, 0.02);
        if (last) {
            sound("block.amethyst_block.resonate", 1.8f, 0.7f);
            sound("item.trident.return", 1.2f, 0.6f);
        } else {
            sound("block.amethyst_block.hit", 1.2f, 1.5f);
        }
    }

    /** 振り切って踏みしめる。足元と、床に届いた切っ先から土煙が上がる。 */
    private void plant(MotionSpec motion, MotionSpec.DamageWindow window) {
        boolean last = closes(motion, window);
        Location feet = origin();
        Block ground = feet.clone().add(0, -0.4, 0).getBlock();
        if (ground.getType().isSolid()) {
            feet.getWorld().spawnParticle(Particle.BLOCK, feet.clone().add(0, 0.1, 0), last ? 30 : 12, 0.7, 0.05, 0.7, 0,
                    ground.getBlockData());
        }
        sound("entity.iron_golem.step", last ? 1.4f : 0.9f, 0.6f);
        Location tip = tipOf(weaponPoints(window.part()));
        if (last && tip.getY() - feet.getY() < 1.0) {
            tip.setY(feet.getY() + 0.1);
            tip.getWorld().spawnParticle(Particle.DUST_PLUME, tip, 24, 0.5, 0.05, 0.5, 0.08);
            sound(scene().arm() == AttendantDefinition.Arm.MAUL ? "item.mace.smash_ground_heavy" : "item.mace.smash_ground",
                    1.5f, 0.7f);
        }
    }

    /** 切っ先の通ったあとを、場所ごとの色の弧で残す。 */
    @Override
    protected void drawSwing(MotionSpec running, MotionSpec.DamageWindow window, List<Location> weapon,
                             List<Location> path, int tick) {
        var edge = new Particle.DustTransition(bright(), deep(), closes(running, window) ? 1.4f : 1.0f);
        int size = weapon.size();
        Location body = origin().add(0, 1.6, 0);
        Location before = null;
        for (int from = 0; from + size <= path.size(); from += size) {
            Location tip = tipOf(path.subList(from, from + size));
            speck(tip, edge);
            if (before != null) {
                speck(before.clone().add(tip).multiply(0.5), edge);
            }
            // 弧に厚みを出す。体寄りにも、もう1本
            if (from / size % 2 == 1) {
                speck(tip.clone().add(body.clone().subtract(tip).multiply(0.22)), edge);
            }
            before = tip;
        }
        if (tick == (window.fromTick() + window.toTick()) / 2) {
            particles(Particle.SWEEP_ATTACK, tipOf(weapon), 1, 0);
        }
    }

    private static void speck(Location at, Particle.DustTransition color) {
        at.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, at, 1, 0, 0, 0, 0, color);
    }

    private Color bright() {
        return switch (scene()) {
            case PALACE -> Color.fromRGB(0xFFF3C8);
            case TOWN -> Color.fromRGB(0xFF8A5C);
            case STUDY -> Color.fromRGB(0xFFC46B);
            case FLORIST -> Color.fromRGB(0xFFC4DC);
            case BEYOND -> Color.fromRGB(0xD9B8FF);
        };
    }

    private Color deep() {
        return switch (scene()) {
            case PALACE -> Color.fromRGB(0xB58A34);
            case TOWN -> Color.fromRGB(0x7A1210);
            case STUDY -> Color.fromRGB(0x6B3A12);
            case FLORIST -> Color.fromRGB(0xB0305F);
            case BEYOND -> Color.fromRGB(0x3B1470);
        };
    }

    @Override
    protected boolean spares(MotionSpec running, double degrees) {
        return AttendantDefinition.spares(running, degrees);
    }

    @Override
    protected int hitStopTicks(MotionSpec running, MotionSpec.DamageWindow window) {
        return closes(running, window) ? 3 : window.durationTicks() >= FLURRY_TICKS ? 1 : 2;
    }

    private void swish(MotionSpec motion, MotionSpec.DamageWindow window) {
        boolean last = closes(motion, window);
        if (last) {
            sound("entity.breeze.wind_burst", 0.9f, 0.7f);
        }
        switch (scene().arm()) {
            case MAUL -> sound(last ? "item.mace.smash_ground_heavy" : "entity.player.attack.strong", 1.4f, 0.6f);
            case AXE -> sound("entity.player.attack.sweep", 1.5f, last ? 0.5f : 0.7f);
            case GREAT -> sound("entity.player.attack.sweep", 1.5f, last ? 0.5f : 0.8f);
            default -> sound("entity.player.attack.sweep", 1.4f, last ? 1.0f : 1.3f);
        }
    }

    /** 跳ぶ技の落ちる先。踏み切るまでは相手を追い、踏み切ったら変えない。 */
    private void aim(MotionSpec motion, MotionSpec.Leap leap, int tick) {
        if (tick <= leap.startTick()) {
            Location here = origin();
            Location at = here;
            double best = Double.MAX_VALUE;
            for (Player player : playersInStage()) {
                double distance = player.getLocation().distanceSquared(here);
                if (distance < best) {
                    best = distance;
                    at = player.getLocation();
                }
            }
            // 武器の長さだけ手前へ降りる
            double dx = at.getX() - here.getX();
            double dz = at.getZ() - here.getZ();
            double distance = Math.max(0.01, Math.hypot(dx, dz));
            double go = Math.clamp(distance - AttendantDefinition.STANDOFF_BLOCKS, 0, motion.usage().maxRange());
            Location to = here.clone().add(dx / distance * go, 0, dz / distance * go);
            landing = ground == null ? to : ground.inside(to, 2);
            landing.setY(ground == null ? groundY(landing) : ground.floor());
            leapTo(landing);
        }
        if (landing != null && tick <= leap.landingTick() && tick % 4 == 0) {
            double radius = motion.area().map(MotionSpec.AreaEffect::radiusBlocks).orElse(3.0);
            ring(landing, 2.5, 24, Particle.FLAME);
            ring(landing, radius, 60, Particle.SOUL_FIRE_FLAME);
        }
    }

    private void gather(int tick) {
        Location hand = origin().add(0, 2.4, 0);
        if (tick < AttendantDefinition.SHIFT_CUT) {
            particles(Particle.PORTAL, hand, 14, 1.2);
            if (tick % 8 == 0) {
                ring(origin(), 1.5 + tick * 0.12, 30, Particle.WITCH);
                sound("block.amethyst_block.chime", 1.2f, 0.6f + tick * 0.02f);
            }
        } else if (tick == AttendantDefinition.SHIFT_CUT) {
            sound("item.trident.thunder", 0.8f, 1.6f);
            sound("entity.player.attack.sweep", 1.6f, 0.5f);
            crossing = true;
        }
    }

    private static void ring(Location center, double radius, int points, Particle particle) {
        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            center.getWorld().spawnParticle(particle, center.clone().add(Math.cos(angle) * radius, 0.15,
                    Math.sin(angle) * radius), 1, 0, 0, 0, 0);
        }
    }

    @Override
    protected void onMotionEnd(MotionSpec finished, boolean landed, boolean interrupted) {
        if (interrupted || !AttendantDefinition.weathered(finished, landed, faced)) {
            return;
        }
        exposeWeakPoint(AttendantDefinition.EXPOSURE_TICKS, "§e" + finished.name() + "をしのぎきった — 頭が開いた");
        linger(STAGGER_TICKS);
        for (Player player : playersInStage()) {
            player.sendTitle("", "§eしのぎきった — 頭を打て", 2, 30, 8);
        }
    }

    /** 振る瞬間は向きを変えない。ここで横へ抜ければ当たらない。 */
    @Override
    protected Double ownYaw() {
        MotionSpec motion = running();
        if (motion == null || !AttendantDefinition.committed(motion, motionTick())) {
            return null;
        }
        // 走り抜ける技は走り出した向きのまま。ほかは、振っているあいだもわずかに追う
        double limit = Pursuit.blocks(motion, motionTick()) > 0
                ? Pursuit.TURN_DEGREES_PER_TICK * BossRig.UPDATE_INTERVAL : 0;
        double off = Facing.normalize(yawToTarget() - bodyYaw());
        return bodyYaw() + Math.clamp(off, -limit, limit);
    }

    /** 走り抜ける技を避けても、頭は開かない。開くのは連撃をしのいだときだけである。 */
    @Override
    protected boolean exposesOnWhiff(MotionSpec finished) {
        return false;
    }

    /** 波は床を這う。跳べば越えられる。 */
    @Override
    protected boolean waveReaches(Player target) {
        double floor = ground == null ? origin().getY() : ground.floor();
        return target.getLocation().getY() - floor < AttendantDefinition.WAVE_HEIGHT;
    }

    @Override
    protected Double floorLevel() {
        return ground == null ? null : ground.floor();
    }

    @Override
    protected void onTickEnd() {
        if (crossing && running() == null) {
            crossing = false;
            stop++;
            recast(AttendantDefinition.stage(form, scene()));
            moveInto("§f得物は" + scene().arm().title());
            linger(ARRIVAL_TICKS);
        }
        if (ground != null) {
            Location here = origin();
            Location kept = ground.inside(here, 1.2);
            if (kept.getX() != here.getX() || kept.getZ() != here.getZ()) {
                moveBody(kept);
            }
        }
    }

    @Override
    public void despawn() {
        if (ground != null) {
            ground.restore();
            ground = null;
        }
        super.despawn();
    }

    @Override
    protected String[] enrageWords() {
        return new String[] {"§4激昂した — 待機が縮む", "§7連撃を避けきれば、頭は開く"};
    }

    // ------------------------------------------------------------ 音と色

    @Override
    protected void playSpawnEffect() {
        sound("item.armor.equip_netherite", 1.6f, 0.7f);
        sound("block.bell.use", 1.4f, 0.6f);
        particles(Particle.END_ROD, origin().add(0, 1, 0), 30, 0.9);
    }

    @Override
    protected void playStepEffect() {
        sound("item.armor.equip_chain", 0.6f, 0.9f);
    }

    @Override
    protected void playLandEffect() {
        sound("block.anvil.land", 0.9f, 0.7f);
        particles(Particle.CLOUD, origin(), 24, 1.0);
    }

    @Override
    protected void playHitEffect(Location targetLocation) {
        sound("entity.player.attack.crit", 1.2f, 0.8f);
    }

    @Override
    protected void playChargeStartEffect() {
        sound("entity.breeze.shoot", 1.2f, 0.9f);
    }

    @Override
    protected void playEnrageEffect() {
        sound("entity.warden.heartbeat", 1.8f, 0.8f);
        particles(Particle.REVERSE_PORTAL, origin().add(0, 1.8, 0), 80, 0.9);
    }

    @Override
    protected void playDefeatEffect() {
        sound("block.bell.resonate", 1.8f, 0.7f);
        sound("block.beacon.deactivate", 1.4f, 0.7f);
        particles(Particle.END_ROD, origin().add(0, 1.6, 0), 120, 1.4);
        announce("§f「" + FIRST_WORDS + SECOND_WORDS + "」");
    }

    @Override
    protected Particle boundaryParticle() {
        return Particle.WITCH;
    }

    @Override
    protected Particle trailParticle() {
        return Particle.REVERSE_PORTAL;
    }

    @Override
    protected String motionSound(String motionName) {
        return switch (motionName) {
            case "王宮六連", "花嵐", "二の太刀" -> "item.trident.return";
            case "辻断ち", "三連槌", "追想五連" -> "item.armor.equip_netherite";
            case "床鳴らし", "落星" -> "entity.ravager.roar";
            case "双突", "滑り斬り", "踏み込み断ち", "彼方断ち" -> "entity.breeze.inhale";
            case "輪舞", "散華", "薙ぎ払い", "大輪" -> "entity.breeze.charge";
            case AttendantDefinition.SHIFT -> "block.beacon.power_select";
            default -> "entity.player.attack.strong";
        };
    }
}
