package gg.rumours.hunger;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Three abilities per legendary: R-Click, Crouch+R-Click, Crouch+F (armor and bow/hook have their own triggers).
 * Cooldowns are shown as boss bars at the top of the screen.
 */
public class Abilities implements Listener {
    private final HungerPlugin plugin;
    private final Random rnd = new Random();
    private final Map<String, Long> cd = new HashMap<>();
    private final Map<UUID, Long> pact = new HashMap<>(), rage = new HashMap<>(), empow = new HashMap<>(), noFall = new HashMap<>(), lastSneak = new HashMap<>();
    private final Map<UUID, Double> empowBonus = new HashMap<>();
    private final Map<UUID, java.util.ArrayDeque<Object[]>> history = new HashMap<>();
    private final Map<UUID, BossBar[]> bars = new HashMap<>();
    private final Map<UUID, String> barsFor = new HashMap<>();
    private final NamespacedKey meteorKey;
    private static final Set<String> ARMOR = Set.of("hermes_boots", "guardian_chestplate");

    public Abilities(HungerPlugin plugin) {
        this.plugin = plugin;
        this.meteorKey = new NamespacedKey(plugin, "meteor_arrow");
        new BukkitRunnable() {
            int n = 0;
            @Override public void run() { n++; updateBars(); if (n % 5 == 0) flightTick(); if (n % 7 == 0) snapshots(); }
        }.runTaskTimer(plugin, 20L, 3L);
    }

    // ================= helpers =================
    private AbilityData.Ab ab(String id, int slot) { AbilityData.Ab[] a = AbilityData.DEF.get(id); return a == null ? null : a[slot]; }
    private static String ck(Player p, String id, int slot) { return p.getUniqueId() + id + slot; }
    private long left(Player p, String id, int slot) { return Math.max(0, cd.getOrDefault(ck(p, id, slot), 0L) - System.currentTimeMillis()); }
    public boolean ready(Player p, String id, int slot) { return left(p, id, slot) <= 0; }

    /** Checks the cooldown and starts it. Shows a short message if still cooling down. */
    public boolean fire(Player p, String id, int slot) {
        AbilityData.Ab a = ab(id, slot);
        if (a == null) return false;
        long l = left(p, id, slot);
        if (l > 0) {
            p.sendActionBar(Util.comp("&c" + a.name() + " recharging: &f" + String.format("%.1f", l / 1000.0) + "s"));
            return false;
        }
        cd.put(ck(p, id, slot), System.currentTimeMillis() + (long) (a.cd() * 1000L * cdScale(p)));
        p.sendActionBar(Util.comp("&6&l" + a.name().toUpperCase()));
        return true;
    }

    private Game game(Player p) { return plugin.games().byPlayer(p.getUniqueId()); }

    private boolean canHurt(Player p, LivingEntity t) {
        if (t.equals(p) || t.isDead()) return false;
        if (t instanceof Player tp) {
            if (tp.getGameMode() == GameMode.SPECTATOR) return false;
            Game g = game(p);
            if (g == null) return true;
            return g.alive.contains(tp.getUniqueId()) && (g.state == Game.State.FIGHT || g.state == Game.State.DEATHMATCH) && !g.sameTeam(p, tp);
        }
        return t instanceof Monster;
    }

