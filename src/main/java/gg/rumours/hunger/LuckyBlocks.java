package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Yellow glazed terracotta blocks scattered over the map. Breaking one is a gamble. */
public class LuckyBlocks implements Listener {
    private static final Material MAT = Material.YELLOW_GLAZED_TERRACOTTA;
    private final HungerPlugin plugin;
    private final Random rnd = new Random();

    public LuckyBlocks(HungerPlugin plugin) {
        this.plugin = plugin;
        new BukkitRunnable() {
            @Override public void run() { sparkle(); }
        }.runTaskTimer(plugin, 40L, 20L);
    }

    public void place(Game g) {
        g.lucky.clear();
        World w = g.world;
        int count = plugin.getConfig().getInt("lucky-blocks.count", 25);
        if (count <= 0 || w == null) return;
        WorldBorder wb = w.getWorldBorder();
        double half = wb.getSize() / 2.0 * 0.85;
        Location c = wb.getCenter();
        int tries = 0;
        while (g.lucky.size() < count && tries++ < count * 6) {
            int x = (int) (c.getX() + (rnd.nextDouble() * 2 - 1) * half);
            int z = (int) (c.getZ() + (rnd.nextDouble() * 2 - 1) * half);
            int y = w.getHighestBlockYAt(x, z);
            Block ground = w.getBlockAt(x, y, z);
            if (ground.isLiquid() || ground.getType().isAir()) continue;
            Block b = w.getBlockAt(x, y + 1, z);
            if (!b.getType().isAir()) continue;
            b.setType(MAT);
            g.lucky.add(Game.key(b));
        }
    }

    private void sparkle() {
        for (Game g : plugin.games().all()) {
            if (g.world == null || !g.active() || g.lucky.isEmpty()) continue;
            for (UUID id : g.alive) {
                Player p = Bukkit.getPlayer(id);
                if (p == null) continue;
                for (String k : g.lucky) {
                    String[] s = k.split(",");
                    double x = Integer.parseInt(s[0]) + 0.5, y = Integer.parseInt(s[1]) + 1.3, z = Integer.parseInt(s[2]) + 0.5;
                    double dx = x - p.getLocation().getX(), dz = z - p.getLocation().getZ();
                    if (dx * dx + dz * dz > 24 * 24) continue;
                    p.spawnParticle(Particle.HAPPY_VILLAGER, x, y, z, 2, 0.25, 0.2, 0.25, 0);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        Game g = plugin.games().byWorld(b.getWorld());
        if (g == null || !g.lucky.remove(Game.key(b))) return;
        e.setDropItems(false);
        e.setExpToDrop(0);
        roll(g, e.getPlayer(), b.getLocation().add(0.5, 0.5, 0.5));
    }

    private void drop(Location l, ItemStack it) { l.getWorld().dropItemNaturally(l, it); }

    private void roll(Game g, Player p, Location l) {
        World w = l.getWorld();
        w.spawnParticle(Particle.FIREWORK, l, 40, 0.4, 0.4, 0.4, 0.15);
        w.playSound(l, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.8f);
        int r = rnd.nextInt(100);
        String msg;
        if (r < 28) {
            Inventory tmp = Bukkit.createInventory(null, 27);
            plugin.loot().fill(tmp, "center");
            for (ItemStack it : tmp.getContents()) if (it != null) drop(l, it);
            msg = "&aLoot pile!";
        } else if (r < 40) {
            List<String> ids = plugin.legend().ids();
            String id = ids.get(rnd.nextInt(ids.size()));
            for (Material m : plugin.legend().grid(id)) if (m != null) drop(l, new ItemStack(m));
            msg = "&bCrafting set for &f" + plugin.legend().def(id).name + "&b!";
        } else if (r < 46) {
            List<String> ids = plugin.legend().ids();
            drop(l, plugin.legend().create(ids.get(rnd.nextInt(ids.size()))));
            msg = "&6&lJACKPOT! A legendary weapon!";
        } else if (r < 54) {
            drop(l, new ItemStack(Material.GOLDEN_APPLE, 2));
            msg = "&eGolden apples!";
        } else if (r < 62) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 20 * 30, 0));
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 30, 1));
            msg = "&cStrength and speed for 30s!";
        } else if (r < 68) {
            p.setHealth(Math.min(p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue(), p.getHealth() + 10));
            p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 20 * 60, 1));
            msg = "&dHealed and shielded!";
        } else if (r < 74) {
            drop(l, new ItemStack(Material.ENDER_PEARL, 2));
            drop(l, new ItemStack(Material.ARROW, 16));
            msg = "&5Pearls and arrows!";
        } else if (r < 82) {
            w.spawn(l.clone().add(0, 1, 0), TNTPrimed.class, t -> t.setFuseTicks(50));
            msg = "&4TNT! Run!";
        } else if (r < 88) {
            for (int i = 0; i < 3; i++) w.spawnEntity(l.clone().add(rnd.nextInt(3) - 1, 0, rnd.nextInt(3) - 1), EntityType.ZOMBIE);
            msg = "&2Zombies!";
        } else if (r < 93) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 20 * 6, 0));
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 6, 1));
            msg = "&8Cursed! Blind and slow.";
        } else if (r < 97) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 20 * 3, 2));
            msg = "&bWhee! Levitation.";
        } else {
            w.strikeLightning(l);
            msg = "&eLightning!";
        }
        p.sendActionBar(Util.comp("&e&lLUCKY BLOCK: " + msg));
    }
}
