package gg.rumours.hunger;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Posts match events to a Discord webhook (config: discord.webhook-url). */
public class Discord {
    private final HungerPlugin plugin;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public Discord(HungerPlugin plugin) { this.plugin = plugin; }

    static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> { }
                case '\t' -> b.append(' ');
                default -> { if (c < 32) b.append(' '); else b.append(c); }
            }
        }
        return b.toString();
    }

    public void send(String title, String description, int color) {
        String url = plugin.getConfig().getString("discord.webhook-url", "");
        if (url == null || url.isBlank() || !plugin.getConfig().getBoolean("discord.enabled", true)) return;
        String json = "{\"username\":\"" + esc(plugin.getConfig().getString("discord.username", "Rumour Hunger Games")) + "\","
                + "\"embeds\":[{\"title\":\"" + esc(title) + "\",\"description\":\"" + esc(description) + "\",\"color\":" + color
                + ",\"footer\":{\"text\":\"RUMOUR HUNGER GAMES\"}}]}";
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json)).build();
            client.sendAsync(req, HttpResponse.BodyHandlers.discarding()).exceptionally(t -> null);
        } catch (Exception ex) {
            plugin.getLogger().warning("Discord webhook failed: " + ex.getMessage());
        }
    }
}
