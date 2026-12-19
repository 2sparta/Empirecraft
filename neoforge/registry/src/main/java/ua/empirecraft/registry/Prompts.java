package ua.empirecraft.registry;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Text fields of the chest menus: the menu closes, the player types one chat line (not broadcast), the menu opens
 * again with the value. «скасувати» or two minutes of silence drop the prompt.
 */
final class Prompts {
    private record Pending(BiConsumer<ServerPlayer, String> answer, long expires) {}

    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    private Prompts() {}

    static void ask(ServerPlayer player, String question, BiConsumer<ServerPlayer, String> answer) {
        PENDING.put(player.getUUID(), new Pending(answer, System.nanoTime() + TimeUnit.MINUTES.toNanos(2)));
        player.closeContainer();
        player.sendSystemMessage(EmpireRegistry.header(question));
        player.sendSystemMessage(Component.literal("Напишіть відповідь у чат (її ніхто не побачить) або «скасувати».")
                .withStyle(ChatFormatting.GRAY));
    }

    /** True when the line was an answer and must not reach the public chat. */
    static boolean capture(ServerPlayer player, String text) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null) return false;
        if (System.nanoTime() > pending.expires) return false;
        String line = text == null ? "" : text.trim();
        player.server.execute(() -> {
            if (line.equalsIgnoreCase("скасувати") || line.equalsIgnoreCase("cancel")) {
                player.sendSystemMessage(EmpireRegistry.header("Скасовано."));
                Menus.reopen(player);
            } else {
                pending.answer.accept(player, line);
            }
        });
        return true;
    }

    static void forget(UUID player) {
        PENDING.remove(player);
    }

    static void clear() {
        PENDING.clear();
    }
}
