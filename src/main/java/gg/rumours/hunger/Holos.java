package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Floating leaderboards in the lobby. /hg holo add <kills|wins|elo|level|coins>, /hg holo clear. */
public class Holos {
    private static final String TAG = "hg_holo";
    private final HungerPlugin plugin;

    public Holos(HungerPlugin plugin) {
        this.plugin = plugin;
        new BukkitRunnable() { @Override public void run() { refresh(); } }.runTaskTimer(plugin, 100L, 1200L);
    }

    private List<String> saved() { return plugin.stats().rawList("holo.list"); }

    public void add(Location l, String field) {
        List<String> s = new ArrayList<>(saved());
        s.add(l.getWorld().getName() + "," + l.getX() + "," + l.getY() + "," + l.getZ() + "," + field);
        plugin.stats().rawSetList("holo.list", s);
        plugin.stats().save();
        refresh();
    }

    public void clear() {
        plugin.stats().rawSetList("holo.list", new ArrayList<>());
        plugin.stats().save();
        for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
    }

    public void refresh() {
        for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        for (String line : saved()) {
            try {
                String[] p = line.split(",");
                World w = Bukkit.getWorld(p[0]);
                if (w == null) continue;
                Location l = new Location(w, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
                String f = p[4];
                StringBuilder sb = new StringBuilder("&6&l\u2605 TOP " + f.toUpperCase() + " \u2605\n");
                int i = 1;
                for (Map.Entry<String, Integer> en : plugin.stats().top(f, 10)) sb.append("&7#").append(i++).append(" &f").append(en.getKey()).append(" &8- &e").append(en.getValue()).append("\n");
                if (i == 1) sb.append("&8No data yet");
                String text = sb.toString();
                w.spawn(l, TextDisplay.class, d -> {
                    d.text(Util.comp(text));
                    d.setBillboard(Display.Billboard.CENTER);
                    d.setSeeThrough(false);
                    d.setPersistent(false);
                    d.addScoreboardTag(TAG);
                });
            } catch (Exception ignored) { }
        }
    }
}
