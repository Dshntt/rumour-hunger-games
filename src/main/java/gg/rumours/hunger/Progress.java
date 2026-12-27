package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** XP and levels, daily quests, ranked rating and the end-of-match recap. */
public class Progress implements Listener {
    public record Quest(String id, String name, int goal, int coins, int xp, Material icon) {}

    public static final List<Quest> QUESTS = List.of(
            new Quest("kills", "Slayer: get 5 kills", 5, 40, 40, Material.DIAMOND_SWORD),
            new Quest("games", "Regular: play 3 matches", 3, 30, 30, Material.CLOCK),
            new Quest("wins", "Champion: win a match", 1, 80, 80, Material.NETHER_STAR),
            new Quest("craft", "Smith: craft a legendary", 1, 50, 50, Material.ANVIL),
            new Quest("chests", "Scavenger: open 15 chests", 15, 30, 30, Material.CHEST));

    private final HungerPlugin plugin;

    public Progress(HungerPlugin plugin) { this.plugin = plugin; }

    // ---------- levels ----------
    public int level(UUID id) { return 1 + (int) Math.sqrt(plugin.stats().get(id, "xp") / 40.0); }
    public int xpForLevel(int lvl) { return 40 * (lvl - 1) * (lvl - 1); }

    public void addXp(UUID id, int n) {
        int before = level(id);
        plugin.stats().inc(id, "xp", n);
        plugin.social().bpAdd(id, n);
        int after = level(id);
        plugin.stats().setInt(id, "level", after);
        if (after > before) {
            int reward = 25 * after;
            plugin.stats().addCoins(id, reward);
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.showTitle(Title.title(Util.comp("&6&lLEVEL UP"), Util.comp("&7You are now level &e" + after + " &7(+" + reward + " coins)")));
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            }
        }
    }

    // ---------- ranked rating ----------
    public int elo(UUID id) { return plugin.stats().has(id, "elo") ? plugin.stats().get(id, "elo") : 1000; }

    public static String tierName(int e) {
        if (e >= 1700) return "Champion";
        if (e >= 1500) return "Diamond";
        if (e >= 1300) return "Platinum";
        if (e >= 1100) return "Gold";
        if (e >= 900) return "Silver";
        return "Bronze";
    }

    public static String tierColor(int e) {
        if (e >= 1700) return "&c";
        if (e >= 1500) return "&9";
        if (e >= 1300) return "&b";
        if (e >= 1100) return "&e";
        if (e >= 900) return "&7";
        return "&6";
    }

    public String tierTag(UUID id) { int e = elo(id); return tierColor(e) + tierName(e); }

    // ---------- quests ----------
    private String today() { return LocalDate.now().toString(); }

    private void reset(UUID id) {
        StatsManager s = plugin.stats();
        if (today().equals(s.getStr(id, "quest.date"))) return;
        s.setStr(id, "quest.date", today());
        for (Quest q : QUESTS) {
            s.setInt(id, "quest." + q.id(), 0);
            s.setInt(id, "quest." + q.id() + "done", 0);
        }
    }

    public int questProgress(UUID id, Quest q) { reset(id); return plugin.stats().get(id, "quest." + q.id()); }
    public boolean questDone(UUID id, Quest q) { reset(id); return plugin.stats().get(id, "quest." + q.id() + "done") == 1; }

    public void quest(UUID id, String qid, int n) {
        for (Quest q : QUESTS) {
            if (!q.id().equals(qid)) continue;
            reset(id);
            if (questDone(id, q)) return;
            int v = Math.min(q.goal(), plugin.stats().get(id, "quest." + q.id()) + n);
            plugin.stats().setInt(id, "quest." + q.id(), v);
            if (v >= q.goal()) {
                plugin.stats().setInt(id, "quest." + q.id() + "done", 1);
                plugin.stats().addCoins(id, q.coins());
                Player p = Bukkit.getPlayer(id);
                if (p != null) {
                    p.sendMessage(Util.c("&a&lQUEST COMPLETE &7" + q.name() + " &8- &6+" + q.coins() + " coins&7, &b+" + q.xp() + " xp"));
                    p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                }
                addXp(id, q.xp());
            }
        }
    }

    // ---------- damage tracking and lifesteal ----------
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        // vampirism: heal from any damage you deal (players and mobs)
        if (e.getEntity() instanceof org.bukkit.entity.LivingEntity && !(e.getEntity() instanceof Player)) {
            Player ma = GameListener.attackerOf(e.getDamager());
            Game mg = ma == null ? null : plugin.games().byPlayer(ma.getUniqueId());
            if (mg != null && mg.active() && "vampirism".equals(mg.mutation) && ma.getAttribute(Attribute.MAX_HEALTH) != null)
                ma.setHealth(Math.min(ma.getAttribute(Attribute.MAX_HEALTH).getValue(), ma.getHealth() + e.getFinalDamage() * plugin.getConfig().getDouble("mutations.vampirism-percent", 0.5)));
            return;
        }
        if (!(e.getEntity() instanceof Player v)) return;
        Player a = GameListener.attackerOf(e.getDamager());
        if (a == null || a.equals(v)) return;
        Game g = plugin.games().byPlayer(a.getUniqueId());
        if (g == null || !g.active()) return;
        g.damage.merge(a.getUniqueId(), e.getFinalDamage(), Double::sum);
        g.hits.computeIfAbsent(v.getUniqueId(), k -> new HashMap<>()).put(a.getUniqueId(), System.currentTimeMillis());
        if ("vampirism".equals(g.mutation) && a.getAttribute(Attribute.MAX_HEALTH) != null) {
            double max = a.getAttribute(Attribute.MAX_HEALTH).getValue();
            a.setHealth(Math.min(max, a.getHealth() + e.getFinalDamage() * plugin.getConfig().getDouble("mutations.vampirism-percent", 0.5)));
        }
    }

    // ---------- end of match ----------
    public void finish(Game g, List<UUID> winners) {
        int n = g.starters.size();
        Map<UUID, Integer> place = new HashMap<>();
        for (UUID w : winners) place.put(w, 1);
        int next = 2;
        List<UUID> order = new ArrayList<>(g.eliminated);
        Collections.reverse(order);
        for (UUID id : order) if (!place.containsKey(id)) place.put(id, next++);
        for (UUID id : g.starters) place.putIfAbsent(id, n);
        boolean ranked = plugin.getConfig().getBoolean("ranked.enabled", true)
                && n >= plugin.getConfig().getInt("ranked.min-players", 2);

        UUID mvp = null;
        double best = -1;
        for (UUID id : g.starters) {
            double sc = g.kills.getOrDefault(id, 0) * 3 + g.damage.getOrDefault(id, 0.0) / 10.0;
            if (sc > best) { best = sc; mvp = id; }
        }
        if (mvp != null) plugin.stats().addCoins(mvp, plugin.getConfig().getInt("rewards.coins-mvp", 20));

        Map<UUID, Integer> wsMap = new HashMap<>();
        for (UUID id : g.starters) {
            if (winners.contains(id)) {
                int ws = plugin.stats().get(id, "winstreak") + 1;
                plugin.stats().setInt(id, "winstreak", ws);
                if (ws > plugin.stats().get(id, "bestwinstreak")) plugin.stats().setInt(id, "bestwinstreak", ws);
                if (ws >= 2) plugin.stats().addCoins(id, Math.min(100, plugin.getConfig().getInt("rewards.win-streak-coins", 15) * (ws - 1)));
                wsMap.put(id, ws);
            } else plugin.stats().setInt(id, "winstreak", 0);
        }
        Map<UUID, int[]> result = new HashMap<>(); // xp, elo delta
        for (UUID id : g.starters) {
            boolean won = winners.contains(id);
            int xp = 25 + 15 * g.kills.getOrDefault(id, 0) + (won ? 120 : 0);
            int delta = 0;
            if (ranked) {
                int pl = place.get(id);
                int base = n > 1 ? Math.round(30f * (n + 1 - 2 * pl) / (n - 1)) : 0;
                delta = base + 3 * g.kills.getOrDefault(id, 0);
                plugin.stats().setInt(id, "elo", Math.max(0, elo(id) + delta));
            }
            result.put(id, new int[]{xp, delta});
            quest(id, "games", 1);
            if (g.kills.getOrDefault(id, 0) > plugin.stats().get(id, "maxmatchkills")) plugin.stats().setInt(id, "maxmatchkills", g.kills.getOrDefault(id, 0));
            if (won) quest(id, "wins", 1);
            addXp(id, xp);
        }

        List<UUID> byKills = new ArrayList<>(g.starters);
        byKills.sort((x, y) -> Integer.compare(g.kills.getOrDefault(y, 0), g.kills.getOrDefault(x, 0)));
        String mvpName = mvp == null ? "none" : plugin.stats().name(mvp);

        List<UUID> byPlace = new ArrayList<>(g.starters);
        byPlace.sort((x, y) -> Integer.compare(place.get(x), place.get(y)));
        StringBuilder pb = new StringBuilder();
        String[] medals = {"&e1st ", "&72nd ", "&63rd "};
        int shown = 0;
        for (UUID x : byPlace) {
            if (shown >= 3) break;
            pb.append(shown == 0 ? "" : " &8| ").append(medals[shown]).append("&f").append(plugin.stats().name(x));
            shown++;
        }
        final String podium = pb.toString();
        for (UUID id : g.starters) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !g.players.contains(id)) continue;
            int[] r = result.get(id);
            int coins = plugin.stats().coins(id) - g.coinStart.getOrDefault(id, plugin.stats().coins(id));
            p.sendMessage(Util.c("&8&m                    &r &c&lMATCH RECAP &8&m                    "));
            p.sendMessage(Util.c(" &fPlacement: &e#" + place.get(id) + "&7/" + n + "   &fKills: &c" + g.kills.getOrDefault(id, 0)
                    + "   &fDamage: &6" + (int) (double) g.damage.getOrDefault(id, 0.0)));
            p.sendMessage(Util.c(" &fCoins: &6+" + coins + "   &fXP: &b+" + r[0] + "   &fLevel: &e" + level(id)
                    + (ranked ? "   &fRating: " + (r[1] >= 0 ? "&a+" : "&c") + r[1] + " &7(" + tierTag(id) + "&7)" : "")));
            for (int i = 0; i < Math.min(3, byKills.size()); i++) {
                UUID k = byKills.get(i);
                p.sendMessage(Util.c(" &7#" + (i + 1) + " killer: &f" + plugin.stats().name(k) + " &8- &c" + g.kills.getOrDefault(k, 0) + " kills"));
            }
            if (wsMap.getOrDefault(id, 0) >= 2) p.sendMessage(Util.c(" &6\u2605 Win streak: &e" + wsMap.get(id) + " &7(+" + Math.min(100, plugin.getConfig().getInt("rewards.win-streak-coins", 15) * (wsMap.get(id) - 1)) + " coins)"));
            p.sendMessage(Util.c(" &6&lPODIUM " + podium));
            p.sendMessage(Util.c(" &d&lMVP: &f" + mvpName + " &7(+" + plugin.getConfig().getInt("rewards.coins-mvp", 20) + " coins)"));
            p.sendMessage(Util.c(" &7Vote the next map with &e/hg vote"));
            plugin.tags().apply(p);
        }
        for (UUID sid : g.starters) plugin.achievements().check(sid);
        plugin.stats().save();

        String winnerNames = winners.isEmpty() ? "Nobody" : String.join(", ", winners.stream().map(w -> plugin.stats().name(w)).toList());
        plugin.discord().send("\ud83c\udfc6 Match finished on " + g.arena.name,
                "**Winner:** " + winnerNames + "\n**Players:** " + n + "\n**MVP:** " + mvpName + "\n**Length:** " + Util.fmt(g.elapsed())
                        + (g.mutation != null ? "\n**Mutation:** " + g.mutation : ""), 0xF1C40F);
        if (plugin.web() != null) plugin.web().refresh();
    }
}