    private List<LivingEntity> foes(Player p, Location c, double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity t : c.getWorld().getNearbyLivingEntities(c, r)) if (canHurt(p, t) && t.getLocation().distance(c) <= r + 0.5) out.add(t);
        return out;
    }

    private List<Player> friends(Player p, Location c, double r) {
        List<Player> out = new ArrayList<>();
        out.add(p);
        Game g = game(p);
        if (g == null) return out;
        for (Player t : c.getWorld().getPlayers()) {
            if (t.equals(p) || !g.alive.contains(t.getUniqueId()) || !g.sameTeam(p, t)) continue;
            if (t.getLocation().distance(c) <= r) out.add(t);
        }
        return out;
    }

    /** Legendary tier from kills this match: I (0-1), II (2-3), III (4+). */
    public int tier(Player p) {
        Game g = game(p);
        int k = g == null ? 0 : g.kills.getOrDefault(p.getUniqueId(), 0);
        return k >= 4 ? 3 : k >= 2 ? 2 : 1;
    }
    private double cdScale(Player p) { int t = tier(p); return t == 3 ? 0.7 : t == 2 ? 0.85 : 1.0; }
    public void onKill(Player killer, int kills) {
        if (kills != 2 && kills != 4) return;
        int t = kills == 2 ? 2 : 3;
        killer.sendActionBar(Util.comp("&6&l\u2605 LEGENDARY TIER " + (t == 2 ? "II" : "III") + " &7- stronger abilities, faster cooldowns"));
        killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, t == 2 ? 1.2f : 1.7f);
        killer.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, killer.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.3);
    }
    private void hurt(Player p, LivingEntity t, double dmg) { t.damage(dmg * (1 + 0.15 * (tier(p) - 1)), p); }

    private LivingEntity aim(Player p, double range) {
        RayTraceResult r = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), range, 1.3,
                e -> e instanceof LivingEntity le && canHurt(p, le));
        return r == null ? null : (LivingEntity) r.getHitEntity();
    }

    private LivingEntity aimOrNearest(Player p, double range) {
        LivingEntity t = aim(p, range);
        if (t != null) return t;
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : foes(p, p.getLocation(), range * 0.6)) {
            double d = e.getLocation().distanceSquared(p.getLocation());
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    private Location aimPoint(Player p, double range) {
        RayTraceResult r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), range);
        if (r != null && r.getHitPosition() != null) return r.getHitPosition().toLocation(p.getWorld());
        return p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(range));
    }

    private void ring(Location c, double r, Particle pt, int n, Object data) {
        for (int i = 0; i < n; i++) {
            double a = i * 2 * Math.PI / n;
            Location l = c.clone().add(Math.cos(a) * r, 0.15, Math.sin(a) * r);
            if (data == null) c.getWorld().spawnParticle(pt, l, 1, 0, 0, 0, 0.01);
            else c.getWorld().spawnParticle(pt, l, 1, 0, 0, 0, 0, data);
        }
    }

    private void sound(Location l, Sound s, float v, float pitch) { l.getWorld().playSound(l, s, v, pitch); }
    private void effect(LivingEntity t, PotionEffectType type, int ticks, int amp) { t.addPotionEffect(new PotionEffect(type, ticks, amp)); }
    private void noFall(Player p, int ms) { noFall.put(p.getUniqueId(), System.currentTimeMillis() + ms); }
    private void knock(Player from, LivingEntity t, double h, double y) {
        Vector v = t.getLocation().toVector().subtract(from.getLocation().toVector()).setY(0);
        if (v.lengthSquared() < 0.0001) v = from.getLocation().getDirection().setY(0);
        t.setVelocity(v.normalize().multiply(h).setY(y));
    }
    private boolean grounded(Player p) { return p.isOnGround(); }

    // ================= trigger events =================
    private String heldWeapon(Player p) {
        String id = plugin.legend().idOf(p.getInventory().getItemInMainHand());
        return id != null && AbilityData.DEF.containsKey(id) && !ARMOR.contains(id) ? id : null;
    }
    private boolean wearing(Player p, String id) {
        return id.equals(plugin.legend().idOf(p.getInventory().getBoots())) || id.equals(plugin.legend().idOf(p.getInventory().getChestplate()));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        String id = heldWeapon(p);
        if (id == null) return;
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && !p.isSneaking() && e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable()) return;
        boolean special = id.equals("phoenix_bow") || id.equals("grapple_hook");
        if (special && !p.isSneaking()) return; // vanilla draw / cast
        e.setCancelled(true);
        activate(p, id, p.isSneaking() ? 1 : 0);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!p.isSneaking()) return;
        String id = heldWeapon(p);
        if (id != null) { e.setCancelled(true); activate(p, id, 2); return; }
        if (wearing(p, "guardian_chestplate")) { e.setCancelled(true); activate(p, "guardian_chestplate", 2); }
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        if (!e.isSneaking()) return;
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        long last = lastSneak.getOrDefault(p.getUniqueId(), 0L);
        lastSneak.put(p.getUniqueId(), now);
        if (!p.isOnGround() && wearing(p, "hermes_boots")) { activate(p, "hermes_boots", 1); return; }
        if (now - last < 380 && wearing(p, "guardian_chestplate")) activate(p, "guardian_chestplate", 0);
    }

    @EventHandler
    public void onJump(PlayerJumpEvent e) {
        Player p = e.getPlayer();
        if (p.isSneaking() && wearing(p, "hermes_boots")) activate(p, "hermes_boots", 2);
    }

    @EventHandler
    public void onFlight(PlayerToggleFlightEvent e) {
        Player p = e.getPlayer();
        if (!e.isFlying() || p.getGameMode() != GameMode.SURVIVAL || !wearing(p, "hermes_boots")) return;
        Game g = game(p);
        if (g != null && "double_jump".equals(g.mutation)) return;
        e.setCancelled(true);
        p.setFlying(false);
        p.setAllowFlight(false);
        activate(p, "hermes_boots", 0);
    }

    private void flightTick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() != GameMode.SURVIVAL) continue;
            Game g = game(p);
            if (g == null || !g.active()) continue;
            if ("double_jump".equals(g.mutation)) continue;
            boolean boots = wearing(p, "hermes_boots");
            if (boots && ready(p, "hermes_boots", 0)) { if (!p.getAllowFlight()) p.setAllowFlight(true); }
            else if (p.getAllowFlight() && !p.isFlying()) p.setAllowFlight(false);
        }
    }

    public void activate(Player p, String id, int slot) {
        Game g = game(p);
        if (g != null && !g.active()) { p.sendActionBar(Util.comp("&7Abilities work during a match")); return; }
        if (g != null && !g.alive.contains(p.getUniqueId())) return;
        if (id.equals("guardian_chestplate") && slot == 1) { if (!fire(p, id, 1)) return; lastStand(p); return; }
        if (!fire(p, id, slot)) return;
        switch (id) {
            case "ember_blade" -> ember(p, slot);
            case "frost_axe" -> frost(p, slot);
            case "vampire_dagger" -> vampire(p, slot);
            case "thunder_staff" -> thunder(p, slot);
            case "shadow_blade" -> shadow(p, slot);
            case "gravity_hammer" -> hammer(p, slot);
            case "phoenix_bow" -> bow(p, slot);
            case "hermes_boots" -> hermes(p, slot);
            case "guardian_chestplate" -> guardian(p, slot);
            case "venom_dagger" -> venom(p, slot);
            case "grapple_hook" -> grapple(p, slot);
            case "life_staff" -> life(p, slot);
            case "void_orb" -> voidOrb(p, slot);
            case "berserker_axe" -> berserker(p, slot);
            case "storm_trident" -> trident(p, slot);
            case "blood_scythe" -> scythe(p, slot);
            case "chrono_clock" -> chrono(p, slot);
            case "wraith_cloak" -> wraith(p, slot);
            case "titan_gauntlet" -> titan(p, slot);
            case "spirit_lantern" -> lantern(p, slot);
            default -> { }
        }
    }

    // ================= ember blade =================
    private void ember(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                Vector d = o.getDirection().setY(0).normalize();
                for (int a = -50; a <= 50; a += 10) for (double r = 1.2; r <= 4.5; r += 0.7) {
                    Vector v = d.clone().rotateAroundY(Math.toRadians(a)).multiply(r);
                    w.spawnParticle(Particle.FLAME, o.clone().add(v).add(0, 1.1, 0), 2, 0.05, 0.1, 0.05, 0.01);
                }
                w.spawnParticle(Particle.SWEEP_ATTACK, o.clone().add(d.clone().multiply(2)).add(0, 1.2, 0), 3, 0.8, 0.2, 0.8, 0);
                sound(o, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.7f);
                sound(o, Sound.ITEM_FIRECHARGE_USE, 1f, 1f);
                for (LivingEntity t : foes(p, o, 5)) {
                    Vector to = t.getLocation().toVector().subtract(o.toVector()).setY(0);
                    if (to.lengthSquared() > 0.01 && d.angle(to.normalize()) > Math.toRadians(55)) continue;
                    hurt(p, t, 7); t.setFireTicks(100);
                }
            }
            case 1 -> {
                Set<UUID> hit = new HashSet<>();
                sound(o, Sound.ENTITY_BLAZE_SHOOT, 1.2f, 0.6f);
                new BukkitRunnable() {
                    int t = 1;
                    @Override public void run() {
                        double r = t * 1.0;
                        ring(o, r, Particle.FLAME, (int) (r * 10) + 8, null);
                        ring(o, r - 0.5, Particle.SMOKE, (int) (r * 6) + 6, null);
                        for (LivingEntity e : foes(p, o, r + 0.8)) {
                            if (e.getLocation().distance(o) < r - 1.5 || !hit.add(e.getUniqueId())) continue;
                            hurt(p, e, 8); e.setFireTicks(120); knock(p, e, 1.1, 0.5);
                        }
                        if (t++ >= 8) cancel();
                    }
                }.runTaskTimer(plugin, 0L, 2L);
            }
            default -> {
                noFall(p, 6000);
                p.setVelocity(o.getDirection().setY(0).normalize().multiply(1.5).setY(0.95));
                sound(o, Sound.ENTITY_BLAZE_SHOOT, 1f, 1.3f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (!p.isOnline() || t++ > 70) { cancel(); return; }
                        Location l = p.getLocation();
                        w.spawnParticle(Particle.FLAME, l, 8, 0.3, 0.1, 0.3, 0.02);
                        w.spawnParticle(Particle.LAVA, l, 2, 0.3, 0.1, 0.3, 0);
                        if (t > 6 && grounded(p)) {
                            w.spawnParticle(Particle.EXPLOSION_EMITTER, l, 1);
                            w.spawnParticle(Particle.FLAME, l, 120, 2.5, 0.5, 2.5, 0.15);
                            sound(l, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.8f);
                            for (LivingEntity e : foes(p, l, 5)) { hurt(p, e, 10); e.setFireTicks(120); knock(p, e, 0.9, 0.7); }
                            cancel();
                        }
                    }
                }.runTaskTimer(plugin, 2L, 1L);
            }
        }
    }

    // ================= frost axe =================
    private void frost(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                Location eye = p.getEyeLocation();
                Vector d = eye.getDirection();
                Set<UUID> hit = new HashSet<>();
                sound(o, Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        for (int k = 0; k < 2; k++) {
                            Location l = eye.clone().add(d.clone().multiply(1 + (t * 2 + k) * 0.8));
                            if (!l.getBlock().isPassable() || t > 9) { cancel(); return; }
                            w.spawnParticle(Particle.SNOWFLAKE, l, 12, 0.5, 0.5, 0.5, 0.02);
                            w.spawnParticle(Particle.DUST, l, 6, 0.4, 0.4, 0.4, 0, new Particle.DustOptions(Color.fromRGB(150, 220, 255), 1.6f));
                            for (LivingEntity e : foes(p, l, 1.7)) if (hit.add(e.getUniqueId())) {
                                hurt(p, e, 6); effect(e, PotionEffectType.SLOWNESS, 60, 2); e.setFreezeTicks(160);
                                sound(l, Sound.BLOCK_GLASS_BREAK, 1f, 1.4f);
                            }
                        }
                        t++;
                    }
                }.runTaskTimer(plugin, 0L, 1L);
            }
            case 1 -> {
                LivingEntity target = aimOrNearest(p, 20);
                for (LivingEntity e : foes(p, o, 7)) { effect(e, PotionEffectType.SLOWNESS, 70, 6); effect(e, PotionEffectType.JUMP_BOOST, 70, 128); e.setFreezeTicks(140); }
                if (target == null) { sound(o, Sound.BLOCK_GLASS_BREAK, 1f, 0.5f); return; }
                effect(target, PotionEffectType.SLOWNESS, 70, 6);
                effect(target, PotionEffectType.JUMP_BOOST, 70, 128);
                Location c = target.getLocation();
                Map<Location, org.bukkit.block.data.BlockData> saved = new HashMap<>();
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 2; dy++) {
                    if (dx == 0 && dz == 0 && dy < 2) continue;
                    if (Math.abs(dx) != 1 && Math.abs(dz) != 1 && dy < 2) continue;
                    Block b = w.getBlockAt(c.getBlockX() + dx, c.getBlockY() + dy, c.getBlockZ() + dz);
                    if (b.getType().isAir()) { saved.put(b.getLocation(), b.getBlockData()); b.setType(Material.ICE); }
                }
                w.spawnParticle(Particle.SNOWFLAKE, c.clone().add(0, 1, 0), 80, 1, 1, 1, 0.1);
                sound(c, Sound.BLOCK_GLASS_BREAK, 1.2f, 0.5f);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    for (Map.Entry<Location, org.bukkit.block.data.BlockData> en : saved.entrySet()) {
                        Block b = en.getKey().getBlock();
                        if (b.getType() == Material.ICE) b.setBlockData(en.getValue());
                    }
                    w.spawnParticle(Particle.SNOWFLAKE, c.clone().add(0, 1, 0), 60, 1, 1, 1, 0.1);
                }, 70L);
            }
            default -> {
                sound(o, Sound.ENTITY_PLAYER_HURT_FREEZE, 1f, 0.5f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (!p.isOnline() || t >= 40) { cancel(); return; }
                        for (int i = 0; i < 25; i++) {
                            double a = rnd.nextDouble() * Math.PI * 2, r = rnd.nextDouble() * 9;
                            w.spawnParticle(Particle.SNOWFLAKE, o.clone().add(Math.cos(a) * r, rnd.nextDouble() * 4, Math.sin(a) * r), 1, 0, 0, 0, 0.02);
                        }
                        ring(o, 9, Particle.CLOUD, 36, null);
                        for (LivingEntity e : foes(p, o, 9)) {
                            effect(e, PotionEffectType.SLOWNESS, 30, 1); e.setFreezeTicks(60);
                            if (t % 4 == 0) hurt(p, e, 2.5);
                        }
                        for (Player f : friends(p, o, 9)) effect(f, PotionEffectType.SPEED, 30, 0);
                        t++;
                    }
                }.runTaskTimer(plugin, 0L, 5L);
            }
        }
    }

    // ================= vampire dagger =================
    private void vampire(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        Particle.DustOptions red = new Particle.DustOptions(Color.fromRGB(150, 0, 20), 1.6f);
        switch (slot) {
            case 0 -> {
                LivingEntity t = aimOrNearest(p, 12);
                Vector d = t == null ? o.getDirection() : t.getLocation().toVector().subtract(o.toVector());
                d.setY(0.15).normalize();
                p.setVelocity(d.multiply(2.0));
                sound(o, Sound.ENTITY_BAT_TAKEOFF, 1f, 0.6f);
                new BukkitRunnable() {
                    int k = 0;
                    @Override public void run() {
                        w.spawnParticle(Particle.DUST, p.getLocation().add(0, 1, 0), 12, 0.3, 0.5, 0.3, 0, red);
                        if (k++ >= 7) {
                            for (LivingEntity e : foes(p, p.getLocation(), 3.2)) { hurt(p, e, 7); p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + 4)); w.spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 4, 0.3, 0.2, 0.3, 0); break; }
                            cancel();
                        }
                    }
                }.runTaskTimer(plugin, 0L, 1L);
            }
            case 1 -> {
                pact.put(p.getUniqueId(), System.currentTimeMillis() + 8000);
                effect(p, PotionEffectType.SPEED, 160, 1);
                ring(o, 1.6, Particle.DUST, 30, red);
                sound(o, Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.8f);
            }
            default -> {
                sound(o, Sound.ENTITY_WARDEN_HEARTBEAT, 1.5f, 1f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (!p.isOnline() || t++ >= 6) { cancel(); return; }
                        for (LivingEntity e : foes(p, p.getLocation(), 10)) {
                            hurt(p, e, 1.5);
                            w.spawnParticle(Particle.DUST, e.getLocation().add(0, 1, 0), 14, 0.3, 0.6, 0.3, 0, red);
                            p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + 0.75));
                        }
                    }
                }.runTaskTimer(plugin, 10L, 20L);
            }
        }
    }

    // ================= thunder staff =================
    private void bolt(Player p, Location l, double dmg, double r) {
        l.getWorld().strikeLightningEffect(l);
        l.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, l, 40, 1, 1, 1, 0.3);
        for (LivingEntity e : foes(p, l, r)) hurt(p, e, dmg);
    }

    private void thunder(Player p, int slot) {
        switch (slot) {
            case 0 -> {
                bolt(p, aimPoint(p, 35), 9, 3);
                sound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1f, 1.2f);
            }
            case 1 -> {
                LivingEntity cur = aimOrNearest(p, 25);
                if (cur == null) { p.sendActionBar(Util.comp("&7No target")); cd.remove(ck(p, "thunder_staff", 1)); return; }
                Set<UUID> hit = new HashSet<>();
                Location from = p.getEyeLocation();
                for (int i = 0; i < 5 && cur != null; i++) {
                    hit.add(cur.getUniqueId());
                    Location to = cur.getLocation().add(0, 1, 0);
                    Vector v = to.toVector().subtract(from.toVector());
                    double len = v.length();
                    v.normalize();
                    for (double k = 0; k < len; k += 0.5) p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, from.clone().add(v.clone().multiply(k)), 2, 0.05, 0.05, 0.05, 0);
                    cur.getWorld().strikeLightningEffect(cur.getLocation());
                    hurt(p, cur, 7);
                    from = to;
                    LivingEntity next = null;
                    double bd = 9 * 9;
                    for (LivingEntity e : foes(p, cur.getLocation(), 9)) {
                        if (hit.contains(e.getUniqueId())) continue;
                        double d = e.getLocation().distanceSquared(cur.getLocation());
                        if (d < bd) { bd = d; next = e; }
                    }
                    cur = next;
                }
                sound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 1.4f);
            }
            default -> {
                Location c = aimPoint(p, 30);
                sound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.5f, 0.8f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t++ >= 14) { cancel(); return; }
                        double a = rnd.nextDouble() * Math.PI * 2, r = rnd.nextDouble() * 8;
                        Location l = c.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r);
                        l.setY(l.getWorld().getHighestBlockYAt(l) + 1);
                        bolt(p, l, 6, 3);
                    }
                }.runTaskTimer(plugin, 0L, 10L);
            }
        }
    }

    // ================= shadow blade =================
    private void shadow(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                LivingEntity t = aimOrNearest(p, 22);
                Location dest;
                if (t != null) {
                    Vector back = t.getLocation().getDirection().setY(0).normalize().multiply(-1.6);
                    dest = t.getLocation().add(back);
                    dest.setDirection(t.getLocation().toVector().subtract(dest.toVector()));
                } else {
                    dest = o.clone();
                    Vector d = o.getDirection().setY(0).normalize();
                    for (int i = 1; i <= 20; i++) {
                        Location tt = o.clone().add(d.clone().multiply(i * 0.5));
                        if (!tt.getBlock().isPassable() || !tt.clone().add(0, 1, 0).getBlock().isPassable()) break;
                        dest = tt;
                    }
                }
                w.spawnParticle(Particle.PORTAL, o.clone().add(0, 1, 0), 60, 0.3, 0.8, 0.3, 0.5);
                p.teleport(dest);
                w.spawnParticle(Particle.SMOKE, dest.clone().add(0, 1, 0), 40, 0.3, 0.8, 0.3, 0.05);
                sound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.3f);
                effect(p, PotionEffectType.INVISIBILITY, 60, 0);
                empow.put(p.getUniqueId(), System.currentTimeMillis() + 3500);
                empowBonus.put(p.getUniqueId(), 6.0);
            }
            case 1 -> {
                effect(p, PotionEffectType.INVISIBILITY, 160, 0);
                effect(p, PotionEffectType.SPEED, 160, 1);
                empow.put(p.getUniqueId(), System.currentTimeMillis() + 8000);
                empowBonus.put(p.getUniqueId(), 8.0);
                w.spawnParticle(Particle.SMOKE, o.clone().add(0, 1, 0), 80, 0.5, 1, 0.5, 0.05);
                sound(o, Sound.ENTITY_PHANTOM_AMBIENT, 1f, 0.6f);
            }
            default -> {
                effect(p, PotionEffectType.SPEED, 100, 2);
                for (LivingEntity e : foes(p, o, 12)) { effect(e, PotionEffectType.BLINDNESS, 100, 0); effect(e, PotionEffectType.SLOWNESS, 100, 0); effect(e, PotionEffectType.DARKNESS, 100, 0); }
                new BukkitRunnable() {
                    int t = 1;
                    @Override public void run() {
                        ring(o, t * 1.5, Particle.SMOKE, 40, null);
                        ring(o, t * 1.5, Particle.PORTAL, 30, null);
                        if (t++ >= 8) cancel();
                    }
                }.runTaskTimer(plugin, 0L, 2L);
                sound(o, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8f, 0.5f);
            }
        }
    }

    // ================= gravity hammer =================
    private void hammer(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                w.spawnParticle(Particle.EXPLOSION, o, 4, 1.5, 0.2, 1.5, 0);
                for (int r = 1; r <= 6; r++) ring(o, r, Particle.CLOUD, r * 8, null);
                sound(o, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.6f);
                for (LivingEntity e : foes(p, o, 6)) { hurt(p, e, 9); knock(p, e, 0.9, 1.0); }
            }
            case 1 -> {
                Location c = aimPoint(p, 20);
                sound(c, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.5f, 0.6f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t >= 12) {
                            w.spawnParticle(Particle.EXPLOSION_EMITTER, c, 1);
                            sound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.5f);
                            for (LivingEntity e : foes(p, c, 5)) { hurt(p, e, 6); effect(e, PotionEffectType.SLOWNESS, 40, 2); }
                            cancel();
                            return;
                        }
                        ring(c, 8 - t * 0.5, Particle.REVERSE_PORTAL, 30, null);
                        w.spawnParticle(Particle.PORTAL, c, 30, 0.5, 0.5, 0.5, 0.5);
                        for (LivingEntity e : foes(p, c, 12)) {
                            Vector v = c.toVector().subtract(e.getLocation().toVector());
                            if (v.lengthSquared() > 1) e.setVelocity(v.normalize().multiply(0.9).setY(0.15));
                        }
                        t++;
                    }
                }.runTaskTimer(plugin, 0L, 5L);
            }
            default -> {
                noFall(p, 9000);
                p.setVelocity(new Vector(0, 2.3, 0));
                sound(o, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.2f, 0.6f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (!p.isOnline() || t++ > 100) { cancel(); return; }
                        Location l = p.getLocation();
                        w.spawnParticle(Particle.FLAME, l, 6, 0.3, 0.1, 0.3, 0.02);
                        if (t > 22 && !grounded(p)) {
                            Vector d = l.getDirection().setY(0).normalize().multiply(0.35);
                            p.setVelocity(d.setY(-2.4));
                        }
                        if (t > 25 && grounded(p)) {
                            w.spawnParticle(Particle.EXPLOSION_EMITTER, l, 2, 1, 0.2, 1, 0);
                            for (int r = 1; r <= 6; r++) ring(l, r, Particle.FLAME, r * 8, null);
                            sound(l, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.5f);
                            for (LivingEntity e : foes(p, l, 6)) { hurt(p, e, 14); knock(p, e, 1.0, 1.1); }
                            cancel();
                        }
                    }
                }.runTaskTimer(plugin, 5L, 1L);
            }
        }
    }

    // ================= phoenix bow =================
    /** Called from LegendaryItems when the phoenix bow shoots. */
    public void bowShot(Player p, Entity proj) {
        if (!ready(p, "phoenix_bow", 0)) return;
        if (!fire(p, "phoenix_bow", 0)) return;
        proj.getPersistentDataContainer().set(meteorKey, PersistentDataType.BYTE, (byte) 1);
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!proj.isValid() || t++ > 100) { cancel(); return; }
                Location l = proj.getLocation();
                l.getWorld().spawnParticle(Particle.FLAME, l, 6, 0.1, 0.1, 0.1, 0.02);
                l.getWorld().spawnParticle(Particle.LAVA, l, 1, 0.1, 0.1, 0.1, 0);
                l.getWorld().spawnParticle(Particle.SMOKE, l, 3, 0.1, 0.1, 0.1, 0.01);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    @EventHandler
    public void onMeteorHit(ProjectileHitEvent e) {
        Projectile pr = e.getEntity();
        if (!pr.getPersistentDataContainer().has(meteorKey, PersistentDataType.BYTE)) return;
        if (!(pr.getShooter() instanceof Player p)) return;
        Location l = pr.getLocation();
        World w = l.getWorld();
        w.spawnParticle(Particle.EXPLOSION_EMITTER, l, 1);
        w.spawnParticle(Particle.FLAME, l, 150, 2.5, 1, 2.5, 0.15);
        w.spawnParticle(Particle.LAVA, l, 30, 2, 0.5, 2, 0);
        sound(l, Sound.ENTITY_GENERIC_EXPLODE, 1.3f, 0.9f);
        for (LivingEntity t : foes(p, l, 4)) { hurt(p, t, 9); t.setFireTicks(160); knock(p, t, 0.6, 0.8); }
        pr.remove();
    }

    private void bow(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        if (slot == 1) {
            Location c = aimPoint(p, 45);
            sound(c, Sound.ENTITY_BLAZE_SHOOT, 1.5f, 0.6f);
            ring(c, 7, Particle.FLAME, 50, null);
            List<Arrow> arrows = new ArrayList<>();
            new BukkitRunnable() {
                int t = 0;
                @Override public void run() {
                    if (t++ >= 40) {
                        Bukkit.getScheduler().runTaskLater(plugin, () -> { for (Arrow a : arrows) if (a.isValid()) a.remove(); }, 80L);
                        cancel();
                        return;
                    }
                    double a = rnd.nextDouble() * Math.PI * 2, r = rnd.nextDouble() * 7;
                    Location s = c.clone().add(Math.cos(a) * r, 20, Math.sin(a) * r);
                    Arrow ar = w.spawn(s, Arrow.class);
                    ar.setShooter(p);
                    ar.setVelocity(new Vector(0, -2.4, 0));
                    ar.setFireTicks(200);
                    ar.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                    ar.setDamage(5.0);
                    arrows.add(ar);
                }
            }.runTaskTimer(plugin, 0L, 1L);
        } else {
            noFall(p, 9000);
            for (LivingEntity e : foes(p, o, 5)) { hurt(p, e, 6); e.setFireTicks(100); knock(p, e, 0.7, 0.6); }
            p.setVelocity(o.getDirection().setY(0).normalize().multiply(0.6).setY(1.7));
            effect(p, PotionEffectType.SLOW_FALLING, 160, 0);
            effect(p, PotionEffectType.STRENGTH, 160, 0);
            effect(p, PotionEffectType.SPEED, 160, 0);
            sound(o, Sound.ENTITY_BLAZE_SHOOT, 1.2f, 0.7f);
            w.spawnParticle(Particle.EXPLOSION, o, 3, 1, 0.2, 1, 0);
            new BukkitRunnable() {
                int t = 0;
                @Override public void run() {
                    if (!p.isOnline() || t++ > 30) { cancel(); return; }
                    Location l = p.getLocation();
                    w.spawnParticle(Particle.FLAME, l, 14, 0.8, 0.3, 0.8, 0.04);
                    w.spawnParticle(Particle.LAVA, l, 2, 0.6, 0.3, 0.6, 0);
                }
            }.runTaskTimer(plugin, 0L, 1L);
        }
    }

    // ================= hermes boots =================
    private void hermes(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                noFall(p, 4000);
                p.setVelocity(o.getDirection().multiply(0.75).setY(0.95));
                w.spawnParticle(Particle.CLOUD, o, 25, 0.3, 0.1, 0.3, 0.05);
                sound(o, Sound.ENTITY_BAT_TAKEOFF, 1f, 1.5f);
            }
            case 1 -> {
                noFall(p, 6000);
                p.setVelocity(new Vector(0, -2.6, 0));
                sound(o, Sound.ENTITY_ENDER_DRAGON_FLAP, 1f, 1.5f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (!p.isOnline() || t++ > 80) { cancel(); return; }
                        w.spawnParticle(Particle.CLOUD, p.getLocation(), 6, 0.2, 0.2, 0.2, 0.05);
                        if (t > 2 && grounded(p)) {
                            Location l = p.getLocation();
                            for (int r = 1; r <= 5; r++) ring(l, r, Particle.CLOUD, r * 8, null);
                            sound(l, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.3f);
                            for (LivingEntity e : foes(p, l, 5)) { hurt(p, e, 7); knock(p, e, 0.8, 0.8); }
                            cancel();
                        }
                    }
                }.runTaskTimer(plugin, 2L, 1L);
            }
            default -> {
                noFall(p, 6000);
                p.setVelocity(o.getDirection().setY(0).normalize().multiply(2.2).setY(0.85));
                sound(o, Sound.ENTITY_PHANTOM_FLAP, 1f, 1.2f);
                Set<UUID> hit = new HashSet<>();
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (!p.isOnline() || t++ > 18) { cancel(); return; }
                        Location l = p.getLocation();
                        w.spawnParticle(Particle.CLOUD, l, 10, 0.4, 0.2, 0.4, 0.05);
                        w.spawnParticle(Particle.CRIT, l, 6, 0.4, 0.4, 0.4, 0.2);
                        for (LivingEntity e : foes(p, l, 2)) if (hit.add(e.getUniqueId())) { hurt(p, e, 4); knock(p, e, 1.0, 0.5); }
                    }
                }.runTaskTimer(plugin, 0L, 1L);
            }
        }
    }

    // ================= guardian plate =================
    private void guardian(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        if (slot == 0) {
            Particle.DustOptions g = new Particle.DustOptions(Color.fromRGB(60, 220, 100), 1.6f);
            for (int r = 1; r <= 5; r++) ring(o, r, Particle.DUST, r * 8, g);
            sound(o, Sound.BLOCK_ANVIL_LAND, 1f, 0.7f);
            for (LivingEntity e : foes(p, o, 5)) { hurt(p, e, 5); knock(p, e, 1.3, 0.5); }
        } else {
            effect(p, PotionEffectType.RESISTANCE, 120, 3);
            effect(p, PotionEffectType.ABSORPTION, 140, 2);
            sound(o, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.2f);
            Particle.DustOptions g = new Particle.DustOptions(Color.fromRGB(80, 255, 140), 1.3f);
            new BukkitRunnable() {
                int t = 0;
                @Override public void run() {
                    if (!p.isOnline() || t++ >= 24) { cancel(); return; }
                    Location c = p.getLocation();
                    for (int i = 0; i < 40; i++) {
                        Vector v = new Vector(rnd.nextGaussian(), Math.abs(rnd.nextGaussian()), rnd.nextGaussian()).normalize().multiply(3.2);
                        w.spawnParticle(Particle.DUST, c.clone().add(v), 1, 0, 0, 0, 0, g);
                    }
                    for (LivingEntity e : foes(p, c, 3.6)) {
                        Vector v = e.getLocation().toVector().subtract(c.toVector()).setY(0);
                        if (v.lengthSquared() > 0.01) e.setVelocity(v.normalize().multiply(0.9).setY(0.2));
                    }
                    for (Player f : friends(p, c, 3.2)) if (!f.equals(p)) effect(f, PotionEffectType.RESISTANCE, 30, 1);
                }
            }.runTaskTimer(plugin, 0L, 5L);
        }
    }

    private void lastStand(Player p) {
        Location o = p.getLocation();
        p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + 14));
        effect(p, PotionEffectType.RESISTANCE, 100, 2);
        effect(p, PotionEffectType.ABSORPTION, 200, 1);
        o.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, o.clone().add(0, 1, 0), 80, 0.6, 1, 0.6, 0.4);
        for (int r = 1; r <= 6; r++) ring(o, r, Particle.END_ROD, r * 6, null);
        sound(o, Sound.ITEM_TOTEM_USE, 1f, 1f);
        for (LivingEntity e : foes(p, o, 6)) knock(p, e, 1.6, 0.6);
        p.sendActionBar(Util.comp("&a&lLAST STAND"));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLowHp(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (!"guardian_chestplate".equals(plugin.legend().idOf(p.getInventory().getChestplate()))) return;
        Game g = game(p);
        if (g == null || !g.active() || !g.alive.contains(p.getUniqueId())) return;
        double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
        if (p.getHealth() - e.getFinalDamage() > max * 0.3) return;
        activate(p, "guardian_chestplate", 1);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL || !(e.getEntity() instanceof Player p)) return;
        if (noFall.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) e.setCancelled(true);
    }

    // ================= venom dagger =================
    private void venom(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                p.setVelocity(o.getDirection().setY(0).normalize().multiply(1.7).setY(0.2));
                sound(o, Sound.ENTITY_SPIDER_AMBIENT, 1f, 1.6f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        w.spawnParticle(Particle.WITCH, p.getLocation().add(0, 1, 0), 10, 0.3, 0.4, 0.3, 0.05);
                        if (++t >= 5) {
                            for (LivingEntity e : foes(p, p.getLocation(), 3)) {
                                hurt(p, e, 5); effect(e, PotionEffectType.POISON, 120, 2); effect(e, PotionEffectType.NAUSEA, 60, 0);
                                w.spawnParticle(Particle.DUST, e.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0, new Particle.DustOptions(Color.fromRGB(60, 200, 40), 1.5f));
                            }
                            cancel();
                        }
                    }
                }.runTaskTimer(plugin, 0L, 1L);
            }
            case 1 -> {
                Location c = o.clone();
                sound(c, Sound.ENTITY_SPLASH_POTION_BREAK, 1.2f, 0.6f);
                Particle.DustOptions green = new Particle.DustOptions(Color.fromRGB(70, 200, 50), 2f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t++ >= 16) { cancel(); return; }
                        for (int i = 0; i < 30; i++) {
                            double a = rnd.nextDouble() * Math.PI * 2, r = rnd.nextDouble() * 5;
                            w.spawnParticle(Particle.DUST, c.clone().add(Math.cos(a) * r, rnd.nextDouble() * 2, Math.sin(a) * r), 1, 0, 0, 0, 0, green);
                        }
                        w.spawnParticle(Particle.WITCH, c.clone().add(0, 1, 0), 10, 2.5, 0.6, 2.5, 0);
                        for (LivingEntity e : foes(p, c, 5)) { effect(e, PotionEffectType.POISON, 60, 1); effect(e, PotionEffectType.SLOWNESS, 40, 0); }
                    }
                }.runTaskTimer(plugin, 0L, 10L);
            }
            default -> {
                LivingEntity t = aimOrNearest(p, 25);
                if (t == null) { p.sendActionBar(Util.comp("&7No target")); cd.remove(ck(p, "venom_dagger", 2)); return; }
                effect(t, PotionEffectType.SLOWNESS, 160, 3); effect(t, PotionEffectType.WEAKNESS, 160, 1);
                effect(t, PotionEffectType.NAUSEA, 160, 0); effect(t, PotionEffectType.POISON, 160, 1); effect(t, PotionEffectType.GLOWING, 160, 0);
                w.spawnParticle(Particle.WITCH, t.getLocation().add(0, 1, 0), 60, 0.5, 0.8, 0.5, 0.1);
                sound(t.getLocation(), Sound.ENTITY_SPIDER_HURT, 1f, 0.5f);
            }
        }
    }

    // ================= grapple hook =================
    private void grapple(Player p, int slot) {
        Location o = p.getLocation();
        if (slot == 1) {
            LivingEntity t = aim(p, 28);
            if (t == null) { p.sendActionBar(Util.comp("&7No target")); cd.remove(ck(p, "grapple_hook", 1)); return; }
            Vector v = p.getLocation().toVector().subtract(t.getLocation().toVector());
            double len = v.length();
            v.normalize();
            for (double k = 0; k < len; k += 0.6) p.getWorld().spawnParticle(Particle.CRIT, t.getLocation().add(0, 1, 0).add(v.clone().multiply(k)), 1, 0, 0, 0, 0);
            t.setVelocity(v.multiply(Math.min(2.2, 0.8 + len * 0.1)).setY(0.4));
            hurt(p, t, 4);
            sound(o, Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1.2f, 0.6f);
        } else {
            noFall(p, 7000);
            p.setVelocity(o.getDirection().multiply(2.0).setY(Math.max(0.9, o.getDirection().getY() + 0.7)));
            o.getWorld().spawnParticle(Particle.EXPLOSION, o, 2, 0.3, 0.1, 0.3, 0);
            sound(o, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1f);
            new BukkitRunnable() {
                int t = 0;
                @Override public void run() {
                    if (!p.isOnline() || t++ > 25) { cancel(); return; }
                    p.getWorld().spawnParticle(Particle.FIREWORK, p.getLocation(), 4, 0.2, 0.2, 0.2, 0.02);
                }
            }.runTaskTimer(plugin, 0L, 1L);
        }
    }

    // ================= life staff =================
    private void life(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
        switch (slot) {
            case 0 -> {
                for (Player f : friends(p, o, 8)) {
                    f.setHealth(Math.min(f.getAttribute(Attribute.MAX_HEALTH).getValue(), f.getHealth() + 8));
                    effect(f, PotionEffectType.REGENERATION, 100, 1);
                    w.spawnParticle(Particle.HEART, f.getLocation().add(0, 2, 0), 5, 0.4, 0.2, 0.4, 0);
                    w.spawnParticle(Particle.HAPPY_VILLAGER, f.getLocation().add(0, 1, 0), 20, 0.5, 0.8, 0.5, 0);
                }
                for (int r = 1; r <= 8; r++) ring(o, r, Particle.HAPPY_VILLAGER, r * 5, null);
                sound(o, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.6f);
            }
            case 1 -> {
                Location c = o.clone();
                sound(c, Sound.BLOCK_BEACON_POWER_SELECT, 1.2f, 1.2f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t++ >= 16) { cancel(); return; }
                        ring(c, 6, Particle.END_ROD, 40, null);
                        for (double h = 0; h < 4; h += 0.8) w.spawnParticle(Particle.HAPPY_VILLAGER, c.clone().add(0, h, 0), 4, 2.5, 0.2, 2.5, 0);
                        for (Player f : friends(p, c, 6)) {
                            if (f.getLocation().distance(c) > 6.5) continue;
                            effect(f, PotionEffectType.REGENERATION, 40, 2);
                            f.setHealth(Math.min(f.getAttribute(Attribute.MAX_HEALTH).getValue(), f.getHealth() + 1));
                        }
                        for (LivingEntity e : foes(p, c, 6)) { effect(e, PotionEffectType.SLOWNESS, 30, 0); hurt(p, e, 1.5); }
                    }
                }.runTaskTimer(plugin, 0L, 10L);
            }
            default -> {
                PotionEffectType[] bad = {PotionEffectType.POISON, PotionEffectType.WITHER, PotionEffectType.SLOWNESS, PotionEffectType.WEAKNESS,
                        PotionEffectType.BLINDNESS, PotionEffectType.NAUSEA, PotionEffectType.DARKNESS, PotionEffectType.LEVITATION};
                for (Player f : friends(p, o, 12)) {
                    for (PotionEffectType b : bad) f.removePotionEffect(b);
                    f.setFireTicks(0);
                    effect(f, PotionEffectType.ABSORPTION, 240, 1);
                    effect(f, PotionEffectType.RESISTANCE, 200, 0);
                    effect(f, PotionEffectType.REGENERATION, 100, 0);
                    w.spawnParticle(Particle.TOTEM_OF_UNDYING, f.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.3);
                }
                sound(o, Sound.ITEM_TOTEM_USE, 1f, 1.3f);
            }
        }
        if (max < 0) return;
    }


    // ================= 6 new legendaries =================
    private void snapshots() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() != GameMode.SURVIVAL) { history.remove(p.getUniqueId()); continue; }
            java.util.ArrayDeque<Object[]> q = history.computeIfAbsent(p.getUniqueId(), k -> new java.util.ArrayDeque<>());
            q.addLast(new Object[]{p.getLocation().clone(), p.getHealth()});
            while (q.size() > 6) q.removeFirst();
        }
    }

    private void trident(Player p, int slot) {
        World w = p.getWorld();
        switch (slot) {
            case 0 -> {
                Vector dir = p.getEyeLocation().getDirection().normalize();
                noFall(p, 2500);
                p.setVelocity(dir.clone().multiply(2.2).setY(Math.max(0.25, dir.getY() * 1.6)));
                sound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.8f, 1.6f);
                new BukkitRunnable() {
                    int t = 0;
                    final java.util.Set<UUID> hit = new HashSet<>();
                    @Override public void run() {
                        if (t++ >= 8 || !p.isOnline()) { cancel(); return; }
                        w.spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 25, 0.5, 0.6, 0.5, 0.2);
                        w.spawnParticle(Particle.CLOUD, p.getLocation().add(0, 0.5, 0), 6, 0.3, 0.2, 0.3, 0.02);
                        for (LivingEntity e : foes(p, p.getLocation().add(0, 1, 0), 2.2)) {
                            if (!hit.add(e.getUniqueId())) continue;
                            hurt(p, e, 6);
                            effect(e, PotionEffectType.SLOWNESS, 40, 1);
                            w.strikeLightningEffect(e.getLocation());
                        }
                    }
                }.runTaskTimer(plugin, 1L, 2L);
            }
            case 1 -> {
                Location c = aimPoint(p, 30);
                sound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 1.3f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t++ >= 8 || !p.isOnline()) { cancel(); return; }
                        ring(c, 7, Particle.CLOUD, 40, null);
                        for (int i = 0; i < 2; i++) {
                            Location l = c.clone().add((rnd.nextDouble() - 0.5) * 12, 0, (rnd.nextDouble() - 0.5) * 12);
                            l.setY(w.getHighestBlockYAt(l) + 1);
                            bolt(p, l, 6, 2.5);
                        }
                    }
                }.runTaskTimer(plugin, 0L, 10L);
            }
            default -> {
                Location o = p.getLocation();
                effect(p, PotionEffectType.SPEED, 120, 1);
                for (int r = 1; r <= 8; r++) ring(o, r, Particle.ELECTRIC_SPARK, r * 6, null);
                for (LivingEntity e : foes(p, o, 8)) {
                    e.setVelocity(new Vector(0, 1.1, 0));
                    hurt(p, e, 4);
                    Bukkit.getScheduler().runTaskLater(plugin, () -> { if (!e.isDead()) bolt(p, e.getLocation(), 6, 1.5); }, 12L);
                }
                sound(o, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2f, 0.8f);
            }
        }
    }

    private void scythe(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                Vector dir = p.getEyeLocation().getDirection().setY(0).normalize();
                int n = 0;
                for (LivingEntity e : foes(p, o, 5)) {
                    Vector to = e.getLocation().toVector().subtract(o.toVector()).setY(0);
                    if (to.lengthSquared() > 0 && to.normalize().dot(dir) < 0.2) continue;
                    hurt(p, e, 7);
                    if (n++ < 3) p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + 3));
                }
                for (int i = -2; i <= 2; i++) {
                    Vector side = dir.clone().rotateAroundY(i * 0.4).multiply(3);
                    w.spawnParticle(Particle.SWEEP_ATTACK, p.getEyeLocation().add(side), 1, 0, 0, 0, 0);
                    w.spawnParticle(Particle.DUST, p.getEyeLocation().add(side), 8, 0.2, 0.2, 0.2, 0, new Particle.DustOptions(Color.fromRGB(180, 10, 40), 1.5f));
                }
                sound(o, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.7f);
            }
            case 1 -> {
                LivingEntity t = aimOrNearest(p, 20);
                if (t == null) { p.sendActionBar(Util.comp("&7No target")); cd.remove(ck(p, "blood_scythe", 1)); return; }
                Vector v = p.getLocation().toVector().subtract(t.getLocation().toVector()).normalize().multiply(1.7).setY(0.45);
                t.setVelocity(v);
                hurt(p, t, 5);
                effect(t, PotionEffectType.SLOWNESS, 50, 1);
                Vector line = t.getLocation().toVector().subtract(p.getEyeLocation().toVector());
                double len = line.length();
                line.normalize();
                for (double d = 0; d < len; d += 0.6) w.spawnParticle(Particle.SOUL, p.getEyeLocation().add(line.clone().multiply(d)), 1, 0, 0, 0, 0);
                sound(o, Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1f, 0.6f);
            }
            default -> {
                sound(o, Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.6f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t++ >= 10 || !p.isOnline()) { cancel(); return; }
                        Location c = p.getLocation();
                        ring(c, 8, Particle.SOUL_FIRE_FLAME, 40, null);
                        int heal = 0;
                        for (LivingEntity e : foes(p, c, 8)) {
                            hurt(p, e, 1.5);
                            w.spawnParticle(Particle.DUST, e.getLocation().add(0, 1, 0), 6, 0.3, 0.5, 0.3, 0, new Particle.DustOptions(Color.fromRGB(170, 0, 30), 1.4f));
                            if (heal < 4) heal++;
                        }
                        if (heal > 0) p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + heal));
                    }
                }.runTaskTimer(plugin, 0L, 20L);
            }
        }
    }

    private void chrono(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                effect(p, PotionEffectType.SPEED, 60, 1);
                for (LivingEntity e : foes(p, o, 8)) { effect(e, PotionEffectType.SLOWNESS, 60, 2); effect(e, PotionEffectType.WEAKNESS, 60, 0); }
                for (int r = 1; r <= 8; r++) ring(o, r, Particle.END_ROD, r * 5, null);
                sound(o, Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.6f);
            }
            case 1 -> {
                java.util.ArrayDeque<Object[]> q = history.get(p.getUniqueId());
                if (q == null || q.isEmpty()) { p.sendActionBar(Util.comp("&7Nothing to rewind")); cd.remove(ck(p, "chrono_clock", 1)); return; }
                Object[] s = q.peekFirst();
                Location back = (Location) s[0];
                double hp = (Double) s[1];
                w.spawnParticle(Particle.REVERSE_PORTAL, o.clone().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.3);
                p.teleport(back);
                p.setFallDistance(0);
                p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), Math.max(p.getHealth(), hp)));
                w.spawnParticle(Particle.REVERSE_PORTAL, back.clone().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.3);
                sound(back, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 1.8f);
            }
            default -> {
                sound(o, Sound.ENTITY_WARDEN_HEARTBEAT, 1.5f, 0.5f);
                for (int r = 1; r <= 10; r++) ring(o, r, Particle.END_ROD, r * 6, null);
                List<LivingEntity> froze = foes(p, o, 10);
                for (LivingEntity e : froze) {
                    effect(e, PotionEffectType.SLOWNESS, 80, 6);
                    effect(e, PotionEffectType.JUMP_BOOST, 80, 200);
                    effect(e, PotionEffectType.WEAKNESS, 80, 3);
                }
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t++ >= 16) { cancel(); return; }
                        for (LivingEntity e : froze) {
                            if (e.isDead()) continue;
                            e.setVelocity(new Vector(0, Math.min(0, e.getVelocity().getY()), 0));
                            w.spawnParticle(Particle.END_ROD, e.getLocation().add(0, 1, 0), 3, 0.3, 0.6, 0.3, 0);
                        }
                    }
                }.runTaskTimer(plugin, 0L, 5L);
            }
        }
    }

    private void wraith(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                Vector dir = p.getEyeLocation().getDirection().setY(0).normalize();
                Location best = o.clone();
                for (double d = 0.5; d <= 8; d += 0.5) {
                    Location l = o.clone().add(dir.clone().multiply(d));
                    if (l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable()) best = l;
                }
                w.spawnParticle(Particle.SOUL, o.clone().add(0, 1, 0), 30, 0.3, 0.7, 0.3, 0.05);
                best.setDirection(p.getLocation().getDirection());
                p.teleport(best);
                w.spawnParticle(Particle.SOUL, best.clone().add(0, 1, 0), 30, 0.3, 0.7, 0.3, 0.05);
                effect(p, PotionEffectType.INVISIBILITY, 60, 0);
                effect(p, PotionEffectType.SPEED, 60, 1);
                sound(best, Sound.ENTITY_PHANTOM_FLAP, 1f, 0.6f);
            }
            case 1 -> {
                for (LivingEntity e : foes(p, o, 8)) {
                    hurt(p, e, 4);
                    effect(e, PotionEffectType.DARKNESS, 120, 0);
                    effect(e, PotionEffectType.WEAKNESS, 80, 0);
                    effect(e, PotionEffectType.SLOWNESS, 60, 0);
                    w.spawnParticle(Particle.SOUL, e.getLocation().add(0, 1, 0), 20, 0.4, 0.8, 0.4, 0.05);
                }
                for (int r = 1; r <= 8; r++) ring(o, r, Particle.SOUL, r * 5, null);
                sound(o, Sound.ENTITY_PHANTOM_AMBIENT, 1.5f, 0.5f);
            }
            default -> {
                effect(p, PotionEffectType.INVISIBILITY, 120, 0);
                effect(p, PotionEffectType.SPEED, 120, 2);
                effect(p, PotionEffectType.RESISTANCE, 100, 3);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t++ >= 12 || !p.isOnline()) { cancel(); return; }
                        w.spawnParticle(Particle.SOUL, p.getLocation().add(0, 1, 0), 8, 0.4, 0.8, 0.4, 0.02);
                    }
                }.runTaskTimer(plugin, 0L, 10L);
                sound(o, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
            }
        }
    }

    private void titan(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                LivingEntity t = aim(p, 5);
                if (t == null) { p.sendActionBar(Util.comp("&7Too far")); cd.remove(ck(p, "titan_gauntlet", 0)); return; }
                hurt(p, t, 10);
                t.setVelocity(p.getEyeLocation().getDirection().setY(0).normalize().multiply(2.0).setY(0.5));
                w.spawnParticle(Particle.EXPLOSION, t.getLocation().add(0, 1, 0), 1);
                sound(t.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1.5f, 0.6f);
            }
            case 1 -> {
                sound(o, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.5f);
                Location c = o.clone();
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t >= 3 || !p.isOnline()) { cancel(); return; }
                        double r = 3 + t * 2;
                        ring(c, r, Particle.CLOUD, (int) (r * 8), null);
                        ring(c, r, Particle.EXPLOSION, (int) r * 2, null);
                        for (LivingEntity e : foes(p, c, r)) {
                            double d = e.getLocation().distance(c);
                            if (d < r - 2.5) continue;
                            hurt(p, e, 5);
                            e.setVelocity(new Vector(0, 0.8, 0));
                        }
                        t++;
                    }
                }.runTaskTimer(plugin, 0L, 8L);
            }
            default -> {
                effect(p, PotionEffectType.RESISTANCE, 200, 1);
                effect(p, PotionEffectType.STRENGTH, 200, 1);
                effect(p, PotionEffectType.ABSORPTION, 200, 2);
                for (int r = 1; r <= 5; r++) ring(o, r, Particle.FLAME, r * 6, null);
                sound(o, Sound.ENTITY_RAVAGER_ROAR, 1.2f, 0.6f);
            }
        }
    }

    private void lantern(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                List<LivingEntity> near = new ArrayList<>(foes(p, o, 14));
                near.sort(java.util.Comparator.comparingDouble(e -> e.getLocation().distanceSquared(o)));
                if (near.isEmpty()) { p.sendActionBar(Util.comp("&7No targets")); cd.remove(ck(p, "spirit_lantern", 0)); return; }
                for (int i = 0; i < Math.min(3, near.size()); i++) {
                    LivingEntity e = near.get(i);
                    hurt(p, e, 5);
                    Vector line = e.getEyeLocation().toVector().subtract(p.getEyeLocation().toVector());
                    double len = line.length();
                    line.normalize();
                    for (double d = 0; d < len; d += 0.5) w.spawnParticle(Particle.SOUL_FIRE_FLAME, p.getEyeLocation().add(line.clone().multiply(d)), 1, 0, 0, 0, 0);
                    p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + 1));
                }
                sound(o, Sound.ENTITY_PHANTOM_AMBIENT, 1f, 1.8f);
            }
            case 1 -> {
                sound(o, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.8f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t++ >= 32 || !p.isOnline()) { cancel(); return; }
                        Location c = p.getLocation();
                        for (int i = 0; i < 3; i++) {
                            double a = t * 0.35 + i * 2 * Math.PI / 3;
                            w.spawnParticle(Particle.SOUL_FIRE_FLAME, c.clone().add(Math.cos(a) * 2.5, 1.0 + Math.sin(t * 0.2 + i) * 0.5, Math.sin(a) * 2.5), 3, 0.05, 0.05, 0.05, 0.01);
                        }
                        if (t % 4 == 0) for (LivingEntity e : foes(p, c, 3.5)) { hurt(p, e, 3); w.spawnParticle(Particle.SOUL, e.getLocation().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0.05); }
                    }
                }.runTaskTimer(plugin, 0L, 5L);
            }
            default -> {
                for (Player f : friends(p, o, 12)) {
                    effect(f, PotionEffectType.ABSORPTION, 160, 1);
                    effect(f, PotionEffectType.REGENERATION, 120, 1);
                    effect(f, PotionEffectType.SPEED, 120, 0);
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, f.getLocation().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0.05);
                }
                for (int r = 1; r <= 12; r += 2) ring(o, r, Particle.SOUL_FIRE_FLAME, r * 4, null);
                sound(o, Sound.ITEM_TOTEM_USE, 1f, 1.8f);
            }
        }
    }

    // ================= void orb =================
    private void voidOrb(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                Location c = o.clone().add(0, 1, 0);
                for (int r = 2; r <= 10; r += 2) ring(c, r, Particle.REVERSE_PORTAL, r * 5, null);
                sound(c, Sound.ENTITY_ENDERMAN_STARE, 1f, 0.5f);
                for (LivingEntity e : foes(p, o, 10)) {
                    Vector v = c.toVector().subtract(e.getLocation().toVector());
                    if (v.lengthSquared() > 0.01) e.setVelocity(v.normalize().multiply(1.4).setY(0.35));
                    effect(e, PotionEffectType.SLOWNESS, 40, 1);
                    hurt(p, e, 4);
                }
            }
            case 1 -> {
                LivingEntity t = aimOrNearest(p, 30);
                if (t == null) { p.sendActionBar(Util.comp("&7No target")); cd.remove(ck(p, "void_orb", 1)); return; }
                Location a = o.clone(), b = t.getLocation().clone();
                w.spawnParticle(Particle.PORTAL, a.clone().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.5);
                w.spawnParticle(Particle.PORTAL, b.clone().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.5);
                p.teleport(b);
                t.teleport(a);
                effect(t, PotionEffectType.BLINDNESS, 40, 0);
                sound(a, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);
                sound(b, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
            }
            default -> {
                Location c = aimPoint(p, 25).add(0, 1.5, 0);
                sound(c, Sound.ENTITY_WITHER_SPAWN, 1f, 0.5f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t >= 60) {
                            w.spawnParticle(Particle.EXPLOSION_EMITTER, c, 2);
                            w.spawnParticle(Particle.REVERSE_PORTAL, c, 200, 3, 3, 3, 0.3);
                            sound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.5f);
                            for (LivingEntity e : foes(p, c, 5)) { hurt(p, e, 8); knock(p, e, 1.2, 0.8); }
                            cancel();
                            return;
                        }
                        w.spawnParticle(Particle.PORTAL, c, 40, 1.5, 1.5, 1.5, 1);
                        w.spawnParticle(Particle.LARGE_SMOKE, c, 8, 0.3, 0.3, 0.3, 0.01);
                        ring(c.clone().add(0, -1.3, 0), 3 + Math.sin(t * 0.3) * 1.5, Particle.REVERSE_PORTAL, 20, null);
                        for (LivingEntity e : foes(p, c, 11)) {
                            Vector v = c.toVector().subtract(e.getLocation().toVector());
                            double d = Math.max(1, v.length());
                            e.setVelocity(v.normalize().multiply(Math.min(1.1, 3.0 / d)));
                            if (t % 20 == 0) hurt(p, e, 3);
                        }
                        t += 2;
                    }
                }.runTaskTimer(plugin, 0L, 2L);
            }
        }
    }

    // ================= berserker axe =================
    private void berserker(Player p, int slot) {
        World w = p.getWorld();
        Location o = p.getLocation();
        switch (slot) {
            case 0 -> {
                double missing = Math.max(0, 1 - p.getHealth() / p.getAttribute(Attribute.MAX_HEALTH).getValue());
                for (int r = 1; r <= 4; r++) ring(o.clone().add(0, 0.8, 0), r, Particle.SWEEP_ATTACK, r * 3, null);
                w.spawnParticle(Particle.CRIT, o.clone().add(0, 1, 0), 40, 2, 0.5, 2, 0.4);
                sound(o, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
                sound(o, Sound.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.8f);
                for (LivingEntity e : foes(p, o, 4)) { hurt(p, e, 6 + missing * 6); knock(p, e, 0.8, 0.4); }
            }
            case 1 -> {
                effect(p, PotionEffectType.STRENGTH, 200, 1);
                effect(p, PotionEffectType.SPEED, 200, 1);
                effect(p, PotionEffectType.RESISTANCE, 200, 0);
                for (LivingEntity e : foes(p, o, 8)) { effect(e, PotionEffectType.WEAKNESS, 100, 0); effect(e, PotionEffectType.SLOWNESS, 60, 0); }
                for (int r = 2; r <= 8; r += 2) ring(o.clone().add(0, 1, 0), r, Particle.ANGRY_VILLAGER, r * 3, null);
                sound(o, Sound.ENTITY_RAVAGER_ROAR, 1.3f, 0.8f);
            }
            default -> {
                if (p.getHealth() <= 8) { p.sendActionBar(Util.comp("&cNot enough health")); cd.remove(ck(p, "berserker_axe", 2)); return; }
                p.setHealth(p.getHealth() - 6);
                rage.put(p.getUniqueId(), System.currentTimeMillis() + 12000);
                effect(p, PotionEffectType.STRENGTH, 240, 0);
                sound(o, Sound.ENTITY_WITHER_SPAWN, 0.8f, 1.5f);
                Particle.DustOptions red = new Particle.DustOptions(Color.fromRGB(220, 20, 20), 1.5f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (!p.isOnline() || t++ >= 48) { cancel(); return; }
                        w.spawnParticle(Particle.DUST, p.getLocation().add(0, 1, 0), 10, 0.5, 0.9, 0.5, 0, red);
                        if (t % 4 == 0) w.spawnParticle(Particle.ANGRY_VILLAGER, p.getLocation().add(0, 2.2, 0), 1, 0.2, 0.1, 0.2, 0);
                    }
                }.runTaskTimer(plugin, 0L, 5L);
            }
        }
    }

    // ================= damage modifiers =================
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHitModify(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        long now = System.currentTimeMillis();
        UUID id = p.getUniqueId();
        if (empow.getOrDefault(id, 0L) > now) {
            e.setDamage(e.getDamage() + empowBonus.getOrDefault(id, 6.0));
            empow.remove(id);
            e.getEntity().getWorld().spawnParticle(Particle.CRIT, e.getEntity().getLocation().add(0, 1, 0), 40, 0.4, 0.6, 0.4, 0.4);
            e.getEntity().getWorld().playSound(e.getEntity().getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1f, 0.6f);
        }
        if (rage.getOrDefault(id, 0L) > now) e.setDamage(e.getDamage() * 1.5);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHitHeal(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        long now = System.currentTimeMillis();
        double frac = 0;
        if (pact.getOrDefault(p.getUniqueId(), 0L) > now) frac += 0.5;
        if (rage.getOrDefault(p.getUniqueId(), 0L) > now) frac += 0.3;
        if (frac <= 0) return;
        double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
        p.setHealth(Math.min(max, p.getHealth() + e.getFinalDamage() * frac));
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 2, 0.3, 0.2, 0.3, 0);
    }

    // ================= cooldown boss bars =================
    private String activeId(Player p) {
        String id = heldWeapon(p);
        if (id != null) return id;
        if ("hermes_boots".equals(plugin.legend().idOf(p.getInventory().getBoots()))) return "hermes_boots";
        if ("guardian_chestplate".equals(plugin.legend().idOf(p.getInventory().getChestplate()))) return "guardian_chestplate";
        return null;
    }

    private int barTick;

    private void updateBars() {
        String mode = plugin.getConfig().getString("ability-display", "off");
        barTick++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            String id = activeId(p);
            String shown = barsFor.get(p.getUniqueId());
            if (id == null) { if (shown != null) hideBars(p); continue; }
            if (!mode.equalsIgnoreCase("bossbar")) {
                if (shown != null) hideBars(p);
                if (mode.equalsIgnoreCase("actionbar") && barTick % 4 == 0) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < 3; i++) {
                        AbilityData.Ab x = ab(id, i);
                        long l = left(p, id, i);
                        if (i > 0) sb.append(" &8| ");
                        sb.append("&e").append(x.name()).append(l <= 0 ? " &a\u2714" : " &c" + String.format("%.0f", Math.ceil(l / 1000.0)) + "s");
                    }
                    p.sendActionBar(Util.comp(sb.toString()));
                }
                continue;
            }
            BossBar[] b = bars.get(p.getUniqueId());
            if (b == null || !id.equals(shown)) {
                hideBars(p);
                b = new BossBar[3];
                for (int i = 0; i < 3; i++) { b[i] = BossBar.bossBar(Util.comp(" "), 1f, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS); p.showBossBar(b[i]); }
                bars.put(p.getUniqueId(), b);
                barsFor.put(p.getUniqueId(), id);
            }
            for (int i = 0; i < 3; i++) {
                AbilityData.Ab a = ab(id, i);
                long l = left(p, id, i);
                String stars = tier(p) == 3 ? "&6\u2605\u2605\u2605 " : tier(p) == 2 ? "&6\u2605\u2605 " : "";
                String key = stars + "&e[" + a.key() + "] ";
                if (l <= 0) {
                    b[i].name(Util.comp(key + "&f" + a.name() + " &8- &a&lREADY"));
                    b[i].progress(1f);
                    b[i].color(BossBar.Color.GREEN);
                } else {
                    b[i].name(Util.comp(key + "&7" + a.name() + " &8- &c" + String.format("%.1f", l / 1000.0) + "s"));
                    b[i].progress(Math.max(0f, Math.min(1f, 1f - (float) l / (float) (a.cd() * 1000f * cdScale(p)))));
                    b[i].color(BossBar.Color.RED);
                }
            }
        }
    }

    private void hideBars(Player p) {
        BossBar[] b = bars.remove(p.getUniqueId());
        barsFor.remove(p.getUniqueId());
        if (b != null) for (BossBar x : b) p.hideBossBar(x);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { bars.remove(e.getPlayer().getUniqueId()); barsFor.remove(e.getPlayer().getUniqueId()); }

    /** Lore lines for item tooltips. */
    public static List<String> loreFor(String id) {
        List<String> out = new ArrayList<>();
        AbilityData.Ab[] a = AbilityData.DEF.get(id);
        if (a == null) return out;
        for (AbilityData.Ab x : a) out.add("&e" + x.key() + " &f" + x.name() + " &8(" + x.cd() + "s)");
        return out;
    }
}
