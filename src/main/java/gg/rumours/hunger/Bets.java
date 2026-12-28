package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Spectators bet coins on a living player. /hg bet <player> <coins>. Config: bets.* */
public class Bets {
    private record Bet(UUID target, int amount, int alive) { }

    private final HungerPlugin plugin;
    private final Map<Game, Map<UUID, Bet>> bets = new HashMap<>();

    public Bets(HungerPlugin plugin) { this.plugin = plugin; }

    public void place(Player p, String targetName, String amountText) {
        if (!plugin.getConfig().getBoolean("bets.enabled", true)) { Util.send(p, "Betting is off."); return; }
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g == null || !g.active() || g.alive.contains(p.getUniqueId())) { Util.send(p, "You can bet only while spectating a running match."); return; }
        Player t = targetName == null ? null : Bukkit.getPlayerExact(targetName);
        if (t == null || !g.alive.contains(t.getUniqueId())) { Util.send(p, "Usage: &e/hg bet <alive player> <coins>"); return; }
        int min = plugin.getConfig().getInt("bets.min", 10), max = plugin.getConfig().getInt("bets.max", 500), amt;
        try { amt = Integer.parseInt(amountText); } catch (Exception e) { Util.send(p, "Usage: &e/hg bet <alive player> <coins> &7(" + min + "-" + max + ")"); return; }
        if (amt < min || amt > max) { Util.send(p, "Bet between &e" + min + " &7and &e" + max + " &7coins."); return; }
        Map<UUID, Bet> m = bets.computeIfAbsent(g, k -> new HashMap<>());
        if (m.containsKey(p.getUniqueId())) { Util.send(p, "You already placed a bet this match."); return; }
        if (!plugin.stats().spend(p.getUniqueId(), amt)) { Util.send(p, "You don't have " + amt + " coins."); return; }
        m.put(p.getUniqueId(), new Bet(t.getUniqueId(), amt, g.alive.size()));
        Util.send(p, "Bet &e" + amt + " &7coins on &a" + t.getName() + "&7. Payout x" + odds(g.alive.size()) + " if they win.");
    }

    private double odds(int alive) {
        double o = Math.max(1.5, alive * plugin.getConfig().getDouble("bets.odds-per-player", 0.6));
        return Math.round(Math.min(o, plugin.getConfig().getDouble("bets.max-odds", 8.0)) * 10) / 10.0;
    }

    /** Called when a match ends: pays bettors whose pick won. */
    public void settle(Game g, List<UUID> winners) {
        Map<UUID, Bet> m = bets.remove(g);
        if (m == null) return;
        for (var en : m.entrySet()) {
            Player p = Bukkit.getPlayer(en.getKey());
            Bet b = en.getValue();
            if (winners.contains(b.target())) {
                int pay = (int) Math.round(b.amount() * odds(b.alive()));
                plugin.stats().addCoins(en.getKey(), pay);
                if (p != null) Util.send(p, "&a&lBET WON! &7+&e" + pay + " &7coins");
            } else if (p != null) Util.send(p, "&cBet lost. &7-" + b.amount() + " coins");
        }
        plugin.stats().save();
    }

    public void clear(Game g) { bets.remove(g); }
}
