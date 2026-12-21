package pl.firestar.sniezynki;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Elf - ulepszanie prezentow, czyste 3-rzedowe menu bez szyb. */
public final class ElfGui extends Gui {
    private static final int SLOT_HEADER = 4;
    private static final int SLOT_BACK = 22;
    private final Map<Integer, Integer> slotToTarget = new HashMap<>();

    public ElfGui(FirestarSniezynki plugin) {
        super(plugin);
        create(27, cfg("gui.elf-title"));
    }

    private static int[] slotsFor(int n) {
        return switch (n) {
            case 0 -> new int[0];
            case 1 -> new int[]{13};
            case 2 -> new int[]{12, 14};
            case 3 -> new int[]{11, 13, 15};
            default -> new int[]{10, 11, 12, 13, 14, 15, 16};
        };
    }

    @Override
    protected void render(Player p) {
        slotToTarget.clear();
        frame();
        int cost = plugin.getConfig().getInt("elf.cost", 32);
        int max = plugin.maxLevel();

        inventory.setItem(SLOT_HEADER, plugin.items().icon(Material.EMERALD, 0, cfg("gui.elf-header-name"),
                Text.rep(plugin.getConfig().getStringList("gui.elf-header-lore"), "%cost%", cost)));
        inventory.setItem(SLOT_BACK, plugin.items().icon(Material.ARROW, 0, cfg("gui.elf-back-name"), null));

        int[] slots = slotsFor(Math.max(0, max - 1));
        int idx = 0;
        for (int target = 2; target <= max && idx < slots.length; target++) {
            PresentTier tier = plugin.tier(target);
            if (tier == null) continue;
            int from = target - 1;
            int slot = slots[idx++];
            slotToTarget.put(slot, target);
            int have = plugin.items().count(p, from);
            List<String> lore = new ArrayList<>(Text.rep(plugin.getConfig().getStringList("gui.elf-lore"),
                    "%from%", from, "%cost%", cost, "%have%", have));
            int bars = 10;
            int filled = cost > 0 ? (int) Math.round(Math.min(1.0, (double) have / cost) * bars) : bars;
            String bar = "&a" + "▰".repeat(filled) + "&8" + "▱".repeat(bars - filled);
            List<String> extra = List.of(
                    Text.rep(plugin.getConfig().getString("gui.elf-progress", "&7Postęp: %bar% &f%have%&8/&f%cost%"),
                            "%bar%", bar, "%have%", have, "%cost%", cost),
                    Text.rep(plugin.getConfig().getString("gui.elf-can", "&7Możesz wytworzyć: &f%can% szt."),
                            "%can%", cost > 0 ? have / cost : 0));
            lore.addAll(Math.min(3, lore.size()), extra);
            inventory.setItem(slot, plugin.items().icon(tier.material, tier.model,
                    Text.rep(cfg("gui.elf-name"), "%level%", target), lore));
        }
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        if (slot == SLOT_BACK) {
            new ShopGui(plugin).open(p);
            return;
        }
        Integer target = slotToTarget.get(slot);
        if (target == null) return;
        PresentTier tier = plugin.tier(target);
        if (tier == null) return;
        int from = target - 1;
        int cost = plugin.getConfig().getInt("elf.cost", 32);
        int have = plugin.items().count(p, from);
        if (have < cost) {
            plugin.msg(p, "elf-fail", "%cost%", cost, "%from%", from, "%have%", have);
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        plugin.items().remove(p, from, cost);
        plugin.items().give(p, plugin.items().present(tier, 1, false));
        plugin.msg(p, "elf-ok", "%present%", tier.name);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
        render(p);
    }
}
