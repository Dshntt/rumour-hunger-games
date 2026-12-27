package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.UUID;

/** Kill streaks and the bounty on the hottest player. */
public class Bounties {
    private final HungerPlugin plugin;

    public Bounties(HungerPlugin plugin) { this.plugin = plugin; }

    public void onKill(Game g, Player killer, Player victim) {
        UUID vid = victim.getUniqueId();
        boolean hadBounty = vid.equals(g.bounty);
        g.streak.remove(vid);
        if (hadBounty) clear(g);
        if (killer == null || killer.equals(victim)) return;
        UUID kid = killer.getUniqueId();
        if (hadBounty) {
            int reward = plugin.getConfig().getInt("bounty.reward", 50);
            plugin.stats().addCoins(kid, reward);
            g.broadcast("&6" + killer.getName() + " &7claimed the bounty on &c" + victim.getName() + " &7(+" + reward + " coins)");
            killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
        }
        int s = g.streak.merge(kid, 1, Integer::sum);
        String msg = switch (s) {
            case 3 -> "is on a &cKILLING SPREE";
            case 5 -> "is on a &4&lRAMPAGE";
            case 7 -> "is &5&lUNSTOPPABLE";
            case 10 -> "is &d&lGODLIKE";
            default -> null;
        };
        int sc = plugin.getConfig().getInt("rewards.streak-coins." + s, 0);
        if (sc > 0) {
            plugin.stats().addCoins(kid, sc);
            killer.showTitle(net.kyori.adventure.title.Title.title(Util.comp("&c&l" + s + " KILL STREAK"), Util.comp("&6+" + sc + " coins")));
        }
        if (msg != null) {
            g.broadcast("&e" + killer.getName() + " &7" + msg + " &8(" + s + " kills in a row)");
            for (UUID id : g.players) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5f, 1.6f);
            }
        }
        int min = plugin.getConfig().getInt("bounty.min-streak", 3);
        if (s >= min && !kid.equals(g.bounty)) {
            Integer cur = g.bounty == null ? null : g.streak.get(g.bounty);
            if (cur == null || s > cur) {
                clear(g);
                g.bounty = kid;
                killer.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, PotionEffect.INFINITE_DURATION, 0, false, false));
                g.broadcast("&c&lBOUNTY &e" + killer.getName() + " &7now has a bounty of &6" + plugin.getConfig().getInt("bounty.reward", 50)
                        + " coins&7! Use your tracker to hunt them.");
                plugin.discord().send("\ud83d\udcb0 Bounty placed", killer.getName() + " is on a " + s + " kill streak in " + g.arena.name, 0xE74C3C);
            }
        }
    }

    public void clear(Game g) {
        if (g.bounty != null) {
            Player p = Bukkit.getPlayer(g.bounty);
            if (p != null) p.removePotionEffect(PotionEffectType.GLOWING);
        }
        g.bounty = null;
    }
}
