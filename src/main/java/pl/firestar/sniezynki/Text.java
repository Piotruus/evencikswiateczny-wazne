package pl.firestar.sniezynki;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Obsluga tekstow: &a, &#RRGGBB oraz MiniMessage (gradienty) w jednym stringu. */
public final class Text {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Pattern HEX = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final Pattern LEGACY = Pattern.compile("&([0-9a-fA-Fk-oK-OrR])");

    private Text() {}

    public static Component c(String s) {
        if (s == null || s.isEmpty()) return Component.empty();
        s = HEX.matcher(s).replaceAll("<#$1>");
        Matcher m = LEGACY.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(tag(m.group(1).charAt(0))));
        }
        m.appendTail(sb);
        return MM.deserialize(sb.toString());
    }

    /** Tekst na itemy - bez domyslnej kursywy. */
    public static Component item(String s) {
        return c(s).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static List<Component> lore(List<String> lines) {
        List<Component> out = new ArrayList<>();
        for (String l : lines) out.add(item(l));
        return out;
    }

    public static String rep(String s, Object... kv) {
        for (int i = 0; i + 1 < kv.length; i += 2) {
            s = s.replace(String.valueOf(kv[i]), String.valueOf(kv[i + 1]));
        }
        return s;
    }

    public static List<String> rep(List<String> lines, Object... kv) {
        List<String> out = new ArrayList<>();
        for (String l : lines) out.add(rep(l, kv));
        return out;
    }

    public static String plain(String s) {
        return PlainTextComponentSerializer.plainText().serialize(c(s));
    }

    public static String num(long n) {
        return String.format(Locale.US, "%,d", n).replace(',', ' ');
    }

    public static String time(long seconds) {
        if (seconds < 0) seconds = 0;
        long h = seconds / 3600, m = (seconds % 3600) / 60, s = seconds % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }

    private static String tag(char ch) {
        return switch (Character.toLowerCase(ch)) {
            case '0' -> "<black>";
            case '1' -> "<dark_blue>";
            case '2' -> "<dark_green>";
            case '3' -> "<dark_aqua>";
            case '4' -> "<dark_red>";
            case '5' -> "<dark_purple>";
            case '6' -> "<gold>";
            case '7' -> "<gray>";
            case '8' -> "<dark_gray>";
            case '9' -> "<blue>";
            case 'a' -> "<green>";
            case 'b' -> "<aqua>";
            case 'c' -> "<red>";
            case 'd' -> "<light_purple>";
            case 'e' -> "<yellow>";
            case 'f' -> "<white>";
            case 'k' -> "<obfuscated>";
            case 'l' -> "<bold>";
            case 'm' -> "<strikethrough>";
            case 'n' -> "<underlined>";
            case 'o' -> "<italic>";
            default -> "<reset>";
        };
    }
}
