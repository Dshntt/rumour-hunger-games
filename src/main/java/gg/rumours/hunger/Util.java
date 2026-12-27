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
    private static final String BOXCH = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-";
    /** Name drawn as a coloured box with pack glyphs (colour comes from the text colour before it). */
    public static String boxName(String name) {
        StringBuilder sb = new StringBuilder();
        sb.append((char) 0xE431);
        int n = 0;
        for (char ch : name.toUpperCase().toCharArray()) {
            if (n++ >= 10) break;
            int i = BOXCH.indexOf(ch);
            sb.append(i >= 0 ? (char) (0xE400 + i) : (char) 0xE430);
        }
        sb.append((char) 0xE432);
        return sb.toString();
    }
    public static String fmt(int s) { return String.format("%d:%02d", s / 60, s % 60); }
}
