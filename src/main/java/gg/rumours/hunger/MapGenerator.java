package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Generates a complete Hunger Games arena world: terrain, cornucopia with chests, 24 spawn pads. */
public class MapGenerator {
    private final HungerPlugin plugin;
    private boolean busy;

    public MapGenerator(HungerPlugin plugin) { this.plugin = plugin; }

    public void generate(Player admin, String name) {
        if (busy) { Util.send(admin, "A map is already being generated."); return; }
        String wname = "hgmap_" + name.toLowerCase();
        if (Bukkit.getWorld(wname) != null || WorldUtil.folderOf(wname) != null) {
            Util.send(admin, "A world called " + wname + " already exists. Pick another name.");
            return;
        }
        busy = true;
        final int RADIUS_CHUNKS = Math.max(8, plugin.getConfig().getInt("map.radius-chunks", 48));
        long seed = System.nanoTime();
        String gen = plugin.getConfig().getString("map.generator", "custom");
        WorldCreator wc = new WorldCreator(wname).seed(seed).environment(World.Environment.NORMAL);
        if (gen.equalsIgnoreCase("custom")) wc.generator(new HgChunkGenerator(seed)).generateStructures(false);
        else if (gen.equalsIgnoreCase("vanilla")) wc.generateStructures(true);
        else wc.generator(gen).generateStructures(true);
        World w = wc.createWorld();
        if (w == null) { busy = false; Util.send(admin, "Could not create the world."); return; }
        w.setDifficulty(Difficulty.PEACEFUL);
        w.setTime(6000);
        w.getWorldBorder().setCenter(0, 0);
        w.getWorldBorder().setSize(RADIUS_CHUNKS * 32 + 64);

        List<int[]> coords = new ArrayList<>();
        for (int r = 0; r <= RADIUS_CHUNKS; r++) {
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == r) coords.add(new int[]{x, z});
                }
            }
        }
        int total = coords.size();
        AtomicInteger started = new AtomicInteger(), done = new AtomicInteger();
        Util.send(admin, "Generating map &e" + name + "&7 (" + total + " chunks). This takes a few minutes, the server may lag a little.");
        new BukkitRunnable() {
            int lastPct = 0;
            @Override public void run() {
                while (started.get() - done.get() < 12 && started.get() < total) {
                    int[] c = coords.get(started.getAndIncrement());
                    w.getChunkAtAsync(c[0], c[1]).thenAccept(ch -> done.incrementAndGet());
                }
                int pct = done.get() * 100 / total;
                if (pct >= lastPct + 20) {
                    lastPct = pct;
                    if (admin.isOnline()) Util.send(admin, "Map generation " + pct + "%");
                }
                if (done.get() >= total) {
                    cancel();
                    try {
                        build(w, admin, name);
                    } catch (Exception ex) {
                        plugin.getLogger().warning("Map build failed: " + ex);
                        if (admin.isOnline()) Util.send(admin, "&cMap build failed: " + ex);
                    }
                    busy = false;
                }
            }
        }.runTaskTimer(plugin, 5L, 5L);
    }

    private Block at(World w, int x, int y, int z) { return w.getBlockAt(x, y, z); }

    private void build(World w, Player admin, String name) {
        int y = HgChunkGenerator.CENTER_Y;
        if (!plugin.getConfig().getString("map.generator", "custom").equalsIgnoreCase("custom")) {
            // vanilla / Terra / TerraformGenerator terrain: flatten the middle so the cornucopia and pads fit
            y = Math.max(66, w.getHighestBlockYAt(0, 0, org.bukkit.HeightMap.WORLD_SURFACE));
            for (int x = -34; x <= 34; x++) {
                for (int z = -34; z <= 34; z++) {
                    if (x * x + z * z > 34 * 34) continue;
                    for (int h = y - 8; h < y; h++) {
                        Block b = at(w, x, h, z);
                        if (!b.getType().isSolid()) b.setType(Material.DIRT);
                    }
                    for (int h = y; h <= y + 16; h++) at(w, x, h, z).setType(Material.AIR);
                }
            }
        }
        // cornucopia platform: round, quartz rim, gold centre
        for (int x = -11; x <= 11; x++) {
            for (int z = -11; z <= 11; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > 11) continue;
                for (int h = 1; h <= 14; h++) at(w, x, y + h, z).setType(Material.AIR);
                Material m = d > 9.5 ? Material.QUARTZ_BLOCK : d > 7 ? Material.POLISHED_ANDESITE : d > 2.5 ? Material.SMOOTH_STONE : Material.GOLD_BLOCK;
                at(w, x, y, z).setType(m);
            }
        }
        // four pillars with lanterns
        int[][] pil = {{8, 0}, {-8, 0}, {0, 8}, {0, -8}};
        for (int[] p : pil) {
            for (int h = 1; h <= 6; h++) at(w, p[0], y + h, p[1]).setType(Material.QUARTZ_PILLAR);
            at(w, p[0], y + 7, p[1]).setType(Material.SEA_LANTERN);
        }
        // loot chests: 4 inner, 8 outer
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + Math.PI / 4;
            at(w, (int) Math.round(Math.cos(a) * 3.5), y + 1, (int) Math.round(Math.sin(a) * 3.5)).setType(Material.CHEST);
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            at(w, (int) Math.round(Math.cos(a) * 6), y + 1, (int) Math.round(Math.sin(a) * 6)).setType(Material.CHEST);
        }
        // spawn pads
        Arena ar = plugin.arenas().create(name, w.getName());
        ar.spawns.clear();
        int pads = 24;
        for (int i = 0; i < pads; i++) {
            double a = i * 2 * Math.PI / pads;
            int cx = (int) Math.round(Math.cos(a) * 27), cz = (int) Math.round(Math.sin(a) * 27);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    at(w, cx + dx, y, cz + dz).setType(Material.CHISELED_STONE_BRICKS);
                    for (int h = 1; h <= 4; h++) at(w, cx + dx, y + h, cz + dz).setType(Material.AIR);
                }
            }
            at(w, cx + 1, y + 1, cz + 1).setType(Material.LANTERN);
            double dx = -cx, dz = -cz;
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            ar.spawns.add(new double[]{cx + 0.5, y + 1, cz + 0.5, yaw, 0});
        }
        ar.cornucopia = new double[]{0.5, y + 1, 0.5, 0, 0};
        plugin.arenas().save();
        w.setSpawnLocation(0, y + 1, 0);
        w.save();
        if (admin.isOnline()) {
            admin.teleport(new Location(w, 0.5, y + 1, 0.5));
            Util.send(admin, "&aMap &e" + name + " &ais ready: 24 spawn pads, cornucopia with 12 chests. Use /hg start " + name + " to test it.");
        }
    }
}
