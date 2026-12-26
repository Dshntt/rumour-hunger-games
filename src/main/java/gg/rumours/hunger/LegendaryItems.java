package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Keyed;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Four legendary items with abilities. They can only be crafted while inside a match. */
public class LegendaryItems implements Listener {
    private final HungerPlugin plugin;
    private final NamespacedKey idKey;
    private final Map<UUID, Long> staffCooldown = new HashMap<>();

    public LegendaryItems(HungerPlugin plugin) {
        this.plugin = plugin;
        this.idKey = new NamespacedKey(plugin, "legend");
    }

    public ItemStack create(String id) {
        ItemStack it;
        ItemMeta m;
        switch (id) {
            case "ember_blade" -> {
                it = new ItemStack(Material.DIAMOND_SWORD);
                m = it.getItemMeta();
                m.displayName(name("Ember Blade", NamedTextColor.GOLD));
                m.lore(List.of(lore("Sets enemies on fire.")));
                m.addEnchant(Enchantment.SHARPNESS, 2, true);
            }
            case "frost_axe" -> {
                it = new ItemStack(Material.IRON_AXE);
                m = it.getItemMeta();
                m.displayName(name("Frost Axe", NamedTextColor.AQUA));
                m.lore(List.of(lore("Slows enemies on hit.")));
                m.addEnchant(Enchantment.SHARPNESS, 3, true);
            }
            case "vampire_dagger" -> {
                it = new ItemStack(Material.IRON_SWORD);
                m = it.getItemMeta();
                m.displayName(name("Vampire Dagger", NamedTextColor.DARK_RED));
                m.lore(List.of(lore("Steals a little health on hit.")));
                m.addEnchant(Enchantment.SHARPNESS, 1, true);
            }
            case "thunder_staff" -> {
                it = new ItemStack(Material.BLAZE_ROD);
                m = it.getItemMeta();
                m.displayName(name("Thunder Staff", NamedTextColor.YELLOW));
                m.lore(List.of(lore("Right-click to call lightning (15s cooldown).")));
                m.addEnchant(Enchantment.UNBREAKING, 1, true);
            }
            default -> {
                return null;
            }
        }
        m.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
        it.setItemMeta(m);
        return it;
    }

    private Component name(String s, TextColor c) {
        return Component.text(s, c, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false);
    }

