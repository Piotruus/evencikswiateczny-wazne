package pl.firestar.sniezynki;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Podglad dropu ze skrzyni (jak na screenie: nagrody w siatce, skrzynia z opisem na dole). */
public final class ChestPreviewGui extends Gui {
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};
    private final String id;

    public ChestPreviewGui(FirestarSniezynki plugin, String id) {
        super(plugin);
        this.id = id;
        ChestManager.Def d = plugin.chests().def(id);
        create(54, Text.rep(plugin.ev().getString("gui.preview-title", "&#FF9A7Aᴅʀᴏᴘ - %chest%"),
                "%chest%", d == null ? id : Text.plain(d.name())));
    }

    @Override
    protected void render(Player p) {
        frame();
        ChestManager.Def d = plugin.chests().def(id);
        if (d == null) return;
        List<PresentTier.Reward> list = plugin.chests().rewards(id);
        double total = 0;
        for (PresentTier.Reward r : list) total += r.weight;
        boolean chances = plugin.ev().getBoolean("chests.preview-chances", true);
        for (int i = 0; i < list.size() && i < SLOTS.length; i++) {
            PresentTier.Reward r = list.get(i);
            ItemStack icon = null;
            if (r.type.equals("STACK")) icon = plugin.items().decode(r.data);
            else if (r.type.equals("ITEM")) icon = new ItemStack(r.material, Math.max(1, r.amount));
            if (icon == null) {
                icon = plugin.items().snowflake(r.name.isEmpty() ? "&b" + r.min + "-" + r.max + " pierników" : r.name, null);
                if (!r.type.equals("SNOWFLAKES")) icon = plugin.items().icon(Material.PAPER, 0, r.name.isEmpty() ? "&eNagroda" : r.name, null);
            }
            icon = icon.clone();
            if (chances && total > 0) {
                ItemMeta meta = icon.getItemMeta();
                List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
                if (meta.lore() != null) lore.addAll(meta.lore());
                lore.add(Text.item(""));
                lore.add(Text.item("&7Szansa: &f" + String.format(Locale.US, "%.2f", r.weight * 100.0 / total) + "%"));
                meta.lore(lore);
                icon.setItemMeta(meta);
            }
            inventory.setItem(SLOTS[i], icon);
        }
        if (list.isEmpty()) {
            inventory.setItem(22, plugin.items().icon(Material.BARRIER, 0, "&cBrak dropu", List.of("", "&7Admin: &f/sa skrzynia drop " + id)));
        }
        // skrzynia + opis jak na screenie ("zdobedziesz za ... wymienisz u Elfa")
        ItemStack chest = plugin.chests().item(id, 1);
        ItemMeta meta = chest.getItemMeta();
        List<String> lines = new ArrayList<>();
        lines.add("");
        StringBuilder price = new StringBuilder();
        if (d.price() > 0) price.append("&b").append(Text.num(d.price())).append(" pierników");
        for (Map.Entry<String, Integer> e : d.requires().entrySet()) {
            ChestManager.Def rd = plugin.chests().def(e.getKey());
            if (price.length() > 0) price.append(" &7+ ");
            price.append("&e").append(e.getValue()).append("x ").append(rd == null ? e.getKey() : rd.name());
        }
        lines.add("&8• &7Skrzynię zdobędziesz za " + price);
        lines.add("&8• &7wymienisz ją u &aElfa Pierniczka");
        meta.lore(Text.lore(lines));
        chest.setItemMeta(meta);
        inventory.setItem(49, chest);
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
    }
}
