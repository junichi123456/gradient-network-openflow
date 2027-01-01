package jp.mcserver.plugin.arena;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import jp.mcserver.core.arena.Plat;
import jp.mcserver.core.arena.Stage;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 闘技場の次元。何も無い夜空に、対戦1組につき1つの舞台を離して置く。
 *
 * <p>舞台の中央の床の上が、対戦の座標の原点になる。x は右、y は上、z はカメラのある手前で、
 * 1単位が1ブロックにあたる。
 */
final class FightWorld {

    static final String NAME = "fallen_arena";

    /** 舞台どうしの間隔。隣の対戦が見えず、音も届かない距離にする。 */
    private static final int SPACING = 640;
    private static final int FLOOR_Y = 120;
    /** 操作している人の体を隠す場所。カメラより手前なので、だれの画面にも映らない。 */
    private static final int BOX_Z = 46;
    private static final int DEPTH = 3;

    private final Plugin plugin;
    private final BitSet used = new BitSet();
    private final Set<Integer> built = new HashSet<>();
    private World world;

    FightWorld(Plugin plugin) {
        this.plugin = plugin;
    }

    static boolean is(World world) {
        return world != null && world.getName().equals(NAME);
    }

    /** 前に作ってあれば読み込む。中でログアウトした人が、別の次元へ落ちないようにする。 */
    void preload() {
        Path root = plugin.getServer().getWorldContainer().toPath();
        String level = plugin.getServer().getWorlds().get(0).getName();
        if (Files.isRegularFile(root.resolve(NAME).resolve("level.dat"))
                || Files.isDirectory(root.resolve(level).resolve("dimensions")
                        .resolve("minecraft").resolve(NAME))) {
            open();
        }
    }

