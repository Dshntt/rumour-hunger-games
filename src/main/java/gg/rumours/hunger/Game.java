package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.attribute.Attribute;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** One arena = one Game object that cycles WAITING -> STARTING -> GRACE -> FIGHT -> DEATHMATCH -> ENDED -> WAITING. */
public class Game {
    public enum State { WAITING, STARTING, GRACE, FIGHT, DEATHMATCH, ENDED }

    private final HungerPlugin plugin;
    public final Arena arena;
    public State state = State.WAITING;
    public World world;
    public final Set<UUID> players = new LinkedHashSet<>();
    public final Set<UUID> alive = new HashSet<>();
    public final Map<UUID, Integer> team = new HashMap<>();
    public final Map<UUID, Integer> kills = new HashMap<>();
    public final Set<String> filled = new HashSet<>();
    public final Set<String> lucky = new HashSet<>();
    public final Set<UUID> starters = new LinkedHashSet<>();
    public final List<UUID> eliminated = new ArrayList<>();
    public final Map<UUID, Location> deathSpot = new HashMap<>();
    private boolean firstBlood;
    public final Map<UUID, Double> damage = new HashMap<>();
    public final Map<UUID, Integer> streak = new HashMap<>();
    public final Map<UUID, Integer> coinStart = new HashMap<>();
    public UUID bounty;
    public String mutation;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private final Random rnd = new Random();
    private final BukkitTask task;
    public int countdown;
    private int elapsed, endTimer;
    private boolean forced;

