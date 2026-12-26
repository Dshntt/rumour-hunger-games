package gg.rumours.hunger;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public class ArenaManager {
    private final HungerPlugin plugin;
    private final File file;
    private final Map<String, Arena> arenas = new LinkedHashMap<>();

    public ArenaManager(HungerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "arenas.yml");
        load();
    }

    private void load() {
        arenas.clear();
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = y.getConfigurationSection("arenas");
        if (root == null) return;
        for (String k : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(k);
            if (s != null) arenas.put(k.toLowerCase(), Arena.load(k, s));
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Arena a : arenas.values()) a.save(y.createSection("arenas." + a.name));
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save arenas.yml: " + e.getMessage());
        }
    }

    public Arena get(String name) { return name == null ? null : arenas.get(name.toLowerCase()); }
    public Collection<Arena> all() { return arenas.values(); }

    public Arena create(String name, String template) {
        Arena a = new Arena(name, template);
        arenas.put(name.toLowerCase(), a);
        save();
        return a;
    }

    public boolean delete(String name) {
        boolean r = arenas.remove(name.toLowerCase()) != null;
        if (r) save();
        return r;
    }
}
