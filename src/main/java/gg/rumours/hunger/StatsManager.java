package gg.rumours.hunger;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Simple YAML stats and coins. plugins/RumourHungerGames/stats.yml can feed the website leaderboard. */
public class StatsManager {
    private final HungerPlugin plugin;
    private final File file;
    private final YamlConfiguration y;

    public StatsManager(HungerPlugin plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "stats.yml");
        this.y = YamlConfiguration.loadConfiguration(file);
    }

    private String k(UUID id, String f) { return "players." + id + "." + f; }
    public int get(UUID id, String f) { return y.getInt(k(id, f), 0); }
    private void add(UUID id, String f, int n) { y.set(k(id, f), get(id, f) + n); }

    public void inc(UUID id, String f, int n) { add(id, f, n); }
    public void setInt(UUID id, String f, int v) { y.set(k(id, f), v); }
    public boolean has(UUID id, String f) { return y.contains(k(id, f)); }
    public java.util.List<String> getList(UUID id, String f) { return y.getStringList(k(id, f)); }
    public void setList(UUID id, String f, java.util.List<String> v) { y.set(k(id, f), v); }
    public String getStr(UUID id, String f) { return y.getString(k(id, f)); }
    public void setStr(UUID id, String f, String v) { y.set(k(id, f), v); }
    public void addKill(UUID id) { add(id, "kills", 1); }
    public void addWin(UUID id) { add(id, "wins", 1); }
    public void addDeath(UUID id) { add(id, "deaths", 1); }
    /** 1-based rank of a player for a stat, or -1 if they have none. */
    public int rank(UUID id, String field) {
        int mine = get(id, field);
        if (mine <= 0) return -1;
        int r = 1;
        var sec = y.getConfigurationSection("players");
        if (sec != null) for (String key : sec.getKeys(false)) if (y.getInt("players." + key + "." + field, 0) > mine) r++;
        return r;
    }
    public void addGame(UUID id) { add(id, "games", 1); }
    public void addCoins(UUID id, int n) { add(id, "coins", n); }
    public int coins(UUID id) { return get(id, "coins"); }

    public String playerClass(UUID id) { return y.getString(k(id, "class")); }
    public void setClass(UUID id, String c) { y.set(k(id, "class"), c); }
    public int classLevel(UUID id, String c) { return Math.max(1, y.getInt(k(id, "levels." + c), 1)); }
    public int upgradeCost(UUID id, String c) { return 100 * classLevel(id, c); }

    public boolean upgrade(UUID id, String c) {
        int cost = upgradeCost(id, c);
        if (coins(id) < cost || classLevel(id, c) >= 5) return false;
        addCoins(id, -cost);
        y.set(k(id, "levels." + c), classLevel(id, c) + 1);
        return true;
    }


    // ---------- names, tags, leaderboards ----------
    public void setName(UUID id, String name) { y.set(k(id, "name"), name); }
    public long rawLong(String path, long def) { return y.getLong(path, def); }
    public void rawSet(String path, Object v) { y.set(path, v); }
    public java.util.List<String> rawList(String path) { return y.getStringList(path); }
    public void rawSetList(String path, java.util.List<String> v) { y.set(path, v); }
    public java.util.List<UUID> allIds() {
        java.util.List<UUID> out = new ArrayList<>();
        var sec = y.getConfigurationSection("players");
        if (sec != null) for (String key : sec.getKeys(false)) { try { out.add(UUID.fromString(key)); } catch (Exception ignored) { } }
        return out;
    }
    public String name(UUID id) { return y.getString(k(id, "name"), "unknown"); }
    public boolean spend(UUID id, int n) {
        if (coins(id) < n) return false;
        addCoins(id, -n);
        return true;
    }
    public List<String> ownedTags(UUID id) { return y.getStringList(k(id, "tags")); }
    public void addTag(UUID id, String tag) {
        List<String> l = new ArrayList<>(ownedTags(id));
        if (!l.contains(tag)) l.add(tag);
        y.set(k(id, "tags"), l);
    }
    public String selectedTag(UUID id) { return y.getString(k(id, "tag")); }
    public void setTag(UUID id, String tag) { y.set(k(id, "tag"), tag); }

    /** Top N players by a stat field (kills, wins, games, coins). Returns name -> value, highest first. */
    public List<Map.Entry<String, Integer>> top(String field, int n) {
        List<Map.Entry<String, Integer>> out = new ArrayList<>();
        var sec = y.getConfigurationSection("players");
        if (sec == null) return out;
        for (String key : sec.getKeys(false)) {
            int v = y.getInt("players." + key + "." + field, 0);
            if (v > 0) out.add(Map.entry(y.getString("players." + key + ".name", "unknown"), v));
        }
        out.sort(Comparator.comparingInt((Map.Entry<String, Integer> e) -> e.getValue()).reversed());
        return out.size() > n ? new ArrayList<>(out.subList(0, n)) : out;
    }

    // ---------- cosmetics ----------
    public List<String> owned(UUID id, String cat) { return y.getStringList(k(id, "cos." + cat + ".owned")); }
    public void addOwned(UUID id, String cat, String item) {
        List<String> l = new ArrayList<>(owned(id, cat));
        if (!l.contains(item)) l.add(item);
        y.set(k(id, "cos." + cat + ".owned"), l);
    }
    public String selected(UUID id, String cat) { return y.getString(k(id, "cos." + cat + ".sel")); }
    public void setSelected(UUID id, String cat, String item) { y.set(k(id, "cos." + cat + ".sel"), item); }

    public void save() {
        try {
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save stats.yml: " + e.getMessage());
        }
    }
}
