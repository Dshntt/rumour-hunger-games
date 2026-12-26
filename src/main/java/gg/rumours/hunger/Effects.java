package gg.rumours.hunger;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Border wall particles, boss bar, titles, kill and win effects. */
public class Effects {
    private final HungerPlugin plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private int tickCount;

    public Effects(HungerPlugin plugin) {
        this.plugin = plugin;
        new BukkitRunnable() {
            @Override public void run() { tick(); }
        }.runTaskTimer(plugin, 10L, 4L);
    }

    // ---------- titles and sounds ----------
    public void title(Player p, String big, String small) {
        p.showTitle(Title.title(Util.comp(big), Util.comp(small),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1800), Duration.ofMillis(400))));
    }

    public void titleAll(Game g, String big, String small, Sound s, float pitch) {
        for (UUID id : g.players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            title(p, big, small);
            if (s != null) p.playSound(p.getLocation(), s, 1f, pitch);
        }
    }

    public void countdown(Game g, int n) {
        String col = n <= 3 ? "&c" : "&e";
        titleAll(g, col + "&l" + n, "&7The games are about to begin", Sound.BLOCK_NOTE_BLOCK_PLING, n <= 3 ? 1.6f : 1.0f);
    }

    public void gamesBegin(Game g) {
        titleAll(g, "&c&lMAY THE ODDS BE", "&7Grace period: no PvP. Gear up!", Sound.ENTITY_ENDER_DRAGON_GROWL, 1f);
    }

    public void pvpOn(Game g) {
        titleAll(g, "&4&lPVP ENABLED", "&7Fight or hide", Sound.ENTITY_WITHER_SPAWN, 1f);
    }

    public void borderShrink(Game g, int size) {
        titleAll(g, "&6&lBORDER SHRINKING", "&7Closing to &f" + size + " &7blocks", Sound.BLOCK_BEACON_DEACTIVATE, 0.6f);
    }

    public void deathmatch(Game g) {
        titleAll(g, "&4&lDEATHMATCH", "&7The border closes in. Last one standing!", Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f);
    }

    public void supplyDrop(Game g, Location l) {
        World w = l.getWorld();
        w.spawnParticle(Particle.FIREWORK, l.clone().add(0, 1, 0), 80, 0.6, 3, 0.6, 0.05);
        for (UUID id : g.players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1f);
        }
    }

    // ---------- kills ----------
    public void kill(Player victim, Player killer) {
        Location l = victim.getLocation();
        World w = l.getWorld();
        w.strikeLightningEffect(l);
        w.spawnParticle(Particle.DUST, l.clone().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0,
                new Particle.DustOptions(Color.RED, 1.6f));
        w.spawnParticle(Particle.TOTEM_OF_UNDYING, l.clone().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.2);
        w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.2f);
        if (killer != null && !killer.equals(victim)) {
            killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
            killer.sendActionBar(Util.comp("&c\u2694 &fYou eliminated &e" + victim.getName()
                    + " &6+" + plugin.getConfig().getInt("rewards.coins-per-kill", 10) + " coins"));
            killer.getWorld().spawnParticle(Particle.CRIT, killer.getLocation().add(0, 1, 0), 30, 0.5, 0.7, 0.5, 0.3);
        }
        title(victim, "&c&lELIMINATED", "&7You are now spectating");
    }

    // ---------- win celebration ----------
    public void win(Game g, java.util.List<UUID> winners) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t++ >= 12) { cancel(); return; }
                for (UUID id : winners) {
                    Player p = Bukkit.getPlayer(id);
                    if (p == null) continue;
                    Location l = p.getLocation();
                    Firework fw = l.getWorld().spawn(l.clone().add((Math.random() - 0.5) * 4, 1, (Math.random() - 0.5) * 4), Firework.class);
                    FireworkMeta m = fw.getFireworkMeta();
                    m.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                            .withColor(Color.RED, Color.ORANGE, Color.YELLOW).withFade(Color.WHITE).flicker(true).trail(true).build());
                    m.setPower(0);
                    fw.setFireworkMeta(m);
                    fw.detonate();
                    p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, l.clone().add(0, 1, 0), 20, 0.6, 1, 0.6, 0.3);
                    if (t == 1) {
                        title(p, "&6&lVICTORY", "&7You won the Hunger Games!");
                        p.playSound(l, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    // ---------- per-tick border visuals + boss bar ----------
    private void tick() {
        tickCount++;
        for (Game g : plugin.games().all()) {
            if (g.world == null || !g.active()) continue;
            WorldBorder wb = g.world.getWorldBorder();
            double half = wb.getSize() / 2.0;
            Location c = wb.getCenter();
            double minX = c.getX() - half, maxX = c.getX() + half, minZ = c.getZ() - half, maxZ = c.getZ() + half;
            boolean shrinking = g.state == Game.State.DEATHMATCH || wb.getSize() < plugin.getConfig().getDouble("border.initial-size", 800) - 1;
            Color col = shrinking ? Color.RED : Color.ORANGE;
            Particle.DustOptions dust = new Particle.DustOptions(col, 2.0f);
            for (UUID id : g.alive) {
                Player p = Bukkit.getPlayer(id);
                if (p == null) continue;
                wall(p, true, minZ, dust);
                wall(p, true, maxZ, dust);
                wall(p, false, minX, dust);
                wall(p, false, maxX, dust);
            }
            if (tickCount % 5 == 0) updateBars(g);
        }
    }

    /** Draws a particle grid on one border edge, only if the player is within 12 blocks of it. */
    private void wall(Player p, boolean zEdge, double edge, Particle.DustOptions dust) {
        Location pl = p.getLocation();
        double dist = Math.abs((zEdge ? pl.getZ() : pl.getX()) - edge);
        if (dist > 12) return;
        double along = zEdge ? pl.getX() : pl.getZ();
        World w = p.getWorld();
        for (double a = -10; a <= 10; a += 2.5) {
            for (double h = -3; h <= 9; h += 2.5) {
                double x = zEdge ? along + a : edge;
                double z = zEdge ? edge : along + a;
                p.spawnParticle(Particle.DUST, new Location(w, x, pl.getY() + h, z), 1, 0, 0, 0, 0, dust);
            }
        }
    }

    private void updateBars(Game g) {
        String text;
        float progress;
        int el = g.elapsed();
        int grace = plugin.getConfig().getInt("grace-seconds", 720);
        WorldBorder wb = g.world.getWorldBorder();
        BossBar.Color color = BossBar.Color.GREEN;
        if (g.state == Game.State.GRACE) {
            int left = Math.max(0, grace - el);
            text = "&a&lGRACE &7PvP in &f" + Util.fmt(left);
            progress = grace == 0 ? 0f : (float) left / grace;
        } else {
            int next = Integer.MAX_VALUE;
            int prev = grace;
            for (Map<?, ?> m : plugin.getConfig().getMapList("border.stages")) {
                int at = ((Number) m.get("at")).intValue();
                if (at > el && at < next) next = at;
                if (at <= el && at > prev) prev = at;
            }
            int dm = plugin.getConfig().getInt("border.deathmatch-at", 1800);
            if (g.state != Game.State.DEATHMATCH && dm > el && dm < next) next = dm;
            if (g.state == Game.State.DEATHMATCH) {
                text = "&4&lDEATHMATCH &7Border: &f" + (int) wb.getSize();
                progress = 1f;
                color = BossBar.Color.RED;
            } else if (next == Integer.MAX_VALUE) {
                text = "&6Border: &f" + (int) wb.getSize();
                progress = 1f;
                color = BossBar.Color.YELLOW;
            } else {
                text = "&6Border shrinks in &f" + Util.fmt(next - el) + " &7(now &f" + (int) wb.getSize() + "&7)";
                progress = Math.max(0f, Math.min(1f, (float) (next - el) / Math.max(1, next - prev)));
                color = BossBar.Color.YELLOW;
            }
        }
        for (UUID id : g.players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            BossBar bar = bars.get(id);
            if (bar == null) {
                bar = BossBar.bossBar(Util.comp(text), progress, color, BossBar.Overlay.PROGRESS);
                bars.put(id, bar);
                p.showBossBar(bar);
            }
            bar.name(Util.comp(text));
            bar.progress(Math.max(0f, Math.min(1f, progress)));
            bar.color(color);
        }
    }

    public void clearBars(Game g) {
        for (UUID id : g.players) clearBar(id);
    }

    public void clearBar(UUID id) {
        BossBar b = bars.remove(id);
        Player p = Bukkit.getPlayer(id);
        if (b != null && p != null) p.hideBossBar(b);
    }
}
