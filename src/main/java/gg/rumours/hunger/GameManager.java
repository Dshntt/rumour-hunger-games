package gg.rumours.hunger;

import org.bukkit.World;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class GameManager {
    private final HungerPlugin plugin;
    private final Map<String, Game> games = new LinkedHashMap<>();

    public GameManager(HungerPlugin plugin) { this.plugin = plugin; }

    public Game get(Arena a) {
        return games.computeIfAbsent(a.name.toLowerCase(), k -> new Game(plugin, a));
    }

    public Game byPlayer(UUID id) {
        for (Game g : games.values()) if (g.players.contains(id)) return g;
        return null;
    }

    public Game byWorld(World w) {
        for (Game g : games.values()) if (g.world != null && g.world.equals(w)) return g;
        return null;
    }

    public Game findJoinable() {
        Game best = null;
        for (Arena a : plugin.arenas().all()) {
            if (!a.ready()) continue;
            Game g = get(a);
            if (g.state != Game.State.WAITING && g.state != Game.State.STARTING) continue;
            if (best == null || g.players.size() > best.players.size()) best = g;
        }
        return best;
    }

    public Iterable<Game> all() { return games.values(); }

    public void stopAll() {
        for (Game g : games.values()) g.forceStop();
        games.clear();
    }

    public void remove(String name) {
        Game g = games.remove(name.toLowerCase());
        if (g != null) g.forceStop();
    }
}
