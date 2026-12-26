package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Tracker compass, class skills and chest glow. */
public class Extras implements Listener {
    private final HungerPlugin plugin;
    private final NamespacedKey key;
    private final Map<String, Long> cd = new HashMap<>();
    private final Map<Game, List<double[]>> chestCache = new HashMap<>();
    private int n;

    public Extras(HungerPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "matchitem");
        startGlow();
    }

    public boolean isMatchItem(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.STRING);
    }

    private String tagOf(ItemStack it) {
        if (!isMatchItem(it)) return null;
        return it.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    private ItemStack make(Material m, String name, String tag, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Util.comp(name).decoration(TextDecoration.ITALIC, false));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(Util.comp(s).decoration(TextDecoration.ITALIC, false));
        meta.lore(l);
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, tag);
        it.setItemMeta(meta);
        return it;
    }

    public void giveMatchItems(Player p, String cls, int lvl) {
        p.getInventory().setItem(8, make(Material.COMPASS, "&b&lTracker", "tracker", "&7Right-click: points to the nearest enemy", "&7Cooldown 20s"));
        if (cls != null) {
            p.getInventory().setItem(7, make(Material.NETHER_STAR, "&6&lSkill: " + cls.toUpperCase(), "skill", "&7Right-click to use your class skill", "&7Level " + lvl));
        }
    }

    private boolean ready(Player p, String id, int sec) {
        String k = p.getUniqueId() + id;
        long now = System.currentTimeMillis(), last = cd.getOrDefault(k, 0L);
        if (now - last < sec * 1000L) {
            p.sendActionBar(Util.comp("&cRecharging: &f" + ((sec * 1000L - (now - last)) / 1000 + 1) + "s"));
            return false;
        }
        cd.put(k, now);
        return true;
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if (isMatchItem(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        String t = tagOf(e.getItem());
        if (t == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null || !g.active() || !g.alive.contains(p.getUniqueId())) return;
        if (t.equals("tracker")) track(p, g);
        else if (t.equals("skill")) skill(p, g);
    }

    // ---------- tracker ----------
    private Player nearestEnemy(Player p, Game g) {
        if (g.bounty != null && !g.bounty.equals(p.getUniqueId())) {
            Player b = Bukkit.getPlayer(g.bounty);
            if (b != null && g.alive.contains(g.bounty) && !g.sameTeam(p, b) && b.getWorld().equals(p.getWorld())) return b;
        }
        Player best = null;
        double bd = Double.MAX_VALUE;
        for (UUID id : g.alive) {
            Player t = Bukkit.getPlayer(id);
            if (t == null || t.equals(p) || g.sameTeam(p, t) || !t.getWorld().equals(p.getWorld())) continue;
            double d = t.getLocation().distanceSquared(p.getLocation());
            if (d < bd) { bd = d; best = t; }
        }
        return best;
    }

    private String arrow(Player p, Location to) {
        Vector v = to.toVector().subtract(p.getLocation().toVector());
        double target = Math.toDegrees(Math.atan2(-v.getX(), v.getZ()));
        double diff = ((target - p.getLocation().getYaw()) % 360 + 540) % 360 - 180;
        String[] a = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};
        int i = (int) Math.round(((diff + 360) % 360) / 45.0) % 8;
        return a[i];
    }

    private void track(Player p, Game g) {
        if (!ready(p, "tracker", 20)) return;
        if (nearestEnemy(p, g) == null) { p.sendActionBar(Util.comp("&7No enemies found")); return; }
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.6f);
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t++ >= 10 || !p.isOnline() || !g.alive.contains(p.getUniqueId())) { cancel(); return; }
                Player en = nearestEnemy(p, g);
                if (en == null) { cancel(); return; }
                p.setCompassTarget(en.getLocation());
                p.sendActionBar(Util.comp("&b" + arrow(p, en.getLocation()) + " &fNearest enemy: &e" + (int) en.getLocation().distance(p.getLocation()) + "m"));
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    // ---------- class skills ----------
    private void skill(Player p, Game g) {
        UUID id = p.getUniqueId();
        String cls = plugin.stats().playerClass(id);
        if (cls == null) { Util.send(p, "Pick a class in /hg menu first."); return; }
        int lvl = plugin.stats().classLevel(id, cls);
        Location l = p.getLocation();
        World w = p.getWorld();
        switch (cls) {
            case "miner" -> {
                if (!ready(p, "skill", 60)) return;
                int ticks = (15 + lvl * 3) * 20;
                p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, ticks, 2));
                p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, ticks, 0));
                w.spawnParticle(Particle.CRIT, l.clone().add(0, 1, 0), 30, 0.5, 0.8, 0.5, 0.2);
                w.playSound(l, Sound.BLOCK_ANVIL_USE, 0.6f, 1.6f);
                p.sendActionBar(Util.comp("&6Miner's Focus active"));
            }
            case "warrior" -> {
                if (!ready(p, "skill", 60)) return;
                int ticks = (10 + lvl * 2) * 20;
                for (UUID aid : g.alive) {
                    Player a = Bukkit.getPlayer(aid);
                    if (a == null || !a.getWorld().equals(w) || a.getLocation().distance(l) > 7) continue;
                    if (!a.equals(p) && !g.sameTeam(p, a)) continue;
                    a.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, ticks, 0));
                    a.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, ticks, 0));
                    w.spawnParticle(Particle.ANGRY_VILLAGER, a.getLocation().add(0, 2, 0), 6, 0.3, 0.2, 0.3, 0);
                }
                w.playSound(l, Sound.ENTITY_RAVAGER_ROAR, 0.8f, 1.2f);
                p.sendActionBar(Util.comp("&cBattle Cry!"));
            }
            case "archer" -> {
                if (!ready(p, "skill", 45)) return;
                Vector dir = p.getEyeLocation().getDirection();
                for (int i = -3; i <= 3; i++) {
                    Vector d = dir.clone().rotateAroundY(Math.toRadians(i * 7));
                    Arrow a = w.spawn(p.getEyeLocation().add(d.clone().multiply(0.6)), Arrow.class);
                    a.setShooter(p);
                    a.setVelocity(d.multiply(2.6));
                    a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                    a.setCritical(true);
                }
                w.playSound(l, Sound.ENTITY_ARROW_SHOOT, 1f, 0.8f);
                p.sendActionBar(Util.comp("&aVolley!"));
            }
            case "looter" -> {
                if (!ready(p, "skill", 60)) return;
                List<Location> found = new ArrayList<>();
                for (Chunk c : w.getLoadedChunks()) {
                    if (Math.abs(c.getX() * 16 - l.getX()) > 64 || Math.abs(c.getZ() * 16 - l.getZ()) > 64) continue;
                    for (BlockState bs : c.getTileEntities(b -> b.getType() == Material.CHEST, false)) {
                        Block b = bs.getBlock();
                        if (!g.filled.contains(Game.key(b)) && b.getLocation().distance(l) <= 50) found.add(b.getLocation().add(0.5, 0, 0.5));
                    }
                }
                p.sendActionBar(Util.comp("&eScavenge: &f" + found.size() + " unopened chests nearby"));
                p.playSound(l, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t++ > 30 || !p.isOnline()) { cancel(); return; }
                        for (Location c : found) {
                            for (double h = 0; h < 8; h += 1.0) p.spawnParticle(Particle.END_ROD, c.clone().add(0, h, 0), 1, 0, 0, 0, 0);
                        }
                    }
                }.runTaskTimer(plugin, 0L, 5L);
            }
            case "trapper" -> {
                if (!ready(p, "skill", 45)) return;
                Location c = l.clone().add(p.getEyeLocation().getDirection().setY(0).normalize().multiply(5));
                Map<Location, BlockData> saved = new LinkedHashMap<>();
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 1; dy++) {
                    Block b = w.getBlockAt(c.getBlockX() + dx, c.getBlockY() + dy, c.getBlockZ() + dz);
                    if (b.getType().isAir()) { saved.put(b.getLocation(), b.getBlockData()); b.setType(Material.COBWEB); }
                }
                w.spawnParticle(Particle.CLOUD, c.clone().add(0, 1, 0), 30, 1, 0.6, 1, 0.02);
                w.playSound(l, Sound.ENTITY_SPIDER_AMBIENT, 1f, 0.8f);
                p.sendActionBar(Util.comp("&7Snare set!"));
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    for (Map.Entry<Location, BlockData> e : saved.entrySet()) {
                        Block b = e.getKey().getBlock();
                        if (b.getType() == Material.COBWEB) b.setBlockData(e.getValue());
                    }
                }, 20L * (12 + lvl));
            }
            default -> {}
        }
    }

    // ---------- chest glow ----------
    private void startGlow() {
        new BukkitRunnable() {
            @Override public void run() {
                n++;
                for (Game g : plugin.games().all()) {
                    if (g.world == null || !g.active()) { chestCache.remove(g); continue; }
                    if (n % 4 == 0 || !chestCache.containsKey(g)) refresh(g);
                    List<double[]> list = chestCache.get(g);
                    if (list == null) continue;
                    for (UUID id : g.alive) {
                        Player p = Bukkit.getPlayer(id);
                        if (p == null) continue;
                        Location pl = p.getLocation();
                        for (double[] c : list) {
                            double dx = c[0] - pl.getX(), dz = c[2] - pl.getZ();
                            if (dx * dx + dz * dz > 28 * 28) continue;
                            Particle.DustOptions dust = c[3] >= 2
                                    ? new Particle.DustOptions(Color.fromRGB(255, 200, 40), 1.6f)
                                    : new Particle.DustOptions(Color.fromRGB(230, 230, 255), 1.2f);
                            for (double h = 0.8; h <= (c[3] >= 2 ? 6 : 3.5); h += 1.2) {
                                p.spawnParticle(Particle.DUST, new Location(g.world, c[0], c[1] + h, c[2]), 1, 0.05, 0, 0.05, 0, dust);
                            }
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 20L, 10L);
    }

    private void refresh(Game g) {
        List<double[]> out = new ArrayList<>();
        Location corn = g.cornucopia();
        double radius = plugin.getConfig().getDouble("center-chest-radius", 12);
        for (Chunk c : g.world.getLoadedChunks()) {
            for (BlockState bs : c.getTileEntities(b -> b.getType() == Material.CHEST, false)) {
                Block b = bs.getBlock();
                if (g.filled.contains(Game.key(b))) continue;
                double tier = 1;
                if (corn != null) {
                    double dx = b.getX() - corn.getX(), dz = b.getZ() - corn.getZ();
                    if (Math.sqrt(dx * dx + dz * dz) <= radius) tier = 2;
                }
                out.add(new double[]{b.getX() + 0.5, b.getY(), b.getZ() + 0.5, tier});
            }
        }
        chestCache.put(g, out);
    }
}
