package pl.firestar.sniezynki;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public final class FirestarSniezynki extends JavaPlugin implements Listener {
    private Settings settings;
    private SnowData data;
    private Items items;
    private TurboManager turbo;
    private PresentManager presents;
    private MiningListener mining;
    private YamlConfiguration ev;
    private EventManager event;
    private Upgrades upgrades;
    private MobManager mobs;
    private ChestManager chests;
    private PackHost pack;
    private final Map<Integer, PresentTier> tiers = new TreeMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadEv();
        settings = new Settings(this);
        data = new SnowData(this);
        data.load();
        items = new Items(this);
        loadTiers();
        turbo = new TurboManager(this);
        presents = new PresentManager(this);
        event = new EventManager(this);
        upgrades = new Upgrades(this);
        mobs = new MobManager(this);
        chests = new ChestManager(this);
        pack = new PackHost(this);
        pack.start();
        mining = new MiningListener(this);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(this, this);
        pm.registerEvents(mining, this);
        pm.registerEvents(presents, this);
        pm.registerEvents(new GuiListener(), this);
        pm.registerEvents(mobs, this);
        pm.registerEvents(chests, this);

        Commands cmds = new Commands(this);
        for (String n : List.of("sniezki", "sniezkiadmin", "grinch", "elf", "ulepszenia")) {
            PluginCommand pc = getCommand(n);
            if (pc != null) {
                pc.setExecutor(cmds);
                pc.setTabCompleter(cmds);
            }
        }

        if (pm.getPlugin("PlaceholderAPI") != null) {
            new SniezynkiExpansion(this).register();
            getLogger().info("PlaceholderAPI wykryte - placeholdery %sniezynki_...% aktywne.");
        }

        getServer().getScheduler().runTaskTimer(this, () -> data.save(true), 20L * 60 * 5, 20L * 60 * 5);
        getLogger().info("FirestarSniezynki wlaczony. Prezentow: " + tiers.size());
    }

    @Override
    public void onDisable() {
        if (presents != null) presents.shutdown();
        if (mobs != null) mobs.shutdown();
        if (chests != null) chests.shutdown();
        if (pack != null) pack.stop();
        if (turbo != null) turbo.shutdown();
        if (data != null) data.save(false);
    }

    public void reloadAll() {
        reloadConfig();
        settings.load();
        loadTiers();
        mining.reload();
        loadEv();
        upgrades.load();
        mobs.reload();
        chests.reload();
    }

    private void loadEv() {
        File f = new File(getDataFolder(), "event.yml");
        if (!f.exists()) saveResource("event.yml", false);
        ev = YamlConfiguration.loadConfiguration(f);
    }

    private void loadTiers() {
        tiers.clear();
        ConfigurationSection ps = getConfig().getConfigurationSection("presents");
        if (ps == null) return;
        for (String key : ps.getKeys(false)) {
            try {
                int level = Integer.parseInt(key);
                ConfigurationSection s = ps.getConfigurationSection(key);
                if (s != null) tiers.put(level, PresentTier.load(level, s));
            } catch (NumberFormatException ex) {
                getLogger().warning("Zly klucz prezentu w configu: " + key);
            }
        }
        // nagrody edytowane w grze (/sa drop) maja pierwszenstwo przed configiem
        YamlConfiguration drops = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "drops.yml"));
        for (PresentTier t : new ArrayList<>(tiers.values())) {
            String path = "levels." + t.level;
            if (!drops.isList(path)) continue;
            List<PresentTier.Reward> list = new ArrayList<>();
            for (Map<?, ?> m : drops.getMapList(path)) list.add(PresentTier.Reward.from(m));
            if (!list.isEmpty()) tiers.put(t.level, t.withRewards(list));
        }
    }

    /** Zapisuje nagrody poziomu do drops.yml i od razu je stosuje. */
    public void saveRewards(int level, List<PresentTier.Reward> list) {
        File f = new File(getDataFolder(), "drops.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        List<Map<String, Object>> out = new ArrayList<>();
        for (PresentTier.Reward r : list) out.add(r.toMap());
        y.set("levels." + level, out);
        try {
            getDataFolder().mkdirs();
            y.save(f);
        } catch (IOException e) {
            getLogger().warning("Nie udalo sie zapisac drops.yml: " + e.getMessage());
        }
        PresentTier t = tiers.get(level);
        if (t != null) tiers.put(level, t.withRewards(list));
    }

    /** Usuwa nadpisanie z drops.yml - poziom wraca do wartosci z config.yml. */
    public void resetRewards(int level) {
        File f = new File(getDataFolder(), "drops.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        y.set("levels." + level, null);
        try {
            y.save(f);
        } catch (IOException e) {
            getLogger().warning("Nie udalo sie zapisac drops.yml: " + e.getMessage());
        }
        loadTiers();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        data.setName(e.getPlayer().getUniqueId(), e.getPlayer().getName());
        turbo.showTo(e.getPlayer());
        pack.onJoin(e.getPlayer());
    }

    @EventHandler
    public void onWorld(org.bukkit.event.player.PlayerChangedWorldEvent e) {
        pack.onWorld(e.getPlayer());
    }

    // ---- gettery ----
    public Settings settings() { return settings; }
    public SnowData data() { return data; }
    public Items items() { return items; }
    public TurboManager turbo() { return turbo; }
    public PresentManager presents() { return presents; }
    public PresentTier tier(int level) { return tiers.get(level); }
    public Collection<PresentTier> tiers() { return tiers.values(); }
    public int maxLevel() { return tiers.isEmpty() ? 0 : ((TreeMap<Integer, PresentTier>) tiers).lastKey(); }

    public YamlConfiguration ev() { return ev; }
    public EventManager event() { return event; }
    public Upgrades upgrades() { return upgrades; }
    public MobManager mobs() { return mobs; }
    public ChestManager chests() { return chests; }
    public PackHost pack() { return pack; }

    public record Rank(double mult, String label) {}

    /** Mnoznik z rangi (LuckPerms: uprawnienie group.<ranga>), wybierany najwiekszy. */
    public Rank rank(org.bukkit.entity.Player p) {
        double best = 1;
        String label = "";
        for (Map<?, ?> m : ev.getMapList("ranks")) {
            Object perm = m.get("permission");
            if (perm == null || !p.hasPermission(String.valueOf(perm))) continue;
            Object mo = m.get("multiplier");
            double mu = mo instanceof Number n ? n.doubleValue() : 1;
            if (mu > best) {
                best = mu;
                Object lb = m.get("label");
                label = lb == null ? String.valueOf(perm) : String.valueOf(lb);
            }
        }
        return new Rank(best, label);
    }

    public String evraw(String key) {
        return ev.getString("messages." + key, "&c[brak: " + key + "]");
    }

    public void evmsg(CommandSender s, String key, Object... kv) {
        s.sendMessage(Text.c(Text.rep(raw("prefix") + evraw(key), kv)));
    }

    public void evbroadcast(String key, Object... kv) {
        Bukkit.broadcast(Text.c(Text.rep(raw("prefix") + evraw(key), kv)));
    }

    // ---- wiadomosci ----
    public String raw(String key) {
        return getConfig().getString("messages." + key, "&c[brak: " + key + "]");
    }

    public void msg(CommandSender s, String key, Object... kv) {
        s.sendMessage(Text.c(Text.rep(raw("prefix") + raw(key), kv)));
    }

    public void sendTop(CommandSender s) {
        List<Map.Entry<UUID, Long>> top = data.top(10);
        s.sendMessage(Text.c(raw("top-header")));
        if (top.isEmpty()) {
            s.sendMessage(Text.c(raw("top-empty")));
            return;
        }
        int i = 1;
        for (Map.Entry<UUID, Long> en : top) {
            s.sendMessage(Text.c(Text.rep(raw("top-line"), "%pos%", i++,
                    "%player%", data.name(en.getKey()), "%balance%", Text.num(en.getValue()))));
        }
    }
}
