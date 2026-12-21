package pl.firestar.sniezynki;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Commands implements CommandExecutor, TabCompleter {
    private static final String ADMIN = "firestar.sniezki.admin";
    private static final Pattern DURATION = Pattern.compile("(\\d+)([smhd]?)");
    private final FirestarSniezynki plugin;
    private final ExtraCommands extra;

    public Commands(FirestarSniezynki plugin) {
        this.plugin = plugin;
        this.extra = new ExtraCommands(plugin);
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        switch (c.getName().toLowerCase()) {
            case "sniezki":
                return player(s, a);
            case "sniezkiadmin":
                return admin(s, a);
            case "ulepszenia": {
                if (!(s instanceof Player p)) {
                    plugin.msg(s, "player-only");
                    return true;
                }
                new UpgradesGui(plugin).open(p);
                return true;
            }
            case "grinch":
            case "elf": {
                boolean elf = c.getName().equalsIgnoreCase("elf");
                Player target = null;
                if (s instanceof Player p) target = p;
                else if (a.length > 0) target = Bukkit.getPlayerExact(a[0]);
                if (target == null) {
                    plugin.msg(s, "player-only");
                    return true;
                }
                if (!elf) new ShopGui(plugin).open(target);
                else if (s instanceof Player && a.length > 0 && a[0].equalsIgnoreCase("prezenty")) new ElfGui(plugin).open(target);
                else new ExchangeGui(plugin).open(target);
                return true;
            }
            default:
                return false;
        }
    }

    // ------------------------------------------------------------------ gracz

    private boolean player(CommandSender s, String[] a) {
        String sub = a.length == 0 ? "saldo" : a[0].toLowerCase();
        switch (sub) {
            case "saldo": {
                if (!(s instanceof Player p)) {
                    plugin.msg(s, "player-only");
                    return true;
                }
                plugin.msg(p, "balance", "%balance%", Text.num(plugin.data().get(p.getUniqueId())));
                return true;
            }
            case "sklep": {
                if (!(s instanceof Player p)) {
                    plugin.msg(s, "player-only");
                    return true;
                }
                new ShopGui(plugin).open(p);
                return true;
            }
            case "top":
                plugin.sendTop(s);
                return true;
            default:
                plugin.msg(s, "usage", "%usage%", "/sniezki [saldo|sklep|top]");
                return true;
        }
    }

    // ------------------------------------------------------------------ admin

    private boolean admin(CommandSender s, String[] a) {
        if (!s.hasPermission(ADMIN)) {
            plugin.msg(s, "no-permission");
            return true;
        }
        if (a.length == 0) {
            if (s instanceof Player p) new AdminGui(plugin).open(p);
            else help(s);
            return true;
        }
        String sub = a[0].toLowerCase();
        switch (sub) {
            case "give": case "dodaj": case "take": case "zabierz": case "set": case "ustaw":
                return balanceCmd(s, sub, a);
            case "check": case "sprawdz": {
                if (a.length < 2) return usage(s, "/sa sprawdz <gracz>");
                OfflinePlayer t = resolve(a[1]);
                if (t == null) {
                    plugin.msg(s, "unknown-player");
                    return true;
                }
                plugin.msg(s, "balance-other", "%player%", a[1],
                        "%balance%", Text.num(plugin.data().get(t.getUniqueId())),
                        "%mined%", Text.num(plugin.data().mined(t.getUniqueId())));
                return true;
            }
            case "reset": {
                if (a.length < 2) return usage(s, "/sa reset <gracz>");
                OfflinePlayer t = resolve(a[1]);
                if (t == null) {
                    plugin.msg(s, "unknown-player");
                    return true;
                }
                plugin.data().reset(t.getUniqueId());
                plugin.msg(s, "admin-reset", "%player%", a[1]);
                return true;
            }
            case "turbo":
                return turbo(s, a);
            case "prezent": case "present": {
                if (a.length < 3) return usage(s, "/sa prezent <gracz> <poziom> [ilość]");
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) {
                    plugin.msg(s, "unknown-player");
                    return true;
                }
                long level = parseLong(a[2]);
                long amount = a.length > 3 ? parseLong(a[3]) : 1;
                PresentTier tier = level > 0 ? plugin.tier((int) level) : null;
                if (tier == null || amount <= 0 || amount > 2304) {
                    plugin.msg(s, "invalid-number");
                    return true;
                }
                plugin.items().give(t, plugin.items().present(tier, (int) amount, false));
                plugin.msg(s, "admin-present-given", "%amount%", amount, "%present%", tier.name, "%player%", t.getName());
                return true;
            }
            case "szansa": case "chance": {
                if (a.length < 2) return usage(s, "/sa szansa <0-100>");
                try {
                    double v = Double.parseDouble(a[1].replace(',', '.'));
                    plugin.settings().setChance(v);
                    plugin.msg(s, "admin-setting", "%what%", "szansa", "%value%", plugin.settings().chance() + "%");
                } catch (NumberFormatException ex) {
                    plugin.msg(s, "invalid-number");
                }
                return true;
            }
            case "ilosc": case "amount": {
                if (a.length < 3) return usage(s, "/sa ilosc <min> <max>");
                long min = parseLong(a[1]), max = parseLong(a[2]);
                if (min < 1 || max < min) {
                    plugin.msg(s, "invalid-number");
                    return true;
                }
                plugin.settings().setMin((int) min);
                plugin.settings().setMax((int) max);
                plugin.msg(s, "admin-setting", "%what%", "ilość", "%value%", plugin.settings().min() + "-" + plugin.settings().max());
                return true;
            }
            case "kopanie": case "mining": {
                if (a.length < 2) return usage(s, "/sa kopanie <on|off>");
                boolean on = a[1].equalsIgnoreCase("on") || a[1].equalsIgnoreCase("true");
                plugin.settings().setEnabled(on);
                plugin.msg(s, "admin-setting", "%what%", "dropienie", "%value%", on ? "włączone" : "wyłączone");
                return true;
            }
            case "drop": case "nagrody":
                return drop(s, a);
            case "event": case "mob": case "mobki": case "skrzynia": case "chest": case "pack": case "ulepszenie":
                return extra.handle(s, sub, a);
            case "reload": {
                plugin.reloadAll();
                plugin.msg(s, "admin-reloaded");
                return true;
            }
            default:
                help(s);
                return true;
        }
    }

    private boolean balanceCmd(CommandSender s, String sub, String[] a) {
        if (a.length < 3) return usage(s, "/sa " + sub + " <gracz> <ilość>");
        OfflinePlayer t = resolve(a[1]);
        if (t == null) {
            plugin.msg(s, "unknown-player");
            return true;
        }
        long n = parseLong(a[2]);
        if (n < 0) {
            plugin.msg(s, "invalid-number");
            return true;
        }
        UUID id = t.getUniqueId();
        switch (sub) {
            case "give", "dodaj" -> plugin.data().add(id, n);
            case "take", "zabierz" -> plugin.data().add(id, -Math.min(n, plugin.data().get(id)));
            default -> plugin.data().set(id, n);
        }
        plugin.msg(s, "admin-done", "%player%", a[1], "%balance%", Text.num(plugin.data().get(id)));
        return true;
    }

    private boolean turbo(CommandSender s, String[] a) {
        if (a.length < 2) return usage(s, "/sa turbo <2|3|4|stop> [czas] [gracz]");
        if (a[1].equalsIgnoreCase("stop")) {
            if (a.length > 2) {
                Player t = Bukkit.getPlayerExact(a[2]);
                if (t != null) plugin.turbo().stopPersonal(t.getUniqueId());
            } else {
                plugin.turbo().stopGlobal(true);
            }
            plugin.msg(s, "admin-turbo-stopped");
            return true;
        }
        long mult = parseLong(a[1]);
        int max = plugin.getConfig().getInt("turbo.max-multiplier", 4);
        if (mult < 2 || mult > max) return usage(s, "/sa turbo <2-" + max + "|stop> [czas] [gracz]");
        long seconds = parseDuration(a.length > 2 ? a[2] : plugin.getConfig().getString("turbo.default-time", "30m"));
        if (seconds <= 0) return usage(s, "/sa turbo <2|3|4> <czas np. 30m, 2h, 90s> [gracz]");
        String time = Text.time(seconds);
        if (a.length > 3) {
            Player t = Bukkit.getPlayerExact(a[3]);
            if (t == null) {
                plugin.msg(s, "unknown-player");
                return true;
            }
            plugin.turbo().startPersonal(t, (int) mult, seconds);
            plugin.msg(s, "admin-turbo-personal", "%mult%", mult, "%player%", t.getName(), "%time%", time);
        } else {
            plugin.turbo().startGlobal((int) mult, seconds);
            plugin.msg(s, "admin-turbo-global", "%mult%", mult, "%time%", time);
        }
        return true;
    }

    private void help(CommandSender s) {
        String[] lines = {
                "&b&l✦ &fPanel pierników &8(&7/sa&8)",
                "&f/sa &8- &7otwiera panel (GUI)",
                "&f/sa give|take|set <gracz> <ilość>",
                "&f/sa sprawdz|reset <gracz>",
                "&f/sa turbo <2|3|4> [czas] [gracz] &8- &7np. /sa turbo 3 1h",
                "&f/sa turbo stop [gracz]",
                "&f/sa prezent <gracz> <poziom> [ilość]",
                "&f/sa szansa <procent> &8| &f/sa ilosc <min> <max> &8| &f/sa kopanie <on|off>",
                "&f/sa drop <poziom> ... &8- &7edycja dropu z prezentów (wpisz /sa drop)",
                "&f/sa event <start|stop|status> &8| &f/sa mob <list|spawn|killall|point ...>",
                "&f/sa skrzynia <dodaj|usun|lista|drop|daj> &8| &f/sa pack <send|info> &8| &f/sa ulepszenie <gracz> <klucz> <poziom>",
                "&f/sa reload"
        };
        for (String l : lines) s.sendMessage(Text.c(l));
    }

    private boolean usage(CommandSender s, String usage) {
        plugin.msg(s, "usage", "%usage%", usage);
        return true;
    }

    // ------------------------------------------------------------------ edycja dropu z prezentow

    private void say(CommandSender s, String text) {
        s.sendMessage(Text.c(plugin.raw("prefix") + text));
    }

    private static String describe(PresentTier.Reward r) {
        String d = switch (r.type) {
            case "SNOWFLAKES" -> "pierniki " + r.min + "-" + r.max;
            case "ITEM" -> r.material.name() + " x" + r.amount + (r.model > 0 ? " (model " + r.model + ")" : "");
            case "COMMAND" -> "/" + r.command;
            default -> r.type;
        };
        return (r.name.isEmpty() ? "" : r.name + " &8» &7") + d;
    }

    private boolean drop(CommandSender s, String[] a) {
        if (a.length == 2 && s instanceof Player pl) {
            long l = parseLong(a[1]);
            if (l > 0 && plugin.tier((int) l) != null) {
                RewardsGui.forPresent(plugin, (int) l).open(pl);
                return true;
            }
        }
        if (a.length < 3) {
            String[] help = {
                    "&b&l✦ &fEdycja dropu z prezentów &8(&7/sa drop&8)",
                    "&f/sa drop <poziom> &8- &7menu do klikania (waga, usuwanie, ogłoszenie)",
                    "&f/sa drop <poziom> list",
                    "&f/sa drop <poziom> add sniezynki <min> <max> <waga>",
                    "&f/sa drop <poziom> add item <MATERIAL> <ilość> <waga> [model]",
                    "&f/sa drop <poziom> add komenda <waga> <komenda z %player%>",
                    "&f/sa drop <poziom> remove <nr>",
                    "&f/sa drop <poziom> waga <nr> <waga>",
                    "&f/sa drop <poziom> nazwa <nr> <tekst>",
                    "&f/sa drop <poziom> broadcast <nr> <on|off>",
                    "&f/sa drop <poziom> reset &8- &7wraca do wartości z config.yml"
            };
            for (String l : help) s.sendMessage(Text.c(l));
            return true;
        }
        long lv = parseLong(a[1]);
        PresentTier tier = lv > 0 ? plugin.tier((int) lv) : null;
        if (tier == null) {
            plugin.msg(s, "invalid-number");
            return true;
        }
        int level = tier.level;
        List<PresentTier.Reward> list = new ArrayList<>(tier.rewards);
        String sub = a[2].toLowerCase();

        switch (sub) {
            case "list": {
                double total = 0;
                for (PresentTier.Reward r : list) total += r.weight;
                say(s, "Nagrody poziomu &f" + level + "&7:");
                for (int i = 0; i < list.size(); i++) {
                    PresentTier.Reward r = list.get(i);
                    double pct = total > 0 ? r.weight * 100.0 / total : 0;
                    s.sendMessage(Text.c(String.format(Locale.US, " &8%d. &7%s &8- &f%.1f%% &8(waga %s)%s",
                            i + 1, describe(r), pct, fmtW(r.weight), r.broadcast ? " &8[ogłoszenie]" : "")));
                }
                return true;
            }
            case "reset": {
                plugin.resetRewards(level);
                say(s, "Poziom &f" + level + " &7wrócił do wartości z config.yml.");
                return true;
            }
            case "add": {
                if (a.length < 4) return usage(s, "/sa drop " + level + " add <sniezynki|item|komenda> ...");
                PresentTier.Reward r = null;
                switch (a[3].toLowerCase()) {
                    case "sniezynki": {
                        if (a.length < 7) return usage(s, "/sa drop " + level + " add sniezynki <min> <max> <waga>");
                        long mn = parseLong(a[4]), mx = parseLong(a[5]);
                        double w = parseDouble(a[6]);
                        if (mn < 1 || mx < mn || w < 0.01) {
                            plugin.msg(s, "invalid-number");
                            return true;
                        }
                        r = PresentTier.Reward.snowflakes((int) mn, (int) mx, w);
                        break;
                    }
                    case "item": {
                        if (a.length < 7) return usage(s, "/sa drop " + level + " add item <MATERIAL> <ilość> <waga> [model]");
                        Material m = Material.matchMaterial(a[4]);
                        long amount = parseLong(a[5]);
                        double w = parseDouble(a[6]);
                        long model = a.length > 7 ? parseLong(a[7]) : 0;
                        if (m == null || !m.isItem() || amount < 1 || amount > 64 || w < 0.01 || model < 0) {
                            plugin.msg(s, "invalid-number");
                            return true;
                        }
                        r = PresentTier.Reward.item(m, (int) amount, w, (int) model);
                        break;
                    }
                    case "komenda": {
                        if (a.length < 6) return usage(s, "/sa drop " + level + " add komenda <waga> <komenda z %player%>");
                        double w = parseDouble(a[4]);
                        if (w < 0.01) {
                            plugin.msg(s, "invalid-number");
                            return true;
                        }
                        String cmd = String.join(" ", Arrays.copyOfRange(a, 5, a.length));
                        if (cmd.startsWith("/")) cmd = cmd.substring(1);
                        r = PresentTier.Reward.command(cmd, w);
                        break;
                    }
                    default:
                        return usage(s, "/sa drop " + level + " add <sniezynki|item|komenda> ...");
                }
                list.add(r);
                plugin.saveRewards(level, list);
                say(s, "Dodano nagrodę &fnr " + list.size() + " &7do poziomu &f" + level + "&7. Nazwę zmienisz: &f/sa drop " + level + " nazwa " + list.size() + " <tekst>");
                return true;
            }
            case "remove": case "usun": case "waga": case "nazwa": case "broadcast": {
                if (a.length < 4) return usage(s, "/sa drop " + level + " " + sub + " <nr> ...");
                int idx = (int) parseLong(a[3]) - 1;
                if (idx < 0 || idx >= list.size()) {
                    plugin.msg(s, "invalid-number");
                    return true;
                }
                PresentTier.Reward r = list.get(idx);
                switch (sub) {
                    case "remove": case "usun":
                        if (list.size() <= 1) {
                            say(s, "&cPoziom musi mieć co najmniej jedną nagrodę.");
                            return true;
                        }
                        list.remove(idx);
                        break;
                    case "waga": {
                        if (a.length < 5) return usage(s, "/sa drop " + level + " waga <nr> <waga>");
                        double w = parseDouble(a[4]);
                        if (w < 0.01) {
                            plugin.msg(s, "invalid-number");
                            return true;
                        }
                        list.set(idx, r.withWeight(w));
                        break;
                    }
                    case "nazwa": {
                        if (a.length < 5) return usage(s, "/sa drop " + level + " nazwa <nr> <tekst>");
                        list.set(idx, r.withName(String.join(" ", Arrays.copyOfRange(a, 4, a.length))));
                        break;
                    }
                    default: {
                        if (a.length < 5) return usage(s, "/sa drop " + level + " broadcast <nr> <on|off>");
                        list.set(idx, r.withBroadcast(a[4].equalsIgnoreCase("on") || a[4].equalsIgnoreCase("true")));
                        break;
                    }
                }
                plugin.saveRewards(level, list);
                say(s, "Zapisano. Sprawdź: &f/sa drop " + level + " list");
                return true;
            }
            default:
                return drop(s, new String[]{"drop"});
        }
    }

    // ------------------------------------------------------------------ pomocnicze

    private OfflinePlayer resolve(String name) {
        Player on = Bukkit.getPlayerExact(name);
        if (on != null) return on;
        return Bukkit.getOfflinePlayerIfCached(name);
    }

    private static double parseDouble(String s) {
        try {
            return Double.parseDouble(s.replace(',', '.'));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String fmtW(double w) {
        return w == Math.rint(w) ? String.valueOf((long) w) : String.format(Locale.US, "%.2f", w);
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** 30m / 2h / 90s / 1d; bez jednostki = minuty. */
    private static long parseDuration(String s) {
        Matcher m = DURATION.matcher(s.toLowerCase());
        if (!m.matches()) return -1;
        long n = Long.parseLong(m.group(1));
        return switch (m.group(2)) {
            case "s" -> n;
            case "h" -> n * 3600;
            case "d" -> n * 86400;
            default -> n * 60;
        };
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> out = new ArrayList<>();
        String name = c.getName().toLowerCase();
        if (name.equals("sniezki")) {
            if (a.length == 1) out.addAll(List.of("saldo", "sklep", "top"));
        } else if (name.equals("sniezkiadmin") && s.hasPermission(ADMIN)) {
            if (a.length == 1) {
                out.addAll(List.of("give", "take", "set", "sprawdz", "reset", "turbo", "prezent",
                        "szansa", "ilosc", "kopanie", "drop", "event", "mob", "skrzynia", "pack", "ulepszenie", "reload"));
            } else if (a.length == 2) {
                switch (a[0].toLowerCase()) {
                    case "turbo" -> out.addAll(List.of("2", "3", "4", "stop"));
                    case "kopanie" -> out.addAll(List.of("on", "off"));
                    case "drop" -> out.addAll(List.of("1", "2", "3"));
                    case "event" -> out.addAll(List.of("start", "stop", "status"));
                    case "mob" -> out.addAll(List.of("list", "spawn", "killall", "point"));
                    case "skrzynia" -> out.addAll(List.of("dodaj", "usun", "lista", "drop", "daj"));
                    case "pack" -> out.addAll(List.of("send", "info"));
                    case "give", "take", "set", "sprawdz", "reset", "prezent" ->
                            Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                    default -> {
                    }
                }
            } else if (a.length == 3 && a[0].equalsIgnoreCase("drop")) {
                out.addAll(List.of("list", "add", "remove", "waga", "nazwa", "broadcast", "reset"));
            } else if (a.length == 4 && a[0].equalsIgnoreCase("drop") && a[2].equalsIgnoreCase("add")) {
                out.addAll(List.of("sniezynki", "item", "komenda"));
            } else if (a.length == 3 && a[0].equalsIgnoreCase("turbo")) {
                out.addAll(List.of("10m", "30m", "1h", "2h"));
            } else if (a.length == 4 && a[0].equalsIgnoreCase("turbo")) {
                Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
            }
        }
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase();
        out.removeIf(x -> !x.toLowerCase().startsWith(last));
        return out;
    }
}
