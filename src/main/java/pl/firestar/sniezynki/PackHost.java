package pl.firestar.sniezynki;

import com.sun.net.httpserver.HttpServer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.InputStream;
import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.util.UUID;
import java.util.concurrent.Executors;

/** Udostepnia i wysyla paczke eventowa wbudowana w plugin (obok innych paczek gracza). */
public final class PackHost {
    private final FirestarSniezynki plugin;
    private final UUID packId = UUID.nameUUIDFromBytes("firestarevent-pack".getBytes());
    private HttpServer server;
    private String url = "";
    private byte[] sha1;

    public PackHost(FirestarSniezynki plugin) {
        this.plugin = plugin;
    }

    public String url() {
        return url;
    }

    public boolean ready() {
        return !url.isEmpty();
    }

    public void start() {
        String mode = plugin.ev().getString("resourcepack.mode", "SELFHOST").toUpperCase();
        try {
            if (mode.equals("URL")) {
                url = plugin.ev().getString("resourcepack.url", "");
                String hex = plugin.ev().getString("resourcepack.sha1", "");
                if (!hex.isEmpty()) sha1 = hex(hex);
            } else if (mode.equals("SELFHOST")) {
                byte[] data;
                try (InputStream in = plugin.getResource("event-pack.zip")) {
                    if (in == null) throw new IllegalStateException("brak event-pack.zip w jarze");
                    data = in.readAllBytes();
                }
                sha1 = MessageDigest.getInstance("SHA-1").digest(data);
                int port = plugin.ev().getInt("resourcepack.port", 8123);
                server = HttpServer.create(new InetSocketAddress(port), 0);
                server.createContext("/pack.zip", ex -> {
                    ex.getResponseHeaders().add("Content-Type", "application/zip");
                    ex.sendResponseHeaders(200, data.length);
                    try (var os = ex.getResponseBody()) {
                        os.write(data);
                    }
                });
                server.setExecutor(Executors.newFixedThreadPool(2));
                server.start();
                url = "http://" + plugin.ev().getString("resourcepack.host", "localhost") + ":" + port + "/pack.zip";
                plugin.getLogger().info("Paczka eventu dostepna pod: " + url);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Nie udalo sie uruchomic hostingu paczki: " + e.getMessage());
            url = "";
        }
    }

    public void stop() {
        if (server != null) server.stop(0);
    }

    private static byte[] hex(String s) {
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        return out;
    }

    public void send(Player p) {
        if (!ready()) return;
        String prompt = plugin.ev().getString("resourcepack.prompt", "");
        p.addResourcePack(packId, url, sha1, prompt.isEmpty() ? null : Text.plain(prompt),
                plugin.ev().getBoolean("resourcepack.force", false));
    }

    public void onJoin(Player p) {
        if (!plugin.ev().getString("resourcepack.send-on", "JOIN").equalsIgnoreCase("JOIN")) {
            if (plugin.event().inEventWorld(p)) Bukkit.getScheduler().runTaskLater(plugin, () -> send(p), 40L);
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> send(p), 40L);
    }

    public void onWorld(Player p) {
        if (plugin.ev().getString("resourcepack.send-on", "JOIN").equalsIgnoreCase("EVENT_WORLD")
                && plugin.event().inEventWorld(p)) send(p);
    }
}
