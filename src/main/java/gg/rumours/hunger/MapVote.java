package gg.rumours.hunger;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Next-map vote. Players vote at the end of a match, the winner is used when everyone re-queues. */
public class MapVote {
    private final HungerPlugin plugin;
    private final Map<UUID, String> votes = new HashMap<>();

    public MapVote(HungerPlugin plugin) { this.plugin = plugin; }

    public void vote(UUID id, String arena) { votes.put(id, arena.toLowerCase()); }
    public int count(String arena) {
        int n = 0;
        for (String v : votes.values()) if (v.equals(arena.toLowerCase())) n++;
        return n;
    }
    public void clear() { votes.clear(); }

    /** Joinable game with the most votes, or null when nobody voted. */
    public Game pick() {
        Game best = null;
        int bv = 0;
        for (Arena a : plugin.arenas().all()) {
            if (!a.ready()) continue;
            Game g = plugin.games().get(a);
            if (g.state != Game.State.WAITING && g.state != Game.State.STARTING) continue;
            int c = count(a.name);
            if (c > bv) { bv = c; best = g; }
        }
        return best;
    }
}
