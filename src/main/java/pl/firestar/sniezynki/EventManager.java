package pl.firestar.sniezynki;

import org.bukkit.entity.Player;

/** Stan eventu (start/stop) i swiat eventu. */
public final class EventManager {
    private final FirestarSniezynki plugin;

    public EventManager(FirestarSniezynki plugin) {
        this.plugin = plugin;
    }

    public boolean active() {
        return plugin.settings().eventActive();
    }

    public String worldName() {
        return plugin.ev().getString("event.world", "eventswiateczny");
    }

    public boolean inEventWorld(Player p) {
        return p.getWorld().getName().equalsIgnoreCase(worldName());
    }

    public void start() {
        plugin.settings().setEventActive(true);
        plugin.evbroadcast("event-start");
    }

    public void stop() {
        plugin.settings().setEventActive(false);
        plugin.mobs().killAll();
        plugin.evbroadcast("event-stop");
    }
}
