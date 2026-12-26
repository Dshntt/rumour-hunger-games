package gg.rumours.hunger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** After you die: clickable spectate and leave buttons in chat. */
public class Spectator {
    private final HungerPlugin plugin;

    public Spectator(HungerPlugin plugin) { this.plugin = plugin; }

    public void onDeath(Player victim, Game g) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!victim.isOnline() || !g.players.contains(victim.getUniqueId())) return;
            Component msg = Component.text("You were eliminated.  ", NamedTextColor.RED)
                    .append(Component.text("[SPECTATE PLAYERS]", NamedTextColor.GREEN, TextDecoration.BOLD)
                            .clickEvent(ClickEvent.runCommand("/hg spectate")))
                    .append(Component.text("  "))
                    .append(Component.text("[LEAVE TO LOBBY]", NamedTextColor.YELLOW, TextDecoration.BOLD)
                            .clickEvent(ClickEvent.runCommand("/hg again")));
            victim.sendMessage(msg);
        }, 30L);
    }
}
