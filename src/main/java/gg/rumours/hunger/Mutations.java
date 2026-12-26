package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.GameMode;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** One random rule twist per match. */
public class Mutations implements Listener {
    private final HungerPlugin plugin;
    private final Random rnd = new Random();
    private String forced;
    public static final Map<String, String> INFO = new LinkedHashMap<>();
    static {
        INFO.put("glowing", "Everyone glows, so nobody can hide");
        INFO.put("double_jump", "Double-tap jump to launch yourself");
        INFO.put("low_gravity", "Moon gravity, big jumps and slow falling");
        INFO.put("speedy", "Everyone has Speed I the whole match");
        INFO.put("big_hearts", "40 health for everyone");
        INFO.put("vampirism", "You heal from the damage you deal");
    }

    public Mutations(HungerPlugin plugin) { this.plugin = plugin; }

    public List<String> names() { return List.copyOf(INFO.keySet()); }

    public void force(String name) { forced = name; }

    public void roll(Game g) {
        g.mutation = null;
        if (!plugin.getConfig().getBoolean("mutations.enabled", true)) return;
        if (forced != null) {
            g.mutation = forced.equals("none") ? null : forced;
            forced = null;
            return;
        }
        if (rnd.nextDouble() > plugin.getConfig().getDouble("mutations.chance", 0.7)) return;
        List<String> n = names();
        g.mutation = n.get(rnd.nextInt(n.size()));
    }

    public void apply(Game g) {
        if (g.mutation == null || !g.active()) return;
        String m = g.mutation;
        g.broadcast("&d&lMUTATION: &f" + m.replace('_', ' ').toUpperCase() + " &7- " + INFO.getOrDefault(m, ""));
        for (UUID id : g.alive) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            p.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 0.6f, 1.4f);
            switch (m) {
                case "glowing" -> p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, PotionEffect.INFINITE_DURATION, 0, false, false));
                case "double_jump" -> p.setAllowFlight(true);
                case "low_gravity" -> {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, PotionEffect.INFINITE_DURATION, 2, false, false));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, PotionEffect.INFINITE_DURATION, 0, false, false));
                }
                case "speedy" -> p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, false, false));
                case "big_hearts" -> {
                    if (p.getAttribute(Attribute.MAX_HEALTH) != null) {
                        p.getAttribute(Attribute.MAX_HEALTH).setBaseValue(40.0);
                        p.setHealth(40.0);
                    }
                }
                default -> { }
            }
        }
    }

    @EventHandler
    public void onToggle(PlayerToggleFlightEvent e) {
        Player p = e.getPlayer();
        if (!e.isFlying() || p.getGameMode() != GameMode.SURVIVAL) return;
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null || !"double_jump".equals(g.mutation) || !g.active() || !g.alive.contains(p.getUniqueId())) return;
        e.setCancelled(true);
        p.setFlying(false);
        p.setAllowFlight(false);
        Vector v = p.getLocation().getDirection().setY(0).normalize().multiply(0.6).setY(0.9);
        p.setVelocity(v);
        p.getWorld().spawnParticle(org.bukkit.Particle.CLOUD, p.getLocation(), 12, 0.3, 0.1, 0.3, 0.02);
        p.playSound(p.getLocation(), Sound.ENTITY_BAT_TAKEOFF, 0.8f, 1.4f);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && g.active() && g.alive.contains(p.getUniqueId()) && "double_jump".equals(g.mutation)) p.setAllowFlight(true);
        }, 40L);
    }
}
