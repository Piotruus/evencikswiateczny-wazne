package pl.firestar.sniezynki;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ulepszenia za pierniki (dzialaja tylko na swiecie eventu). */
public final class Upgrades {
    public record Def(String id, String name, Material icon, int max, double baseCost, double mult,
                      double perLevel, List<String> desc) {
    }

    private final FirestarSniezynki plugin;
    private final Map<String, Def> defs = new LinkedHashMap<>();

    public Upgrades(FirestarSniezynki plugin) {
        this.plugin = plugin;
        load();
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 40L);
    }

    public void load() {
        defs.clear();
        ConfigurationSection s = plugin.ev().getConfigurationSection("upgrades");
        if (s == null) return;
        for (String id : s.getKeys(false)) {
            ConfigurationSection u = s.getConfigurationSection(id);
            if (u == null) continue;
            defs.put(id, new Def(id, u.getString("name", id), Items.mat(u.getString("icon"), Material.PAPER),
                    Math.max(1, u.getInt("max-level", 5)), u.getDouble("base-cost", 100),
                    u.getDouble("cost-multiplier", 1.5), u.getDouble("per-level", 0.1), u.getStringList("description")));
        }
    }

    public Collection<Def> all() {
        return defs.values();
    }

    public Def def(String id) {
        return defs.get(id);
    }

    public int level(UUID player, String id) {
        return plugin.data().upgrade(player, id);
    }

    /** Koszt przejscia z poziomu currentLevel na nastepny. */
    public long cost(Def d, int currentLevel) {
        return Math.max(1, Math.round(d.baseCost() * Math.pow(d.mult(), currentLevel)));
    }

    /** Bonus (np. 0.3 = +30%) - tylko na swiecie eventu. */
    public double bonus(Player p, String id) {
        Def d = defs.get(id);
        if (d == null || !plugin.event().inEventWorld(p)) return 0;
        return plugin.data().upgrade(p.getUniqueId(), id) * d.perLevel();
    }

    private void tick() {
        if (!defs.containsKey("speed")) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            int lv = plugin.data().upgrade(p.getUniqueId(), "speed");
            if (lv <= 0 || !plugin.event().inEventWorld(p)) continue;
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, Math.max(0, lv - 1), true, false, false));
        }
    }
}
