package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

public final class Util {
    private Util() {}
    public static String c(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    public static Component comp(String s) { return LegacyComponentSerializer.legacyAmpersand().deserialize(s); }
    public static void send(CommandSender s, String m) { s.sendMessage(c("&c[HG] &7" + m)); }
    public static String fmt(int s) { return String.format("%d:%02d", s / 60, s % 60); }
}
