package pl.firestar.sniezynki;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public abstract class Gui implements InventoryHolder {
    protected final FirestarSniezynki plugin;
    protected Inventory inventory;

    protected Gui(FirestarSniezynki plugin) {
        this.plugin = plugin;
    }

    protected void create(int size, String title) {
        inventory = Bukkit.createInventory(this, size, Text.c(title));
    }

    protected abstract void render(Player p);

    public abstract void click(Player p, int slot, ClickType type);

    public void open(Player p) {
        render(p);
        p.openInventory(inventory);
        p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.6f, 1.2f);
    }

    /** Czyste menu: bez szyb i wypelniaczy, tylko elementy. */
    protected void frame() {
        inventory.clear();
    }

    protected String cfg(String path) {
        return plugin.getConfig().getString(path, "");
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
