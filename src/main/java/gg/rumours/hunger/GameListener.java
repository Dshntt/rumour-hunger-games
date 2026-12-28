package gg.rumours.hunger;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class GameListener implements Listener {
    private final HungerPlugin plugin;

    public GameListener(HungerPlugin plugin) { this.plugin = plugin; }

    static Player attackerOf(Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Game g = plugin.games().byPlayer(victim.getUniqueId());
        if (g == null) return;
        Player attacker = attackerOf(e.getDamager());
        if (attacker == null) return;
        if (attacker.equals(victim)) return;
        if (!g.active() || !g.pvpAllowed()) {
            e.setCancelled(true);
            return;
        }
        if (g.sameTeam(attacker, victim) && !plugin.getConfig().getBoolean("team-friendly-fire", false)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null) return;
        if (!g.active() || !g.alive.contains(p.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (p.getHealth() - e.getFinalDamage() > 0) return;
        if (p.getInventory().getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || p.getInventory().getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING) return;
        e.setCancelled(true);
        Player killer = e instanceof EntityDamageByEntityEvent ee ? attackerOf(ee.getDamager()) : null;
        g.handleDeath(p, killer);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(org.bukkit.event.player.PlayerPortalEvent e) {
        Game g = plugin.games().byPlayer(e.getPlayer().getUniqueId());
        if (g != null && !plugin.getConfig().getBoolean("allow-portals", false)) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(net.kyori.adventure.text.Component.text("Portals are disabled in matches.", net.kyori.adventure.text.format.NamedTextColor.RED));
        }
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
    public void onTeamCmd(org.bukkit.event.player.PlayerCommandPreprocessEvent e) {
        String m = e.getMessage();
        String low = m.toLowerCase();
        for (String alias : new String[]{"/team", "/party"}) {
            if (low.equals(alias) || low.startsWith(alias + " ")) { e.setMessage("/hg team" + m.substring(alias.length())); return; }
        }
        if (low.startsWith("/tc ")) e.setMessage("/hg tc" + m.substring(3));
        if (low.equals("/emote") || low.startsWith("/emote ")) e.setMessage("/hg emote" + m.substring(6));
        if (low.equals("/friend") || low.startsWith("/friend ")) e.setMessage("/hg friend" + m.substring(7));
        if (low.equals("/friends") || low.startsWith("/friends ")) e.setMessage("/hg friend" + m.substring(8));
        if (low.equals("/ping") || low.startsWith("/ping ")) e.setMessage("/hg ping" + m.substring(5));
        if (low.equals("/e") || low.startsWith("/e ")) e.setMessage("/hg emote" + m.substring(2));
    }

    /** Shift + right-click a player (outside a running match) = team invite. */
    @EventHandler
    public void onInvite(org.bukkit.event.player.PlayerInteractEntityEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        if (!(e.getRightClicked() instanceof Player t) || !e.getPlayer().isSneaking()) return;
        Game g = plugin.games().byPlayer(e.getPlayer().getUniqueId());
        if (g != null && g.active() && !e.getPlayer().getInventory().getItemInMainHand().getType().isAir()) return;
        e.setCancelled(true);
        plugin.teams().invite(e.getPlayer(), t);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Game g = plugin.games().byPlayer(e.getPlayer().getUniqueId());
        if (g != null) g.leave(e.getPlayer(), true);
    }

    @EventHandler
    public void onFood(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g != null && !g.active()) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Game g = plugin.games().byPlayer(e.getPlayer().getUniqueId());
        if (g == null) return;
        if (!g.active() || !g.alive.contains(e.getPlayer().getUniqueId())
                || !plugin.getConfig().getBoolean("allow-block-break", true)) { e.setCancelled(true); return; }
        if (inSpawn(g, e.getBlock())) { e.setCancelled(true); spawnMsg(e.getPlayer()); return; }
        // a broken chest must never give loot again if someone puts one back
        if (isContainer(e.getBlock().getType())) g.filled.add(Game.key(e.getBlock()));
    }

    private static boolean isContainer(org.bukkit.Material m) {
        return m == org.bukkit.Material.CHEST || m == org.bukkit.Material.TRAPPED_CHEST || m == org.bukkit.Material.BARREL;
    }

    /** True for blocks inside the protected spawn (cornucopia) area. Config: spawn-protect.* */
    private boolean inSpawn(Game g, org.bukkit.block.Block b) {
        if (!plugin.getConfig().getBoolean("spawn-protect.enabled", true) || g.world == null || !b.getWorld().equals(g.world)) return false;
        org.bukkit.Location c = g.cornucopia();
        if (c == null) return false;
        double r = plugin.getConfig().getDouble("spawn-protect.radius", 16);
        double dx = b.getX() + 0.5 - c.getX(), dz = b.getZ() + 0.5 - c.getZ();
        return dx * dx + dz * dz <= r * r;
    }

    private void spawnMsg(Player p) { p.sendActionBar(Util.comp("&cThe spawn area is protected.")); }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Game g = plugin.games().byPlayer(e.getPlayer().getUniqueId());
        if (g == null) return;
        if (!g.active() || !g.alive.contains(e.getPlayer().getUniqueId())) { e.setCancelled(true); return; }
        if (inSpawn(g, e.getBlock())) { e.setCancelled(true); spawnMsg(e.getPlayer()); return; }
        // chests placed by players are empty (no free loot by place / break / place)
        if (isContainer(e.getBlock().getType())) g.filled.add(Game.key(e.getBlock()));
    }

    /** Chests fill with loot the first time they are opened in a match. */
    @EventHandler
    public void onOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null || g.world == null) return;
        Inventory inv = e.getInventory();
        InventoryHolder h = inv.getHolder();
        Block b = null;
        if (h instanceof Chest c) b = c.getBlock();
        else if (h instanceof DoubleChest dc && dc.getLeftSide() instanceof Chest c2) b = c2.getBlock();
        if (b == null || !b.getWorld().equals(g.world)) return;
        if (g.filled.add(Game.key(b))) {
            plugin.progress().quest(p.getUniqueId(), "chests", 1);
            plugin.stats().inc(p.getUniqueId(), "chests", 1);
            if (plugin.stats().get(p.getUniqueId(), "chests") % 25 == 0) plugin.achievements().check(p.getUniqueId());
            double radius = plugin.getConfig().getDouble("center-chest-radius", 12);
            var corn = g.cornucopia();
            double dx = b.getX() - corn.getX(), dz = b.getZ() - corn.getZ();
            String tier = Math.sqrt(dx * dx + dz * dz) <= radius ? "center" : "normal";
            String under = switch (b.getRelative(org.bukkit.block.BlockFace.DOWN).getType()) {
                case MOSSY_STONE_BRICKS -> "ruin";
                case POLISHED_ANDESITE -> "tower";
                case CHISELED_SANDSTONE -> "temple";
                case PACKED_ICE -> "frost";
                case SPRUCE_PLANKS -> "camp";
                case GILDED_BLACKSTONE -> "nether";
                default -> null;
            };
            if (under != null && tier.equals("normal") && plugin.loot().has(under)) tier = under;
            plugin.loot().fill(inv, tier);
        }
    }
}
