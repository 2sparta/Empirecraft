package ua.empirecraft.diplomacy;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;

/**
 * Papers inside a country.
 *
 * <ul>
 * <li>A petition (чолобитна): a resident asks for a city, a fortress or a village, or a prince asks to make somebody
 * the count of a fortress or a village under his city. It is handed over in person; the leader's or the deputy's
 * signature gives the land.
 * <li>A charter (жалувана грамота): the ruler gives land without being asked; his signature puts it in force.
 * <li>A passport: issued by the ruler, signed by its bearer, shown by clicking on somebody.
 * <li>A free sheet (вільний аркуш): any heading, any text, any two signatures and any seals. It has no force, and
 * nothing on it says so: this is how papers are forged.
 * </ul>
 */
public final class Deeds {
    static final UUID NOBODY = new UUID(0, 0);
    private static final Set<String> KINDS = Set.of("PETITION", "CHARTER", "PASSPORT", "LETTER");
    /** Headings of a free sheet, its author picks one. */
    private static final List<String> HEADINGS = List.of("Грамота", "Лист", "Договір", "Указ", "Присяга", "Розписка", "Жалувана грамота", "Чолобитна");
    private static final int MAX_DRAFTS = 5;
    private static LandBook lands;

    private Deeds() {}

    /** The registry tells here what land there is. */
    public static void lands(LandBook book) {
        lands = book;
    }

    static boolean is(DiploData.Doc doc) {
        return KINDS.contains(doc.kind) || Forms.of(doc) != null;
    }

    static Item item(String kind) {
        return switch (kind) {
            case "PETITION" -> Diplomacy.PETITION.get();
            case "CHARTER" -> Diplomacy.CHARTER.get();
            case "PASSPORT" -> Diplomacy.PASSPORT.get();
            default -> Forms.of(kind) == null ? Items.PAPER : Diplomacy.FORMS.get(Forms.of(kind)).get();
        };
    }

    static void forgetDrafts(DiploData data) {
        long now = System.currentTimeMillis();
        // a free sheet may live unsigned: a letter is a letter
        data.docs.values().removeIf(d -> d.sigA == null && !"PASSPORT".equals(d.kind) && !("LETTER".equals(d.kind) && !d.text.isBlank())
                && now - d.created > Papers.DRAFT_LIFE);
    }

    static DiploData.Doc start(ServerPlayer author, String kind, UUID country) {
        DiploData data = Papers.data();
        forgetDrafts(data);
        DiploData.Doc doc = data.newDoc();
        doc.kind = kind;
        doc.a = country;
        doc.author = author.getUUID();
        doc.created = System.currentTimeMillis();
        return doc;
    }

    private static String name(UUID player) {
        return People.nick(player);
    }

    private static Optional<LandBook.Land> land(DiploData.Doc doc) {
        return lands == null || doc.a == null ? Optional.empty() : lands.all(doc.a).stream().filter(l -> l.id() == doc.land).findFirst();
    }

    private static boolean drafts(ServerPlayer player, String kind) {
        UUID me = player.getUUID();
        return Papers.data().docs.values().stream().filter(d -> kind.equals(d.kind) && me.equals(d.author) && d.sigA == null && d.text.isBlank()).count() >= MAX_DRAFTS;
    }

    // ---- making papers ----

    /** A blank petition for a resident who is not a ruler himself. */
    public static String petition(ServerPlayer player) {
        Countries.Country country = Countries.of(player.getUUID()).orElse(null);
        if (Papers.data() == null || country == null) return Papers.say(player, "§cЧолобитну пишуть главі своєї держави, а ви не в державі.");
        if (country.isLeader(player.getUUID())) return Papers.say(player, "§cВи й так глава держави: жалуйте землю грамотою, /t menu → «Володіння».");
        if (Papers.data().docs.values().stream().filter(d -> "PETITION".equals(d.kind) && player.getUUID().equals(d.author) && d.sigA == null).count() >= MAX_DRAFTS)
            return Papers.say(player, "§cУ вас уже є " + MAX_DRAFTS + " непідписаних чолобитних: допишіть їх.");
        DiploData.Doc doc = start(player, "PETITION", country.id());
        doc.who = player.getUUID();
        doc.whoName = player.getGameProfile().getName();
        Papers.give(player, doc);
        return Papers.say(player, "§aВи отримали аркуш для чолобитної. Візьміть його в руку й натисніть ПКМ.");
    }

