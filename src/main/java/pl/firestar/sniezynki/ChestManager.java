package pl.firestar.sniezynki;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Skrzynie eventowe: itemy, wymiana, otwieranie z animacja, skrzynie podgladowe (showcase). */
public final class ChestManager implements Listener {
    public record Def(String id, String name, String model, Material material, long price,
                      Map<String, Integer> requires, List<String> lore, List<String> hologram, float scale) {
    }

    private static final class Show {
        String type;
        Location loc;
        float yaw;
        final List<UUID> ents = new ArrayList<>();
    }

    private final FirestarSniezynki plugin;
    private final File file;
    private YamlConfiguration store;
    private final Map<String, Def> defs = new LinkedHashMap<>();
    private final List<Show> shows = new ArrayList<>();
    private final NamespacedKey keyChest;
    private final NamespacedKey keyShow;
    private final Set<UUID> opening = new HashSet<>();
    private final Set<String> locks = new HashSet<>();
    private final Set<Anim> active = new HashSet<>();

    public ChestManager(FirestarSniezynki plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "chests.yml");
        this.keyChest = new NamespacedKey(plugin, "chest");
        this.keyShow = new NamespacedKey(plugin, "showcase");
        reload();
        Bukkit.getScheduler().runTaskTimer(plugin, this::maintain, 40L, 100L);
    }

    public void reload() {
        for (Show s : shows) clearShow(s);
        shows.clear();
        defs.clear();
        store = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection cs = plugin.ev().getConfigurationSection("chests");
        if (cs != null) {
            for (String id : cs.getKeys(false)) {
                ConfigurationSection c = cs.getConfigurationSection(id);
                if (c == null) continue;
                Map<String, Integer> req = new LinkedHashMap<>();
                ConfigurationSection rq = c.getConfigurationSection("requires");
                if (rq != null) for (String k : rq.getKeys(false)) req.put(k, rq.getInt(k));
                defs.put(id, new Def(id, c.getString("name", id), c.getString("item-model", ""),
                        Items.mat(c.getString("material"), Material.PAPER), c.getLong("price", 0), req,
                        c.getStringList("lore"), c.getStringList("hologram"), (float) c.getDouble("scale", 1.4)));
            }
        }
        for (Map<?, ?> m : store.getMapList("showcases")) {
            World w = Bukkit.getWorld(String.valueOf(m.get("world")));
            if (w == null) continue;
            Show s = new Show();
            s.type = String.valueOf(m.get("type"));
            s.loc = new Location(w, num(m.get("x")), num(m.get("y")), num(m.get("z")));
            s.yaw = (float) num(m.get("yaw"));
            shows.add(s);
        }
    }

    private static double num(Object o) {
        return o instanceof Number n ? n.doubleValue() : 0;
    }

    public Map<String, Def> defs() {
        return defs;
    }

    public Def def(String id) {
        return defs.get(id);
    }

    // ------------------------------------------------------------------ nagrody
    public List<PresentTier.Reward> rewards(String id) {
        List<PresentTier.Reward> out = new ArrayList<>();
        for (Map<?, ?> m : store.getMapList("rewards." + id)) out.add(PresentTier.Reward.from(m));
        return out;
    }

    public void saveRewards(String id, List<PresentTier.Reward> list) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (PresentTier.Reward r : list) out.add(r.toMap());
        store.set("rewards." + id, out);
        saveStore();
    }

    public void resetRewards(String id) {
        store.set("rewards." + id, null);
        saveStore();
    }

    private void saveStore() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Show s : shows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", s.type);
            m.put("world", s.loc.getWorld().getName());
            m.put("x", s.loc.getX());
            m.put("y", s.loc.getY());
            m.put("z", s.loc.getZ());
            m.put("yaw", (double) s.yaw);
            out.add(m);
        }
        store.set("showcases", out);
        try {
            plugin.getDataFolder().mkdirs();
            store.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Nie udalo sie zapisac chests.yml: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ itemy
    public ItemStack item(String id, int amount) {
        Def d = defs.get(id);
        if (d == null) return new ItemStack(Material.PAPER);
        ItemStack it = new ItemStack(d.material(), Math.max(1, amount));
        ItemMeta m = it.getItemMeta();
        m.displayName(Text.item(d.name()));
        m.lore(Text.lore(d.lore()));
        plugin.items().applyModel(m, d.model());
        m.getPersistentDataContainer().set(keyChest, PersistentDataType.STRING, id);
        it.setItemMeta(m);
        return it;
    }

    public String chestId(ItemStack it) {
        if (it == null || it.getType().isAir() || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(keyChest, PersistentDataType.STRING);
    }

    public int count(Player p, String id) {
        int n = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) {
            if (id.equals(chestId(it))) n += it.getAmount();
        }
        return n;
    }

    private void take(Player p, String id, int amount) {
        ItemStack[] c = p.getInventory().getStorageContents();
        for (int i = 0; i < c.length && amount > 0; i++) {
            if (!id.equals(chestId(c[i]))) continue;
            int t = Math.min(amount, c[i].getAmount());
            amount -= t;
            if (t >= c[i].getAmount()) c[i] = null;
            else c[i].setAmount(c[i].getAmount() - t);
        }
        p.getInventory().setStorageContents(c);
    }

    public boolean canExchange(Player p, String id, int times) {
        Def d = defs.get(id);
        if (d == null) return false;
        if (plugin.data().get(p.getUniqueId()) < d.price() * times) return false;
        for (Map.Entry<String, Integer> e : d.requires().entrySet()) {
            if (count(p, e.getKey()) < (long) e.getValue() * times) return false;
        }
        return true;
    }

    public boolean exchange(Player p, String id, int times) {
        if (!canExchange(p, id, times)) return false;
        Def d = defs.get(id);
        plugin.data().take(p.getUniqueId(), d.price() * times);
        for (Map.Entry<String, Integer> e : d.requires().entrySet()) take(p, e.getKey(), e.getValue() * times);
        plugin.items().give(p, item(id, times));
        return true;
    }

    // ------------------------------------------------------------------ showcase (skrzynie do podgladu)
    public int showCount() {
        return shows.size();
    }

    public List<String> showList() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < shows.size(); i++) {
            Show s = shows.get(i);
            out.add((i + 1) + ". " + s.type + " @ " + s.loc.getWorld().getName() + " "
                    + s.loc.getBlockX() + " " + s.loc.getBlockY() + " " + s.loc.getBlockZ());
        }
        return out;
    }

    public void addShow(String type, Location l, float yaw) {
        Show s = new Show();
        s.type = type;
        s.loc = l.clone();
        s.yaw = yaw;
        shows.add(s);
        saveStore();
        spawnShow(s);
    }

    public boolean removeShow(int idx) {
        if (idx < 0 || idx >= shows.size()) return false;
        clearShow(shows.remove(idx));
        saveStore();
        return true;
    }

    private void clearShow(Show s) {
        for (UUID u : s.ents) {
            Entity e = Bukkit.getEntity(u);
            if (e != null) e.remove();
        }
        s.ents.clear();
    }

    private void maintain() {
        for (Show s : shows) {
            World w = s.loc.getWorld();
            if (w == null || !w.isChunkLoaded(s.loc.getBlockX() >> 4, s.loc.getBlockZ() >> 4)) continue;
            boolean ok = !s.ents.isEmpty();
            for (UUID u : s.ents) {
                Entity e = Bukkit.getEntity(u);
                if (e == null || !e.isValid()) ok = false;
            }
            if (!ok) spawnShow(s);
        }
    }

    private void spawnShow(Show s) {
        Def d = defs.get(s.type);
        World w = s.loc.getWorld();
        if (d == null || w == null) return;
        clearShow(s);
        final float sc = d.scale();
        Location l = s.loc.clone();
        l.setYaw(s.yaw);
        ItemDisplay disp = w.spawn(l, ItemDisplay.class, x -> {
            x.setItemStack(plugin.items().modelItem(d.model()));
            x.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            x.setPersistent(false);
            x.setTransformation(new Transformation(new Vector3f(0f, 0.5f * sc, 0f), new Quaternionf(),
                    new Vector3f(sc, sc, sc), new Quaternionf()));
        });
        s.ents.add(disp.getUniqueId());

        Component text = Component.empty();
        List<String> lines = d.hologram();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) text = text.append(Component.newline());
            text = text.append(Text.c(lines.get(i)));
        }
        final Component fin = text;
        TextDisplay td = w.spawn(s.loc.clone().add(0, 0.75 * sc + 0.7, 0), TextDisplay.class, x -> {
            x.text(fin);
            x.setBillboard(Display.Billboard.CENTER);
            x.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            x.setShadowed(true);
            x.setPersistent(false);
        });
        s.ents.add(td.getUniqueId());

        Interaction in = w.spawn(s.loc.clone(), Interaction.class, x -> {
            x.setInteractionWidth(1.2f * sc);
            x.setInteractionHeight(0.9f * sc + 0.3f);
            x.setPersistent(false);
            x.getPersistentDataContainer().set(keyShow, PersistentDataType.STRING, d.id());
        });
        s.ents.add(in.getUniqueId());
    }

    public void shutdown() {
        for (Anim a : new ArrayList<>(active)) a.forceFinish();
        for (Show s : shows) clearShow(s);
    }

    @EventHandler
    public void onClickEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getRightClicked() instanceof Interaction i) {
            String t = i.getPersistentDataContainer().get(keyShow, PersistentDataType.STRING);
            if (t == null) return;
            e.setCancelled(true);
            new ChestPreviewGui(plugin, t).open(e.getPlayer());
        }
    }

    @EventHandler
    public void onAttack(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Interaction i && e.getDamager() instanceof Player p) {
            String t = i.getPersistentDataContainer().get(keyShow, PersistentDataType.STRING);
            if (t == null) return;
            e.setCancelled(true);
            new ChestPreviewGui(plugin, t).open(p);
        }
    }

    // ------------------------------------------------------------------ otwieranie
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_BLOCK && a != Action.RIGHT_CLICK_AIR) return;
        String id = chestId(e.getItem());
        if (id == null) return;
        e.setCancelled(true);
        if (a != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Def d = defs.get(id);
        Player p = e.getPlayer();
        if (d == null) return;
        if (rewards(id).isEmpty()) {
            plugin.evmsg(p, "chest-empty");
            return;
        }
        Block target = e.getClickedBlock().getRelative(e.getBlockFace());
        if (!target.getType().isAir()) {
            plugin.msg(p, "present-bad-place");
            return;
        }
        String lock = target.getWorld().getUID() + ":" + target.getX() + ":" + target.getY() + ":" + target.getZ();
        if (opening.contains(p.getUniqueId()) || locks.contains(lock)) {
            plugin.msg(p, "present-busy");
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getAmount() <= 1) p.getInventory().setItemInMainHand(null);
        else hand.setAmount(hand.getAmount() - 1);
        Anim an = new Anim(p, d, target, lock);
        active.add(an);
        an.start();
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack it : e.getInventory().getMatrix()) {
            if (chestId(it) != null) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    private static Transformation tr(float scale, float ty, float rollDeg, float yawDeg) {
        Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(yawDeg)).rotateZ((float) Math.toRadians(rollDeg));
        return new Transformation(new Vector3f(0f, ty, 0f), q, new Vector3f(scale, scale, scale), new Quaternionf());
    }

    private static void animate(Display d, Transformation t, int ticks) {
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(t);
    }

    private final class Anim extends BukkitRunnable {
        private final UUID id;
        private final String name;
        private final Def def;
        private final Location center;
        private final String lock;
        private final PresentTier.Reward reward;
        private final float sc;
        private ItemDisplay display;
        private TextDisplay text;
        private int t = 0;
        private boolean revealed = false;
        private float yaw = 0f;

        Anim(Player p, Def def, Block target, String lock) {
            this.id = p.getUniqueId();
            this.name = p.getName();
            this.def = def;
            this.center = target.getLocation().add(0.5, 0.0, 0.5);
            this.lock = lock;
            this.reward = PresentTier.roll(rewards(def.id()));
            this.sc = Math.min(def.scale(), 1.2f);
            opening.add(id);
            locks.add(lock);
        }

        void start() {
            World w = center.getWorld();
            display = w.spawn(center, ItemDisplay.class, d -> {
                d.setItemStack(plugin.items().modelItem(def.model()));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setPersistent(false);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setTransformation(tr(0.05f, 0.5f * 0.05f, 0f, 0f));
            });
            w.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
            runTaskTimer(plugin, 1L, 1L);
        }

        @Override
        public void run() {
            t++;
            if (display == null || !display.isValid()) {
                forceFinish();
                return;
            }
            World w = center.getWorld();
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            if (t == 1) animate(display, tr(sc, 0.5f * sc, 0f, 0f), 12);
            if (t > 14 && t < 70) {
                if (t % 3 == 0) {
                    float amp = 2f + (t - 14) * 0.35f;
                    float roll = (rnd.nextFloat() * 2f - 1f) * amp;
                    float yw = (rnd.nextFloat() * 2f - 1f) * amp;
                    float s2 = sc * (1f + (t - 14) * 0.003f);
                    animate(display, tr(s2, 0.5f * s2 + 0.03f, roll, yw), 3);
                }
                if (t % 6 == 0) {
                    w.playSound(center, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f, 0.6f + (t - 14) / 56f * 1.4f);
                    w.spawnParticle(Particle.SNOWFLAKE, center.clone().add(0, 0.6, 0), 10, 0.4, 0.4, 0.4, 0.01);
                }
            }
            if (t == 70) reveal();
            if (t > 70 && t < 110) {
                if ((t - 70) % 10 == 0) {
                    yaw += 120f;
                    animate(display, tr(sc * 1.15f, 0.5f * sc + 0.4f + (t - 70) * 0.01f, 0f, yaw), 10);
                }
                if (t % 4 == 0) w.spawnParticle(Particle.END_ROD, center.clone().add(0, 1.2, 0), 4, 0.5, 0.3, 0.5, 0.01);
            }
            if (t == 110) animate(display, tr(0.01f, 1.2f, 0f, yaw + 180f), 8);
            if (t >= 120) finish();
        }

        private void reveal() {
            revealed = true;
            World w = center.getWorld();
            animate(display, tr(sc * 1.4f, 0.5f * sc + 0.2f, 0f, 0f), 4);
            String shown = grant(Bukkit.getPlayer(id));
            w.playSound(center, Sound.BLOCK_CHEST_OPEN, 1f, 1.1f);
            w.playSound(center, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
            w.playSound(center, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1f);
            w.spawnParticle(Particle.END_ROD, center.clone().add(0, 1, 0), 50, 0.4, 0.4, 0.4, 0.15);
            w.spawnParticle(Particle.SNOWFLAKE, center.clone().add(0, 1, 0), 70, 0.6, 0.6, 0.6, 0.05);
            final Component label = Text.c(plugin.evraw("chest-reveal-title")).append(Component.newline()).append(Text.c(shown));
            text = w.spawn(center.clone().add(0, 2.2, 0), TextDisplay.class, td -> {
                td.text(label);
                td.setBillboard(Display.Billboard.CENTER);
                td.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                td.setShadowed(true);
                td.setPersistent(false);
            });
        }

        private String grant(Player p) {
            PresentTier.Reward r = reward;
            if (r == null) return "&7---";
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            String shown;
            switch (r.type) {
                case "SNOWFLAKES" -> {
                    int amt = r.min + (r.max > r.min ? rnd.nextInt(r.max - r.min + 1) : 0);
                    plugin.data().add(id, amt);
                    shown = r.name.isEmpty() ? "&b+" + amt + " pierników" : r.name.replace("%amount%", String.valueOf(amt));
                }
                case "ITEM" -> {
                    ItemStack it = new ItemStack(r.material, Math.max(1, r.amount));
                    if (r.model > 0 || !r.itemName.isEmpty()) {
                        ItemMeta meta = it.getItemMeta();
                        if (r.model > 0) meta.setCustomModelData(r.model);
                        if (!r.itemName.isEmpty()) meta.displayName(Text.item(r.itemName));
                        it.setItemMeta(meta);
                    }
                    giveItem(p, it);
                    shown = r.name.isEmpty() ? "&f" + r.amount + "x " + r.material.name().toLowerCase().replace('_', ' ') : r.name;
                }
                case "STACK" -> {
                    ItemStack it = plugin.items().decode(r.data);
                    if (it != null) giveItem(p, it);
                    shown = r.name.isEmpty() ? "&fNagroda" : r.name;
                }
                case "COMMAND" -> {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), r.command.replace("%player%", name));
                    shown = r.name.isEmpty() ? "&eNagroda specjalna" : r.name;
                }
                default -> shown = "&7???";
            }
            if (p != null) plugin.evmsg(p, "chest-reward", "%reward%", shown, "%chest%", def.name());
            if (r.broadcast) plugin.evbroadcast("chest-broadcast", "%player%", name, "%reward%", shown, "%chest%", def.name());
            return shown;
        }

        private void giveItem(Player p, ItemStack it) {
            if (p != null && p.isOnline()) plugin.items().give(p, it);
            else center.getWorld().dropItemNaturally(center, it);
        }

        private void cleanup() {
            if (display != null) display.remove();
            if (text != null) text.remove();
            opening.remove(id);
            locks.remove(lock);
            active.remove(this);
        }

        private void finish() {
            cleanup();
            cancel();
        }

        void forceFinish() {
            if (!revealed) {
                revealed = true;
                grant(Bukkit.getPlayer(id));
            }
            cleanup();
            try {
                cancel();
            } catch (IllegalStateException ignored) {
            }
        }
    }
}
