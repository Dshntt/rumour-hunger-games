package gg.rumours.hunger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tiny JSON API for the website leaderboard.
 * GET /api/leaderboard?stat=kills|wins|games|coins|elo|level   GET /api/status
 * Data is snapshotted on the main thread, so the HTTP thread never touches live stats.
 */
public class WebApi {
    private final HungerPlugin plugin;
    private HttpServer server;
    private final Map<String, String> snap = new ConcurrentHashMap<>();
    private static final List<String> STATS = List.of("kills", "wins", "games", "coins", "elo", "level");

    public WebApi(HungerPlugin plugin) { this.plugin = plugin; }

    public void start() {
        int port = plugin.getConfig().getInt("web.port", 8765);
        try {
            server = HttpServer.create(new InetSocketAddress(port), 0);
            server.createContext("/api/leaderboard", ex -> {
                String q = ex.getRequestURI().getQuery();
                String stat = "kills";
                if (q != null) for (String kv : q.split("&")) if (kv.startsWith("stat=")) stat = kv.substring(5).toLowerCase();
                String body = snap.get("lb_" + stat);
                reply(ex, body == null ? "{\"error\":\"unknown stat\"}" : body, body == null ? 400 : 200);
            });
            server.createContext("/api/status", ex -> reply(ex, snap.getOrDefault("status", "{}"), 200));
            server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(2));
            server.start();
            refresh();
            plugin.getServer().getScheduler().runTaskTimer(plugin, this::refresh, 600L, 600L);
            plugin.getLogger().info("Web API listening on port " + port);
        } catch (IOException e) {
            plugin.getLogger().warning("Web API could not start: " + e.getMessage());
        }
    }

    public void stop() { if (server != null) server.stop(0); }

    private void reply(HttpExchange ex, String body, int code) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        ex.sendResponseHeaders(code, b.length);
        try (var os = ex.getResponseBody()) { os.write(b); }
    }

    /** Must be called on the main thread. */
    public void refresh() {
        int limit = plugin.getConfig().getInt("web.limit", 25);
        for (String stat : STATS) {
            StringBuilder sb = new StringBuilder("{\"stat\":\"" + stat + "\",\"updated\":" + System.currentTimeMillis() + ",\"players\":[");
            int i = 1;
            for (Map.Entry<String, Integer> e : plugin.stats().top(stat, limit)) {
                if (i > 1) sb.append(',');
                sb.append("{\"rank\":").append(i++).append(",\"name\":\"").append(Discord.esc(e.getKey())).append("\",\"value\":").append(e.getValue());
                if (stat.equals("elo")) sb.append(",\"tier\":\"").append(Progress.tierName(e.getValue())).append('"');
                sb.append('}');
            }
            snap.put("lb_" + stat, sb.append("]}").toString());
        }
        StringBuilder st = new StringBuilder("{\"online\":" + plugin.getServer().getOnlinePlayers().size() + ",\"matches\":[");
        boolean first = true;
        for (Game g : plugin.games().all()) {
            if (!first) st.append(',');
            first = false;
            st.append("{\"arena\":\"").append(Discord.esc(g.arena.name)).append("\",\"state\":\"").append(g.state)
                    .append("\",\"players\":").append(g.players.size()).append(",\"alive\":").append(g.alive.size())
                    .append(",\"mutation\":\"").append(g.mutation == null ? "" : g.mutation).append("\"}");
        }
        snap.put("status", st.append("]}").toString());
    }
}