    /** The same, and the sheet opens at once: the button «Написати прохання». */
    public static void ask(ServerPlayer player) {
        petition(player);
        DiploData data = Papers.data();
        DiploData.Doc doc = null;
        if (data != null) for (DiploData.Doc one : data.docs.values())
            if ("PETITION".equals(one.kind) && one.sigA == null && player.getUUID().equals(one.author) && Papers.holdsOriginal(player, one.id)) doc = one;
        if (doc != null) Papers.open(player, doc.id);
    }

    /** A charter that gives this land to this resident once the ruler signs it. Null: made and opened; otherwise why not. */
    public static String charter(ServerPlayer ruler, int landId, UUID who) {
        Countries.Country country = Countries.of(ruler.getUUID()).orElse(null);
        if (Papers.data() == null || lands == null || country == null) return "Ви не в державі.";
        String problem = lands.check(ruler, landId, who);
        if (problem != null) return problem;
        LandBook.Land land = lands.all(country.id()).stream().filter(l -> l.id() == landId).findFirst().orElse(null);
        if (land == null) return "Такого володіння немає.";
        // pressing the button twice opens the draft already written
        DiploData.Doc doc = Papers.data().docs.values().stream().filter(d -> "CHARTER".equals(d.kind) && d.sigA == null && d.land == landId
                && who.equals(d.who) && ruler.getUUID().equals(d.author) && Papers.holdsOriginal(ruler, d.id)).findFirst().orElse(null);
        if (doc == null) {
            doc = start(ruler, "CHARTER", country.id());
            doc.who = who;
            doc.whoName = name(who);
            doc.land = landId;
            doc.landName = land.label();
            doc.text = "Я, " + Ranks.describe(ruler.getUUID()) + " " + ruler.getGameProfile().getName() + ", жалую: " + doc.whoName
                    + " отримує " + land.label() + " з усім, що цій землі підпорядковане.\nВіднині його титул: " + land.title() + ".\nНехай береже цю землю й людей на ній.";
            Papers.give(ruler, doc);
        }
        Papers.say(ruler, "§aГрамоту складено. Вона набере сили, щойно ви її підпишете. Тоді передайте її новому власникові.");
        ruler.closeContainer();
        Papers.open(ruler, doc.id);
        return null;
    }

    /** A new passport for a resident, given to the ruler to hand over; the earlier one stops being valid. */
    public static String passport(ServerPlayer ruler, UUID who) {
        Countries.Country country = Countries.of(ruler.getUUID()).orElse(null);
        DiploData data = Papers.data();
        if (data == null || country == null || !Ranks.rules(country.id(), ruler.getUUID()))
            return Papers.say(ruler, "§cПаспорти видає глава держави або довірена особа.");
        if (!country.residents().contains(who)) return Papers.say(ruler, "§cПаспорт отримує лише житель держави.");
        DiploData.Doc doc = start(ruler, "PASSPORT", country.id());
        doc.who = who;
        doc.whoName = name(who);
        doc.nameB = ruler.getGameProfile().getName();
        doc.done = true;
        doc.archives.add(country.id());
        DiploData.Stamp seal = Seals.own(ruler, country.id(), 196, 266);
        if (seal != null) doc.stamps.add(seal);
        looks(doc);
        doc.snapshot = String.join("\n", lines(doc, country));
        data.passports.put(who, doc.id);
        Papers.give(ruler, doc);
        ServerPlayer bearer = ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayer(who);
        if (bearer != null && bearer != ruler) Papers.say(bearer, "§aВам виписали паспорт держави " + country.name() + ". Його має " + doc.nameB + ".");
        return Papers.say(ruler, "§aПаспорт на ім'я " + doc.whoName + " виписано" + (seal == null ? " (без печатки: її немає при вас)" : "")
                + ". Передайте його: власник ставить у ньому свій підпис.");
    }

    /** A free sheet for anybody. */
    public static String letter(ServerPlayer player) {
        if (Papers.data() == null) return Papers.say(player, "§cСвіт ще не готовий.");
        if (drafts(player, "LETTER")) return Papers.say(player, "§cУ вас уже є " + MAX_DRAFTS + " чистих аркушів: напишіть щось на них.");
        DiploData.Doc doc = start(player, "LETTER", null);
        doc.landName = HEADINGS.get(0);
        Papers.give(player, doc);
        return Papers.say(player, "§aВи отримали чистий аркуш: пишіть що завгодно, підписуйте й ставте печатку. ПКМ з аркушем у руці.");
    }

