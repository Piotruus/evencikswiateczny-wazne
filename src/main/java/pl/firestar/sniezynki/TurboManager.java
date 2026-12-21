package pl.firestar.sniezynki;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** TURBO sniezynek: globalne (dla wszystkich) lub osobiste, x2 / x3 / x4. */
public final class TurboManager {
    private final FirestarSniezynki plugin;
    private final BukkitTask task;
    private final Map<UUID, long[]> personal = new HashMap<>(); // {mnoznik, koniec w ms}
    private int globalMult = 1;
    private long globalEnd = 0;
    private long globalTotal = 1;
    private BossBar bar;

    public TurboManager(FirestarSniezynki plugin) {
        this.plugin = plugin;
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void shutdown() {
        task.cancel();
        hideAll();
    }

    public boolean globalActive() {
        return globalMult > 1 && System.currentTimeMillis() < globalEnd;
    }

    public int multiplier(Player p) {
        int m = 1;
        if (globalActive()) m = globalMult;
        long[] a = personal.get(p.getUniqueId());
        if (a != null && a[1] > System.currentTimeMillis()) m = Math.max(m, (int) a[0]);
        return m;
    }

    /** Tekst do placeholderow / GUI. */
    public String describe(Player p) {
        int m = p == null ? (globalActive() ? globalMult : 1) : multiplier(p);
        if (m <= 1) return plugin.raw("turbo-none");
        return Text.rep(plugin.raw("turbo-active"), "%mult%", m);
    }

    public long remainingSeconds() {
        return globalActive() ? (globalEnd - System.currentTimeMillis()) / 1000 : 0;
    }

    public void startGlobal(int mult, long seconds) {
        hideAll();
        globalMult = mult;
        globalTotal = Math.max(1, seconds * 1000);
        globalEnd = System.currentTimeMillis() + globalTotal;
        bar = BossBar.bossBar(Text.c(title()), 1f, BossBar.Color.PURPLE, BossBar.Overlay.NOTCHED_10);
        for (Player p : Bukkit.getOnlinePlayers()) p.showBossBar(bar);
        Bukkit.broadcast(Text.c(Text.rep(plugin.raw("prefix") + plugin.raw("turbo-start"),
                "%mult%", mult, "%time%", Text.time(seconds))));
    }

    public void stopGlobal(boolean announce) {
        boolean was = globalMult > 1;
        globalMult = 1;
        globalEnd = 0;
        hideAll();
        if (was && announce) {
            Bukkit.broadcast(Text.c(plugin.raw("prefix") + plugin.raw("turbo-stop")));
        }
    }

    public void startPersonal(Player p, int mult, long seconds) {
        personal.put(p.getUniqueId(), new long[]{mult, System.currentTimeMillis() + seconds * 1000});
        plugin.msg(p, "turbo-personal", "%mult%", mult, "%time%", Text.time(seconds));
    }

    public void stopPersonal(UUID id) {
        personal.remove(id);
    }

    public void showTo(Player p) {
        if (bar != null && globalActive()) p.showBossBar(bar);
    }

    private void hideAll() {
        if (bar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bar);
            bar = null;
        }
    }

    private String title() {
        return Text.rep(plugin.raw("turbo-bossbar"), "%mult%", globalMult,
                "%time%", Text.time((globalEnd - System.currentTimeMillis()) / 1000));
    }

    private void tick() {
        long now = System.currentTimeMillis();
        if (globalMult > 1) {
            if (now >= globalEnd) {
                stopGlobal(true);
            } else if (bar != null) {
                bar.name(Text.c(title()));
                bar.progress(Math.max(0f, Math.min(1f, (float) (globalEnd - now) / (float) globalTotal)));
            }
        }
        personal.entrySet().removeIf(e -> e.getValue()[1] <= now);
    }
}
