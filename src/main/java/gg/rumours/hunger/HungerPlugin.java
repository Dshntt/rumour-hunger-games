package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

public class HungerPlugin extends JavaPlugin {
    private ArenaManager arenas;
    private GameManager games;
    private StatsManager stats;
    private LootManager loot;
    private LegendaryItems legend;
    private TeamManager teams;
    private TagManager tags;
    private Effects effects;
    private MenuManager menus;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        stats = new StatsManager(this);
        loot = new LootManager(this);
        legend = new LegendaryItems(this);
        arenas = new ArenaManager(this);
        teams = new TeamManager(this);
        tags = new TagManager(this);
        effects = new Effects(this);
        menus = new MenuManager(this);
        games = new GameManager(this);
        getServer().getPluginManager().registerEvents(new GameListener(this), this);
        getServer().getPluginManager().registerEvents(legend, this);
        getServer().getPluginManager().registerEvents(menus, this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        legend.startTrails();
        getServer().getScheduler().runTaskTimer(this, () -> tags.refreshTabText(), 100L, 100L);
        getServer().getScheduler().runTaskTimer(this, () -> stats.save(), 6000L, 6000L);
        getServer().getScheduler().runTaskLater(this, () -> tags.applyAll(), 20L);
        legend.registerRecipes();
        HgCommand cmd = new HgCommand(this);
        getCommand("hg").setExecutor(cmd);
        getCommand("hg").setTabCompleter(cmd);
        getLogger().info("RumourHungerGames enabled, " + arenas.all().size() + " arena(s) loaded.");
    }

    @Override
    public void onDisable() {
        if (games != null) games.stopAll();
        if (stats != null) stats.save();
    }

    public ArenaManager arenas() { return arenas; }
    public GameManager games() { return games; }
    public StatsManager stats() { return stats; }
    public LootManager loot() { return loot; }
    public LegendaryItems legend() { return legend; }
    public TeamManager teams() { return teams; }
    public TagManager tags() { return tags; }
    public Effects effects() { return effects; }
    public MenuManager menus() { return menus; }

    public Location lobby() {
        World w = Bukkit.getWorld(getConfig().getString("lobby-world", "world"));
        if (w == null) w = Bukkit.getWorlds().get(0);
        if (getConfig().contains("lobby.x")) {
            return new Location(w, getConfig().getDouble("lobby.x"), getConfig().getDouble("lobby.y"),
                    getConfig().getDouble("lobby.z"), (float) getConfig().getDouble("lobby.yaw"),
                    (float) getConfig().getDouble("lobby.pitch"));
        }
        return w.getSpawnLocation();
    }
}
