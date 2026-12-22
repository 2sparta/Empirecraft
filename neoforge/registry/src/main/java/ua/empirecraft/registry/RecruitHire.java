package ua.empirecraft.registry;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.RecruitPoints;
import ua.empirecraft.townyforge.api.Countries;

import java.lang.reflect.Method;
import java.util.List;
import ua.empirecraft.registry.core.HirePayment;
import java.util.Optional;

/**
 * Stage 6: hiring from the menu. The recruit appears in the city or fortress the player picked (a band: its lair), or
 * in the country's main settlement. The hire itself goes through Villager Recruits' own {@code hire}, so the army
 * limit, the nation check and the manpower/development price of townyrecruits apply exactly as for a click.
 */
final class RecruitHire {
    private RecruitHire() {}

    /** The last recruit hired from the menu (for the in-game test and /emc debug). */
    static Entity lastHired;

    /** A spot where a recruit appears: the settlement, or the country's town spawn when it has no settlement. */
    record Point(String name, String dimension, double x, double y, double z, boolean fallback) {}

    static boolean bandit(Countries.Country country) {
        return EmpireRegistry.rules().bandit(country.name());
    }

    static List<Application> options(Countries.Country country) {
        return RecruitPoints.options(EmpireRegistry.ledger(), country.id(), bandit(country));
    }

    static Integer chosen(ServerPlayer player) {
        return EmpireRegistry.ledger().recruitSpawn.get(player.getUUID());
    }

    static Point point(ServerPlayer player, Countries.Country country) {
        Application a = RecruitPoints.pick(options(country), chosen(player));
        if (a != null) return new Point(Capturing.typeName(a) + " «" + a.name + "»", a.dimension, a.x + 0.5, a.y, a.z + 0.5, false);
        if (country.spawnDimension() != null && !country.spawnDimension().isBlank())
            return new Point("спавн країни «" + country.name() + "»", country.spawnDimension(), country.spawnX(), country.spawnY(), country.spawnZ(), true);
        return null;
    }

    /** Text for the menu and /emc recruit spawn. */
    static String where(ServerPlayer player, Countries.Country country) {
        Integer picked = chosen(player);
        Point p = point(player, country);
        if (p == null) return "Немає міста чи фортеці: зареєструйте поселення через /emc buildings.";
        boolean lost = picked != null && options(country).stream().noneMatch(a -> a.id == picked);
        return "Рекрути з'являються: " + p.name() + (picked == null || lost ? " (головне поселення)" : " (ваш вибір)")
                + (lost ? ". Вибране раніше поселення недоступне." : "");
    }

    // ---- the hire ----

    /** Hires one recruit of the unit type ({@code recruit}, {@code recruit_shieldman}). Returns null on success, or why not. */
    static String hire(ServerPlayer player, String unit) {
        if (EmpireRegistry.frozen() != null) return EmpireRegistry.frozen();
        if (!net.neoforged.fml.ModList.get().isLoaded("recruits")) return "Мод Villager Recruits не завантажено.";
        Optional<Countries.Country> found = Countries.of(player.getUUID());
        if (found.isEmpty()) return "Ви не в державі.";
        Countries.Country country = found.get();
        Point p = point(player, country);
        if (p == null) return "Немає міста чи фортеці, де могли б з'явитися рекрути.";
        ServerLevel level = Villages.level(player.server, p.dimension());
        if (level == null) return "Світ «" + p.dimension() + "» недоступний.";
        Optional<EntityType<?>> type = EntityType.byString("recruits:" + unit);
        if (type.isEmpty()) return "Немає такого рекрута: " + unit;
        Price price = price(unit);
        if (price.item == null || price.amount < 0) return "Не вдалося визначити валюту або ціну найму.";
        var payment = purse(player, price.item);
        int have = payment.count();
        if (have < price.amount) {
            EmpireRegistry.LOG.debug("Hire UUID={} currency={} held={} count={}", player.getUUID(),
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(price.item),
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()), have);
            return "Не вистачає: потрібно " + price.amount + " " + price.label + " в інвентарі, у вас " + have + ".";
        }