    // ---- passports ----

    /** The bearer's looks, kept as a portrait; taken whenever they are online and there is none yet. */
    static void looks(DiploData.Doc doc) {
        ServerPlayer online = doc.who == null ? null : ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayer(doc.who);
        if (online == null || !doc.skin.isEmpty()) return;
        for (var texture : online.getGameProfile().getProperties().get("textures")) {
            if (texture.value().length() > 30000 || texture.signature() != null && texture.signature().length() > 4000) continue;
            doc.skin = texture.value();
            doc.skinSignature = texture.signature() == null ? "" : texture.signature();
        }
    }

    private static List<String> lines(DiploData.Doc doc, Countries.Country country) {
        List<String> out = new ArrayList<>();
        People.Name name = People.of(doc.who);
        if (name != null) {
            People.Custom custom = People.custom(ua.empirecraft.townyforge.api.States.of(country.id()).culture());
            if (!name.surname().isEmpty()) out.add(custom.surname() + "|" + name.surname());
            out.add("Ім'я|" + name.name());
            if (!name.patronymic().isEmpty()) out.add((custom.patronymic().isEmpty() ? "По батькові" : custom.patronymic()) + "|" + name.patronymic());
        }
        out.add("Ігровий нік|" + name(doc.who));
        out.add("Держава|" + country.name());
        out.add("Титул|" + Ranks.describe(doc.who));
        String issuer = People.full(doc.author);
        out.add("Видано|" + date(doc.created) + ", " + (issuer.isEmpty() ? doc.nameB : issuer));
        return out;
    }

