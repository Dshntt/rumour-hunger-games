package gg.rumours.hunger;

import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/** Long-term goals with coin rewards. Values are read from stats, so every goal is checked from one place. */
public class Achievements {
    public record Ach(String id, String name, String desc, int goal, int coins, Function<UUID, Integer> value) {}

    public final List<Ach> all = new ArrayList<>();
    private final HungerPlugin plugin;

    public Achievements(HungerPlugin plugin) {
        this.plugin = plugin;
        StatsManager s = plugin.stats();
        add("kills_1", "First Blood", "Eliminate a player", 1, 10, id -> s.get(id, "kills"));
        add("kills_25", "Hunter", "Get 25 kills", 25, 50, id -> s.get(id, "kills"));
        add("kills_100", "Slayer", "Get 100 kills", 100, 150, id -> s.get(id, "kills"));
        add("kills_500", "Exterminator", "Get 500 kills", 500, 500, id -> s.get(id, "kills"));
        add("wins_1", "Winner", "Win a match", 1, 30, id -> s.get(id, "wins"));
        add("wins_10", "Champion", "Win 10 matches", 10, 150, id -> s.get(id, "wins"));
        add("wins_50", "Legend", "Win 50 matches", 50, 600, id -> s.get(id, "wins"));
        add("games_10", "Regular", "Play 10 matches", 10, 40, id -> s.get(id, "games"));
        add("games_100", "Veteran", "Play 100 matches", 100, 300, id -> s.get(id, "games"));
        add("assists_25", "Wingman", "Get 25 assists", 25, 80, id -> s.get(id, "assists"));
        add("assists_100", "Support Main", "Get 100 assists", 100, 250, id -> s.get(id, "assists"));
        add("craft_1", "Blacksmith", "Craft a legendary", 1, 40, id -> s.get(id, "crafted"));
        add("craft_10", "Legendary Smith", "Craft 10 legendaries", 10, 250, id -> s.get(id, "crafted"));
        add("chests_100", "Looter", "Open 100 chests", 100, 80, id -> s.get(id, "chests"));
        add("chests_1000", "Hoarder", "Open 1000 chests", 1000, 400, id -> s.get(id, "chests"));
        add("streak_3", "On Fire", "Win 3 matches in a row", 3, 150, id -> s.get(id, "bestwinstreak"));
        add("streak_5", "Untouchable", "Win 5 matches in a row", 5, 400, id -> s.get(id, "bestwinstreak"));
        add("mk_5", "Rampage", "Get 5 kills in one match", 5, 100, id -> s.get(id, "maxmatchkills"));
        add("mk_10", "Massacre", "Get 10 kills in one match", 10, 300, id -> s.get(id, "maxmatchkills"));
        add("level_10", "Rising Star", "Reach level 10", 10, 100, id -> plugin.progress().level(id));
        add("level_25", "Seasoned", "Reach level 25", 25, 300, id -> plugin.progress().level(id));
        add("level_50", "Elite", "Reach level 50", 50, 800, id -> plugin.progress().level(id));
        add("pass_30", "Pass Master", "Finish the battle pass", 30, 300, id -> plugin.social().bpTier(id));
        add("daily_7", "Loyal", "Reach a 7 day login streak", 7, 150, id -> s.get(id, "daily.streak"));
        add("rating_1500", "Diamond Rank", "Reach 1500 rating", 1500, 300, id -> plugin.progress().elo(id));
        add("coins_1000", "Rich", "Hold 1000 coins at once", 1000, 100, id -> s.coins(id));
    }

    private void add(String id, String name, String desc, int goal, int coins, Function<UUID, Integer> v) {
        all.add(new Ach(id, name, desc, goal, coins, v));
    }

    public boolean done(UUID id, Ach a) { return plugin.stats().get(id, "ach." + a.id()) == 1; }
    public int doneCount(UUID id) { int n = 0; for (Ach a : all) if (done(id, a)) n++; return n; }

    public void check(UUID id) {
        for (Ach a : all) {
            if (done(id, a)) continue;
            if (a.value().apply(id) < a.goal()) continue;
            plugin.stats().setInt(id, "ach." + a.id(), 1);
            plugin.stats().addCoins(id, a.coins());
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.showTitle(Title.title(Util.comp("&6&l\u2605 ACHIEVEMENT"), Util.comp("&f" + a.name() + " &7(+" + a.coins() + " coins)")));
                p.sendMessage(Util.comp("&6&l\u2605 ACHIEVEMENT &f" + a.name() + " &8- &7" + a.desc() + " &6+" + a.coins() + " coins"));
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
        }
    }
}
