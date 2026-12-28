package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ranked seasons: every season_days the rating is soft-reset and the top players get coin rewards. */
public class Season {
    private final HungerPlugin plugin;

    public Season(HungerPlugin plugin) {
        this.plugin = plugin;
        if (plugin.stats().rawLong("season.end", 0) == 0) startNew(false);
        new BukkitRunnable() { @Override public void run() { check(); } }.runTaskTimer(plugin, 1200L, 1200L);
    }

    public int number() { return (int) plugin.stats().rawLong("season.number", 1); }
    public long endsAt() { return plugin.stats().rawLong("season.end", 0); }

    private void check() {
        if (plugin.getConfig().getBoolean("season.enabled", true) && System.currentTimeMillis() >= endsAt()) end();
    }

    private void startNew(boolean inc) {
        if (inc) plugin.stats().rawSet("season.number", (long) number() + 1);
        long days = Math.max(1, plugin.getConfig().getInt("season.days", 30));
        plugin.stats().rawSet("season.end", System.currentTimeMillis() + days * 86400000L);
        plugin.stats().save();
    }

    /** Pays the top players and soft-resets everyone's rating toward 1000. */
    public void end() {
        List<Map.Entry<String, Integer>> top = plugin.stats().top("elo", 10);
        List<Integer> rewards = plugin.getConfig().getIntegerList("season.rewards");
        int n = number();
        StringBuilder sb = new StringBuilder("&6&lSEASON " + n + " ENDED! &7Top players: ");
        for (int i = 0; i < Math.min(3, top.size()); i++) sb.append("&e#").append(i + 1).append(" ").append(top.get(i).getKey()).append(" ");
        Bukkit.broadcast(Util.comp(sb.toString()));
        for (UUID id : plugin.stats().allIds()) {
            int e = plugin.progress().elo(id);
            int rank = -1;
            for (int i = 0; i < top.size(); i++) if (top.get(i).getKey().equalsIgnoreCase(plugin.stats().name(id))) rank = i;
            if (rank >= 0 && rank < rewards.size()) {
                plugin.stats().addCoins(id, rewards.get(rank));
                Player p = Bukkit.getPlayer(id);
                if (p != null) Util.send(p, "Season reward: &e+" + rewards.get(rank) + " coins &7(rank #" + (rank + 1) + ")");
            }
            plugin.stats().setInt(id, "elo", 1000 + (e - 1000) / 2);
        }
        startNew(true);
        Bukkit.broadcast(Util.comp("&a&lSEASON " + number() + " started! &7Your rating was soft-reset."));
    }

    public void info(CommandSender s) {
        long left = Math.max(0, endsAt() - System.currentTimeMillis()) / 1000;
        Util.send(s, "&6&lSeason " + number() + " &7- ends in &e" + left / 86400 + "d " + (left % 86400) / 3600 + "h");
        if (s instanceof Player p) Util.send(s, "Your rating: &e" + plugin.progress().elo(p.getUniqueId()) + " &7(" + plugin.progress().tierTag(p.getUniqueId()) + "&7)");
        int i = 1;
        for (var en : plugin.stats().top("elo", 5)) s.sendMessage(Util.c("&7#" + i++ + " &f" + en.getKey() + " &8- &e" + en.getValue()));
    }
}
