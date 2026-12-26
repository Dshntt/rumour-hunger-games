package gg.rumours.hunger;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;

/** Small starter perks for the five classes. Higher class level = bigger perk. */
public final class Kits {
    public static final List<String> NAMES = List.of("miner", "warrior", "archer", "looter", "trapper");

    private Kits() {}

    public static void apply(Player p, String cls, int lvl) {
        if (cls == null) return;
        PlayerInventory inv = p.getInventory();
        switch (cls) {
            case "miner" -> {
                ItemStack pick = new ItemStack(Material.STONE_PICKAXE);
                if (lvl >= 2) pick.addUnsafeEnchantment(Enchantment.EFFICIENCY, Math.min(lvl - 1, 3));
                inv.addItem(pick);
                inv.addItem(new ItemStack(Material.TORCH, 8 + lvl * 4));
            }
            case "warrior" -> {
                inv.addItem(new ItemStack(Material.STONE_SWORD));
                if (lvl >= 2) inv.setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
                if (lvl >= 4) inv.setHelmet(new ItemStack(Material.LEATHER_HELMET));
            }
            case "archer" -> {
                inv.addItem(new ItemStack(Material.BOW));
                inv.addItem(new ItemStack(Material.ARROW, 8 + lvl * 4));
            }
            case "looter" -> {
                inv.addItem(new ItemStack(Material.COOKED_BEEF, 6 + lvl * 2));
                inv.addItem(new ItemStack(Material.GOLD_INGOT, lvl * 2));
            }
            case "trapper" -> {
                inv.addItem(new ItemStack(Material.COBWEB, 4 + lvl * 2));
                inv.addItem(new ItemStack(Material.FLINT_AND_STEEL));
                if (lvl >= 3) inv.addItem(new ItemStack(Material.LAVA_BUCKET));
            }
            default -> {}
        }
    }
}