    private Component lore(String s) {
        return Component.text(s, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
    }

    public String idOf(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    public void registerRecipes() {
        shaped("ember_blade", new String[]{" B ", " D ", " S "},
                Map.of('B', Material.BLAZE_ROD, 'D', Material.DIAMOND, 'S', Material.STICK));
        shaped("frost_axe", new String[]{"II ", "IS ", " S "},
                Map.of('I', Material.PACKED_ICE, 'S', Material.STICK));
        shaped("vampire_dagger", new String[]{" E ", " I ", " S "},
                Map.of('E', Material.SPIDER_EYE, 'I', Material.IRON_INGOT, 'S', Material.STICK));
        shaped("thunder_staff", new String[]{" L ", " B ", " B "},
                Map.of('L', Material.LIGHTNING_ROD, 'B', Material.BLAZE_ROD));
    }

    private void shaped(String id, String[] shape, Map<Character, Material> ing) {
        ShapedRecipe r = new ShapedRecipe(new NamespacedKey(plugin, id), create(id));
        r.shape(shape);
        for (Map.Entry<Character, Material> e : ing.entrySet()) r.setIngredient(e.getKey(), e.getValue());
        plugin.getServer().addRecipe(r);
    }

    /** Crafts only work during an active match. */
    @EventHandler
    public void onPrepare(PrepareItemCraftEvent e) {
        if (!(e.getRecipe() instanceof Keyed k)) return;
        if (!k.getKey().getNamespace().equals(idKey.getNamespace())) return;
        boolean ok = false;
        for (var v : e.getViewers()) {
            if (v instanceof Player p) {
                Game g = plugin.games().byPlayer(p.getUniqueId());
                if (g != null && g.active() && g.alive.contains(p.getUniqueId())) ok = true;
            }
        }
        if (!ok) e.getInventory().setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (!(e.getEntity() instanceof LivingEntity target)) return;
        String id = idOf(p.getInventory().getItemInMainHand());
        if (id == null) return;
        switch (id) {
            case "ember_blade" -> {
                target.setFireTicks(100);
                Location t = target.getLocation().add(0, 1, 0);
                t.getWorld().spawnParticle(Particle.FLAME, t, 40, 0.4, 0.6, 0.4, 0.08);
                t.getWorld().spawnParticle(Particle.LAVA, t, 8, 0.4, 0.5, 0.4, 0);
                t.getWorld().playSound(t, Sound.ENTITY_BLAZE_SHOOT, 0.8f, 1.2f);
            }
            case "frost_axe" -> {
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
                Location t = target.getLocation().add(0, 1, 0);
                t.getWorld().spawnParticle(Particle.SNOWFLAKE, t, 50, 0.5, 0.7, 0.5, 0.05);
                t.getWorld().playSound(t, Sound.BLOCK_GLASS_BREAK, 0.8f, 1.4f);
            }
            case "vampire_dagger" -> {
                p.setHealth(Math.min(20.0, p.getHealth() + 2.0));
                Location t = target.getLocation().add(0, 1, 0);
                t.getWorld().spawnParticle(Particle.DUST, t, 30, 0.4, 0.6, 0.4, 0, new Particle.DustOptions(Color.fromRGB(140, 0, 20), 1.5f));
                p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 3, 0.3, 0.2, 0.3, 0);
                t.getWorld().playSound(t, Sound.ENTITY_BAT_TAKEOFF, 0.8f, 0.7f);
            }
            default -> {}
        }
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        if (!"thunder_staff".equals(idOf(p.getInventory().getItemInMainHand()))) return;
        long now = System.currentTimeMillis();
        long last = staffCooldown.getOrDefault(p.getUniqueId(), 0L);
        if (now - last < 15000) {
            Util.send(p, "Thunder Staff recharging: " + ((15000 - (now - last)) / 1000 + 1) + "s");
            return;
        }
        Block b = p.getTargetBlockExact(25);
        if (b == null) return;
        staffCooldown.put(p.getUniqueId(), now);
        Location l = b.getLocation().add(0.5, 1, 0.5);
        l.getWorld().strikeLightning(l);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            l.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, l.clone().add(Math.cos(a) * 2, 0.2, Math.sin(a) * 2), 3, 0.1, 0.3, 0.1, 0.05);
        }
        p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 1.5f);
    }

    /** Particle aura around whoever is holding a legendary item. */
    public void startTrails() {
        new BukkitRunnable() {
            double ang = 0;
            @Override public void run() {
                ang += 0.7;
                for (Player p : Bukkit.getOnlinePlayers()) {
                    String id = idOf(p.getInventory().getItemInMainHand());
                    if (id == null) continue;
                    Location c = p.getLocation().add(Math.cos(ang) * 0.8, 1.0 + Math.sin(ang * 0.5) * 0.4, Math.sin(ang) * 0.8);
                    switch (id) {
                        case "ember_blade" -> c.getWorld().spawnParticle(Particle.FLAME, c, 2, 0.05, 0.05, 0.05, 0.01);
                        case "frost_axe" -> c.getWorld().spawnParticle(Particle.SNOWFLAKE, c, 2, 0.05, 0.05, 0.05, 0.01);
                        case "vampire_dagger" -> c.getWorld().spawnParticle(Particle.DUST, c, 2, 0.05, 0.05, 0.05, 0,
                                new Particle.DustOptions(Color.fromRGB(150, 0, 30), 1.2f));
                        case "thunder_staff" -> c.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, c, 2, 0.05, 0.05, 0.05, 0.02);
                        default -> {}
                    }
                }
            }
        }.runTaskTimer(plugin, 20L, 3L);
    }
}
