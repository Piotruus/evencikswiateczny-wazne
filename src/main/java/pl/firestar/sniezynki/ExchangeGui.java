package pl.firestar.sniezynki;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Wymiana u Elfa Pierniczka (styl jak na screenie: kolorowa ramka, skrzynie na srodku, strzalka na dole). */
public final class ExchangeGui extends Gui {
    private static final int SLOT_BACK = 40;
    private final Map<Integer, String> slotMap = new HashMap<>();

    public ExchangeGui(FirestarSniezynki plugin) {
        super(plugin);
        create(45, plugin.ev().getString("gui.exchange-title", "&#9CFF9Cᴡʏᴍɪᴀɴᴀ ᴜ ᴇʟꜰᴀ ᴘɪᴇʀɴɪᴄᴢᴋᴀ"));
    }

    private void pane(int slot, Material m) {
        inventory.setItem(slot, plugin.items().pane(m));
    }

    private static int[] slotsFor(int n) {
        return switch (n) {
            case 0 -> new int[0];
            case 1 -> new int[]{22};
            case 2 -> new int[]{21, 23};
            case 3 -> new int[]{20, 22, 24};
            default -> new int[]{19, 20, 21, 22, 23, 24, 25};
        };
    }

    @Override
    protected void render(Player p) {
        slotMap.clear();
        frame();
        // ramka: rogi czerwone, dalej zielone i biale
        int[] red = {0, 8, 36, 44};
        int[] green = {1, 7, 9, 17, 27, 35, 37, 43};
        int[] white = {2, 6, 18, 26, 38, 42};
        for (int s : red) pane(s, Material.RED_STAINED_GLASS_PANE);
        for (int s : green) pane(s, Material.LIME_STAINED_GLASS_PANE);
        for (int s : white) pane(s, Material.WHITE_STAINED_GLASS_PANE);
        inventory.setItem(SLOT_BACK, plugin.items().icon(Material.ARROW, 0, "&#FF8A8Aᴢᴀᴍᴋɴɪᴊ", null));

        List<String> ids = new ArrayList<>(plugin.chests().defs().keySet());
        int[] slots = slotsFor(ids.size());
        long bal = plugin.data().get(p.getUniqueId());
        for (int i = 0; i < slots.length && i < ids.size(); i++) {
            String id = ids.get(i);
            ChestManager.Def d = plugin.chests().def(id);
            ItemStack it = plugin.chests().item(id, 1);
            ItemMeta meta = it.getItemMeta();
            List<String> lore = new ArrayList<>();
            lore.add("");
            if (d.price() > 0) {
                lore.add("&8▸ &7Cena: &b" + Text.num(d.price()) + " pierników");
                lore.add("&8▸ &7Masz: " + (bal >= d.price() ? "&a" : "&c") + Text.num(bal) + " pierników");
            }
            for (Map.Entry<String, Integer> e : d.requires().entrySet()) {
                ChestManager.Def rd = plugin.chests().def(e.getKey());
                int have = plugin.chests().count(p, e.getKey());
                lore.add("&8▸ &7Cena: &e" + e.getValue() + "x &f" + (rd == null ? e.getKey() : rd.name()));
                lore.add("&8▸ &7Masz: " + (have >= e.getValue() ? "&a" : "&c") + have + "x");
            }
            lore.add("");
            lore.add("&8▸ &aKliknij &fLPM &aaby wymienić");
            lore.add("&8▸ &aKliknij &fShift + LPM &aaby wymienić 10 sztuk");
            meta.lore(Text.lore(lore));
            it.setItemMeta(meta);
            inventory.setItem(slots[i], it);
            slotMap.put(slots[i], id);
        }
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        if (slot == SLOT_BACK) {
            p.closeInventory();
            return;
        }
        String id = slotMap.get(slot);
        if (id == null) return;
        int times = type == ClickType.SHIFT_LEFT ? 10 : 1;
        if (type != ClickType.LEFT && type != ClickType.SHIFT_LEFT) return;
        ChestManager.Def d = plugin.chests().def(id);
        if (!plugin.chests().exchange(p, id, times)) {
            plugin.evmsg(p, "chest-not-enough");
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        plugin.evmsg(p, "chest-exchanged", "%amount%", times, "%chest%", d.name());
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.3f);
        render(p);
    }
}
