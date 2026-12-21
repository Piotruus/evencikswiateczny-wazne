package pl.firestar.sniezynki;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Stawianie prezentu z ekwipunku + animacja otwierania (ItemDisplay z modelem z resource packa). */
public final class PresentManager implements Listener {
    private final FirestarSniezynki plugin;
    private final Set<UUID> opening = new HashSet<>();
    private final Set<String> locks = new HashSet<>();
    private final Set<Animation> active = new HashSet<>();

    public PresentManager(FirestarSniezynki plugin) {
        this.plugin = plugin;
    }

    public void shutdown() {
        for (Animation a : new ArrayList<>(active)) a.forceFinish();
    }

    private static String key(Block b) {
        return b.getWorld().getUID() + ":" + b.getX() + ":" + b.getY() + ":" + b.getZ();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_BLOCK && a != Action.RIGHT_CLICK_AIR) return;
        int level = plugin.items().presentLevel(e.getItem());
        if (level <= 0) return;
        e.setCancelled(true);
        if (a != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;

        PresentTier tier = plugin.tier(level);
        if (tier == null) return;
        Player p = e.getPlayer();
        Block target = e.getClickedBlock().getRelative(e.getBlockFace());
        if (!target.getType().isAir()) {
            plugin.msg(p, "present-bad-place");
            return;
        }
        String lock = key(target);
        if (opening.contains(p.getUniqueId()) || locks.contains(lock)) {
            plugin.msg(p, "present-busy");
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getAmount() <= 1) p.getInventory().setItemInMainHand(null);
        else hand.setAmount(hand.getAmount() - 1);

        Animation an = new Animation(p, tier, target, lock);
        active.add(an);
        an.start();
    }

