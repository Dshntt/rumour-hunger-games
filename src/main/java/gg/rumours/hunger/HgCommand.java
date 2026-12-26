package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class HgCommand implements CommandExecutor, TabCompleter {
    private final HungerPlugin plugin;

    public HgCommand(HungerPlugin plugin) { this.plugin = plugin; }

    private boolean admin(CommandSender s) {
        if (s.hasPermission("hg.admin")) return true;
        Util.send(s, "&cYou don't have permission.");
        return false;
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (a.length == 0) { help(s); return true; }
        switch (a[0].toLowerCase()) {
            case "join" -> {
                if (!(s instanceof Player p)) { Util.send(s, "Players only."); return true; }
                Game g = a.length > 1 ? game(a[1]) : plugin.games().findJoinable();
                if (g == null) { Util.send(s, "No joinable arena right now."); return true; }
                if (plugin.games().byPlayer(p.getUniqueId()) != null) { Util.send(s, "You are already in a game."); return true; }
                if (!g.join(p)) Util.send(s, "That game is not joinable (in progress or full).");
            }
            case "leave" -> {
                if (!(s instanceof Player p)) return true;
                Game g = plugin.games().byPlayer(p.getUniqueId());
                if (g == null) Util.send(s, "You are not in a game.");
                else g.leave(p, false);
            }
            case "list" -> {
                if (plugin.arenas().all().isEmpty()) Util.send(s, "No arenas yet.");
                for (Arena ar : plugin.arenas().all()) {
                    Game g = plugin.games().get(ar);
                    Util.send(s, "&e" + ar.name + " &7- " + (ar.ready() ? g.state.name() + " (" + g.players.size() + " players)" : "&cnot set up"));
                }
            }
            case "stats" -> {
                if (!(s instanceof Player p)) return true;
                UUID id = p.getUniqueId();
                StatsManager st = plugin.stats();
                Util.send(s, "&c\u2694 Kills &f" + st.get(id, "kills") + " &8| &a\u265b Wins &f" + st.get(id, "wins")
                        + " &8| &e\u2726 Games &f" + st.get(id, "games") + " &8| &6\u272a Coins &f" + st.coins(id));
            }
            case "class" -> {
                if (!(s instanceof Player p)) return true;
                UUID id = p.getUniqueId();
                if (a.length < 2) {
                    Util.send(s, "Classes: " + String.join(", ", Kits.NAMES) + ". Yours: " + plugin.stats().playerClass(id));
                    return true;
                }
                String cls = a[1].toLowerCase();
                if (!Kits.NAMES.contains(cls)) { Util.send(s, "Unknown class."); return true; }
                plugin.stats().setClass(id, cls);
                Util.send(s, "Class set to &e" + cls + " &7(level " + plugin.stats().classLevel(id, cls) + "). Applies next match.");
            }
            case "upgrade" -> {
                if (!(s instanceof Player p)) return true;
                if (a.length < 2 || !Kits.NAMES.contains(a[1].toLowerCase())) { Util.send(s, "Usage: /hg upgrade <class>"); return true; }
                String cls = a[1].toLowerCase();
                UUID id = p.getUniqueId();
                int cost = plugin.stats().upgradeCost(id, cls);
                if (plugin.stats().upgrade(id, cls)) Util.send(s, cls + " upgraded to level " + plugin.stats().classLevel(id, cls) + " for " + cost + " coins.");
                else Util.send(s, "Need " + cost + " coins (max level 5).");
            }
            case "start" -> {
                if (!admin(s)) return true;
                Game g = a.length > 1 ? game(a[1]) : null;
                if (g == null && s instanceof Player sp) g = plugin.games().byPlayer(sp.getUniqueId());
                if (g == null) g = plugin.games().findJoinable();
                if (g == null) { Util.send(s, "No ready arena. Create one with /hg arena generate <name>."); return true; }
                if (s instanceof Player sp && plugin.games().byPlayer(sp.getUniqueId()) == null) g.join(sp);
                if (!g.forceStart()) Util.send(s, "Could not start (match already running or nobody in it).");
                else Util.send(s, "Starting now with " + g.players.size() + " player(s), no minimum needed. Cage countdown, then go!");
            }
            case "event" -> {
                if (!admin(s)) return true;
                Game g = s instanceof Player sp ? plugin.games().byPlayer(sp.getUniqueId()) : null;
                if (g == null || !g.active()) { Util.send(s, "Be in a running match. Events: " + String.join(", ", plugin.events().names())); return true; }
                if (a.length < 2 || !plugin.events().names().contains(a[1])) { Util.send(s, "Events: " + String.join(", ", plugin.events().names())); return true; }
                plugin.events().trigger(g, a[1]);
            }
            case "stop" -> {
                if (!admin(s)) return true;
                if (a.length < 2) { Util.send(s, "Usage: /hg stop <arena>"); return true; }
                plugin.games().remove(a[1]);
                Util.send(s, "Stopped " + a[1] + ".");
            }
            case "setlobby" -> {
                if (!admin(s) || !(s instanceof Player p)) return true;
                Location lo = p.getLocation();
                plugin.getConfig().set("lobby-world", lo.getWorld().getName());
                plugin.getConfig().set("lobby.x", lo.getX());
                plugin.getConfig().set("lobby.y", lo.getY());
                plugin.getConfig().set("lobby.z", lo.getZ());
                plugin.getConfig().set("lobby.yaw", lo.getYaw());
                plugin.getConfig().set("lobby.pitch", lo.getPitch());
                plugin.saveConfig();
                Util.send(s, "Lobby set.");
            }
            case "reload" -> {
                if (!admin(s)) return true;
                plugin.reloadConfig();
                plugin.loot().reload();
                Util.send(s, "Config reloaded.");
            }
            case "give" -> {
                if (!admin(s) || !(s instanceof Player p)) return true;
                var legend = plugin.legend();
                if (a.length < 2 || legend.create(a[1]) == null) { Util.send(s, "Items: " + String.join(", ", legend.ids())); return true; }
                p.getInventory().addItem(legend.create(a[1]));
            }
            case "quests" -> { if (s instanceof Player p) plugin.menus().openQuests(p); }
            case "profile" -> { if (s instanceof Player p) plugin.menus().openProfile(p); }
            case "vote" -> {
                if (!(s instanceof Player p)) return true;
                if (a.length > 1) {
                    boolean ok = false;
                    for (Arena ar : plugin.arenas().all()) if (ar.ready() && ar.name.equalsIgnoreCase(a[1])) ok = true;
                    if (!ok) { Util.send(s, "No such arena."); return true; }
                    plugin.votes().vote(p.getUniqueId(), a[1]);
                    Util.send(s, "Voted for &e" + a[1]);
                } else plugin.menus().openVote(p);
            }
            case "spectate" -> {
                if (!(s instanceof Player p)) return true;
                Game g = plugin.games().byPlayer(p.getUniqueId());
                if (g == null || !g.active()) { Util.send(s, "You are not in a running match."); return true; }
                plugin.menus().openSpectate(p);
            }
            case "again" -> {
                if (!(s instanceof Player p)) return true;
                Game g = plugin.games().byPlayer(p.getUniqueId());
                if (g != null) g.leave(p, false);
                plugin.autoJoin(p);
            }
            case "mutation" -> {
                if (!admin(s)) return true;
                if (a.length < 2) { Util.send(s, "Usage: /hg mutation <name|none>  Names: " + String.join(", ", plugin.mutations().names())); return true; }
                plugin.mutations().force(a[1].toLowerCase());
                Util.send(s, "The next match will use mutation: " + a[1]);
            }
            case "recipes", "guide" -> { if (s instanceof Player p) { if (a[0].equalsIgnoreCase("guide")) plugin.menus().openGuide(p); else plugin.menus().openRecipes(p); } }
            case "legends" -> { if (s instanceof Player p) plugin.menus().openRecipes(p); }
            case "cosmetics" -> { if (s instanceof Player p) plugin.menus().openCosmetics(p); }
            case "menu" -> { if (s instanceof Player p) plugin.menus().openMain(p); }
            case "top" -> {
                if (s instanceof Player pl && a.length == 1) { plugin.menus().openTop(pl); return true; }
                String f = a.length > 1 ? a[1].toLowerCase() : "kills";
                if (!List.of("kills", "wins", "coins", "games", "elo", "level").contains(f)) f = "kills";
                Util.send(s, "&6Top " + f + ":");
                int i = 1;
                for (var en : plugin.stats().top(f, 10)) s.sendMessage(Util.c("&7#" + i++ + " &f" + en.getKey() + " &8- &e" + en.getValue()));
            }
            case "tag" -> {
                if (!(s instanceof Player p)) return true;
                if (a.length < 2) { plugin.menus().openTags(p); return true; }
                if (a[1].equalsIgnoreCase("none")) { plugin.stats().setTag(p.getUniqueId(), null); plugin.tags().apply(p); Util.send(s, "Tag removed."); return true; }
                if (plugin.tags().tagDisplay(a[1]) == null) { Util.send(s, "Unknown tag. Use /hg tag to see them."); return true; }
                Util.send(s, "Use the tag menu to buy or equip tags.");
                plugin.menus().openTags(p);
            }
            case "team", "party" -> team(s, a);
            case "tc" -> {
                if (!(s instanceof Player p)) return true;
                if (a.length < 2) { Util.send(s, plugin.teams().toggleChat(p) ? "Team chat &aON" : "Team chat &cOFF"); }
                else plugin.teams().chat(p, String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length)));
            }
            case "arena" -> arena(s, a);
            default -> help(s);
        }
        return true;
    }

    private void team(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) return;
        if (a.length < 2) { plugin.menus().openTeam(p); return; }
        switch (a[1].toLowerCase()) {
            case "invite" -> {
                Player t = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : null;
                if (t == null) Util.send(s, "Usage: /hg team invite <player> (must be online)");
                else plugin.teams().invite(p, t);
            }
            case "accept" -> plugin.teams().accept(p);
            case "leave" -> plugin.teams().leave(p);
            case "list" -> Util.send(s, "Team: &f" + (plugin.teams().names(p.getUniqueId()).isEmpty() ? "none" : String.join(", ", plugin.teams().names(p.getUniqueId()))));
            case "chat" -> {
                if (a.length < 3) Util.send(s, plugin.teams().toggleChat(p) ? "Team chat &aON" : "Team chat &cOFF");
                else plugin.teams().chat(p, String.join(" ", java.util.Arrays.copyOfRange(a, 2, a.length)));
            }
            default -> Util.send(s, "/hg team invite <player> | accept | leave | list | chat [msg]");
        }
    }

    private Game game(String name) {
        Arena ar = plugin.arenas().get(name);
        return ar != null && ar.ready() ? plugin.games().get(ar) : null;
    }

    private void arena(CommandSender s, String[] a) {
        if (!admin(s)) return;
        if (a.length < 2) {
            Util.send(s, "/hg arena create <name> <templateWorld> | setcornucopia <name> | addspawn <name> | clearspawns <name> | info <name> | delete <name>");
            return;
        }
        String sub = a[1].toLowerCase();
        if (sub.equals("generate")) {
            if (a.length < 3 || !(s instanceof Player gp)) { Util.send(s, "Usage: /hg arena generate <name> (players only)"); return; }
            plugin.mapgen().generate(gp, a[2]);
            return;
        }
        if (sub.equals("create")) {
            if (a.length < 4) { Util.send(s, "Usage: /hg arena create <name> <templateWorld>"); return; }
            plugin.arenas().create(a[2], a[3]);
            Util.send(s, "Arena &e" + a[2] + " &7created with template world &e" + a[3] + "&7. Stand in that world to set points.");
            return;
        }
        if (a.length < 3) { Util.send(s, "Missing arena name."); return; }
        Arena ar = plugin.arenas().get(a[2]);
        if (ar == null) { Util.send(s, "No such arena."); return; }
        switch (sub) {
            case "setcornucopia", "addspawn" -> {
                if (!(s instanceof Player p)) return;
                if (!p.getWorld().getName().equals(ar.template)) {
                    Util.send(s, "Stand inside the template world &e" + ar.template + "&7 to set points.");
                    return;
                }
                Location lo = p.getLocation();
                double[] pt = {lo.getX(), lo.getY(), lo.getZ(), lo.getYaw(), lo.getPitch()};
                if (sub.equals("setcornucopia")) ar.cornucopia = pt;
                else ar.spawns.add(pt);
                plugin.arenas().save();
                Util.send(s, "Saved. Spawns: " + ar.spawns.size() + ", cornucopia " + (ar.cornucopia != null ? "set" : "NOT set") + ".");
            }
            case "clearspawns" -> { ar.spawns.clear(); plugin.arenas().save(); Util.send(s, "Spawns cleared."); }
            case "info" -> Util.send(s, ar.name + ": template=" + ar.template + ", spawns=" + ar.spawns.size()
                    + ", cornucopia=" + (ar.cornucopia != null) + ", ready=" + ar.ready());
            case "delete" -> { plugin.games().remove(ar.name); plugin.arenas().delete(ar.name); Util.send(s, "Arena deleted."); }
            default -> Util.send(s, "Unknown arena subcommand.");
        }
    }

    private void help(CommandSender s) {
        Util.send(s, "/hg join [arena] | leave | list | stats | menu | top [kills|wins|coins] | class | upgrade | tag | team ...");
        if (s.hasPermission("hg.admin")) Util.send(s, "Admin: /hg arena ... | start [arena] | stop <arena> | setlobby | reload | give <item>");
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            for (String x : List.of("join", "leave", "list", "stats", "class", "upgrade", "menu", "top", "tag", "team", "tc", "legends", "cosmetics", "recipes", "guide", "quests", "profile", "vote", "again")) out.add(x);
            if (s.hasPermission("hg.admin")) out.addAll(List.of("arena", "start", "stop", "setlobby", "reload", "give", "event", "mutation"));
        } else if (a.length == 2 && (a[0].equalsIgnoreCase("class") || a[0].equalsIgnoreCase("upgrade"))) {
            out.addAll(Kits.NAMES);
        } else if (a.length == 2 && (a[0].equalsIgnoreCase("join") || a[0].equalsIgnoreCase("start") || a[0].equalsIgnoreCase("stop"))) {
            for (Arena ar : plugin.arenas().all()) out.add(ar.name);
        } else if (a.length == 2 && a[0].equalsIgnoreCase("mutation")) {
            out.addAll(plugin.mutations().names());
            out.add("none");
        } else if (a.length == 2 && a[0].equalsIgnoreCase("vote")) {
            for (Arena ar : plugin.arenas().all()) out.add(ar.name);
        } else if (a.length == 2 && a[0].equalsIgnoreCase("event")) {
            out.addAll(plugin.events().names());
        } else if (a.length == 2 && a[0].equalsIgnoreCase("team")) {
            out.addAll(List.of("invite", "accept", "leave", "list", "chat"));
        } else if (a.length == 3 && a[0].equalsIgnoreCase("team") && a[1].equalsIgnoreCase("invite")) {
            for (Player op : Bukkit.getOnlinePlayers()) out.add(op.getName());
        } else if (a.length == 2 && a[0].equalsIgnoreCase("top")) {
            out.addAll(List.of("kills", "wins", "coins", "games", "elo", "level"));
        } else if (a.length == 2 && a[0].equalsIgnoreCase("arena")) {
            out.addAll(List.of("generate", "create", "setcornucopia", "addspawn", "clearspawns", "info", "delete"));
        } else if (a.length == 2 && a[0].equalsIgnoreCase("give")) {
            out.addAll(plugin.legend().ids());
        } else if (a.length == 3 && a[0].equalsIgnoreCase("arena") && !a[1].equalsIgnoreCase("create")) {
            for (Arena ar : plugin.arenas().all()) out.add(ar.name);
        }
        String last = a[a.length - 1].toLowerCase();
        out.removeIf(x -> !x.toLowerCase().startsWith(last));
        return out;
    }
}