        BlockPos column = BlockPos.containing(p.x(), p.y(), p.z());
        level.getChunk(column.getX() >> 4, column.getZ() >> 4); // load it: the recruit has to stand on real ground
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        // keep the settlement loaded for a moment (a portal ticket, 15 s), so the recruit enters the live world
        level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.PORTAL, new net.minecraft.world.level.ChunkPos(ground), 3, ground);
        Entity entity = type.get().create(level);
        if (entity == null) return "Не вдалося створити рекрута.";
        entity.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, player.getRandom().nextFloat() * 360f, 0f);
        if (entity instanceof Mob mob)
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(ground), MobSpawnType.MOB_SUMMONED, null);
        level.addFreshEntity(entity);
        boolean hired;
        try {
            hired = callHire(entity, player);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            EmpireRegistry.LOG.error("Recruit hire from the menu failed", ex);
            hired = false;
        }
        if (!hired) {
            entity.discard();
            return "Найм не відбувся (причину написано вище).";
        }
        payment.take(price.amount, ItemStack::shrink);
        player.getInventory().setChanged();
        lastHired = entity;
        player.sendSystemMessage(EmpireRegistry.header("Найнято! Рекрут чекає: " + p.name() + " (" + ground.getX() + " " + ground.getY() + " " + ground.getZ() + ")."));
        return null;
    }

    private static HirePayment<ItemStack> purse(ServerPlayer player, Item currency) {
        var slots = new java.util.ArrayList<>(player.getInventory().items);
        slots.addAll(player.getInventory().offhand);
        return new HirePayment<>(slots, stack -> stack.is(currency) ? stack.getCount() : 0);
    }

    /** Takes this many coins (the recruits' currency) from the inventory. Returns null on success, or why not. */
    static String pay(ServerPlayer player, int amount) {
        Price price = price("recruit");
        if (price.item == null) return "Не вдалося визначити валюту.";
        var payment = purse(player, price.item);
        if (payment.count() < amount)
            return "Не вистачає: потрібно " + amount + " " + price.name + " в інвентарі, у вас " + payment.count() + ".";
        payment.take(amount, ItemStack::shrink);
        player.getInventory().setChanged();
        return null;
    }

    static boolean callHire(Entity recruit, ServerPlayer player) throws ReflectiveOperationException {
        for (Method m : recruit.getClass().getMethods())
            if (m.getName().equals("hire") && m.getParameterCount() == 3 && m.getParameterTypes()[2] == boolean.class)
                return (Boolean) m.invoke(recruit, player, null, false); // false: our own message below
        throw new NoSuchMethodException("hire");
    }

    record Price(Item item, int amount, String label, String name) {}

    /** How the hire currency is named to players: coins, ingots, or the item id. */
    static String currencyName(String currency) {
        if (currency.endsWith("gold_coin")) return "золотих монет";
        if (currency.endsWith("silver_coin")) return "срібних монет";
        if (currency.endsWith("bronze_coin")) return "бронзових монет";
        if (currency.contains("gold")) return "золотих злитків";
        return "шт. " + currency;
    }

    /** Gold price from Villager Recruits' own config, so the menu and a click cost the same. */
    static Price price(String unit) {
        try {
            Class<?> config = Class.forName("com.talhanation.recruits.config.RecruitsServerConfig");
            String key = "recruit_shieldman".equals(unit) ? "ShieldmanCost" : "RecruitCost";
            int amount = ((Number) ((net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<?>) config.getField(key).get(null)).get()).intValue();
            String currency = String.valueOf(((net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<?>) config.getField("RecruitCurrency").get(null)).get());
            Optional<Item> item = Villages.item(currency);
            return new Price(item.orElse(null), amount, currencyName(currency) + " (" + currency + ")", currencyName(currency));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return new Price(null, 0, "", "монет");
        }
    }

    // ---- commands ----

    /** /emc recruit ... */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("recruit")
                .then(Commands.literal("spawn").executes(RecruitHire::showSpawn)
                        .then(Commands.literal("auto").executes(c -> choose(c, null)))
                        .then(Commands.argument("settlement", StringArgumentType.greedyString()).executes(c -> choose(c, StringArgumentType.getString(c, "settlement")))))
                .then(Commands.literal("hire")
                        .then(Commands.literal("recruit").executes(c -> hireCmd(c, "recruit")))
                        .then(Commands.literal("shieldman").executes(c -> hireCmd(c, "recruit_shieldman"))));
    }

    private static int showSpawn(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        Optional<Countries.Country> country = Countries.of(player.getUUID());
        if (country.isEmpty()) return fail(c, "Ви не в державі.");
        say(c, where(player, country.get()));
        StringBuilder list = new StringBuilder("Можна вибрати: ");
        for (Application a : options(country.get())) list.append("#").append(a.id).append(" ").append(a.name).append(" (").append(Capturing.typeName(a)).append("); ");
        return say(c, list + "/emc recruit spawn <назва або номер> | auto");
    }

    private static int choose(CommandContext<CommandSourceStack> c, String text) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        String error = choose(player, text);
        return error == null ? say(c, where(player, Countries.of(player.getUUID()).orElseThrow())) : fail(c, error);
    }

    /** Sets (or with null clears) the player's pick. Returns null on success, or why not. */
    static String choose(ServerPlayer player, String text) {
        if (EmpireRegistry.frozen() != null) return EmpireRegistry.frozen();
        Optional<Countries.Country> country = Countries.of(player.getUUID());
        if (country.isEmpty()) return "Ви не в державі.";
        if (text == null) {
            EmpireRegistry.ledger().recruitSpawn.remove(player.getUUID());
            EmpireRegistry.dirty();
            return null;
        }
        Application a = Capturing.settlement(text);
        if (a == null || options(country.get()).stream().noneMatch(o -> o.id == a.id))
            return "Рекрутів можна викликати лише в містах і фортецях вашої країни" + (bandit(country.get()) ? " (у банди — у лігві)" : "") + ".";
        EmpireRegistry.ledger().recruitSpawn.put(player.getUUID(), a.id);
        EmpireRegistry.dirty();
        return null;
    }

    private static int hireCmd(CommandContext<CommandSourceStack> c, String unit) throws CommandSyntaxException {
        String error = hire(c.getSource().getPlayerOrException(), unit);
        return error == null ? 1 : fail(c, error);
    }

    private static int say(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text).withStyle(ChatFormatting.RED));
        return 0;
    }
}
