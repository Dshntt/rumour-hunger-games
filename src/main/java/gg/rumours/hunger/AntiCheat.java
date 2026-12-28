package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Basic checks (fly, speed, reach) inside matches. Alerts staff first; only reach is blocked. Config: anticheat.* */
public class AntiCheat implements Listener {
    private final HungerPlugin plugin;
    private final Map<UUID, Integer> hover = new HashMap<>();
    private final Map<UUID, Integer> vl = new HashMap<>();
    private final Map<UUID, Long> lastAlert = new HashMap<>();
    private final Map<UUID, double[]> window = new HashMap<>();   // [startMillis, distance]

    public AntiCheat(HungerPlugin plugin) { this.plugin = plugin; }

    private boolean on() { return plugin.getConfig().getBoolean("anticheat.enabled", true); }

    private boolean exempt(Player p) {
        return p.isOp() && plugin.getConfig().getBoolean("anticheat.exempt-ops", true) || p.hasPermission("hg.bypass");
    }

    private void flag(Player p, String check, String info) {
        int v = vl.merge(p.getUniqueId(), 1, Integer::sum);
        long now = System.currentTimeMillis();
        if (now - lastAlert.getOrDefault(p.getUniqueId(), 0L) < 4000) return;
        lastAlert.put(p.getUniqueId(), now);
        String m = "&c[AC] &f" + p.getName() + " &7" + check + " &8(" + info + ", vl " + v + ")";
        plugin.getLogger().info(Util.c(m).replaceAll("§.", ""));
        for (Player a : Bukkit.getOnlinePlayers()) if (a.hasPermission("hg.admin")) a.sendMessage(Util.c(m));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!on() || e.getTo() == null) return;
        Player p = e.getPlayer();
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null || !g.active() || !g.alive.contains(p.getUniqueId()) || exempt(p)) return;
        Location f = e.getFrom(), t = e.getTo();
        // --- fly: staying in the air without falling for a long time
        boolean excused = p.isGliding() || p.isInsideVehicle() || p.isClimbing() || p.isSwimming() || p.getAllowFlight() && p.isFlying()
                || p.hasPotionEffect(PotionEffectType.LEVITATION) || p.hasPotionEffect(PotionEffectType.SLOW_FALLING)
                || t.getBlock().isLiquid() || t.getBlock().getType() == Material.COBWEB || t.clone().add(0, -1, 0).getBlock().getType() != Material.AIR;
        double dy = t.getY() - f.getY();
        if (!excused && !p.isOnGround() && dy > -0.02) {
            int h = hover.merge(p.getUniqueId(), 1, Integer::sum);
            if (h > plugin.getConfig().getInt("anticheat.fly-ticks", 40)) { flag(p, "fly", "air " + h + " ticks"); hover.put(p.getUniqueId(), 0); }
        } else hover.put(p.getUniqueId(), 0);
        // --- speed: horizontal blocks per second
        double dx = t.getX() - f.getX(), dz = t.getZ() - f.getZ();
        double[] w = window.computeIfAbsent(p.getUniqueId(), k -> new double[]{System.currentTimeMillis(), 0});
        w[1] += Math.sqrt(dx * dx + dz * dz);
        long el = System.currentTimeMillis() - (long) w[0];
        if (el >= 1000) {
            double bps = w[1] * 1000.0 / el;
            double limit = plugin.getConfig().getDouble("anticheat.speed-bps", 14.0);
            if (p.hasPotionEffect(PotionEffectType.SPEED)) limit += 4;
            if (bps > limit && !p.isGliding() && !p.isInsideVehicle()) flag(p, "speed", String.format("%.1f b/s", bps));
            w[0] = System.currentTimeMillis(); w[1] = 0;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!on() || !(e.getDamager() instanceof Player a) || exempt(a)) return;
        if (plugin.games().byPlayer(a.getUniqueId()) == null) return;
        BoundingBox bb = e.getEntity().getBoundingBox();
        Vector eye = a.getEyeLocation().toVector();
        Vector near = new Vector(Math.max(bb.getMinX(), Math.min(eye.getX(), bb.getMaxX())),
                Math.max(bb.getMinY(), Math.min(eye.getY(), bb.getMaxY())),
                Math.max(bb.getMinZ(), Math.min(eye.getZ(), bb.getMaxZ())));
        double d = eye.distance(near);
        if (d > plugin.getConfig().getDouble("anticheat.reach", 6.0)) {
            flag(a, "reach", String.format("%.1f blocks", d));
            if (plugin.getConfig().getBoolean("anticheat.block-reach", true)) e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        hover.remove(id); window.remove(id); lastAlert.remove(id);
    }
}