    public Game(HungerPlugin plugin, Arena arena) {
        this.plugin = plugin;
        this.arena = arena;
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    private int cfgInt(String path, int def) { return plugin.getConfig().getInt(path, def); }
    public static String key(Block b) { return b.getX() + "," + b.getY() + "," + b.getZ(); }
    public int elapsed() { return elapsed; }
    /** Admin controls: null = normal phase rules, TRUE = PvP forced on, FALSE = PvP forced off. */
    public Boolean pvpOverride;
    public boolean paused;
    public void setElapsed(int e) { elapsed = Math.max(0, e); }
    public boolean pvpAllowed() {
        if (pvpOverride != null) return pvpOverride;
        return state == State.FIGHT || state == State.DEATHMATCH;
    }
    public boolean active() { return state == State.GRACE || state == State.FIGHT || state == State.DEATHMATCH; }

    public Location cornucopia() { return world == null ? null : arena.loc(world, arena.cornucopia); }

    public final Map<Integer, String> teamName = new HashMap<>();
    public final java.util.ArrayDeque<Social.Feed> feed = new java.util.ArrayDeque<>();
    public final Map<UUID, Map<UUID, Long>> hits = new HashMap<>();
    private String lastWeapon = "";
    private double lastKillerHp = 0;
    private static final String[] TEAM_COL = {"&a", "&b", "&c", "&d", "&e", "&6", "&9", "&5", "&3", "&2", "&4", "&f"};

    /** "[Name] " in the team colour, or "" for solo players / team mode off. */
    public String teamTag(Player p) {
        Integer t = team.get(p.getUniqueId());
        if (t == null || !plugin.getConfig().getBoolean("team-mode", true)) return "";
        int n = 0;
        for (Integer o : team.values()) if (o.equals(t)) n++;
        if (n < 2) return "";
        String nm = teamName.getOrDefault(t, "T" + (t + 1));
        if (plugin.getConfig().getBoolean("ui.badges", true)) return TEAM_COL[t % TEAM_COL.length] + Util.boxName(nm) + "&f ";
        return TEAM_COL[t % TEAM_COL.length] + "[" + nm + "] ";
    }

    // ---------- in-match team tools ----------
    public final Map<UUID, UUID> matchInv = new HashMap<>();
    public final Map<UUID, Long> matchInvAt = new HashMap<>();

    public int teamSize(Integer t) {
        int n = 0;
        for (UUID id : alive) if (t != null && t.equals(team.get(id))) n++;
        return n;
    }

    private void teamBroadcast(Integer t, String msg) {
        for (UUID id : alive) {
            if (t != null && t.equals(team.get(id))) { Player p = Bukkit.getPlayer(id); if (p != null) Util.send(p, "&b[Team] &7" + msg); }
        }
    }

    public String teamLabel(Integer t) { return teamName.getOrDefault(t, "T" + (t + 1)); }

    public void matchInvite(Player from, Player to) {
        UUID f = from.getUniqueId(), t = to.getUniqueId();
        if (!plugin.getConfig().getBoolean("team-mode", true)) { Util.send(from, "Teams are turned off."); return; }
        if (from.equals(to)) { Util.send(from, "You can't invite yourself."); return; }
        if (!alive.contains(f)) { Util.send(from, "Only alive players can invite."); return; }
        if (!alive.contains(t)) { Util.send(from, to.getName() + " is not alive in this match."); return; }
        Integer ft = team.get(f), tt = team.get(t);
        if (ft != null && ft.equals(tt)) { Util.send(from, to.getName() + " is already on your team."); return; }
        if (teamSize(ft) >= plugin.teams().maxSize()) { Util.send(from, "Your team is full (" + plugin.teams().maxSize() + ")."); return; }
        if (teamSize(tt) > 1) { Util.send(from, to.getName() + " is already in a team."); return; }
        matchInv.put(t, f);
        matchInvAt.put(t, System.currentTimeMillis());
        Util.send(from, "Team invite sent to &e" + to.getName() + "&7.");
        net.kyori.adventure.text.Component msg = Util.comp("&b&l[TEAM] &e" + from.getName() + " &7invites you to team &f" + (teamSize(ft) > 1 ? teamLabel(ft) : "up") + "&7.  ")
                .append(Util.comp("&a&l[ACCEPT]").clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/hg team accept")))
                .append(Util.comp("  "))
                .append(Util.comp("&c&l[DECLINE]").clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/hg team decline")))
                .append(Util.comp(" &8(60s)"));
        to.sendMessage(msg);
    }

    public void matchAccept(Player p) {
        UUID inv = matchInv.remove(p.getUniqueId());
        Long at = matchInvAt.remove(p.getUniqueId());
        if (inv == null || at == null || System.currentTimeMillis() - at > 60000) { Util.send(p, "You have no valid invite."); return; }
        if (!alive.contains(p.getUniqueId()) || !alive.contains(inv)) { Util.send(p, "That invite is no longer valid."); return; }
        Integer ft = team.get(inv);
        if (teamSize(ft) >= plugin.teams().maxSize()) { Util.send(p, "That team is full."); return; }
        if (teamSize(team.get(p.getUniqueId())) > 1) { Util.send(p, "You are already in a team. Leave it first: /team leave"); return; }
        team.put(p.getUniqueId(), ft);
        teamBroadcast(ft, "&e" + p.getName() + " &7joined the team &f" + teamLabel(ft) + "&7.");
        plugin.tags().applyAll();
    }

    public void matchDecline(Player p) {
        UUID inv = matchInv.remove(p.getUniqueId());
        matchInvAt.remove(p.getUniqueId());
        if (inv == null) { Util.send(p, "You have no invite."); return; }
        Util.send(p, "Invite declined.");
        Player l = Bukkit.getPlayer(inv);
        if (l != null) Util.send(l, "&e" + p.getName() + " &7declined your invite.");
    }

    public void matchLeave(Player p) {
        UUID id = p.getUniqueId();
        Integer t = team.get(id);
        if (teamSize(t) < 2) { Util.send(p, "You are not in a team."); return; }
        int nt = 0;
        for (Integer x : team.values()) nt = Math.max(nt, x + 1);
        team.put(id, nt);
        Util.send(p, "You left the team. You are now solo.");
        teamBroadcast(t, "&e" + p.getName() + " &7left the team.");
        plugin.tags().applyAll();
    }

    public void matchRename(Player p, String name) {
        Integer t = team.get(p.getUniqueId());
        if (teamSize(t) < 2) { Util.send(p, "You need a team first. Invite someone: &e/team invite <player>"); return; }
        if (name == null || !name.matches("[A-Za-z0-9_]{2,10}")) { Util.send(p, "Team name: 2-10 letters or numbers."); return; }
        teamName.put(t, name);
        teamBroadcast(t, "&e" + p.getName() + " &7renamed the team to &a" + name + "&7.");
        plugin.tags().applyAll();
    }

    private void nameTeams() {
        teamName.clear();
        for (UUID id : alive) {
            Integer t = team.get(id);
            if (t == null || teamName.containsKey(t)) continue;
            String pn = plugin.teams().partyName(id);
            teamName.put(t, pn != null ? pn : "T" + (t + 1));
        }
    }

    public boolean sameTeam(Player a, Player b) {
        Integer x = team.get(a.getUniqueId()), y = team.get(b.getUniqueId());
        return x != null && x.equals(y);
    }

    // ---------- joining and leaving ----------
    public boolean join(Player p) {
        if (state != State.WAITING && state != State.STARTING) return false;
        if (players.size() >= cfgInt("max-players", 24)) return false;
        if (!players.add(p.getUniqueId())) return true;
        prep(p, GameMode.ADVENTURE);
        p.teleport(plugin.lobby());
        plugin.menus().giveLobbyItems(p, true);
        broadcast("&e" + p.getName() + " &7joined (" + players.size() + "/" + cfgInt("max-players", 24) + ")");
        if (plugin.teams().isLeader(p.getUniqueId())) {
            for (UUID m : new java.util.ArrayList<>(plugin.teams().partyOf(p.getUniqueId()))) {
                Player mp = Bukkit.getPlayer(m);
                if (mp != null && !m.equals(p.getUniqueId()) && plugin.games().byPlayer(m) == null) { join(mp); Util.send(mp, "Your party leader joined a match - you came along."); }
            }
        }
        if (state == State.WAITING && players.size() >= cfgInt("min-players", 2)) {
            state = State.STARTING;
            countdown = lobbyTier(players.size());
            broadcast("&a&lMatch starting in &e" + countdown + "s &7- more players = faster start!");
        } else if (state == State.STARTING && !forced) {
            int t = lobbyTier(players.size());
            if (t < countdown) { countdown = t; broadcast("&aEnough players! Starting in &e" + countdown + "s"); }
        }
        return true;
    }

    /** Lobby wait time for this many players (more players = shorter wait). Config: countdown-tiers. */
    private int lobbyTier(int n) {
        int best = cfgInt("countdown-seconds", 30);
        int bestKey = -1;
        org.bukkit.configuration.ConfigurationSection sec = plugin.getConfig().getConfigurationSection("countdown-tiers");
        if (sec == null) return best;
        for (String k : sec.getKeys(false)) {
            try { int key = Integer.parseInt(k); if (key <= n && key > bestKey) { bestKey = key; best = sec.getInt(k); } } catch (NumberFormatException ignored) { }
        }
        return Math.max(5, best);
    }

    /** A player logs in while a match is running: play (early) or spectate. */
    public boolean joinRunning(Player p) {
        if (!active() || world == null) return false;
        UUID id = p.getUniqueId();
        if (players.contains(id)) return true;
        players.add(id);
        boolean play = "play".equalsIgnoreCase(plugin.getConfig().getString("late-join", "play"))
                && elapsed <= cfgInt("late-join-seconds", 120) && alive.size() < cfgInt("max-players", 24) + 8;
        prep(p, play ? GameMode.SURVIVAL : GameMode.SPECTATOR);
        if (play) {
            alive.add(id); starters.add(id);
            int nt = 0; for (Integer t : team.values()) nt = Math.max(nt, t + 1);
            team.put(id, nt);
            double[] sp = arena.spawns.get(new java.util.Random().nextInt(arena.spawns.size()));
            p.teleport(arena.loc(world, sp));
            String cls = plugin.getConfig().getBoolean("classes-enabled", true) ? plugin.stats().playerClass(id) : null;
            if (cls != null) Kits.apply(p, cls, plugin.stats().classLevel(id, cls));
            plugin.extras().giveMatchItems(p, cls, cls == null ? 0 : plugin.stats().classLevel(id, cls));
            plugin.stats().addGame(id);
            broadcast("&e" + p.getName() + " &7dropped into the match! &8(" + alive.size() + " alive)");
        } else {
            p.teleport(cornucopia().clone().add(0, 25, 0));
            p.setFlying(true);
            Util.send(p, "&7A match is running. You are &bspectating&7. Next match you join automatically.");
        }
        plugin.tags().applyAll();
        updateBoards();
        return true;
    }

    /** Anyone can watch a running match as a spectator (no playing). */
    public void watch(Player p) {
        if (!active() || world == null) { Util.send(p, "That match is not running."); return; }
        UUID id = p.getUniqueId();
        players.add(id);
        alive.remove(id);
        prep(p, GameMode.SPECTATOR);
        p.teleport(cornucopia().clone().add(0, 25, 0));
        p.setFlying(true);
        Util.send(p, "&7You are &bspectating&7. Use the compass menu to jump to players. &e/hg bet <player> <coins> &7to bet.");
        plugin.tags().applyAll();
        updateBoards();
    }

    /** Admin: bring an eliminated player back. */
    public boolean revive(Player p) {
        UUID id = p.getUniqueId();
        if (!active() || world == null || !players.contains(id) || alive.contains(id)) return false;
        eliminated.remove(id);
        alive.add(id);
        Player mate = null;
        for (UUID o : alive) { Player t = Bukkit.getPlayer(o); if (t != null && !t.equals(p) && sameTeam(p, t)) { mate = t; break; } }
        p.setGameMode(GameMode.SURVIVAL);
        p.setHealth(20.0); p.setFoodLevel(20); p.setSaturation(20f); p.setFireTicks(0);
        Location dsp = deathSpot.remove(id);
        p.teleport(dsp != null ? dsp.clone().add(0, 0.5, 0) : mate != null ? mate.getLocation() : cornucopia().clone().add(0, 3, 0));
        String cls = plugin.getConfig().getBoolean("classes-enabled", true) ? plugin.stats().playerClass(id) : null;
        plugin.extras().giveMatchItems(p, cls, cls == null ? 0 : plugin.stats().classLevel(id, cls));
        p.showTitle(net.kyori.adventure.title.Title.title(Util.comp("&a&l" + Icons.g("heart") + " REVIVED"), Util.comp("&7You are back in the fight!")));
        broadcast("&a&l" + Icons.g("heart") + " &e" + p.getName() + " &7was revived! &8(" + alive.size() + " alive)");
        plugin.tags().applyAll();
        return true;
    }

    public void leave(Player p, boolean quit) {
        UUID id = p.getUniqueId();
        if (!players.contains(id)) return;
        if (active() && alive.contains(id)) {
            dropInventory(p);
            eliminate(p, null, "&e" + p.getName() + " &7left the game.");
        }
        players.remove(id);
        alive.remove(id);
        team.remove(id);
        boards.remove(id);
        plugin.effects().clearBar(id);
        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        if (!quit) {
            prep(p, GameMode.ADVENTURE);
            p.teleport(plugin.lobby());
            plugin.menus().giveLobbyItems(p, false);
        }
        if (state == State.STARTING && !forced && players.size() < cfgInt("min-players", 2)) {
            state = State.WAITING;
            broadcast("&cNot enough players, countdown cancelled.");
        }
    }

    public boolean forceStart() {
        if (players.isEmpty() || (state != State.WAITING && state != State.STARTING)) return false;
        forced = true;
        state = State.STARTING;
        countdown = 5;
        return true;
    }

    private void prep(Player p, GameMode mode) {
        p.getInventory().clear();
        p.getInventory().setArmorContents(new ItemStack[4]);
        for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) p.removePotionEffect(e.getType());
        p.setHealth(20.0);
        p.setFoodLevel(20);
        p.setSaturation(20f);
        p.setFireTicks(0);
        p.setLevel(0);
        p.setExp(0f);
        p.setFallDistance(0f);
        p.setGameMode(mode);
        if (p.getAttribute(Attribute.MAX_HEALTH) != null) p.getAttribute(Attribute.MAX_HEALTH).setBaseValue(20.0);
        p.setHealth(20.0);
        boolean spec = mode == GameMode.SPECTATOR;
        p.setAllowFlight(spec);
        p.setFlying(spec);
        if (spec) p.setVelocity(new org.bukkit.util.Vector(0, 0.1, 0));
    }

    // ---------- ticking ----------
    private void tick() {
        switch (state) {
            case WAITING -> updateBoards();
            case STARTING -> {
                if (!forced && players.size() < cfgInt("min-players", 2)) {
                    state = State.WAITING;
                    return;
                }
                if (countdown <= 0) {
                    begin();
                    return;
                }
                if (countdown % 10 == 0 || countdown <= 5) broadcast("&aStarting in &e" + countdown + "s");
                if (countdown <= 5) plugin.effects().countdown(this, countdown);
                countdown--;
                updateBoards();
            }
            case GRACE, FIGHT, DEATHMATCH -> {
                if (!paused) { elapsed++; runMatch(); }
                updateBoards();
            }
            case ENDED -> {
                updateBoards();
                if (--endTimer <= 0) cleanup(true);
            }
        }
    }

    private void begin() {
        plugin.votes().applyMode();
        String name = "hg_" + arena.name.toLowerCase() + "_" + (System.currentTimeMillis() % 100000);
        try {
            world = WorldUtil.clone(arena.template, name);
        } catch (Exception e) {
            broadcast("&cCould not create the arena world: " + e.getMessage());
            plugin.getLogger().warning("Arena world failed: " + e.getMessage());
            state = State.WAITING;
            forced = false;
            world = null;
            return;
        }
        WorldBorder wb = world.getWorldBorder();
        wb.setCenter(cornucopia());
        wb.setSize(plugin.getConfig().getDouble("border.initial-size", 800));
        world.setGameRule(GameRule.NATURAL_REGENERATION, plugin.getConfig().getBoolean("natural-regen", true));
        world.setDifficulty(Difficulty.NORMAL);
        world.setTime(0);
        world.setStorm(false);
        wb.setWarningDistance(40);
        wb.setWarningTime(15);
        wb.setDamageAmount(1.0);
        wb.setDamageBuffer(2.0);

        alive.clear();
        for (UUID id : new ArrayList<>(players)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) players.remove(id);
            else alive.add(id);
        }
        assignTeams();
        nameTeams();
        List<double[]> sp = new ArrayList<>(arena.spawns);
        Collections.shuffle(sp, rnd);
        int i = 0;
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            prep(p, GameMode.SURVIVAL);
            p.teleport(arena.loc(world, sp.get(i++ % sp.size())));
            String cls = plugin.getConfig().getBoolean("classes-enabled", true) ? plugin.stats().playerClass(id) : null;
            if (cls != null) Kits.apply(p, cls, plugin.stats().classLevel(id, cls));
            plugin.extras().giveMatchItems(p, cls, plugin.stats().classLevel(id, cls == null ? "" : cls));
            plugin.stats().addGame(id);
        }
        filled.clear();
        kills.clear();
        damage.clear();
        streak.clear();
        campAt.clear();
        campSecs.clear();
        eliminated.clear();
        coinStart.clear();
        starters.clear();
        bounty = null;
        firstBlood = false;
        for (UUID id : alive) { starters.add(id); coinStart.put(id, plugin.stats().coins(id)); }
        elapsed = 0;
        plugin.mutations().roll(this);
        plugin.lucky().place(this);
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (world != null && active()) plugin.mutations().apply(this); }, 20L * 9);
        plugin.votes().clear();
        plugin.discord().send("\ud83c\udfae Match started on " + arena.name,
                "**Players:** " + alive.size() + (mutation != null ? "\n**Mutation:** " + mutation.replace('_', ' ') : ""), 0x2ECC71);
        state = State.FIGHT;
        forced = false;
        plugin.effects().cage(this);
        broadcast("&c&l" + Icons.g("diamond_sword") + " BRAWL! &7PvP ON for &e" + fmt(cfgInt("brawl-seconds", 90)));
        plugin.tags().applyAll();
    }

    private void assignTeams() {
        team.clear();
        boolean teams = plugin.getConfig().getBoolean("team-mode", true);
        int size = Math.max(1, cfgInt("team-size", 2));
        int next = 0;
        if (!teams) {
            for (UUID id : alive) team.put(id, next++);
            return;
        }
        Map<Integer, Integer> sizes = new HashMap<>();
        Set<UUID> placed = new HashSet<>();
        for (UUID id : alive) {
            if (placed.contains(id)) continue;
            Set<UUID> party = plugin.teams().partyOf(id);
            if (party.isEmpty()) continue;
            int t = next++;
            for (UUID m : party) {
                if (alive.contains(m) && placed.add(m)) {
                    team.put(m, t);
                    sizes.merge(t, 1, Integer::sum);
                }
            }
        }
        List<UUID> solos = new ArrayList<>();
        for (UUID id : alive) if (!placed.contains(id)) solos.add(id);
        Collections.shuffle(solos, rnd);
        boolean fill = plugin.getConfig().getBoolean("auto-fill-teams", true) && alive.size() >= size * 2;   // 2 testers must not be forced into one duo
        for (UUID id : solos) {
            Integer target = null;
            if (fill) {
                for (Map.Entry<Integer, Integer> e : sizes.entrySet()) {
                    if (e.getValue() < size) { target = e.getKey(); break; }
                }
            }
            if (target == null) target = next++;
            team.put(id, target);
            sizes.merge(target, 1, Integer::sum);
        }
        for (UUID id : alive) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            List<String> mates = new ArrayList<>();
            for (UUID o : alive) if (!o.equals(id) && team.get(o).equals(team.get(id))) mates.add(plugin.stats().name(o));
            Util.send(p, mates.isEmpty() ? "You are playing &esolo&7." : "Your team: &a" + String.join(", ", mates));
            if (!mates.isEmpty()) Util.send(p, "Tip: press &eF &7(empty off-hand) or &e/ping &7to mark a spot for your team.");
        }
    }

    private final Map<UUID, Location> campAt = new HashMap<>();
    private final Map<UUID, Integer> campSecs = new HashMap<>();

    /** Players who stand still too long start glowing so camping does not work. */
    private void antiCamp() {
        if (!plugin.getConfig().getBoolean("anti-camp.enabled", true) || state == State.DEATHMATCH || alive.size() < 2) return;
        int limit = cfgInt("anti-camp.seconds", 60), warn = cfgInt("anti-camp.warn", 45), glow = cfgInt("anti-camp.glow-seconds", 10);
        for (UUID id : alive) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            Location a = campAt.get(id), now = p.getLocation();
            if (a == null || a.getWorld() == null || !a.getWorld().equals(now.getWorld()) || a.distanceSquared(now) > 25) {
                campAt.put(id, now.clone()); campSecs.put(id, 0); continue;
            }
            int s = campSecs.merge(id, 1, Integer::sum);
            if (s == warn) p.sendActionBar(Util.comp("&c&l\u26a0 &eMove! You will glow in &c" + (limit - warn) + "s"));
            if (s >= limit) {
                p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.GLOWING, glow * 20, 0, false, false));
                p.sendActionBar(Util.comp("&c&lYou are glowing for camping!"));
                campSecs.put(id, Math.max(0, limit - glow));
            }
        }
    }

    private void runMatch() {
        antiCamp();
        if (state == State.FIGHT && elapsed >= cfgInt("brawl-seconds", 90)) {
            state = State.GRACE;
            broadcast("&a&l" + Icons.g("diamond_pickaxe") + " MINING PHASE &7PvP OFF. Deathmatch in &e" + fmt(Math.max(0, cfgInt("border.deathmatch-at", 1890) - elapsed)));
            plugin.effects().titleAll(this, "&a&l" + Icons.big("diamond_pickaxe") + " MINING " + Icons.big("diamond_pickaxe"), "&7PvP is OFF", org.bukkit.Sound.BLOCK_BEACON_ACTIVATE, 1.2f);
        }
        WorldBorder wb = world.getWorldBorder();
        for (Map<?, ?> m : plugin.getConfig().getMapList("border.stages")) {
            int at = ((Number) m.get("at")).intValue();
            if (elapsed == at) {
                double size = ((Number) m.get("size")).doubleValue();
                long dur = ((Number) m.get("duration")).longValue();
                wb.setSize(size, dur);
                broadcast("&6The border is shrinking to &f" + (int) size + " &6blocks!");
                plugin.effects().borderShrink(this, (int) size);
            }
        }
        int dm = cfgInt("border.deathmatch-at", 1890);
        if (state != State.DEATHMATCH && dm > 0 && elapsed >= dm) {
            state = State.DEATHMATCH;
            wb.setSize(plugin.getConfig().getDouble("border.deathmatch-size", 20), cfgInt("border.deathmatch-duration", 90));
            broadcast("&4&lDEATHMATCH! &cThe border closes in. Last one standing wins!");
            plugin.effects().deathmatch(this);
        }
        int drop = cfgInt("events.supply-drop-every", 0);
        if (drop > 0 && elapsed > 0 && elapsed % drop == 0) supplyDrop();
        int refill = cfgInt("events.chest-refill-every", 0);
        if (refill > 0 && elapsed > 0 && elapsed % refill == 0) {
            refillChests();
            broadcast("&eChests have been refilled!" + (plugin.getConfig().getBoolean("events.refill-spawn", false) ? "" : " &7(not the spawn chests)"));
        }
        int feast = cfgInt("events.feast-at", 0);
        if (feast > 0 && elapsed == feast) feast();
        plugin.events().tick(this, elapsed);
    }

    private void supplyDrop() {
        WorldBorder wb = world.getWorldBorder();
        double half = wb.getSize() / 2.0 * 0.8;
        Location c = wb.getCenter();
        int x = (int) (c.getX() + (rnd.nextDouble() * 2 - 1) * half);
        int z = (int) (c.getZ() + (rnd.nextDouble() * 2 - 1) * half);
        int y = world.getHighestBlockYAt(x, z) + 1;
        placeLootChest(x, y, z, "drop");
        world.strikeLightningEffect(new Location(world, x, y, z));
        plugin.effects().supplyDrop(this, new Location(world, x, y, z));
        broadcast("&6&lSupply drop landed at &f" + x + ", " + y + ", " + z);
    }

    /** Makes chests lootable again. Chests near the spawn/cornucopia are skipped unless events.refill-spawn is true, so nobody can camp there. */
    public void refillChests() {
        if (plugin.getConfig().getBoolean("events.refill-spawn", false) || world == null) { filled.clear(); return; }
        Location c = cornucopia();
        double r = plugin.getConfig().getDouble("events.spawn-radius", 30);
        filled.removeIf(k -> {
            try {
                String[] p = k.split(",");
                double dx = Integer.parseInt(p[0]) - c.getX(), dz = Integer.parseInt(p[2]) - c.getZ();
                return Math.sqrt(dx * dx + dz * dz) > r;
            } catch (Exception e) { return true; }
        });
    }

    private void feast() {
        Location c = cornucopia();
        int[][] off = {{4, 0}, {-4, 0}, {0, 4}, {0, -4}};
        for (int[] o : off) {
            int x = c.getBlockX() + o[0], z = c.getBlockZ() + o[1];
            placeLootChest(x, world.getHighestBlockYAt(x, z) + 1, z, "drop");
        }
        broadcast("&d&lThe FEAST has appeared around the cornucopia! &7Loot is waiting.");
    }

    private void placeLootChest(int x, int y, int z, String tier) {
        Block b = world.getBlockAt(x, y, z);
        b.setType(Material.CHEST);
        filled.add(key(b));
        if (b.getState() instanceof Chest ch) plugin.loot().fill(ch.getInventory(), tier);
    }

    // ---------- deaths and winning ----------
    public void handleDeath(Player victim, Player killer) {
        lastWeapon = plugin.social().weapon(killer);
        double khp = killer != null ? killer.getHealth() : 0;
        String msg = plugin.social().killMessage(victim, killer, lastWeapon);
        dropInventory(victim);
        victim.setHealth(20.0);
        lastKillerHp = khp;
        eliminate(victim, killer, msg);
    }

    private void dropInventory(Player p) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack it : p.getInventory().getContents()) {
            if (it != null && it.getType() != Material.AIR && !plugin.extras().isMatchItem(it)) items.add(it);
        }
        for (ItemStack it : p.getInventory().getArmorContents()) {
            if (it != null && it.getType() != Material.AIR) items.add(it);
        }
        p.getInventory().clear();
        p.getInventory().setArmorContents(new ItemStack[4]);
        if (items.isEmpty()) return;
        Location l = p.getLocation();
        Block b = l.getBlock();
        for (int i = 0; i < 4 && !(b.getType().isAir() || b.isReplaceable()); i++) b = b.getRelative(0, 1, 0);
        if (!(b.getType().isAir() || b.isReplaceable())) {
            for (ItemStack it : items) l.getWorld().dropItemNaturally(l, it);
            return;
        }
        b.setType(Material.CHEST);
        if (b.getState() instanceof Chest ch) {
            ch.customName(Util.comp("&c" + p.getName() + "&7's crate"));
            ch.update();
            Chest live = (Chest) b.getState();
            List<ItemStack> over = new ArrayList<>();
            for (ItemStack it : items) over.addAll(live.getInventory().addItem(it).values());
            for (ItemStack it : over) l.getWorld().dropItemNaturally(l, it);
            filled.add(key(b));
            plugin.effects().crateBeam(b.getLocation());
        }
    }

    private void eliminate(Player victim, Player killer, String msg) {
        alive.remove(victim.getUniqueId());
        eliminated.add(victim.getUniqueId());
        deathSpot.put(victim.getUniqueId(), victim.getLocation().clone());
        plugin.stats().addDeath(victim.getUniqueId());
        if (killer != null && !killer.equals(victim)) {
            kills.merge(killer.getUniqueId(), 1, Integer::sum);
            plugin.stats().addKill(killer.getUniqueId());
            plugin.stats().addCoins(killer.getUniqueId(), cfgInt("rewards.coins-per-kill", 10));
            plugin.progress().quest(killer.getUniqueId(), "kills", 1);
            plugin.abilities().onKill(killer, kills.get(killer.getUniqueId()));
            plugin.achievements().check(killer.getUniqueId());
            if (!firstBlood) {
                firstBlood = true;
                int fb = cfgInt("rewards.first-blood-coins", 25);
                plugin.stats().addCoins(killer.getUniqueId(), fb);
                plugin.effects().titleAll(this, "&c&l" + Icons.big("bone") + " FIRST BLOOD " + Icons.big("bone"), "&e" + killer.getName() + " &7+" + fb + " coins", org.bukkit.Sound.ENTITY_WITHER_SPAWN, 1.5f);
            }
        }
        plugin.bounties().onKill(this, killer, victim);
        plugin.social().onElimination(this, victim, killer, lastWeapon);
        plugin.social().deathCard(victim, this, killer, lastWeapon, lastKillerHp, alive.size() + 1);
        lastWeapon = "";
        plugin.effects().kill(victim, killer);
        victim.setGameMode(GameMode.SPECTATOR);
        plugin.effects().killcam(victim, killer, this);
        broadcast(msg + " &8(" + alive.size() + " left)");
        int left = alive.size();
        if (active() && (left == 10 || left == 5 || left == 3) && !state.equals(State.ENDED)) {
            broadcast("&6&l" + Icons.g("star") + " &e" + left + " players left!");
            for (UUID u : players) { Player t = Bukkit.getPlayer(u); if (t != null) t.playSound(t.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 0.8f); }
        }
        checkWin();
    }

    private void checkWin() {
        if (!active()) return;
        Set<Integer> teams = new HashSet<>();
        for (UUID id : alive) teams.add(team.getOrDefault(id, -1));
        if (teams.size() <= 1) end(teams.isEmpty() ? null : teams.iterator().next());
    }

    private String lastWinners = "";

    private void end(Integer winTeam) {
        state = State.ENDED;
        endTimer = 10;
        List<String> names = new ArrayList<>();
        List<UUID> winners = new ArrayList<>();
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            boolean won = winTeam != null && winTeam.equals(team.get(id));
            plugin.stats().addCoins(id, cfgInt("rewards.coins-participation", 5));
            if (won) {
                plugin.stats().addWin(id);
                winners.add(id);
                plugin.stats().addCoins(id, cfgInt("rewards.coins-win", 100));
                if (p != null) names.add(p.getName());
            }
        }
        plugin.stats().save();
        plugin.bounties().clear(this);
        plugin.bets().settle(this, winners);
        plugin.progress().finish(this, winners);
        plugin.effects().win(this, winners);
        lastWinners = String.join(", ", names);
        broadcast("&6&l" + (names.isEmpty() ? "Nobody won this match." : "WINNER: &e" + String.join(", ", names)));
        broadcast("&7Returning to the lobby in 10 seconds...");
        if (plugin.getConfig().getBoolean("vote.auto-open", true)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (state != State.ENDED) return;
                for (UUID id : players) { Player vp = Bukkit.getPlayer(id); if (vp != null) plugin.menus().openVote(vp); }
            }, 80L);
        }
    }

    private void cleanup(boolean requeue) {
        plugin.bets().clear(this);
        World old = world;
        plugin.effects().clearBars(this);
        for (UUID id : new ArrayList<>(players)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                prep(p, GameMode.ADVENTURE);
                p.teleport(plugin.lobby());
                plugin.menus().giveLobbyItems(p, false);
                p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            }
        }
        players.clear();
        alive.clear();
        team.clear();
        kills.clear();
        filled.clear();
        lucky.clear();
        starters.clear();
        eliminated.clear();
        damage.clear();
        streak.clear();
        bounty = null;
        mutation = null;
        boards.clear();
        world = null;
        state = State.WAITING;
        forced = false;
        WorldUtil.delete(old);
        if (requeue) plugin.autoJoinAll();
    }

    public void forceStop() {
        task.cancel();
        if (world != null || !players.isEmpty()) cleanup(false);
    }

    // ---------- scoreboard ----------
    public void broadcast(String m) {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.sendMessage(Util.c("&c[HG] &7" + m));
        }
    }

    private String fmt(int s) { return Util.fmt(s); }

    private static final String DIV = "&8&m                    ";

    private static String bar(double frac, int n) {
        int on = (int) Math.round(Math.max(0, Math.min(1, frac)) * n);
        StringBuilder sb = new StringBuilder();
        sb.append("&a");
        for (int i = 0; i < n; i++) { if (i == on) sb.append("&8"); sb.append("\u2588"); }
        return sb.toString();
    }

    private String row(String icon, String label, String value) { return " &f" + Icons.g(icon) + " &7" + label + " " + value; }

    private void updateBoards() {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            List<String> l = new ArrayList<>();
            Progress pr = plugin.progress();
            int lvl = pr.level(id);
            int xp = plugin.stats().get(id, "xp");
            int lo = pr.xpForLevel(lvl), hi = pr.xpForLevel(lvl + 1);
            String team = plugin.getConfig().getBoolean("team-mode", true) ? "Teams of " + cfgInt("team-size", 2) : "Solo";
            l.add(DIV);
            switch (state) {
                case WAITING, STARTING -> {
                    int min = cfgInt("min-players", 2);
                    l.add("&e&l" + Icons.g("compass") + " LOBBY");
                    l.add(row("name_tag", "Players", "&a" + players.size() + "&8/&f" + cfgInt("max-players", 24)));
                    if (state == State.STARTING) {
                        String c = countdown <= 5 ? "&c" : countdown <= 10 ? "&e" : "&a";
                        l.add(row("clock", "Starting in", c + "&l" + countdown + "s"));
                    } else {
                        l.add(row("clock", "Status", "&eNeed " + Math.max(0, min - players.size()) + " more"));
                    }
                    l.add(row("diamond_sword", "Mode", "&f" + team));
                    l.add("&r");
                    l.add("&6&l" + Icons.g("nether_star") + " YOUR PROFILE");
                    l.add(row("experience_bottle", "Level", "&e" + lvl + " &8(" + pr.tierTag(id) + "&8)"));
                    l.add(" " + bar(hi > lo ? (xp - lo) / (double) (hi - lo) : 1, 10));
                    l.add(row("diamond", "Rating", "&b" + pr.elo(id)));
                    l.add(row("gold_ingot", "Wins", "&a" + plugin.stats().get(id, "wins") + " &8\u2502 &7Kills &c" + plugin.stats().get(id, "kills")));
                    int ws = plugin.stats().get(id, "winstreak");
                    if (ws >= 2) l.add(row("blaze_powder", "Win streak", "&6" + ws));
                }
                case ENDED -> {
                    l.add("&6&l" + Icons.g("nether_star") + " MATCH OVER");
                    l.add(row("gold_ingot", "Winner", "&e" + (lastWinners.isEmpty() ? "nobody" : lastWinners)));
                    l.add("&r");
                    l.add("&e&l" + Icons.g("diamond_sword") + " YOUR MATCH");
                    l.add(row("iron_sword", "Kills", "&c" + kills.getOrDefault(id, 0)));
                    l.add(row("clock", "Time", "&b" + fmt(elapsed)));
                    l.add(row("experience_bottle", "Level", "&e" + lvl + " &8(" + pr.tierTag(id) + "&8)"));
                    l.add(" " + bar(hi > lo ? (xp - lo) / (double) (hi - lo) : 1, 10));
                    l.add(row("diamond", "Rating", "&b" + pr.elo(id)));
                    l.add(row("clock", "Next match", "&a" + Math.max(0, endTimer) + "s"));
                }
                default -> {
                    int brawl = cfgInt("brawl-seconds", 90);
                    int dmAt = cfgInt("border.deathmatch-at", 1890);
                    if (state == State.FIGHT) {
                        l.add("&c&l" + Icons.g("diamond_sword") + " BRAWL &8| &cPvP ON");
                        l.add(row("clock", "Mining in", "&e" + fmt(Math.max(0, brawl - elapsed))));
                    } else if (state == State.GRACE) {
                        l.add("&a&l" + Icons.g("diamond_pickaxe") + " MINING &8| &aPvP OFF");
                        l.add(row("fire_charge", "Deathmatch", "&c" + fmt(Math.max(0, dmAt - elapsed))));
                    } else if (state == State.DEATHMATCH) {
                        l.add("&4&l" + Icons.g("fire_charge") + " DEATHMATCH");
                        l.add(row("ender_eye", "Border", "&c" + (world != null ? (int) world.getWorldBorder().getSize() : 0)));
                    } else {
                        l.add("&c&l" + Icons.g("diamond_sword") + " FIGHT");
                    }
                    l.add("&r");
                    java.util.Set<Integer> aliveTeams = new java.util.HashSet<>();
                    for (UUID a : alive) { Integer t = this.team.get(a); aliveTeams.add(t == null ? a.hashCode() : t); }
                    l.add("&f&l" + Icons.g("golden_apple") + " MATCH");
                    l.add(row("golden_apple", "Alive", "&a" + alive.size() + " &8(&7" + aliveTeams.size() + " teams&8)"));
                    int tier = plugin.abilities().tier(p);
                    l.add(row("iron_sword", "Kills", "&c" + kills.getOrDefault(id, 0) + (tier > 1 ? " &6" + (tier == 3 ? Icons.g("star") + Icons.g("star") + Icons.g("star") : Icons.g("star") + Icons.g("star")) : "")));
                    l.add(row("clock", "Time", "&b" + fmt(elapsed)));
                    for (UUID m : alive) {
                        Player mate = Bukkit.getPlayer(m);
                        if (mate != null && !mate.equals(p) && sameTeam(p, mate)) l.add(" &f" + Icons.g("apple") + " &f" + mate.getName() + " &c" + TagManager.hearts(mate) + " " + Icons.g("heart"));
                    }
                    l.add("&r");
                    l.add("&d&l" + Icons.g("ender_eye") + " WORLD");
                    if (world != null && state != State.DEATHMATCH) l.add(row("ender_eye", "Border", "&6" + (int) world.getWorldBorder().getSize()));
                    if (state != State.DEATHMATCH) {
                        int nextAt = -1; int nextSize = 0;
                        for (Map<?, ?> m : plugin.getConfig().getMapList("border.stages")) {
                            int at = ((Number) m.get("at")).intValue();
                            if (at > elapsed && (nextAt < 0 || at < nextAt)) { nextAt = at; nextSize = ((Number) m.get("size")).intValue(); }
                        }
                        if (nextAt >= 0) l.add(row("arrow", "Shrink", "&6" + nextSize + " &7in &e" + fmt(nextAt - elapsed)));
                        if (plugin.getConfig().getBoolean("events.random.enabled", true)) {
                            int first = plugin.getConfig().getInt("events.random.first-at", 300);
                            int every = Math.max(30, plugin.getConfig().getInt("events.random.every", 240));
                            int in = elapsed < first ? first - elapsed : every - ((elapsed - first) % every);
                            l.add(row("blaze_powder", "Event", "&d" + fmt(in)));
                        }
                        int drop = cfgInt("events.supply-drop-every", 0);
                        if (drop > 0) l.add(row("ender_pearl", "Supply drop", "&b" + fmt(drop - (elapsed % drop))));
                        int refill = cfgInt("events.chest-refill-every", 0);
                        if (refill > 0) l.add(row("golden_carrot", "Refill", "&e" + fmt(refill - (elapsed % refill))));
                    }
                    if (mutation != null) l.add(row("fermented_spider_eye", "Mutation", "&d" + mutation.replace('_', ' ')));
                    if (bounty != null) l.add(row("bow", "Bounty", "&c" + plugin.stats().name(bounty)));
                    long nowMs = System.currentTimeMillis();
                    boolean anyFeed = false;
                    for (Social.Feed f : feed) {
                        if (nowMs - f.at() > 15000) continue;
                        if (!anyFeed) { l.add("&r&r"); l.add("&c&l" + Icons.g("bone") + " KILL FEED"); anyFeed = true; }
                        l.add(" " + f.text());
                    }
                }
            }
            l.add("&r&r&r");
            l.add(" &f" + Icons.g("gold_nugget") + " &e" + plugin.stats().coins(id) + " &7coins");
            l.add("&e" + plugin.getConfig().getString("server-ip", "rumours.foflare.com"));
            board(p, l);
        }
    }

    /** Sidebar logo shine animation (frames come from the resource pack). */
    public void animateTitle(int frame) {
        if (boards.isEmpty() || !plugin.getConfig().getBoolean("ui.badges", true)) return;
        Component t = Util.comp("&f" + (char) (0xE700 + frame * 2) + " " + (char) (0xE701 + frame * 2));
        for (Scoreboard sb : boards.values()) {
            Objective o = sb.getObjective("hg");
            if (o != null) o.displayName(t);
        }
    }

    private void board(Player p, List<String> lines) {
        Scoreboard sb = boards.computeIfAbsent(p.getUniqueId(), k -> Bukkit.getScoreboardManager().getNewScoreboard());
        Objective o = sb.getObjective("hg");
        if (o == null) {
            o = sb.registerNewObjective("hg", Criteria.DUMMY,
                    plugin.getConfig().getBoolean("ui.badges", true) ? Util.comp("&f\ue510 \ue511")
                            : Component.text("RUMOUR HUNGER GAMES", NamedTextColor.RED, TextDecoration.BOLD));
            o.setDisplaySlot(DisplaySlot.SIDEBAR);
            o.numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat.blank());
        }
        for (String e : new ArrayList<>(sb.getEntries())) sb.resetScores(e);
        int n = lines.size();
        for (int i = 0; i < n; i++) o.getScore(Util.c(lines.get(i)) + "\u00a7" + Integer.toHexString(i)).setScore(n - i);
        List<Player> inGame = new ArrayList<>();
        for (UUID pid : players) {
            Player q = Bukkit.getPlayer(pid);
            if (q != null) inGame.add(q);
        }
        plugin.tags().nametags(sb, inGame);
        if (!p.getScoreboard().equals(sb)) p.setScoreboard(sb);
    }
}