    /** Papier z pluginu nie moze isc do craftingu (mapy, ksiazki itd.). */
    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack it : e.getInventory().getMatrix()) {
            if (plugin.items().isPluginItem(it)) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    private static Transformation tr(float scale, float ty, float rollDeg, float yawDeg) {
        Quaternionf q = new Quaternionf()
                .rotateY((float) Math.toRadians(yawDeg))
                .rotateZ((float) Math.toRadians(rollDeg));
        return new Transformation(new Vector3f(0f, ty, 0f), q, new Vector3f(scale, scale, scale), new Quaternionf());
    }

    private static void animate(Display d, Transformation t, int ticks) {
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(t);
    }

    private final class Animation extends BukkitRunnable {
        private final UUID id;
        private final String name;
        private final PresentTier tier;
        private final Location center;
        private final String lock;
        private final PresentTier.Reward reward;
        private ItemDisplay display;
        private TextDisplay text;
        private int t = 0;
        private boolean revealed = false;
        private float yaw = 0f;

        Animation(Player p, PresentTier tier, Block target, String lock) {
            this.id = p.getUniqueId();
            this.name = p.getName();
            this.tier = tier;
            this.center = target.getLocation().add(0.5, 0.5, 0.5);
            this.lock = lock;
            this.reward = tier.roll();
            opening.add(id);
            locks.add(lock);
        }

        void start() {
            World w = center.getWorld();
            display = w.spawn(center, ItemDisplay.class, d -> {
                d.setItemStack(plugin.items().present(tier, 1, false));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setPersistent(false);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setTransformation(tr(0.05f, 0f, 0f, 0f));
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

            if (t == 1) animate(display, tr(1f, 0f, 0f, 0f), 12);

            if (t > 14 && t < 60) {
                if (t % 3 == 0) {
                    float amp = 3f + (t - 14) * 0.45f;
                    float roll = (rnd.nextFloat() * 2f - 1f) * amp;
                    float yw = (rnd.nextFloat() * 2f - 1f) * amp;
                    animate(display, tr(1f + (t - 14) * 0.003f, 0.02f, roll, yw), 3);
                }
                if (t % 6 == 0) {
                    w.playSound(center, Sound.BLOCK_NOTE_BLOCK_BELL, 0.8f, 0.7f + (t - 14) / 46f * 1.2f);
                    w.spawnParticle(Particle.SNOWFLAKE, center.clone().add(0, 0.4, 0), 10, 0.35, 0.35, 0.35, 0.01);
                }
            }

            if (t == 60) reveal();

            if (t > 60 && t < 100) {
                if ((t - 60) % 10 == 0) {
                    yaw += 120f;
                    animate(display, tr(1.2f, 0.35f + (t - 60) * 0.008f, 0f, yaw), 10);
                }
                if (t % 4 == 0) {
                    w.spawnParticle(Particle.END_ROD, center.clone().add(0, 0.9, 0), 4, 0.4, 0.3, 0.4, 0.01);
                }
            }

            if (t == 100) animate(display, tr(0.01f, 0.8f, 0f, yaw + 180f), 8);
            if (t >= 110) finish();
        }

        private void reveal() {
            revealed = true;
            World w = center.getWorld();
            display.setItemStack(plugin.items().present(tier, 1, true));
            animate(display, tr(1.25f, 0.2f, 0f, 0f), 4);

            String shown = grant(Bukkit.getPlayer(id));

            w.playSound(center, Sound.BLOCK_CHEST_OPEN, 1f, 1.2f);
            w.playSound(center, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
            w.playSound(center, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1f);
            w.spawnParticle(Particle.END_ROD, center.clone().add(0, 0.8, 0), 40, 0.3, 0.3, 0.3, 0.15);
            w.spawnParticle(Particle.SNOWFLAKE, center.clone().add(0, 0.8, 0), 60, 0.5, 0.5, 0.5, 0.05);

            final Component label = Text.c(plugin.raw("present-reveal-title"))
                    .append(Component.newline()).append(Text.c(shown));
            text = w.spawn(center.clone().add(0, 1.7, 0), TextDisplay.class, td -> {
                td.text(label);
                td.setBillboard(Display.Billboard.CENTER);
                td.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                td.setShadowed(true);
                td.setPersistent(false);
            });
        }

        private String grant(Player p) {
            PresentTier.Reward r = reward;
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            String shown;
            switch (r.type) {
                case "SNOWFLAKES" -> {
                    int amt = r.min + (r.max > r.min ? rnd.nextInt(r.max - r.min + 1) : 0);
                    plugin.data().add(id, amt);
                    shown = r.name.isEmpty() ? "&b+" + amt + " ✦ pierników" : r.name.replace("%amount%", String.valueOf(amt));
                }
                case "ITEM" -> {
                    ItemStack given = new ItemStack(r.material, Math.max(1, r.amount));
                    if (r.model > 0 || !r.itemName.isEmpty()) {
                        ItemMeta meta = given.getItemMeta();
                        if (r.model > 0) meta.setCustomModelData(r.model);
                        if (!r.itemName.isEmpty()) meta.displayName(Text.item(r.itemName));
                        given.setItemMeta(meta);
                    }
                    giveItem(p, given);
                    shown = r.name.isEmpty()
                            ? "&f" + r.amount + "x " + r.material.name().toLowerCase().replace('_', ' ')
                            : r.name;
                }
                case "STACK" -> {
                    ItemStack st = plugin.items().decode(r.data);
                    if (st != null) giveItem(p, st);
                    shown = r.name.isEmpty() ? "&fNagroda" : r.name;
                }
                case "COMMAND" -> {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), r.command.replace("%player%", name));
                    shown = r.name.isEmpty() ? "&eNagroda specjalna" : r.name;
                }
                default -> shown = "&7???";
            }
            if (p != null) plugin.msg(p, "present-reward", "%reward%", shown, "%tier%", tier.name);
            if (r.broadcast) {
                Bukkit.broadcast(Text.c(Text.rep(plugin.raw("prefix") + plugin.raw("present-broadcast"),
                        "%player%", name, "%reward%", shown, "%tier%", tier.name)));
            }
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
