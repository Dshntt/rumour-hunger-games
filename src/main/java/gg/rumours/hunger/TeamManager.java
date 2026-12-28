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
    private final Map<UUID, String> names = new HashMap<>();          // leader -> team name

    public TeamManager(HungerPlugin plugin) { this.plugin = plugin; }

    public int maxSize() { return Math.max(2, plugin.getConfig().getInt("team-size", 2)); }

    public Set<UUID> partyOf(UUID id) {
        UUID l = leaderOf.get(id);
        return l == null ? Set.of() : parties.getOrDefault(l, Set.of());
    }

    public String partyName(UUID member) {
        UUID l = leaderOf.get(member);
        return l == null ? null : names.get(l);
    }

    public void create(Player p, String name) {
        UUID id = p.getUniqueId();
        if (inParty(id)) { Util.send(p, "You are already in a team. Rename it with &e/team name <name>&7."); return; }
        Game g = plugin.games().byPlayer(id);
        if (g != null && g.active()) { Util.send(p, "You can't change teams during a match."); return; }
        parties.put(id, new LinkedHashSet<>(Set.of(id)));
        leaderOf.put(id, id);
        rename(p, name);
    }

    private Game match(Player p) {
        Game g = plugin.games().byPlayer(p.getUniqueId());
        return g != null && g.active() ? g : null;
    }

    public void rename(Player p, String name) {
        Game mg = match(p);
        if (mg != null) { mg.matchRename(p, name); return; }
        UUID lid = leaderOf.get(p.getUniqueId());
        if (lid == null || !lid.equals(p.getUniqueId())) { Util.send(p, "Only the team leader can name the team."); return; }
        if (name == null || !name.matches("[A-Za-z0-9_]{2,10}")) { Util.send(p, "Team name: 2-10 letters or numbers."); return; }
        names.put(lid, name);
        Util.send(p, "Team name: &a" + name + " &7(shown before your names in a match)");
    }

    public boolean isLeader(UUID id) { return parties.containsKey(id); }
    public boolean inParty(UUID id) { return leaderOf.containsKey(id); }
    public UUID leader(UUID id) { return leaderOf.get(id); }

    public void invite(Player from, Player to) {
        if (from.equals(to)) { Util.send(from, "You can't invite yourself."); return; }
        Game mg = match(from);
        if (mg != null) {
            if (plugin.games().byPlayer(to.getUniqueId()) != mg) { Util.send(from, to.getName() + " is not in your match."); return; }
            mg.matchInvite(from, to);
            return;
        }
        UUID lid = leaderOf.getOrDefault(from.getUniqueId(), from.getUniqueId());
        if (!lid.equals(from.getUniqueId())) { Util.send(from, "Only the party leader can invite."); return; }
        if (inParty(to.getUniqueId())) { Util.send(from, to.getName() + " is already in a party."); return; }
        Set<UUID> cur = parties.getOrDefault(lid, Set.of(lid));
        if (cur.size() >= maxSize()) { Util.send(from, "Your party is full (" + maxSize() + ")."); return; }
        invites.put(to.getUniqueId(), lid);
        inviteTime.put(to.getUniqueId(), System.currentTimeMillis());
        Util.send(from, "Invite sent to &e" + to.getName() + "&7.");
        net.kyori.adventure.text.Component msg = Util.comp("&b&l[TEAM] &e" + from.getName() + " &7invited you to a team.  ")
                .append(Util.comp("&a&l[ACCEPT]").clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/hg team accept")).hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(Util.comp("&aClick to join"))))
                .append(Util.comp("  "))
                .append(Util.comp("&c&l[DECLINE]").clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/hg team decline")).hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(Util.comp("&cClick to decline"))))
                .append(Util.comp(" &8(60s)"));
        to.sendMessage(msg);
    }

    public void accept(Player p) {
        Game mg = match(p);
        if (mg != null) { mg.matchAccept(p); return; }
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

    public void decline(Player p) {
        Game mg = match(p);
        if (mg != null) { mg.matchDecline(p); return; }
        UUID lid = invites.remove(p.getUniqueId());
        inviteTime.remove(p.getUniqueId());
        if (lid == null) { Util.send(p, "You have no invite."); return; }
        Player l = Bukkit.getPlayer(lid);
        Util.send(p, "Invite declined.");
        if (l != null) Util.send(l, "&e" + p.getName() + " &7declined your invite.");
    }

    private void setLeader(UUID oldL, UUID newL) {
        Set<UUID> set = parties.remove(oldL);
        if (set == null) return;
        parties.put(newL, set);
        String nm = names.remove(oldL);
        if (nm != null) names.put(newL, nm);
        for (UUID m : set) leaderOf.put(m, newL);
    }

    public void kick(Player leader, Player target) {
        UUID lid = leaderOf.get(leader.getUniqueId());
        if (lid == null || !lid.equals(leader.getUniqueId())) { Util.send(leader, "Only the party leader can kick."); return; }
        Game g = plugin.games().byPlayer(lid);
        if (g != null && g.active()) { Util.send(leader, "You can't change teams during a match."); return; }
        Set<UUID> set = parties.get(lid);
        if (set == null || target == null || !set.contains(target.getUniqueId()) || target.getUniqueId().equals(lid)) { Util.send(leader, "That player is not in your team."); return; }
        set.remove(target.getUniqueId());
        leaderOf.remove(target.getUniqueId());
        Util.send(target, "&cYou were removed from the team.");
        tell(lid, "&e" + target.getName() + " &7was removed.");
        if (set.size() < 2) { for (UUID m : new ArrayList<>(set)) leaderOf.remove(m); parties.remove(lid); }
    }

    public void promote(Player leader, Player target) {
        UUID lid = leaderOf.get(leader.getUniqueId());
        if (lid == null || !lid.equals(leader.getUniqueId())) { Util.send(leader, "Only the party leader can do that."); return; }
        Set<UUID> set = parties.get(lid);
        if (set == null || target == null || !set.contains(target.getUniqueId()) || target.equals(leader)) { Util.send(leader, "That player is not in your team."); return; }
        setLeader(lid, target.getUniqueId());
        tell(target.getUniqueId(), "&e" + target.getName() + " &7is now the team leader.");
    }

    public void disband(Player leader) {
        UUID lid = leaderOf.get(leader.getUniqueId());
        if (lid == null || !lid.equals(leader.getUniqueId())) { Util.send(leader, "Only the party leader can disband."); return; }
        Game g = plugin.games().byPlayer(lid);
        if (g != null && g.active()) { Util.send(leader, "You can't change teams during a match."); return; }
        tell(lid, "&cThe team was disbanded.");
        names.remove(lid);
        Set<UUID> set = parties.remove(lid);
        if (set != null) for (UUID m : set) leaderOf.remove(m);
        leaderOf.remove(lid);
    }

    /** Nice team card: leader, members with online status and health. */
    public void info(Player p) {
        UUID id = p.getUniqueId();
        Game ig = match(p);
        if (ig != null) {
            Integer tt = ig.team.get(id);
            Util.send(p, "&b&l\u2500\u2500 TEAM " + (ig.teamSize(tt) > 1 ? ig.teamLabel(tt) : "(solo)") + " \u2500\u2500");
            for (UUID m : ig.alive) {
                Player o = Bukkit.getPlayer(m);
                if (o != null && tt != null && tt.equals(ig.team.get(m))) p.sendMessage(Util.c("&7\u2022 &f" + o.getName() + " &7- &c" + (int) Math.ceil(o.getHealth()) + " hp"));
            }
            Util.send(p, "&7Size " + ig.teamSize(tt) + "/" + maxSize() + "  &8| &e/team name <name> &8| &e/team invite <player>");
            return;
        }
        UUID lid = leaderOf.get(id);
        if (lid == null) { Util.send(p, "&7You are not in a team. &e/hg team invite <player>"); return; }
        Util.send(p, "&b&l\u2500\u2500 YOUR TEAM \u2500\u2500");
        for (UUID m : partyOf(id)) {
            Player o = Bukkit.getPlayer(m);
            String crown = m.equals(lid) ? "&6\u265b " : "&7\u2022 ";
            p.sendMessage(Util.c(crown + (o == null ? "&8" + plugin.stats().name(m) + " &7(offline)" : "&f" + o.getName() + " &7- &c" + (int) Math.ceil(o.getHealth()) + " hp")));
        }
        Util.send(p, "&7Size " + partyOf(id).size() + "/" + maxSize());
    }

    public void leave(Player p) {
        UUID id = p.getUniqueId();
        UUID lid = leaderOf.get(id);
        Game mg = match(p);
        if (mg != null) { mg.matchLeave(p); return; }
        if (lid == null) { Util.send(p, "You are not in a party."); return; }
        mg = null;
        if (mg != null) { mg.matchLeave(p); return; }
        Set<UUID> set = parties.get(lid);
        if (id.equals(lid) && set != null && set.size() > 2) {
            set.remove(id);
            leaderOf.remove(id);
            UUID nl = set.iterator().next();
            setLeader(lid, nl);
            Util.send(p, "You left the team.");
            tell(nl, "&e" + p.getName() + " &7left. &e" + plugin.stats().name(nl) + " &7is the new leader.");
            teamChat.remove(id);
            return;
        }
        if (id.equals(lid) || set == null || set.size() <= 2) {
            // leader left or only two people: disband
            tell(lid, "&cThe party was disbanded.");
            names.remove(lid);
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
