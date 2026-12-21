package pl.firestar.sniezynki;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/** Tworzenie i rozpoznawanie itemow pluginu. */
public final class Items {
    private final FirestarSniezynki plugin;
    private final NamespacedKey typeKey;
    private final NamespacedKey levelKey;

    public Items(FirestarSniezynki plugin) {
        this.plugin = plugin;
        this.typeKey = new NamespacedKey(plugin, "type");
        this.levelKey = new NamespacedKey(plugin, "level");
    }

    public static Material mat(String s, Material def) {
        if (s == null) return def;
        Material m = Material.matchMaterial(s);
        return m == null ? def : m;
    }

    /** Ogolna ikona do GUI. */
    public ItemStack icon(Material m, int model, String name, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Text.item(name));
        if (lore != null) meta.lore(Text.lore(lore));
        if (model > 0) meta.setCustomModelData(model);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        it.setItemMeta(meta);
        return it;
    }

    public ItemStack decode(String b64) {
        try {
            return ItemStack.deserializeBytes(java.util.Base64.getDecoder().decode(b64));
        } catch (Throwable t) {
            return null;
        }
    }

    public void applyModel(ItemMeta m, String model) {
        if (model == null || model.isEmpty()) return;
        NamespacedKey k = NamespacedKey.fromString(model);
        if (k == null) return;
        try {
            m.setItemModel(k);
        } catch (Throwable ignored) {
        }
    }

    public ItemStack modelItem(String model) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        applyModel(m, model);
        it.setItemMeta(m);
        return it;
    }

    public ItemStack pane(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.text(" "));
        it.setItemMeta(meta);
        return it;
    }

    /** Ikona sniezynki (wyglad z resource packa). */
    public ItemStack snowflake(String name, List<String> lore) {
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("snowflake");
        Material m = mat(s == null ? null : s.getString("material"), Material.PAPER);
        int model = s == null ? 4001 : s.getInt("model", 4001);
        ItemStack it = icon(m, model, name, lore);
        ItemMeta meta = it.getItemMeta();
        applyModel(meta, plugin.ev().getString("currency.item-model", "firestarevent:piernik"));
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, "snowflake");
        it.setItemMeta(meta);
        return it;
    }

    public ItemStack present(PresentTier t, int amount, boolean open) {
        ItemStack it = icon(t.material, open ? t.modelOpen : t.model, t.name,
                Text.rep(t.lore, "%level%", t.level, "%price%", t.price));
        it.setAmount(Math.max(1, amount));
        ItemMeta meta = it.getItemMeta();
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, "present");
        meta.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, t.level);
        it.setItemMeta(meta);
        return it;
    }

    /** Prezent z dopisanym opisem sklepu (ceny, klikniecia). */
    public ItemStack presentIcon(PresentTier t, long balance) {
        ItemStack it = present(t, 1, false);
        List<String> lines = new ArrayList<>(Text.rep(t.lore, "%level%", t.level, "%price%", t.price));
        lines.addAll(plugin.getConfig().getStringList("gui.shop-lore"));
        lines = Text.rep(lines, "%price%", Text.num(t.price), "%balance%", Text.num(balance));
        long count = t.price > 0 ? balance / t.price : 0;
        lines.add("");
        if (count > 0) {
            lines.add(Text.rep(plugin.getConfig().getString("gui.afford-yes", "&aStać Cię na: &f%count% szt."),
                    "%count%", count));
        } else {
            lines.add(Text.rep(plugin.getConfig().getString("gui.afford-no", "&cBrakuje Ci: &f%missing% ✦"),
                    "%missing%", Text.num(t.price - balance)));
        }
        ItemMeta meta = it.getItemMeta();
        meta.lore(Text.lore(lines));
        it.setItemMeta(meta);
        return it;
    }

    public int presentLevel(ItemStack it) {
        if (it == null || it.getType().isAir() || !it.hasItemMeta()) return 0;
        var pdc = it.getItemMeta().getPersistentDataContainer();
        String type = pdc.get(typeKey, PersistentDataType.STRING);
        Integer lv = pdc.get(levelKey, PersistentDataType.INTEGER);
        return "present".equals(type) && lv != null ? lv : 0;
    }

    public boolean isPluginItem(ItemStack it) {
        if (it == null || it.getType().isAir() || !it.hasItemMeta()) return false;
        return it.getItemMeta().getPersistentDataContainer().has(typeKey, PersistentDataType.STRING);
    }

    public int count(Player p, int level) {
        int n = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) {
            if (presentLevel(it) == level) n += it.getAmount();
        }
        return n;
    }

    public void remove(Player p, int level, int amount) {
        ItemStack[] contents = p.getInventory().getStorageContents();
        for (int i = 0; i < contents.length && amount > 0; i++) {
            ItemStack it = contents[i];
            if (presentLevel(it) != level) continue;
            int take = Math.min(amount, it.getAmount());
            amount -= take;
            if (take >= it.getAmount()) contents[i] = null;
            else it.setAmount(it.getAmount() - take);
        }
        p.getInventory().setStorageContents(contents);
    }

    public void give(Player p, ItemStack it) {
        for (ItemStack left : p.getInventory().addItem(it).values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), left);
        }
    }
}
