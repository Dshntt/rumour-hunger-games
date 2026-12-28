package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.GameMode;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** In-game GUI menus, lobby hotbar items and lobby protection. */
public class MenuManager implements Listener {
    private final HungerPlugin plugin;
    private final NamespacedKey lobbyKey;

    static class MenuHolder implements InventoryHolder {
        final String type;
        final List<String> data = new ArrayList<>();
        Inventory inv;
        MenuHolder(String type) { this.type = type; }
        @Override public Inventory getInventory() { return inv; }
    }

    public MenuManager(HungerPlugin plugin) {
        this.plugin = plugin;
        this.lobbyKey = new NamespacedKey(plugin, "lobbyitem");
    }

    // ---------- item helpers ----------
    static ItemStack item(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Util.comp(name).decoration(TextDecoration.ITALIC, false));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(Util.comp(s).decoration(TextDecoration.ITALIC, false));
        if (!l.isEmpty()) meta.lore(l);
        it.setItemMeta(meta);
        return it;
    }

    private ItemStack glint(ItemStack it) {
        ItemMeta m = it.getItemMeta();
        m.setEnchantmentGlintOverride(true);
        it.setItemMeta(m);
        return it;
    }

    private boolean uiOn() { return plugin.getConfig().getBoolean("ui.enabled", true); }

    /** Gives an item the custom pack icon (rumours:ui/&lt;id&gt;). Players without the pack still see the normal item. */
    ItemStack ui(ItemStack it, String id) {
        if (!uiOn()) return it;
        ItemMeta m = it.getItemMeta();
        m.setItemModel(new NamespacedKey("rumours", "ui/" + id));
        it.setItemMeta(m);
        return it;
    }

    private static final Map<String, Map<Material, String>> SKIN = new java.util.HashMap<>();
    static {
        SKIN.put("classes", Map.of(Material.STONE_PICKAXE, "pickaxe", Material.STONE_SWORD, "sword", Material.BOW, "bow",
                Material.GOLD_INGOT, "gem", Material.COBWEB, "trap", Material.GOLD_NUGGET, "coins"));
        SKIN.put("cos", Map.of(Material.TNT, "skull", Material.FEATHER, "feather", Material.FIREWORK_ROCKET, "top"));
        Map<Material, String> ad = new java.util.HashMap<>();
        ad.put(Material.LIME_CONCRETE, "play"); ad.put(Material.RED_CONCRETE, "close"); ad.put(Material.CLOCK, "pause"); ad.put(Material.COMPASS, "pause");
        ad.put(Material.IRON_SWORD, "sword"); ad.put(Material.SHIELD, "classes"); ad.put(Material.REPEATER, "admin"); ad.put(Material.PAPER, "stats");
        ad.put(Material.NETHERITE_SWORD, "sword"); ad.put(Material.DIAMOND_PICKAXE, "pickaxe"); ad.put(Material.WITHER_SKELETON_SKULL, "skull");
        ad.put(Material.GOLDEN_APPLE, "heart"); ad.put(Material.COOKED_BEEF, "food"); ad.put(Material.IRON_CHESTPLATE, "classes");
        ad.put(Material.GLISTERING_MELON_SLICE, "heart"); ad.put(Material.WHITE_BANNER, "team"); ad.put(Material.BLUE_BANNER, "team");
        ad.put(Material.TNT, "sword"); ad.put(Material.HOPPER, "team"); ad.put(Material.TOTEM_OF_UNDYING, "heart"); ad.put(Material.OBSIDIAN, "bolt");
        ad.put(Material.WHITE_STAINED_GLASS_PANE, "border"); ad.put(Material.BARRIER, "close"); ad.put(Material.FIREWORK_STAR, "bolt");
        ad.put(Material.GRAY_DYE, "flask"); ad.put(Material.GLOWSTONE_DUST, "flask"); ad.put(Material.PLAYER_HEAD, "profile"); ad.put(Material.NETHER_STAR, "horn");
        SKIN.put("admin", ad);
        Map<Material, String> gd = new java.util.HashMap<>();
        gd.put(Material.CLOCK, "clock"); gd.put(Material.BARRIER, "border"); gd.put(Material.CHEST, "loot"); gd.put(Material.ENDER_CHEST, "loot");
        gd.put(Material.TNT, "bolt"); gd.put(Material.COMPASS, "compass"); gd.put(Material.CHEST_MINECART, "loot"); gd.put(Material.WHITE_BANNER, "team");
        gd.put(Material.IRON_SWORD, "sword"); gd.put(Material.NETHER_STAR, "top"); gd.put(Material.NAME_TAG, "tags");
        SKIN.put("guide", gd);
        SKIN.put("team", Map.of(Material.WHITE_BANNER, "team", Material.EMERALD, "gem", Material.BARRIER, "close"));
        SKIN.put("spec", Map.of(Material.BARRIER, "close", Material.COMPASS, "compass", Material.ENDER_EYE, "bolt"));
        SKIN.put("tags", Map.of(Material.BARRIER, "close"));
        SKIN.put("coscat", Map.of(Material.BARRIER, "close"));
    }

    /** Applies pack icons to known vanilla items in a menu, then opens it. */
    private void show(Player p, Inventory inv) {
        if (uiOn() && inv.getHolder() instanceof MenuHolder mh) {
            Map<Material, String> map = SKIN.get(mh.type);
            if (map != null) {
                for (int i = 0; i < inv.getSize(); i++) {
                    ItemStack it = inv.getItem(i);
                    if (it == null || it.getType() == Material.GRAY_STAINED_GLASS_PANE || !it.hasItemMeta() || it.getItemMeta().hasItemModel()) continue;
                    String id = map.get(it.getType());
                    if (id != null) ui(it, id);
                }
            }
        }
        p.openInventory(inv);
        p.playSound(p.getLocation(), org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 0.5f, 1.3f);
    }

    private MenuHolder holder(String type, int size, String title, Inventory[] out) {
        MenuHolder h = new MenuHolder(type);
        String full = title;
        if (uiOn()) {
            int rows = Math.max(1, Math.min(6, size / 9));
            full = "&f\ue000" + (char) (0xE100 + rows - 1) + "\ue001" + title;
        }
        h.inv = Bukkit.createInventory(h, size, Util.comp(full));
        ItemStack pane = item(Material.GRAY_STAINED_GLASS_PANE, " ");
        if (uiOn()) {
            ItemMeta pm = pane.getItemMeta();
            pm.setItemModel(new NamespacedKey("rumours", "ui/blank"));
            pm.setHideTooltip(true);
            pane.setItemMeta(pm);
        }
        for (int i = 0; i < size; i++) h.inv.setItem(i, pane);
        out[0] = h.inv;
        return h;
    }

    // ---------- lobby hotbar ----------
    private ItemStack lobbyItem(Material m, String name, String action, String... lore) {
        ItemStack it = item(m, name, lore);
        ItemMeta meta = it.getItemMeta();
        meta.getPersistentDataContainer().set(lobbyKey, PersistentDataType.STRING, action);
        it.setItemMeta(meta);
        return it;
    }

    private String actionOf(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(lobbyKey, PersistentDataType.STRING);
    }

    public void giveLobbyItems(Player p, boolean inGame) {
        p.getInventory().setItem(0, ui(lobbyItem(Material.COMPASS, "&a&lPlay &7(right-click)", "play", "&7Pick an arena"), "play"));
        p.getInventory().setItem(1, ui(lobbyItem(Material.IRON_SWORD, "&e&lClasses", "classes", "&7Choose and upgrade your class"), "classes"));
        p.getInventory().setItem(2, ui(lobbyItem(Material.NAME_TAG, "&d&lTags", "tags", "&7Custom player tags"), "tags"));
        p.getInventory().setItem(3, ui(lobbyItem(Material.PUFFERFISH, "&d&lEmotes", "emotes", "&7Show an emote"), "emote"));
        p.getInventory().setItem(4, ui(lobbyItem(Material.NETHER_STAR, "&6&lMenu", "menu", "&7Main menu"), "menu"));
        if (inGame) p.getInventory().setItem(8, ui(lobbyItem(Material.RED_BED, "&c&lLeave", "leave", "&7Back to the lobby"), "leave"));
    }

    // ---------- menus ----------
    public void openMain(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("main", 27, "&c&lRUMOUR HUNGER GAMES", o);
        UUID id = p.getUniqueId();
        StatsManager st = plugin.stats();
        o[0].setItem(10, ui(item(Material.DIAMOND_SWORD, "&a&lPLAY", "&7Choose an arena and join a match"), "play"));
        o[0].setItem(11, ui(item(Material.IRON_CHESTPLATE, "&e&lCLASSES", "&7Your class: &f" + (st.playerClass(id) == null ? "none" : st.playerClass(id))), "classes"));
        o[0].setItem(12, ui(item(Material.NAME_TAG, "&d&lTAGS", "&7Custom tag shown on tab and chat"), "tags"));
        o[0].setItem(13, ui(item(Material.ENDER_CHEST, "&5&lCOSMETICS", "&7Kill effects, trails and win effects"), "cosmetics"));
        o[0].setItem(22, ui(item(Material.BOOK, "&e&lLEGENDARY RECIPES", "&7See every legendary and how to craft it"), "recipes"));
        o[0].setItem(21, ui(item(Material.KNOWLEDGE_BOOK, "&b&lGAME GUIDE", "&7Phases, border, events, items"), "guide"));
        o[0].setItem(19, ui(item(Material.WRITABLE_BOOK, "&a&lDAILY QUESTS", "&7Finish quests for coins and XP"), "quests"));
        o[0].setItem(20, ui(item(Material.PLAYER_HEAD, "&f&lPROFILE", "&7Level, rating and stats"), "profile"));
        o[0].setItem(23, ui(item(Material.FILLED_MAP, "&e&lVOTE NEXT MAP", "&7Pick the next arena"), "vote"));
        o[0].setItem(14, ui(item(Material.ENCHANTED_BOOK, "&6&lLEADERBOARDS", "&7Kills, wins, games and coins"), "top"));
        o[0].setItem(15, ui(item(Material.WHITE_BANNER, "&b&lTEAM", "&7Create or manage your party"), "team"));
        o[0].setItem(16, ui(item(Material.PAPER, "&f&lYOUR STATS",
                "&7Kills: &e" + st.get(id, "kills"), "&7Wins: &e" + st.get(id, "wins"),
                "&7Games: &e" + st.get(id, "games"), "&7Coins: &6" + st.coins(id)), "stats"));
        o[0].setItem(3, ui(item(Material.PLAYER_HEAD, "&d&lFRIENDS", "&7Online: &a" + onlineFriends(id), "&7See friends and join their match"), "team"));
        o[0].setItem(9, ui(item(Material.DIAMOND, "&b&lACHIEVEMENTS", "&7Completed: &f" + plugin.achievements().doneCount(id) + "&7/&f" + plugin.achievements().all.size(), "&7Goals with coin rewards"), "gem"));
        o[0].setItem(17, ui(item(Material.CLOCK, "&6&lDAILY REWARD", plugin.social().dailyReady(id) ? "&aReady! Click to claim" : "&7Claimed today",
                "&7Streak: &e" + plugin.social().dailyStreak(id) + " &7day(s)", "&7Next: &6" + plugin.social().dailyReward(Math.min(plugin.getConfig().getInt("daily.max-days", 7), plugin.social().dailyStreak(id) + 1)) + " coins"), "calendar"));
        o[0].setItem(18, ui(item(Material.PUFFERFISH, "&d&lEMOTES", "&7Show off in chat and above your head"), "emote"));
        o[0].setItem(24, ui(item(Material.SKELETON_SKULL, "&c&lKILL MESSAGES", "&7Custom text when you eliminate someone"), "killmsg"));
        o[0].setItem(25, ui(item(Material.NETHER_STAR, "&5&lBATTLE PASS", "&7Tier: &f" + plugin.social().bpTier(id) + "&7/" + plugin.social().bpTiers(), "&7Earn XP to unlock coin and tag rewards"), "bp"));
        if (p.hasPermission("hg.admin")) o[0].setItem(26, ui(item(Material.COMMAND_BLOCK, "&4&lADMIN PANEL", "&7Click buttons to control the match"), "admin"));
        show(p, h.inv);
    }

    public void openArenas(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("arenas", 36, "&a&lChoose an arena", o);
        int slot = 10;
        int max = plugin.getConfig().getInt("max-players", 24);
        for (Arena a : plugin.arenas().all()) {
            if (slot > 16) break;
            Game g = plugin.games().get(a);
            ItemStack card, btn;
            if (!a.ready()) {
                card = ui(item(Material.GRAY_CONCRETE, "&7&l" + a.name.toUpperCase(), "&cNot set up yet"), "arena_off");
                btn = ui(item(Material.BARRIER, "&7Unavailable"), "lock");
            } else if (g.state == Game.State.WAITING || g.state == Game.State.STARTING) {
                String st = g.state == Game.State.STARTING ? "&eStarting in " + g.countdown + "s" : "&aWaiting for players";
                card = ui(item(Material.LIME_CONCRETE, "&a&l" + a.name.toUpperCase(), "&7Status: " + st,
                        "&7Players: &f" + g.players.size() + "&7/" + max, "&7Mode: &f" + (plugin.getConfig().getBoolean("team-mode", true) ? "Teams of " + plugin.getConfig().getInt("team-size", 2) : "Solo")), "arena_open");
                btn = ui(item(Material.LIME_STAINED_GLASS_PANE, "&a&lJOIN", "&7Click to join this match"), "play");
            } else {
                card = ui(item(Material.RED_CONCRETE, "&c&l" + a.name.toUpperCase(), "&7Status: &cIn progress",
                        "&7Alive: &f" + g.alive.size() + "&7/" + g.starters.size(), "&7Time: &f" + Util.fmt(g.elapsed())), "arena_busy");
                btn = ui(item(Material.ENDER_EYE, "&e&lJOIN LATE / WATCH", "&7Left-click: late join (first minutes) or spectate", "&bRight-click: just watch"), "play");
            }
            o[0].setItem(slot, card);
            o[0].setItem(slot + 9, btn);
            h.data.add(a.name);
            slot++;
        }
        o[0].setItem(31, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, h.inv);
    }

    private String perk(String c) {
        return switch (c) {
            case "miner" -> "Pickaxe with Efficiency, extra torches";
            case "warrior" -> "Sword plus leather armor at higher levels";
            case "archer" -> "Bow with more arrows each level";
            case "looter" -> "Cooked food and gold ingots";
            case "trapper" -> "Cobwebs, flint and steel, lava at level 3+";
            default -> "";
        };
    }

    private Material classIcon(String c) {
        return switch (c) {
            case "miner" -> Material.STONE_PICKAXE;
            case "warrior" -> Material.STONE_SWORD;
            case "archer" -> Material.BOW;
            case "looter" -> Material.GOLD_INGOT;
            default -> Material.COBWEB;
        };
    }

    public void openClasses(Player p) {
        if (!plugin.getConfig().getBoolean("classes-enabled", true)) { Util.send(p, "Classes are turned off. Everyone plays equal."); return; }
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("classes", 27, "&e&lClasses", o);
        UUID id = p.getUniqueId();
        StatsManager st = plugin.stats();
        int slot = 10;
        for (String c : Kits.NAMES) {
            int lvl = st.classLevel(id, c);
            boolean sel = c.equals(st.playerClass(id));
            ItemStack it = item(classIcon(c), (sel ? "&a&l" : "&e") + c.toUpperCase(),
                    "&7" + perk(c), "&7Level: &f" + lvl + "&7/5",
                    lvl >= 5 ? "&aMax level" : "&7Upgrade cost: &6" + st.upgradeCost(id, c) + " coins",
                    sel ? "&aSelected" : "&eLeft-click: select", "&eRight-click: upgrade");
            if (sel) it = glint(it);
            o[0].setItem(slot++, it);
            h.data.add(c);
        }
        o[0].setItem(4, item(Material.GOLD_NUGGET, "&6Coins: &f" + st.coins(id)));
        o[0].setItem(22, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, h.inv);
    }

    public void openTags(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("tags", 36, "&d&lTags", o);
        UUID id = p.getUniqueId();
        StatsManager st = plugin.stats();
        List<String> owned = st.ownedTags(id);
        int slot = 0;
        for (Map<?, ?> m : plugin.getConfig().getMapList("tags")) {
            if (slot >= 27) break;
            String tid = String.valueOf(m.get("id"));
            int price = m.get("price") instanceof Number n ? n.intValue() : 0;
            boolean has = price <= 0 || owned.contains(tid);
            boolean sel = tid.equals(st.selectedTag(id));
            ItemStack it = item(Material.NAME_TAG, String.valueOf(m.get("display")),
                    has ? (sel ? "&aEquipped" : "&eClick to equip") : "&7Price: &6" + price + " coins &8(click to buy)");
            if (sel) it = glint(it);
            o[0].setItem(slot++, it);
            h.data.add(tid);
        }
        o[0].setItem(30, item(Material.BARRIER, "&cRemove tag"));
        o[0].setItem(31, ui(item(Material.ARROW, "&7Back"), "back"));
        o[0].setItem(32, item(Material.GOLD_NUGGET, "&6Coins: &f" + st.coins(id)));
        show(p, h.inv);
    }

    private ItemStack topItem(Material m, String title, String field) {
        List<String> lore = new ArrayList<>();
        int i = 1;
        for (Map.Entry<String, Integer> e : plugin.stats().top(field, 10)) lore.add("&7#" + i++ + " &f" + e.getKey() + " &8- &e" + e.getValue());
        if (lore.isEmpty()) lore.add("&7No data yet");
        return item(m, title, lore.toArray(new String[0]));
    }

    public void openCosmetics(Player p) {
        Inventory[] o = new Inventory[1];
        holder("cos", 27, "&5&lCosmetics", o);
        o[0].setItem(11, item(Material.TNT, "&c&lKILL EFFECTS", "&7Shown when you eliminate someone"));
        o[0].setItem(13, item(Material.FEATHER, "&b&lTRAILS", "&7Particles behind you"));
        o[0].setItem(15, item(Material.FIREWORK_ROCKET, "&6&lWIN EFFECTS", "&7Your victory celebration"));
        o[0].setItem(20, ui(item(Material.ARROW, "&e&lARROW TRAILS", "&7Particles behind your arrows"), "bow"));
        o[0].setItem(22, ui(item(Material.IRON_SWORD, "&f&lHIT EFFECTS", "&7Particles or lightning when you hit"), "sword"));
        o[0].setItem(24, ui(item(Material.NETHERITE_CHESTPLATE, "&d&lARMOR TRIMS", "&7Trim pattern on your worn armor"), "classes"));
        o[0].setItem(26, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    private static String rarityLine(Map<?, ?> cm) {
        Object r = cm.get("rarity");
        String s = r == null ? "common" : String.valueOf(r).toLowerCase();
        return switch (s) {
            case "legendary" -> "&6&lLEGENDARY";
            case "epic" -> "&5&lEPIC";
            case "rare" -> "&9&lRARE";
            default -> "&7COMMON";
        };
    }

    public void openCosCat(Player p, String cat) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("coscat", 36, "&5&l" + cat.substring(0, 1).toUpperCase() + cat.substring(1) + " cosmetics", o);
        h.data.add(cat);
        UUID id = p.getUniqueId();
        StatsManager st = plugin.stats();
        int slot = 0;
        for (Map<?, ?> cm : plugin.getConfig().getMapList("cosmetics." + cat)) {
            if (slot >= 27) break;
            String cid = String.valueOf(cm.get("id"));
            int price = cm.get("price") instanceof Number n ? n.intValue() : 0;
            Material mat = Material.matchMaterial(String.valueOf(cm.get("icon")));
            if (mat == null) mat = Material.PAPER;
            boolean has = price <= 0 || st.owned(id, cat).contains(cid);
            boolean sel = cid.equals(st.selected(id, cat));
            ItemStack it = item(mat, String.valueOf(cm.get("name")),
                    (has ? (sel ? "&aEquipped" : "&eLeft-click to equip") : "&7Price: &6" + price + " coins &8(left-click to buy)"), "&7Right-click to preview", rarityLine(cm));
            if (sel) it = glint(it);
            o[0].setItem(slot++, it);
            h.data.add(cid);
        }
        o[0].setItem(30, item(Material.BARRIER, "&cUnequip"));
        o[0].setItem(31, ui(item(Material.ARROW, "&7Back"), "back"));
        o[0].setItem(32, item(Material.GOLD_NUGGET, "&6Coins: &f" + st.coins(id)));
        show(p, h.inv);
    }

    public void openRecipes(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("recipes", 54, "&e&lLegendary recipes", o);
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
        int i = 0;
        for (String lid : plugin.legend().ids()) {
            if (i >= slots.length) break;
            LegendaryItems.Def d = plugin.legend().def(lid);
            ItemStack it = plugin.legend().create(lid);
            ItemMeta meta = it.getItemMeta();
            List<Component> l = new ArrayList<>();
            l.add(Util.comp("&7" + d.ability).decoration(TextDecoration.ITALIC, false));
            l.add(Component.empty());
            l.add(Util.comp("&eClick to see the crafting recipe").decoration(TextDecoration.ITALIC, false));
            meta.lore(l);
            it.setItemMeta(meta);
            o[0].setItem(slots[i++], it);
            h.data.add(lid);
        }
        o[0].setItem(40, item(Material.CRAFTING_TABLE, "&6Crafting rules", "&7Legendaries can only be crafted", "&7inside a match, on a crafting table.", "&7Collect the ingredients from chests."));
        o[0].setItem(49, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    public void openRecipe(Player p, String lid) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("recipe", 45, "&e&lRecipe", o);
        h.data.add(lid);
        LegendaryItems.Def d = plugin.legend().def(lid);
        if (d == null) { openRecipes(p); return; }
        Material[] grid = plugin.legend().grid(lid);
        int[] gs = {10, 11, 12, 19, 20, 21, 28, 29, 30};
        for (int i = 0; i < 9; i++) {
            if (grid[i] == null) o[0].setItem(gs[i], new ItemStack(Material.AIR));
            else {
                ItemStack ing = new ItemStack(grid[i]);
                ItemMeta m = ing.getItemMeta();
                m.lore(List.of(Util.comp("&7Ingredient").decoration(TextDecoration.ITALIC, false)));
                ing.setItemMeta(m);
                o[0].setItem(gs[i], ing);
            }
        }
        o[0].setItem(15, item(Material.LIME_STAINED_GLASS_PANE, "&a=>"));
        o[0].setItem(24, plugin.legend().create(lid));
        List<String> al = new ArrayList<>();
        al.add("&7" + d.ability);
        al.add("");
        al.addAll(Abilities.loreFor(lid));
        o[0].setItem(33, item(Material.BOOK, "&e&l" + d.name, al.toArray(new String[0])));
        o[0].setItem(40, item(Material.ARROW, "&7Back to recipes"));
        show(p, o[0]);
    }

    private ItemStack head(String name, String title, String... lore) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        org.bukkit.inventory.meta.SkullMeta sm = (org.bukkit.inventory.meta.SkullMeta) it.getItemMeta();
        try { sm.setPlayerProfile(Bukkit.createProfile(name)); } catch (Exception ignored) { }
        sm.displayName(Util.comp(title).decoration(TextDecoration.ITALIC, false));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(Util.comp(s).decoration(TextDecoration.ITALIC, false));
        sm.lore(l);
        it.setItemMeta(sm);
        return it;
    }

    public void openTop(Player p) { openTop(p, "kills"); }

    public void openTop(Player p, String field) {
        Inventory[] o = new Inventory[1];
        String label = switch (field) { case "wins" -> "Wins"; case "games" -> "Games played"; case "coins" -> "Coins"; case "elo" -> "Rating"; case "level" -> "Level"; default -> "Kills"; };
        MenuHolder h = holder("top", 54, "&6&lLeaderboard: " + label, o);
        h.data.add(field);
        int[] slots = {13, 21, 23, 29, 30, 31, 32, 33, 38, 42};
        String[] medal = {"&6&l#1 ", "&f&l#2 ", "&c&l#3 "};
        int i = 0;
        for (Map.Entry<String, Integer> e : plugin.stats().top(field, 10)) {
            String t = (i < 3 ? medal[i] : "&7#" + (i + 1) + " ") + "&f" + e.getKey();
            o[0].setItem(slots[i], head(e.getKey(), t, "&7" + label + ": &e" + e.getValue()
                    + (field.equals("elo") ? " &7(" + Progress.tierColor(e.getValue()) + Progress.tierName(e.getValue()) + "&7)" : "")));
            i++;
        }
        if (i == 0) o[0].setItem(22, item(Material.BARRIER, "&7No data yet", "&7Play a match to appear here"));
        UUID id = p.getUniqueId();
        int rank = plugin.stats().rank(id, field);
        int myVal = field.equals("elo") ? plugin.progress().elo(id) : plugin.stats().get(id, field);
        o[0].setItem(45, head(p.getName(), "&b&lYou", "&7" + label + ": &e" + myVal,
                "&7Rank: &e" + (rank < 0 ? "unranked" : "#" + rank)));
        o[0].setItem(46, item(Material.AMETHYST_SHARD, (field.equals("elo") ? "&a" : "&d") + "&lRating"));
        o[0].setItem(51, item(Material.EXPERIENCE_BOTTLE, (field.equals("level") ? "&a" : "&b") + "&lLevel"));
        o[0].setItem(47, item(Material.DIAMOND_SWORD, (field.equals("kills") ? "&a" : "&c") + "&lKills"));
        o[0].setItem(48, item(Material.NETHER_STAR, (field.equals("wins") ? "&a" : "&6") + "&lWins"));
        o[0].setItem(49, item(Material.CLOCK, (field.equals("games") ? "&a" : "&e") + "&lGames"));
        o[0].setItem(50, item(Material.GOLD_INGOT, (field.equals("coins") ? "&a" : "&e") + "&lCoins"));
        o[0].setItem(53, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    public void openQuests(Player p) {
        Inventory[] o = new Inventory[1];
        holder("quests", 27, "&a&lDaily quests", o);
        UUID id = p.getUniqueId();
        int i = 11;
        for (Progress.Quest q : Progress.QUESTS) {
            if (i == 16) i = 12;
            int cur = plugin.progress().questProgress(id, q);
            boolean done = plugin.progress().questDone(id, q);
            ItemStack it = item(q.icon(), (done ? "&a&l" : "&e&l") + q.name(),
                    "&7Progress: &f" + cur + "/" + q.goal(), "&7Reward: &6" + q.coins() + " coins &7+ &b" + q.xp() + " xp",
                    done ? "&aCompleted" : "&7Resets every day");
            o[0].setItem(i++, done ? glint(it) : it);
        }
        o[0].setItem(22, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    public void openProfile(Player p) {
        Inventory[] o = new Inventory[1];
        holder("profile", 27, "&f&lProfile: " + p.getName(), o);
        UUID id = p.getUniqueId();
        StatsManager st = plugin.stats();
        Progress pr = plugin.progress();
        int lvl = pr.level(id), xp = st.get(id, "xp");
        int need = pr.xpForLevel(lvl + 1) - xp;
        int kills = st.get(id, "kills"), deaths = st.get(id, "deaths");
        String kd = deaths == 0 ? String.valueOf(kills) : String.format("%.2f", kills / (double) deaths);
        o[0].setItem(10, head(p.getName(), "&f&l" + p.getName(), "&7Level: &e" + lvl, "&7XP: &b" + xp + " &7(" + need + " to next level)"));
        o[0].setItem(12, item(Material.AMETHYST_SHARD, "&d&lRanked rating", "&7Rating: &e" + pr.elo(id), "&7Tier: " + pr.tierTag(id),
                "&8Bronze, Silver, Gold, Platinum,", "&8Diamond, Champion"));
        o[0].setItem(14, item(Material.DIAMOND_SWORD, "&c&lCombat", "&7Kills: &e" + kills, "&7Deaths: &e" + deaths, "&7K/D: &e" + kd));
        int games = st.get(id, "games"), wins = st.get(id, "wins");
        String wr = games == 0 ? "0%" : Math.round(wins * 100.0 / games) + "%";
        o[0].setItem(16, ui(item(Material.NETHER_STAR, "&6&lMatches", "&7Wins: &e" + wins, "&7Games: &e" + games, "&7Win rate: &e" + wr, "&7Assists: &e" + st.get(id, "assists"),
                "&7Best win streak: &e" + st.get(id, "bestwinstreak"), "&7Coins: &6" + st.coins(id), "&7Achievements: &e" + plugin.achievements().doneCount(id) + "&7/" + plugin.achievements().all.size()), "top"));
        o[0].setItem(22, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    public void openVote(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("vote", 36, "&e&lVote next match", o);
        int slot = 10;
        for (Arena a : plugin.arenas().all()) {
            if (!a.ready() || slot > 16) continue;
            o[0].setItem(slot++, ui(item(Material.FILLED_MAP, "&e&l" + a.name.toUpperCase(), "&7Votes: &f" + plugin.votes().count(a.name), "&aClick to vote"), "arena_open"));
            h.data.add(a.name);
        }
        o[0].setItem(20, ui(item(Material.PLAYER_HEAD, "&a&lSOLO", "&7Everyone for themselves", "&7Votes: &f" + plugin.votes().modeCount("solo"), "&aClick to vote"), "profile"));
        o[0].setItem(22, ui(item(Material.WHITE_BANNER, "&b&lDUOS", "&7Teams of 2", "&7Votes: &f" + plugin.votes().modeCount("duos"), "&aClick to vote"), "team"));
        o[0].setItem(24, ui(item(Material.RED_BANNER, "&c&lSQUADS", "&7Teams of 4", "&7Votes: &f" + plugin.votes().modeCount("squads"), "&aClick to vote"), "team"));
        o[0].setItem(31, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    public void openAchievements(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("ach", 54, "&6&lAchievements", o);
        UUID id = p.getUniqueId();
        Achievements ac = plugin.achievements();
        int slot = 0;
        for (Achievements.Ach a : ac.all) {
            if (slot >= 45) break;
            boolean d = ac.done(id, a);
            int v = Math.min(a.goal(), a.value().apply(id));
            ItemStack it = item(d ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE, (d ? "&a&l" : "&7&l") + a.name(),
                    "&7" + a.desc(), d ? "&aCompleted" : "&7Progress: &f" + v + "&7/&f" + a.goal(), "&7Reward: &6" + a.coins() + " coins");
            ui(it, d ? "check" : "lock");
            o[0].setItem(slot++, it);
        }
        o[0].setItem(49, ui(item(Material.DIAMOND, "&6&lPROGRESS", "&7Completed: &f" + ac.doneCount(id) + "&7/&f" + ac.all.size()), "gem"));
        o[0].setItem(53, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    // ---------- admin panel ----------
    public void openAdmin(Player p) {
        if (!p.hasPermission("hg.admin")) return;
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("admin", 54, "&4&lADMIN PANEL", o);
        for (int i = 0; i < 54; i++) h.data.add("");
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null || !g.active()) { g = null; for (Game x : plugin.games().all()) if (x.active()) { g = x; break; } }
        boolean live = g != null && g.world != null;
        java.util.function.BiConsumer<Integer, Object[]> put = (slot, arr) -> {
            o[0].setItem(slot, (ItemStack) arr[0]);
            h.data.set(slot, (String) arr[1]);
        };
        Game cur = plugin.games().byPlayer(p.getUniqueId());
        String arenaName = cur != null ? cur.arena.name : (g != null ? g.arena.name : "");
        put.accept(10, new Object[]{item(Material.LIME_CONCRETE, "&a&lSTART MATCH", "&7Start now (even 1 player)", "&eClick"), "hg start"});
        put.accept(11, new Object[]{item(Material.RED_CONCRETE, "&c&lSTOP MATCH", "&7End the match and reset", "&eClick"), arenaName.isEmpty() ? "" : "hg stop " + arenaName});
        put.accept(12, new Object[]{item(g != null && g.paused ? Material.CLOCK : Material.COMPASS, g != null && g.paused ? "&a&lRESUME TIMER" : "&e&lPAUSE TIMER", "&7Freeze the match clock"), "hg pause"});
        put.accept(13, new Object[]{item(Material.IRON_SWORD, "&c&lPVP: ON", "&7Force PvP on", g != null && Boolean.TRUE.equals(g.pvpOverride) ? "&aactive" : "&eClick"), "hg pvp on"});
        put.accept(14, new Object[]{item(Material.SHIELD, "&a&lPVP: OFF", "&7Force PvP off", g != null && Boolean.FALSE.equals(g.pvpOverride) ? "&aactive" : "&eClick"), "hg pvp off"});
        put.accept(15, new Object[]{item(Material.REPEATER, "&7&lPVP: AUTO", "&7Follow the normal phases", g != null && g.pvpOverride == null ? "&aactive" : "&eClick"), "hg pvp auto"});
        List<String> info = new ArrayList<>();
        if (live) {
            info.add("&7Phase: &e" + g.state); info.add("&7Time: &e" + Util.fmt(g.elapsed()));
            info.add("&7PvP: &e" + (g.pvpOverride == null ? "auto" : g.pvpOverride ? "forced ON" : "forced OFF"));
            info.add("&7Border: &e" + (int) g.world.getWorldBorder().getSize()); info.add("&7Alive: &e" + g.alive.size());
        } else info.add("&7No running match");
        o[0].setItem(16, item(Material.PAPER, "&f&lMATCH INFO", info.toArray(new String[0])));
        put.accept(19, new Object[]{item(Material.NETHERITE_SWORD, "&c&lPHASE: BRAWL", "&7PvP on, loot fast"), "hg phase brawl"});
        put.accept(20, new Object[]{item(Material.DIAMOND_PICKAXE, "&a&lPHASE: MINING", "&7No PvP, mine and craft"), "hg phase mining"});
        put.accept(21, new Object[]{item(Material.WITHER_SKELETON_SKULL, "&4&lPHASE: DEATHMATCH", "&7Border closes now"), "hg phase deathmatch"});
        put.accept(23, new Object[]{item(Material.GOLDEN_APPLE, "&d&lHEAL ALL", "&7Full health and food"), "hg heal all"});
        put.accept(24, new Object[]{item(Material.COOKED_BEEF, "&6&lFEED ALL", "&7Refill food"), "hg feed all"});
        boolean portals = plugin.getConfig().getBoolean("allow-portals", false);
        boolean cls = plugin.getConfig().getBoolean("classes-enabled", true);
        put.accept(22, new Object[]{item(Material.IRON_CHESTPLATE, "&e&lCLASSES: " + (cls ? "&aON" : "&cOFF"), "&7Off = everyone plays equal", "&eClick to toggle"), "hg classes " + (cls ? "off" : "on")});
        boolean rg = plugin.getConfig().getBoolean("natural-regen", true), tmode = plugin.getConfig().getBoolean("team-mode", true),
                ff = plugin.getConfig().getBoolean("team-friendly-fire", false), af = plugin.getConfig().getBoolean("auto-fill-teams", true);
        put.accept(17, new Object[]{item(Material.GLISTERING_MELON_SLICE, "&d&lREGEN: " + (rg ? "&aON" : "&cOFF"), "&7Natural health regeneration", "&eClick to toggle"), "hg regen " + (rg ? "off" : "on")});
        put.accept(27, new Object[]{item(Material.WHITE_BANNER, "&b&lTEAM SIZE: &f" + plugin.getConfig().getInt("team-size", 2), "&7Max players per team", "&eClick: 1 > 2 > 3 > 4"), "hg teamsize next"});
        put.accept(35, new Object[]{item(Material.BLUE_BANNER, "&b&lTEAMS: " + (tmode ? "&aON" : "&cOFF"), "&7Off = everyone plays solo", "&eClick to toggle"), "hg teammode " + (tmode ? "off" : "on")});
        put.accept(36, new Object[]{item(Material.TNT, "&c&lFRIENDLY FIRE: " + (ff ? "&aON" : "&cOFF"), "&7Teammates can hurt each other", "&eClick to toggle"), "hg friendlyfire " + (ff ? "off" : "on")});
        put.accept(45, new Object[]{item(Material.HOPPER, "&e&lAUTO-FILL: " + (af ? "&aON" : "&cOFF"), "&7Pair solo players into teams", "&eClick to toggle"), "hg autofill " + (af ? "off" : "on")});
        put.accept(26, new Object[]{item(Material.TOTEM_OF_UNDYING, "&a&lREVIVE ALL", "&7Bring back everyone eliminated"), "hg revive all"});
        put.accept(25, new Object[]{item(Material.OBSIDIAN, "&5&lPORTALS: " + (portals ? "&aON" : "&cOFF"), "&7Nether and end portals in matches", "&eClick to toggle"), "hg portals " + (portals ? "off" : "on")});
        int bs = 28;
        for (int size : new int[]{1500, 1000, 500, 250, 100, 40}) {
            put.accept(bs++, new Object[]{item(Material.WHITE_STAINED_GLASS_PANE, "&6&lBORDER " + size, "&7Shrinks over 30 seconds"), "hg border " + size + " 30"});
        }
        put.accept(34, new Object[]{item(Material.BARRIER, "&6&lBORDER INSTANT 1500", "&7Reset the border now"), "hg border 1500"});
        int es = 37;
        for (String ev : plugin.events().names()) {
            if (es > 43) break;
            put.accept(es++, new Object[]{item(Material.FIREWORK_STAR, "&d&lEVENT: " + ev, "&7Trigger it now"), "hg event " + ev});
        }
        int ms = 46;
        put.accept(ms++, new Object[]{item(Material.GRAY_DYE, "&7&lMUTATION: none", "&7Next match: no mutation"), "hg mutation none"});
        for (String mu : plugin.mutations().names()) {
            if (ms > 51) break;
            put.accept(ms++, new Object[]{item(Material.GLOWSTONE_DUST, "&b&lMUTATION: " + mu.replace('_', ' '), "&7Force it for the next match"), "hg mutation " + mu});
        }
        put.accept(44, new Object[]{item(Material.PLAYER_HEAD, "&f&lPLAYERS", "&7Left-click: teleport", "&7Right-click: kick", "&7Shift-click: eliminate"), "@players"});
        put.accept(52, new Object[]{item(Material.NETHER_STAR, "&6&lANNOUNCE", "&7Type: /hg announce <text>"), ""});
        o[0].setItem(53, item(Material.BARRIER, "&cClose"));
        h.data.set(53, "@close");
        show(p, o[0]);
    }

    public void openAdminPlayers(Player p) {
        if (!p.hasPermission("hg.admin")) return;
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("adminplayers", 54, "&4&lPLAYERS &7(L=tp, R=kick, Shift=kill)", o);
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null || !g.active()) { g = null; for (Game x : plugin.games().all()) if (x.active()) { g = x; break; } }
        int slot = 0;
        if (g != null) for (UUID id : g.alive) {
            Player t = Bukkit.getPlayer(id);
            if (t == null || slot >= 45) continue;
            o[0].setItem(slot++, head(t.getName(), "&f" + t.getName(), "&7Health: &c" + (int) t.getHealth(), "&7Kills: &e" + g.kills.getOrDefault(id, 0)));
            h.data.add(t.getName());
        }
        o[0].setItem(49, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    public void openSpectate(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("spec", 54, "&b&lSpectate players", o);
        Game g = plugin.games().byPlayer(p.getUniqueId());
        int slot = 0;
        if (g != null) for (UUID id : g.alive) {
            Player t = Bukkit.getPlayer(id);
            if (t == null || slot >= 45) continue;
            int hp = (int) Math.ceil(t.getHealth());
            StringBuilder bar = new StringBuilder("&c");
            for (int i = 0; i < 10; i++) { if (i == (hp + 1) / 2) bar.append("&8"); bar.append("\u2764"); }
            String tn = g.teamName.get(g.team.get(id));
            o[0].setItem(slot++, head(t.getName(), plugin.tags().fullL(t),
                    bar.toString() + " &7" + hp,
                    "&7Kills: &e" + g.kills.getOrDefault(id, 0) + "  &7Damage: &6" + (int) (double) g.damage.getOrDefault(id, 0.0),
                    tn != null ? "&7Team: &f" + tn : "&7Solo", "&aClick to teleport"));
            h.data.add(t.getName());
        }
        o[0].setItem(45, ui(item(Material.COMPASS, "&b&lNEAREST PLAYER", "&7Teleport to the closest player"), "compass"));
        o[0].setItem(46, ui(item(Material.ENDER_EYE, "&d&lRANDOM PLAYER", "&7Teleport to a random player"), "bolt"));
        o[0].setItem(49, ui(item(Material.BARRIER, "&cClose"), "close"));
        show(p, o[0]);
    }

    public void openGuide(Player p) {
        Inventory[] o = new Inventory[1];
        holder("guide", 36, "&b&lGame guide", o);
        o[0].setItem(10, item(Material.CLOCK, "&e&lMatch phases", "&7Waiting, cage countdown, grace period,", "&7fight, then deathmatch.", "&7Winner gets coins and a win effect."));
        o[0].setItem(11, item(Material.BARRIER, "&c&lBorder", "&7The border shrinks in stages.", "&7Outside it you take damage.", "&7Final stage is the deathmatch."));
        o[0].setItem(12, item(Material.CHEST, "&6&lChests", "&7Gold beam = cornucopia loot (best).", "&7White beam = normal chest.", "&7Chests refill later in the match."));
        o[0].setItem(13, item(Material.ENDER_CHEST, "&d&lSupply drops & feast", "&7Drops fall from the sky with rare loot.", "&7Follow the beam particles."));
        o[0].setItem(14, item(Material.TNT, "&c&lRandom events", "&7Meteor shower, blackout, loot refill,", "&7low gravity, mob wave, speed rush."));
        o[0].setItem(15, item(Material.COMPASS, "&b&lTracker & skill", "&7Slot 9: tracker compass (nearest enemy).", "&7Slot 8: your class skill."));
        o[0].setItem(16, item(Material.CHEST_MINECART, "&e&lDeath crates", "&7When a player dies, their items", "&7stay in a glowing crate."));
        o[0].setItem(19, item(Material.WHITE_BANNER, "&b&lTeams", "&7/hg team invite <player>", "&7/hg tc <msg> for team chat."));
        o[0].setItem(20, item(Material.IRON_SWORD, "&a&lClasses", "&7miner, warrior, archer, looter, trapper.", "&7Upgrade with coins (max level 5)."));
        o[0].setItem(21, item(Material.NETHER_STAR, "&6&lLegendaries", "&7Craft them mid-match from chest loot.", "&7See the Recipes menu."));
        o[0].setItem(22, item(Material.NAME_TAG, "&d&lTags & cosmetics", "&7Buy with coins from winning and kills."));
        o[0].setItem(31, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    public void openTeam(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("team", 27, "&b&lTeam", o);
        UUID id = p.getUniqueId();
        List<String> lore = new ArrayList<>();
        Game g = plugin.games().byPlayer(id);
        String title = "&b&lYour party";
        if (g != null && g.active()) {
            Integer t = g.team.get(id);
            title = "&b&lTeam " + (g.teamSize(t) > 1 ? g.teamLabel(t) : "(solo)");
            for (UUID m : g.alive) {
                Player q = Bukkit.getPlayer(m);
                if (q != null && t != null && t.equals(g.team.get(m))) lore.add("&7- &f" + q.getName() + " &c" + (int) Math.ceil(q.getHealth()) + "hp");
            }
            lore.add("&7Size: &f" + g.teamSize(t) + "&7/" + plugin.teams().maxSize());
        } else {
            for (String n : plugin.teams().names(id)) lore.add("&7- &f" + n);
            if (lore.isEmpty()) lore.add("&7You are not in a party");
            lore.add("&7Max size: &f" + plugin.teams().maxSize());
        }
        o[0].setItem(11, item(Material.WHITE_BANNER, title, lore.toArray(new String[0])));
        o[0].setItem(13, item(Material.EMERALD, "&a&lInvite a player", g != null && g.active() ? "&7Pick an alive solo player" : "&7Pick from online players"));
        o[0].setItem(15, item(Material.BARRIER, "&cLeave team"));
        o[0].setItem(17, ui(item(Material.NAME_TAG, "&e&lRENAME TEAM", "&7Click, then type the new name", "&72-10 letters or numbers"), "tags"));
        o[0].setItem(22, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, h.inv);
    }

    public void openInvite(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("invite", 54, "&a&lInvite a player", o);
        Game g = plugin.games().byPlayer(p.getUniqueId());
        boolean inMatch = g != null && g.active();
        int slot = 0;
        for (Player t : Bukkit.getOnlinePlayers()) {
            if (t.equals(p) || slot >= 45) continue;
            if (inMatch) {
                if (!g.alive.contains(t.getUniqueId()) || g.teamSize(g.team.get(t.getUniqueId())) > 1) continue;
            } else if (plugin.teams().inParty(t.getUniqueId())) continue;
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta sm = (SkullMeta) head.getItemMeta();
            sm.setOwningPlayer(t);
            sm.displayName(Util.comp("&f" + t.getName()).decoration(TextDecoration.ITALIC, false));
            sm.lore(List.of(Util.comp("&eClick to invite").decoration(TextDecoration.ITALIC, false)));
            head.setItemMeta(sm);
            o[0].setItem(slot++, head);
            h.data.add(t.getName());
        }
        o[0].setItem(49, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, h.inv);
    }

    private int onlineFriends(UUID id) {
        int n = 0;
        for (UUID u : plugin.friends().list(id)) if (Bukkit.getPlayer(u) != null) n++;
        return n;
    }

    public void openFriends(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("friends", 54, "&d&lFriends", o);
        UUID id = p.getUniqueId();
        List<UUID> fl = plugin.friends().list(id);
        fl.sort((x, y) -> Boolean.compare(Bukkit.getPlayer(y) != null, Bukkit.getPlayer(x) != null));
        int slot = 0;
        for (UUID u : fl) {
            if (slot >= 45) break;
            Player f = Bukkit.getPlayer(u);
            Game g = f == null ? null : plugin.games().byPlayer(u);
            String nm = plugin.stats().name(u);
            o[0].setItem(slot++, head(nm, (f != null ? "&a" : "&7") + nm,
                    f == null ? "&8Offline" : g != null ? "&aIn a match &7(" + g.arena.name + ")" : "&aOnline &7(lobby)",
                    f != null && g != null ? "&eLeft-click: join their match" : "&8Not joinable", "&cRight-click: remove"));
            h.data.add(nm);
        }
        o[0].setItem(49, ui(item(Material.EMERALD, "&a&lADD A FRIEND", "&7Type &e/friend add <name>", "&7The player must be online"), "team"));
        o[0].setItem(53, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    public void openPass(Player p) {
        Inventory[] o = new Inventory[1];
        MenuHolder h = holder("pass", 45, "&5&lBattle Pass", o);
        UUID id = p.getUniqueId();
        Social so = plugin.social();
        int cur = so.bpTier(id), tiers = Math.min(30, so.bpTiers());
        for (int t = 1; t <= tiers; t++) {
            String tag = so.bpTag(t);
            boolean got = t <= cur;
            ItemStack it = item(got ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE,
                    (got ? "&a&lTier " : "&7&lTier ") + t,
                    "&7Reward: &6" + so.bpCoins(t) + " coins" + (tag != null ? " &7+ tag " + plugin.tags().tagDisplay(tag) : ""),
                    got ? "&aUnlocked" : "&8Locked");
            ui(it, got ? "check" : "lock");
            if (tag != null) it = glint(it);
            o[0].setItem(t - 1, it);
        }
        int xp = plugin.stats().get(id, "bpxp");
        int per = so.bpPerTier();
        o[0].setItem(40, ui(item(Material.NETHER_STAR, "&5&lYOUR PASS", "&7Tier: &f" + cur + "&7/" + tiers,
                cur >= tiers ? "&aMaxed out!" : "&7Next tier: &f" + (xp % per) + "&7/" + per + " xp", "&7Earn XP by playing, kills and wins"), "bp"));
        o[0].setItem(44, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    private List<Map<?, ?>> styleList(String kind) { return plugin.getConfig().getMapList(kind.equals("emote") ? "emotes" : "kill-messages"); }

    public void openStyle(Player p, String kind) {
        Inventory[] o = new Inventory[1];
        boolean em = kind.equals("emote");
        MenuHolder h = holder("style", 36, em ? "&d&lEmotes" : "&c&lKill messages", o);
        h.data.add(kind);
        UUID id = p.getUniqueId();
        StatsManager st = plugin.stats();
        int slot = 0;
        for (Map<?, ?> cm : styleList(kind)) {
            if (slot >= 27) break;
            String cid = String.valueOf(cm.get("id"));
            int price = cm.get("price") instanceof Number n ? n.intValue() : 0;
            Material mat = Material.matchMaterial(String.valueOf(cm.get("icon")));
            if (mat == null) mat = Material.PAPER;
            boolean has = price <= 0 || st.owned(id, kind).contains(cid);
            boolean sel = !em && cid.equals(st.selected(id, kind));
            String preview = String.valueOf(cm.get("text")).replace("%killer%", p.getName()).replace("%victim%", "Enemy");
            ItemStack it = item(mat, String.valueOf(cm.get("name")), "&7" + (em ? p.getName() + " " : "") + preview,
                    has ? (em ? "&eClick to use" : (sel ? "&aEquipped" : "&eClick to equip")) : "&7Price: &6" + price + " coins &8(click to buy)");
            if (sel) it = glint(it);
            o[0].setItem(slot++, it);
            h.data.add(cid);
        }
        o[0].setItem(4, item(Material.GOLD_NUGGET, "&6Coins: &f" + st.coins(id)));
        if (!em) o[0].setItem(30, ui(item(Material.BARRIER, "&cUnequip"), "close"));
        o[0].setItem(31, ui(item(Material.ARROW, "&7Back"), "back"));
        show(p, o[0]);
    }

    // ---------- click handling ----------
    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        InventoryHolder top = e.getView().getTopInventory().getHolder();
        if (top instanceof MenuHolder h) {
            e.setCancelled(true);
            if (e.getClickedInventory() == null || !e.getClickedInventory().equals(e.getView().getTopInventory())) return;
            org.bukkit.inventory.ItemStack ci = e.getCurrentItem();
            if (ci != null && ci.getType() != Material.AIR && !(ci.getType() == Material.GRAY_STAINED_GLASS_PANE && ci.hasItemMeta() && ci.getItemMeta().hasItemModel() && "ui/blank".equals(ci.getItemMeta().getItemModel().getKey())))
                p.playSound(p.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.6f, 1.25f);
            handle(p, h, e.getRawSlot(), e.getClick());
            return;
        }
        // lobby items can't be moved around while not in an active match
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if ((g == null || !g.active()) && !p.hasPermission("hg.admin")) {
            if (actionOf(e.getCurrentItem()) != null || actionOf(e.getCursor()) != null) e.setCancelled(true);
            if (e.getClick() == ClickType.NUMBER_KEY) e.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof MenuHolder) e.setCancelled(true);
    }

    private void handle(Player p, MenuHolder h, int slot, ClickType click) {
        UUID id = p.getUniqueId();
        switch (h.type) {
            case "main" -> {
                switch (slot) {
                    case 10 -> openArenas(p);
                    case 11 -> openClasses(p);
                    case 12 -> openTags(p);
                    case 13 -> openCosmetics(p);
                    case 22 -> openRecipes(p);
                    case 21 -> openGuide(p);
                    case 19 -> openQuests(p);
                    case 20 -> openProfile(p);
                    case 23 -> openVote(p);
                    case 16 -> openProfile(p);
                    case 14 -> openTop(p);
                    case 15 -> openTeam(p);
                    case 26 -> openAdmin(p);
                    case 17 -> { plugin.social().daily(p, true); openMain(p); }
                    case 9 -> openAchievements(p);
                    case 3 -> openFriends(p);
                    case 18 -> openStyle(p, "emote");
                    case 24 -> openStyle(p, "killmsg");
                    case 25 -> openPass(p);
                    default -> {}
                }
            }
            case "arenas" -> {
                if (slot == 31) { openMain(p); return; }
                int i = (slot % 9) - 1;
                if (slot < 10 || slot > 25 || i < 0 || i >= h.data.size()) return;
                p.closeInventory();
                Bukkit.dispatchCommand(p, (click.isRightClick() ? "hg watch " : "hg join ") + h.data.get(i));
            }
            case "classes" -> {
                if (slot == 22) { openMain(p); return; }
                int i = slot - 10;
                if (i < 0 || i >= h.data.size()) return;
                String c = h.data.get(i);
                if (click.isRightClick()) {
                    int cost = plugin.stats().upgradeCost(id, c);
                    if (plugin.stats().upgrade(id, c)) Util.send(p, c + " upgraded to level " + plugin.stats().classLevel(id, c) + " for " + cost + " coins.");
                    else Util.send(p, "You need " + cost + " coins (max level 5).");
                } else {
                    plugin.stats().setClass(id, c);
                    Util.send(p, "Class set to &e" + c + "&7. It applies when the next match starts.");
                }
                plugin.stats().save();
                openClasses(p);
            }
            case "tags" -> {
                if (slot == 31) { openMain(p); return; }
                if (slot == 30) {
                    plugin.stats().setTag(id, null);
                    plugin.tags().apply(p);
                    plugin.stats().save();
                    openTags(p);
                    return;
                }
                if (slot < 0 || slot >= h.data.size()) return;
                String tid = h.data.get(slot);
                int price = 0;
                for (Map<?, ?> m : plugin.getConfig().getMapList("tags"))
                    if (tid.equals(String.valueOf(m.get("id"))) && m.get("price") instanceof Number n) price = n.intValue();
                if (price > 0 && !plugin.stats().ownedTags(id).contains(tid)) {
                    if (!plugin.stats().spend(id, price)) { Util.send(p, "You need " + price + " coins for that tag."); return; }
                    plugin.stats().addTag(id, tid);
                    Util.send(p, "Tag unlocked!");
                }
                plugin.stats().setTag(id, tid);
                plugin.tags().apply(p);
                plugin.stats().save();
                openTags(p);
            }
            case "top" -> {
                switch (slot) {
                    case 46 -> openTop(p, "elo");
                    case 51 -> openTop(p, "level");
                    case 47 -> openTop(p, "kills");
                    case 48 -> openTop(p, "wins");
                    case 49 -> openTop(p, "games");
                    case 50 -> openTop(p, "coins");
                    case 53 -> openMain(p);
                    default -> {}
                }
            }
            case "recipes" -> {
                if (slot == 49) { openMain(p); return; }
                int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
                for (int i = 0; i < slots.length && i < h.data.size(); i++) if (slots[i] == slot) { openRecipe(p, h.data.get(i)); return; }
            }
            case "recipe" -> { if (slot == 40) openRecipes(p); }
            case "guide" -> { if (slot == 31) openMain(p); }
            case "quests", "profile" -> { if (slot == 22) openMain(p); }
            case "ach" -> { if (slot == 53) openMain(p); }
            case "friends" -> {
                if (slot == 53) { openMain(p); return; }
                if (slot < 0 || slot >= h.data.size()) return;
                String nm = h.data.get(slot);
                if (click.isRightClick()) { plugin.friends().remove(p, nm); openFriends(p); }
                else { p.closeInventory(); plugin.friends().join(p, nm); }
            }
            case "vote" -> {
                if (slot == 31) { openMain(p); return; }
                if (slot == 20 || slot == 22 || slot == 24) {
                    String mode = slot == 20 ? "solo" : slot == 22 ? "duos" : "squads";
                    plugin.votes().voteMode(id, mode);
                    Util.send(p, "Voted for &e" + mode);
                    openVote(p);
                    return;
                }
                if (slot >= 10 && slot <= 16 && slot - 10 < h.data.size()) {
                    plugin.votes().vote(id, h.data.get(slot - 10));
                    Util.send(p, "Voted for &e" + h.data.get(slot - 10));
                    openVote(p);
                }
            }
            case "admin" -> {
                if (!p.hasPermission("hg.admin") || slot < 0 || slot >= h.data.size()) return;
                String cmd = h.data.get(slot);
                if (cmd.isEmpty()) return;
                if (cmd.equals("@close")) { p.closeInventory(); return; }
                if (cmd.equals("@players")) { openAdminPlayers(p); return; }
                Bukkit.dispatchCommand(p, cmd);
                Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() instanceof MenuHolder mh && mh.type.equals("admin")) openAdmin(p); }, 2L);
            }
            case "adminplayers" -> {
                if (!p.hasPermission("hg.admin")) return;
                if (slot == 49) { openAdmin(p); return; }
                if (slot >= 0 && slot < h.data.size()) {
                    String n = h.data.get(slot);
                    if (click.isShiftClick()) Bukkit.dispatchCommand(p, "hg kill " + n);
                    else if (click.isRightClick()) Bukkit.dispatchCommand(p, "hg kick " + n);
                    else { Player t = Bukkit.getPlayerExact(n); if (t != null) { p.teleport(t.getLocation().add(0, 1, 0)); p.closeInventory(); return; } }
                    Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) openAdminPlayers(p); }, 2L);
                }
            }
            case "pass" -> { if (slot == 44) openMain(p); }
            case "style" -> {
                String kind = h.data.get(0);
                boolean em = kind.equals("emote");
                if (slot == 31) { openMain(p); return; }
                if (slot == 30 && !em) { plugin.stats().setSelected(id, kind, null); openStyle(p, kind); return; }
                if (slot < 0 || slot >= 27 || slot + 1 >= h.data.size()) return;
                String cid = h.data.get(slot + 1);
                int price = 0;
                for (Map<?, ?> cm : styleList(kind)) if (cid.equals(String.valueOf(cm.get("id")))) price = cm.get("price") instanceof Number n ? n.intValue() : 0;
                boolean has = price <= 0 || plugin.stats().owned(id, kind).contains(cid);
                if (!has) {
                    if (plugin.stats().spend(id, price)) { plugin.stats().addOwned(id, kind, cid); Util.send(p, "Bought for " + price + " coins."); }
                    else { Util.send(p, "You need " + price + " coins."); return; }
                }
                if (em) { p.closeInventory(); plugin.social().emote(p, cid); return; }
                plugin.stats().setSelected(id, kind, cid);
                openStyle(p, kind);
            }
            case "spec" -> {
                if (slot == 49) { p.closeInventory(); return; }
                if (slot == 45 || slot == 46) {
                    Player best = null; double bd = Double.MAX_VALUE;
                    java.util.List<Player> cands = new ArrayList<>();
                    for (String n : h.data) { Player t = Bukkit.getPlayerExact(n); if (t != null && t.getWorld().equals(p.getWorld())) cands.add(t); }
                    if (cands.isEmpty()) return;
                    if (slot == 46) best = cands.get(new java.util.Random().nextInt(cands.size()));
                    else for (Player t : cands) { double d = t.getLocation().distanceSquared(p.getLocation()); if (d < bd) { bd = d; best = t; } }
                    p.teleport(best.getLocation().add(0, 2, 0)); p.closeInventory();
                    return;
                }
                if (slot >= 0 && slot < h.data.size()) {
                    Player t = Bukkit.getPlayerExact(h.data.get(slot));
                    if (t != null) { p.teleport(t.getLocation().add(0, 2, 0)); p.closeInventory(); }
                }
            }
            case "cos" -> {
                switch (slot) {
                    case 11 -> openCosCat(p, "kill");
                    case 13 -> openCosCat(p, "trail");
                    case 15 -> openCosCat(p, "win");
                    case 20 -> openCosCat(p, "arrow");
                    case 22 -> openCosCat(p, "hit");
                    case 24 -> openCosCat(p, "trim");
                    case 26 -> openMain(p);
                    default -> {}
                }
            }
            case "coscat" -> {
                String cat = h.data.get(0);
                if (slot == 31) { openCosmetics(p); return; }
                if (slot == 30) {
                    plugin.stats().setSelected(id, cat, null);
                    plugin.stats().save();
                    openCosCat(p, cat);
                    return;
                }
                int i = slot + 1;
                if (slot < 0 || i >= h.data.size()) return;
                String cid = h.data.get(i);
                if (click.isRightClick()) {
                    if (cat.equals("arrow") || cat.equals("hit") || cat.equals("trim")) { Util.send(p, "Equip it and try it in a match."); return; }
                    p.closeInventory(); plugin.effects().preview(p, cat, cid); return;
                }
                int price = 0;
                for (Map<?, ?> cm : plugin.getConfig().getMapList("cosmetics." + cat))
                    if (cid.equals(String.valueOf(cm.get("id"))) && cm.get("price") instanceof Number n) price = n.intValue();
                if (price > 0 && !plugin.stats().owned(id, cat).contains(cid)) {
                    if (!plugin.stats().spend(id, price)) { Util.send(p, "You need " + price + " coins for that."); return; }
                    plugin.stats().addOwned(id, cat, cid);
                    Util.send(p, "Cosmetic unlocked!");
                }
                plugin.stats().setSelected(id, cat, cid);
                plugin.stats().save();
                openCosCat(p, cat);
            }
            case "team" -> {
                switch (slot) {
                    case 13 -> openInvite(p);
                    case 15 -> { plugin.teams().leave(p); openTeam(p); }
                    case 17 -> {
                        p.closeInventory();
                        p.sendMessage(Component.text("[CLICK HERE TO RENAME YOUR TEAM]", net.kyori.adventure.text.format.NamedTextColor.YELLOW, TextDecoration.BOLD)
                                .clickEvent(net.kyori.adventure.text.event.ClickEvent.suggestCommand("/team name ")));
                    }
                    case 22 -> openMain(p);
                    default -> {}
                }
            }
            case "invite" -> {
                if (slot == 49) { openTeam(p); return; }
                if (slot < 0 || slot >= h.data.size()) return;
                Player t = Bukkit.getPlayerExact(h.data.get(slot));
                if (t == null) { Util.send(p, "That player went offline."); return; }
                plugin.teams().invite(p, t);
                p.closeInventory();
            }
            default -> {}
        }
    }

    // ---------- lobby items ----------
    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        String a = actionOf(e.getItem());
        if (a == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        switch (a) {
            case "play" -> openArenas(p);
            case "classes" -> openClasses(p);
            case "tags" -> openTags(p);
            case "emotes" -> openStyle(p, "emote");
            case "menu" -> openMain(p);
            case "leave" -> Bukkit.dispatchCommand(p, "hg leave");
            default -> {}
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        Game g = plugin.games().byPlayer(e.getPlayer().getUniqueId());
        if (actionOf(e.getItemDrop().getItemStack()) != null || ((g == null || !g.active()) && !e.getPlayer().hasPermission("hg.admin"))) e.setCancelled(true);
    }

    // ---------- join, quit, lobby protection ----------
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.stats().setName(p.getUniqueId(), p.getName());
        plugin.tags().apply(p);
        plugin.tags().nametags(Bukkit.getScoreboardManager().getMainScoreboard(), Bukkit.getOnlinePlayers());
        if (plugin.getConfig().getBoolean("auto-lobby-on-join", true)) {
            p.getInventory().clear();
            p.getInventory().setArmorContents(new ItemStack[4]);
            p.setHealth(20.0);
            p.setFoodLevel(20);
            p.setGameMode(GameMode.ADVENTURE);
            p.teleport(plugin.lobby());
            giveLobbyItems(p, false);
            plugin.autoJoin(p);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> plugin.tags().refreshTabText(), 20L);
        sendPack(p);
    }

    private void sendPack(Player p) {
        String url = plugin.getConfig().getString("resource-pack.url", "");
        String sha = plugin.getConfig().getString("resource-pack.sha1", "");
        if (url == null || url.isBlank() || !plugin.getConfig().getBoolean("resource-pack.enabled", true)) return;
        byte[] hash = null;
        if (sha != null && sha.length() == 40) {
            hash = new byte[20];
            for (int i = 0; i < 20; i++) hash[i] = (byte) Integer.parseInt(sha.substring(i * 2, i * 2 + 2), 16);
        }
        final byte[] h = hash;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) p.setResourcePack(url, h, Util.comp("&cRUMOUR &7textures for legendary weapons"),
                    plugin.getConfig().getBoolean("resource-pack.force", true));
        }, 10L);
    }

    /** Players must accept and load the resource pack, otherwise they are removed. Bedrock (names starting with ".") and staff are exempt. */
    @EventHandler
    public void onPack(org.bukkit.event.player.PlayerResourcePackStatusEvent e) {
        if (!plugin.getConfig().getBoolean("resource-pack.enabled", true) || !plugin.getConfig().getBoolean("resource-pack.kick-on-fail", true)) return;
        Player p = e.getPlayer();
        if (p.getName().startsWith(".") || p.hasPermission("hg.packbypass")) return;
        switch (e.getStatus()) {
            case DECLINED, FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD, DISCARDED ->
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (p.isOnline()) p.kick(Util.comp("&cYou must accept the RUMOUR resource pack to play.\n&7Server list > edit this server > Server Resource Packs: &eEnabled\n&7then join again. Help: discord.gg/qg9BGnj9dr"));
                    });
            default -> { }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.teams().quit(e.getPlayer());
        plugin.effects().clearBar(e.getPlayer().getUniqueId());
        plugin.stats().save();
    }

    private boolean inLobby(Player p) {
        Game g = plugin.games().byPlayer(p.getUniqueId());
        return g == null || !g.active();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (inLobby(e.getPlayer()) && !e.getPlayer().hasPermission("hg.admin")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (inLobby(e.getPlayer()) && !e.getPlayer().hasPermission("hg.admin")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && inLobby(p)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && inLobby(p)) e.setCancelled(true);
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (e.getTo() == null || e.getTo().getY() > -20) return;
        Player p = e.getPlayer();
        if (inLobby(p)) p.teleport(plugin.lobby());
    }
}
