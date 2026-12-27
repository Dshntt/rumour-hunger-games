package gg.rumours.hunger;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** Chat format with rank prefix and custom tag, plus team chat mode. */
public class ChatListener implements Listener {
    private final HungerPlugin plugin;

    public ChatListener(HungerPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        if (plugin.teams().chatOn(p.getUniqueId())) {
            e.setCancelled(true);
            String msg = PlainTextComponentSerializer.plainText().serialize(e.message());
            plugin.getServer().getScheduler().runTask(plugin, () -> plugin.teams().chat(p, msg));
            return;
        }
        Game cg = plugin.games().byPlayer(p.getUniqueId());
        String tt = cg != null && cg.active() ? cg.teamTag(p) : "";
        String head = "&8[&e" + plugin.progress().level(p.getUniqueId()) + "&8] " + tt + plugin.tags().full(p);
        e.renderer(ChatRenderer.viewerUnaware((source, name, message) ->
                Util.comp(head).append(Util.comp("&8 \u00bb &f")).append(message)));
    }
}
