package pl.firestar.sniezynki;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Mobki eventowe: "skorupa" (VILLAGER/COW/SNOW_GOLEM bez AI, niewidzialna) + model 3D jako ItemDisplay. */
public final class MobManager implements Listener {
    public static final class Def {
        public String id, name, model;
        public EntityType base;
        public double hp, hitScale;
        public float modelScale;
        public int dropMin, dropMax, respawn;
    }

    public static final class Point {
        public String type;
        public Location loc;
        public int max, respawn;
        long next;
    }

    private static final class Live {
        final LivingEntity mob;
        final ItemDisplay disp;
        final Def def;
        final Point point;

        Live(LivingEntity mob, ItemDisplay disp, Def def, Point point) {
            this.mob = mob;
            this.disp = disp;
            this.def = def;
            this.point = point;
        }
    }

    private final FirestarSniezynki plugin;
    private final File file;
    private final NamespacedKey key;
    private final Map<String, Def> defs = new LinkedHashMap<>();
    private final List<Point> points = new ArrayList<>();
    private final Map<UUID, Live> live = new HashMap<>();
    private int ticks = 0;

    public MobManager(FirestarSniezynki plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "mobs.yml");
        this.key = new NamespacedKey(plugin, "eventmob");
        reload();
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void reload() {
        defs.clear();
        ConfigurationSection s = plugin.ev().getConfigurationSection("mobs.types");
        if (s != null) {
            for (String id : s.getKeys(false)) {
                ConfigurationSection c = s.getConfigurationSection(id);
                if (c == null) continue;
                Def d = new Def();
                d.id = id;
                d.name = c.getString("name", id);
                d.base = type(c.getString("base", "ZOMBIE"));
                d.hp = c.getDouble("hp", 50);
                d.hitScale = c.getDouble("hitbox-scale", 1.0);
                d.modelScale = (float) c.getDouble("model-scale", 1.0);
                d.model = c.getString("item-model", "");
                d.dropMin = c.getInt("drop-min", 1);
                d.dropMax = Math.max(d.dropMin, c.getInt("drop-max", d.dropMin));
                d.respawn = c.getInt("respawn", 30);
                defs.put(id, d);
            }
        }
        points.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        for (Map<?, ?> m : y.getMapList("points")) {
            World w = Bukkit.getWorld(String.valueOf(m.get("world")));
            if (w == null) continue;
            Point p = new Point();
            p.type = String.valueOf(m.get("type"));
            p.loc = new Location(w, num(m.get("x")), num(m.get("y")), num(m.get("z")));
            p.max = (int) num(m.get("max"));
            p.respawn = (int) num(m.get("respawn"));
            points.add(p);
        }
    }

    private static double num(Object o) {
        return o instanceof Number n ? n.doubleValue() : 0;
    }

    private static EntityType type(String n) {
        try {
            return EntityType.valueOf(n.toUpperCase());
        } catch (Exception e) {
            if (n.equalsIgnoreCase("SNOW_GOLEM")) {
                try {
                    return EntityType.valueOf("SNOWMAN");
                } catch (Exception ignored) {
                }
            }
            return EntityType.ZOMBIE;
        }
    }

    public Map<String, Def> defs() {
        return defs;
    }

    public List<Point> points() {
        return points;
    }

    public int liveCount() {
        return live.size();
    }

