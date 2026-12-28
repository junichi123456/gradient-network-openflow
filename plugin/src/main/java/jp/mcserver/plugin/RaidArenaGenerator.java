package jp.mcserver.plugin;

import java.util.List;
import java.util.Random;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

/**
 * 会場を自前で作る（§12.1）。配布ワールドが置かれていないときに使う。
 *
 * <p>寸法は {@link RaidArena} の表のとおりで、配布ワールドと同じである。外側は何も無い空間になる。
 */
final class RaidArenaGenerator extends ChunkGenerator {

    /** 外側の床に置く火の割合。 */
    private static final double FIRE_SHARE = 0.45;

    @Override
    public void generateNoise(WorldInfo world, Random random, int chunkX, int chunkZ,
                              ChunkData chunk) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                double radius = Math.hypot(chunkX * 16 + x, chunkZ * 16 + z);
                if (radius >= RaidArena.WALL_RADIUS + 2) {
                    continue;
                }
                boolean wall = radius >= RaidArena.WALL_RADIUS;
                chunk.setBlock(x, -1, z, Material.BEDROCK);
                chunk.setBlock(x, 0, z, floor(radius, random));
                chunk.setBlock(x, RaidArena.CEILING_Y, z, Material.BARRIER);
                if (wall) {
                    chunk.setRegion(x, RaidArena.FLOOR_Y, z, x + 1, RaidArena.CEILING_Y + 2, z + 1,
                            Material.BARRIER);
                } else if (radius >= RaidArena.FIRE_RADIUS && random.nextDouble() < FIRE_SHARE) {
                    chunk.setBlock(x, RaidArena.FLOOR_Y, z, Material.FIRE);
                }
            }
        }
    }

    private static Material floor(double radius, Random random) {
        if (radius >= 30) {
            return Material.RED_NETHER_BRICKS;
        }
        double pick = random.nextDouble();
        return pick < 0.55 ? Material.ANDESITE
                : pick < 0.85 ? Material.COBBLESTONE : Material.POLISHED_ANDESITE;
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo world) {
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo info, int x, int y, int z) {
                return Biome.THE_VOID;
            }

            @Override
            public List<Biome> getBiomes(WorldInfo info) {
                return List.of(Biome.THE_VOID);
            }
        };
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return RaidArena.center(world);
    }

    @Override
    public boolean canSpawn(World world, int x, int z) {
        return true;
    }
}
