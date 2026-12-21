package pl.firestar.sniezynki;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Sklep Pomocnika Grincha - czyste, 3-rzedowe menu bez szyb. */
public final class ShopGui extends Gui {
    private static final int SLOT_BALANCE = 4;
    private static final int SLOT_TOP = 19;
    private static final int SLOT_UPG = 21;
    private static final int SLOT_INFO = 23;
    private static final int SLOT_ELF = 25;
    private final Map<Integer, PresentTier> slotMap = new HashMap<>();

    public ShopGui(FirestarSniezynki plugin) {
        super(plugin);
        create(27, cfg("gui.shop-title"));
    }

    private static int[] slotsFor(int n) {
        return switch (n) {
            case 0 -> new int[0];
            case 1 -> new int[]{13};
            case 2 -> new int[]{12, 14};
            case 3 -> new int[]{11, 13, 15};
            case 4 -> new int[]{10, 12, 14, 16};
            default -> new int[]{10, 11, 12, 13, 14, 15, 16};
        };
    }

    @Override
    protected void render(Player p) {
        slotMap.clear();
        frame();
        long bal = plugin.data().get(p.getUniqueId());

        List<String> balanceLore = new ArrayList<>(
                Text.rep(plugin.getConfig().getStringList("gui.balance-lore"), "%balance%", Text.num(bal)));
        String minedLine = plugin.getConfig().getString("gui.balance-mined", "&7Wykopane bloki: &f%mined%");
        if (!minedLine.isEmpty()) {
            balanceLore.add(Text.rep(minedLine, "%mined%", Text.num(plugin.data().mined(p.getUniqueId()))));
        }
        inventory.setItem(SLOT_BALANCE, plugin.items().snowflake(cfg("gui.balance-name"), balanceLore));

        List<PresentTier> list = List.copyOf(plugin.tiers());
        int[] slots = slotsFor(list.size());
        for (int i = 0; i < slots.length && i < list.size(); i++) {
            PresentTier t = list.get(i);
            slotMap.put(slots[i], t);
            inventory.setItem(slots[i], plugin.items().presentIcon(t, bal));
        }

        inventory.setItem(SLOT_UPG, plugin.items().icon(Material.NETHER_STAR, 0, "&#7DE8FFᴜʟᴇᴘꜱᴢᴇɴɪᴀ", List.of(
                "", "&7Ulepszaj szybkość i drop pierników", "&7(działa na świecie eventu).", "", "&e➤ &7Kliknij, aby otworzyć")));
        inventory.setItem(SLOT_TOP, plugin.items().icon(Material.BOOK, 0, cfg("gui.top-name"),
                plugin.getConfig().getStringList("gui.top-lore")));
        String turbo = plugin.turbo().describe(p);
        if (plugin.turbo().globalActive()) turbo += " &8(" + Text.time(plugin.turbo().remainingSeconds()) + ")";
        inventory.setItem(SLOT_INFO, plugin.items().icon(Material.DIAMOND_PICKAXE, 0, cfg("gui.info-name"),
                Text.rep(plugin.getConfig().getStringList("gui.info-lore"),
                        "%chance%", plugin.settings().chance(), "%turbo%", turbo)));
        inventory.setItem(SLOT_ELF, plugin.items().icon(Material.EMERALD, 0, cfg("gui.elf-link-name"),
                Text.rep(plugin.getConfig().getStringList("gui.elf-link-lore"),
                        "%cost%", plugin.getConfig().getInt("elf.cost", 32))));
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        PresentTier t = slotMap.get(slot);
        if (t != null) {
            int amount = switch (type) {
                case RIGHT -> 5;
                case SHIFT_LEFT, SHIFT_RIGHT -> 10;
                default -> 1;
            };
            buy(p, t, amount);
            return;
        }
        if (slot == SLOT_TOP) {
            p.closeInventory();
            plugin.sendTop(p);
        } else if (slot == SLOT_UPG) {
            new UpgradesGui(plugin).open(p);
        } else if (slot == SLOT_ELF) {
            new ElfGui(plugin).open(p);
        }
    }

    private void buy(Player p, PresentTier t, int amount) {
        long cost = t.price * amount;
        long bal = plugin.data().get(p.getUniqueId());
        if (!plugin.data().take(p.getUniqueId(), cost)) {
            plugin.msg(p, "not-enough", "%price%", Text.num(cost), "%balance%", Text.num(bal));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        plugin.items().give(p, plugin.items().present(t, amount, false));
        plugin.msg(p, "bought", "%amount%", amount, "%present%", t.name, "%price%", Text.num(cost));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.5f);
        render(p);
    }
}
