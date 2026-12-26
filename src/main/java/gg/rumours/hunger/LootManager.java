package gg.rumours.hunger;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class LootManager {
    private record Entry(Material m, int min, int max, int w) {}

    private final HungerPlugin plugin;
    private final Map<String, List<Entry>> tiers = new HashMap<>();
    private final Random rnd = new Random();

    public LootManager(HungerPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        tiers.clear();
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("loot-tiers");
        if (s == null) return;
        for (String tier : s.getKeys(false)) {
            List<Entry> list = new ArrayList<>();
            for (String line : s.getStringList(tier)) {
                String[] p = line.split(":");
                Material m = Material.matchMaterial(p[0]);
                if (m == null || p.length < 4) {
                    plugin.getLogger().warning("Bad loot line in tier " + tier + ": " + line);
                    continue;
                }
                list.add(new Entry(m, Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])));
            }
            tiers.put(tier, list);
        }
    }

    public boolean has(String tier) { List<Entry> l = tiers.get(tier); return l != null && !l.isEmpty(); }

    public void fill(Inventory inv, String tier) {
        List<Entry> list = tiers.get(tier);
        if (list == null || list.isEmpty()) return;
        inv.clear();
        int min = plugin.getConfig().getInt("chest-items.min", 3);
        int max = Math.max(min, plugin.getConfig().getInt("chest-items.max", 6));
        int n = min + rnd.nextInt(max - min + 1);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) slots.add(i);
        Collections.shuffle(slots, rnd);
        int total = 0;
        for (Entry e : list) total += e.w();
        for (int i = 0; i < n && i < slots.size(); i++) {
            int r = rnd.nextInt(total);
            for (Entry e : list) {
                r -= e.w();
                if (r < 0) {
                    int amt = e.min() + rnd.nextInt(Math.max(1, e.max() - e.min() + 1));
                    inv.setItem(slots.get(i), new ItemStack(e.m(), Math.min(amt, e.m().getMaxStackSize())));
                    break;
                }
            }
        }
    }
}
