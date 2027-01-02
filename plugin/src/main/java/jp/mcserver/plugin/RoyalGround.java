package jp.mcserver.plugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import jp.mcserver.core.raid.Bulwark;
import jp.mcserver.core.raid.MadKingDefinition;
import jp.mcserver.core.raid.PhantomArmy;
import jp.mcserver.core.raid.RoyalField;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 狂王の「布陣」（`raid_species.md` §3）。床の召し上げと、城壁・高台のせり上がりを進める。
 *
 * <p>選び方と寸法は {@link RoyalField}・{@link Bulwark} が持つ。床のブロックは書き換えず、
 * 光る板を重ねて見せるだけである。城壁と高台は本物のブロックで、{@link FieldBlocks} に
 * 控えてから置く。
 *
 * <p>座標は戦場の中心のブロックの角（{@link #originX}・{@link #originZ}）からの相対で扱う。
 */
final class RoyalGround {

    /** 床の状態。 */
    private enum Grip {
        /** 奪う予告。まだ乗っていても平気である。 */
        WARNING,
        TAKEN,
        /** 二度と戻らない。 */
        LOST
    }

    private static final class Hold {
        private Grip grip = Grip.WARNING;
        private int ticks;
        private final int warning;
        private final boolean forever;
        private final List<BlockDisplay> plates = new ArrayList<>();

        private Hold(int warning, boolean forever) {
            this.warning = warning;
            this.forever = forever;
        }
    }

    /** 城壁か高台ひとつ。 */
    static final class Structure {
        private final Bulwark.Site site;
        private final int warning;
        private int age;
        private int layers;
        private final List<Block> blocks = new ArrayList<>();

        private Structure(Bulwark.Site site, int warning) {
            this.site = site;
            this.warning = warning;
        }

        boolean wall() {
            return site.kind() == Bulwark.Kind.WALL;
        }

        private boolean standing() {
            return layers == height();
        }

        private int height() {
            return wall() ? Bulwark.WALL_HEIGHT : Bulwark.PLATFORM_HEIGHT;
        }
    }

    /** 床の板の厚さと、床からの浮き（ブロック）。床と重なってちらつくのを避ける。 */
    private static final float PLATE_THICKNESS = 0.03f;
    private static final double PLATE_LIFT = 0.01;

    private static final Material[] WALL_COURSES = {Material.POLISHED_BLACKSTONE_BRICKS,
            Material.POLISHED_BLACKSTONE_BRICKS, Material.GILDED_BLACKSTONE};

    private final MadKingBoss boss;
    private final FieldBlocks ledger;
    private final World world;
    private final int originX;
    private final int originZ;
    private final int floorY;
    private final Random random = new Random();
    private final Map<RoyalField.Cell, Hold> holds = new EnumMap<>(RoyalField.Cell.class);
    private final List<Structure> structures = new ArrayList<>();
    private final Map<UUID, Integer> burning = new HashMap<>();
    /** 次に地形を作り変えるまで（tick）。 */
    private int countdown = 60;

    RoyalGround(MadKingBoss boss, FieldBlocks ledger, Location center, double floor) {
        this.boss = boss;
        this.ledger = ledger;
        this.world = center.getWorld();
        this.originX = center.getBlockX();
        this.originZ = center.getBlockZ();
        this.floorY = (int) Math.floor(floor + 1e-6);
    }

    // ------------------------------------------------------------ 進行

    /** @param paused 遷都・勅命の最中か。新しい地形を作らない */
    void tick(boolean paused) {
        tickHolds();
        tickStructures();
        burn();
        if (paused) {
            return;
        }
        if (--countdown <= 0) {
            if (boss.cavalryRunning()) {
                countdown = 10;   // 駆け抜けるのを待つ。逃げる先をふさがないためである
                return;
            }
            countdown = PhantomArmy.fieldInterval(boss.phaseName());
            reshape();
        }
    }

    private void reshape() {
        Set<RoyalField.Cell> occupied = EnumSet.noneOf(RoyalField.Cell.class);
        List<Player> players = boss.playersInStage();
        if (players.isEmpty()) {
            return;
        }
        players.forEach(player -> {
            RoyalField.Cell cell = cellOf(player.getLocation());
            if (cell != null) {
                occupied.add(cell);
            }
        });
        Set<RoyalField.Cell> lost = EnumSet.noneOf(RoyalField.Cell.class);
        holds.forEach((cell, hold) -> {
            if (hold.forever) {
                lost.add(cell);
            }
        });
        String phase = boss.phaseName();
        Set<RoyalField.Cell> chosen = RoyalField.choose(
                RoyalField.takenCount(phase, boss.enraged()), lost, occupied, random);
        if (!chosen.isEmpty()) {
            seize(chosen, RoyalField.WARNING_TICKS, false);
            boss.announceMotion("召し上げ");
            // 逃げ道の縁に立っている城壁は、先に崩す
            for (Structure structure : List.copyOf(structures)) {
                if (structure.wall() && Bulwark.blocked(structure.site, chosen)) {
                    collapse(structure);
                }
            }
        }
        refill(Bulwark.Kind.WALL, Bulwark.wallLimit(phase));
        refill(Bulwark.Kind.PLATFORM, Bulwark.platformLimit(phase));
    }

    private void refill(Bulwark.Kind kind, int limit) {
        long standing = structures.stream().filter(s -> s.site.kind() == kind).count();
        double reach = MadKingDefinition.COLLAPSE.equals(boss.phaseName())
                ? RoyalField.INNER_RADIUS : RoyalField.OUTER_RADIUS - 4;
        for (long i = standing; i < limit; i++) {
            Bulwark.Site site = Bulwark.choose(kind,
                    structures.stream().map(structure -> structure.site).toList(),
                    holds.keySet(), this::crowd, reach, random);
            if (site == null) {
                return;
            }
            structures.add(new Structure(site, Bulwark.WARNING_TICKS));
        }
    }

    /** その位置から、人か王までの最短距離。 */
    private double crowd(double dx, double dz) {
        double x = originX + dx;
        double z = originZ + dz;
        Location king = boss.origin();
        double best = Math.hypot(king.getX() - x, king.getZ() - z);
        for (Player player : boss.playersInStage()) {
            Location at = player.getLocation();
            best = Math.min(best, Math.hypot(at.getX() - x, at.getZ() - z));
        }
        return best;
    }

    // ------------------------------------------------------------ 召し上げ

    /** その位置の区画。床の板とちょうど同じ形になるよう、ブロック単位で見る。 */
    private RoyalField.Cell cellOf(Location at) {
        return RoyalField.cellAt(at.getBlockX() - originX + 0.5, at.getBlockZ() - originZ + 0.5);
    }

    private void seize(Set<RoyalField.Cell> cells, int warning, boolean forever) {
        for (RoyalField.Cell cell : cells) {
            Hold old = holds.remove(cell);
            if (old != null) {
                old.plates.forEach(BlockDisplay::remove);
            }
            Hold hold = new Hold(warning, forever);
            holds.put(cell, hold);
            for (RoyalField.Strip strip : RoyalField.strips(cell, 1)) {
                hold.plates.add(plate(strip));
            }
        }
        boss.sound("block.portal.trigger", 0.7f, 1.6f);
    }

    private BlockDisplay plate(RoyalField.Strip strip) {
        Location at = new Location(world, originX + strip.x(), floorY + PLATE_LIFT,
                originZ + strip.z());
        return world.spawn(at, BlockDisplay.class, e -> {
            e.setBlock(Material.MAGENTA_STAINED_GLASS.createBlockData());
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f((float) strip.width(), PLATE_THICKNESS, (float) strip.length()),
                    new Quaternionf()));
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(2.0f);
            // 細長い板なので、端だけ画面に入っているときに消えないようにする
            e.setDisplayWidth((float) (strip.length() * 2));
            e.setDisplayHeight(1);
        });
    }

    private void tickHolds() {
        for (var entry : List.copyOf(holds.entrySet())) {
            Hold hold = entry.getValue();
            hold.ticks++;
            if (hold.grip == Grip.WARNING) {
                if (hold.ticks % 8 == 0) {
                    // 明滅させる。残りが少ないほど間隔を詰めるのではなく、常に同じ拍で光らせる
                    boolean bright = hold.ticks % 16 == 0;
                    hold.plates.forEach(plate -> plate.setBrightness(
                            bright ? new Display.Brightness(15, 15) : new Display.Brightness(6, 0)));
                    motes(hold, Particle.WITCH);
                }
                if (hold.ticks >= hold.warning) {
                    hold.grip = hold.forever ? Grip.LOST : Grip.TAKEN;
                    hold.ticks = 0;
                    Material floor = hold.forever ? Material.BLACK_CONCRETE : Material.PURPLE_CONCRETE;
                    hold.plates.forEach(plate -> {
                        plate.setBlock(floor.createBlockData());
                        plate.setBrightness(new Display.Brightness(15, 15));
                    });
                    boss.sound("entity.enderman.teleport", 1.0f, 0.5f);
                }
                continue;
            }
            if (hold.ticks % 10 == 0) {
                motes(hold, Particle.PORTAL);
            }
            if (hold.grip == Grip.TAKEN && hold.ticks >= RoyalField.TAKEN_TICKS) {
                release(entry.getKey());
            }
        }
    }

    /** 奪った床から立ちのぼる粒。 */
    private void motes(Hold hold, Particle particle) {
        for (int i = 0; i < 5 && !hold.plates.isEmpty(); i++) {
            BlockDisplay plate = hold.plates.get(random.nextInt(hold.plates.size()));
            Vector3f size = plate.getTransformation().getScale();
            world.spawnParticle(particle, plate.getLocation().add(size.x / 2, 0.4,
                    random.nextDouble() * size.z), 3, 0.3, 0.3, 0.3, 0.02);
        }
    }

    private void release(RoyalField.Cell cell) {
        Hold hold = holds.remove(cell);
        if (hold != null) {
            hold.plates.forEach(BlockDisplay::remove);
        }
    }

    /** 奪った床に乗っている者を削る。防具では減らない。 */
    private void burn() {
        for (Player player : boss.playersInStage()) {
            Location at = player.getLocation();
            Hold hold = holds.get(cellOf(at));
            double height = at.getY() - floorY;
            boolean caught = hold != null && hold.grip != Grip.WARNING
                    && height > -2 && height < RoyalField.BURN_HEIGHT;
            if (!caught) {
                burning.remove(player.getUniqueId());
                continue;
            }
            int ticks = burning.merge(player.getUniqueId(), 1, Integer::sum);
            if (ticks % RoyalField.BURN_INTERVAL_TICKS == 0) {
                player.damage(beforeDifficulty(RoyalField.BURN_DAMAGE),
                        DamageSource.builder(DamageType.SONIC_BOOM).build());
                boss.particles(Particle.SOUL, at.clone().add(0, 0.5, 0), 10, 0.3);
            }
        }
    }

    /**
     * 難易度の補正が掛かったあとに、ちょうど {@code amount} になる量。
     *
     * <p>防具でも軽減のエンチャントでも減らない種類（{@code SONIC_BOOM}）は、難易度で増減する。
     * どの難易度でも設計どおりの量を通すため、先に打ち消しておく。
     */
    private double beforeDifficulty(double amount) {
        return switch (world.getDifficulty()) {
            case HARD -> amount / 1.5;
            case EASY -> Math.max(amount, (amount - 1) * 2);
            default -> amount;
        };
    }

    /** 予告の出ている区画があるか。 */
    boolean warning() {
        return holds.values().stream().anyMatch(hold -> hold.grip == Grip.WARNING);
    }

    /** 戻る約束の床をすべて戻す。遷都と勅命のあいだは1つの判断に集中させる。 */
    void releaseTemporary() {
        for (RoyalField.Cell cell : List.copyOf(holds.keySet())) {
            if (!holds.get(cell).forever) {
                release(cell);
            }
        }
    }

    /** 外側の輪を、予告のあと永久に奪う。 */
    void loseOuterRing() {
        seize(RoyalField.outerRing(), RoyalField.Relocation.LOSS_WARNING_TICKS, true);
        for (Structure structure : List.copyOf(structures)) {
            if (Math.hypot(structure.site.x(), structure.site.z()) > RoyalField.INNER_RADIUS) {
                collapse(structure);
            }
        }
        countdown = RoyalField.Relocation.LOSS_WARNING_TICKS + 60;
    }

    // ------------------------------------------------------------ 城壁と高台

    private void tickStructures() {
        Location king = boss.origin();
        for (Structure structure : List.copyOf(structures)) {
            structure.age++;
            int rising = structure.age - structure.warning;
            if (rising < 0) {
                if (structure.age % 5 == 1) {
                    outline(structure);
                }
                continue;
            }
            if (!structure.standing()) {
                int due = Math.min(structure.height(), 1 + rising * structure.height()
                        / Bulwark.RISE_TICKS);
                while (structure.layers < due) {
                    raise(structure);
                }
            }
            if (rising >= Bulwark.LIFE_TICKS) {
                collapse(structure);
            } else if (structure.wall() && king.getY() - floorY < Bulwark.WALL_HEIGHT
                    && nearest(structure, king) < Bulwark.KING_CLEARANCE) {
                collapse(structure);   // 王が壁に引っかからないようにする
            }
        }
    }

    private void outline(Structure structure) {
        for (Bulwark.Cube cube : Bulwark.cubes(structure.site)) {
            if (cube.y() == 0 && (cube.x() + cube.z()) % 2 == 0) {
                world.spawnParticle(Particle.WAX_ON, originX + cube.x() + 0.5, floorY + 0.2,
                        originZ + cube.z() + 0.5, 1, 0.2, 0.05, 0.2, 0);
            }
        }
        if (structure.age == 1) {
            world.playSound(centerOf(structure), "minecraft:block.grindstone.use", 1.2f, 0.5f);
        }
    }

    /** 1段せり上げる。乗っている者は持ち上げ、城壁では横へ押し出す。 */
    private void raise(Structure structure) {
        int layer = structure.layers++;
        Map<Block, Material> wanted = new LinkedHashMap<>();
        for (Bulwark.Cube cube : Bulwark.cubes(structure.site)) {
            if (cube.y() == layer) {
                wanted.put(world.getBlockAt(originX + cube.x(), floorY + layer, originZ + cube.z()),
                        material(structure, cube));
            }
        }
        for (Player player : world.getPlayers()) {
            makeWay(player, structure, wanted);
        }
        structure.blocks.addAll(ledger.place(wanted));
        world.playSound(centerOf(structure), "minecraft:block.deepslate.place", 1.6f,
                0.5f + layer * 0.15f);
        world.spawnParticle(Particle.CLOUD, centerOf(structure), 14, 1.6, 0.2, 1.6, 0.02);
    }

    private static Material material(Structure structure, Bulwark.Cube cube) {
        if (structure.wall()) {
            return WALL_COURSES[cube.y()];
        }
        double r = Math.hypot(cube.x() - structure.site.x(), cube.z() - structure.site.z());
        if (cube.y() == Bulwark.PLATFORM_HEIGHT - 1) {
            return r < 1.2 ? Material.GILDED_BLACKSTONE : Material.POLISHED_DEEPSLATE;
        }
        return Material.DEEPSLATE_TILES;
    }

    private void makeWay(Player player, Structure structure, Map<Block, Material> wanted) {
        Location at = player.getLocation();
        boolean inside = false;
        double top = Double.NEGATIVE_INFINITY;
        for (Block block : wanted.keySet()) {
            if (!block.getType().isAir()) {
                continue;
            }
            double dx = Math.abs(at.getX() - (block.getX() + 0.5));
            double dz = Math.abs(at.getZ() - (block.getZ() + 0.5));
            if (dx < 0.8 && dz < 0.8 && at.getY() < block.getY() + 1
                    && at.getY() + 1.8 > block.getY()) {
                inside = true;
                top = Math.max(top, block.getY() + 1);
            }
        }
        if (!inside) {
            return;
        }
        if (!structure.wall()) {
            at.setY(top);
        } else if (structure.site.alongX()) {
            double middle = originZ + structure.site.z() + 0.5;
            at.setZ(middle + (at.getZ() >= middle ? 0.85 : -0.85));
        } else {
            double middle = originX + structure.site.x() + 0.5;
            at.setX(middle + (at.getX() >= middle ? 0.85 : -0.85));
        }
        AttireWearer.move(player, at);
    }

    private Location centerOf(Structure structure) {
        return new Location(world, originX + structure.site.x() + 0.5, floorY + 0.5,
                originZ + structure.site.z() + 0.5);
    }

    private double nearest(Structure structure, Location at) {
        double best = Double.MAX_VALUE;
        for (Bulwark.Cube cube : Bulwark.cubes(structure.site)) {
            if (cube.y() == 0) {
                best = Math.min(best, Math.hypot(originX + cube.x() + 0.5 - at.getX(),
                        originZ + cube.z() + 0.5 - at.getZ()));
            }
        }
        return best;
    }

    void collapse(Structure structure) {
        if (!structures.remove(structure)) {
            return;
        }
        for (Block block : structure.blocks) {
            world.spawnParticle(Particle.BLOCK, block.getLocation().add(0.5, 0.5, 0.5), 5,
                    0.3, 0.3, 0.3, block.getBlockData());
        }
        if (!structure.blocks.isEmpty()) {
            world.playSound(centerOf(structure), "minecraft:block.deepslate.break", 1.8f, 0.5f);
        }
        ledger.remove(structure.blocks);
    }

    /** その点から {@code radius} 以内に掛かっている地形を崩す。 */
    void collapseNear(Location at, double radius) {
        for (Structure structure : List.copyOf(structures)) {
            if (nearest(structure, at) <= radius + 0.5) {
                collapse(structure);
            }
        }
    }

    /** いまの地形をすべて崩し、中央から等しい距離に高台を4つせり上げる（遷都）。 */
    void relocate() {
        List.copyOf(structures).forEach(this::collapse);
        double start = random.nextDouble() * 90;
        for (int i = 0; i < RoyalField.Relocation.PLATFORMS; i++) {
            double[] at = RoyalField.Relocation.platform(i, start);
            structures.add(new Structure(new Bulwark.Site(Bulwark.Kind.PLATFORM,
                    (int) Math.round(at[0]), (int) Math.round(at[1]), true), 0));
        }
        countdown = PhantomArmy.fieldInterval(boss.phaseName());
    }

    /** 立っている地形があるか（投石の対象になるか）。 */
    boolean anyStanding() {
        return structures.stream().anyMatch(Structure::standing);
    }

    /**
     * 走ってくる馬の行く手をふさぐ城壁。
     *
     * @param ux 走る向き（単位ベクトル）
     */
    Structure wallAhead(double x, double z, double ux, double uz) {
        for (Structure structure : structures) {
            if (!structure.wall() || structure.layers < 2) {
                continue;
            }
            for (Bulwark.Cube cube : Bulwark.cubes(structure.site)) {
                double dx = originX + cube.x() + 0.5 - x;
                double dz = originZ + cube.z() + 0.5 - z;
                double along = dx * ux + dz * uz;
                if (cube.y() == 0 && along >= -0.5
                        && along <= PhantomArmy.Cavalry.HALF_LENGTH + 0.5
                        && Math.abs(-dx * uz + dz * ux)
                                <= PhantomArmy.Cavalry.HALF_WIDTH + 0.5) {
                    return structure;
                }
            }
        }
        return null;
    }

    /** その位置の、床からの地形の高さ。無ければ 0。 */
    int heightAt(double x, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        for (int y = Bulwark.WALL_HEIGHT; y > 0; y--) {
            if (ledger.placed(world.getBlockAt(bx, floorY + y - 1, bz))) {
                return y;
            }
        }
        return 0;
    }

    double floor() {
        return floorY;
    }

    /** 中心からの相対（x）。 */
    double relativeX(Location at) {
        return at.getX() - originX;
    }

    double relativeZ(Location at) {
        return at.getZ() - originZ;
    }

    /** 中心からの相対の位置を、床の上の位置にする。 */
    Location onFloor(double dx, double dz) {
        return new Location(world, originX + dx, floorY, originZ + dz);
    }

    /** 状況の要約（{@code /raid info}）。 */
    String describe() {
        long walls = structures.stream().filter(Structure::wall).count();
        return "城壁 " + walls + "・高台 " + (structures.size() - walls) + "・奪われた床 "
                + holds.size();
    }

    /** 片付ける。討伐・撤去・停止のいずれでも呼ぶ。 */
    void clear() {
        List.copyOf(holds.keySet()).forEach(this::release);
        List.copyOf(structures).forEach(this::collapse);
        burning.clear();
    }
}
