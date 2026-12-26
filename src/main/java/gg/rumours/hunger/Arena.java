package gg.rumours.hunger;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Arena {
    public final String name;
    public String template;
    public double[] cornucopia;
    public final List<double[]> spawns = new ArrayList<>();

    public Arena(String name, String template) {
        this.name = name;
        this.template = template;
    }

    public boolean ready() {
        return template != null && cornucopia != null && spawns.size() >= 2;
    }

    public Location loc(World w, double[] a) {
        return new Location(w, a[0], a[1], a[2], (float) a[3], (float) a[4]);
    }

    public static String enc(double[] a) {
        return String.format(Locale.ROOT, "%.2f,%.2f,%.2f,%.1f,%.1f", a[0], a[1], a[2], a[3], a[4]);
    }

    public static double[] dec(String s) {
        String[] p = s.split(",");
        double[] a = new double[5];
        for (int i = 0; i < 5 && i < p.length; i++) a[i] = Double.parseDouble(p[i].trim());
        return a;
    }

    public void save(ConfigurationSection s) {
        s.set("template", template);
        s.set("cornucopia", cornucopia == null ? null : enc(cornucopia));
        List<String> l = new ArrayList<>();
        for (double[] sp : spawns) l.add(enc(sp));
        s.set("spawns", l);
    }

    public static Arena load(String name, ConfigurationSection s) {
        Arena a = new Arena(name, s.getString("template"));
        String c = s.getString("cornucopia");
        if (c != null) a.cornucopia = dec(c);
        for (String sp : s.getStringList("spawns")) a.spawns.add(dec(sp));
        return a;
    }
}
