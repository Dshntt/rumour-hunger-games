package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 20 legendary items with abilities. They can only be crafted while inside a match. */
public class LegendaryItems implements Listener {

    public static final class Def {
        final String id, name, ability;
        final Material mat;
        final TextColor color;
        final String[] shape;
        final Map<Character, Material> ing;
        final Map<Enchantment, Integer> ench;

        Def(String id, String name, TextColor color, Material mat, String ability, String[] shape,
            Map<Character, Material> ing, Map<Enchantment, Integer> ench) {
            this.id = id; this.name = name; this.color = color; this.mat = mat; this.ability = ability;
            this.shape = shape; this.ing = ing; this.ench = ench;
        }
    }

    private final HungerPlugin plugin;
    private final NamespacedKey idKey, phoenixKey;
    private final Map<String, Def> defs = new LinkedHashMap<>();
    private final Map<String, Long> cooldowns = new HashMap<>();

    public LegendaryItems(HungerPlugin plugin) {
        this.plugin = plugin;
        this.idKey = new NamespacedKey(plugin, "legend");
        this.phoenixKey = new NamespacedKey(plugin, "phoenix_arrow");
        define();
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override public void run() { try { craftNotify(); } catch (Exception ex) { plugin.getLogger().warning("craftNotify: " + ex.getMessage()); } }
        }.runTaskTimer(plugin, 100L, 40L);
    }

    // ---------- "you can craft it" message with a click button ----------
    private final Map<UUID, Set<String>> notified = new HashMap<>();

    private Map<Material, Integer> need(Def d) {
        Map<Material, Integer> n = new EnumMap<>(Material.class);
        for (String row : d.shape) for (char c : row.toCharArray()) {
            Material m = d.ing.get(c);
            if (c != ' ' && m != null) n.merge(m, 1, Integer::sum);
        }
        return n;
    }

    private boolean has(Player p, Map<Material, Integer> need) {
        for (Map.Entry<Material, Integer> e : need.entrySet()) {
            int have = 0;
            for (ItemStack it : p.getInventory().getStorageContents()) if (it != null && it.getType() == e.getKey()) have += it.getAmount();
            if (have < e.getValue()) return false;
        }
        return true;
    }

    private void craftNotify() {
        for (Game g : plugin.games().all()) {
            if (!g.active()) continue;
            for (UUID id : g.alive) {
                Player p = Bukkit.getPlayer(id);
                if (p == null) continue;
                Set<String> done = notified.computeIfAbsent(id, k -> new HashSet<>());
                for (Def d : defs.values()) {
                    boolean can = has(p, need(d));
                    if (!can) { done.remove(d.id); continue; }
                    if (!done.add(d.id)) continue;
                    StringBuilder tip = new StringBuilder("&7Uses: ");
                    for (Map.Entry<Material, Integer> e : need(d).entrySet()) tip.append("&f").append(e.getValue()).append("x ").append(e.getKey().name().toLowerCase().replace('_', ' ')).append("&7, ");
                    p.sendMessage(Util.comp("&6&l\u2726 &eYou can craft &6&l" + d.name + "&e!  ")
                            .append(Util.comp("&a&l[CLICK TO CRAFT]").clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/hg craftlegend " + d.id))
                                    .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(Util.comp(tip.toString())))));
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.5f);
                }
            }
        }
        notified.keySet().removeIf(k -> Bukkit.getPlayer(k) == null);
    }

    /** Used by the chat button: take the ingredients and give the legendary. */
    public boolean craftNow(Player p, String id) {
        Def d = defs.get(id);
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (d == null) return false;
        if (g == null || !g.active() || !g.alive.contains(p.getUniqueId())) { Util.send(p, "You can only craft legendaries inside a running match."); return false; }
        Map<Material, Integer> need = need(d);
        if (!has(p, need)) { Util.send(p, "&cYou don't have all the items for &e" + d.name + "&c."); return false; }
        for (Map.Entry<Material, Integer> e : need.entrySet()) {
            int left = e.getValue();
            ItemStack[] inv = p.getInventory().getStorageContents();
            for (int i = 0; i < inv.length && left > 0; i++) {
                ItemStack it = inv[i];
                if (it == null || it.getType() != e.getKey()) continue;
                int take = Math.min(left, it.getAmount());
                it.setAmount(it.getAmount() - take);
                left -= take;
            }
            p.getInventory().setStorageContents(inv);
        }
        var rest = p.getInventory().addItem(create(id));
        for (ItemStack r : rest.values()) p.getWorld().dropItemNaturally(p.getLocation(), r);
        plugin.progress().quest(p.getUniqueId(), "craft", 1);
        plugin.stats().inc(p.getUniqueId(), "crafted", 1);
        plugin.achievements().check(p.getUniqueId());
        for (UUID u : g.players) {
            Player t = Bukkit.getPlayer(u);
            if (t != null) t.sendMessage(Util.c("&c[HG] &6" + p.getName() + " &7crafted the legendary &e&l" + d.name + "&7!"));
        }
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.3);
        p.getWorld().playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        notified.remove(p.getUniqueId());
        return true;
    }

    private void add(String id, String name, TextColor c, Material m, String ability, String[] shape,
                     Map<Character, Material> ing, Map<Enchantment, Integer> ench) {
        defs.put(id, new Def(id, name, c, m, ability, shape, ing, ench));
    }

    private void define() {
        add("ember_blade", "Ember Blade", NamedTextColor.GOLD, Material.DIAMOND_SWORD, "Sets enemies on fire.",
                new String[]{"MBM","BDB"," S "}, Map.of('M', Material.MAGMA_CREAM, 'B', Material.BLAZE_ROD, 'D', Material.DIAMOND, 'S', Material.STICK),
                Map.of(Enchantment.SHARPNESS, 2));
        add("frost_axe", "Frost Axe", NamedTextColor.AQUA, Material.IRON_AXE, "Slows enemies on hit.",
                new String[]{"BIB","ID "," S "}, Map.of('B', Material.BLUE_ICE, 'I', Material.PACKED_ICE, 'D', Material.DIAMOND, 'S', Material.STICK),
                Map.of(Enchantment.SHARPNESS, 3));
        add("vampire_dagger", "Vampire Dagger", NamedTextColor.DARK_RED, Material.IRON_SWORD, "Steals health on hit.",
                new String[]{" G ","EDE"," S "}, Map.of('G', Material.GHAST_TEAR, 'E', Material.SPIDER_EYE, 'D', Material.DIAMOND, 'S', Material.STICK),
                Map.of(Enchantment.SHARPNESS, 1));
        add("thunder_staff", "Thunder Staff", NamedTextColor.YELLOW, Material.BLAZE_ROD, "Right-click: lightning where you aim (15s).",
                new String[]{"LNL"," B "," B "}, Map.of('L', Material.LIGHTNING_ROD, 'N', Material.NETHERITE_SCRAP, 'B', Material.BLAZE_ROD),
                Map.of(Enchantment.UNBREAKING, 1));
        add("shadow_blade", "Shadow Blade", NamedTextColor.DARK_PURPLE, Material.DIAMOND_SWORD, "Right-click: dash forward and turn invisible (12s).",
                new String[]{" E ","OCO"," S "}, Map.of('E', Material.ENDER_PEARL, 'O', Material.OBSIDIAN, 'C', Material.ECHO_SHARD, 'S', Material.STICK),
                Map.of(Enchantment.SHARPNESS, 1));
        add("gravity_hammer", "Gravity Hammer", NamedTextColor.GRAY, Material.MACE, "Right-click: ground slam that launches enemies (20s).",
                new String[]{"IOI","DNO"," S "}, Map.of('I', Material.IRON_INGOT, 'O', Material.OBSIDIAN, 'D', Material.DIAMOND, 'N', Material.NETHERITE_SCRAP, 'S', Material.STICK),
                Map.of(Enchantment.UNBREAKING, 1));
        add("phoenix_bow", "Phoenix Bow", NamedTextColor.RED, Material.BOW, "Arrows burst into flames on impact.",
                new String[]{" BS","MFS"," BS"}, Map.of('B', Material.BLAZE_ROD, 'S', Material.STRING, 'M', Material.MAGMA_CREAM, 'F', Material.PHANTOM_MEMBRANE),
                Map.of(Enchantment.POWER, 2));
        add("hermes_boots", "Hermes Boots", NamedTextColor.WHITE, Material.DIAMOND_BOOTS, "Worn: Speed II and no fall damage.",
                new String[]{"F F","P P","G G"}, Map.of('F', Material.FEATHER, 'P', Material.PHANTOM_MEMBRANE, 'G', Material.GOLD_INGOT),
                Map.of(Enchantment.UNBREAKING, 1));
        add("guardian_chestplate", "Guardian Plate", NamedTextColor.GREEN, Material.IRON_CHESTPLATE, "Worn: Resistance and reflects melee damage.",
                new String[]{"IDI","IEI","IGI"}, Map.of('I', Material.IRON_INGOT, 'D', Material.DIAMOND, 'E', Material.EMERALD, 'G', Material.GOLDEN_APPLE),
                Map.of(Enchantment.PROTECTION, 2));
        add("venom_dagger", "Venom Dagger", NamedTextColor.DARK_GREEN, Material.STONE_SWORD, "Poisons enemies on hit.",
                new String[]{"EGE"," D "," S "}, Map.of('E', Material.SPIDER_EYE, 'G', Material.GHAST_TEAR, 'D', Material.DIAMOND, 'S', Material.STICK),
                Map.of(Enchantment.SHARPNESS, 2));
        add("grapple_hook", "Grapple Hook", NamedTextColor.GOLD, Material.FISHING_ROD, "Cast onto a block to swing towards it (6s).",
                new String[]{"  I"," IS","AIE"}, Map.of('I', Material.IRON_INGOT, 'S', Material.STRING, 'A', Material.AMETHYST_SHARD, 'E', Material.ENDER_PEARL),
                Map.of(Enchantment.UNBREAKING, 1));
        add("life_staff", "Life Staff", NamedTextColor.LIGHT_PURPLE, Material.END_ROD, "Right-click: heal yourself and teammates (25s).",
                new String[]{" GE"," AG","S  "}, Map.of('G', Material.GHAST_TEAR, 'E', Material.EMERALD, 'A', Material.GOLDEN_APPLE, 'S', Material.STICK),
                Map.of(Enchantment.UNBREAKING, 1));
        add("void_orb", "Void Orb", NamedTextColor.DARK_AQUA, Material.ENDER_EYE, "Right-click: drag nearby enemies towards you (30s).",
                new String[]{" O ","ECE"," O "}, Map.of('O', Material.OBSIDIAN, 'E', Material.ENDER_PEARL, 'C', Material.ECHO_SHARD),
                Map.of(Enchantment.UNBREAKING, 1));
        add("berserker_axe", "Berserker Axe", NamedTextColor.DARK_RED, Material.IRON_AXE, "More damage the lower your health is.",
                new String[]{"IRI","IDS"," S "}, Map.of('I', Material.IRON_INGOT, 'R', Material.REDSTONE, 'D', Material.DIAMOND, 'S', Material.STICK),
                Map.of(Enchantment.SHARPNESS, 2));
        add("storm_trident", "Storm Trident", NamedTextColor.AQUA, Material.TRIDENT, "Storm powers: dash, lightning rain, tempest.",
                new String[]{"BLB","AEA"," R "}, Map.of('B', Material.BLUE_ICE, 'L', Material.LIGHTNING_ROD, 'A', Material.AMETHYST_SHARD, 'E', Material.ECHO_SHARD, 'R', Material.BLAZE_ROD),
                Map.of(Enchantment.UNBREAKING, 1));
        add("blood_scythe", "Blood Scythe", NamedTextColor.DARK_RED, Material.DIAMOND_HOE, "Reap souls and drink their health.",
                new String[]{"NDD"," SG"," S "}, Map.of('N', Material.NETHERITE_SCRAP, 'D', Material.DIAMOND, 'G', Material.GHAST_TEAR, 'S', Material.STICK),
                Map.of(Enchantment.SHARPNESS, 2));
        add("chrono_clock", "Chrono Clock", NamedTextColor.YELLOW, Material.CLOCK, "Slow, rewind and stop time.",
                new String[]{"GEG","ACA","GEG"}, Map.of('G', Material.GOLD_INGOT, 'E', Material.ECHO_SHARD, 'A', Material.AMETHYST_SHARD, 'C', Material.CLOCK),
                Map.of(Enchantment.UNBREAKING, 1));
        add("wraith_cloak", "Wraith Cloak", NamedTextColor.DARK_GRAY, Material.BLACK_BANNER, "Phase through walls and vanish.",
                new String[]{"PEP","PNP","P P"}, Map.of('P', Material.PHANTOM_MEMBRANE, 'E', Material.ECHO_SHARD, 'N', Material.NETHERITE_SCRAP),
                Map.of(Enchantment.UNBREAKING, 1));
        add("titan_gauntlet", "Titan Gauntlet", NamedTextColor.GOLD, Material.IRON_PICKAXE, "Crushing punches and earthquakes.",
                new String[]{"ONO","IDI","I I"}, Map.of('O', Material.OBSIDIAN, 'N', Material.NETHERITE_SCRAP, 'I', Material.IRON_INGOT, 'D', Material.DIAMOND),
                Map.of(Enchantment.SHARPNESS, 1));
        add("spirit_lantern", "Spirit Lantern", NamedTextColor.DARK_AQUA, Material.SOUL_LANTERN, "Spirits that hurt foes and heal friends.",
                new String[]{" I ","TAT","EIE"}, Map.of('I', Material.IRON_INGOT, 'T', Material.GHAST_TEAR, 'A', Material.AMETHYST_SHARD, 'E', Material.EMERALD),
                Map.of(Enchantment.UNBREAKING, 1));
    }

    public List<String> ids() { return new ArrayList<>(defs.keySet()); }
    public Def def(String id) { return defs.get(id); }

    public ItemStack create(String id) {
        Def d = defs.get(id);
        if (d == null) return null;
        ItemStack it = new ItemStack(d.mat);
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text(d.name, d.color, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(d.ability, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.empty());
        for (String s : Abilities.loreFor(id)) lore.add(Util.comp(s).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.empty());
        lore.add(Component.text("LEGENDARY", NamedTextColor.GOLD, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
        m.lore(lore);
        for (Map.Entry<Enchantment, Integer> e : d.ench.entrySet()) m.addEnchant(e.getKey(), e.getValue(), true);
        if (plugin.getConfig().getBoolean("resource-pack.use-models", true)) {
            NamespacedKey model = NamespacedKey.fromString("rumours:" + id);
            if (model != null) m.setItemModel(model);
            if (id.equals("hermes_boots") || id.equals("guardian_chestplate")) {
                org.bukkit.inventory.meta.components.EquippableComponent eq = m.getEquippable();
                eq.setSlot(id.equals("hermes_boots") ? org.bukkit.inventory.EquipmentSlot.FEET : org.bukkit.inventory.EquipmentSlot.CHEST);
                if (model != null) eq.setModel(model);
                m.setEquippable(eq);
                m.setEnchantmentGlintOverride(false);   // the purple glint hides the worn armor texture
            }
        }
        m.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
        it.setItemMeta(m);
        return it;
    }

    public String idOf(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    private static String pretty(Material m) {
        StringBuilder sb = new StringBuilder();
        for (String w : m.name().toLowerCase().split("_")) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }

    /** Text lines describing a recipe, for menus. */
    public Material[] grid(String id) {
        Def d = defs.get(id);
        Material[] out = new Material[9];
        if (d == null) return out;
        for (int r = 0; r < 3; r++) {
            String row = r < d.shape.length ? d.shape[r] : "";
            for (int c = 0; c < 3; c++) {
                char ch = c < row.length() ? row.charAt(c) : ' ';
                out[r * 3 + c] = ch == ' ' ? null : d.ing.get(ch);
            }
        }
        return out;
    }

    public List<String> recipeLines(String id) {
        Def d = defs.get(id);
        List<String> out = new ArrayList<>();
        if (d == null) return out;
        for (String row : d.shape) {
            StringBuilder sb = new StringBuilder("&8| ");
            for (char c : row.toCharArray()) {
                sb.append(c == ' ' ? "&7-" : "&f" + pretty(d.ing.get(c))).append(c == row.charAt(row.length() - 1) ? "" : "&8, ");
            }
            out.add(sb.toString());
        }
        return out;
    }

    public void registerRecipes() {
        for (Def d : defs.values()) {
            ShapedRecipe r = new ShapedRecipe(new NamespacedKey(plugin, d.id), create(d.id));
            r.shape(d.shape);
            for (Map.Entry<Character, Material> e : d.ing.entrySet()) r.setIngredient(e.getKey(), e.getValue());
            plugin.getServer().addRecipe(r);
        }
    }

    // ---------- helpers ----------
    private boolean ready(Player p, String id, int seconds) {
        String key = p.getUniqueId() + id;
        long now = System.currentTimeMillis();
        long last = cooldowns.getOrDefault(key, 0L);
        if (now - last < seconds * 1000L) {
            p.sendActionBar(Util.comp("&c" + defs.get(id).name + " recharging: &f" + ((seconds * 1000L - (now - last)) / 1000 + 1) + "s"));
            return false;
        }
        cooldowns.put(key, now);
        return true;
    }

    private List<Player> enemies(Player p, double radius) {
        List<Player> out = new ArrayList<>();
        Game g = plugin.games().byPlayer(p.getUniqueId());
        for (Player t : p.getWorld().getPlayers()) {
            if (t.equals(p) || t.getGameMode() == GameMode.SPECTATOR) continue;
            if (t.getLocation().distance(p.getLocation()) > radius) continue;
            if (g != null && (!g.alive.contains(t.getUniqueId()) || g.sameTeam(p, t))) continue;
            out.add(t);
        }
        return out;
    }

    private List<Player> allies(Player p, double radius) {
        List<Player> out = new ArrayList<>();
        out.add(p);
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null) return out;
        for (Player t : p.getWorld().getPlayers()) {
            if (t.equals(p) || !g.alive.contains(t.getUniqueId()) || !g.sameTeam(p, t)) continue;
            if (t.getLocation().distance(p.getLocation()) <= radius) out.add(t);
        }
        return out;
    }

    // ---------- crafting ----------
    @EventHandler
    public void onPrepare(PrepareItemCraftEvent e) {
        if (!(e.getRecipe() instanceof Keyed k)) return;
        if (!k.getKey().getNamespace().equals(idKey.getNamespace()) || !defs.containsKey(k.getKey().getKey())) return;
        boolean ok = false;
        for (var v : e.getViewers()) {
            if (v instanceof Player p) {
                Game g = plugin.games().byPlayer(p.getUniqueId());
                if (g != null && g.active() && g.alive.contains(p.getUniqueId())) ok = true;
            }
        }
        if (!ok) e.getInventory().setResult(null);
    }

    @EventHandler
    public void onCraft(CraftItemEvent e) {
        if (!(e.getRecipe() instanceof Keyed k) || !defs.containsKey(k.getKey().getKey())) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null) return;
        plugin.progress().quest(p.getUniqueId(), "craft", 1);
        Def d = defs.get(k.getKey().getKey());
        for (UUID id : g.players) {
            Player t = Bukkit.getPlayer(id);
            if (t != null) t.sendMessage(Util.c("&c[HG] &6" + p.getName() + " &7crafted the legendary &e&l" + d.name + "&7!"));
        }
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.3);
        p.getWorld().playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
    }

    // ---------- melee effects ----------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        // guardian plate reflect
        if (e.getEntity() instanceof Player v && e.getDamager() instanceof LivingEntity att && !att.equals(v)) {
            if ("guardian_chestplate".equals(idOf(v.getInventory().getChestplate()))) {
                att.damage(2.0);
                v.getWorld().spawnParticle(Particle.CRIT, v.getLocation().add(0, 1, 0), 10, 0.4, 0.5, 0.4, 0.2);
            }
        }
        if (!(e.getDamager() instanceof Player p)) return;
        if (!(e.getEntity() instanceof LivingEntity target)) return;
        String id = idOf(p.getInventory().getItemInMainHand());
        if (id == null) return;
        Location t = target.getLocation().add(0, 1, 0);
        switch (id) {
            case "ember_blade" -> {
                target.setFireTicks(100);
                t.getWorld().spawnParticle(Particle.FLAME, t, 40, 0.4, 0.6, 0.4, 0.08);
                t.getWorld().spawnParticle(Particle.LAVA, t, 8, 0.4, 0.5, 0.4, 0);
                t.getWorld().playSound(t, Sound.ENTITY_BLAZE_SHOOT, 0.8f, 1.2f);
            }
            case "frost_axe" -> {
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
                t.getWorld().spawnParticle(Particle.SNOWFLAKE, t, 50, 0.5, 0.7, 0.5, 0.05);
                t.getWorld().playSound(t, Sound.BLOCK_GLASS_BREAK, 0.8f, 1.4f);
            }
            case "vampire_dagger" -> {
                p.setHealth(Math.min(20.0, p.getHealth() + 2.0));
                t.getWorld().spawnParticle(Particle.DUST, t, 30, 0.4, 0.6, 0.4, 0, new Particle.DustOptions(Color.fromRGB(140, 0, 20), 1.5f));
                p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 3, 0.3, 0.2, 0.3, 0);
                t.getWorld().playSound(t, Sound.ENTITY_BAT_TAKEOFF, 0.8f, 0.7f);
            }
            case "venom_dagger" -> {
                target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 1));
                t.getWorld().spawnParticle(Particle.WITCH, t, 30, 0.4, 0.6, 0.4, 0.05);
                t.getWorld().playSound(t, Sound.ENTITY_SPIDER_AMBIENT, 0.8f, 1.5f);
            }
            case "berserker_axe" -> {
                double missing = Math.max(0.0, (20.0 - p.getHealth()) / 20.0);
                e.setDamage(e.getDamage() * (1.0 + missing));
                t.getWorld().spawnParticle(Particle.CRIT, t, 20 + (int) (missing * 40), 0.4, 0.6, 0.4, 0.3);
                if (missing > 0.5) t.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, p.getLocation().add(0, 2, 0), 3, 0.3, 0.2, 0.3, 0);
                p.sendActionBar(Util.comp("&4Rage: &c+" + (int) (missing * 100) + "% damage"));
            }
            default -> {}
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL || !(e.getEntity() instanceof Player p)) return;
        if ("hermes_boots".equals(idOf(p.getInventory().getBoots()))) e.setCancelled(true);
    }

    // ---------- right-click abilities ----------
    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        String id = idOf(p.getInventory().getItemInMainHand());
        if (id == null) return;
        // abilities are handled by Abilities (R-click, crouch+R-click, crouch+F)
    }

    private void thunder(Player p) {
        Block b = p.getTargetBlockExact(25);
        if (b == null || !ready(p, "thunder_staff", 15)) return;
        Location l = b.getLocation().add(0.5, 1, 0.5);
        l.getWorld().strikeLightning(l);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            l.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, l.clone().add(Math.cos(a) * 2, 0.2, Math.sin(a) * 2), 3, 0.1, 0.3, 0.1, 0.05);
        }
        p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 1.5f);
    }

    private void shadow(Player p) {
        if (!ready(p, "shadow_blade", 12)) return;
        Location start = p.getLocation();
        Vector dir = start.getDirection().setY(0);
        if (dir.lengthSquared() < 0.0001) return;
        dir.normalize();
        Location last = start.clone();
        for (int i = 1; i <= 16; i++) {
            Location t = start.clone().add(dir.clone().multiply(i * 0.5));
            if (!t.getBlock().isPassable() || !t.clone().add(0, 1, 0).getBlock().isPassable()) break;
            last = t;
        }
        start.getWorld().spawnParticle(Particle.PORTAL, start.clone().add(0, 1, 0), 60, 0.3, 0.8, 0.3, 0.5);
        p.teleport(last);
        p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 60, 0));
        last.getWorld().spawnParticle(Particle.SMOKE, last.clone().add(0, 1, 0), 40, 0.3, 0.8, 0.3, 0.05);
        last.getWorld().playSound(last, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.3f);
    }

    private void slam(Player p) {
        if (!ready(p, "gravity_hammer", 20)) return;
        Location c = p.getLocation();
        c.getWorld().spawnParticle(Particle.EXPLOSION, c, 3, 1, 0.2, 1, 0);
        for (int i = 0; i < 36; i++) {
            double a = i * Math.PI / 18;
            for (double r = 1; r <= 5; r += 2) {
                c.getWorld().spawnParticle(Particle.CLOUD, c.clone().add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 1, 0, 0, 0, 0.05);
            }
        }
        c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.7f);
        for (Player t : enemies(p, 6)) {
            Vector away = t.getLocation().toVector().subtract(c.toVector());
            away.setY(0);
            if (away.lengthSquared() > 0.0001) away.normalize().multiply(0.8);
            away.setY(0.9);
            t.setVelocity(away);
            t.damage(6.0, p);
        }
    }

    private void heal(Player p) {
        if (!ready(p, "life_staff", 25)) return;
        for (Player t : allies(p, 7)) {
            t.setHealth(Math.min(20.0, t.getHealth() + 8.0));
            t.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
            t.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, t.getLocation().add(0, 1, 0), 25, 0.5, 0.8, 0.5, 0);
            t.getWorld().spawnParticle(Particle.HEART, t.getLocation().add(0, 2, 0), 5, 0.4, 0.2, 0.4, 0);
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.6f);
    }

    private void voidPull(Player p) {
        if (!ready(p, "void_orb", 30)) return;
        Location c = p.getLocation().add(0, 1, 0);
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20;
            c.getWorld().spawnParticle(Particle.REVERSE_PORTAL, c.clone().add(Math.cos(a) * 4, 0, Math.sin(a) * 4), 4, 0.2, 0.5, 0.2, 0.1);
        }
        c.getWorld().playSound(c, Sound.ENTITY_ENDERMAN_STARE, 1f, 0.5f);
        for (Player t : enemies(p, 9)) {
            Vector pull = c.toVector().subtract(t.getLocation().toVector());
            if (pull.lengthSquared() > 0.0001) pull.normalize().multiply(1.3);
            pull.setY(0.35);
            t.setVelocity(pull);
            t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1));
        }
    }

    // ---------- phoenix bow and grapple ----------
    @EventHandler
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (!"phoenix_bow".equals(idOf(e.getBow()))) return;
        Entity proj = e.getProjectile();
        proj.getPersistentDataContainer().set(phoenixKey, PersistentDataType.BYTE, (byte) 1);
        proj.setFireTicks(200);
        plugin.abilities().bowShot(p, proj);
        p.getWorld().spawnParticle(Particle.FLAME, p.getEyeLocation(), 20, 0.2, 0.2, 0.2, 0.1);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.8f, 1f);
    }

    @EventHandler
    public void onProjectile(ProjectileHitEvent e) {
        Projectile pr = e.getEntity();
        if (!pr.getPersistentDataContainer().has(phoenixKey, PersistentDataType.BYTE)) return;
        Location l = pr.getLocation();
        Player shooter = pr.getShooter() instanceof Player sp ? sp : null;
        l.getWorld().spawnParticle(Particle.FLAME, l, 80, 1, 0.8, 1, 0.12);
        l.getWorld().spawnParticle(Particle.LAVA, l, 15, 1, 0.5, 1, 0);
        l.getWorld().playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.4f);
        for (Entity en : l.getWorld().getNearbyEntities(l, 3, 3, 3)) {
            if (!(en instanceof LivingEntity le) || le.equals(shooter)) continue;
            if (le instanceof Player tp && shooter != null) {
                Game g = plugin.games().byPlayer(shooter.getUniqueId());
                if (g != null && g.sameTeam(shooter, tp)) continue;
            }
            le.setFireTicks(80);
            if (shooter != null) le.damage(4.0, shooter);
        }
        if (pr instanceof Arrow) pr.remove();
    }

    @EventHandler
    public void onFish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.IN_GROUND) return;
        Player p = e.getPlayer();
        if (!"grapple_hook".equals(idOf(p.getInventory().getItemInMainHand()))
                && !"grapple_hook".equals(idOf(p.getInventory().getItemInOffHand()))) return;
        FishHook hook = e.getHook();
        if (!plugin.abilities().fire(p, "grapple_hook", 0)) return;
        Vector v = hook.getLocation().toVector().subtract(p.getLocation().toVector());
        double len = v.length();
        if (len < 1 || len > 40) return;
        v.normalize().multiply(Math.min(2.4, 0.7 + len * 0.07));
        v.setY(v.getY() + 0.4);
        p.setVelocity(v);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1f, 0.6f);
        p.getWorld().spawnParticle(Particle.CRIT, hook.getLocation(), 20, 0.3, 0.3, 0.3, 0.2);
    }

    // ---------- swing arcs and dropped-item glow ----------
    @EventHandler
    public void onSwing(PlayerAnimationEvent e) {
        if (e.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player p = e.getPlayer();
        String id = idOf(p.getInventory().getItemInMainHand());
        if (id == null) return;
        Location eye = p.getEyeLocation();
        Vector base = eye.getDirection().setY(0);
        if (base.lengthSquared() < 0.0001) return;
        base.normalize();
        for (int a = -70; a <= 70; a += 10) {
            Vector d = base.clone().rotateAroundY(Math.toRadians(a));
            double lift = 0.25 - Math.abs(a) / 280.0;
            Location pt = eye.clone().add(d.multiply(2.1)).add(0, lift - 0.4, 0);
            switch (id) {
                case "ember_blade" -> { pt.getWorld().spawnParticle(Particle.FLAME, pt, 2, 0.04, 0.04, 0.04, 0.01); if (a % 30 == 0) pt.getWorld().spawnParticle(Particle.LAVA, pt, 1); }
                case "frost_axe" -> pt.getWorld().spawnParticle(Particle.SNOWFLAKE, pt, 3, 0.05, 0.05, 0.05, 0.01);
                case "vampire_dagger" -> pt.getWorld().spawnParticle(Particle.DUST, pt, 2, 0.03, 0.03, 0.03, 0, new Particle.DustOptions(Color.fromRGB(170, 10, 40), 1.3f));
                case "shadow_blade" -> { pt.getWorld().spawnParticle(Particle.PORTAL, pt, 3, 0.05, 0.05, 0.05, 0.3); pt.getWorld().spawnParticle(Particle.DUST, pt, 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(150, 90, 255), 1.2f)); }
                case "gravity_hammer" -> pt.getWorld().spawnParticle(Particle.CLOUD, pt, 1, 0.05, 0.05, 0.05, 0.02);
                case "venom_dagger" -> pt.getWorld().spawnParticle(Particle.WITCH, pt, 2, 0.04, 0.04, 0.04, 0.01);
                case "berserker_axe" -> { pt.getWorld().spawnParticle(Particle.CRIT, pt, 2, 0.04, 0.04, 0.04, 0.1); pt.getWorld().spawnParticle(Particle.DUST, pt, 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(200, 20, 20), 1.3f)); }
                case "thunder_staff" -> pt.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, pt, 2, 0.05, 0.05, 0.05, 0.05);
                default -> {}
            }
        }
    }

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent e) {
        Item it = e.getEntity();
        String id = idOf(it.getItemStack());
        if (id == null || !defs.containsKey(id)) return;
        it.setGlowing(true);
        it.customName(Component.text(defs.get(id).name, defs.get(id).color, TextDecoration.BOLD));
        it.setCustomNameVisible(true);
    }

    private void itemBeacons() {
        for (Game g : plugin.games().all()) {
            if (g.world == null) continue;
            for (Item it : g.world.getEntitiesByClass(Item.class)) {
                String id = idOf(it.getItemStack());
                if (id == null) continue;
                Location l = it.getLocation().add(0, 0.6, 0);
                l.getWorld().spawnParticle(Particle.END_ROD, l, 3, 0.1, 1.2, 0.1, 0.01);
                l.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, l, 2, 0.3, 0.4, 0.3, 0.05);
            }
        }
    }

    // ---------- auras and worn effects ----------
    public void startTrails() {
        new BukkitRunnable() {
            double ang = 0;
            int n = 0;
            @Override public void run() {
                ang += 0.7;
                n++;
                if (n % 5 == 0) itemBeacons();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    List<String> held = new ArrayList<>();
                    String a = idOf(p.getInventory().getItemInMainHand());
                    String b = idOf(p.getInventory().getBoots());
                    String c = idOf(p.getInventory().getChestplate());
                    if (a != null) held.add(a);
                    if (b != null) held.add(b);
                    if (c != null) held.add(c);
                    if (held.isEmpty()) continue;
                    Location loc = p.getLocation().add(Math.cos(ang) * 0.8, 1.0 + Math.sin(ang * 0.5) * 0.4, Math.sin(ang) * 0.8);
                    for (String id : held) {
                        aura(p, id, loc, ang, n);
                    }
                    if (n % 3 == 0) {
                        if ("hermes_boots".equals(b)) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 30, 1, true, false, false));
                        if ("guardian_chestplate".equals(c)) p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 30, 0, true, false, false));
                    }
                }
            }
        }.runTaskTimer(plugin, 20L, 3L);
    }

    /** id -> {colour from, colour to, accent particle}. */
    private static Object[] look(String id) {
        return switch (id) {
            case "ember_blade" -> new Object[]{Color.fromRGB(255, 110, 0), Color.fromRGB(255, 235, 90), Particle.FLAME};
            case "frost_axe" -> new Object[]{Color.fromRGB(110, 220, 255), Color.WHITE, Particle.SNOWFLAKE};
            case "vampire_dagger" -> new Object[]{Color.fromRGB(180, 0, 40), Color.fromRGB(50, 0, 10), Particle.CRIMSON_SPORE};
            case "thunder_staff" -> new Object[]{Color.fromRGB(255, 240, 90), Color.fromRGB(110, 170, 255), Particle.ELECTRIC_SPARK};
            case "shadow_blade" -> new Object[]{Color.fromRGB(120, 50, 210), Color.fromRGB(15, 0, 35), Particle.PORTAL};
            case "gravity_hammer" -> new Object[]{Color.fromRGB(150, 150, 175), Color.fromRGB(40, 40, 60), Particle.LARGE_SMOKE};
            case "phoenix_bow" -> new Object[]{Color.fromRGB(255, 80, 0), Color.fromRGB(255, 210, 40), Particle.FLAME};
            case "hermes_boots" -> new Object[]{Color.WHITE, Color.fromRGB(140, 240, 255), Particle.CLOUD};
            case "guardian_chestplate" -> new Object[]{Color.fromRGB(60, 235, 90), Color.fromRGB(255, 215, 60), Particle.HAPPY_VILLAGER};
            case "venom_dagger" -> new Object[]{Color.fromRGB(150, 235, 50), Color.fromRGB(25, 90, 25), Particle.WITCH};
            case "grapple_hook" -> new Object[]{Color.fromRGB(230, 210, 150), Color.fromRGB(255, 215, 60), Particle.CRIT};
            case "life_staff" -> new Object[]{Color.fromRGB(255, 120, 200), Color.fromRGB(120, 255, 160), Particle.HAPPY_VILLAGER};
            case "void_orb" -> new Object[]{Color.fromRGB(160, 70, 255), Color.fromRGB(10, 0, 30), Particle.REVERSE_PORTAL};
            case "berserker_axe" -> new Object[]{Color.fromRGB(230, 20, 0), Color.fromRGB(80, 0, 0), Particle.SMALL_FLAME};
            case "storm_trident" -> new Object[]{Color.fromRGB(60, 170, 255), Color.WHITE, Particle.ELECTRIC_SPARK};
            case "blood_scythe" -> new Object[]{Color.fromRGB(210, 0, 40), Color.fromRGB(20, 0, 0), Particle.SCULK_SOUL};
            case "chrono_clock" -> new Object[]{Color.fromRGB(255, 200, 60), Color.fromRGB(140, 100, 255), Particle.ENCHANT};
            case "wraith_cloak" -> new Object[]{Color.fromRGB(120, 255, 220), Color.fromRGB(20, 60, 60), Particle.SOUL};
            case "titan_gauntlet" -> new Object[]{Color.fromRGB(190, 190, 190), Color.fromRGB(255, 120, 40), Particle.LARGE_SMOKE};
            case "spirit_lantern" -> new Object[]{Color.fromRGB(80, 220, 255), Color.fromRGB(210, 255, 255), Particle.SOUL_FIRE_FLAME};
            default -> null;
        };
    }

    private void aura(Player p, String id, Location c, double ang, int n) {
        Object[] lk = look(id);
        if (lk == null) return;
        World w = c.getWorld();
        Particle.DustTransition dt = new Particle.DustTransition((Color) lk[0], (Color) lk[1], 1.1f);
        // double helix that climbs around the player
        for (int k = 0; k < 2; k++) {
            double a = ang * 1.3 + k * Math.PI;
            double h = 0.1 + (((n * 0.05) + k * 0.5) % 1.0) * 1.9;
            Location l = p.getLocation().add(Math.cos(a) * 0.7, h, Math.sin(a) * 0.7);
            w.spawnParticle(Particle.DUST_COLOR_TRANSITION, l, 1, 0, 0, 0, 0, dt);
        }
        // signature particle on the orbiting point
        if ("hermes_boots".equals(id)) w.spawnParticle((Particle) lk[2], p.getLocation().add(0, 0.1, 0), 2, 0.15, 0.02, 0.15, 0.01);
        else w.spawnParticle((Particle) lk[2], c, 1, 0.08, 0.08, 0.08, 0.01);
        // ground ring pulse
        if (n % 7 == 0) {
            for (int i = 0; i < 14; i++) {
                double a = i * Math.PI * 2 / 14;
                w.spawnParticle(Particle.DUST_COLOR_TRANSITION, p.getLocation().add(Math.cos(a) * 0.9, 0.08, Math.sin(a) * 0.9), 1, 0, 0, 0, 0, dt);
            }
        }
    }
}
