package ua.empirecraft.townyforge;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** The Towny command surface the players had on the plugin, minus what now lives elsewhere. */
public final class TownCommands {
    private TownCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        var town = dispatcher.register(Commands.literal("town")
                .then(Commands.literal("provision")
                        .executes(TownCommands::provisionChest)
                        .then(Commands.literal("status").executes(TownCommands::provisionStatus))
                        .then(Commands.literal("deposit").executes(TownCommands::provisionDeposit)))
                .then(Commands.literal("new")
                        // greedyString: Brigadier's word() accepts only Latin letters, so «Розбійники_Назва» could not be typed.
                        .then(Commands.argument("name", StringArgumentType.greedyString()).executes(TownCommands::create)))
                .then(Commands.literal("claim").executes(TownCommands::claim))
                .then(Commands.literal("unclaim").executes(TownCommands::unclaim))
                .executes(ResidentCommands::card)
                .then(Commands.literal("info").executes(ResidentCommands::card))
                .then(Commands.literal("list").executes(TownCommands::list))
                .then(Commands.literal("add")
                        .then(Commands.argument("player", EntityArgument.player()).executes(TownCommands::add)))
                .then(ResidentCommands.kick())
                .then(ResidentCommands.residents())
                .then(ResidentCommands.trust())
                .then(ResidentCommands.untrust())
                .then(ResidentCommands.rights())
                .then(ResidentCommands.guest())
                .then(ResidentCommands.say())
                .then(ResidentCommands.here())
                .then(ResidentCommands.help())
                .then(Commands.literal("leave").executes(TownCommands::leave))
                .then(Commands.literal("heir")
                        .then(Commands.literal("accept").executes(TownCommands::acceptHeir))
                        .then(Commands.literal("revoke").executes(TownCommands::revokeHeir))
                        .then(Commands.argument("player", EntityArgument.player()).executes(TownCommands::nominateHeir)))
                .then(Commands.literal("abdicate").executes(TownCommands::abdicate))
                .then(Commands.literal("title").executes(TownCommands::title))
                .then(Commands.literal("color")
                        .then(Commands.argument("hex", StringArgumentType.word()).executes(TownCommands::color)))
                .then(Commands.literal("market").executes(TownCommands::market))
                .then(Commands.literal("tax")
                        .then(Commands.argument("amount", StringArgumentType.word()).executes(TownCommands::tax)))
                .then(Commands.literal("treasury").executes(TownCommands::treasury))
                .then(Commands.literal("withdraw")
                        .then(Commands.argument("amount", StringArgumentType.word()).executes(TownCommands::withdraw)))
                .then(Commands.literal("delete").executes(TownCommands::delete)));
        dispatcher.register(Commands.literal("nation")
                .then(Commands.literal("new")
                        .then(Commands.argument("name", StringArgumentType.greedyString()).executes(TownCommands::foundNation)))
                .then(Commands.literal("join")
                        .then(Commands.argument("name", StringArgumentType.greedyString()).executes(TownCommands::joinNation)))
                .then(Commands.literal("leave").executes(TownCommands::leaveNation))
                .then(Commands.literal("info").executes(TownCommands::nationInfo))
                .then(Commands.literal("list").executes(TownCommands::nationList)));
        dispatcher.register(Commands.literal("realm")
                .then(Commands.literal("found")
                        .then(Commands.argument("rank", StringArgumentType.word())
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .executes(TownCommands::foundProvince))))
                .then(Commands.literal("join")
                        .then(Commands.argument("name", StringArgumentType.word()).executes(TownCommands::joinProvince)))
                .then(Commands.literal("leave").executes(TownCommands::leaveProvince))
                .then(Commands.literal("dissolve").executes(TownCommands::dissolveProvince))
                .then(Commands.literal("list").executes(TownCommands::provinceList))
                .then(Commands.literal("stage").executes(TownCommands::realmStage))
                .then(Commands.literal("advance")
                        .then(Commands.literal("confirm").executes(TownCommands::realmAdvance))));
        dispatcher.register(Commands.literal("fealty")
                .then(Commands.literal("offer")
                        .then(Commands.argument("vassal", StringArgumentType.word())
                                .then(Commands.argument("overlord", StringArgumentType.word())
                                        .then(Commands.argument("amount", StringArgumentType.word())
                                                .then(Commands.argument("days", StringArgumentType.word())
                                                        .executes(TownCommands::offerFealty))))))
                .then(Commands.literal("accept")
                        .then(Commands.argument("id", StringArgumentType.word()).executes(TownCommands::acceptFealty)))
                .then(Commands.literal("end")
                        .then(Commands.argument("id", StringArgumentType.word()).executes(TownCommands::endFealty)))
                .then(Commands.literal("terms")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .then(Commands.argument("action", StringArgumentType.word())
                                        .then(Commands.argument("right", StringArgumentType.word())
                                                .executes(TownCommands::fealtyTerms)))))
                .then(Commands.literal("list").executes(TownCommands::fealtyList)));
        // Players were taught Towny's short form: /t info, /t provision, /t claim …
        dispatcher.register(Commands.literal("t").executes(ResidentCommands::card).redirect(town));
        dispatcher.register(Commands.literal("provision")
                .executes(TownCommands::provisionStatus)
                .then(Commands.literal("status").executes(TownCommands::provisionStatus))
                .then(Commands.literal("deposit").executes(TownCommands::provisionDeposit)));
        dispatcher.register(Commands.literal("council")
                .then(Commands.literal("propose")
                        .then(Commands.argument("kind", StringArgumentType.word())
                                .then(Commands.argument("subject", StringArgumentType.greedyString())
                                        .executes(TownCommands::councilPropose))))
                .then(Commands.literal("vote")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .then(Commands.argument("yes", StringArgumentType.word())
                                        .executes(TownCommands::councilVote))))
                .then(Commands.literal("list").executes(TownCommands::councilList))
                .then(Commands.literal("close")
                        .then(Commands.argument("id", StringArgumentType.word()).executes(TownCommands::councilClose))));
        dispatcher.register(Commands.literal("order")
                .then(Commands.literal("post")
                        .then(Commands.argument("item", StringArgumentType.word())
                                .then(Commands.argument("count", StringArgumentType.word())
                                        .then(Commands.argument("price", StringArgumentType.word())
                                                .executes(TownCommands::orderPost)))))
                .then(Commands.literal("deliver")
                        .then(Commands.argument("id", StringArgumentType.word()).executes(TownCommands::orderDeliver)))
                .then(Commands.literal("cancel")
                        .then(Commands.argument("id", StringArgumentType.word()).executes(TownCommands::orderCancel)))
                .then(Commands.literal("list").executes(TownCommands::orderList)));
        dispatcher.register(Commands.literal("bond")
                .then(Commands.literal("issue")
                        .then(Commands.argument("count", StringArgumentType.word())
                                .then(Commands.argument("face", StringArgumentType.word())
                                        .then(Commands.argument("days", StringArgumentType.word())
                                                .then(Commands.argument("percent", StringArgumentType.word())
                                                        .executes(TownCommands::bondIssue))))))
                .then(Commands.literal("buy")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .then(Commands.argument("count", StringArgumentType.word())
                                        .executes(TownCommands::bondBuy))))
                .then(Commands.literal("list").executes(TownCommands::bondList)));
        dispatcher.register(Commands.literal("diplo")
                // string(): a Cyrillic nation name is typed in quotes, "Назва"
                .then(Commands.literal("offer")
                        .then(Commands.argument("nation", StringArgumentType.string())
                                .then(Commands.argument("kind", StringArgumentType.word())
                                        .then(Commands.argument("days", StringArgumentType.word())
                                                .executes(TownCommands::offerTreaty)))))
                .then(Commands.literal("war")
                        .then(Commands.argument("nation", StringArgumentType.string()).executes(TownCommands::declareWar)))
                .then(Commands.literal("peace")
                        .then(Commands.argument("nation", StringArgumentType.string()).executes(TownCommands::offerPeace)))
                .then(Commands.literal("sign")
                        .then(Commands.argument("id", StringArgumentType.word()).executes(TownCommands::signTreaty)))
                .then(Commands.literal("list").executes(TownCommands::diploList)));
        dispatcher.register(Commands.literal("union")
                .then(Commands.literal("found")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("charter", StringArgumentType.greedyString())
                                        .executes(TownCommands::foundUnion))))
                .then(Commands.literal("invite")
                        .then(Commands.argument("nation", StringArgumentType.word()).executes(TownCommands::inviteUnion)))
                .then(Commands.literal("join")
                        .then(Commands.argument("name", StringArgumentType.word()).executes(TownCommands::joinUnion)))
                .then(Commands.literal("leave").executes(TownCommands::leaveUnion))
                .then(Commands.literal("dissolve").executes(TownCommands::dissolveUnion))
                .then(Commands.literal("list").executes(TownCommands::unionList)));
        dispatcher.register(Commands.literal("mint")
                .executes(TownCommands::mintList)
                .then(Commands.literal("new")
                        .then(Commands.argument("code", StringArgumentType.word())
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(TownCommands::newCoin))))
                .then(Commands.literal("issue")
                        .then(Commands.argument("code", StringArgumentType.word())
                                .then(Commands.argument("amount", StringArgumentType.word())
                                        .executes(TownCommands::issueCoin)))));
    }

    private static void say(CommandContext<CommandSourceStack> context, String text) {
        context.getSource().sendSuccess(() -> Chat.say(text), false);
    }

    private static ServerPlayer player(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return context.getSource().getPlayerOrException();
    }

    static final java.util.regex.Pattern NAME = java.util.regex.Pattern.compile("[\\p{L}\\p{N}_\\-]+");

    private static int create(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        String name = StringArgumentType.getString(context, "name");
        if (name.length() < 3 || name.length() > 24) {
            say(context, "Назва міста — від 3 до 24 символів");
            return 0;
        }
        if (!NAME.matcher(name).matches()) {
            say(context, "Назва — лише літери (зокрема кирилиця), цифри, «_» і «-», без пробілів");
            return 0;
        }
        if (store.townByName(name) != null) {
            say(context, "Місто з такою назвою вже є");
            return 0;
        }
        if (store.townOf(player.getUUID()) != null) {
            say(context, "Ви вже житель міста");
            return 0;
        }
        // One piece of land, one country: the ground under the founder must be nobody's.
        TownStore.Town here = TownyForge.townAt(player.serverLevel(), player.blockPosition());
        if (here != null) {
            say(context, "Ця земля вже належить державі «" + here.name + "». Відійдіть на вільну ділянку й спробуйте знову: /t here покаже, чия земля під вами.");
            return 0;
        }
        TownStore.Town town = new TownStore.Town(UUID.randomUUID(), name, player.getUUID());
        town.spawnDimension = player.level().dimension().location().toString();
        town.spawnX = player.getX();
        town.spawnY = player.getY();
        town.spawnZ = player.getZ();
        ChunkPos chunk = player.chunkPosition();
        town.claims.add(TownStore.claimKey(player.level().dimension().location().toString(), chunk.x, chunk.z));
        store.towns.put(town.id, town);
        store.wrap(town);
        store.setDirty();
        say(context, "Державу «" + name + "» засновано! Ви її правитель, а ділянка під вами тепер ваша земля. "
                + "Далі: /t claim, щоб розширити землі, і /t menu, щоб керувати державою.");
        return 1;
    }

    private static int claim(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null) {
            say(context, "Спершу заснуйте місто: /town new <назва>");
            return 0;
        }
        if (!ua.empirecraft.townyforge.api.Rights.may(town, player.getUUID(), ua.empirecraft.townyforge.api.Rights.Right.CLAIM)) {
            say(context, "Розширювати землі може глава держави, довірена особа або той, кому дано це право");
            return 0;
        }
        String dimension = player.level().dimension().location().toString();
        ChunkPos chunk = player.chunkPosition();
        if (store.townAt(dimension, chunk.x, chunk.z) != null) {
            say(context, "Цей чанк уже зайнятий");
            return 0;
        }
        boolean touching = town.claims.isEmpty(); // a country that lost its only land to an older one starts anew
        for (int dx = -1; dx <= 1 && !touching; dx++)
            for (int dz = -1; dz <= 1 && !touching; dz++)
                touching = town.claims.contains(TownStore.claimKey(dimension, chunk.x + dx, chunk.z + dz));
        if (!touching) {
            say(context, "Новий чанк має межувати з містом");
            return 0;
        }
        long before = upkeep(town);
        town.claims.add(TownStore.claimKey(dimension, chunk.x, chunk.z));
        Pockets.Found pocket = Pockets.fill(store, town, dimension, chunk.x, chunk.z);
        store.setDirty();
        say(context, "Чанк закріплено за " + town.name + " (усього " + town.claims.size() + ")");
        int more = pocket.chunks().size();
        if (more > 0) {
            say(context, "Коло замкнено! Земля всередині теж ваша: ще " + more + " чанк. без /t claim.");
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, 60, 20));
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
                    Component.literal("Земля всередині теж ваша: +" + more + " чанк.").withStyle(net.minecraft.ChatFormatting.YELLOW)));
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                    Component.literal("Коло замкнено!").withStyle(net.minecraft.ChatFormatting.GOLD)));
            player.playNotifySound(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.MASTER, 0.7f, 1f);
        }
        if (pocket.foreign()) say(context, "Коло замкнено, але всередині є чужа земля, тож там нічого не додано. Вільні чанки можна закріпити вручну.");
        say(context, "Провізія держави: " + upkeep(town) + " од. на добу (було " + before + ").");
        return 1;
    }

    private static long upkeep(TownStore.Town town) {
        return Provisions.dailyCost(town, TownyForge.calendarDay(), Provisions.MONTH_LENGTH);
    }

    private static int unclaim(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Відкріплювати землю може лише мер");
            return 0;
        }
        String dimension = player.level().dimension().location().toString();
        ChunkPos chunk = player.chunkPosition();
        if (town.claims.size() <= 1) {
            say(context, "Останній чанк міста не відкріплюється");
            return 0;
        }
        if (!town.claims.remove(TownStore.claimKey(dimension, chunk.x, chunk.z))) {
            say(context, "Цей чанк не належить вашому місту");
            return 0;
        }
        store.setDirty();
        say(context, "Чанк відкріплено");
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        if (store.towns.isEmpty()) {
            say(context, "Міст ще немає");
            return 1;
        }
        // Bands are secret: only their own people and the operators see them in the list.
        ServerPlayer reader = context.getSource().getPlayer();
        boolean all = reader == null || reader.hasPermissions(2);
        StringBuilder text = new StringBuilder("Міста: ");
        for (TownStore.Town town : store.towns.values()) {
            if (!all && !town.residents.contains(reader.getUUID()) && ua.empirecraft.townyforge.api.Stats.view(town.id).bandit()) continue;
            text.append(town.name).append(" (").append(town.claims.size()).append(") ");
        }
        say(context, text.toString().trim());
        return 1;
    }

    private static int add(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        ServerPlayer guest = EntityArgument.getPlayer(context, "player");
        String error = town == null ? "Ви не в державі." : ua.empirecraft.townyforge.api.Rights.add(town.id, player.getUUID(), guest.getUUID());
        if (error != null) {
            say(context, error);
            return 0;
        }
        say(context, guest.getGameProfile().getName() + " приєднався до " + town.name);
        guest.displayClientMessage(Component.literal("Вас прийнято до міста " + town.name + ". Меню держави: /t menu"), false);
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null) {
            say(context, "Ви не в місті");
            return 0;
        }
        if (town.mayor.equals(player.getUUID())) {
            say(context, "Мер не може вийти; передайте місто або /town delete");
            return 0;
        }
        town.residents.remove(player.getUUID());
        town.personal.remove(player.getUUID());
        store.setDirty();
        say(context, "Ви вийшли з міста " + town.name);
        return 1;
    }

    private static int nominateHeir(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Спадкоємця призначає лише мер");
            return 0;
        }
        ServerPlayer heir = EntityArgument.getPlayer(context, "player");
        if (!town.residents.contains(heir.getUUID()) || heir.getUUID().equals(town.mayor)) {
            say(context, "Спадкоємець має бути жителем міста");
            return 0;
        }
        town.heir = heir.getUUID();
        town.heirAccepted = false;
        store.setDirty();
        say(context, heir.getGameProfile().getName() + " призначений спадкоємцем; підтвердити: /town heir accept");
        heir.displayClientMessage(Component.literal("Вас призначено спадкоємцем міста " + town.name
                + " — підтвердіть: /town heir accept"), false);
        return 1;
    }

    private static int acceptHeir(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || town.heir == null || !town.heir.equals(player.getUUID())) {
            say(context, "Для вас немає чинного призначення");
            return 0;
        }
        town.heirAccepted = true;
        store.setDirty();
        say(context, "Спадкоємство прийнято: " + town.name);
        return 1;
    }

    private static int revokeHeir(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Призначення знімає лише мер");
            return 0;
        }
        town.heir = null;
        town.heirAccepted = false;
        store.setDirty();
        say(context, "Призначення спадкоємця знято");
        return 1;
    }

    private static int abdicate(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Зректися може лише мер");
            return 0;
        }
        UUID heir = town.heir;
        if (!store.succeed(town)) {
            say(context, "Немає підтвердженого спадкоємця");
            return 0;
        }
        say(context, "Владу в " + town.name + " передано спадкоємцю");
        ServerPlayer online = TownyForge.server() == null ? null : TownyForge.server().getPlayerList().getPlayer(heir);
        if (online != null) online.displayClientMessage(Component.literal("Ви тепер мер міста " + town.name), false);
        return 1;
    }

    private static int title(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        String title = Titles.of(store, player.getUUID());
        say(context, title.isEmpty() ? "Ви не маєте титулу: приєднайтеся до міста" : "Ваш титул: " + title);
        return title.isEmpty() ? 0 : 1;
    }

    private static int color(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Колір міста змінює лише мер");
            return 0;
        }
        String hex = StringArgumentType.getString(context, "hex");
        if (!hex.matches("#?[0-9a-fA-F]{6}")) {
            say(context, "Колір — шість шістнадцяткових цифр, наприклад #c0392b");
            return 0;
        }
        town.color = hex.startsWith("#") ? hex : "#" + hex;
        store.setDirty();
        say(context, "Колір міста: " + town.color);
        return 1;
    }

    private static int market(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Ярмарок міста вмикає лише мер");
            return 0;
        }
        town.market = !town.market;
        store.setDirty();
        say(context, town.market ? "Місто позначене як торговий центр на карті"
                : "Позначку торгового центру знято");
        return 1;
    }

    private static int tax(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Податок міста встановлює лише мер");
            return 0;
        }
        long amount = Markets.amount(StringArgumentType.getString(context, "amount"));
        if (amount < 0 || amount > 100000L * 1000L) {
            say(context, "Податок — від 0 до 100 000 на жителя за добу");
            return 0;
        }
        town.tax = amount;
        store.setDirty();
        say(context, amount == 0 ? "Податок скасовано"
                : "Податок: " + Markets.format(amount) + " ЗО з жителя щодоби");
        return 1;
    }

    private static int treasury(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null) {
            say(context, "Ви не в місті");
            return 0;
        }
        say(context, town.name + " · каса " + Markets.format(town.treasury) + " ЗО · податок "
                + Markets.format(town.tax) + " ЗО з жителя щодоби");
        return 1;
    }

    private static int withdraw(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        EconomyStore economy = Markets.store();
        if (store == null || economy == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "З каси бере лише мер");
            return 0;
        }
        long amount = Markets.amount(StringArgumentType.getString(context, "amount"));
        if (amount <= 0 || amount > town.treasury) {
            say(context, "У касі лише " + Markets.format(town.treasury) + " ЗО");
            return 0;
        }
        town.treasury -= amount;
        economy.credit(player.getUUID(), EconomyStore.COIN, amount);
        store.setDirty();
        say(context, "З каси взято " + Markets.format(amount) + " ЗО, лишилось " + Markets.format(town.treasury));
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Розпустити місто може лише мер");
            return 0;
        }
        if (town.residents.size() > 1) {
            say(context, "Спершу відпустіть жителів: у місті ще " + (town.residents.size() - 1));
            return 0;
        }
        store.release(town.id);
        say(context, "Місто " + town.name + " розпущено, земля вільна");
        return 1;
    }

    private static int foundNation(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Націю засновує мер міста");
            return 0;
        }
        TownStore.Nation own = town.nation == null ? null : store.nations.get(town.nation);
        if (store.isAlliance(own)) {
            say(context, "Місто вже в альянсі");
            return 0;
        }
        String name = StringArgumentType.getString(context, "name");
        if (!NAME.matcher(name).matches()) {
            say(context, "Назва — лише літери (зокрема кирилиця), цифри, «_» і «-», без пробілів");
            return 0;
        }
        TownStore.Nation taken = store.nationByName(name);
        if (name.length() < 3 || name.length() > 24 || taken != null && taken != own) {
            say(context, "Назва нації вільна й від 3 до 24 символів");
            return 0;
        }
        if (own != null) { // the country's own nation becomes the alliance: wars and treaties stay
            own.name = name;
            own.own = false;
        } else {
            store.newNation(name, town);
        }
        store.setDirty();
        say(context, "Націю " + name + " засновано, столиця — " + town.name);
        return 1;
    }

    /** Nobody walks into an alliance: the newcomer and every country already in it sign a treaty paper. */
    private static int joinNation(CommandContext<CommandSourceStack> context) {
        say(context, "Вступ до альянсу лише за договором: §e/t menu§r, «Дипломатія: аркуш договору», вид «Договір про вступ "
                + "до альянсу». Його підписують держава, що вступає, і всі держави альянсу.");
        return 0;
    }

    private static int leaveNation(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID()) || town.nation == null) {
            say(context, "Вийти з нації може мер міста в ній");
            return 0;
        }
        TownStore.Nation nation = store.nations.get(town.nation);
        String problem = ua.empirecraft.townyforge.api.Treaties.leave(town.id);
        say(context, problem != null ? problem : town.name + " вийшло з " + nation.name);
        return problem == null ? 1 : 0;
    }

    private static int nationInfo(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        TownStore.Nation nation = town == null || town.nation == null ? null : store.nations.get(town.nation);
        if (!store.isAlliance(nation)) {
            say(context, "Ваше місто не в нації");
            return 0;
        }
        int members = 0;
        for (TownStore.Town member : store.towns.values()) if (nation.id.equals(member.nation)) members++;
        TownStore.Town capital = store.towns.get(nation.capital);
        say(context, nation.name + " · міст " + members + " · столиця: "
                + (capital == null ? "—" : capital.name));
        return 1;
    }

    private static int nationList(CommandContext<CommandSourceStack> context) {
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        if (store.nations.values().stream().noneMatch(store::isAlliance)) {
            say(context, "Націй ще немає");
            return 1;
        }
        StringBuilder text = new StringBuilder("Нації: ");
        for (TownStore.Nation nation : store.nations.values())
            if (store.isAlliance(nation)) text.append(nation.name).append(' ');
        say(context, text.toString().trim());
        return 1;
    }

    /** Counties are founded by any lord of the nation; duchies only by the crown. */
    private static int foundProvince(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Провінцію засновує лорд міста");
            return 0;
        }
        if (town.nation == null) {
            say(context, "Спершу місто має увійти до нації: /nation new|join");
            return 0;
        }
        if (store.provinceOf(town.id) != null) {
            say(context, "Місто вже у провінції");
            return 0;
        }
        String rank = StringArgumentType.getString(context, "rank").toLowerCase(java.util.Locale.ROOT);
        String kind = switch (rank) {
            case "county", "графство", "граф" -> "COUNTY";
            case "duchy", "герцогство", "герцог" -> "DUCHY";
            default -> null;
        };
        if (kind == null) {
            say(context, "Ранг — county (графство) або duchy (герцогство)");
            return 0;
        }
        TownStore.Nation nation = store.nations.get(town.nation);
        if ("DUCHY".equals(kind) && (nation == null || !town.id.equals(nation.capital))) {
            say(context, "Герцогство дарує лише корона — місто-столиця нації");
            return 0;
        }
        String name = StringArgumentType.getString(context, "name");
        if (name.length() < 3 || name.length() > 24 || store.provinceByName(name) != null) {
            say(context, "Назва провінції вільна й від 3 до 24 символів");
            return 0;
        }
        TownStore.Province province = new TownStore.Province(UUID.randomUUID(), name, kind, town.nation, town.id);
        store.provinces.put(province.id, province);
        store.townProvince.put(town.id, province.id);
        store.setDirty();
        say(context, ("DUCHY".equals(kind) ? "Герцогство " : "Графство ") + name + " засновано, центр — " + town.name);
        return 1;
    }

    private static int joinProvince(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "До провінції місто приводить лорд");
            return 0;
        }
        TownStore.Province province = store.provinceByName(StringArgumentType.getString(context, "name"));
        if (province == null) {
            say(context, "Такої провінції немає");
            return 0;
        }
        if (town.nation == null || !town.nation.equals(province.nation)) {
            say(context, "Провінція належить іншій нації");
            return 0;
        }
        if (store.provinceOf(town.id) != null) {
            say(context, "Місто вже у провінції");
            return 0;
        }
        store.townProvince.put(town.id, province.id);
        store.setDirty();
        say(context, town.name + " увійшло до " + province.name);
        return 1;
    }

    private static int leaveProvince(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "З провінції місто виводить лорд");
            return 0;
        }
        TownStore.Province province = store.provinceOf(town.id);
        if (province == null) {
            say(context, "Місто не в провінції");
            return 0;
        }
        if (town.id.equals(province.center)) {
            say(context, "Центр провінції не виходить; розпустіть її: /realm dissolve");
            return 0;
        }
        store.townProvince.remove(town.id);
        store.setDirty();
        say(context, town.name + " вийшло з " + province.name);
        return 1;
    }

    private static int dissolveProvince(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Провінцію розпускає її центр");
            return 0;
        }
        TownStore.Province province = store.provinceOf(town.id);
        if (province == null || !town.id.equals(province.center)) {
            say(context, "Розпустити може лише місто-центр провінції");
            return 0;
        }
        int size = store.provinceSize(province.id);
        store.releaseProvince(province.id);
        say(context, province.name + " розпущено, міст вивільнено: " + size);
        return 1;
    }

    private static int provinceList(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || town.nation == null) {
            say(context, "Ваше місто не в нації");
            return 0;
        }
        StringBuilder text = new StringBuilder();
        for (TownStore.Province province : store.provinces.values()) {
            if (!town.nation.equals(province.nation)) continue;
            TownStore.Town center = store.towns.get(province.center);
            text.append(province.name).append(" (").append("DUCHY".equals(province.kind) ? "герцогство" : "графство")
                    .append(", центр ").append(center == null ? "—" : center.name)
                    .append(", міст ").append(store.provinceSize(province.id)).append(") ");
        }
        say(context, text.length() == 0 ? "У нації ще немає провінцій" : text.toString().trim());
        return 1;
    }

    private static int realmStage(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Nation nation = nationOf(store, player);
        if (nation == null) {
            say(context, "Політичний ранг має лише місто в нації");
            return 0;
        }
        Politics.Stage stage = Politics.Stage.of(nation.stage);
        Politics.Stage next = Politics.next(stage);
        say(context, nation.name + ": " + stage.label + ", централізація " + Politics.centralization(store, nation) + "%");
        if (next == null) {
            say(context, "Далі рангів немає — це вершина");
            return 1;
        }
        say(context, "Наступний ранг: " + next.label + " (" + next.title + ")");
        for (Politics.Check check : Politics.checks(store, nation, next))
            say(context, (check.met() ? "[ok] " : "[ ] ") + check.name() + ": " + check.detail());
        say(context, "Підвищення: /realm advance confirm — лише володар столиці");
        return 1;
    }

    private static int realmAdvance(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Nation nation = nationOf(store, player);
        if (nation == null) {
            say(context, "Політичний ранг має лише місто в нації");
            return 0;
        }
        if (!Politics.ruler(store, nation, player.getUUID())) {
            say(context, "Ранг підтверджує володар столиці нації");
            return 0;
        }
        Politics.Stage stage = Politics.Stage.of(nation.stage);
        Politics.Stage next = Politics.next(stage);
        if (next == null) {
            say(context, "Далі рангів немає — це вершина");
            return 0;
        }
        java.util.List<Politics.Check> checks = Politics.checks(store, nation, next);
        if (!Politics.met(checks)) {
            StringBuilder missing = new StringBuilder("Ще не виконано:");
            for (Politics.Check check : checks)
                if (!check.met()) missing.append(' ').append(check.name()).append(" (").append(check.detail()).append(");");
            say(context, missing.toString());
            return 0;
        }
        nation.stage = next.name();
        store.setDirty();
        say(context, nation.name + " тепер " + next.label + " — титул «" + next.title + "»");
        return 1;
    }

    private static int offerFealty(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Nation vassal = store.nationByName(StringArgumentType.getString(context, "vassal"));
        TownStore.Nation overlord = store.nationByName(StringArgumentType.getString(context, "overlord"));
        if (vassal == null || overlord == null) {
            say(context, "Такої нації немає");
            return 0;
        }
        if (!Fealty.ruler(store, vassal.id, player.getUUID())) {
            say(context, "Пропозицію дає володар столиці майбутнього васала");
            return 0;
        }
        if (Fealty.denied(store, vassal.id, "vassals")) {
            say(context, "Договір забороняє цій нації мати власних васалів");
            return 0;
        }
        long amount;
        int days;
        try {
            amount = Markets.amount(StringArgumentType.getString(context, "amount"));
            days = Integer.parseInt(StringArgumentType.getString(context, "days"));
        } catch (RuntimeException bad) {
            say(context, "Сума або період некоректні");
            return 0;
        }
        try {
            TownStore.Fealty fealty = Fealty.offer(store, vassal, overlord, amount, days, "DEFENSIVE", "CONSENT");
            say(context, "Васалітет " + Fealty.label(fealty) + ": " + vassal.name + " → " + overlord.name
                    + ", " + Markets.format(amount) + " кожні " + days + " діб. Підпис сюзерена: /fealty accept "
                    + Fealty.label(fealty));
        } catch (IllegalArgumentException refused) {
            say(context, refused.getMessage());
            return 0;
        }
        return 1;
    }

    private static Council.Vote councilById(TownStore store, String id) {
        for (Council.Vote vote : store.votes.values())
            if (Council.label(vote).equalsIgnoreCase(id)) return vote;
        return null;
    }

    private static int councilPropose(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Nation mine = nationOf(store, player);
        if (mine == null) {
            say(context, "Рада є лише в нації");
            return 0;
        }
        if (!Fealty.ruler(store, mine.id, player.getUUID())) {
            say(context, "Пропонує рішення володар столиці нації");
            return 0;
        }
        String kind = StringArgumentType.getString(context, "kind");
        String subject = StringArgumentType.getString(context, "subject").trim();
        long amount = 0;
        String target = subject;
        try {
            if (kind.equalsIgnoreCase("tax") || kind.equalsIgnoreCase("levy"))
                amount = Markets.amount(subject);
            Council.Vote vote = Council.open(store, mine, player.getUUID(), kind, amount, target, System.currentTimeMillis());
            say(context, "Голосування " + Council.label(vote) + " відкрите: "
                    + Council.describe(store, vote).replace(Council.label(vote) + " [OPEN] ", ""));
            say(context, "Мери міст голосують: /council vote " + Council.label(vote) + " yes|no");
        } catch (IllegalArgumentException refused) {
            say(context, refused.getMessage());
            return 0;
        }
        return 1;
    }

    private static int councilVote(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        Council.Vote vote = councilById(store, StringArgumentType.getString(context, "id"));
        if (vote == null) {
            say(context, "Голосування з таким номером немає");
            return 0;
        }
        String answer = StringArgumentType.getString(context, "yes").toLowerCase(java.util.Locale.ROOT);
        boolean yes = answer.startsWith("y") || answer.equals("так") || answer.equals("+") || answer.equals("1");
        try {
            Council.cast(store, vote, player.getUUID(), yes);
            say(context, "Голос " + (yes ? "за" : "проти") + " враховано у " + Council.label(vote));
        } catch (IllegalArgumentException refused) {
            say(context, refused.getMessage());
            return 0;
        }
        return 1;
    }

    private static int councilList(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Nation mine = nationOf(store, player);
        int shown = 0;
        for (Council.Vote vote : store.votes.values()) {
            if (mine != null && !mine.id.equals(vote.nation)) continue;
            say(context, Council.describe(store, vote));
            shown++;
        }
        if (shown == 0) say(context, "Рішень ради немає");
        return 1;
    }

    private static int councilClose(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        Council.Vote vote = councilById(store, StringArgumentType.getString(context, "id"));
        if (vote == null) {
            say(context, "Голосування з таким номером немає");
            return 0;
        }
        if (!Fealty.ruler(store, vote.nation, player.getUUID())) {
            say(context, "Закриває голосування володар столиці нації");
            return 0;
        }
        String status = Council.close(store, vote);
        say(context, "Голосування " + Council.label(vote) + ": " + status);
        return 1;
    }

    private static TownStore.Fealty fealtyById(TownStore store, String id) {        for (TownStore.Fealty fealty : store.fealties.values())
            if (Fealty.label(fealty).equalsIgnoreCase(id)) return fealty;
        return null;
    }

    private static int acceptFealty(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Fealty fealty = fealtyById(store, StringArgumentType.getString(context, "id"));
        if (fealty == null) {
            say(context, "Договору з таким номером немає");
            return 0;
        }
        if (!Fealty.ruler(store, fealty.overlord, player.getUUID())) {
            say(context, "Підписує володар столиці сюзерена");
            return 0;
        }
        try {
            Fealty.accept(store, fealty, System.currentTimeMillis());
            say(context, "Васалітет " + Fealty.label(fealty) + " чинний; перша данина за "
                    + fealty.periodDays + " діб");
        } catch (IllegalArgumentException refused) {
            say(context, refused.getMessage());
            return 0;
        }
        return 1;
    }

    private static int endFealty(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Fealty fealty = fealtyById(store, StringArgumentType.getString(context, "id"));
        if (fealty == null) {
            say(context, "Договору з таким номером немає");
            return 0;
        }
        if (!Fealty.ruler(store, fealty.overlord, player.getUUID()) && !Fealty.ruler(store, fealty.vassal, player.getUUID())) {
            say(context, "Розірвати договір може володар будь-якої зі сторін");
            return 0;
        }
        if (!"OFFERED".equals(fealty.status) && !"ACTIVE".equals(fealty.status)) {
            say(context, "Договір уже закінчено");
            return 0;
        }
        Fealty.end(store, fealty, "ENDED");
        say(context, "Договір " + Fealty.label(fealty) + " розірвано");
        return 1;
    }

    private static int fealtyTerms(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Fealty fealty = fealtyById(store, StringArgumentType.getString(context, "id"));
        if (fealty == null) {
            say(context, "Договору з таким номером немає");
            return 0;
        }
        if (!Fealty.ruler(store, fealty.overlord, player.getUUID())) {
            say(context, "Умови змінює володар столиці сюзерена");
            return 0;
        }
        String action = StringArgumentType.getString(context, "action").toLowerCase(java.util.Locale.ROOT);
        String right = StringArgumentType.getString(context, "right").toUpperCase(java.util.Locale.ROOT);
        if (!Fealty.ACTIONS.contains(action) || !Fealty.RIGHTS.contains(right)) {
            say(context, "Дії: alliance, diplomacy, war, vassals; права: ALLOW, CONSENT, DENY");
            return 0;
        }
        switch (action) {
            case "alliance" -> fealty.alliance = right;
            case "diplomacy" -> fealty.diplomacy = right;
            case "war" -> fealty.war = right;
            case "vassals" -> fealty.vassals = right;
            default -> {
            }
        }
        store.setDirty();
        say(context, "Право «" + action + "» для " + Fealty.label(fealty) + ": " + right);
        return 1;
    }

    private static int fealtyList(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Nation mine = nationOf(store, player);
        int shown = 0;
        for (TownStore.Fealty fealty : store.fealties.values()) {
            if ("ENDED".equals(fealty.status) && mine != null
                    && !mine.id.equals(fealty.vassal) && !mine.id.equals(fealty.overlord)) continue;
            say(context, Fealty.describe(store, fealty));
            shown++;
        }
        if (shown == 0) say(context, "Договорів васалітету немає");
        return 1;
    }

    private static int provisionStatus(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null) {
            say(context, "Ви не в місті");
            return 0;
        }
        say(context, Provisions.describe(town, TownyForge.calendarDay(), Provisions.MONTH_LENGTH));
        if (town.hungryDays > 0) say(context, "Голод: нові жителі не приймаються, мешканці сповільнені");
        return 1;
    }

    /** Status, then the larder chest to put food in. */
    private static int provisionChest(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (provisionStatus(context) == 0) return 0;
        ServerPlayer player = player(context);
        ProvisionChest.open(player, TownyForge.store().townOf(player.getUUID()));
        return 1;
    }

    private static int provisionDeposit(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null) {
            say(context, "Ви не в місті");
            return 0;
        }
        long added = Provisions.deposit(town, player);
        if (added == 0) {
            // nothing edible in hand: the larder chest takes food from anywhere in the inventory
            ProvisionChest.open(player, town);
            return 1;
        }
        if (added < 0) {
            say(context, "Зіпсовану їжу не можна здати в комору");
            return 0;
        }
        store.setDirty();
        say(context, "До комори " + town.name + " додано " + added + " од. (запас " + town.foodReserve + ")");
        return 1;
    }

    private static TownStore.Bond bondById(TownStore store, String id) {
        for (TownStore.Bond bond : store.bonds.values())
            if (Bonds.label(bond).equalsIgnoreCase(id)) return bond;
        return null;
    }

    private static int bondIssue(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Випуск облігацій робить мер міста");
            return 0;
        }
        int count, days, percent;
        long face;
        try {
            count = Integer.parseInt(StringArgumentType.getString(context, "count"));
            face = Markets.amount(StringArgumentType.getString(context, "face"));
            days = Integer.parseInt(StringArgumentType.getString(context, "days"));
            percent = Integer.parseInt(StringArgumentType.getString(context, "percent"));
        } catch (RuntimeException bad) {
            say(context, "Числа некоректні");
            return 0;
        }
        try {
            TownStore.Bond bond = Bonds.issue(town, player.getUUID(), count, face, days, percent);
            store.bonds.put(bond.id, bond);
            store.setDirty();
            say(context, "Випуск " + Bonds.label(bond) + ": " + count + " × " + Markets.format(face) + " "
                    + EconomyStore.COIN + ", " + percent + "% за " + days + " діб");
            say(context, "Купити: /bond buy " + Bonds.label(bond) + " <кількість>");
        } catch (IllegalArgumentException refused) {
            say(context, refused.getMessage());
            return 0;
        }
        return 1;
    }

    private static int bondBuy(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Bond bond = bondById(store, StringArgumentType.getString(context, "id"));
        if (bond == null) {
            say(context, "Випуску не знайдено");
            return 0;
        }
        TownStore.Town town = store.towns.get(bond.town);
        if (town == null) {
            say(context, "Міста-емітента більше немає");
            return 0;
        }
        if (!town.residents.contains(player.getUUID()) && !town.mayor.equals(player.getUUID())) {
            say(context, "Облігації купують лише жителі міста");
            return 0;
        }
        int count;
        try {
            count = Integer.parseInt(StringArgumentType.getString(context, "count"));
        } catch (RuntimeException bad) {
            say(context, "Кількість некоректна");
            return 0;
        }
        try {
            Bonds.buy(store, bond, town, player.getUUID(), count);
            say(context, "Куплено " + count + " облігацій " + Bonds.label(bond) + "; казна міста поповнена");
        } catch (IllegalArgumentException refused) {
            say(context, refused.getMessage());
            return 0;
        }
        return 1;
    }

    private static int bondList(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null) {
            say(context, "Ви не в місті");
            return 0;
        }
        int shown = 0;
        for (TownStore.Bond bond : store.bonds.values()) {
            if (!bond.town.equals(town.id)) continue;
            say(context, Bonds.describe(store, bond));
            shown++;
        }
        if (shown == 0) say(context, "Випусків облігацій немає");
        return 1;
    }

    private static TownStore.Order orderById(TownStore store, String id) {
        for (TownStore.Order order : store.orders.values())
            if (order.id.toString().startsWith(id.toLowerCase(java.util.Locale.ROOT))) return order;
        return null;
    }

    private static int orderPost(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null) {
            say(context, "Ви не в місті");
            return 0;
        }
        if (!town.mayor.equals(player.getUUID())) {
            say(context, "Замовлення виставляє мер: гроші йдуть із казни міста");
            return 0;
        }
        net.minecraft.world.item.Item item = Orders.item(StringArgumentType.getString(context, "item"));
        if (item == null) {
            say(context, "Невідомий предмет");
            return 0;
        }
        int count;
        long price;
        try {
            count = Integer.parseInt(StringArgumentType.getString(context, "count"));
            price = Markets.amount(StringArgumentType.getString(context, "price"));
        } catch (RuntimeException bad) {
            say(context, "Кількість або ціна некоректні");
            return 0;
        }
        try {
            TownStore.Order order = Orders.post(town, player.getUUID(), item, count, price);
            order.created = System.currentTimeMillis();
            store.orders.put(order.id, order);
            store.setDirty();
            say(context, "Замовлення " + order.id.toString().substring(0, 8) + ": " + Orders.describe(order));
            say(context, "Здати: /order deliver " + order.id.toString().substring(0, 8));
        } catch (IllegalArgumentException refused) {
            say(context, refused.getMessage());
            return 0;
        }
        return 1;
    }

    private static int orderDeliver(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Order order = orderById(store, StringArgumentType.getString(context, "id"));
        if (order == null) {
            say(context, "Замовлення не знайдено");
            return 0;
        }
        try {
            int taken = Orders.deliver(order, player);
            store.setDirty();
            say(context, "Здано " + taken + " × " + order.item + ", сплачено "
                    + Markets.format(order.reward * taken) + " " + order.code
                    + "; лишилось " + order.remaining);
        } catch (IllegalArgumentException refused) {
            say(context, refused.getMessage());
            return 0;
        }
        return 1;
    }

    private static int orderCancel(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Order order = orderById(store, StringArgumentType.getString(context, "id"));
        if (order == null) {
            say(context, "Замовлення не знайдено");
            return 0;
        }
        TownStore.Town town = store.towns.get(order.town);
        if (town == null || !town.mayor.equals(player.getUUID())) {
            say(context, "Скасовує мер міста-замовника");
            return 0;
        }
        try {
            long refund = order.escrow;
            Orders.cancel(store, order, town);
            say(context, "Замовлення скасовано, застава повернута в казну: " + Markets.format(refund));
        } catch (IllegalArgumentException refused) {
            say(context, refused.getMessage());
            return 0;
        }
        return 1;
    }

    private static int orderList(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        if (town == null) {
            say(context, "Ви не в місті");
            return 0;
        }
        int shown = 0;
        for (TownStore.Order order : store.orders.values()) {
            if (!order.town.equals(town.id) || !"OPEN".equals(order.status)) continue;
            say(context, Orders.describe(order));
            shown++;
        }
        if (shown == 0) say(context, "Відкритих замовлень немає");
        return 1;
    }

    private static String crownError(TownStore store, TownStore.Town town, TownStore.Nation nation) {
        if (town == null || nation == null) return "Дипломатія можлива лише для міста в нації";
        if (!town.id.equals(nation.capital)) return "Договір підписує корона — місто-столиця нації";
        return null;
    }

    private static TownStore.Nation nationOf(TownStore store, ServerPlayer player) {
        TownStore.Town town = store.townOf(player.getUUID());
        return town == null || town.nation == null ? null : store.nations.get(town.nation);
    }

    private static int offerTreaty(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        if (DiploRules.onPaper()) {
            say(context, DiploRules.PAPER_ONLY);
            return 0;
        }
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        TownStore.Nation mine = nationOf(store, player);
        String failure = crownError(store, town, mine);
        if (failure != null) {
            say(context, failure);
            return 0;
        }
        String locked = DiploRules.treatyLocked(town);
        if (locked != null) {
            say(context, locked);
            return 0;
        }
        TownStore.Nation other = store.realm(StringArgumentType.getString(context, "nation"));
        if (other == null || other.id.equals(mine.id)) {
            say(context, "Такої держави немає");
            return 0;
        }
        String kind = switch (StringArgumentType.getString(context, "kind").toLowerCase(java.util.Locale.ROOT)) {
            case "alliance", "союз" -> "ALLIANCE";
            case "nonaggression", "nап", "nap" -> "NONAGGRESSION";
            case "trade", "торгівля" -> "TRADE";
            case "passage", "прохід" -> "PASSAGE";
            default -> null;
        };
        if (kind == null) {
            say(context, "Тип — alliance, nonaggression, trade або passage");
            return 0;
        }
        long days;
        try {
            days = Long.parseLong(StringArgumentType.getString(context, "days"));
        } catch (NumberFormatException invalid) {
            say(context, "Строк — ціле число діб");
            return 0;
        }
        if (days < 1 || days > 3650) {
            say(context, "Строк — від 1 до 3650 діб");
            return 0;
        }
        TownStore.Treaty treaty = new TownStore.Treaty(UUID.randomUUID(), mine.id, other.id, kind);
        treaty.terms = "строк " + days + " діб";
        treaty.ends = days * 24000L * 1000L;
        store.treaties.put(treaty.id, treaty);
        store.setDirty();
        say(context, "Договір " + kind + " з " + other.name + " створено. Другий підпис: /diplo sign "
                + treaty.id.toString().substring(0, 8));
        return 1;
    }

    private static int declareWar(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        TownStore.Nation mine = nationOf(store, player);
        String failure = crownError(store, town, mine);
        if (failure != null) {
            say(context, failure);
            return 0;
        }
        if (DiploRules.warNeedsAdmin(player)) {
            say(context, DiploRules.WAR_BY_ADMIN);
            return 0;
        }
        TownStore.Nation other = store.realm(StringArgumentType.getString(context, "nation"));
        if (other == null || other.id.equals(mine.id)) {
            say(context, "Такої нації немає");
            return 0;
        }
        if (store.atWar(mine.id, other.id)) {
            say(context, "Ви вже у війні з " + other.name);
            return 0;
        }
        if (store.sameUnion(mine.id, other.id)) {
            say(context, "Союзники не воюють між собою; спершу /union leave");
            return 0;
        }
        if (Fealty.denied(store, mine.id, "war")) {
            say(context, "Васальний договір забороняє цій нації оголошувати війни");
            return 0;
        }
        if ("CONSENT".equals(Fealty.right(store, mine.id, "war"))) {
            say(context, "За васальним договором війну оголошує сюзерен, а не васал");
            return 0;
        }
        TownStore.Treaty war = new TownStore.Treaty(UUID.randomUUID(), mine.id, other.id, "WAR");
        war.status = "ACTIVE";
        war.terms = "війна";
        store.treaties.put(war.id, war);
        store.setDirty();
        say(context, "Війну з " + other.name + " оголошено: їхні клейми відкриті для облоги");
        return 1;
    }

    private static int offerPeace(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        if (DiploRules.onPaper()) {
            say(context, DiploRules.PAPER_ONLY);
            return 0;
        }
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        TownStore.Nation mine = nationOf(store, player);
        String failure = crownError(store, town, mine);
        if (failure != null) {
            say(context, failure);
            return 0;
        }
        TownStore.Nation other = store.realm(StringArgumentType.getString(context, "nation"));
        if (other == null || !store.atWar(mine.id, other.id)) {
            say(context, "Ви не у війні з цією нацією");
            return 0;
        }
        TownStore.Treaty peace = new TownStore.Treaty(UUID.randomUUID(), mine.id, other.id, "PEACE");
        peace.terms = "мир";
        store.treaties.put(peace.id, peace);
        store.setDirty();
        say(context, "Мир запропоновано. Друга сторона: /diplo sign " + peace.id.toString().substring(0, 8));
        return 1;
    }

    private static int signTreaty(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        if (DiploRules.onPaper()) {
            say(context, DiploRules.PAPER_ONLY);
            return 0;
        }
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        TownStore.Nation mine = nationOf(store, player);
        String failure = crownError(store, town, mine);
        if (failure != null) {
            say(context, failure);
            return 0;
        }
        String locked = DiploRules.treatyLocked(town);
        if (locked != null) {
            say(context, locked);
            return 0;
        }
        String key = StringArgumentType.getString(context, "id");
        TownStore.Treaty treaty = null;
        for (TownStore.Treaty candidate : store.treaties.values())
            if (candidate.id.toString().startsWith(key) && "DRAFT".equals(candidate.status)) treaty = candidate;
        if (treaty == null) {
            say(context, "Чернетки з таким номером немає");
            return 0;
        }
        if (!mine.id.equals(treaty.b)) {
            say(context, "Підписує друга сторона договору");
            return 0;
        }
        if ("PEACE".equals(treaty.kind)) {
            TownStore.Treaty war = store.treatyBetween(treaty.a, treaty.b, java.util.Set.of("WAR"));
            if (war != null) war.status = "ENDED";
            treaty.status = "ENDED";
            treaty.ends = System.currentTimeMillis();
            store.setDirty();
            say(context, "Мир укладено, війну завершено");
            return 1;
        }
        treaty.status = "ACTIVE";
        store.setDirty();
        TownStore.Nation other = store.nations.get(treaty.a);
        say(context, "Договір " + treaty.kind + " з " + (other == null ? "нацією" : other.name) + " набув чинності");
        return 1;
    }

    private static int diploList(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Nation mine = nationOf(store, player);
        if (mine == null) {
            say(context, "Ваше місто не в нації");
            return 0;
        }
        StringBuilder text = new StringBuilder();
        for (TownStore.Treaty treaty : store.treaties.values()) {
            if (!mine.id.equals(treaty.a) && !mine.id.equals(treaty.b)) continue;
            TownStore.Nation other = store.nations.get(mine.id.equals(treaty.a) ? treaty.b : treaty.a);
            text.append(treaty.kind).append(" з ").append(other == null ? "—" : other.name)
                    .append(" [").append(treaty.status).append("] ");
        }
        say(context, text.length() == 0 ? "Договорів немає" : text.toString().trim());
        return 1;
    }

    private static int foundUnion(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        TownStore.Nation mine = nationOf(store, player);
        String failure = crownError(store, town, mine);
        if (failure != null) {
            say(context, failure);
            return 0;
        }
        String name = StringArgumentType.getString(context, "name");
        if (name.length() < 3 || name.length() > 24 || store.unionByName(name) != null) {
            say(context, "Назва союзу вільна й від 3 до 24 символів");
            return 0;
        }
        String charter = StringArgumentType.getString(context, "charter").trim();
        if (charter.length() < 10 || charter.length() > 8000) {
            say(context, "Статут союзу — від 10 до 8000 символів");
            return 0;
        }
        if (store.unionOf(mine.id) != null) {
            say(context, "Нація вже в союзі");
            return 0;
        }
        TownStore.Union union = new TownStore.Union(UUID.randomUUID(), mine.id, name);
        union.charter = charter;
        store.unions.put(union.id, union);
        store.setDirty();
        say(context, "Союз " + name + " засновано; статут записано (" + charter.length() + " символів)");
        return 1;
    }

    private static int inviteUnion(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Nation mine = nationOf(store, player);
        TownStore.Union union = mine == null ? null : store.unionOf(mine.id);
        if (union == null || !mine.id.equals(union.leader)) {
            say(context, "Запрошує лідер союзу");
            return 0;
        }
        TownStore.Nation other = store.realm(StringArgumentType.getString(context, "nation"));
        if (other == null || other.id.equals(mine.id)) {
            say(context, "Такої нації немає");
            return 0;
        }
        if (union.members.contains(other.id)) {
            say(context, other.name + " вже в союзі");
            return 0;
        }
        union.invited.add(other.id);
        store.setDirty();
        say(context, "Запрошення до " + union.name + " надіслано: " + other.name);
        return 1;
    }

    private static int joinUnion(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        TownStore.Nation mine = nationOf(store, player);
        String failure = crownError(store, town, mine);
        if (failure != null) {
            say(context, failure);
            return 0;
        }
        TownStore.Union union = store.unionByName(StringArgumentType.getString(context, "name"));
        if (union == null) {
            say(context, "Такого союзу немає");
            return 0;
        }
        if (!union.invited.contains(mine.id)) {
            say(context, "Запрошення немає");
            return 0;
        }
        if (store.unionOf(mine.id) != null) {
            say(context, "Нація вже в союзі; спершу /union leave");
            return 0;
        }
        union.members.add(mine.id);
        union.invited.remove(mine.id);
        store.setDirty();
        say(context, mine.name + " увійшла до союзу " + union.name);
        return 1;
    }

    private static int leaveUnion(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Nation mine = nationOf(store, player);
        TownStore.Union union = mine == null ? null : store.unionOf(mine.id);
        if (union == null) {
            say(context, "Нація не в союзі");
            return 0;
        }
        if (mine.id.equals(union.leader)) {
            say(context, "Лідер не виходить; розпустіть союз: /union dissolve");
            return 0;
        }
        union.members.remove(mine.id);
        store.setDirty();
        say(context, mine.name + " вийшла з союзу " + union.name);
        return 1;
    }

    private static int dissolveUnion(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        TownStore.Nation mine = nationOf(store, player);
        TownStore.Union union = mine == null ? null : store.unionOf(mine.id);
        if (union == null || !mine.id.equals(union.leader)) {
            say(context, "Розпускає лідер союзу");
            return 0;
        }
        int size = union.members.size();
        store.unions.remove(union.id);
        store.setDirty();
        say(context, "Союз " + union.name + " розпущено, націй вивільнено: " + size);
        return 1;
    }

    private static int unionList(CommandContext<CommandSourceStack> context) {
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        if (store.unions.isEmpty()) {
            say(context, "Союзів немає");
            return 1;
        }
        StringBuilder text = new StringBuilder();
        for (TownStore.Union union : store.unions.values()) {
            TownStore.Nation leader = store.nations.get(union.leader);
            text.append(union.name).append(" (").append(leader == null ? "—" : leader.name)
                    .append(", націй ").append(union.members.size()).append(") ");
        }
        say(context, text.toString().trim());
        return 1;
    }

    private static int mintList(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        EconomyStore economy = Markets.store();
        if (store == null || economy == null) return 0;
        TownStore.Nation mine = nationOf(store, player);
        if (mine == null) {
            say(context, "Ваше місто не в нації");
            return 0;
        }
        StringBuilder text = new StringBuilder();
        for (EconomyStore.Coin coin : economy.coins.values()) {
            if (!mine.id.equals(coin.issuer)) continue;
            text.append(coin.code).append(" ").append(coin.name)
                    .append(" · резерв ").append(Markets.format(coin.reserve))
                    .append(" · емісія ").append(Markets.format(coin.supply))
                    .append(" · курс ").append(String.format("%.3f", coin.price())).append(" ");
        }
        say(context, text.length() == 0 ? "Нація ще не друкує власну монету: /mint new <КОД> <назва>"
                : text.toString().trim());
        return 1;
    }

    private static int newCoin(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        EconomyStore economy = Markets.store();
        if (store == null || economy == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        TownStore.Nation mine = nationOf(store, player);
        String failure = crownError(store, town, mine);
        if (failure != null) {
            say(context, failure);
            return 0;
        }
        String code = StringArgumentType.getString(context, "code").toUpperCase(java.util.Locale.ROOT);
        if (!code.matches("[A-ZА-ЯІЇЄҐ]{3}")) {
            say(context, "Код — рівно три літери, наприклад ЛВВ");
            return 0;
        }
        if (economy.known(code)) {
            say(context, "Такий код уже зайнятий");
            return 0;
        }
        String name = StringArgumentType.getString(context, "name").trim();
        if (name.length() < 2 || name.length() > 40) {
            say(context, "Назва валюти — від 2 до 40 символів");
            return 0;
        }
        economy.coin(code, name, 0, 0, mine.id);
        say(context, "Монету " + code + " («" + name + "») зареєстровано за нацією " + mine.name);
        return 1;
    }

    private static int issueCoin(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = player(context);
        TownStore store = TownyForge.store();
        EconomyStore economy = Markets.store();
        if (store == null || economy == null) return 0;
        TownStore.Town town = store.townOf(player.getUUID());
        TownStore.Nation mine = nationOf(store, player);
        String failure = crownError(store, town, mine);
        if (failure != null) {
            say(context, failure);
            return 0;
        }
        EconomyStore.Coin coin = economy.coin(StringArgumentType.getString(context, "code").toUpperCase(java.util.Locale.ROOT));
        if (coin == null || !mine.id.equals(coin.issuer)) {
            say(context, "Нація не друкує таку монету");
            return 0;
        }
        long value = Markets.amount(StringArgumentType.getString(context, "amount"));
        if (value <= 0) {
            say(context, "Сума емісії — додатне число");
            return 0;
        }
        if (town.treasury < value) {
            say(context, "У касі столиці лише " + Markets.format(town.treasury) + " ЗО");
            return 0;
        }
        town.treasury -= value;
        long minted = Math.round(value / economy.price(coin.code));
        economy.trade(coin.code, minted, value, true);
        economy.credit(player.getUUID(), coin.code, minted);
        store.setDirty();
        say(context, "Надруковано " + Markets.format(minted) + " " + coin.code
                + " під заставу " + Markets.format(value) + " ЗО з каси " + town.name);
        return 1;
    }
}
