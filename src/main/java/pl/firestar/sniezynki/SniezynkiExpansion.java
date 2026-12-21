package pl.firestar.sniezynki;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Placeholdery PlaceholderAPI:
 * %sniezynki_balance%, %sniezynki_balance_formatted%, %sniezynki_mined%,
 * %sniezynki_turbo%, %sniezynki_top_1_name%, %sniezynki_top_1_value%
 */
public final class SniezynkiExpansion extends PlaceholderExpansion {
    private final FirestarSniezynki plugin;

    public SniezynkiExpansion(FirestarSniezynki plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "sniezynki";
    }

    @Override
    public String getAuthor() {
        return "FIRESTAR";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        params = params.toLowerCase();
        if (params.startsWith("top_")) {
            String[] parts = params.split("_");
            if (parts.length != 3) return "";
            try {
                int pos = Integer.parseInt(parts[1]);
                List<Map.Entry<UUID, Long>> top = plugin.data().top(Math.max(1, Math.min(pos, 50)));
                if (pos < 1 || pos > top.size()) return parts[2].equals("name") ? "-" : "0";
                Map.Entry<UUID, Long> en = top.get(pos - 1);
                return parts[2].equals("name") ? plugin.data().name(en.getKey()) : String.valueOf(en.getValue());
            } catch (NumberFormatException e) {
                return "";
            }
        }
        if (player == null) return "";
        UUID id = player.getUniqueId();
        switch (params) {
            case "balance":
                return String.valueOf(plugin.data().get(id));
            case "balance_formatted":
                return Text.num(plugin.data().get(id));
            case "mined":
                return String.valueOf(plugin.data().mined(id));
            case "turbo": {
                Player online = player.getPlayer();
                return Text.plain(plugin.turbo().describe(online));
            }
            default:
                return null;
        }
    }
}
