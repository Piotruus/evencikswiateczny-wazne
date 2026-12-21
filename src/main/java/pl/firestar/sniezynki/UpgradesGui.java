package pl.firestar.sniezynki;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ulepszenia za pierniki. */
public final class UpgradesGui extends Gui {
    private final Map<Integer, String> slotMap = new HashMap<>();

    public UpgradesGui(FirestarSniezynki plugin) {
        super(plugin);
        create(27, plugin.ev().getString("gui.upgrades-title", "&#7DE8FFᴜʟᴇᴘꜱᴢᴇɴɪᴀ"));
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
        inventory.setItem(4, plugin.items().snowflake(cfg("gui.balance-name"),
                List.of("", "&7Masz: &b" + Text.num(bal) + " pierników", "",
                        "&7Ulepszenia działają tylko na świecie &f" + plugin.event().worldName())));
        List<Upgrades.Def> defs = new ArrayList<>(plugin.upgrades().all());
        int[] slots = slotsFor(defs.size());
        for (int i = 0; i < slots.length && i < defs.size(); i++) {
            Upgrades.Def d = defs.get(i);
            int lv = plugin.upgrades().level(p.getUniqueId(), d.id());
            List<String> lore = new ArrayList<>();
            lore.add("");
            lore.addAll(d.desc());
            lore.add("");
            lore.add("&7Poziom: &f" + lv + "&8/&f" + d.max());
            lore.add("&7Efekt teraz: &f" + effect(d, lv));
            if (lv >= d.max()) {
                lore.add("");
                lore.add("&a&lMAKSYMALNY POZIOM");
            } else {
                lore.add("&7Następny poziom: &f" + effect(d, lv + 1));
                lore.add("");
                long cost = plugin.upgrades().cost(d, lv);
                lore.add("&7Koszt: " + (bal >= cost ? "&b" : "&c") + Text.num(cost) + " pierników");
                lore.add("&e➤ &7Kliknij, aby ulepszyć");
            }
            slotMap.put(slots[i], d.id());
            inventory.setItem(slots[i], plugin.items().icon(d.icon(), 0, d.name(), lore));
        }
        inventory.setItem(22, plugin.items().icon(Material.BARRIER, 0, "&#FF8A8Aᴢᴀᴍᴋɴɪᴊ", null));
    }

    private static String effect(Upgrades.Def d, int lv) {
        if (d.id().equals("speed")) return lv <= 0 ? "brak" : "Szybkość " + lv;
        return "+" + Math.round(lv * d.perLevel() * 100) + "%";
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        if (slot == 22) {
            p.closeInventory();
            return;
        }
        String id = slotMap.get(slot);
        if (id == null) return;
        Upgrades.Def d = plugin.upgrades().def(id);
        if (d == null) return;
        int lv = plugin.upgrades().level(p.getUniqueId(), id);
        if (lv >= d.max()) {
            plugin.evmsg(p, "upgrade-max");
            return;
        }
        long cost = plugin.upgrades().cost(d, lv);
        if (!plugin.data().take(p.getUniqueId(), cost)) {
            plugin.msg(p, "not-enough", "%price%", Text.num(cost), "%balance%", Text.num(plugin.data().get(p.getUniqueId())));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        plugin.data().setUpgrade(p.getUniqueId(), id, lv + 1);
        plugin.evmsg(p, "upgrade-bought", "%name%", d.name(), "%level%", lv + 1, "%price%", Text.num(cost));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
        render(p);
    }
}
