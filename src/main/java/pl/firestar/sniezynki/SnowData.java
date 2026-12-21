package pl.firestar.sniezynki;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Przechowywanie sniezynek graczy (data.yml). */
public final class SnowData {
    private final FirestarSniezynki plugin;
    private final File file;
    private final Map<UUID, Long> balance = new HashMap<>();
    private final Map<UUID, Long> mined = new HashMap<>();
    private final Map<UUID, Long> earned = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> upgrades = new HashMap<>();

    public SnowData(FirestarSniezynki plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection ps = y.getConfigurationSection("players");
        if (ps == null) return;
        for (String key : ps.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                ConfigurationSection s = ps.getConfigurationSection(key);
                if (s == null) continue;
                balance.put(id, s.getLong("balance", 0));
                mined.put(id, s.getLong("mined", 0));
                earned.put(id, s.getLong("earned", 0));
                ConfigurationSection us = s.getConfigurationSection("upgrades");
                if (us != null) {
                    Map<String, Integer> um = new HashMap<>();
                    for (String uk : us.getKeys(false)) um.put(uk, us.getInt(uk));
                    upgrades.put(id, um);
                }
                String n = s.getString("name");
                if (n != null) names.put(id, n);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save(boolean async) {
        YamlConfiguration y = new YamlConfiguration();
        Set<UUID> all = new HashSet<>(balance.keySet());
        all.addAll(mined.keySet());
        all.addAll(names.keySet());
        all.addAll(upgrades.keySet());
        for (UUID id : all) {
            String p = "players." + id + ".";
            y.set(p + "name", names.get(id));
            y.set(p + "balance", balance.getOrDefault(id, 0L));
            y.set(p + "mined", mined.getOrDefault(id, 0L));
            y.set(p + "earned", earned.getOrDefault(id, 0L));
            Map<String, Integer> um = upgrades.get(id);
            if (um != null) for (Map.Entry<String, Integer> ue : um.entrySet()) y.set(p + "upgrades." + ue.getKey(), ue.getValue());
        }
        final String out = y.saveToString();
        Runnable write = () -> {
            try {
                plugin.getDataFolder().mkdirs();
                Files.writeString(file.toPath(), out, StandardCharsets.UTF_8);
            } catch (IOException e) {
                plugin.getLogger().warning("Nie udalo sie zapisac data.yml: " + e.getMessage());
            }
        };
        if (async) Bukkit.getScheduler().runTaskAsynchronously(plugin, write);
        else write.run();
    }

    public long get(UUID id) {
        return balance.getOrDefault(id, 0L);
    }

    public long add(UUID id, long amount) {
        long now = get(id) + amount;
        balance.put(id, now);
        if (amount > 0) earned.merge(id, amount, Long::sum);
        return now;
    }

    public boolean take(UUID id, long amount) {
        long have = get(id);
        if (have < amount) return false;
        balance.put(id, have - amount);
        return true;
    }

    public void set(UUID id, long amount) {
        balance.put(id, Math.max(0, amount));
    }

    public void reset(UUID id) {
        balance.remove(id);
        mined.remove(id);
        earned.remove(id);
        upgrades.remove(id);
    }

    public int upgrade(UUID id, String key) {
        Map<String, Integer> m = upgrades.get(id);
        return m == null ? 0 : m.getOrDefault(key, 0);
    }

    public void setUpgrade(UUID id, String key, int level) {
        upgrades.computeIfAbsent(id, k -> new HashMap<>()).put(key, Math.max(0, level));
    }

    public long mined(UUID id) {
        return mined.getOrDefault(id, 0L);
    }

    public long addMined(UUID id) {
        return mined.merge(id, 1L, Long::sum);
    }

    public void setName(UUID id, String name) {
        names.put(id, name);
    }

    public String name(UUID id) {
        String n = names.get(id);
        if (n != null) return n;
        String off = Bukkit.getOfflinePlayer(id).getName();
        return off != null ? off : "?";
    }

    public List<Map.Entry<UUID, Long>> top(int n) {
        List<Map.Entry<UUID, Long>> list = new ArrayList<>();
        for (Map.Entry<UUID, Long> e : balance.entrySet()) {
            if (e.getValue() > 0) list.add(e);
        }
        list.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        return list.size() > n ? new ArrayList<>(list.subList(0, n)) : list;
    }
}
