package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Lobby spleef: break the snow under the others while you wait for the match. /hg spleef set */
public class Spleef implements Listener {
    private final HungerPlugin plugin;
    private final NamespacedKey key;
    private final Set<UUID> round = new HashSet<>();
    private boolean running;
    private long idleSince;

    public Spleef(HungerPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "spleef_tool");
        new BukkitRunnable() { @Override public void run() { tick(); } }.runTaskTimer(plugin, 40L, 5L);
    }

    private int size() { return Math.max(5, plugin.getConfig().getInt("spleef.size", 13)); }

    private Location base() {
        List<String> l = plugin.stats().rawList("spleef.pos");
        if (l.isEmpty()) return null;
        try {
            String[] p = l.get(0).split(",");
            World w = Bukkit.getWorld(p[0]);
            return w == null ? null : new Location(w, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
        } catch (Exception e) { return null; }
    }

    /** Builds the platform with its centre under the given location and remembers it. */
    public void set(Location at) {
        Location b = at.getBlock().getLocation().add(0, -1, 0);
        plugin.stats().rawSetList("spleef.pos", List.of(b.getWorld().getName() + "," + b.getBlockX() + "," + b.getBlockY() + "," + b.getBlockZ()));
        plugin.stats().save();
        build();
    }

    public void build() {
        Location b = base();
        if (b == null) return;
        int r = size() / 2;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            b.getWorld().getBlockAt(b.getBlockX() + x, b.getBlockY(), b.getBlockZ() + z).setType(Material.SNOW_BLOCK, false);
            // low fence so people don't fall off by accident at the edge
            if (Math.abs(x) == r || Math.abs(z) == r) b.getWorld().getBlockAt(b.getBlockX() + x, b.getBlockY() + 1, b.getBlockZ() + z).setType(Material.OAK_FENCE, false);
        }
    }

    private boolean inside(Location l, Location b, int pad) {
        int r = size() / 2 + pad;
        return l.getWorld().equals(b.getWorld()) && Math.abs(l.getX() - b.getX()) <= r + 0.5 && Math.abs(l.getZ() - b.getZ()) <= r + 0.5
                && l.getY() >= b.getY() - 1 && l.getY() <= b.getY() + 4;
    }

    private boolean eligible(Player p) {
        Game g = plugin.games().byPlayer(p.getUniqueId());
        return g == null || !g.active();
    }

    private ItemStack tool() {
        ItemStack it = new ItemStack(Material.IRON_SHOVEL);
        ItemMeta m = it.getItemMeta();
        m.displayName(Util.comp("&b&lSpleef Shovel"));
        m.addEnchant(Enchantment.EFFICIENCY, 5, true);
        m.setUnbreakable(true);
        m.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    private boolean hasTool(Player p) {
        for (ItemStack i : p.getInventory().getContents())
            if (i != null && i.hasItemMeta() && i.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE)) return true;
        return false;
    }

    private void removeTool(Player p) {
        for (ItemStack i : p.getInventory().getContents())
            if (i != null && i.hasItemMeta() && i.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE)) p.getInventory().remove(i);
    }

    private void tick() {
        if (!plugin.getConfig().getBoolean("spleef.enabled", true)) return;
        Location b = base();
        if (b == null) return;
        Set<UUID> in = new HashSet<>();
        for (Player p : b.getWorld().getPlayers()) {
            if (!eligible(p)) { if (hasTool(p)) removeTool(p); continue; }
            if (inside(p.getLocation(), b, 0)) {
                in.add(p.getUniqueId());
                if (!hasTool(p)) p.getInventory().addItem(tool());
            } else if (hasTool(p)) {
                removeTool(p);
            }
        }
        if (!running) {
            if (in.size() >= 2) {
                running = true; round.clear(); round.addAll(in);
                for (UUID id : in) { Player p = Bukkit.getPlayer(id); if (p != null) Util.send(p, "&b&lSPLEEF! &7Break the snow, last one standing wins &e" + plugin.getConfig().getInt("spleef.reward", 25) + " coins&7."); }
            } else if (in.isEmpty() && System.currentTimeMillis() - idleSince > 30000) {
                idleSince = System.currentTimeMillis();
                build();
            }
            return;
        }
        // running round: anyone who fell below the platform is out
        for (UUID id : new HashSet<>(round)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !eligible(p)) { round.remove(id); continue; }
            if (p.getLocation().getY() < b.getY() - 2) {
                round.remove(id);
                removeTool(p);
                p.teleport(plugin.lobby());
                Util.send(p, "&cYou fell! &7Better luck next round.");
            }
        }
        if (round.size() <= 1) {
            if (round.size() == 1) {
                Player w = Bukkit.getPlayer(round.iterator().next());
                if (w != null) {
                    plugin.stats().addCoins(w.getUniqueId(), plugin.getConfig().getInt("spleef.reward", 25));
                    Bukkit.broadcast(Util.comp("&b&lSPLEEF &e" + w.getName() + " &7won the lobby spleef!"));
                    w.teleport(b.clone().add(0.5, 1.1, 0.5));
                }
            }
            running = false; round.clear(); idleSince = System.currentTimeMillis();
            Bukkit.getScheduler().runTaskLater(plugin, this::build, 60L);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBreak(BlockBreakEvent e) {
        Location b = base();
        if (b == null || e.getBlock().getType() != Material.SNOW_BLOCK) return;
        if (!eligible(e.getPlayer()) || !inside(e.getBlock().getLocation(), b, 0) || e.getBlock().getY() != b.getBlockY()) return;
        e.setCancelled(false);
        e.setDropItems(false);
    }
}
