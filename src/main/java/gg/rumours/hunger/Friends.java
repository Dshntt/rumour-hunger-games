package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Friends list: add, accept, remove, see who is online and join their match. */
public class Friends {
    private final HungerPlugin plugin;
    private final Map<UUID, Map<UUID, Long>> requests = new HashMap<>();   // target -> (from -> time)

    public Friends(HungerPlugin plugin) { this.plugin = plugin; }

    public List<UUID> list(UUID id) {
        List<UUID> out = new ArrayList<>();
        for (String s : plugin.stats().getList(id, "friends")) { try { out.add(UUID.fromString(s)); } catch (Exception ignored) { } }
        return out;
    }

    public boolean isFriend(UUID a, UUID b) { return list(a).contains(b); }

    private void save(UUID id, List<UUID> l) {
        List<String> s = new ArrayList<>();
        for (UUID u : l) s.add(u.toString());
        plugin.stats().setList(id, "friends", s);
    }

    public void request(Player from, String name) {
        Player t = name == null ? null : Bukkit.getPlayerExact(name);
        if (t == null) { Util.send(from, "That player must be online. Usage: &e/friend add <name>"); return; }
        if (t.equals(from)) { Util.send(from, "You can't add yourself."); return; }
        if (isFriend(from.getUniqueId(), t.getUniqueId())) { Util.send(from, t.getName() + " is already your friend."); return; }
        if (list(from.getUniqueId()).size() >= plugin.getConfig().getInt("friends.max", 50)) { Util.send(from, "Your friends list is full."); return; }
        requests.computeIfAbsent(t.getUniqueId(), k -> new HashMap<>()).put(from.getUniqueId(), System.currentTimeMillis());
        Util.send(from, "Friend request sent to &e" + t.getName() + "&7.");
        t.sendMessage(Util.comp("&d&l[FRIENDS] &e" + from.getName() + " &7wants to be your friend.  ")
                .append(Util.comp("&a&l[ACCEPT]").clickEvent(ClickEvent.runCommand("/hg friend accept " + from.getName())))
                .append(Util.comp("  "))
                .append(Util.comp("&c&l[DECLINE]").clickEvent(ClickEvent.runCommand("/hg friend deny " + from.getName()))));
    }

    public void accept(Player p, String name) {
        Map<UUID, Long> mine = requests.get(p.getUniqueId());
        UUID from = null;
        if (mine != null) for (Map.Entry<UUID, Long> e : mine.entrySet()) {
            Player f = Bukkit.getPlayer(e.getKey());
            boolean fresh = System.currentTimeMillis() - e.getValue() < 120000;
            if (fresh && f != null && (name == null || f.getName().equalsIgnoreCase(name))) { from = e.getKey(); break; }
        }
        if (from == null) { Util.send(p, "No valid friend request."); return; }
        mine.remove(from);
        List<UUID> a = list(p.getUniqueId()), b = list(from);
        if (!a.contains(from)) a.add(from);
        if (!b.contains(p.getUniqueId())) b.add(p.getUniqueId());
        save(p.getUniqueId(), a); save(from, b);
        Util.send(p, "You are now friends with &e" + plugin.stats().name(from) + "&7!");
        Player f = Bukkit.getPlayer(from);
        if (f != null) Util.send(f, "&e" + p.getName() + " &7accepted your friend request!");
    }

    public void deny(Player p, String name) {
        Map<UUID, Long> mine = requests.get(p.getUniqueId());
        if (mine == null) { Util.send(p, "No friend request."); return; }
        mine.keySet().removeIf(u -> { Player f = Bukkit.getPlayer(u); return name == null || (f != null && f.getName().equalsIgnoreCase(name)); });
        Util.send(p, "Request declined.");
    }

    public UUID byName(UUID owner, String name) {
        for (UUID u : list(owner)) if (plugin.stats().name(u).equalsIgnoreCase(name)) return u;
        return null;
    }

    public void remove(Player p, String name) {
        UUID f = name == null ? null : byName(p.getUniqueId(), name);
        if (f == null) { Util.send(p, "That player is not in your friends list."); return; }
        List<UUID> a = list(p.getUniqueId()); a.remove(f); save(p.getUniqueId(), a);
        List<UUID> b = list(f); b.remove(p.getUniqueId()); save(f, b);
        Util.send(p, "Removed &e" + name + " &7from your friends.");
    }

    public void join(Player p, String name) {
        UUID f = name == null ? null : byName(p.getUniqueId(), name);
        Player fp = f == null ? null : Bukkit.getPlayer(f);
        if (fp == null) { Util.send(p, "That friend is not online."); return; }
        Game g = plugin.games().byPlayer(f);
        if (g == null) { Util.send(p, fp.getName() + " is not in a match."); return; }
        Game cur = plugin.games().byPlayer(p.getUniqueId());
        if (cur == g) { Util.send(p, "You are already in that match."); return; }
        if (cur != null) cur.leave(p, false);
        boolean ok = (g.state == Game.State.WAITING || g.state == Game.State.STARTING) ? g.join(p) : g.joinRunning(p);
        if (!ok) Util.send(p, "Could not join that match (full or too late).");
        else Util.send(p, "Joined &e" + fp.getName() + "&7's match.");
    }

    public void tellOnline(Player joined) {
        for (UUID u : list(joined.getUniqueId())) {
            Player f = Bukkit.getPlayer(u);
            if (f != null && isFriend(u, joined.getUniqueId())) f.sendMessage(Util.comp("&d[Friends] &e" + joined.getName() + " &7just came online."));
        }
    }

    public void info(Player p) {
        List<UUID> l = list(p.getUniqueId());
        Util.send(p, "&d&lFRIENDS &7(" + l.size() + ")");
        for (UUID u : l) {
            Player f = Bukkit.getPlayer(u);
            Game g = f == null ? null : plugin.games().byPlayer(u);
            p.sendMessage(Util.c(" " + (f != null ? "&a\u25cf &f" : "&8\u25cf &7") + plugin.stats().name(u) + (g != null ? " &8- &7in a match" : f != null ? " &8- &7lobby" : "")));
        }
        Util.send(p, "&e/friend add <name> &8| &e/friend remove <name> &8| &e/friend join <name>");
    }
}
