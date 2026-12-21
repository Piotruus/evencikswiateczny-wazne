package pl.firestar.sniezynki;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Panel administracyjny (/sa). */
public final class AdminGui extends Gui {
    private final Map<Integer, PresentTier> giveSlots = new HashMap<>();
    private final Map<Integer, String> chestSlots = new HashMap<>();

    public AdminGui(FirestarSniezynki plugin) {
        super(plugin);
        create(45, cfg("gui.admin-title"));
    }

    @Override
    protected void render(Player p) {
        giveSlots.clear();
        chestSlots.clear();
        frame();
        Settings st = plugin.settings();
        Items it = plugin.items();

        // TURBO x2 / x3 / x4
        int[] turboSlots = {10, 11, 12};
        for (int i = 0; i < 3; i++) {
            int mult = 2 + i;
            inventory.setItem(turboSlots[i], it.icon(Material.BLUE_ICE, 0,
                    "<gradient:#FF55FF:#55FFFF><bold>TURBO x" + mult + "</bold></gradient>", List.of(
                            "", "&7Włącza globalne TURBO dla wszystkich.",
                            "", "&a▸ &fLPM &7- na 30 minut", "&a▸ &fPPM &7- na 2 godziny")));
        }
        inventory.setItem(13, it.icon(Material.BARRIER, 0, "&c&lWyłącz TURBO", List.of(
                "", "&7Kończy aktualne globalne TURBO.", "&7Teraz: " + plugin.turbo().describe(null))));

        inventory.setItem(15, it.icon(Material.COMPARATOR, 0, "&b&lSzansa na śnieżynkę", List.of(
                "", "&7Aktualnie: &b" + st.chance() + "%", "",
                "&a▸ &fLPM &7+0.5%  &8| &fPPM &7-0.5%",
                "&a▸ &fShift+LPM &7+0.1%  &8| &fShift+PPM &7-0.1%")));
        inventory.setItem(16, it.icon(Material.PAPER, 0, "&e&lMinimum za drop", List.of(
                "", "&7Aktualnie: &e" + st.min(), "", "&a▸ &fLPM &7+1  &8| &fPPM &7-1")));
        inventory.setItem(17, it.icon(Material.PAPER, 0, "&6&lMaksimum za drop", List.of(
                "", "&7Aktualnie: &6" + st.max(), "", "&a▸ &fLPM &7+1  &8| &fPPM &7-1")));

        boolean on = st.enabled();
        inventory.setItem(19, it.icon(on ? Material.LIME_DYE : Material.GRAY_DYE, 0,
                on ? "&a&lDropienie WŁĄCZONE" : "&c&lDropienie WYŁĄCZONE",
                List.of("", "&7Kliknij, aby przełączyć.")));
        inventory.setItem(20, it.icon(Material.REPEATER, 0, "&f&lPrzeładuj config", List.of(
                "", "&7Wczytuje config.yml ponownie.")));
        inventory.setItem(21, it.icon(Material.TNT, 0, "&c&lReset ustawień z panelu", List.of(
                "", "&7Przywraca szansę i ilość z config.yml.")));

        List<PresentTier> list = List.copyOf(plugin.tiers());
        for (int i = 0; i < list.size() && i < 7; i++) {
            PresentTier t = list.get(i);
            int slot = 29 + i;
            giveSlots.put(slot, t);
            inventory.setItem(slot, it.present(t, 1, false));
            var meta = inventory.getItem(slot).getItemMeta();
            meta.lore(Text.lore(List.of("", "&7Daj sobie ten prezent:",
                    "&a▸ &fLPM &7- 1 szt.", "&a▸ &fPPM &7- 10 szt.",
                    "&e▸ &fShift+LPM &7- edytuj drop tego prezentu")));
            inventory.getItem(slot).setItemMeta(meta);
        }

        boolean evOn = plugin.event().active();
        inventory.setItem(22, it.icon(evOn ? Material.LIME_CONCRETE : Material.RED_CONCRETE, 0,
                evOn ? "&a&lEVENT WŁĄCZONY" : "&c&lEVENT WYŁĄCZONY", List.of("", "&7Kliknij, aby przełączyć.",
                        "&7Żywych mobków: &f" + plugin.mobs().liveCount())));
        int cs = 23;
        for (ChestManager.Def cd : plugin.chests().defs().values()) {
            if (cs > 25) break;
            chestSlots.put(cs, cd.id());
            inventory.setItem(cs, it.icon(Material.CHEST, 0, cd.name(), List.of("", "&7Kliknij, aby edytować drop tej skrzyni.")));
            cs++;
        }
        inventory.setItem(4, it.snowflake("<gradient:#7DE8FF:#FFFFFF><bold>Status</bold></gradient>", List.of(
                "", "&7Szansa: &b" + st.chance() + "%", "&7Drop: &b" + st.min() + "-" + st.max(),
                "&7Globalne TURBO: " + plugin.turbo().describe(null),
                "&7Pozostało: &f" + Text.time(plugin.turbo().remainingSeconds()))));
        inventory.setItem(40, it.icon(Material.OAK_DOOR, 0, "&7Zamknij", null));
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        Settings st = plugin.settings();
        boolean right = type == ClickType.RIGHT || type == ClickType.SHIFT_RIGHT;
        boolean shift = type.isShiftClick();

        if (slot >= 10 && slot <= 12) {
            int mult = 2 + (slot - 10);
            plugin.turbo().startGlobal(mult, right ? 7200 : 1800);
        } else if (slot == 13) {
            plugin.turbo().stopGlobal(true);
        } else if (slot == 15) {
            double step = shift ? 0.1 : 0.5;
            st.setChance(st.chance() + (right ? -step : step));
        } else if (slot == 16) {
            st.setMin(st.min() + (right ? -1 : 1));
        } else if (slot == 17) {
            st.setMax(st.max() + (right ? -1 : 1));
        } else if (slot == 19) {
            st.setEnabled(!st.enabled());
        } else if (slot == 20) {
            plugin.reloadAll();
            plugin.msg(p, "admin-reloaded");
        } else if (slot == 21) {
            st.resetOverrides();
        } else if (slot == 22) {
            if (plugin.event().active()) plugin.event().stop();
            else plugin.event().start();
        } else if (chestSlots.containsKey(slot)) {
            RewardsGui.forChest(plugin, chestSlots.get(slot)).open(p);
            return;
        } else if (slot == 40) {
            p.closeInventory();
            return;
        } else if (giveSlots.containsKey(slot)) {
            PresentTier t = giveSlots.get(slot);
            if (type == ClickType.SHIFT_LEFT) {
                RewardsGui.forPresent(plugin, t.level).open(p);
                return;
            }
            plugin.items().give(p, plugin.items().present(t, right ? 10 : 1, false));
        }
        render(p);
    }
}
