package pl.firestar.sniezynki;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;

/** Ustawienia zmieniane w locie z panelu admina (runtime.yml) - nie psuja komentarzy w config.yml. */
public final class Settings {
    private final FirestarSniezynki plugin;
    private final File file;
    private YamlConfiguration rt;

    public Settings(FirestarSniezynki plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "runtime.yml");
        load();
    }

    public void load() {
        rt = YamlConfiguration.loadConfiguration(file);
    }

    public void save() {
        try {
            plugin.getDataFolder().mkdirs();
            rt.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Nie udalo sie zapisac runtime.yml: " + e.getMessage());
        }
    }

    public void resetOverrides() {
        rt = new YamlConfiguration();
        save();
    }

    public double chance() {
        return rt.getDouble("chance", plugin.getConfig().getDouble("mining.chance", 4.0));
    }

    public void setChance(double v) {
        v = Math.max(0.0, Math.min(100.0, Math.round(v * 100.0) / 100.0));
        rt.set("chance", v);
        save();
    }

    public int min() {
        return rt.getInt("min", plugin.getConfig().getInt("mining.min", 1));
    }

    public int max() {
        return Math.max(min(), rt.getInt("max", plugin.getConfig().getInt("mining.max", 1)));
    }

    public void setMin(int v) {
        v = Math.max(1, v);
        rt.set("min", v);
        if (max() < v) rt.set("max", v);
        save();
    }

    public void setMax(int v) {
        v = Math.max(min(), v);
        rt.set("max", v);
        save();
    }

    public boolean eventActive() {
        return rt.getBoolean("event-active", plugin.ev().getBoolean("event.active", true));
    }

    public void setEventActive(boolean v) {
        rt.set("event-active", v);
        save();
    }

    public boolean enabled() {
        return rt.getBoolean("enabled", plugin.getConfig().getBoolean("mining.enabled", true));
    }

    public void setEnabled(boolean v) {
        rt.set("enabled", v);
        save();
    }
}
