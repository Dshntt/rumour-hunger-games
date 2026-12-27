package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Map;
import java.util.UUID;

/** Gear cosmetics: arrow trails, hit effects and armor trims (config cosmetics.arrow / hit / trim). */
public class Gear implements Listener {
    private final HungerPlugin plugin;

    public Gear(HungerPlugin plugin) {
        this.plugin = plugin;
        new BukkitRunnable() { @Override public void run() { applyTrims(); } }.runTaskTimer(plugin, 60L, 40L);
    }

    private Map<?, ?> entry(UUID id, String cat) {
        String sel = plugin.stats().selected(id, cat);
        if (sel == null) return null;
        for (Map<?, ?> m : plugin.getConfig().getMapList("cosmetics." + cat)) if (sel.equals(String.valueOf(m.get("id")))) return m;
        return null;
    }

    private static Particle particle(Map<?, ?> m, Particle def) {
        try { if (m.get("particle") != null) return Particle.valueOf(String.valueOf(m.get("particle")).toUpperCase()); } catch (Exception ignored) { }
        return def;
    }

    private boolean inMatch(Player p) {
        Game g = plugin.games().byPlayer(p.getUniqueId());
        return g != null && g.active();
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow a) || !(a.getShooter() instanceof Player p) || !inMatch(p)) return;
        Map<?, ?> m = entry(p.getUniqueId(), "arrow");
        if (m == null) return;
        Particle part = particle(m, Particle.CRIT);
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!a.isValid() || a.isDead() || a.isInBlock() || t++ > 160) { cancel(); return; }
                try { a.getWorld().spawnParticle(part, a.getLocation(), 2, 0.03, 0.03, 0.03, 0.0); } catch (Exception ignored) { }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity v)) return;
        Player a = GameListener.attackerOf(e.getDamager());
        if (a == null || a.equals(v) || !inMatch(a)) return;
        Map<?, ?> m = entry(a.getUniqueId(), "hit");
        if (m == null) return;
        if ("lightning".equals(String.valueOf(m.get("id")))) { v.getWorld().strikeLightningEffect(v.getLocation()); return; }
        try { v.getWorld().spawnParticle(particle(m, Particle.CRIT), v.getLocation().add(0, 1.0, 0), 14, 0.3, 0.4, 0.3, 0.05); } catch (Exception ignored) { }
    }

    private void applyTrims() {
        for (Game g : plugin.games().all()) {
            if (!g.active()) continue;
            for (UUID id : g.alive) {
                Player p = Bukkit.getPlayer(id);
                if (p == null) continue;
                Map<?, ?> m = entry(id, "trim");
                if (m == null) continue;
                TrimPattern pat = org.bukkit.Registry.TRIM_PATTERN.get(NamespacedKey.minecraft(String.valueOf(m.get("pattern")).toLowerCase()));
                TrimMaterial mat = org.bukkit.Registry.TRIM_MATERIAL.get(NamespacedKey.minecraft(String.valueOf(m.get("material")).toLowerCase()));
                if (pat == null || mat == null) continue;
                ArmorTrim trim = new ArmorTrim(mat, pat);
                ItemStack[] armor = p.getInventory().getArmorContents();
                boolean changed = false;
                for (int i = 0; i < armor.length; i++) {
                    ItemStack it = armor[i];
                    if (it == null || !it.hasItemMeta() || !(it.getItemMeta() instanceof ArmorMeta am)) continue;
                    if (am.hasItemModel()) continue;   // legendary armor keeps its own look
                    ArmorTrim cur = am.getTrim();
                    if (cur != null && cur.getPattern().equals(pat) && cur.getMaterial().equals(mat)) continue;
                    am.setTrim(trim);
                    it.setItemMeta(am);
                    changed = true;
                }
                if (changed) p.getInventory().setArmorContents(armor);
            }
        }
    }
}
