package pl.firestar.sniezynki;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Szansa na sniezynke z kopania kamienia (wszystkie bloki z config.yml, takze deepslate). */
public final class MiningListener implements Listener {
    private final FirestarSniezynki plugin;
    private final Set<Material> blocks = EnumSet.noneOf(Material.class);
    private final Set<String> placed = new HashSet<>();

    public MiningListener(FirestarSniezynki plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        blocks.clear();
        for (String s : plugin.getConfig().getStringList("mining.blocks")) {
            Material m = Material.matchMaterial(s);
            if (m != null) blocks.add(m);
            else plugin.getLogger().warning("Nieznany blok w mining.blocks: " + s);
        }
        placed.clear();
    }

    private static String key(Block b) {
        return b.getWorld().getUID() + ":" + b.getX() + ":" + b.getY() + ":" + b.getZ();
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlace(BlockPlaceEvent e) {
        if (!plugin.getConfig().getBoolean("mining.anti-place-abuse", true)) return;
        Block b = e.getBlockPlaced();
        if (!blocks.contains(b.getType())) return;
        if (placed.size() > 200_000) placed.clear();
        placed.add(key(b));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (!blocks.contains(b.getType())) return;
        if (placed.remove(key(b))) return;
        if (!plugin.settings().enabled() || !plugin.event().active()) return;

        Player p = e.getPlayer();
        GameMode gm = p.getGameMode();
        if (gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR) return;

        FileConfiguration cfg = plugin.getConfig();
        List<String> worlds = cfg.getStringList("mining.worlds");
        if (!worlds.isEmpty() && !worlds.contains(b.getWorld().getName())) return;

        UUID id = p.getUniqueId();
        long mined = plugin.data().addMined(id);
        int turbo = plugin.turbo().multiplier(p);

        int every = cfg.getInt("mining.milestone.every", 0);
        if (every > 0 && mined % every == 0) {
            int bonus = cfg.getInt("mining.milestone.bonus", 25);
            plugin.data().add(id, bonus);
            plugin.msg(p, "mining-milestone", "%mined%", Text.num(mined), "%bonus%", bonus);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.4f);
        }

        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double chance = plugin.settings().chance() * (1 + plugin.upgrades().bonus(p, "mine-chance"));
        if (rnd.nextDouble() * 100.0 >= chance) return;

        int min = plugin.settings().min();
        int max = plugin.settings().max();
        int amount = min + (max > min ? rnd.nextInt(max - min + 1) : 0);
        boolean golden = rnd.nextDouble() * 100.0 < cfg.getDouble("mining.golden-chance", 1.0);
        if (golden) amount *= Math.max(1, cfg.getInt("mining.golden-multiplier", 5));
        FirestarSniezynki.Rank rank = plugin.rank(p);
        amount = (int) Math.max(1, Math.round(amount * (double) turbo * rank.mult()));

        plugin.data().add(id, amount);

        String suffix = turbo > 1 ? Text.rep(plugin.raw("mining-turbo-suffix"), "%mult%", turbo) : "";
        if (rank.mult() > 1) suffix += " &6(" + rank.label() + ")";
        String bar = Text.rep(plugin.raw(golden ? "mining-golden" : "mining-actionbar"),
                "%amount%", amount, "%turbo%", suffix);
        p.sendActionBar(Text.c(bar));

        var loc = b.getLocation().add(0.5, 0.5, 0.5);
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, golden ? 1.9f : 1.6f);
        b.getWorld().spawnParticle(Particle.SNOWFLAKE, loc, golden ? 30 : 10, 0.3, 0.3, 0.3, 0.02);
        if (golden) {
            b.getWorld().spawnParticle(Particle.END_ROD, loc, 20, 0.4, 0.4, 0.4, 0.05);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.8f);
        }
    }
}
