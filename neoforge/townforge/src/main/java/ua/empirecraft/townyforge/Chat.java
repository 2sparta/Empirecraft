package ua.empirecraft.townyforge;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * How {@code /t} speaks: gold headings between two rules, a quiet colour for what is said and a bright one for what
 * matters, commands and buttons that can be clicked. One place, so that every answer looks the same.
 */
public final class Chat {
    private static final int GOLD = 0xE8B84A, TEXT = 0xE6DCC8, FAINT = 0xA79C86, VALUE = 0xFFE9A8, COMMAND = 0x8FD0E8, GOOD = 0x9CCB6B, BAD = 0xE07A5F, RULE = 0x7A5C2E;
    /** «names», /commands with their arguments, and numbers. */
    private static final Pattern BRIGHT = Pattern.compile("«[^»]+»|(?<![\\p{L}\\p{N}/])/[a-z]+(?: (?:[a-z]+(?:\\|[a-z]+)*(?![\\p{L}\\p{N}])|<[^>]+>))*|(?<![\\p{L}\\p{N}])\\d+(?:[.,]\\d+)?");

    private Chat() {}

    static MutableComponent color(String text, int color) {
        return Component.literal(text).withStyle(s -> s.withColor(color));
    }

    /** One answer: a small gold mark, then the text with its names, numbers and commands picked out. */
    public static MutableComponent say(String text) {
        return color("✦ ", GOLD).append(paint(text, TEXT));
    }

    /** The same for a refusal. */
    static MutableComponent refuse(String text) {
        return color("✘ ", BAD).append(paint(text, BAD));
    }

    /** Names, numbers and commands in the text stand out; a command is put into the chat line by a click. */
    static MutableComponent paint(String text, int base) {
        MutableComponent out = Component.empty();
        Matcher found = BRIGHT.matcher(text);
        int at = 0;
        while (found.find()) {
            if (found.start() > at) out.append(color(text.substring(at, found.start()), base));
            String word = found.group();
            out.append(word.startsWith("/") ? command(word) : color(word, VALUE));
            at = found.end();
        }
        if (at < text.length()) out.append(color(text.substring(at), base));
        return out;
    }

    /** A command to click: it goes into the chat line up to its first argument, and the player finishes it. */
    static MutableComponent command(String command) {
        int argument = command.indexOf('<');
        String typed = argument < 0 ? command : command.substring(0, argument);
        return Component.literal(command).withStyle(Style.EMPTY.withColor(COMMAND).withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, typed))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Натисніть, щоб вписати в чат"))));
    }

    /** ─────── Київ ─────── */
    static MutableComponent title(String name) {
        String rule = " ".repeat(Math.max(4, 22 - name.length() / 2));
        return line(rule).append(color("  ❖ ", GOLD)).append(Component.literal(name).withStyle(s -> s.withColor(GOLD).withBold(true))).append(color(" ❖  ", GOLD)).append(line(rule));
    }

    static MutableComponent rule() {
        return line(" ".repeat(56));
    }

    private static MutableComponent line(String spaces) {
        return Component.literal(spaces).withStyle(s -> s.withColor(RULE).withStrikethrough(true));
    }

    /** "  Жителів: 3" */
    static MutableComponent row(String label, String value) {
        return color("  " + label + ": ", FAINT).append(color(value, VALUE));
    }

    /** "  Розвиток: 12 / +3" as the stats give it. */
    static MutableComponent row(String line) {
        int colon = line.indexOf(':');
        return colon < 0 ? paint("  " + line, TEXT) : row(line.substring(0, colon), line.substring(colon + 1).trim());
    }

    /** A section's name inside a longer answer. */
    static MutableComponent section(String name) {
        return color(" ▸ " + name, GOLD);
    }

    /** "  ✔ Двері й важелі" */
    static MutableComponent allowed(boolean yes, String text, String about) {
        MutableComponent out = color(yes ? "  ✔ " : "  ✘ ", yes ? GOOD : BAD).append(color(text, TEXT));
        return about.isEmpty() ? out : out.append(color(" " + about, FAINT));
    }

    /** [Меню]: runs the command, or only writes it when it still needs an argument (ends with a space). */
    static MutableComponent button(String label, String command, String about) {
        boolean unfinished = command.endsWith(" ");
        return Component.literal("[" + label + "]").withStyle(Style.EMPTY.withColor(COMMAND)
                .withClickEvent(new ClickEvent(unfinished ? ClickEvent.Action.SUGGEST_COMMAND : ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(about + "\n").append(color(command.trim(), FAINT)))));
    }

    static MutableComponent buttons(MutableComponent... all) {
        MutableComponent out = Component.literal(" ");
        for (MutableComponent one : all) out.append(" ").append(one);
        return out;
    }
}