    World open() {
        if (world != null) {
            return world;
        }
        world = plugin.getServer().createWorld(new WorldCreator(NAME)
                .generator(new Empty()).generateStructures(false));
        if (world == null) {
            return null;
        }
        world.setDifficulty(Difficulty.EASY);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.LOCATOR_BAR, false); // ほかの人の方角の帯が％に重なる
        world.setTime(13100); // 暮れきる前の空。列柱の影が見える明るさ
        world.setStorm(false);
        // 中身は毎回置き直すので、保存しない
        world.setAutoSave(false);
        return world;
    }

    /** 空いている舞台を1つ取る。 */
    Slot take() {
        int index = used.nextClearBit(0);
        used.set(index);
        Slot slot = new Slot(index);
        if (built.add(index)) {
            slot.build();
        }
        return slot;
    }

    /** 舞台1つ。 */
    final class Slot {
        private final int index;
        private final int centerX;
        private final Deque<Entity> platforms = new ArrayDeque<>();

        private Slot(int index) {
            this.index = index;
            this.centerX = index * SPACING;
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 4; z++) {
                    world.addPluginChunkTicket((centerX >> 4) + x, z, plugin);
                }
            }
        }

        /** 対戦の座標の原点。 */
        Location origin() {
            return new Location(world, centerX + .5, FLOOR_Y, .5);
        }

        /** 操作する人の体を置く場所。 */
        Location box(int seat) {
            return new Location(world, centerX - 1.5 + seat * 4, FLOOR_Y + 1, BOX_Z + .5, 180, 0);
        }

        void raise() {
            for (Plat plat : Stage.PLATS) {
                platform(plat, .18f, 2.4f, 0, Material.GILDED_BLACKSTONE);
                platform(plat, .34f, 1.9f, -.18f, Material.POLISHED_BLACKSTONE);
            }
        }

        private void platform(Plat plat, float thick, float deep, float below, Material material) {
            float wide = (float) plat.w * 2 - (below < 0 ? .3f : 0);
            platforms.add(world.spawn(origin(), BlockDisplay.class, e -> {
                e.setBlock(material.createBlockData());
                e.setPersistent(false);
                e.setViewRange(4);
                e.setBrightness(new Display.Brightness(13, 13));
                e.setTransformation(new Transformation(
                        new Vector3f((float) plat.x - wide / 2, (float) plat.y - thick + below,
                                -deep / 2),
                        new Quaternionf(), new Vector3f(wide, thick, deep), new Quaternionf()));
            }));
        }

        void release() {
            platforms.forEach(Entity::remove);
            platforms.clear();
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 4; z++) {
                    world.removePluginChunkTicket((centerX >> 4) + x, z, plugin);
                }
            }
            used.clear(index);
        }

        private void set(int x, int y, int z, Material material) {
            set(x, y, z, material.createBlockData());
        }

        private void set(int x, int y, int z, BlockData data) {
            world.getBlockAt(centerX + x, FLOOR_Y + y, z).setBlockData(data, false);
        }

        /** 本舞台と背景を置く。 */
        private void build() {
            int half = (int) (Stage.HALF - .5);
            for (int x = -half; x <= half; x++) {
                for (int z = -DEPTH; z <= DEPTH; z++) {
                    boolean rim = Math.abs(x) == half || Math.abs(z) == DEPTH;
                    set(x, -1, z, rim ? Material.POLISHED_BLACKSTONE_BRICKS
                            : (x + z & 1) == 0 ? Material.POLISHED_DEEPSLATE
                            : Material.DEEPSLATE_TILES);
                    set(x, -2, z, rim ? Material.GILDED_BLACKSTONE : Material.BLACKSTONE);
                }
            }
            // 下は逆さの山。両端は元のゲームの厚みで終わり、潜り込める
            for (int y = 3; y <= 11; y++) {
                int reach = half - 2 - (y - 3);
                int deep = Math.max(1, DEPTH - (y - 2) / 3);
                for (int x = -reach; x <= reach; x++) {
                    for (int z = -deep; z <= deep; z++) {
                        set(x, -y, z, y % 4 == 0 && Math.abs(x) == reach
                                ? Material.CRYING_OBSIDIAN
                                : (x * 7 + y * 3 + z * 5 & 7) < 3 ? Material.BASALT
                                : Material.BLACKSTONE);
                    }
                }
            }
            background(new Random(7));
            for (int x = -half; x <= half; x += 4) {
                set(x, 9, 4, Material.LIGHT);
                set(x, 2, 5, Material.LIGHT);
            }
            for (int seat = 0; seat < 2; seat++) {
                int x = -2 + seat * 4;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        for (int y = 0; y <= 3; y++) {
                            set(x + dx, y, BOX_Z + dz, dx == 0 && dz == 0 && y % 3 != 0
                                    ? Material.AIR : Material.BARRIER);
                        }
                    }
                }
            }
        }

        /** 奥に崩れた列柱と浮き島。対戦の面からは離し、暗めにして体より目立たせない。 */
        private void background(Random random) {
            for (int n = -3; n <= 3; n++) {
                int x = n * 9 + random.nextInt(3) - 1;
                int z = -22 - random.nextInt(5) - Math.abs(n) * 2;
                int base = -9 - random.nextInt(4);
                int top = n % 2 == 0 ? 12 + random.nextInt(6) : 2 + random.nextInt(7);
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        for (int y = 0; y < 5 - Math.max(Math.abs(dx), Math.abs(dz)); y++) {
                            set(x + dx, base - y, z + dz, random.nextInt(4) == 0
                                    ? Material.COBBLED_DEEPSLATE : Material.DEEPSLATE);
                        }
                    }
                }
                for (int y = base + 1; y <= top; y++) {
                    for (int dx = 0; dx <= 1; dx++) {
                        for (int dz = 0; dz <= 1; dz++) {
                            if (y > top - 2 && random.nextInt(3) == 0) {
                                continue;
                            }
                            set(x + dx, y, z + dz, y == base + 1 ? Material.CHISELED_DEEPSLATE
                                    : random.nextInt(5) == 0 ? Material.CRACKED_DEEPSLATE_BRICKS
                                    : Material.DEEPSLATE_BRICKS);
                        }
                    }
                }
                set(x + 2, base + 1, z + 2, Material.SOUL_LANTERN);
                set(x - 1, base + 1, z + 2, Material.SOUL_LANTERN);
            }
        }
    }

    /** 何も生成しない。 */
    private static final class Empty extends ChunkGenerator {
        @Override
        public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
            return new BiomeProvider() {
                @Override
                public Biome getBiome(WorldInfo world, int x, int y, int z) {
                    return Biome.THE_VOID;
                }

                @Override
                public java.util.List<Biome> getBiomes(WorldInfo world) {
                    return java.util.List.of(Biome.THE_VOID);
                }
            };
        }

        @Override
        public Location getFixedSpawnLocation(World world, Random random) {
            return new Location(world, .5, FLOOR_Y, .5);
        }
    }
}
