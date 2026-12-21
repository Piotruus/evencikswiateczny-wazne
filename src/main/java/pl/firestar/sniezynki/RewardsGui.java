package pl.firestar.sniezynki;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Edytor dropu w grze (waga, ogloszenie, usuwanie, dodawanie pelnego itemu z reki). */
public final class RewardsGui extends Gui {
    private static final int MAX = 45;
    private static final int SLOT_BACK = 45;
    private static final int SLOT_ADD = 49;
    private static final int SLOT_RESET = 53;
    private final RewardStore store;

    public RewardsGui(FirestarSniezynki plugin, RewardStore store) {
        super(plugin);
        this.store = store;
        create(54, store.title());
    }

    public static RewardsGui forPresent(FirestarSniezynki plugin, int level) {
        return new RewardsGui(plugin, new RewardStore() {
            public String title() {
                return Text.rep(plugin.getConfig().getString("gui.drop-title", "&#FF9A7Aᴅʀᴏᴘ ᴘʀᴇᴢᴇɴᴛᴜ %level%"), "%level%", level);
            }

            public List<PresentTier.Reward> get() {
                PresentTier t = plugin.tier(level);
                return t == null ? new ArrayList<>() : new ArrayList<>(t.rewards);
            }

            public void save(List<PresentTier.Reward> list) {
                plugin.saveRewards(level, list);
            }

            public void reset() {
                plugin.resetRewards(level);
            }

            public void back(Player p) {
                new AdminGui(plugin).open(p);
            }
        });
    }

    public static RewardsGui forChest(FirestarSniezynki plugin, String id) {
        return new RewardsGui(plugin, new RewardStore() {
            public String title() {
                ChestManager.Def d = plugin.chests().def(id);
                return Text.rep(plugin.ev().getString("gui.preview-title", "&#FF9A7Aᴅʀᴏᴘ - %chest%"),
                        "%chest%", d == null ? id : Text.plain(d.name()));
            }

            public List<PresentTier.Reward> get() {
                return plugin.chests().rewards(id);
            }

            public void save(List<PresentTier.Reward> list) {
                plugin.chests().saveRewards(id, list);
            }

            public void reset() {
                plugin.chests().resetRewards(id);
            }

            public void back(Player p) {
                new AdminGui(plugin).open(p);
            }
        });
    }

    private static String fmtW(double w) {
        return w == Math.rint(w) ? String.valueOf((long) w) : String.format(Locale.US, "%.2f", w);
    }

