package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Random chaos events during the PvP phase. */
public class RandomEvents {
    private final HungerPlugin plugin;
    private final Random rnd = new Random();
    private static final String[] NAMES = {"meteors", "blackout", "refill", "low_gravity", "mob_wave", "speed_rush", "boss"};

    private final java.util.Set<String> bossed = new java.util.HashSet<>();
    public RandomEvents(HungerPlugin plugin) { this.plugin = plugin; }

    public void tick(Game g, int elapsed) {
        if (!plugin.getConfig().getBoolean("events.random.enabled", true)) return;
        if (g.state != Game.State.FIGHT && g.state != Game.State.GRACE) return;
        int first = plugin.getConfig().getInt("events.random.first-at", 420);
        int every = Math.max(30, plugin.getConfig().getInt("events.random.every", 240));
        if (elapsed >= first && (elapsed - first) % every == 0) trigger(g, NAMES[rnd.nextInt(NAMES.length)]);
    }

    public List<String> names() { return List.of(NAMES); }

    private List<Player> alive(Game g) {
        List<Player> out = new ArrayList<>();
        for (UUID id : g.alive) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) out.add(p);
        }
        return out;
    }

    public void trigger(Game g, String name) {
        if (g.world == null) return;
        World w = g.world;
        List<Player> ps = alive(g);
        switch (name) {
            case "meteors" -> {
                plugin.effects().titleAll(g, "&6&l" + Icons.big("fire_charge") + " METEORS " + Icons.big("fire_charge"), "&7Watch the red circles", Sound.ENTITY_WITHER_SPAWN, 1.4f);
                new BukkitRunnable() {
                    int t = 0;
                    @Override public void run() {
                        if (t++ >= 12 || g.world == null || !g.active()) { cancel(); return; }
                        List<Player> now = alive(g);
                        if (now.isEmpty()) return;
                        Player target = now.get(rnd.nextInt(now.size()));
                        Location l = target.getLocation().add(rnd.nextInt(17) - 8, 0, rnd.nextInt(17) - 8);
                        l.setY(w.getHighestBlockYAt(l) + 1);
                        meteor(w, l);
                    }
                }.runTaskTimer(plugin, 40L, 20L);
            }
            case "blackout" -> {
                plugin.effects().titleAll(g, "&8&l" + Icons.big("fermented_spider_eye") + " BLACKOUT " + Icons.big("fermented_spider_eye"), "&7You can barely see", Sound.ENTITY_ENDERMAN_STARE, 0.5f);
                long old = w.getTime();
                w.setTime(18000);
                for (Player p : ps) p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 20 * 15, 0));
                Bukkit.getScheduler().runTaskLater(plugin, () -> { if (g.world != null) w.setTime(old + 300); }, 20L * 15);
            }
            case "refill" -> {
                g.refillChests();
                plugin.effects().titleAll(g, "&e&l" + Icons.big("gold_ingot") + " REFILL " + Icons.big("gold_ingot"), "&7Chests outside spawn have new loot", Sound.BLOCK_BEACON_ACTIVATE, 1.2f);
            }
            case "low_gravity" -> {
                plugin.effects().titleAll(g, "&b&l" + Icons.big("feather") + " LOW GRAVITY " + Icons.big("feather"), "&7Jump high for 30s", Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.5f);
                for (Player p : ps) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 20 * 30, 3));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 20 * 30, 0));
                }
            }
            case "speed_rush" -> {
                plugin.effects().titleAll(g, "&a&l" + Icons.big("sugar") + " SPEED RUSH " + Icons.big("sugar"), "&7Speed II for 20s", Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f);
                for (Player p : ps) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 20, 1));
            }
            case "mob_wave" -> {
                plugin.effects().titleAll(g, "&2&l" + Icons.big("rotten_flesh") + " MOB WAVE " + Icons.big("rotten_flesh"), "&7Mobs at the center", Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 0.8f);
                Location c = g.cornucopia();
                if (c == null) return;
                List<Entity> mobs = new ArrayList<>();
                for (int i = 0; i < 9; i++) {
                    Location l = c.clone().add(rnd.nextInt(21) - 10, 0, rnd.nextInt(21) - 10);
                    l.setY(w.getHighestBlockYAt(l) + 1);
                    Entity e = w.spawnEntity(l, i % 3 == 0 ? EntityType.SKELETON : EntityType.ZOMBIE);
                    if (e instanceof LivingEntity le) le.setGlowing(true);
                    mobs.add(e);
                }
                Bukkit.getScheduler().runTaskLater(plugin, () -> { for (Entity e : mobs) if (e.isValid()) e.remove(); }, 20L * 90);
            }
            case "boss" -> {
                Location c = g.cornucopia();
                if (c == null || !bossed.add(w.getName())) return;
                Location l = c.clone().add(0, 0, 0);
                l.setY(w.getHighestBlockYAt(l) + 1);
                plugin.effects().titleAll(g, "&4&l" + Icons.big("netherite_sword") + " COLOSSUS " + Icons.big("netherite_sword"), "&7Kill it for a legendary", Sound.ENTITY_RAVAGER_ROAR, 0.7f);
                org.bukkit.entity.Ravager boss = (org.bukkit.entity.Ravager) w.spawnEntity(l, EntityType.RAVAGER);
                boss.customName(net.kyori.adventure.text.Component.text("The Colossus", net.kyori.adventure.text.format.NamedTextColor.DARK_RED));
                boss.setCustomNameVisible(true);
                boss.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).setBaseValue(300);
                boss.setHealth(300);
                boss.setGlowing(true);
                boss.setRemoveWhenFarAway(false);
                org.bukkit.boss.BossBar bar = Bukkit.createBossBar("\u00a74\u00a7lTHE COLOSSUS", org.bukkit.boss.BarColor.RED, org.bukkit.boss.BarStyle.SEGMENTED_10);
                new BukkitRunnable() {
                    @Override public void run() {
                        if (g.world == null || !g.active()) { bar.removeAll(); if (boss.isValid()) boss.remove(); cancel(); return; }
                        for (Player p : alive(g)) bar.addPlayer(p);
                        if (boss.isValid() && !boss.isDead()) {
                            bar.setProgress(Math.max(0, Math.min(1, boss.getHealth() / 300.0)));
                            return;
                        }
                        bar.removeAll();
                        Location d = boss.getLocation();
                        List<String> ids = plugin.legend().ids();
                        String pick = ids.get(rnd.nextInt(ids.size()));
                        w.dropItemNaturally(d, plugin.legend().create(pick));
                        w.spawnParticle(Particle.TOTEM_OF_UNDYING, d.clone().add(0, 1, 0), 80, 1, 1, 1, 0.3);
                        Player k = boss.getKiller();
                        for (Player p : alive(g)) p.sendMessage(Util.c("&c[HG] &6" + (k != null ? k.getName() : "Someone") + " &7slew &4The Colossus&7 and it dropped a legendary!"));
                        if (k != null) plugin.stats().addCoins(k.getUniqueId(), 50);
                        cancel();
                    }
                }.runTaskTimer(plugin, 20L, 10L);
            }
            default -> {}
        }
    }

    private void meteor(World w, Location l) {
        final Location target = l.clone();
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t % 4 == 0) {
                    for (int i = 0; i < 24; i++) {
                        double a = i * Math.PI / 12;
                        w.spawnParticle(Particle.DUST, target.clone().add(Math.cos(a) * 3, 0.2, Math.sin(a) * 3), 1, 0, 0, 0, 0,
                                new Particle.DustOptions(Color.RED, 1.6f));
                    }
                }
                double h = Math.max(0, 25 - t * 1.0);
                w.spawnParticle(Particle.FLAME, target.clone().add(0, h, 0), 12, 0.3, 0.3, 0.3, 0.02);
                w.spawnParticle(Particle.LAVA, target.clone().add(0, h, 0), 2, 0.3, 0.3, 0.3, 0);
                if (t++ >= 25) {
                    w.createExplosion(target, 3.0f, false, false);
                    w.spawnParticle(Particle.EXPLOSION, target, 4, 1, 0.5, 1, 0);
                    w.spawnParticle(Particle.FLAME, target, 60, 1.5, 0.6, 1.5, 0.1);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
