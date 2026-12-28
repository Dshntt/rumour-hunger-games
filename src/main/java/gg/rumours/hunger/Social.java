package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Kill feed, assists, kill messages, emotes, daily reward, battle pass and the death card. */
public class Social implements Listener {
    public record Feed(String text, long at) {}

    private final HungerPlugin plugin;
    private final Map<UUID, Long> emoteCd = new HashMap<>();

    public Social(HungerPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGH)
    public void onQuitMsg(org.bukkit.event.player.PlayerQuitEvent e) {
        e.quitMessage(Util.comp("&8[&c-&8] " + plugin.tags().fullL(e.getPlayer()) + " &7left"));
    }

    // ---------- nametag health ----------
    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR)
    public void onHurt(org.bukkit.event.entity.EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p) Bukkit.getScheduler().runTask(plugin, () -> plugin.tags().syncHealth(p));
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR)
    public void onHeal(org.bukkit.event.entity.EntityRegainHealthEvent e) {
        if (e.getEntity() instanceof Player p) Bukkit.getScheduler().runTask(plugin, () -> plugin.tags().syncHealth(p));
    }

    // ---------- weapon / kill message ----------
    public String weapon(Player k) {
        if (k == null) return "";
        ItemStack it = k.getInventory().getItemInMainHand();
        if (it == null || it.getType().isAir()) return "fists";
        if (it.hasItemMeta() && it.getItemMeta().hasDisplayName())
            return PlainTextComponentSerializer.plainText().serialize(it.getItemMeta().displayName());
        StringBuilder sb = new StringBuilder();
        for (String w : it.getType().name().toLowerCase().split("_")) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }

    public String killMessage(Player victim, Player killer, String weapon) {
        if (killer == null || killer.equals(victim)) return "&c" + victim.getName() + " &7has died.";
        String sel = plugin.stats().selected(killer.getUniqueId(), "killmsg");
        String text = "&c%victim% &7was slain by &e%killer%";
        if (sel != null) {
            for (Map<?, ?> m : plugin.getConfig().getMapList("kill-messages")) {
                if (sel.equals(String.valueOf(m.get("id"))) && m.get("text") != null) text = String.valueOf(m.get("text"));
            }
        }
        String w = weapon == null || weapon.isEmpty() ? "" : " &8[&f" + weapon + "&8]";
        return text.replace("%victim%", victim.getName()).replace("%killer%", killer.getName()) + w;
    }

    // ---------- feed + assists ----------
    public void feed(Game g, String text) {
        g.feed.addLast(new Feed(text, System.currentTimeMillis()));
        while (g.feed.size() > 3) g.feed.removeFirst();
    }

    public void onElimination(Game g, Player victim, Player killer, String weapon) {
        String vn = victim.getName();
        String line = killer != null && !killer.equals(victim)
                ? "&e" + killer.getName() + " &8\u279c &c" + vn
                : "&c" + vn + " &7died";
        feed(g, line);
        Map<UUID, Long> hit = g.hits.remove(victim.getUniqueId());
        if (hit == null) return;
        long now = System.currentTimeMillis();
        int coins = plugin.getConfig().getInt("rewards.assist-coins", 5);
        int xp = plugin.getConfig().getInt("rewards.assist-xp", 10);
        long window = plugin.getConfig().getInt("rewards.assist-window", 15) * 1000L;
        for (Map.Entry<UUID, Long> e : hit.entrySet()) {
            UUID a = e.getKey();
            if (killer != null && a.equals(killer.getUniqueId())) continue;
            if (a.equals(victim.getUniqueId()) || now - e.getValue() > window) continue;
            if (!g.players.contains(a)) continue;
            plugin.stats().addCoins(a, coins);
            plugin.stats().inc(a, "assists", 1);
            plugin.progress().addXp(a, xp);
            plugin.achievements().check(a);
            Player ap = Bukkit.getPlayer(a);
            if (ap != null) {
                ap.sendActionBar(Util.comp("&b&lASSIST &7on &f" + vn + " &8- &6+" + coins + " coins &b+" + xp + " xp"));
                ap.playSound(ap.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.4f);
            }
        }
    }

    // ---------- death card ----------
    public void deathCard(Player victim, Game g, Player killer, String weapon, double killerHp, int place) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!victim.isOnline() || !g.players.contains(victim.getUniqueId())) return;
            UUID id = victim.getUniqueId();
            boolean pk = killer != null && !killer.equals(victim);
            victim.showTitle(Title.title(Util.comp("&c&l\u2620 YOU DIED"),
                    Util.comp(pk ? "&7Killed by &e" + killer.getName() + " &8(&c" + (int) Math.ceil(killerHp) + " " + Icons.g("heart") + "&8)" : "&7Better luck next time"),
                    Title.Times.times(java.time.Duration.ofMillis(200), java.time.Duration.ofSeconds(3), java.time.Duration.ofMillis(600))));
            victim.sendMessage(Util.comp("&8&m          &r &c&lELIMINATED &8&m          "));
            if (pk) victim.sendMessage(Util.comp(" &7Killed by &e" + killer.getName() + " &7with &f" + weapon + " &8(&c" + (int) Math.ceil(killerHp) + "\u2764 &7left&8)"));
            victim.sendMessage(Util.comp(" &7Placement: &e#" + place + "&7/" + g.starters.size() + "  &7Kills: &c" + g.kills.getOrDefault(id, 0)
                    + "  &7Damage: &6" + (int) (double) g.damage.getOrDefault(id, 0.0)));
            Component btn = Component.text(" ")
                    .append(Component.text("[SPECTATE]", NamedTextColor.GREEN, TextDecoration.BOLD).clickEvent(ClickEvent.runCommand("/hg spectate")))
                    .append(Component.text("  "))
                    .append(Component.text("[PLAY AGAIN]", NamedTextColor.YELLOW, TextDecoration.BOLD).clickEvent(ClickEvent.runCommand("/hg again")))
                    .append(Component.text("  "))
                    .append(Component.text("[MENU]", NamedTextColor.AQUA, TextDecoration.BOLD).clickEvent(ClickEvent.runCommand("/hg menu")));
            victim.sendMessage(btn);
        }, 25L);
    }

    // ---------- daily reward ----------
    @EventHandler(priority = org.bukkit.event.EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        e.joinMessage(Util.comp("&8[&a+&8] " + plugin.tags().fullL(p) + " &7joined"));
        plugin.friends().tellOnline(p);
        if (plugin.getConfig().getBoolean("welcome.enabled", true)) {
            String dc = plugin.getConfig().getString("discord-link", "discord.gg/qg9BGnj9dr");
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!p.isOnline()) return;
                p.showTitle(Title.title(Util.comp(plugin.getConfig().getString("welcome.title", "&c&lRUMOUR &6&lHUNGER GAMES")),
                        Util.comp(plugin.getConfig().getString("welcome.subtitle", "&7Welcome, &f%player%").replace("%player%", p.getName()))));
                for (String line : plugin.getConfig().getStringList("welcome.lines"))
                    p.sendMessage(Util.comp(line.replace("%player%", p.getName()).replace("%discord%", dc)));
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f);
            }, 30L);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) { daily(p, false); plugin.achievements().check(p.getUniqueId()); } }, 100L);
    }

    public boolean dailyReady(UUID id) { return !LocalDate.now().toString().equals(plugin.stats().getStr(id, "daily.date")); }

    public int dailyStreak(UUID id) {
        String last = plugin.stats().getStr(id, "daily.date");
        int s = plugin.stats().get(id, "daily.streak");
        if (last == null) return 0;
        if (LocalDate.now().toString().equals(last) || LocalDate.now().minusDays(1).toString().equals(last)) return s;
        return 0;
    }

    public int dailyReward(int day) {
        int max = plugin.getConfig().getInt("daily.max-days", 7);
        int c = plugin.getConfig().getInt("daily.base", 20) + plugin.getConfig().getInt("daily.per-day", 10) * (day - 1);
        if (day >= max) c += plugin.getConfig().getInt("daily.bonus", 100);
        return c;
    }

    public void daily(Player p, boolean manual) {
        UUID id = p.getUniqueId();
        StatsManager st = plugin.stats();
        if (!dailyReady(id)) {
            if (manual) Util.send(p, "Daily reward already claimed. Streak: &e" + st.get(id, "daily.streak") + " &7day(s). Come back tomorrow!");
            return;
        }
        int streak = dailyStreak(id) + 1;
        st.setInt(id, "daily.streak", streak);
        st.setStr(id, "daily.date", LocalDate.now().toString());
        int max = plugin.getConfig().getInt("daily.max-days", 7);
        int day = ((streak - 1) % max) + 1;
        int coins = dailyReward(day);
        st.addCoins(id, coins);
        p.showTitle(Title.title(Util.comp("&6&lDAILY REWARD"), Util.comp("&e+" + coins + " coins &7- day &f" + day + "&7/" + max + " streak")));
        p.sendMessage(Util.comp("&6&l" + Icons.g("star") + " DAILY REWARD &7+&6" + coins + " coins &8(streak " + streak + " days, day " + day + "/" + max + ")"));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        st.save();
    }

    // ---------- battle pass ----------
    public int bpTiers() { return plugin.getConfig().getInt("battlepass.tiers", 30); }
    public int bpPerTier() { return Math.max(10, plugin.getConfig().getInt("battlepass.xp-per-tier", 100)); }
    public int bpTier(UUID id) { return Math.min(bpTiers(), plugin.stats().get(id, "bpxp") / bpPerTier()); }
    public int bpCoins(int tier) { return plugin.getConfig().getInt("battlepass.coins-base", 40) + plugin.getConfig().getInt("battlepass.coins-per-tier", 10) * tier; }
    public String bpTag(int tier) { return plugin.getConfig().getString("battlepass.tag-rewards." + tier); }

    public void bpAdd(UUID id, int n) {
        int before = bpTier(id);
        plugin.stats().inc(id, "bpxp", n);
        int after = bpTier(id);
        for (int t = before + 1; t <= after; t++) {
            int coins = bpCoins(t);
            plugin.stats().addCoins(id, coins);
            String tag = bpTag(t);
            if (tag != null && !plugin.stats().ownedTags(id).contains(tag)) plugin.stats().addTag(id, tag);
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.sendMessage(Util.comp("&d&l" + Icons.g("star") + " BATTLE PASS &7tier &f" + t + " &7unlocked: &6+" + coins + " coins"
                        + (tag != null ? " &7+ tag &f" + plugin.tags().tagDisplay(tag) : "")));
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.3f);
            }
        }
    }

    // ---------- emotes ----------
    public void emote(Player p, String id) {
        Map<?, ?> found = null;
        for (Map<?, ?> m : plugin.getConfig().getMapList("emotes")) if (id.equalsIgnoreCase(String.valueOf(m.get("id")))) found = m;
        if (found == null) { Util.send(p, "Unknown emote. Open the Emotes menu."); return; }
        int price = found.get("price") instanceof Number n ? n.intValue() : 0;
        if (price > 0 && !plugin.stats().owned(p.getUniqueId(), "emote").contains(id.toLowerCase())) { Util.send(p, "You do not own this emote."); return; }
        long now = System.currentTimeMillis();
        if (now - emoteCd.getOrDefault(p.getUniqueId(), 0L) < 4000) { Util.send(p, "Slow down a bit."); return; }
        emoteCd.put(p.getUniqueId(), now);
        String text = String.valueOf(found.get("text"));
        String line = "&8[&dEmote&8] &f" + p.getName() + " &7" + text;
        for (Player o : p.getWorld().getPlayers()) {
            if (o.getLocation().distanceSquared(p.getLocation()) <= 60 * 60) o.sendMessage(Util.comp(line));
        }
        Particle part = Particle.HAPPY_VILLAGER;
        try { if (found.get("particle") != null) part = Particle.valueOf(String.valueOf(found.get("particle")).toUpperCase()); } catch (Exception ignored) { }
        try { p.getWorld().spawnParticle(part, p.getLocation().add(0, 2.3, 0), 12, 0.3, 0.2, 0.3, 0.02); } catch (Exception ignored) { }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.6f);
        String bubble = found.get("bubble") != null ? String.valueOf(found.get("bubble")) : String.valueOf(found.get("name"));
        bubble(p, bubble, id, part);
    }

    private static final Map<String, String> EMOTE_ICON = Map.of("gg", "emerald", "wave", "gold_nugget", "clap", "honeycomb", "rip", "bone",
            "rage", "blaze_powder", "love", "pink_dye", "dance", "music_disc_cat", "gold", "gold_ingot");

    /** Animated bubble: pops in, floats, spiral of particles, arm swings, then shrinks away. */
    private void bubble(Player p, String text, String id, Particle part) {
        try {
            String icon = Icons.big(EMOTE_ICON.getOrDefault(id.toLowerCase(), "nether_star"));
            String full = "&f" + icon + " " + text + " &f" + icon;
            org.bukkit.entity.TextDisplay td = p.getWorld().spawn(p.getLocation().add(0, 2.5, 0), org.bukkit.entity.TextDisplay.class, d -> {
                d.text(Util.comp(full));
                d.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
                d.setBackgroundColor(org.bukkit.Color.fromARGB(150, 0, 0, 0));
                d.setPersistent(false);
                d.setViewRange(0.6f);
                d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.AxisAngle4f(),
                        new org.joml.Vector3f(0.05f, 0.05f, 0.05f), new org.joml.AxisAngle4f()));
            });
            for (int i = 0; i < 4; i++) Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) p.swingMainHand(); }, i * 7L);
            org.bukkit.World w = p.getWorld();
            for (int k = 0; k < 28; k++) {
                double ang = k * Math.PI * 2 / 28;
                Location l = p.getLocation().add(Math.cos(ang) * 1.3, 0.2, Math.sin(ang) * 1.3);
                try { w.spawnParticle(part, l, 1, 0, 0.1, 0, 0.02); } catch (Exception ignored) { }
            }
            new org.bukkit.scheduler.BukkitRunnable() {
                int t = 0;
                @Override public void run() {
                    t++;
                    if (t > 78 || !p.isOnline() || !td.isValid()) { td.remove(); cancel(); return; }
                    float sc = t == 1 ? 1.7f : t == 9 ? 1.35f : t == 62 ? 0.01f : -1f;
                    int dur = t == 1 ? 7 : t == 9 ? 4 : 14;
                    if (sc > 0) {
                        td.setInterpolationDelay(0);
                        td.setInterpolationDuration(dur);
                        td.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.AxisAngle4f(),
                                new org.joml.Vector3f(sc, sc, sc), new org.joml.AxisAngle4f()));
                    }
                    td.teleport(p.getLocation().add(0, 2.5 + Math.min(t, 30) * 0.012 + Math.sin(t / 5.0) * 0.05, 0));
                    if (t <= 56) {
                        double ang = t * 0.55;
                        double h = (t % 24) / 12.0;
                        for (int s2 = 0; s2 < 2; s2++) {
                            double a2 = ang + s2 * Math.PI;
                            try { w.spawnParticle(part, p.getLocation().add(Math.cos(a2) * 0.9, h, Math.sin(a2) * 0.9), 1, 0, 0, 0, 0); } catch (Exception ignored) { }
                        }
                    }
                }
            }.runTaskTimer(plugin, 1L, 1L);
        } catch (Throwable ignored) { }
    }
}
