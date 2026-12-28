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
                Game cur = plugin.games().byPlayer(p.getUniqueId());
                if (cur == g) { Util.send(s, "You are already in that game."); return true; }
                if (cur != null && cur.active()) { Util.send(s, "You are already in a running game. Use /hg leave first."); return true; }
                if (g.active()) {
                    if (cur != null) cur.leave(p, false);
                    if (!g.joinRunning(p)) g.watch(p);
                } else {
                    if (cur != null) { Util.send(s, "You are already in a game."); return true; }
                    if (!g.join(p)) Util.send(s, "That game is not joinable (full).");
                }
            }
            case "watch", "spectate" -> {
                if (!(s instanceof Player p)) return true;
                Game g = null;
                if (a.length > 1) g = game(a[1]);
                else for (Game r : plugin.games().all()) if (r.active()) { g = r; break; }
                if (g == null || !g.active()) { Util.send(s, "No running match to watch."); return true; }
                Game cur = plugin.games().byPlayer(p.getUniqueId());
                if (cur == g) { Util.send(s, "You are already in that match."); return true; }
                if (cur != null) cur.leave(p, false);
                g.watch(p);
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
            case "classes" -> {
                if (!admin(s)) return true;
                boolean on = a.length > 1 ? a[1].equalsIgnoreCase("on") : !plugin.getConfig().getBoolean("classes-enabled", true);
                plugin.getConfig().set("classes-enabled", on); plugin.saveConfig();
                Util.send(s, "Classes: " + (on ? "&aON" : "&cOFF &7(everyone plays equal, no class kit or skill)"));
            }
            case "class" -> {
                if (!(s instanceof Player p)) return true;
                if (!plugin.getConfig().getBoolean("classes-enabled", true)) { Util.send(s, "Classes are turned off. Everyone plays equal."); return true; }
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
                if (!plugin.getConfig().getBoolean("classes-enabled", true)) { Util.send(s, "Classes are turned off."); return true; }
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
            case "pvp", "phase", "border", "pause", "heal", "feed", "kill", "kick", "announce", "players", "info", "tp", "portals" -> {
                if (!admin(s)) return true;
                if (a[0].equalsIgnoreCase("portals")) {
                    boolean on = a.length > 1 ? a[1].equalsIgnoreCase("on") : !plugin.getConfig().getBoolean("allow-portals", false);
                    plugin.getConfig().set("allow-portals", on); plugin.saveConfig();
                    Util.send(s, "Portals (nether/end) in matches: " + (on ? "&aON" : "&cOFF")); return true;
                }
                Game g = s instanceof Player sp ? plugin.games().byPlayer(sp.getUniqueId()) : null;
                if (g == null) for (Game x : plugin.games().all()) if (x.active()) { g = x; break; }
                if (g == null || !g.active() || g.world == null) { Util.send(s, "No running match."); return true; }
                switch (a[0].toLowerCase()) {
                    case "pvp" -> {
                        String v = a.length > 1 ? a[1].toLowerCase() : "";
                        if (v.equals("on")) g.pvpOverride = Boolean.TRUE;
                        else if (v.equals("off")) g.pvpOverride = Boolean.FALSE;
                        else if (v.equals("auto")) g.pvpOverride = null;
                        else { Util.send(s, "Usage: /hg pvp on|off|auto  (now: " + (g.pvpOverride == null ? "auto" : g.pvpOverride ? "forced ON" : "forced OFF") + ")"); return true; }
                        g.broadcast(g.pvpOverride == null ? "&7PvP is back to the normal phase rules." : g.pvpOverride ? "&c&l\u2694 PvP is now ON!" : "&a&l\u2714 PvP is now OFF.");
                    }
                    case "phase" -> {
                        String v = a.length > 1 ? a[1].toLowerCase() : "";
                        int brawl = plugin.getConfig().getInt("brawl-seconds", 90), dm = plugin.getConfig().getInt("border.deathmatch-at", 1890);
                        switch (v) {
                            case "brawl" -> { g.state = Game.State.FIGHT; g.setElapsed(0); }
                            case "mining" -> { g.state = Game.State.GRACE; g.setElapsed(Math.max(g.elapsed(), brawl)); }
                            case "deathmatch" -> g.setElapsed(dm);
                            default -> { Util.send(s, "Usage: /hg phase brawl|mining|deathmatch"); return true; }
                        }
                        Util.send(s, "Phase set: " + v);
                    }
                    case "border" -> {
                        if (a.length < 2) { Util.send(s, "Usage: /hg border <size> [seconds]  (now " + (int) g.world.getWorldBorder().getSize() + ")"); return true; }
                        try {
                            double size = Double.parseDouble(a[1]); long sec = a.length > 2 ? Long.parseLong(a[2]) : 0;
                            g.world.getWorldBorder().setSize(size, sec);
                            g.broadcast("&6\u25a3 Border: &e" + (int) size + (sec > 0 ? " &7in " + sec + "s" : ""));
                        } catch (NumberFormatException ex) { Util.send(s, "Use numbers: /hg border 500 60"); }
                    }
                    case "pause" -> { g.paused = !g.paused; g.broadcast(g.paused ? "&e\u231b Match timer PAUSED." : "&a\u231b Match timer resumed."); }
                    case "heal", "feed" -> {
                        boolean heal = a[0].equalsIgnoreCase("heal");
                        for (java.util.UUID id : g.alive) {
                            Player t = Bukkit.getPlayer(id);
                            if (t == null || (a.length > 1 && !a[1].equalsIgnoreCase("all") && !t.getName().equalsIgnoreCase(a[1]))) continue;
                            if (heal) t.setHealth(t.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
                            t.setFoodLevel(20); t.setSaturation(20f);
                        }
                        Util.send(s, (heal ? "Healed " : "Fed ") + (a.length > 1 ? a[1] : "everyone") + ".");
                    }
                    case "kill", "kick" -> {
                        if (a.length < 2) { Util.send(s, "Usage: /hg " + a[0] + " <player>"); return true; }
                        Player t = Bukkit.getPlayerExact(a[1]);
                        if (t == null || !g.players.contains(t.getUniqueId())) { Util.send(s, "That player is not in the match."); return true; }
                        if (a[0].equalsIgnoreCase("kill")) g.handleDeath(t, null); else g.leave(t, false);
                        Util.send(s, "Done: " + t.getName());
                    }
                    case "announce" -> { if (a.length > 1) plugin.effects().titleAll(g, "&6&l" + Icons.big("nether_star") + " ANNOUNCEMENT " + Icons.big("nether_star"), "&e" + String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length)), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1f); }
                    case "players" -> {
                        StringBuilder sb = new StringBuilder("&eAlive (" + g.alive.size() + "): &f");
                        for (java.util.UUID id : g.alive) { Player t = Bukkit.getPlayer(id); if (t != null) sb.append(t.getName()).append(", "); }
                        Util.send(s, sb.toString());
                    }
                    case "info" -> Util.send(s, "Phase &e" + g.state + " &7| time &e" + g.elapsed() + "s &7| PvP &e" + (g.pvpOverride == null ? "auto" : g.pvpOverride ? "forced ON" : "forced OFF")
                            + " &7| paused &e" + g.paused + " &7| border &e" + (int) g.world.getWorldBorder().getSize() + " &7| alive &e" + g.alive.size());
                    case "tp" -> {
                        if (!(s instanceof Player sp2) || a.length < 2) { Util.send(s, "Usage: /hg tp <player>"); return true; }
                        Player t = Bukkit.getPlayerExact(a[1]);
                        if (t == null) { Util.send(s, "Player not found."); return true; }
                        sp2.teleport(t);
                    }
                    default -> { }
                }
            }
            case "teamsize", "teammode", "friendlyfire", "autofill", "regen" -> {
                if (!admin(s)) return true;
                String k = a[0].toLowerCase();
                String path = switch (k) { case "teamsize" -> "team-size"; case "teammode" -> "team-mode"; case "friendlyfire" -> "team-friendly-fire"; case "autofill" -> "auto-fill-teams"; default -> "natural-regen"; };
                if (k.equals("teamsize")) {
                    int cur = plugin.getConfig().getInt("team-size", 2), n = cur;
                    if (a.length > 1 && a[1].equalsIgnoreCase("next")) n = cur >= 4 ? 1 : cur + 1;
                    else if (a.length > 1) { try { n = Math.max(1, Math.min(8, Integer.parseInt(a[1]))); } catch (NumberFormatException ex) { Util.send(s, "Usage: /hg teamsize <1-8>"); return true; } }
                    else { Util.send(s, "Team size is &e" + cur + "&7. Usage: /hg teamsize <1-8>"); return true; }
                    plugin.getConfig().set(path, n); plugin.saveConfig();
                    Util.send(s, "Team size: &e" + n + " &7(from the next match)");
                } else {
                    boolean def = !k.equals("friendlyfire");
                    boolean on = a.length > 1 ? a[1].equalsIgnoreCase("on") : !plugin.getConfig().getBoolean(path, def);
                    plugin.getConfig().set(path, on); plugin.saveConfig();
                    if (k.equals("regen")) for (Game x : plugin.games().all()) if (x.world != null) x.world.setGameRule(org.bukkit.GameRule.NATURAL_REGENERATION, on);
                    Util.send(s, k + ": " + (on ? "&aON" : "&cOFF") + (k.equals("teammode") || k.equals("autofill") ? " &7(from the next match)" : ""));
                }
            }
            case "craftlegend" -> {
                if (!(s instanceof Player cp) || a.length < 2) return true;
                plugin.legend().craftNow(cp, a[1]);
            }
            case "revive" -> {
                if (!admin(s)) return true;
                Game g = s instanceof Player sp ? plugin.games().byPlayer(sp.getUniqueId()) : null;
                if (g == null || !g.active()) for (Game x : plugin.games().all()) if (x.active()) { g = x; break; }
                if (g == null || !g.active()) { Util.send(s, "No running match."); return true; }
                if (a.length < 2) { Util.send(s, "Usage: /hg revive <player|all>"); return true; }
                int n = 0;
                for (UUID id : new ArrayList<>(g.eliminated)) {
                    Player t = Bukkit.getPlayer(id);
                    if (t == null || !(a[1].equalsIgnoreCase("all") || t.getName().equalsIgnoreCase(a[1]))) continue;
                    if (g.revive(t)) n++;
                }
                Util.send(s, n > 0 ? "Revived &e" + n + " &7player(s)." : "Nobody to revive (player must be eliminated in this match).");
            }
            case "admin", "panel" -> {
                if (!admin(s) || !(s instanceof Player ap)) return true;
                plugin.menus().openAdmin(ap);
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
            case "ping" -> { if (s instanceof Player p) plugin.ping().ping(p, a.length > 1 ? a[1] : "auto"); }
            case "ach", "achievements" -> { if (s instanceof Player p) plugin.menus().openAchievements(p); }
            case "mode" -> {
                if (!admin(s)) return true;
                String md = a.length > 1 ? a[1].toLowerCase() : "";
                int size = md.equals("solo") ? 1 : md.equals("duos") ? 2 : md.equals("squads") ? 4 : 0;
                if (size == 0) { Util.send(s, "Usage: /hg mode <solo|duos|squads>"); return true; }
                plugin.getConfig().set("team-size", size);
                plugin.getConfig().set("team-mode", size > 1);
                Util.send(s, "Mode set to &e" + md + "&7 for the next match.");
            }
            case "friend", "friends" -> {
                if (!(s instanceof Player p)) return true;
                Friends fr = plugin.friends();
                String sub = a.length > 1 ? a[1].toLowerCase() : "";
                String nm = a.length > 2 ? a[2] : null;
                switch (sub) {
                    case "add" -> fr.request(p, nm);
                    case "accept" -> fr.accept(p, nm);
                    case "deny", "decline" -> fr.deny(p, nm);
                    case "remove", "del" -> fr.remove(p, nm);
                    case "join" -> fr.join(p, nm);
                    case "list" -> fr.info(p);
                    default -> plugin.menus().openFriends(p);
                }
            }
            case "bet" -> { if (s instanceof Player p) plugin.bets().place(p, a.length > 1 ? a[1] : null, a.length > 2 ? a[2] : null); }
            case "spleef" -> {
                if (!s.hasPermission("hg.admin") || !(s instanceof Player p)) return true;
                if (a.length > 1 && a[1].equalsIgnoreCase("set")) { plugin.spleef().set(p.getLocation()); Util.send(s, "Spleef platform built here. Rebuilds itself when empty."); }
                else if (a.length > 1 && a[1].equalsIgnoreCase("rebuild")) { plugin.spleef().build(); Util.send(s, "Rebuilt."); }
                else Util.send(s, "Usage: /hg spleef set | rebuild");
            }
            case "season" -> {
                if (a.length > 1 && a[1].equalsIgnoreCase("end") && s.hasPermission("hg.admin")) plugin.season().end();
                else plugin.season().info(s);
            }
            case "holo" -> {
                if (!s.hasPermission("hg.admin") || !(s instanceof Player p)) return true;
                if (a.length > 1 && a[1].equalsIgnoreCase("clear")) { plugin.holos().clear(); Util.send(s, "Holograms removed."); }
                else if (a.length > 2 && a[1].equalsIgnoreCase("add") && List.of("kills", "wins", "elo", "level", "coins", "games").contains(a[2].toLowerCase())) { plugin.holos().add(p.getLocation().add(0, 2.5, 0), a[2].toLowerCase()); Util.send(s, "Hologram placed."); }
                else Util.send(s, "Usage: /hg holo add <kills|wins|elo|level|coins|games> | clear");
            }
            case "daily" -> { if (s instanceof Player p) plugin.social().daily(p, true); }
            case "pass", "bp" -> { if (s instanceof Player p) plugin.menus().openPass(p); }
            case "killmsg" -> { if (s instanceof Player p) plugin.menus().openStyle(p, "killmsg"); }
            case "emote", "emotes" -> {
                if (!(s instanceof Player p)) return true;
                if (a.length > 1) plugin.social().emote(p, a[1]); else plugin.menus().openStyle(p, "emote");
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
            case "decline", "deny" -> plugin.teams().decline(p);
            case "create" -> plugin.teams().create(p, a.length > 2 ? a[2] : null);
            case "name", "rename", "tag" -> plugin.teams().rename(p, a.length > 2 ? a[2] : null);
            case "leave" -> plugin.teams().leave(p);
            case "kick" -> plugin.teams().kick(p, a.length > 2 ? Bukkit.getPlayerExact(a[2]) : null);
            case "promote", "leader" -> plugin.teams().promote(p, a.length > 2 ? Bukkit.getPlayerExact(a[2]) : null);
            case "disband" -> plugin.teams().disband(p);
            case "list", "info" -> plugin.teams().info(p);
            case "chat" -> {
                if (a.length < 3) Util.send(s, plugin.teams().toggleChat(p) ? "Team chat &aON" : "Team chat &cOFF");
                else plugin.teams().chat(p, String.join(" ", java.util.Arrays.copyOfRange(a, 2, a.length)));
            }
            default -> Util.send(s, "/team create <name> | name <name> | invite <player> | accept | decline | leave | kick | promote | disband | list | chat [msg]");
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
        if (s.hasPermission("hg.admin")) Util.send(s, "Admin: arena | start | stop | setlobby | reload | give | event | mutation | pvp on/off/auto | phase | border | pause | heal | feed | kill | kick | announce | players | info | tp | portals");
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            for (String x : List.of("join", "leave", "list", "stats", "class", "upgrade", "menu", "top", "tag", "team", "tc", "legends", "cosmetics", "recipes", "guide", "quests", "profile", "vote", "again", "daily", "pass", "killmsg", "emote", "ping", "ach", "friend", "season", "bet", "watch")) out.add(x);
            if (s.hasPermission("hg.admin")) out.addAll(List.of("arena", "start", "stop", "setlobby", "reload", "give", "event", "mutation", "pvp", "phase", "border", "pause", "heal", "feed", "kill", "kick", "announce", "players", "info", "tp", "portals", "admin", "holo", "spleef", "classes", "revive", "teamsize", "teammode", "friendlyfire", "autofill", "regen"));
        } else if (a.length == 2 && (a[0].equalsIgnoreCase("class") || a[0].equalsIgnoreCase("upgrade"))) {
            out.addAll(Kits.NAMES);
        } else if (a.length == 2 && (a[0].equalsIgnoreCase("join") || a[0].equalsIgnoreCase("start") || a[0].equalsIgnoreCase("stop"))) {
            for (Arena ar : plugin.arenas().all()) out.add(ar.name);
        } else if (a.length == 2 && a[0].equalsIgnoreCase("revive")) {
            out.add("all");
            for (Player op : Bukkit.getOnlinePlayers()) out.add(op.getName());
        } else if (a.length == 3 && a[0].equalsIgnoreCase("team") && List.of("invite", "kick", "promote").contains(a[1].toLowerCase())) {
            for (Player op : Bukkit.getOnlinePlayers()) out.add(op.getName());
        } else if (a.length == 2 && a[0].equalsIgnoreCase("team")) {
            out.addAll(List.of("invite", "accept", "decline", "leave", "kick", "promote", "disband", "list", "chat", "create", "name"));
        } else if (a.length == 2 && List.of("teammode", "friendlyfire", "autofill", "regen", "classes", "portals").contains(a[0].toLowerCase())) {
            out.addAll(List.of("on", "off"));
        } else if (a.length == 2 && a[0].equalsIgnoreCase("teamsize")) {
            out.addAll(List.of("1", "2", "3", "4", "5", "6"));
        } else if (a.length == 2 && a[0].equalsIgnoreCase("pvp")) {
            out.addAll(List.of("on", "off", "auto"));
        } else if (a.length == 2 && a[0].equalsIgnoreCase("phase")) {
            out.addAll(List.of("brawl", "mining", "deathmatch"));
        } else if (a.length == 2 && a[0].equalsIgnoreCase("portals")) {
            out.addAll(List.of("on", "off"));
        } else if (a.length == 2 && List.of("heal", "feed", "kill", "kick", "tp").contains(a[0].toLowerCase())) {
            for (Player op : Bukkit.getOnlinePlayers()) out.add(op.getName());
            if (a[0].equalsIgnoreCase("heal") || a[0].equalsIgnoreCase("feed")) out.add("all");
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
