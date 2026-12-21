package pl.firestar.sniezynki;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

/** Komendy administracyjne eventu: /sa event | mob | skrzynia | pack | ulepszenie */
public final class ExtraCommands {
    private final FirestarSniezynki plugin;

    public ExtraCommands(FirestarSniezynki plugin) {
        this.plugin = plugin;
    }

    private void say(CommandSender s, String text) {
        s.sendMessage(Text.c(plugin.raw("prefix") + text));
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private boolean usage(CommandSender s, String u) {
        plugin.msg(s, "usage", "%usage%", u);
        return true;
    }

    public boolean handle(CommandSender s, String sub, String[] a) {
        switch (sub) {
            case "event":
                return event(s, a);
            case "mob":
            case "mobki":
                return mob(s, a);
            case "skrzynia":
            case "chest":
                return chest(s, a);
            case "pack":
                return pack(s, a);
            case "ulepszenie":
                return upgrade(s, a);
            default:
                return false;
        }
    }

    // ------------------------------------------------------------------ event
    private boolean event(CommandSender s, String[] a) {
        String act = a.length > 1 ? a[1].toLowerCase() : "status";
        switch (act) {
            case "start" -> plugin.event().start();
            case "stop" -> plugin.event().stop();
            default -> plugin.evmsg(s, "event-status", "%state%", plugin.event().active() ? "&aWŁĄCZONY" : "&cWYŁĄCZONY",
                    "%world%", plugin.event().worldName(), "%mobs%", plugin.mobs().liveCount());
        }
        return true;
    }

    // ------------------------------------------------------------------ mobki
    private boolean mob(CommandSender s, String[] a) {
        if (a.length < 2) return usage(s, "/sa mob <list|spawn|killall|point>");
        switch (a[1].toLowerCase()) {
            case "list": {
                say(s, "Typy mobków: &f" + String.join("&7, &f", plugin.mobs().defs().keySet()));
                say(s, "Żywych mobków: &f" + plugin.mobs().liveCount() + " &7| punktów: &f" + plugin.mobs().points().size());
                return true;
            }
            case "killall": {
                plugin.mobs().killAll();
                say(s, "Usunięto wszystkie mobki eventu.");
                return true;
            }
            case "spawn": {
                if (!(s instanceof Player p)) {
                    plugin.msg(s, "player-only");
                    return true;
                }
                if (a.length < 3 || !plugin.mobs().defs().containsKey(a[2])) {
                    return usage(s, "/sa mob spawn <" + String.join("|", plugin.mobs().defs().keySet()) + ">");
                }
                plugin.mobs().spawn(plugin.mobs().defs().get(a[2]), p.getLocation(), null);
                say(s, "Zespawnowano &f" + a[2] + "&7.");
                return true;
            }
            case "point": {
                if (a.length < 3) return usage(s, "/sa mob point <add|list|remove|tp>");
                switch (a[2].toLowerCase()) {
                    case "add": {
                        if (!(s instanceof Player p)) {
                            plugin.msg(s, "player-only");
                            return true;
                        }
                        if (a.length < 5 || !plugin.mobs().defs().containsKey(a[3])) {
                            return usage(s, "/sa mob point add <" + String.join("|", plugin.mobs().defs().keySet()) + "> <max> [respawn-sek]");
                        }
                        long max = num(a[4]);
                        long resp = a.length > 5 ? num(a[5]) : 0;
                        if (max < 1 || resp < 0) {
                            plugin.msg(s, "invalid-number");
                            return true;
                        }
                        plugin.mobs().addPoint(a[3], p.getLocation(), (int) max, (int) resp);
                        say(s, "Dodano punkt odradzania: &f" + a[3] + " &7(max " + max + ").");
                        return true;
                    }
                    case "list": {
                        List<MobManager.Point> pts = plugin.mobs().points();
                        if (pts.isEmpty()) say(s, "Brak punktów odradzania.");
                        for (int i = 0; i < pts.size(); i++) {
                            MobManager.Point p = pts.get(i);
                            say(s, "&f" + (i + 1) + ". &7" + p.type + " max " + p.max + " @ " + p.loc.getWorld().getName() + " "
                                    + p.loc.getBlockX() + " " + p.loc.getBlockY() + " " + p.loc.getBlockZ());
                        }
                        return true;
                    }
                    case "remove": {
                        if (a.length < 4) return usage(s, "/sa mob point remove <nr>");
                        if (!plugin.mobs().removePoint((int) num(a[3]) - 1)) plugin.msg(s, "invalid-number");
                        else say(s, "Usunięto punkt.");
                        return true;
                    }
                    case "tp": {
                        if (!(s instanceof Player p)) {
                            plugin.msg(s, "player-only");
                            return true;
                        }
                        int idx = a.length > 3 ? (int) num(a[3]) - 1 : -1;
                        if (idx < 0 || idx >= plugin.mobs().points().size()) {
                            plugin.msg(s, "invalid-number");
                            return true;
                        }
                        p.teleport(plugin.mobs().points().get(idx).loc);
                        return true;
                    }
                    default:
                        return usage(s, "/sa mob point <add|list|remove|tp>");
                }
            }
            default:
                return usage(s, "/sa mob <list|spawn|killall|point>");
        }
    }

    // ------------------------------------------------------------------ skrzynie
    private boolean chest(CommandSender s, String[] a) {
        if (a.length < 2) return usage(s, "/sa skrzynia <dodaj|usun|lista|drop|daj>");
        Map<String, ChestManager.Def> defs = plugin.chests().defs();
        String ids = String.join("|", defs.keySet());
        switch (a[1].toLowerCase()) {
            case "lista": {
                List<String> l = plugin.chests().showList();
                if (l.isEmpty()) say(s, "Brak postawionych skrzyń do podglądu.");
                for (String x : l) say(s, "&f" + x);
                return true;
            }
            case "usun": {
                if (a.length < 3) return usage(s, "/sa skrzynia usun <nr>");
                if (!plugin.chests().removeShow((int) num(a[2]) - 1)) plugin.msg(s, "invalid-number");
                else say(s, "Usunięto skrzynię podglądową.");
                return true;
            }
            case "dodaj": {
                if (!(s instanceof Player p)) {
                    plugin.msg(s, "player-only");
                    return true;
                }
                if (a.length < 3 || !defs.containsKey(a[2])) return usage(s, "/sa skrzynia dodaj <" + ids + ">");
                Location l = p.getLocation();
                l.setX(l.getBlockX() + 0.5);
                l.setZ(l.getBlockZ() + 0.5);
                plugin.chests().addShow(a[2], l, p.getLocation().getYaw() + 180f);
                say(s, "Postawiono skrzynię podglądową &f" + a[2] + "&7. Kliknięcie otwiera podgląd dropu.");
                return true;
            }
            case "drop": {
                if (!(s instanceof Player p)) {
                    plugin.msg(s, "player-only");
                    return true;
                }
                if (a.length < 3 || !defs.containsKey(a[2])) return usage(s, "/sa skrzynia drop <" + ids + ">");
                RewardsGui.forChest(plugin, a[2]).open(p);
                return true;
            }
            case "daj": {
                if (a.length < 4 || !defs.containsKey(a[3])) return usage(s, "/sa skrzynia daj <gracz> <" + ids + "> [ilość]");
                Player t = Bukkit.getPlayerExact(a[2]);
                long n = a.length > 4 ? num(a[4]) : 1;
                if (t == null) {
                    plugin.msg(s, "unknown-player");
                    return true;
                }
                if (n < 1 || n > 2304) {
                    plugin.msg(s, "invalid-number");
                    return true;
                }
                plugin.items().give(t, plugin.chests().item(a[3], (int) n));
                say(s, "Dałeś &f" + n + "x " + a[3] + " &7graczowi &f" + t.getName() + "&7.");
                return true;
            }
            default:
                return usage(s, "/sa skrzynia <dodaj|usun|lista|drop|daj>");
        }
    }

    // ------------------------------------------------------------------ paczka
    private boolean pack(CommandSender s, String[] a) {
        String act = a.length > 1 ? a[1].toLowerCase() : "info";
        if (act.equals("send")) {
            if (!plugin.pack().ready()) {
                say(s, "&cPaczka nie jest gotowa (sprawdź resourcepack w event.yml i konsolę).");
                return true;
            }
            if (a.length > 2) {
                Player t = Bukkit.getPlayerExact(a[2]);
                if (t == null) {
                    plugin.msg(s, "unknown-player");
                    return true;
                }
                plugin.pack().send(t);
                plugin.evmsg(s, "pack-sent", "%player%", t.getName());
            } else {
                for (Player t : Bukkit.getOnlinePlayers()) plugin.pack().send(t);
                say(s, "Wysłano paczkę wszystkim graczom.");
            }
            return true;
        }
        say(s, "Paczka: " + (plugin.pack().ready() ? "&a" + plugin.pack().url() : "&cniegotowa"));
        return true;
    }

    // ------------------------------------------------------------------ ulepszenia
    private boolean upgrade(CommandSender s, String[] a) {
        if (a.length < 4) return usage(s, "/sa ulepszenie <gracz> <klucz> <poziom>");
        Player t = Bukkit.getPlayerExact(a[1]);
        if (t == null) {
            plugin.msg(s, "unknown-player");
            return true;
        }
        Upgrades.Def d = plugin.upgrades().def(a[2]);
        long lv = num(a[3]);
        if (d == null || lv < 0 || lv > d.max()) {
            return usage(s, "/sa ulepszenie <gracz> <" + String.join("|", plugin.upgrades().all().stream().map(Upgrades.Def::id).toList()) + "> <0-max>");
        }
        plugin.data().setUpgrade(t.getUniqueId(), d.id(), (int) lv);
        say(s, "Ustawiono &f" + d.id() + " &7= &f" + lv + " &7dla &f" + t.getName() + "&7.");
        return true;
    }
}