    public void savePoints() {
        YamlConfiguration y = new YamlConfiguration();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Point p : points) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", p.type);
            m.put("world", p.loc.getWorld().getName());
            m.put("x", p.loc.getX());
            m.put("y", p.loc.getY());
            m.put("z", p.loc.getZ());
            m.put("max", p.max);
            m.put("respawn", p.respawn);
            out.add(m);
        }
        y.set("points", out);
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Nie udalo sie zapisac mobs.yml: " + e.getMessage());
        }
    }

    public Point addPoint(String type, Location l, int max, int respawn) {
        Point p = new Point();
        p.type = type;
        p.loc = l.clone();
        p.max = Math.max(1, max);
        p.respawn = respawn;
        points.add(p);
        savePoints();
        return p;
    }

    public boolean removePoint(int idx) {
        if (idx < 0 || idx >= points.size()) return false;
        Point p = points.remove(idx);
        for (Live lv : new ArrayList<>(live.values())) {
            if (lv.point == p) discard(lv);
        }
        savePoints();
        return true;
    }

    private static void setAttr(LivingEntity le, String key, double v) {
        for (String k : new String[]{key, "generic." + key}) {
            Attribute a = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(k));
            if (a == null) continue;
            AttributeInstance ai = le.getAttribute(a);
            if (ai != null) ai.setBaseValue(v);
            return;
        }
    }

    public LivingEntity spawn(Def d, Location l, Point point) {
        World w = l.getWorld();
        if (w == null) return null;
        Entity e = w.spawnEntity(l, d.base);
        if (!(e instanceof LivingEntity le)) {
            e.remove();
            return null;
        }
        le.setAI(false);
        le.setInvisible(true);
        le.setSilent(true);
        le.setPersistent(false);
        le.setCanPickupItems(false);
        le.setCollidable(false);
        setAttr(le, "max_health", d.hp);
        setAttr(le, "scale", d.hitScale);
        le.setHealth(d.hp);
        le.getPersistentDataContainer().set(key, PersistentDataType.STRING, d.id);
        le.setCustomNameVisible(true);

        final float sc = d.modelScale;
        ItemDisplay disp = w.spawn(l, ItemDisplay.class, dd -> {
            dd.setItemStack(plugin.items().modelItem(d.model));
            dd.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            dd.setPersistent(false);
            dd.setTransformation(new Transformation(new Vector3f(0f, 0.5f * sc, 0f), new Quaternionf(),
                    new Vector3f(sc, sc, sc), new Quaternionf()));
            dd.setTeleportDuration(2);
            dd.setViewRange(1.5f);
        });
        Live lv = new Live(le, disp, d, point);
        live.put(le.getUniqueId(), lv);
        refreshName(lv);
        return le;
    }

    private void refreshName(Live lv) {
        String fmt = plugin.ev().getString("mobs.name-format", "%name% &8| &c♥ %hp%&7/&c%max%");
        lv.mob.customName(Text.c(Text.rep(fmt, "%name%", lv.def.name,
                "%hp%", (int) Math.ceil(lv.mob.getHealth()), "%max%", (int) Math.ceil(lv.def.hp))));
    }

    private void discard(Live lv) {
        live.remove(lv.mob.getUniqueId());
        if (lv.disp.isValid()) lv.disp.remove();
        if (lv.mob.isValid()) lv.mob.remove();
    }

    public void killAll() {
        for (Live lv : new ArrayList<>(live.values())) discard(lv);
        live.clear();
    }

    public void shutdown() {
        killAll();
    }

    private void tick() {
        ticks++;
        Iterator<Live> it = live.values().iterator();
        while (it.hasNext()) {
            Live lv = it.next();
            if (!lv.mob.isValid() || !lv.disp.isValid()) {
                if (lv.disp.isValid()) lv.disp.remove();
                if (lv.mob.isValid()) lv.mob.remove();
                it.remove();
                continue;
            }
            if (ticks % 4 == 0) lookAtNearest(lv);
            Location l = lv.mob.getLocation();
            l.setPitch(0f);
            lv.disp.teleport(l);
        }
        if (ticks % 20 == 0) respawn();
    }

    private void lookAtNearest(Live lv) {
        Location ml = lv.mob.getLocation();
        Player best = null;
        double bd = 64;
        for (Player p : ml.getWorld().getPlayers()) {
            double d = p.getLocation().distanceSquared(ml);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        if (best == null) return;
        double dx = best.getLocation().getX() - ml.getX();
        double dz = best.getLocation().getZ() - ml.getZ();
        lv.mob.setRotation((float) Math.toDegrees(Math.atan2(-dx, dz)), 0f);
    }

    private void respawn() {
        if (!plugin.event().active()) return;
        long now = System.currentTimeMillis();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (Point p : points) {
            World w = p.loc.getWorld();
            Def d = defs.get(p.type);
            if (w == null || d == null) continue;
            if (!w.isChunkLoaded(p.loc.getBlockX() >> 4, p.loc.getBlockZ() >> 4)) continue;
            long alive = live.values().stream().filter(l -> l.point == p).count();
            if (alive >= p.max || now < p.next) continue;
            p.next = now + (long) (p.respawn > 0 ? p.respawn : d.respawn) * 1000L;
            Location sl = p.loc.clone().add(rnd.nextDouble(-1.5, 1.5), 0, rnd.nextDouble(-1.5, 1.5));
            spawn(d, sl, p);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(EntityDamageEvent e) {
        Live lv = live.get(e.getEntity().getUniqueId());
        if (lv == null) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!lv.mob.isValid()) return;
            refreshName(lv);
            Location l = lv.mob.getLocation().add(0, 1, 0);
            lv.mob.getWorld().spawnParticle(Particle.SNOWFLAKE, l, 8, 0.3, 0.4, 0.3, 0.02);
            lv.mob.getWorld().playSound(l, Sound.ENTITY_PLAYER_HURT, 0.6f, 1.4f);
        });
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        Live lv = live.remove(e.getEntity().getUniqueId());
        if (lv == null) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        if (lv.disp.isValid()) lv.disp.remove();
        Player k = e.getEntity().getKiller();
        if (k == null || !plugin.event().active()) return;

        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Def d = lv.def;
        int base = d.dropMin + (d.dropMax > d.dropMin ? rnd.nextInt(d.dropMax - d.dropMin + 1) : 0);
        double up = 1 + plugin.upgrades().bonus(k, "mob-drop");
        FirestarSniezynki.Rank rank = plugin.rank(k);
        int turbo = plugin.turbo().multiplier(k);
        int amount = (int) Math.max(1, Math.round(base * up * rank.mult() * turbo));
        plugin.data().add(k.getUniqueId(), amount);

        String extra = "";
        if (turbo > 1) extra += Text.rep(plugin.evraw("mob-extra-turbo"), "%mult%", turbo);
        if (rank.mult() > 1) extra += " &6(" + rank.label() + ")";
        k.sendActionBar(Text.c(Text.rep(plugin.evraw("mob-drop"), "%amount%", amount, "%mob%", d.name, "%extra%", extra)));
        k.playSound(k.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.3f);
        Location l = e.getEntity().getLocation().add(0, 1, 0);
        l.getWorld().spawnParticle(Particle.END_ROD, l, 15, 0.3, 0.4, 0.3, 0.05);
    }
}
