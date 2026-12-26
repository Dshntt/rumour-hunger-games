package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.Material;
import org.bukkit.TreeType;
import org.bukkit.World;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexOctaveGenerator;

import java.util.List;
import java.util.Random;

/** Terrain for generated Hunger Games maps: rolling hills, lakes, ores, trees, ruins with chests, flat centre at y=70. */
public class HgChunkGenerator extends ChunkGenerator {
    public static final int CENTER_Y = 70;
    private final long seed;
    private SimplexOctaveGenerator noise;
    private SimplexOctaveGenerator ridge;

    public HgChunkGenerator(long seed) { this.seed = seed; }

    private synchronized void init() {
        if (noise == null) {
            noise = new SimplexOctaveGenerator(new Random(seed), 4);
            noise.setScale(0.007);
            ridge = new SimplexOctaveGenerator(new Random(seed + 77), 3);
            ridge.setScale(0.015);
        }
    }

    public static int heightAt(SimplexOctaveGenerator n, SimplexOctaveGenerator r, int x, int z) {
        double base = 66 + n.noise(x, z, 0.5, 0.5, true) * 17;
        double hills = Math.max(0, r.noise(x, z, 0.5, 0.5, true)) * 14;
        double h = base + hills;
        double d = Math.sqrt((double) x * x + (double) z * z);
        if (d < 46) {
            double t = d <= 32 ? 1.0 : 1.0 - (d - 32) / 14.0;
            t = t * t * (3 - 2 * t);
            h = h + (CENTER_Y - h) * t;
        }
        return (int) Math.round(h);
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData data) {
        init();
        int min = data.getMinHeight();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = cx * 16 + x, wz = cz * 16 + z;
                int h = heightAt(noise, ridge, wx, wz);
                data.setBlock(x, min, z, Material.BEDROCK);
                data.setRegion(x, min + 1, z, x + 1, 0, z + 1, Material.DEEPSLATE);
                data.setRegion(x, 0, z, x + 1, h - 3, z + 1, Material.STONE);
                boolean beach = h <= 63;
                Material top = beach ? Material.SAND : Material.GRASS_BLOCK;
                Material under = beach ? Material.SAND : Material.DIRT;
                data.setRegion(x, h - 3, z, x + 1, h, z + 1, under);
                data.setBlock(x, h, z, top);
                if (h < 62) data.setRegion(x, h + 1, z, x + 1, 63, z + 1, Material.WATER);
            }
        }
        decorate(data, random, cx, cz);
        // ores
        placeOre(data, random, Material.COAL_ORE, 20, 8, 5, 90);
        placeOre(data, random, Material.IRON_ORE, 14, 6, -20, 60);
        placeOre(data, random, Material.GOLD_ORE, 5, 5, -40, 30);
        placeOre(data, random, Material.REDSTONE_ORE, 6, 5, -50, 15);
        placeOre(data, random, Material.DIAMOND_ORE, 3, 4, -58, 12);
        placeOre(data, random, Material.LAPIS_ORE, 3, 4, -40, 20);
    }

    private BlockData leaves(Material m) {
        BlockData bd = Bukkit.createBlockData(m);
        if (bd instanceof Leaves lv) lv.setPersistent(true);
        return bd;
    }

    private int surface(int wx, int wz) { return heightAt(noise, ridge, wx, wz); }

    /** Everything inside one chunk (no cross-chunk structures): flowers, trees, boulders, small ruins with chests. */
    private void decorate(ChunkData data, Random r, int cx, int cz) {
        int bx = cx * 16, bz = cz * 16;
        double dist = Math.sqrt((double) (bx + 8) * (bx + 8) + (double) (bz + 8) * (bz + 8));
        // grass tufts and flowers
        for (int i = 0; i < 26; i++) {
            int x = r.nextInt(16), z = r.nextInt(16);
            int h = surface(bx + x, bz + z);
            if (h < 64 || dist < 20) continue;
            int k = r.nextInt(12);
            Material m = k < 7 ? Material.SHORT_GRASS : k < 9 ? Material.DANDELION : k < 10 ? Material.POPPY : k < 11 ? Material.CORNFLOWER : Material.FERN;
            data.setBlock(x, h + 1, z, m);
        }
        if (dist > 50) {
            // trees
            int trees = 3 + r.nextInt(5);
            for (int i = 0; i < trees; i++) {
                int x = 3 + r.nextInt(10), z = 3 + r.nextInt(10);
                int h = surface(bx + x, bz + z);
                if (h < 64) continue;
                boolean birch = r.nextInt(4) == 0;
                Material log = birch ? Material.BIRCH_LOG : Material.OAK_LOG;
                BlockData leaf = leaves(birch ? Material.BIRCH_LEAVES : Material.OAK_LEAVES);
                int th = 4 + r.nextInt(3);
                for (int y = 1; y <= th; y++) data.setBlock(x, h + y, z, log);
                for (int dy = th - 2; dy <= th + 1; dy++) {
                    int rad = dy >= th ? 1 : 2;
                    for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
                        if (Math.abs(dx) == rad && Math.abs(dz) == rad && (rad == 2 || dy > th) && r.nextBoolean()) continue;
                        if (dx == 0 && dz == 0 && dy <= th) continue;
                        data.setBlock(x + dx, h + dy, z + dz, leaf);
                    }
                }
            }
            // mossy boulders
            if (r.nextInt(4) == 0) {
                int x = 3 + r.nextInt(10), z = 3 + r.nextInt(10);
                int h = surface(bx + x, bz + z);
                if (h >= 64) {
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 1; dy <= (dx == 0 && dz == 0 ? 3 : 2); dy++)
                        data.setBlock(x + dx, h + dy, z + dz, r.nextInt(3) == 0 ? Material.MOSSY_COBBLESTONE : Material.COBBLESTONE);
                }
            }
            // small ruins with a chest (loot is filled when it is first opened)
            if (dist > 75 && r.nextInt(7) == 0) {
                int x = 5 + r.nextInt(5), z = 5 + r.nextInt(5);
                int h = surface(bx + x, bz + z);
                if (h >= 64) {
                    for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                        data.setBlock(x + dx, h, z + dz, Material.MOSSY_STONE_BRICKS);
                        for (int dy = 1; dy <= 4; dy++) data.setBlock(x + dx, h + dy, z + dz, Material.AIR);
                    }
                    for (int dx = -2; dx <= 2; dx += 4) for (int dz = -2; dz <= 2; dz += 4) {
                        for (int dy = 1; dy <= 3; dy++) data.setBlock(x + dx, h + dy, z + dz, Material.STONE_BRICKS);
                        data.setBlock(x + dx, h + 4, z + dz, Material.STONE_BRICK_SLAB);
                    }
                    data.setBlock(x, h + 1, z, Material.CHEST);
                }
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return new BiomeProvider() {
            @Override public Biome getBiome(WorldInfo w, int x, int y, int z) { return Biome.PLAINS; }
            @Override public List<Biome> getBiomes(WorldInfo w) { return List.of(Biome.PLAINS); }
        };
    }

    private void placeOre(ChunkData data, Random r, Material m, int veins, int size, int minY, int maxY) {
        for (int v = 0; v < veins; v++) {
            int x = r.nextInt(16), z = r.nextInt(16), y = minY + r.nextInt(maxY - minY + 1);
            for (int i = 0; i < size; i++) {
                int px = x + r.nextInt(3) - 1, py = y + r.nextInt(3) - 1, pz = z + r.nextInt(3) - 1;
                if (px < 0 || px > 15 || pz < 0 || pz > 15 || py < data.getMinHeight() + 1 || py > data.getMaxHeight() - 1) continue;
                Material cur = data.getType(px, py, pz);
                if (cur == Material.STONE || cur == Material.DEEPSLATE) data.setBlock(px, py, pz, m);
            }
        }
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) { return new Location(null, 0.5, CENTER_Y + 1, 0.5); }


    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) { return List.of(new Decorator()); }

    /** Trees, flowers and small ruins with chests. */
    static class Decorator extends BlockPopulator {
        @Override
        public void populate(WorldInfo info, Random random, int chunkX, int chunkZ, LimitedRegion region) {
            int bx = chunkX << 4, bz = chunkZ << 4;
            for (int i = 0; i < 4 + random.nextInt(4); i++) {
                int x = bx + 2 + random.nextInt(12), z = bz + 2 + random.nextInt(12);
                if (Math.sqrt((double) x * x + (double) z * z) < 52) continue;
                int y = region.getHighestBlockYAt(x, z);
                if (region.getType(x, y, z) != Material.GRASS_BLOCK) continue;
                region.generateTree(new Location(null, x, y + 1, z), random, random.nextInt(4) == 0 ? TreeType.BIRCH : TreeType.TREE);
            }
            for (int i = 0; i < 14; i++) {
                int x = bx + random.nextInt(16), z = bz + random.nextInt(16);
                int y = region.getHighestBlockYAt(x, z);
                if (region.getType(x, y, z) != Material.GRASS_BLOCK || region.getType(x, y + 1, z) != Material.AIR) continue;
                int r = random.nextInt(10);
                Material m = r < 6 ? Material.SHORT_GRASS : r < 8 ? Material.DANDELION : r < 9 ? Material.POPPY : Material.FERN;
                region.setType(x, y + 1, z, m);
            }
            if (random.nextInt(12) == 0) {
                int x = bx + 5 + random.nextInt(6), z = bz + 5 + random.nextInt(6);
                if (Math.sqrt((double) x * x + (double) z * z) < 70) return;
                int y = region.getHighestBlockYAt(x, z);
                if (region.getType(x, y, z) != Material.GRASS_BLOCK) return;
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        for (int dy = -3; dy <= 0; dy++) region.setType(x + dx, y + dy, z + dz, Material.MOSSY_COBBLESTONE);
                        for (int dy = 1; dy <= 5; dy++) region.setType(x + dx, y + dy, z + dz, Material.AIR);
                    }
                }
                for (int dx = -2; dx <= 2; dx += 4) {
                    for (int dz = -2; dz <= 2; dz += 4) {
                        for (int dy = 1; dy <= 3; dy++) region.setType(x + dx, y + dy, z + dz, Material.STONE_BRICKS);
                        region.setType(x + dx, y + 4, z + dz, Material.STONE_BRICK_SLAB);
                    }
                }
                region.setType(x, y + 1, z, Material.CHEST);
            }
        }
    }
}
