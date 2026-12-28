package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Hidden traps found in chests. Right-click the ground with the item to arm it. Config: traps.* */
public class Traps implements Listener {
    private static class Trap { UUID owner; World w; Location at; String type; long until; }

    private final HungerPlugin plugin;
    private final List<Trap> traps = new ArrayList<>();
    private int tick;

    public Traps(HungerPlugin plugin) {
        this.plugin = plugin;
        new BukkitRunnable() { @Override public void run() { tick(); } }.runTaskTimer(plugin, 10L, 5L);
    }

    private String typeOf(Material m) {
        if (!plugin.getConfig().getBoolean("traps.enabled", true)) return null;
        return plugin.getConfig().getString("traps.items." + m.name());
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null) return;
        Player p = e.getPlayer();
        var item = e.getItem();
        if (item == null) return;
        String type = typeOf(item.getType());
        if (type == null) return;
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null || !g.active() || !g.alive.contains(p.getUniqueId())) return;
        e.setCancelled(true);
        int max = plugin.getConfig().getInt("traps.max-per-player", 3);
        long mine = traps.stream().filter(t -> t.owner.equals(p.getUniqueId())).count();
        if (mine >= max) { Util.send(p, "You already have &e" + max + " &7traps armed."); return; }
        Block b = e.getClickedBlock().getRelative(e.getBlockFace());
        Trap t = new Trap();
        t.owner = p.getUniqueId(); t.w = b.getWorld(); t.at = b.getLocation().add(0.5, 0.1, 0.5); t.type = type;
        t.until = System.currentTimeMillis() + plugin.getConfig().getInt("traps.lifetime-seconds", 300) * 1000L;
        traps.add(t);
        item.setAmount(item.getAmount() - 1);
        p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_TRIPWIRE_ATTACH, 1f, 1.2f);
        Util.send(p, "&a" + name(type) + " armed &7(" + (mine + 1) + "/" + max + "). Only you and your team can see it.");
    }

    private static String name(String t) {
        return switch (t) { case "snare" -> "Snare trap"; case "fire" -> "Fire trap"; default -> "Web trap"; };
    }

    private void tick() {
        tick++;
        long now = System.currentTimeMillis();
        traps.removeIf(t -> t.w == null || Bukkit.getWorld(t.w.getName()) == null || now > t.until);
        for (Trap t : new ArrayList<>(traps)) {
            Player owner = Bukkit.getPlayer(t.owner);
            Game g = plugin.games().byPlayer(t.owner);
            if (g == null || !g.active()) { traps.remove(t); continue; }
            if (tick % 4 == 0 && owner != null) {
                for (UUID id : g.alive) {
                    Player v = Bukkit.getPlayer(id);
                    if (v != null && (v.equals(owner) || g.sameTeam(owner, v)) && v.getWorld().equals(t.w))
                        v.spawnParticle(Particle.CRIT, t.at, 3, 0.25, 0.05, 0.25, 0);
                }
            }
            if (!g.pvpAllowed()) continue;
            for (Player v : t.w.getPlayers()) {
                if (!g.alive.contains(v.getUniqueId()) || v.getLocation().distanceSquared(t.at) > 1.7) continue;
                if (v.getUniqueId().equals(t.owner) || (owner != null && g.sameTeam(owner, v))) continue;
                fire(t, v, owner);
                traps.remove(t);
                break;
            }
        }
    }

    private void fire(Trap t, Player v, Player owner) {
        v.getWorld().spawnParticle(Particle.EXPLOSION, t.at, 1);
        v.playSound(v.getLocation(), org.bukkit.Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 1f, 1.4f);
        switch (t.type) {
            case "fire" -> { v.setFireTicks(120); v.damage(3.0); }
            case "web" -> {
                v.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 2));
                Block b = v.getLocation().getBlock();
                if (b.getType().isAir()) {
                    b.setType(Material.COBWEB);
                    Bukkit.getScheduler().runTaskLater(plugin, () -> { if (b.getType() == Material.COBWEB) b.setType(Material.AIR); }, 100L);
                }
            }
            default -> {
                v.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 4));
                v.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 160, 0));
            }
        }
        v.sendActionBar(Util.comp("&c&lYou hit a " + name(t.type).toLowerCase() + "!"));
        if (owner != null) Util.send(owner, "&e" + v.getName() + " &7hit your " + name(t.type).toLowerCase() + "!");
    }
}
