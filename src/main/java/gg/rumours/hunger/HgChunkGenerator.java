package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Biome;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;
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
    private SimplexOctaveGenerator tempN;
    private SimplexOctaveGenerator wetN;

    public enum Zone { PLAINS, FOREST, DESERT, BADLANDS, SNOWY }

    public HgChunkGenerator(long seed) { this.seed = seed; }

    private synchronized void init() {
        if (noise == null) {
            noise = new SimplexOctaveGenerator(new Random(seed), 4);
            noise.setScale(0.007);
            ridge = new SimplexOctaveGenerator(new Random(seed + 77), 3);
            ridge.setScale(0.015);
            tempN = new SimplexOctaveGenerator(new Random(seed + 11), 2);
            tempN.setScale(0.0035);
            wetN = new SimplexOctaveGenerator(new Random(seed + 23), 2);
            wetN.setScale(0.0035);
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

    public Zone zoneAt(int x, int z) {
        init();
        double d = Math.sqrt((double) x * x + (double) z * z);
        if (d < 110) return Zone.PLAINS;
        double t = tempN.noise(x, z, 0.5, 0.5, true), w = wetN.noise(x, z, 0.5, 0.5, true);
        if (t < -0.28) return Zone.SNOWY;
        if (t > 0.28) return w > 0 ? Zone.BADLANDS : Zone.DESERT;
        return w > 0.12 ? Zone.FOREST : Zone.PLAINS;
    }

    private static Biome biomeOf(Zone z) {
        return switch (z) {
            case FOREST -> Biome.FOREST;
            case DESERT -> Biome.DESERT;
            case BADLANDS -> Biome.BADLANDS;
            case SNOWY -> Biome.SNOWY_PLAINS;
            default -> Biome.PLAINS;
        };
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData data) {
        init();
        int min = data.getMinHeight();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = cx * 16 + x, wz = cz * 16 + z;
                int h = heightAt(noise, ridge, wx, wz);
                Zone zn = zoneAt(wx, wz);
                data.setBlock(x, min, z, Material.BEDROCK);
                data.setRegion(x, min + 1, z, x + 1, 0, z + 1, Material.DEEPSLATE);
                data.setRegion(x, 0, z, x + 1, h - 3, z + 1, Material.STONE);
                boolean beach = h <= 63;
                Material top, under;
                if (beach) { top = Material.SAND; under = Material.SAND; }
                else switch (zn) {
                    case DESERT -> { top = Material.SAND; under = Material.SANDSTONE; }
                    case BADLANDS -> {
                        top = Material.RED_SAND;
                        under = switch (Math.floorMod(h, 4)) { case 0 -> Material.TERRACOTTA; case 1 -> Material.ORANGE_TERRACOTTA; case 2 -> Material.YELLOW_TERRACOTTA; default -> Material.RED_TERRACOTTA; };
                    }
                    case SNOWY -> { top = Material.SNOW_BLOCK; under = Material.DIRT; }
                    default -> { top = Material.GRASS_BLOCK; under = Material.DIRT; }
                }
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

    private void box(ChunkData d, int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) d.setBlock(x, y, z, m);
    }

    /** Flat foundation + cleared air above, so structures never float or sink into hills. */
    private void pad(ChunkData d, int cx, int cz, int half, int h, Material floor, int clear) {
        for (int x = cx - half; x <= cx + half; x++) for (int z = cz - half; z <= cz + half; z++) {
            box(d, x, h - 8, z, x, h, z, Material.DIRT);
            d.setBlock(x, h, z, floor);
            box(d, x, h + 1, z, x, h + clear, z, Material.AIR);
        }
    }

    private void chest(ChunkData d, int x, int y, int z, Material marker, BlockFace face) {
        d.setBlock(x, y - 1, z, marker);
        BlockData bd = Bukkit.createBlockData(Material.CHEST);
        if (bd instanceof org.bukkit.block.data.Directional dr) dr.setFacing(face);
        d.setBlock(x, y, z, bd);
    }

    private void lavaLake(ChunkData d, Random r, int bx, int bz) {
        int px = 6 + r.nextInt(4), pz = 6 + r.nextInt(4), rad = 3 + r.nextInt(3);
        int hc = surface(bx + px, bz + pz);
        if (hc < 66) return;
        for (int x = px - rad - 2; x <= px + rad + 2; x++) for (int z = pz - rad - 2; z <= pz + rad + 2; z++) {
            double dd = Math.sqrt((x - px) * (x - px) + (z - pz) * (z - pz));
            if (dd <= rad) {
                box(d, x, hc - 6, z, x, hc - 1, z, Material.LAVA);
                box(d, x, hc, z, x, hc + 8, z, Material.AIR);
            } else if (dd <= rad + 1.6) {
                box(d, x, hc - 8, z, x, hc, z, r.nextInt(3) == 0 ? Material.MAGMA_BLOCK : Material.BLACKSTONE);
                box(d, x, hc + 1, z, x, hc + 8, z, Material.AIR);
            }
        }
    }

    private void ruin(ChunkData d, int x, int z, int h) {
        pad(d, x, z, 2, h, Material.MOSSY_STONE_BRICKS, 5);
        for (int dx = -2; dx <= 2; dx += 4) for (int dz = -2; dz <= 2; dz += 4) {
            box(d, x + dx, h + 1, z + dz, x + dx, h + 3, z + dz, Material.STONE_BRICKS);
            d.setBlock(x + dx, h + 4, z + dz, Material.STONE_BRICK_SLAB);
        }
        chest(d, x, h + 1, z, Material.MOSSY_STONE_BRICKS, BlockFace.SOUTH);
    }

    private void tower(ChunkData d, Random r, int x, int z, int h) {
        pad(d, x, z, 3, h, Material.COBBLESTONE, 16);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
            for (int y = 1; y <= 11; y++) {
                if (wall) d.setBlock(x + dx, h + y, z + dz, r.nextInt(4) == 0 ? Material.MOSSY_COBBLESTONE : Material.COBBLESTONE);
            }
            if (!wall) d.setBlock(x + dx, h + 6, z + dz, Material.POLISHED_ANDESITE);
            d.setBlock(x + dx, h + 12, z + dz, wall && (dx + dz) % 2 == 0 ? Material.COBBLESTONE_SLAB : Material.AIR);
        }
        box(d, x, h + 1, z + 2, x, h + 2, z + 2, Material.AIR);
        for (int y = 1; y <= 7; y++) {
            BlockData bd = Bukkit.createBlockData("minecraft:ladder[facing=east]");
            d.setBlock(x - 1, h + y, z, bd);
        }
        d.setBlock(x - 1, h + 6, z, Bukkit.createBlockData("minecraft:ladder[facing=east]"));
        // window slits
        d.setBlock(x + 2, h + 8, z, Material.AIR);
        d.setBlock(x - 2, h + 8, z + 1, Material.AIR);
        chest(d, x + 1, h + 7, z, Material.POLISHED_ANDESITE, BlockFace.WEST);
        d.setBlock(x, h + 7, z - 1, Material.TORCH);
    }

    private void temple(ChunkData d, int x, int z, int h) {
        pad(d, x, z, 4, h, Material.SANDSTONE, 6);
        for (int layer = 1; layer <= 4; layer++) {
            int half = 5 - layer;
            box(d, x - half, h + layer, z - half, x + half, h + layer, z + half, layer == 4 ? Material.CHISELED_SANDSTONE : layer % 2 == 0 ? Material.CUT_SANDSTONE : Material.SANDSTONE);
        }
        box(d, x - 1, h + 1, z - 1, x + 1, h + 2, z + 1, Material.AIR);
        box(d, x, h + 1, z + 2, x, h + 2, z + 4, Material.AIR);
        d.setBlock(x, h + 4, z, Material.CHISELED_SANDSTONE);
        chest(d, x, h + 1, z, Material.CHISELED_SANDSTONE, BlockFace.SOUTH);
        d.setBlock(x - 1, h + 1, z - 1, Material.TNT);
        d.setBlock(x + 1, h + 1, z - 1, Material.TORCH);
    }

    private void igloo(ChunkData d, int x, int z, int h) {
        pad(d, x, z, 4, h, Material.SNOW_BLOCK, 5);
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) for (int dy = 0; dy <= 4; dy++) {
            double dd = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dd <= 3.7 && dd > 2.6) d.setBlock(x + dx, h + dy, z + dz, dy == 0 ? Material.PACKED_ICE : Material.SNOW_BLOCK);
            else if (dd <= 2.6 && dy > 0) d.setBlock(x + dx, h + dy, z + dz, Material.AIR);
        }
        box(d, x, h + 1, z + 3, x, h + 2, z + 4, Material.AIR);
        d.setBlock(x, h + 3, z + 3, Material.AIR);
        d.setBlock(x, h + 3, z, Material.AIR);
        chest(d, x, h + 1, z, Material.PACKED_ICE, BlockFace.SOUTH);
        d.setBlock(x - 1, h + 1, z - 1, Material.BLUE_ICE);
    }

    private void camp(ChunkData d, int x, int z, int h) {
        pad(d, x, z, 3, h, Material.SPRUCE_PLANKS, 6);
        for (int dx = -2; dx <= 2; dx += 4) for (int dz = -2; dz <= 2; dz += 4) {
            box(d, x + dx, h + 1, z + dz, x + dx, h + 3, z + dz, Material.SPRUCE_FENCE);
        }
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) d.setBlock(x + dx, h + 4, z + dz, Material.SPRUCE_SLAB);
        d.setBlock(x, h + 1, z + 1, Material.CAMPFIRE);
        chest(d, x - 1, h + 1, z - 1, Material.SPRUCE_PLANKS, BlockFace.SOUTH);
        chest(d, x + 1, h + 1, z - 1, Material.SPRUCE_PLANKS, BlockFace.SOUTH);
        d.setBlock(x + 2, h + 1, z, Material.BARREL);
        d.setBlock(x - 2, h + 1, z + 1, Material.CRAFTING_TABLE);
    }

    private void portalRuin(ChunkData d, Random r, int x, int z, int h) {
        pad(d, x, z, 4, h, Material.NETHERRACK, 7);
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            int k = r.nextInt(6);
            d.setBlock(x + dx, h, z + dz, k == 0 ? Material.MAGMA_BLOCK : k == 1 ? Material.BLACKSTONE : k == 2 ? Material.CRIMSON_NYLIUM : Material.NETHERRACK);
        }
        // obsidian frame (2x3 inside), a couple of blocks missing
        for (int dx = -2; dx <= 1; dx++) for (int y = 0; y <= 4; y++) {
            boolean edge = dx == -2 || dx == 1 || y == 0 || y == 4;
            boolean corner = (dx == -2 || dx == 1) && (y == 0 || y == 4);
            if (edge && !corner && r.nextInt(7) != 0) d.setBlock(x + dx, h + y, z, Material.OBSIDIAN);
        }
        d.setBlock(x - 1, h + 1, z + 1, Material.FIRE);
        chest(d, x, h + 1, z + 3, Material.GILDED_BLACKSTONE, BlockFace.NORTH);
        d.setBlock(x + 3, h + 1, z + 3, Material.GOLD_BLOCK);
    }

    private void structure(ChunkData d, Random r, Zone zn, int bx, int bz) {
        int x = 4 + r.nextInt(8), z = 4 + r.nextInt(8);
        int h = surface(bx + x, bz + z);
        if (h < 64) return;
        int k = r.nextInt(100);
        switch (zn) {
            case DESERT, BADLANDS -> { if (k < 40) temple(d, x, z, h); else if (k < 65) portalRuin(d, r, x, z, h); else if (k < 85) tower(d, r, x, z, h); else ruin(d, x, z, h); }
            case SNOWY -> { if (k < 50) igloo(d, x, z, h); else if (k < 72) tower(d, r, x, z, h); else if (k < 87) portalRuin(d, r, x, z, h); else ruin(d, x, z, h); }
            default -> { if (k < 35) camp(d, x, z, h); else if (k < 62) tower(d, r, x, z, h); else if (k < 85) ruin(d, x, z, h); else portalRuin(d, r, x, z, h); }
        }
    }

    /** Everything inside one chunk (no cross-chunk structures): biome plants, trees, lava lakes, custom loot structures. */
    private void decorate(ChunkData data, Random r, int cx, int cz) {
        int bx = cx * 16, bz = cz * 16;
        double dist = Math.sqrt((double) (bx + 8) * (bx + 8) + (double) (bz + 8) * (bz + 8));
        Zone zn = zoneAt(bx + 8, bz + 8);
        boolean lush = zn == Zone.PLAINS || zn == Zone.FOREST;
        if (lush) {
            for (int i = 0; i < 26; i++) {
                int x = r.nextInt(16), z = r.nextInt(16);
                int h = surface(bx + x, bz + z);
                if (h < 64 || dist < 20) continue;
                int k = r.nextInt(12);
                Material m = k < 7 ? Material.SHORT_GRASS : k < 9 ? Material.DANDELION : k < 10 ? Material.POPPY : k < 11 ? Material.CORNFLOWER : Material.FERN;
                data.setBlock(x, h + 1, z, m);
            }
        }
        if (dist <= 50) return;
        // lava lakes (fire + portal fuel) and loot structures
        if (dist > 70 && r.nextInt(11) == 0) { lavaLake(data, r, bx, bz); return; }
        if (dist > 60 && r.nextInt(19) == 0) { structure(data, r, zn, bx, bz); return; }
        int trees = switch (zn) { case FOREST -> 9 + r.nextInt(6); case PLAINS -> r.nextInt(4); case SNOWY -> 2 + r.nextInt(4); default -> 0; };
        for (int i = 0; i < trees; i++) {
            int x = 3 + r.nextInt(10), z = 3 + r.nextInt(10);
            int h = surface(bx + x, bz + z);
            if (h < 64) continue;
            if (zn == Zone.SNOWY) {
                int th = 6 + r.nextInt(3);
                box(data, x, h + 1, z, x, h + th, z, Material.SPRUCE_LOG);
                BlockData leaf = leaves(Material.SPRUCE_LEAVES);
                for (int dy = 2; dy <= th + 1; dy++) {
                    int rad = Math.max(0, (th + 1 - dy) / 2 + (dy % 2 == 0 ? 1 : 0));
                    if (dy == th + 1) rad = 0;
                    for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
                        if ((dx != 0 || dz != 0 || dy > th) && Math.abs(dx) + Math.abs(dz) <= rad + 1) data.setBlock(x + dx, h + dy, z + dz, leaf);
                    }
                }
                continue;
            }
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
        if (zn == Zone.DESERT || zn == Zone.BADLANDS) {
            for (int i = 0; i < 5; i++) {
                int x = r.nextInt(16), z = r.nextInt(16);
                int h = surface(bx + x, bz + z);
                if (h < 64) continue;
                if (r.nextInt(3) == 0) box(data, x, h + 1, z, x, h + 1 + r.nextInt(3), z, Material.CACTUS);
                else data.setBlock(x, h + 1, z, Material.DEAD_BUSH);
            }
        }
        if (r.nextInt(5) == 0) {
            int x = 3 + r.nextInt(10), z = 3 + r.nextInt(10);
            int h = surface(bx + x, bz + z);
            if (h >= 64) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 1; dy <= (dx == 0 && dz == 0 ? 3 : 2); dy++)
                    data.setBlock(x + dx, h + dy, z + dz, r.nextInt(3) == 0 ? Material.MOSSY_COBBLESTONE : Material.COBBLESTONE);
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return new BiomeProvider() {
            @Override public Biome getBiome(WorldInfo w, int x, int y, int z) { return biomeOf(zoneAt(x, z)); }
            @Override public List<Biome> getBiomes(WorldInfo w) { return List.of(Biome.PLAINS, Biome.FOREST, Biome.DESERT, Biome.BADLANDS, Biome.SNOWY_PLAINS); }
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
}
