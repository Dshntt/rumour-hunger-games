package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.util.RayTraceResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Team pings: press F (empty off-hand) or /ping to mark what you are looking at for your team. */
public class Ping implements Listener {
    private final HungerPlugin plugin;
    private final Map<UUID, Long> cd = new HashMap<>();

    public Ping(HungerPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (p.isSneaking() || !plugin.getConfig().getBoolean("ping.enabled", true)) return;
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null || !g.active() || !g.alive.contains(p.getUniqueId())) return;
        // only when the off-hand is empty, so normal off-hand use still works
        if (e.getMainHandItem() != null && !e.getMainHandItem().getType().isAir()) return;
        e.setCancelled(true);
        ping(p, "auto");
    }

    public void ping(Player p, String type) {
        UUID id = p.getUniqueId();
        Game g = plugin.games().byPlayer(id);
        if (g == null || !g.active() || !g.alive.contains(id)) { Util.send(p, "Pings work during a match."); return; }
        List<Player> mates = new ArrayList<>();
        Integer t = g.team.get(id);
        for (UUID m : g.alive) {
            Player q = Bukkit.getPlayer(m);
            if (q != null && t != null && t.equals(g.team.get(m))) mates.add(q);
        }
        if (mates.size() < 2) { Util.send(p, "Pings are for teams. Invite a partner with &e/team invite <player>&7."); return; }
        long now = System.currentTimeMillis();
        if (now - cd.getOrDefault(id, 0L) < 1500) return;
        cd.put(id, now);

        RayTraceResult r = p.getWorld().rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), 80, FluidCollisionMode.NEVER, true, 0.4,
                (Entity en) -> !en.equals(p) && en instanceof LivingEntity && !en.isDead()
                        && !(en instanceof Player sp && sp.getGameMode() == GameMode.SPECTATOR));
        if (r == null) { Util.send(p, "Look at something to ping it."); return; }
        Location loc = r.getHitPosition().toLocation(p.getWorld());
        String label = "&e\u25bc HERE";
        if (r.getHitEntity() instanceof Player hp) {
            boolean mate = g.team.get(hp.getUniqueId()) != null && g.team.get(hp.getUniqueId()).equals(t);
            label = mate ? "&b" + Icons.g("heart") + " ALLY" : "&c" + Icons.g("skull") + " ENEMY";
            loc = hp.getLocation();
        } else if (r.getHitEntity() != null) {
            label = "&6\u26a0 DANGER";
            loc = r.getHitEntity().getLocation();
        } else if (r.getHitBlock() != null) {
            Material m = r.getHitBlock().getType();
            if (m == Material.CHEST || m == Material.TRAPPED_CHEST || m == Material.BARREL || m == Material.ENDER_CHEST) label = "&a\u25c6 LOOT";
        }
        switch (type.toLowerCase()) {
            case "enemy" -> label = "&c" + Icons.g("skull") + " ENEMY";
            case "loot" -> label = "&a\u25c6 LOOT";
            case "help" -> label = "&d" + Icons.g("heart") + " HELP";
            case "here" -> label = "&e\u25bc HERE";
            default -> { }
        }
        Location at = loc.clone().add(0, 1.2, 0);
        final String text = label + " &7" + p.getName();
        TextDisplay td = p.getWorld().spawn(at, TextDisplay.class, d -> {
            d.setVisibleByDefault(false);
            d.text(Util.comp(text));
            d.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
            d.setSeeThrough(true);
            d.setBackgroundColor(org.bukkit.Color.fromARGB(140, 0, 0, 0));
            d.setViewRange(4.0f);
            d.setPersistent(false);
        });
        for (Player q : mates) {
            q.showEntity(plugin, td);
            int dist = (int) q.getLocation().distance(at);
            q.sendActionBar(Util.comp(label + " &7pinged by &f" + p.getName() + " &8(" + dist + "m)"));
            q.playSound(q.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.5f);
            q.spawnParticle(Particle.END_ROD, loc, 25, 0.2, 0.6, 0.2, 0.02);
        }
        Bukkit.getScheduler().runTaskLater(plugin, td::remove, 160L);
    }
}