    @Override
    protected void render(Player p) {
        frame();
        List<PresentTier.Reward> list = store.get();
        double total = 0;
        for (PresentTier.Reward r : list) total += r.weight;
        for (int i = 0; i < list.size() && i < MAX; i++) {
            PresentTier.Reward r = list.get(i);
            double pct = total > 0 ? r.weight * 100.0 / total : 0;
            List<String> lore = new ArrayList<>();
            lore.add("");
            String detail = switch (r.type) {
                case "SNOWFLAKES" -> "&7Pierniki: &b" + r.min + "-" + r.max;
                case "ITEM" -> "&7Item: &f" + r.material.name() + " x" + r.amount;
                case "STACK" -> "&7Item z ręki (pełne dane) x" + r.amount;
                default -> "&7Komenda: &f/" + r.command;
            };
            lore.add(detail);
            lore.add("&7Szansa: &f" + String.format(Locale.US, "%.2f", pct) + "% &8(waga " + fmtW(r.weight) + ")");
            lore.add("&7Ogłoszenie na czacie: " + (r.broadcast ? "&aTAK" : "&cNIE"));
            lore.add("");
            lore.add("&fLPM &8» &7waga +1   &fPPM &8» &7waga -1");
            lore.add("&fShift+LPM &8» &7+0.1   &fShift+PPM &8» &7-0.1");
            lore.add("&fF &8» &7przełącz ogłoszenie");
            lore.add("&fQ &8» &cusuń nagrodę");

            ItemStack icon = null;
            if (r.type.equals("STACK")) {
                ItemStack base = plugin.items().decode(r.data);
                if (base != null) {
                    icon = base.clone();
                    ItemMeta meta = icon.getItemMeta();
                    List<net.kyori.adventure.text.Component> l = new ArrayList<>();
                    if (meta.lore() != null) l.addAll(meta.lore());
                    l.addAll(Text.lore(lore));
                    meta.lore(l);
                    icon.setItemMeta(meta);
                }
            }
            if (icon == null) {
                Material m = switch (r.type) {
                    case "SNOWFLAKES" -> Material.GOLD_NUGGET;
                    case "ITEM" -> r.material;
                    default -> Material.COMMAND_BLOCK;
                };
                if (!m.isItem()) m = Material.PAPER;
                icon = plugin.items().icon(m, 0, (i + 1) + ". " + (r.name.isEmpty() ? r.type : r.name), lore);
            }
            inventory.setItem(i, icon);
        }
        inventory.setItem(SLOT_BACK, plugin.items().icon(Material.ARROW, 0, "&#FF8A8Aᴡʀᴏᴄ", null));
        inventory.setItem(SLOT_ADD, plugin.items().icon(Material.HOPPER, 0, "&#9CFF9Cᴅᴏᴅᴀᴊ ɪᴛᴇᴍ ᴢ ʀᴇᴋɪ", List.of(
                "", "&7Weź item do ręki i kliknij.",
                "&7Zapisuje &fpełny item&7 (enchanty, dane", "&7z innych pluginów, np. stormitemy).",
                "&7Startowa waga: &f10")));
        inventory.setItem(SLOT_RESET, plugin.items().icon(Material.TNT, 0, "&#FF8A8Aʀᴇꜱᴇᴛ ᴅᴏ ᴅᴏᴍʏꜱʟɴᴇɢᴏ", List.of(
                "", "&7Kasuje zmiany zrobione w grze.", "", "&cShift+LPM &8» &7potwierdź")));
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        if (slot == SLOT_BACK) {
            store.back(p);
            return;
        }
        if (slot == SLOT_RESET) {
            if (type == ClickType.SHIFT_LEFT) {
                store.reset();
                p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1f);
                render(p);
            }
            return;
        }
        List<PresentTier.Reward> list = store.get();
        if (slot == SLOT_ADD) {
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType().isAir() || list.size() >= MAX) {
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                return;
            }
            String shown;
            ItemMeta meta = hand.getItemMeta();
            if (meta != null && meta.hasDisplayName() && meta.displayName() != null) {
                shown = LegacyComponentSerializer.builder().character('&').hexColors().build().serialize(meta.displayName());
            } else {
                shown = "&f" + hand.getType().name().toLowerCase().replace('_', ' ');
            }
            if (hand.getAmount() > 1) shown = hand.getAmount() + "x " + shown;
            list.add(PresentTier.Reward.stack(hand, 10).withName(shown));
            store.save(list);
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.4f);
            render(p);
            return;
        }
        if (slot < 0 || slot >= list.size() || slot >= MAX) return;
        PresentTier.Reward r = list.get(slot);
        switch (type) {
            case LEFT -> list.set(slot, r.withWeight(r.weight + 1));
            case RIGHT -> list.set(slot, r.withWeight(Math.max(0.1, r.weight - 1)));
            case SHIFT_LEFT -> list.set(slot, r.withWeight(r.weight + 0.1));
            case SHIFT_RIGHT -> list.set(slot, r.withWeight(Math.max(0.1, r.weight - 0.1)));
            case SWAP_OFFHAND -> list.set(slot, r.withBroadcast(!r.broadcast));
            case DROP, CONTROL_DROP -> {
                if (list.size() <= 1) {
                    p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                    return;
                }
                list.remove(slot);
            }
            default -> {
                return;
            }
        }
        store.save(list);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.3f);
        render(p);
    }
}
