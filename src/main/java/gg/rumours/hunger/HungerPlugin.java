package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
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
    private MapGenerator mapgen;
    private Extras extras;
    private RandomEvents events;
    private Progress progress;
    private Abilities abilities;
    private Bounties bounties;
    private Mutations mutations;
    private LuckyBlocks lucky;
    private MapVote votes;
    private Spectator spectator;
    private Discord discord;
    private Social social;
    private Ping ping;
    private Gear gear;
    private Season season;
    private Traps traps;
    private Spleef spleef;
    private Bets bets;
    private AntiCheat anticheat;
    private Holos holos;
    private Friends friends;
    private Achievements achievements;
    private WebApi web;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Icons.enabled = getConfig().getBoolean("ui.badges", true);
        stats = new StatsManager(this);
        loot = new LootManager(this);
        legend = new LegendaryItems(this);
        arenas = new ArenaManager(this);
        teams = new TeamManager(this);
        tags = new TagManager(this);
        effects = new Effects(this);
        menus = new MenuManager(this);
        mapgen = new MapGenerator(this);
        extras = new Extras(this);
        events = new RandomEvents(this);
        progress = new Progress(this);
        abilities = new Abilities(this);
        bounties = new Bounties(this);
        mutations = new Mutations(this);
        lucky = new LuckyBlocks(this);
        votes = new MapVote(this);
        spectator = new Spectator(this);
        discord = new Discord(this);
        social = new Social(this);
        ping = new Ping(this);
        gear = new Gear(this);
        friends = new Friends(this);
        season = new Season(this);
        for (org.bukkit.World w : Bukkit.getWorlds()) locatorBar(w);
        traps = new Traps(this);
        spleef = new Spleef(this);
        bets = new Bets(this);
        anticheat = new AntiCheat(this);
        holos = new Holos(this);
        achievements = new Achievements(this);
        games = new GameManager(this);
        getServer().getPluginManager().registerEvents(new GameListener(this), this);
        getServer().getPluginManager().registerEvents(legend, this);
        getServer().getPluginManager().registerEvents(menus, this);
        getServer().getPluginManager().registerEvents(extras, this);
        getServer().getPluginManager().registerEvents(progress, this);
        getServer().getPluginManager().registerEvents(social, this);
        getServer().getPluginManager().registerEvents(ping, this);
        getServer().getPluginManager().registerEvents(gear, this);
        getServer().getPluginManager().registerEvents(traps, this);
        getServer().getPluginManager().registerEvents(spleef, this);
        getServer().getPluginManager().registerEvents(anticheat, this);
        getServer().getPluginManager().registerEvents(abilities, this);
        getServer().getPluginManager().registerEvents(mutations, this);
        getServer().getPluginManager().registerEvents(lucky, this);
        if (getConfig().getBoolean("web.enabled", false)) { web = new WebApi(this); web.start(); }
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        legend.startTrails();
        getServer().getScheduler().runTaskTimer(this, () -> tags.applyAll(), 100L, 60L);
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
        if (web != null) web.stop();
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
    public MapGenerator mapgen() { return mapgen; }
    public Extras extras() { return extras; }
    public RandomEvents events() { return events; }
    public Progress progress() { return progress; }
    public Abilities abilities() { return abilities; }
    public Bounties bounties() { return bounties; }
    public Mutations mutations() { return mutations; }
    public LuckyBlocks lucky() { return lucky; }
    public MapVote votes() { return votes; }
    public Spectator spectator() { return spectator; }
    public Discord discord() { return discord; }
    public Social social() { return social; }
    public Ping ping() { return ping; }
    public Friends friends() { return friends; }
    public Season season() { return season; }

    /** Turns the 1.21.6+ locator bar (player waypoints on the XP bar) on or off. Config: locator-bar. */
    @SuppressWarnings("unchecked")
    public void locatorBar(org.bukkit.World w) {
        try {
            org.bukkit.GameRule<?> r = org.bukkit.GameRule.getByName("locatorBar");
            if (r == null) r = org.bukkit.GameRule.getByName("locator_bar");
            if (r != null) w.setGameRule((org.bukkit.GameRule<Boolean>) r, getConfig().getBoolean("locator-bar", false));
        } catch (Throwable ignored) { }
    }
    public Bets bets() { return bets; }
    public Spleef spleef() { return spleef; }
    public Holos holos() { return holos; }
    public Achievements achievements() { return achievements; }
    public WebApi web() { return web; }

    /**
     * Where players wait between matches. If /hg setlobby was used, that spot is used.
     * Otherwise players wait inside the first ready arena's template world (direct world join, no separate lobby).
     */
    public Location lobby() {
        if (getConfig().contains("lobby.x")) {
            World w = Bukkit.getWorld(getConfig().getString("lobby-world", "world"));
            if (w == null) w = Bukkit.getWorlds().get(0);
            return new Location(w, getConfig().getDouble("lobby.x"), getConfig().getDouble("lobby.y"),
                    getConfig().getDouble("lobby.z"), (float) getConfig().getDouble("lobby.yaw"),
                    (float) getConfig().getDouble("lobby.pitch"));
        }
        for (Arena a : arenas.all()) {
            if (!a.ready()) continue;
            World w = Bukkit.getWorld(a.template);
            if (w == null) w = new WorldCreator(a.template).createWorld();
            if (w != null) return a.loc(w, a.cornucopia).add(0, 0.5, 0);
        }
        return Bukkit.getWorlds().get(0).getSpawnLocation();
    }

    /** Puts a player into the best waiting match automatically (direct world join). */
    public void autoJoin(Player p) {
        if (!getConfig().getBoolean("auto-join-match", true)) return;
        if (games.byPlayer(p.getUniqueId()) != null) return;
        Game g = votes.pick();
        if (g == null) g = games.findJoinable();
        if (g == null) {
            if (getConfig().getBoolean("late-join-enabled", true)) {
                for (Game r : games.all()) if (r.active() && r.joinRunning(p)) return;
            }
            for (Game r : games.all()) if (r.active()) { r.watch(p); return; }
            Util.send(p, "A match is in progress or no arena is set up. You will join the next match automatically.");
            return;
        }
        g.join(p);
    }

    public void autoJoinAll() {
        for (Player p : Bukkit.getOnlinePlayers()) autoJoin(p);
        votes.clear();
    }
}