    private static String date(long at) {
        return LocalDate.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    /** Valid: the last one issued to a person who still lives in the country. While valid it follows their title. */
    private static boolean valid(DiploData.Doc doc) {
        Countries.Country country = Countries.byId(doc.a).orElse(null);
        boolean valid = country != null && country.residents().contains(doc.who) && doc.id.equals(Papers.data().passports.get(doc.who));
        if (valid) {
            looks(doc);
            String now = String.join("\n", lines(doc, country));
            if (!now.equals(doc.snapshot)) {
                doc.snapshot = now;
                Papers.data().setDirty();
            }
        }
        return valid;
    }

    /** The player's own passport, read without the thing itself; false when none was issued. */
    public static boolean openOwn(ServerPlayer player) {
        DiploData data = Papers.data();
        UUID id = data == null ? null : data.passports.get(player.getUUID());
        DiploData.Doc doc = id == null ? null : data.docs.get(id);
        if (doc == null || !valid(doc)) return false;
        player.closeContainer();
        Papers.open(player, id);
        return true;
    }

    public static boolean hasPassport(UUID player) {
        DiploData data = Papers.data();
        DiploData.Doc doc = data == null ? null : data.docs.get(data.passports.getOrDefault(player, NOBODY));
        return doc != null && valid(doc);
    }

    /** A close look at a seal in the hand: the sign on wax, nothing else. */
    static void look(ServerPlayer player, ItemStack seal) {
        if (!Net.reachable(player, Net.OpenDocument.TYPE)) return;
        byte[] sign = seal.get(DataComponents.CUSTOM_DATA).copyTag().getCompound(Seals.TAG).getByteArray("Seal");
        PacketDistributor.sendToPlayer(player, new Net.OpenDocument(new DocView(NOBODY, "seal", "Печатка", "", List.of(), "", "", "", List.of(), "",
                new byte[0], new byte[0], "", "", "", "", false, false, false, false, false, false, "", List.of(), sign,
                List.of(), NOBODY, "", "", "", "")));
    }

    // ---- what a paper shows ----

    /** Rulers may read what their country's archive keeps, and everybody their own passport. */
    static boolean mayRead(ServerPlayer player, DiploData.Doc doc) {
        return Countries.of(player.getUUID()).filter(c -> doc.archives.contains(c.id()) && Ranks.rules(c.id(), player.getUUID())).isPresent();
    }

    static boolean mayStamp(ServerPlayer player, DiploData.Doc doc) {
        Forms form = Forms.of(doc);
        if (form != null) return form != Forms.BREAK && (form.state ? doc.a != null && Ranks.rules(doc.a, player.getUUID())
                : player.getUUID().equals(doc.author) || player.getUUID().equals(doc.who));
        return switch (doc.kind) {
            case "LETTER" -> true;
            case "PETITION" -> !doc.done && (player.getUUID().equals(doc.author) || Ranks.rules(doc.a, player.getUUID()));
            case "CHARTER", "PASSPORT" -> Ranks.rules(doc.a, player.getUUID());
            default -> false;
        };
    }

    /** What this author may ask for: any land for himself, and for a prince also land under his city for others. */
    private static List<LandBook.Land> options(UUID country, UUID author) {
        return lands == null ? List.of() : lands.all(country).stream().filter(l -> !author.equals(l.lord())).toList();
    }

    /** Asking for something that is not land: anything in one's own words, or a title. */
    static final String FAVOUR = "іншу милість";
    private static final String TITLE = "титул «";

    /** Everything a petition may ask for: any favour, the land, the titles. */
    private static List<String> wishes(UUID country, UUID author) {
        List<String> out = new ArrayList<>(List.of(FAVOUR));
        options(country, author).forEach(land -> out.add(land.label()));
        Ranks.HONOURS.forEach(title -> out.add(TITLE + title + "»"));
        return out;
    }

    /** The title a petition asks for, or an empty line. */
    private static String wanted(DiploData.Doc doc) {
        return doc.land == 0 && doc.landName.startsWith(TITLE) ? doc.landName.substring(TITLE.length(), doc.landName.length() - 1) : "";
    }

    private static List<UUID> people(DiploData.Doc doc) {
        List<UUID> out = new ArrayList<>();
        Countries.Country country = Countries.byId(doc.a).orElse(null);
        if (country == null) return out;
        if (lands == null || doc.land == 0 || !lands.under(doc.land, doc.author)) out.add(doc.author);
        else for (UUID one : country.residents()) if (!country.isLeader(one) && !one.equals(doc.author)) out.add(one);
        return out;
    }

    static DocView view(ServerPlayer player, DiploData.Doc doc) {
        if (Forms.of(doc) != null) return Forms.view(player, doc);
        UUID me = player.getUUID();
        boolean head = doc.a != null && Papers.leads(doc.a, me);
        boolean original = Papers.holdsOriginal(player, doc.id), copy = original || Papers.holds(player, doc.id) || mayRead(player, doc);
        boolean stamp = original && mayStamp(player, doc);
        boolean author = me.equals(doc.author), rules = doc.a != null && Ranks.rules(doc.a, me);
        boolean editable = original && !doc.done && doc.sigA == null && (author || "CHARTER".equals(doc.kind) && rules);
        String heading = Kinds.title(doc.kind).toUpperCase(java.util.Locale.ROOT), kind = "", above = "", before = "", b = "", sideA = "", sideB = "", status = "";
        List<String> kinds = List.of(), people = List.of(), lines = List.of();
        boolean signA = false, signB = false;
        String country = doc.a == null ? "" : doc.done && !doc.titleA.isEmpty() ? doc.titleA : Countries.byId(doc.a).map(Countries.Country::name).orElse("(держави вже немає)");
        switch (doc.kind) {
            case "PETITION" -> {
                kind = doc.landName;
                above = "главі держави " + country;
                before = "просить для:";
                b = doc.whoName;
                if (editable) {
                    kinds = wishes(doc.a, doc.author);
                    people = people(doc).stream().map(Deeds::name).toList();
                }
                sideA = "Чолобитник";
                sideB = "Глава держави";
                signA = editable;
                signB = original && !doc.done && doc.sigA != null && head;
                status = doc.done ? doc.titleB.isEmpty() ? "Прохання вволено." : "Прохання вволено: " + doc.whoName + " має титул " + doc.titleB + "."
                        : doc.sigA != null ? "Чекає на підпис глави держави: передайте аркуш у руки."
                        : editable ? "Оберіть стрілками, чого просите: землю, титул чи іншу милість. Напишіть прохання й підпишіть зліва." : "Чернетка чолобитної.";
            }
            case "CHARTER" -> {
                kind = doc.landName;
                above = "від держави " + country;
                before = "отримує:";
                b = doc.whoName;
                sideA = "Глава держави";
                sideB = "Власник";
                signA = original && !doc.done && head;
                signB = original && doc.done && doc.sigB == null && me.equals(doc.who);
                status = doc.done ? "Грамота чинна: " + doc.whoName + ", " + doc.titleB + "." : "Набере сили, щойно її підпише глава держави. Ніхто інший за нього не підписує.";
            }
            case "PASSPORT" -> {
                boolean valid = valid(doc);
                lines = List.of(doc.snapshot.split("\n"));
                signA = original && doc.sigA == null && me.equals(doc.who);
                status = valid ? doc.sigA == null ? "Чекає на підпис власника" : "" : "Паспорт недійсний";
            }
            default -> {
                kind = doc.landName;
                heading = doc.landName.toUpperCase(java.util.Locale.ROOT);
                if (editable) kinds = HEADINGS;
                signA = original && doc.sigA == null;
                signB = original && doc.sigB == null;
            }
        }
        if (!original && !"PASSPORT".equals(doc.kind) && !"LETTER".equals(doc.kind) && doc.done) status = "Копія. " + status;
        return new DocView(doc.id, sheet(doc.kind), heading, kind, kinds, above, before, b, people, doc.text, Papers.ink(doc.sigA), Papers.ink(doc.sigB),
                sideA, sideB, "LETTER".equals(doc.kind) ? "" : doc.nameA, "LETTER".equals(doc.kind) || "PASSPORT".equals(doc.kind) ? "" : doc.nameB,
                editable, signA, signB, stamp, copy, Papers.hasSignature(me), Papers.shorten(status), Papers.marks(doc),
                stamp ? Seals.sign(player) : new byte[0], lines, doc.who == null ? NOBODY : doc.who, doc.whoName, doc.skin, doc.skinSignature, doc.kind.toLowerCase(java.util.Locale.ROOT));
    }

    private static String sheet(String kind) {
        return switch (kind) {
            case "PETITION" -> "petition";
            case "CHARTER" -> "charter";
            case "PASSPORT" -> "passport";
            default -> "document";
        };
    }

    static void label(ItemStack stack, DiploData.Doc doc, boolean copy) {
        String title = Papers.titleOf(doc);
        if ("PASSPORT".equals(doc.kind)) title += ": " + doc.whoName;
        String name = title + (copy ? " (копія)" : "");
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)));
        List<Component> lines = new ArrayList<>();
        if (Forms.of(doc) != null) Forms.label(stack, doc, lines);
        else switch (doc.kind) {
            case "PETITION", "CHARTER" -> {
                if (!doc.landName.isEmpty()) lines.add(Papers.line(doc.whoName + ": " + doc.landName, ChatFormatting.GRAY));
                lines.add(Papers.line(doc.done ? "Підписано: має силу" : doc.sigA != null ? "Чекає на підпис глави держави" : "Чернетка",
                        doc.done ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
            }
            case "PASSPORT" -> {
                for (String line : doc.snapshot.split("\n")) if (line.startsWith("Держава|")) lines.add(Papers.line(line.replace("|", ": "), ChatFormatting.GRAY));
            }
            default -> { }
        }
        lines.add(Papers.line("ПКМ: відкрити, ПКМ по гравцеві: показати", ChatFormatting.DARK_GRAY));
        stack.set(DataComponents.LORE, new ItemLore(lines));
    }

    // ---- changes ----

    static boolean edit(ServerPlayer player, DiploData.Doc doc, String text) {
        if (doc.done || doc.sigA != null || doc.sigB != null || "PASSPORT".equals(doc.kind)) return false;
        if (Forms.of(doc) != null ? !Forms.mayEdit(player, doc)
                : !player.getUUID().equals(doc.author) && !("CHARTER".equals(doc.kind) && Ranks.rules(doc.a, player.getUUID()))) return false;
        doc.text = Papers.clean(text);
        return true;
    }

    static String act(ServerPlayer player, DiploData.Doc doc, int action, String arg, String text, byte[] ink) {
        if (Forms.of(doc) != null) return Forms.act(player, doc, action, arg, text, ink);
        switch (action) {
            case Papers.SAVE -> edit(player, doc, text);
            case Papers.KIND -> {
                if (!edit(player, doc, text)) return Papers.say(player, "§7Цей документ уже не можна змінити.");
                if ("LETTER".equals(doc.kind) && HEADINGS.contains(arg)) doc.landName = arg;
                if ("PETITION".equals(doc.kind) && wishes(doc.a, doc.author).contains(arg)) {
                    boolean fresh = doc.text.isBlank() || doc.text.equals(plea(doc));
                    doc.land = options(doc.a, doc.author).stream().filter(l -> l.label().equals(arg)).findFirst().map(LandBook.Land::id).orElse(0);
                    doc.landName = arg;
                    // a prince asks for somebody else; everybody else only for himself
                    List<UUID> people = people(doc);
                    if (!people.contains(doc.who)) {
                        doc.who = people.isEmpty() ? null : people.get(0);
                        doc.whoName = doc.who == null ? "" : name(doc.who);
                    }
                    if (fresh) doc.text = plea(doc);
                }
            }
            case Papers.PARTY -> {
                if (!edit(player, doc, text)) return Papers.say(player, "§7Цей документ уже не можна змінити.");
                if ("PETITION".equals(doc.kind)) people(doc).stream().filter(p -> name(p).equals(arg)).findFirst().ifPresent(p -> {
                    boolean fresh = doc.text.equals(plea(doc));
                    doc.who = p;
                    doc.whoName = arg;
                    if (fresh) doc.text = plea(doc);
                });
            }
            case Papers.SIGN -> {
                return sign(player, doc, "B".equals(arg), text, ink);
            }
            default -> { }
        }
        return "";
    }

    private static String plea(DiploData.Doc doc) {
        if (doc.landName.isEmpty()) return "";
        if (!wanted(doc).isEmpty()) return "Володарю, чолом б'ю й прошу пожалувати мені " + doc.landName + ".\nМоя служба: " + Kinds.BLANK;
        if (doc.land == 0) return "Володарю, чолом б'ю й прошу: " + Kinds.BLANK + "\nЗа це обіцяю: " + Kinds.BLANK;
        String title = land(doc).map(LandBook.Land::title).orElse("");
        return doc.author.equals(doc.who) ? "Володарю, чолом б'ю й прошу віддати мені " + doc.landName + ", щоб я беріг цю землю й носив титул: " + title + "."
                : "Володарю, чолом б'ю й прошу віддати " + doc.landName + " під руку " + doc.whoName + " з титулом: " + title + ".";
    }

    private static String sign(ServerPlayer player, DiploData.Doc doc, boolean right, String text, byte[] ink) {
        UUID me = player.getUUID();
        String name = People.signs(player);
        // land and titles are given by the head alone: a deputy may write the paper, never sign it for him
        boolean head = doc.a != null && Papers.leads(doc.a, me);
        if ((right ? doc.sigB : doc.sigA) != null) return Papers.say(player, "§7Тут уже є підпис.");
        switch (doc.kind) {
            case "LETTER" -> {
                edit(player, doc, text);
                put(doc, right, ink, me, name);
                return Papers.say(player, "§aВи поставили підпис.");
            }
            case "PASSPORT" -> {
                if (right || !me.equals(doc.who)) return Papers.say(player, "§cПаспорт підписує лише його власник: " + doc.whoName + ".");
                put(doc, false, ink, me, name);
                return Papers.say(player, "§aВи підписали свій паспорт. ПКМ по гравцеві, щоб показати його.");
            }
            case "CHARTER" -> {
                if (right) {
                    if (!doc.done || !me.equals(doc.who)) return Papers.say(player, "§cСправа підписує власник землі, коли грамота набрала сили.");
                    put(doc, true, ink, me, name);
                    return Papers.say(player, "§aВи прийняли грамоту.");
                }
                if (!head) return Papers.say(player, "§cГрамоту підписує глава держави, ніхто інший за нього не підпише. Віднесіть її йому.");
                edit(player, doc, text);
                String problem = give(player, doc);
                if (problem != null) return Papers.say(player, "§c" + problem);
                put(doc, false, ink, me, name);
                return Papers.say(player, "§aГрамота набрала сили: " + doc.whoName + " тепер " + doc.titleB + ".");
            }
            default -> {
                if (!right) {
                    if (!me.equals(doc.author)) return Papers.say(player, "§cЗліва підписує той, хто склав чолобитну.");
                    if (doc.landName.isEmpty() || doc.who == null) return Papers.say(player, "§cОберіть стрілками, чого просите.");
                    edit(player, doc, text);
                    put(doc, false, ink, me, name);
                    return Papers.say(player, "§aЧолобитну підписано. Віднесіть її главі держави.");
                }
                if (doc.sigA == null) return Papers.say(player, "§cСпершу чолобитну підписує той, хто просить.");
                if (!head) return Papers.say(player, "§cСправа підписує глава держави, ніхто інший за нього не підпише.");
                String problem = give(player, doc);
                if (problem != null) return Papers.say(player, "§c" + problem);
                put(doc, true, ink, me, name);
                ServerPlayer asker = ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayer(doc.author);
                if (asker != null && asker != player) Papers.say(asker, "§aГлава держави вволив ваше прохання: " + doc.landName + ".");
                return Papers.say(player, doc.titleB.isEmpty() ? "§aПрохання вволено." : "§aПрохання вволено: " + doc.whoName + " тепер " + doc.titleB + ".");
            }
        }
    }

    static void put(DiploData.Doc doc, boolean right, byte[] ink, UUID signer, String name) {
        if (right) {
            doc.sigB = ink;
            doc.signerB = signer;
            doc.nameB = name;
        } else {
            doc.sigA = ink;
            doc.signerA = signer;
            doc.nameA = name;
        }
    }

    /** The signature that gives the land. Null when it is given. */
    private static String give(ServerPlayer ruler, DiploData.Doc doc) {
        if (doc.who == null) return "Не вказано, для кого це.";
        if ("PETITION".equals(doc.kind) && doc.land == 0) {
            String title = wanted(doc), problem = title.isEmpty() ? null : Ranks.honour(doc.a, doc.who, title);
            if (problem != null) return problem;
            doc.done = true;
            doc.titleA = Countries.byId(doc.a).map(Countries.Country::name).orElse("");
            doc.titleB = title.isEmpty() ? "" : Ranks.describe(doc.who);
            doc.archives.add(doc.a);
            return null;
        }
        if (lands == null) return "Земель немає.";
        Optional<LandBook.Land> land = land(doc);
        if (land.isEmpty()) return "Цього володіння в державі вже немає.";
        String problem = lands.grant(ruler, doc.land, doc.who);
        if (problem != null) return problem;
        doc.done = true;
        doc.titleA = Countries.byId(doc.a).map(Countries.Country::name).orElse("");
        doc.titleB = land.get().title();
        doc.archives.add(doc.a);
        return null;
    }

    // ---- the archive ----

    /** One paper of a country's archive, newest first. */
    public record Entry(UUID id, String title, String about, String date, String art) {}

    public static List<Entry> archive(UUID country) {
        DiploData data = Papers.data();
        List<Entry> out = new ArrayList<>();
        if (data == null) return out;
        for (DiploData.Doc doc : data.docs.values()) {
            if (!doc.done || !doc.archives.contains(country)) continue;
            Forms form = Forms.of(doc);
            String about = form != null ? String.join(", ", java.util.stream.Stream.of(doc.landName, doc.whoName).filter(s -> !s.isEmpty()).toList())
                    : "PASSPORT".equals(doc.kind) ? doc.whoName : is(doc) ? doc.whoName + ", " + doc.titleB : doc.titleA + " і " + doc.titleB;
            out.add(0, new Entry(doc.id, Kinds.title(doc.kind), about, date(doc.created),
                    is(doc) ? doc.kind.toLowerCase(java.util.Locale.ROOT) : "FREE".equals(doc.kind) ? "free_paper" : "treaty"));
        }
        return out;
    }

    public static String archiveChest(UUID country) {
        return Papers.data().chests.get(country);
    }

    /** Remembers the chest the archive opens from; null forgets it. */
    public static void archiveChest(UUID country, String at) {
        if (at == null) Papers.data().chests.remove(country);
        else Papers.data().chests.put(country, at);
        Papers.data().setDirty();
    }

    /** The country whose archive opens from the chest at this place, or null. */
    public static UUID archiveAt(String at) {
        DiploData data = Papers.data();
        if (data != null) for (var chest : data.chests.entrySet()) if (chest.getValue().equals(at)) return chest.getKey();
        return null;
    }
}
