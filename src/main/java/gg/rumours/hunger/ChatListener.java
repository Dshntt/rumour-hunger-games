package gg.rumours.hunger;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import java.util.UUID;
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
        String head = tt + plugin.tags().fullL(p);
        UUID cid = p.getUniqueId();
        StatsManager st = plugin.stats();
        int k = st.get(cid, "kills"), d = st.get(cid, "deaths"), gm = st.get(cid, "games"), w = st.get(cid, "wins");
        String card = "&6&l" + p.getName() + "\n&7Level &e" + plugin.progress().level(cid) + " &8\u2502 &7Rating &b" + plugin.progress().elo(cid) + " &8(" + plugin.progress().tierTag(cid) + "&8)"
                + "\n&7Wins &a" + w + " &8\u2502 &7Games &f" + gm + " &8\u2502 &7Win rate &e" + (gm == 0 ? 0 : Math.round(w * 100.0 / gm)) + "%"
                + "\n&7Kills &c" + k + " &8\u2502 &7K/D &f" + (d == 0 ? String.valueOf(k) : String.format("%.2f", k / (double) d))
                + "\n&8Click to message";
        Component headC = Util.comp(head)
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(Util.comp(card)))
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.suggestCommand("/msg " + p.getName() + " "));
        e.renderer(ChatRenderer.viewerUnaware((source, name, message) ->
                headC.append(Util.comp("&8 \u00bb &f")).append(message)));
    }
}
