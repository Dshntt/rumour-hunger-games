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
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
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

    /** Plain, instant title (used for the countdown). */
    public void titleNow(Game g, String big, String small, Sound s, float pitch) {
        for (UUID id : g.players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            title(p, big, small);
            if (s != null) p.playSound(p.getLocation(), s, 1f, pitch);
        }
    }

    /** Animated announcement: letters type in, a white shine sweeps over them, sparks pop, plus a chat banner. */
    public void titleAll(Game g, String big, String small, Sound s, float pitch) {
        List<Player> ps = new java.util.ArrayList<>();
        for (UUID id : g.players) { Player p = Bukkit.getPlayer(id); if (p != null) ps.add(p); }
        animate(ps, big, small, s, pitch, true);
    }

    public void animate(List<Player> ps, String big, String small, Sound s, float pitch, boolean chat) {
        java.util.regex.Matcher pm = java.util.regex.Pattern.compile("^(&[0-9a-fk-or])+").matcher(big);
        final String prefix = pm.find() ? pm.group() : "&f";
        final String text = big.substring(prefix.length()).replaceAll("&[0-9a-fk-or]", "").trim();
        final boolean bold = prefix.contains("&l");
        final int len = text.length();
        final int reveal = (len + 1) / 2;
        final int total = reveal + (len + 4) / 2 + 3;
        if (chat) {
            String line = "&8&m                                        ";
            for (Player p : ps) {
                p.sendMessage(Util.comp(line));
                p.sendMessage(Util.comp(" " + prefix + text));
                if (small != null && !small.isBlank()) p.sendMessage(Util.comp(" " + small));
                p.sendMessage(Util.comp(line));
            }
        }
        for (Player p : ps) if (s != null) p.playSound(p.getLocation(), s, 1f, pitch);
        new BukkitRunnable() {
            int f = 0;
            @Override public void run() {
                boolean last = f >= total;
                int shown = Math.min(len, f * 2);
                int pos = (f - reveal) * 2;
                StringBuilder sb = new StringBuilder();
                for (int j = 0; j < shown; j++) {
                    char ch = text.charAt(j);
                    if (ch >= 0xE000 && ch <= 0xF8FF) sb.append("&f").append(ch).append(prefix);
                    else if (!last && f >= reveal && Math.abs(j - pos) <= 1 && ch != ' ') sb.append("&f").append(bold ? "&l" : "").append(ch).append(prefix);
                    else sb.append(ch);
                }
                String frameBig = prefix + sb;
                String frameSmall = f >= reveal ? small : "";
                for (Player p : ps) {
                    if (!p.isOnline()) continue;
                    Title.Times t = last ? Title.Times.times(Duration.ZERO, Duration.ofMillis(1800), Duration.ofMillis(500))
                            : Title.Times.times(Duration.ZERO, Duration.ofMillis(250), Duration.ZERO);
                    p.showTitle(Title.title(Util.comp(frameBig), Util.comp(frameSmall == null ? "" : frameSmall), t));
                    if (!last && f < reveal) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 0.5f, 0.8f + f * 0.08f);
                    if (f == reveal) {
                        p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.8f, 1.2f);
                        for (int k = 0; k < 24; k++) {
                            double a = k * Math.PI / 12;
                            p.spawnParticle(org.bukkit.Particle.END_ROD, p.getLocation().add(Math.cos(a) * 1.6, 1.0 + (k % 4) * 0.3, Math.sin(a) * 1.6), 1, 0, 0, 0, 0.02);
                        }
                    }
                }
                if (last) { cancel(); return; }
                f++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    public void countdown(Game g, int n) {
        String col = n <= 3 ? "&c" : "&e";
        titleNow(g, col + "&l" + n, "&7Get ready", Sound.BLOCK_NOTE_BLOCK_PLING, n <= 3 ? 1.6f : 1.0f);
    }

    public void gamesBegin(Game g) {
        titleAll(g, "&c&l" + Icons.big("diamond_sword") + " BRAWL " + Icons.big("diamond_sword"), "&7PvP is ON for 1:30", Sound.ENTITY_ENDER_DRAGON_GROWL, 1f);
    }

    public void pvpOn(Game g) {
        titleAll(g, "&4&l" + Icons.big("iron_sword") + " PVP ON " + Icons.big("iron_sword"), "&7Fight or hide", Sound.ENTITY_WITHER_SPAWN, 1f);
    }

    public void borderShrink(Game g, int size) {
        titleAll(g, "&6&l" + Icons.big("ender_eye") + " BORDER " + Icons.big("ender_eye"), "&7Closing to &f" + size, Sound.BLOCK_BEACON_DEACTIVATE, 0.6f);
    }

    public void deathmatch(Game g) {
        titleAll(g, "&4&l" + Icons.big("fire_charge") + " DEATHMATCH " + Icons.big("fire_charge"), "&7Border closing. Fight!", Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f);
    }

    public void supplyDrop(Game g, Location l) {
        crateBeam(l);
        World w = l.getWorld();
        w.spawnParticle(Particle.FIREWORK, l.clone().add(0, 1, 0), 80, 0.6, 3, 0.6, 0.05);
        for (UUID id : g.players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1f);
        }
    }

    // ---------- start cage, killcam, beams ----------
    public void cage(Game g) {
        World w = g.world;
        if (w == null) return;
        Map<Location, BlockData> saved = new java.util.LinkedHashMap<>();
        List<Player> ps = new java.util.ArrayList<>();
        for (UUID id : g.alive) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            ps.add(p);
            Location c = p.getLocation();
            int bx = c.getBlockX(), by = c.getBlockY(), bz = c.getBlockZ();
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 3; dy++) {
                boolean ring = Math.abs(dx) == 1 || Math.abs(dz) == 1;
                if (!((ring && dy <= 2) || dy == 3)) continue;
                Block b = w.getBlockAt(bx + dx, by + dy, bz + dz);
                saved.putIfAbsent(b.getLocation(), b.getBlockData());
                b.setType(Material.LIGHT_BLUE_STAINED_GLASS);
            }
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS, 20 * 7, 10, false, false, false));
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.JUMP_BOOST, 20 * 7, 128, false, false, false));
        }
        new BukkitRunnable() {
            int t = 5;
            @Override public void run() {
                if (g.world == null || t <= 0) {
                    if (g.world != null) for (Map.Entry<Location, BlockData> en : saved.entrySet()) en.getKey().getBlock().setBlockData(en.getValue());
                    for (Player p : ps) {
                        p.removePotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS);
                        p.removePotionEffect(org.bukkit.potion.PotionEffectType.JUMP_BOOST);
                    }
                    if (g.world != null) gamesBegin(g);
                    cancel();
                    return;
                }
                countdown(g, t--);
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    public void killcam(Player victim, Player killer, Game g) {
        if (killer == null || killer.equals(victim)) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!victim.isOnline() || !killer.isOnline() || !g.alive.contains(killer.getUniqueId())
                    || victim.getGameMode() != GameMode.SPECTATOR) return;
            victim.setSpectatorTarget(killer);
            victim.sendActionBar(Util.comp("&7Watching your killer: &e" + killer.getName()));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (victim.isOnline() && victim.getGameMode() == GameMode.SPECTATOR) victim.setSpectatorTarget(null);
            }, 100L);
        }, 20L);
    }

    public void crateBeam(Location base) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t++ > 240 || base.getBlock().getType() != Material.CHEST) { cancel(); return; }
                World w = base.getWorld();
                for (double h = 0.5; h < 10; h += 1.0) {
                    w.spawnParticle(Particle.END_ROD, base.clone().add(0.5, h, 0.5), 1, 0.05, 0, 0.05, 0);
                }
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, base.clone().add(0.5, 1.2, 0.5), 2, 0.2, 0.2, 0.2, 0.01);
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }

    // ---------- kills ----------
    public void kill(Player victim, Player killer) {
        Location l = victim.getLocation();
        World w = l.getWorld();
        String ke = killer != null && !killer.equals(victim) ? plugin.stats().selected(killer.getUniqueId(), "kill") : null;
        killEffect(ke == null ? "lightning" : ke, l);
        w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.2f);
        if (killer != null && !killer.equals(victim)) {
            killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
            killer.sendActionBar(Util.comp("&c\u2694 &fYou eliminated &e" + victim.getName()
                    + " &6+" + plugin.getConfig().getInt("rewards.coins-per-kill", 10) + " coins"));
        }
        title(victim, "&c&lELIMINATED", "&7You are now spectating");
    }

    public void killEffect(String id, Location l) {
        World w = l.getWorld();
        Location c = l.clone().add(0, 1, 0);
        switch (id) {
            case "flame_burst" -> {
                w.spawnParticle(Particle.FLAME, c, 90, 0.5, 0.8, 0.5, 0.15);
                w.spawnParticle(Particle.LAVA, c, 12, 0.5, 0.5, 0.5, 0);
                w.playSound(l, Sound.ENTITY_BLAZE_SHOOT, 1f, 0.8f);
            }
            case "soul_rise" -> {
                w.spawnParticle(Particle.SOUL, c, 40, 0.3, 1.2, 0.3, 0.05);
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, c, 25, 0.3, 0.6, 0.3, 0.05);
                w.playSound(l, Sound.ENTITY_VEX_AMBIENT, 1f, 0.6f);
            }
            case "firework_pop" -> {
                Firework fw = w.spawn(c, Firework.class);
                FireworkMeta m = fw.getFireworkMeta();
                m.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BURST).withColor(Color.RED, Color.ORANGE).flicker(true).build());
                m.setPower(0);
                fw.setFireworkMeta(m);
                fw.detonate();
            }
            case "heart_burst" -> {
                w.spawnParticle(Particle.HEART, c, 25, 0.6, 0.8, 0.6, 0);
                w.playSound(l, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.8f);
            }
            case "ender_poof" -> {
                w.spawnParticle(Particle.PORTAL, c, 100, 0.4, 0.8, 0.4, 0.8);
                w.spawnParticle(Particle.REVERSE_PORTAL, c, 40, 0.4, 0.8, 0.4, 0.3);
                w.playSound(l, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);
            }
            case "vortex" -> {
                for (int i = 0; i < 40; i++) {
                    double a = i * 0.5, h = i * 0.06;
                    w.spawnParticle(Particle.END_ROD, l.clone().add(Math.cos(a) * (1.8 - h * 0.5), h, Math.sin(a) * (1.8 - h * 0.5)), 1, 0, 0, 0, 0);
                }
                w.playSound(l, Sound.ENTITY_ENDERMAN_STARE, 0.8f, 1.6f);
            }
            case "blood_splash" -> {
                w.spawnParticle(Particle.DUST, c, 120, 0.6, 0.8, 0.6, 0, new Particle.DustOptions(Color.fromRGB(150, 0, 20), 1.8f));
                w.spawnParticle(Particle.CRIT, c, 40, 0.5, 0.7, 0.5, 0.3);
                w.playSound(l, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1f, 0.6f);
            }
            case "meteor_crash" -> {
                w.spawnParticle(Particle.EXPLOSION_EMITTER, c, 1);
                w.spawnParticle(Particle.FLAME, c, 120, 1, 0.5, 1, 0.2);
                w.spawnParticle(Particle.LARGE_SMOKE, c, 40, 0.8, 0.5, 0.8, 0.05);
                w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.7f);
            }
            case "shatter" -> {
                w.spawnParticle(Particle.SNOWFLAKE, c, 100, 0.6, 0.9, 0.6, 0.15);
                w.spawnParticle(Particle.END_ROD, c, 30, 0.5, 0.8, 0.5, 0.2);
                w.playSound(l, Sound.BLOCK_GLASS_BREAK, 1.2f, 0.8f);
            }
            default -> {
                w.strikeLightningEffect(l);
                w.spawnParticle(Particle.DUST, c, 60, 0.4, 0.8, 0.4, 0, new Particle.DustOptions(Color.RED, 1.6f));
                w.spawnParticle(Particle.TOTEM_OF_UNDYING, c, 40, 0.5, 0.8, 0.5, 0.2);
            }
        }
    }

    // ---------- previews (right-click in the cosmetics menu) ----------
    public void preview(Player p, String cat, String id) {
        Location l = p.getLocation();
        if (cat.equals("kill")) { killEffect(id, l.clone().add(Math.cos(Math.toRadians(l.getYaw() + 90)) * 3, 0, Math.sin(Math.toRadians(l.getYaw() + 90)) * 3)); return; }
        if (cat.equals("trail")) {
            new BukkitRunnable() {
                int t = 0;
                @Override public void run() {
                    if (t++ >= 25 || !p.isOnline()) { cancel(); return; }
                    trailFx(id, p.getLocation().add(0, 0.15, 0));
                }
            }.runTaskTimer(plugin, 0L, 4L);
            return;
        }
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t++ >= 6 || !p.isOnline()) { cancel(); return; }
                if (!winFx(id, p.getLocation(), t)) {
                    Location pl = p.getLocation();
                    if (id.equals("lightning_storm")) pl.getWorld().strikeLightningEffect(pl.clone().add((Math.random() - 0.5) * 8, 0, (Math.random() - 0.5) * 8));
                    else if (id.equals("flame_ring")) for (int i = 0; i < 36; i++) { double a = i * Math.PI / 18 + t * 0.4; pl.getWorld().spawnParticle(Particle.FLAME, pl.clone().add(Math.cos(a) * 2.5, 0.3 + (i % 6) * 0.35, Math.sin(a) * 2.5), 1, 0, 0, 0, 0); }
                    else pl.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, pl.clone().add(0, 4, 0), 60, 3, 1, 3, 0.1);
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    // ---------- trails ----------
    private void trails() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
            String t = plugin.stats().selected(p.getUniqueId(), "trail");
            if (t == null) continue;
            trailFx(t, p.getLocation().add(0, 0.15, 0));
        }
    }

    private void trailFx(String t, Location l) {
        World w = l.getWorld();
        switch (t) {
                case "flame" -> w.spawnParticle(Particle.FLAME, l, 3, 0.2, 0.05, 0.2, 0.01);
                case "hearts" -> w.spawnParticle(Particle.HEART, l.add(0, 0.8, 0), 1, 0.3, 0.2, 0.3, 0);
                case "notes" -> w.spawnParticle(Particle.NOTE, l.add(0, 1.2, 0), 1, 0.3, 0.3, 0.3, 1);
                case "snow" -> w.spawnParticle(Particle.SNOWFLAKE, l, 4, 0.25, 0.05, 0.25, 0.01);
                case "ender" -> w.spawnParticle(Particle.PORTAL, l.add(0, 0.5, 0), 6, 0.3, 0.3, 0.3, 0.2);
                case "soul" -> w.spawnParticle(Particle.SOUL, l.add(0, 0.5, 0), 2, 0.25, 0.3, 0.25, 0.01);
                case "galaxy" -> { w.spawnParticle(Particle.PORTAL, l.add(0, 0.6, 0), 5, 0.3, 0.4, 0.3, 0.3); w.spawnParticle(Particle.END_ROD, l, 1, 0.3, 0.4, 0.3, 0.01); }
                case "inferno" -> { w.spawnParticle(Particle.SOUL_FIRE_FLAME, l, 3, 0.2, 0.05, 0.2, 0.01); w.spawnParticle(Particle.LAVA, l, 1, 0.2, 0.05, 0.2, 0); }
                case "electric" -> w.spawnParticle(Particle.ELECTRIC_SPARK, l.add(0, 0.8, 0), 4, 0.35, 0.5, 0.35, 0.05);
                case "rainbow" -> {
                    for (int i = 0; i < 3; i++) {
                        w.spawnParticle(Particle.DUST, l, 1, 0.2, 0.05, 0.2, 0,
                                new Particle.DustOptions(Color.fromRGB((int) (Math.random() * 255), (int) (Math.random() * 255), (int) (Math.random() * 255)), 1.4f));
                    }
                }
                default -> {}
            }
    }

    // ---------- win celebration ----------
    public void win(Game g, java.util.List<UUID> winners) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t++ >= 14) { cancel(); return; }
                for (UUID id : winners) {
                    Player p = Bukkit.getPlayer(id);
                    if (p == null) continue;
                    Location l = p.getLocation();
                    World w = l.getWorld();
                    if (t == 1) {
                        title(p, "&6&lVICTORY", "&7You won the Hunger Games!");
                        p.playSound(l, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                    }
                    String fx = plugin.stats().selected(id, "win");
                    if (winFx(fx, l, t)) { w.spawnParticle(Particle.TOTEM_OF_UNDYING, l.clone().add(0, 1, 0), 15, 0.6, 1, 0.6, 0.3); continue; }
                    if ("lightning_storm".equals(fx)) {
                        w.strikeLightningEffect(l.clone().add((Math.random() - 0.5) * 12, 0, (Math.random() - 0.5) * 12));
                    } else if ("totem_rain".equals(fx)) {
                        w.spawnParticle(Particle.TOTEM_OF_UNDYING, l.clone().add(0, 4, 0), 60, 4, 1, 4, 0.1);
                    } else if ("flame_ring".equals(fx)) {
                        for (int i = 0; i < 36; i++) {
                            double a = i * Math.PI / 18 + t * 0.4;
                            w.spawnParticle(Particle.FLAME, l.clone().add(Math.cos(a) * 2.5, 0.3 + (i % 6) * 0.35, Math.sin(a) * 2.5), 1, 0, 0, 0, 0);
                        }
                    } else {
                        Firework fw = w.spawn(l.clone().add((Math.random() - 0.5) * 4, 1, (Math.random() - 0.5) * 4), Firework.class);
                        FireworkMeta m = fw.getFireworkMeta();
                        m.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                                .withColor(Color.RED, Color.ORANGE, Color.YELLOW).withFade(Color.WHITE).flicker(true).trail(true).build());
                        m.setPower(0);
                        fw.setFireworkMeta(m);
                        fw.detonate();
                    }
                    w.spawnParticle(Particle.TOTEM_OF_UNDYING, l.clone().add(0, 1, 0), 15, 0.6, 1, 0.6, 0.3);
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    /** New win effects. Returns true if the effect id was handled here. */
    private boolean winFx(String fx, Location l, int t) {
        World w = l.getWorld();
        if (fx == null) return false;
        switch (fx) {
            case "soul_vortex" -> {
                for (int i = 0; i < 40; i++) {
                    double a = i * 0.45 + t * 0.6, h = i * 0.12;
                    w.spawnParticle(Particle.SOUL, l.clone().add(Math.cos(a) * 2.2, h, Math.sin(a) * 2.2), 1, 0, 0, 0, 0);
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, l.clone().add(Math.cos(a + 3.14) * 2.2, h, Math.sin(a + 3.14) * 2.2), 1, 0, 0, 0, 0);
                }
                return true;
            }
            case "golden_rain" -> {
                w.spawnParticle(Particle.DUST, l.clone().add(0, 5, 0), 120, 3.5, 0.5, 3.5, 0, new Particle.DustOptions(Color.fromRGB(255, 200, 40), 1.6f));
                w.spawnParticle(Particle.FIREWORK, l.clone().add(0, 3, 0), 20, 3, 1, 3, 0.02);
                return true;
            }
            case "end_fountain" -> {
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8;
                    w.spawnParticle(Particle.END_ROD, l.clone().add(0, 0.2, 0), 0, Math.cos(a) * 0.15, 0.7, Math.sin(a) * 0.15, 1);
                }
                return true;
            }
            default -> { return false; }
        }
    }

    // ---------- per-tick border visuals + boss bar ----------
    private void tick() {
        tickCount++;
        for (Game ag : plugin.games().all()) ag.animateTitle(tickCount % 14);
        trails();
        for (Game g : plugin.games().all()) {
            if (g.world == null || !g.active()) continue;
            WorldBorder wb = g.world.getWorldBorder();
            double half = wb.getSize() / 2.0;
            Location c = wb.getCenter();
            double minX = c.getX() - half, maxX = c.getX() + half, minZ = c.getZ() - half, maxZ = c.getZ() + half;
            boolean shrinking = g.state == Game.State.DEATHMATCH || wb.getSize() < plugin.getConfig().getDouble("border.initial-size", 1500) - 1;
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
        int grace = plugin.getConfig().getInt("brawl-seconds", 90);
        int dmAt = plugin.getConfig().getInt("border.deathmatch-at", 1890);
        WorldBorder wb = g.world.getWorldBorder();
        BossBar.Color color = BossBar.Color.GREEN;
        if (g.state == Game.State.FIGHT) {
            int left = Math.max(0, grace - el);
            text = "&c&l\u2694 BRAWL &7PvP ON, mining in &f" + Util.fmt(left);
            progress = grace == 0 ? 0f : (float) left / grace;
            color = BossBar.Color.RED;
        } else if (g.state == Game.State.GRACE) {
            int left = Math.max(0, dmAt - el);
            text = "&a&l\u26cf MINING &7PvP off, deathmatch in &f" + Util.fmt(left);
            progress = dmAt <= grace ? 0f : Math.min(1f, (float) left / (dmAt - grace));
        } else {
            int next = Integer.MAX_VALUE;
            int prev = grace;
            for (Map<?, ?> m : plugin.getConfig().getMapList("border.stages")) {
                int at = ((Number) m.get("at")).intValue();
                if (at > el && at < next) next = at;
                if (at <= el && at > prev) prev = at;
            }
            int dm = plugin.getConfig().getInt("border.deathmatch-at", 1890);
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
