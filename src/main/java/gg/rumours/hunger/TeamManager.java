package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Parties (pre-made teams). Members of a party are placed on the same team when a match starts. */
public class TeamManager {
    private final HungerPlugin plugin;
    private final Map<UUID, UUID> leaderOf = new HashMap<>();          // member -> leader
    private final Map<UUID, Set<UUID>> parties = new HashMap<>();      // leader -> members (incl. leader)
    private final Map<UUID, UUID> invites = new HashMap<>();           // invited -> leader
    private final Map<UUID, Long> inviteTime = new HashMap<>();
    private final Set<UUID> teamChat = new HashSet<>();

    public TeamManager(HungerPlugin plugin) { this.plugin = plugin; }

    public int maxSize() { return Math.max(2, plugin.getConfig().getInt("team-size", 2)); }

    public Set<UUID> partyOf(UUID id) {
        UUID l = leaderOf.get(id);
        return l == null ? Set.of() : parties.getOrDefault(l, Set.of());
    }

    public boolean inParty(UUID id) { return leaderOf.containsKey(id); }
    public UUID leader(UUID id) { return leaderOf.get(id); }

    public void invite(Player from, Player to) {
        if (from.equals(to)) { Util.send(from, "You can't invite yourself."); return; }
        Game g = plugin.games().byPlayer(from.getUniqueId());
        if (g != null && g.active()) { Util.send(from, "You can't change teams during a match."); return; }
        UUID lid = leaderOf.getOrDefault(from.getUniqueId(), from.getUniqueId());
        if (!lid.equals(from.getUniqueId())) { Util.send(from, "Only the party leader can invite."); return; }
        if (inParty(to.getUniqueId())) { Util.send(from, to.getName() + " is already in a party."); return; }
        Set<UUID> cur = parties.getOrDefault(lid, Set.of(lid));
        if (cur.size() >= maxSize()) { Util.send(from, "Your party is full (" + maxSize() + ")."); return; }
        invites.put(to.getUniqueId(), lid);
        inviteTime.put(to.getUniqueId(), System.currentTimeMillis());
        Util.send(from, "Invite sent to &e" + to.getName() + "&7.");
        Util.send(to, "&e" + from.getName() + " &7invited you to a team. Type &a/hg team accept &7(expires in 60s).");
    }

    public void accept(Player p) {
        UUID lid = invites.remove(p.getUniqueId());
        Long t = inviteTime.remove(p.getUniqueId());
        if (lid == null || t == null || System.currentTimeMillis() - t > 60000) { Util.send(p, "You have no valid invite."); return; }
        Player leader = Bukkit.getPlayer(lid);
        if (leader == null) { Util.send(p, "That player is offline."); return; }
        Set<UUID> set = parties.computeIfAbsent(lid, k -> new LinkedHashSet<>(Set.of(lid)));
        if (set.size() >= maxSize()) { Util.send(p, "That party is full."); return; }
        set.add(p.getUniqueId());
        leaderOf.put(lid, lid);
        leaderOf.put(p.getUniqueId(), lid);
        tell(lid, "&e" + p.getName() + " &7joined the team.");
    }

    public void leave(Player p) {
        UUID id = p.getUniqueId();
        UUID lid = leaderOf.get(id);
        if (lid == null) { Util.send(p, "You are not in a party."); return; }
        Game g = plugin.games().byPlayer(id);
        if (g != null && g.active()) { Util.send(p, "You can't leave your team during a match."); return; }
        Set<UUID> set = parties.get(lid);
        if (id.equals(lid) || set == null || set.size() <= 2) {
            // leader left or only two people: disband
            tell(lid, "&cThe party was disbanded.");
            if (set != null) for (UUID m : new ArrayList<>(set)) leaderOf.remove(m);
            parties.remove(lid);
            leaderOf.remove(lid);
        } else {
            set.remove(id);
            leaderOf.remove(id);
            tell(lid, "&e" + p.getName() + " &7left the team.");
            Util.send(p, "You left the party.");
        }
        teamChat.remove(id);
    }

    public void quit(Player p) {
        if (inParty(p.getUniqueId())) {
            UUID id = p.getUniqueId();
            UUID lid = leaderOf.get(id);
            Set<UUID> set = parties.get(lid);
            if (id.equals(lid) || set == null || set.size() <= 2) {
                if (set != null) for (UUID m : new ArrayList<>(set)) leaderOf.remove(m);
                parties.remove(lid);
            } else {
                set.remove(id);
            }
            leaderOf.remove(id);
        }
        invites.remove(p.getUniqueId());
        teamChat.remove(p.getUniqueId());
    }

    public void tell(UUID anyMember, String msg) {
        for (UUID m : partyOf(anyMember)) {
            Player p = Bukkit.getPlayer(m);
            if (p != null) Util.send(p, "&b[Team] &7" + msg);
        }
    }

    public List<String> names(UUID id) {
        List<String> out = new ArrayList<>();
        for (UUID m : partyOf(id)) out.add(plugin.stats().name(m));
        return out;
    }

    public boolean toggleChat(Player p) {
        if (!teamChat.remove(p.getUniqueId())) { teamChat.add(p.getUniqueId()); return true; }
        return false;
    }

    public boolean chatOn(UUID id) { return teamChat.contains(id); }

    /** Team chat: during a match uses the match team, otherwise the party. */
    public void chat(Player from, String msg) {
        Set<UUID> to = new LinkedHashSet<>(partyOf(from.getUniqueId()));
        Game g = plugin.games().byPlayer(from.getUniqueId());
        if (g != null && g.active()) {
            to.clear();
            for (UUID id : g.players) if (g.team.get(id) != null && g.team.get(id).equals(g.team.get(from.getUniqueId()))) to.add(id);
        }
        if (to.isEmpty()) { Util.send(from, "You have no team to talk to."); return; }
        to.add(from.getUniqueId());
        for (UUID id : to) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.sendMessage(Util.c("&b[Team] &f" + from.getName() + "&7: &b" + msg));
        }
    }
}
