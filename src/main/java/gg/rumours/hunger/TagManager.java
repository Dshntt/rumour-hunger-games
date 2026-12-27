package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Rank prefixes, custom player tags, tab list and name tags.
 * Ranks are read from LuckPerms groups using the permission "group.&lt;name&gt;" (no LuckPerms API needed).
 */
public class TagManager {
    private final HungerPlugin plugin;

    public TagManager(HungerPlugin plugin) { this.plugin = plugin; }

    private List<Map<?, ?>> ranks() { return plugin.getConfig().getMapList("ranks"); }

    public int rankIndex(Player p) {
        List<Map<?, ?>> r = ranks();
        for (int i = 0; i < r.size(); i++) {
            Object g = r.get(i).get("group");
            if (g != null && p.hasPermission("group." + g)) return i;
        }
        return r.size();
    }

    public String prefix(Player p) {
        List<Map<?, ?>> r = ranks();
        int i = rankIndex(p);
        if (i < r.size() && plugin.getConfig().getBoolean("ui.badges", true) && r.get(i).get("badge") != null)
            return "&f" + r.get(i).get("badge") + " ";
        if (i < r.size() && r.get(i).get("prefix") != null) return String.valueOf(r.get(i).get("prefix"));
        return plugin.getConfig().getString("default-prefix", "&7");
    }

    public String nameColor(Player p) {
        List<Map<?, ?>> r = ranks();
        int i = rankIndex(p);
        if (i < r.size() && r.get(i).get("color") != null) return String.valueOf(r.get(i).get("color"));
        return "&7";
    }

    /** Display text of a tag id, or null. */
    public String tagDisplay(String id) {
        if (id == null) return null;
        for (Map<?, ?> m : plugin.getConfig().getMapList("tags")) {
            if (id.equals(String.valueOf(m.get("id")))) return String.valueOf(m.get("display"));
        }
        return null;
    }

    public String tagOf(Player p) { return tagDisplay(plugin.stats().selectedTag(p.getUniqueId())); }

    public String levelBadge(Player p) {
        int l = plugin.progress().level(p.getUniqueId());
        if (plugin.getConfig().getBoolean("ui.badges", true)) return "&f" + (char) (0xE300 + Math.min(60, Math.max(1, l))) + " ";
        return "&8[&e" + l + "&8] ";
    }

    /** Rank + level badge + name + tag. */
    public String fullL(Player p) {
        String t = tagOf(p);
        return prefix(p) + levelBadge(p) + nameColor(p) + p.getName() + (t == null ? "" : " " + t);
    }

    /** Prefix + name + custom tag, in & colour codes. */
    public String full(Player p) {
        String t = tagOf(p);
        return prefix(p) + nameColor(p) + p.getName() + (t == null ? "" : " " + t);
    }

    public void apply(Player p) {
        Game g = plugin.games().byPlayer(p.getUniqueId());
        String tt = g != null && g.active() ? g.teamTag(p) : "";
        p.displayName(Util.comp(tt + fullL(p)));
        String kl = g != null && g.active() ? " &c\u2620" + g.kills.getOrDefault(p.getUniqueId(), 0) : "";
        p.playerListName(Util.comp(tt + fullL(p) + " &8[" + plugin.progress().tierTag(p.getUniqueId()) + "&8]" + kl));
    }

    public void applyAll() {
        List<Player> free = new java.util.ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            apply(p);
            if (plugin.games().byPlayer(p.getUniqueId()) == null) free.add(p);
        }
        // players outside a match use the main scoreboard: keep their tab sorted by rank too
        nametags(Bukkit.getScoreboardManager().getMainScoreboard(), free);
        refreshTabText();
    }

    public void refreshTabText() {
        String title = plugin.getConfig().getBoolean("ui.badges", true) ? "&f\ue500\n"
                : plugin.getConfig().getString("tab.header", "&c&lRUMOUR &6&lHUNGER GAMES");
        String ip = plugin.getConfig().getString("server-ip", "rumours.foflare.com");
        String dc = plugin.getConfig().getString("discord-link", "discord.gg/qg9BGnj9dr");
        int online = Bukkit.getOnlinePlayers().size();
        double tps = Math.min(20.0, Bukkit.getTPS()[0]);
        for (Player p : Bukkit.getOnlinePlayers()) {
            Game g = plugin.games().byPlayer(p.getUniqueId());
            boolean live = g != null && g.active();
            String line2 = live
                    ? "&7Online: &f" + online + " &8\u2022 &7Alive: &a" + g.alive.size()
                    : "&7Online: &f" + online;
            String stat = (live ? "&7Kills: &c" + g.kills.getOrDefault(p.getUniqueId(), 0) + " &8\u2022 " : "")
                    + "&7Ping: &a" + p.getPing() + "ms &8\u2022 &7TPS: &a" + String.format("%.1f", tps);
            p.sendPlayerListHeaderAndFooter(
                    Util.comp("\n" + title + "\n&7IP: &f" + ip + "\n" + line2 + "\n"),
                    Util.comp("\n" + stat + "\n&7Discord: &f" + dc + "\n"));
        }
    }

    public static int hearts(Player p) { return (int) Math.ceil((p.getHealth() + p.getAbsorptionAmount()) / 2.0); }

    /** Pushes one player's health to every scoreboard that can see them (call after damage / healing). */
    public void syncHealth(Player p) {
        java.util.Set<Scoreboard> boards = new java.util.HashSet<>();
        boards.add(Bukkit.getScoreboardManager().getMainScoreboard());
        boards.add(p.getScoreboard());
        Game g = plugin.games().byPlayer(p.getUniqueId());
        if (g != null) for (java.util.UUID id : g.players) { Player q = Bukkit.getPlayer(id); if (q != null) boards.add(q.getScoreboard()); }
        int v = hearts(p);
        for (Scoreboard sb : boards) {
            org.bukkit.scoreboard.Objective o = sb.getObjective("hg_hp");
            if (o != null) o.getScore(p.getName()).setScore(v);
        }
    }

    /** Draws rank prefixes above heads and sorts the tab list by rank, on the given scoreboard. */
    public void nametags(Scoreboard sb, Collection<? extends Player> players) {
        org.bukkit.scoreboard.Objective hp = sb.getObjective("hg_hp");
        if (hp != null && !org.bukkit.scoreboard.Criteria.DUMMY.equals(hp.getTrackedCriteria())) { hp.unregister(); hp = null; }
        if (hp == null) {
            hp = sb.registerNewObjective("hg_hp", org.bukkit.scoreboard.Criteria.DUMMY, Util.comp("&c\u2764"), org.bukkit.scoreboard.RenderType.INTEGER);
            hp.setDisplaySlot(org.bukkit.scoreboard.DisplaySlot.BELOW_NAME);
        }
        for (Player p : players) hp.getScore(p.getName()).setScore(hearts(p));
        for (Player p : players) {
            String tn = String.format("%02d", Math.min(99, rankIndex(p))) + p.getName();
            if (tn.length() > 16) tn = tn.substring(0, 16);
            Team t = sb.getTeam(tn);
            if (t == null) t = sb.registerNewTeam(tn);
            Game pg = plugin.games().byPlayer(p.getUniqueId());
            t.prefix(Util.comp((pg != null && pg.active() ? pg.teamTag(p) : "") + prefix(p) + levelBadge(p) + nameColor(p)));
            String tag = tagOf(p);
            t.suffix(Util.comp(tag == null ? "" : " " + tag));
            if (!t.hasEntry(p.getName())) t.addEntry(p.getName());
        }
    }
}
