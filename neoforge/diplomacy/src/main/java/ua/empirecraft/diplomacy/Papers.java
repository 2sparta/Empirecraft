package ua.empirecraft.diplomacy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Stats;
import ua.empirecraft.townyforge.api.Treaties;

/**
 * Server side of signatures and treaty papers.
 *
 * <p>A signature is drawn once on the client and checked here ({@link Ink#problem}); a stored signature is only
 * ever replaced by another valid one, so wiping the canvas and leaving never leaves a player without one.
 *
 * <p>A paper starts blank in the hands of a nation's head or deputy (side A). They choose the kind and the
 * other nation, rewrite the text and sign on the left; from then on the text is frozen. The paper is handed
 * over in person: side B's head or deputy must hold it to sign on the right, and that signature puts the
 * treaty in force through {@link Treaties#conclude}.
 *
 * <p>Joining an alliance takes more than two signatures: the newcomer and every country of the alliance. After the
 * drafter the others sign in any order, each holding the paper; the last missing signature puts it in force.
 *
 * <p>Every side presses its country's seal ({@link Seals}) anywhere on the paper before it signs. «Вільний договір»
 * is the exception: it binds by word only, so it needs no seal. Petitions, charters, passports and free sheets live
 * in {@link Deeds}.
 *
 * <p>Whoever carries a paper can make any number of copies. A copy shows the same treaty as it stands now, but
 * only the original can be changed or signed.
 */
public final class Papers {
    public static final int SAVE = 0, KIND = 1, PARTY = 2, SIGN = 3, COPY = 4, STAMP = 5;
    public static final String TAG = "EmpireDoc", COPY_TAG = "EmpireDocCopy";
    static final int MAX_COPIES_AT_ONCE = 64;
    static final int MAX_DRAFTS = 10, MAX_LINES = 80, MAX_STAMPS = 16;
    static final long DRAFT_LIFE = TimeUnit.DAYS.toMillis(7);

    private Papers() {}

    static DiploData data() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.overworld().getDataStorage().computeIfAbsent(DiploData.FACTORY, DiploData.KEY);
    }

    // ---- signatures ----

    public static boolean hasSignature(UUID player) {
        DiploData data = data();
        return data != null && data.signatures.containsKey(player);
    }

    public static byte[] signature(UUID player) {
        DiploData data = data();
        byte[] ink = data == null ? null : data.signatures.get(player);
        return ink == null ? null : ink.clone();
    }

    /** Opens the drawing sheet with the current signature on it (or a clean one). */
    public static void openSignature(ServerPlayer player) {
        if (!Net.reachable(player, Net.OpenSignature.TYPE)) {
            say(player, "§cЩоб намалювати підпис, у грі потрібен мод «Дипломатія EmpireCraft» (empirecraft-diplomacy).");
            return;
        }
        byte[] ink = signature(player.getUUID());
        player.closeContainer();
        PacketDistributor.sendToPlayer(player, new Net.OpenSignature(ink == null ? new byte[0] : ink));
    }

    /** Stores the signature if it is a proper one. Returns the message the player was told. */
    public static String saveSignature(ServerPlayer player, byte[] ink) {
        DiploData data = data();
        String problem = data == null ? "Світ ще не готовий." : Ink.problem(ink);
        if (problem != null) return say(player, "§c" + problem + (hasSignature(player.getUUID()) ? " Старий підпис лишився." : ""));
        boolean first = !data.signatures.containsKey(player.getUUID());
        data.signatures.put(player.getUUID(), ink.clone());
        data.setDirty();
        String told = say(player, Countries.of(player.getUUID()).filter(c -> Stats.view(c.id()).bandit()).isPresent()
                ? "§aМітку збережено. Ваш підпис стоятиме під союзом банд." : "§aПідпис збережено. Ним ви підписуватимете договори.");
        // The first signature unlocks the country menu: show it right away.
        if (first) player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "town menu");
        return told;
    }

    // ---- who speaks for a nation ----

    public static boolean head(UUID nation, UUID player) {
        return Treaties.nation(nation).map(n -> player.equals(n.head())).orElse(false);
    }

    /** The deputy of the country that leads the nation: the same right to negotiate as the head (api.Ranks). */
    public static boolean deputy(UUID nation, UUID player) {
        return Treaties.nation(nation).map(Treaties.Nation::head).flatMap(Countries::of)
                .flatMap(country -> Ranks.deputy(country.id())).filter(player::equals).isPresent();
    }

    public static boolean speaksFor(UUID nation, UUID player) {
        return nation != null && player != null && (head(nation, player) || deputy(nation, player));
    }

    /** Bandit countries have no seal and no diplomacy table, and a single treaty: the clan ({@link Kinds#CLAN}). */
    static boolean band(Treaties.Nation nation) {
        return nation != null && Stats.view(nation.capital()).bandit();
    }

    static boolean clan(DiploData.Doc doc) {
        return Kinds.CLAN.equals(doc.kind);
    }

    /** What the paper does in the world: a clan is founded, or joined when one of the bands already has one. */
    static String pact(DiploData.Doc doc) {
        if (!clan(doc) || doc.b == null) return doc.kind;
        return Treaties.alliance(doc.a) == Treaties.alliance(doc.b) ? "UNION_FOUND" : "UNION_JOIN";
    }

    /** "держави" or "банди": what the sides of this paper are called. */
    private static String side(DiploData.Doc doc) {
        return clan(doc) ? "банди" : "держави";
    }

    private static String rulers(DiploData.Doc doc) {
        return clan(doc) ? "отаман або осавул" : "глава або довірена особа";
    }

    /** Whether the player is the head of this country, not the deputy. */
    static boolean leads(UUID country, UUID player) {
        return Countries.byId(country).filter(c -> c.isLeader(player)).isPresent();
    }

    static String titleOf(DiploData.Doc doc) {
        return "LETTER".equals(doc.kind) ? doc.landName : doc.kind.isEmpty() ? "Аркуш договору" : Kinds.title(doc.kind);
    }

    static String nationName(UUID nation) {
        return nation == null ? "" : Treaties.nation(nation).map(Treaties.Nation::name).orElse("(держави вже немає)");
    }

    /** Until 1.3.0 a nation had advisers; now each country has one deputy. The first adviser living in a country becomes it. */
    static void adoptAdvisers() {
        DiploData data = data();
        if (data == null || data.advisers.isEmpty() || !Countries.ready()) return;
        data.advisers.forEach((nation, people) -> people.forEach((player, name) ->
                Countries.of(player).filter(c -> nation.equals(c.nation()) && !c.isLeader(player)
                        && Ranks.deputy(c.id()).isEmpty()).ifPresent(c -> {
                    Ranks.appoint(c.id(), player);
                    Diplomacy.LOG.info("Adviser {} is now the deputy of {}", name, c.name());
                })));
        data.advisers.clear();
        data.setDirty();
    }

    /** Treaties signed before there was an archive get into it too. Run once the countries are known. */
    static void fillArchives() {
        DiploData data = data();
        if (data == null || !Countries.ready()) return;
        for (DiploData.Doc doc : data.docs.values()) {
            if (!doc.done || !doc.archives.isEmpty() || Deeds.is(doc)) continue;
            for (Countries.Country country : Countries.all())
                if (country.nation() != null && (country.nation().equals(doc.a) || country.nation().equals(doc.b))) doc.archives.add(country.id());
            data.setDirty();
        }
    }

    // ---- papers ----

    /** Gives a blank treaty paper to a nation's head or deputy. Returns the message the player was told. */
    public static String giveBlank(ServerPlayer player) {
        DiploData data = data();
        // A mayor's country gets the nation treaties are kept under on the spot (named after the country).
        Optional<Treaties.Nation> nation = Treaties.ensure(player.getUUID());
        if (data == null || nation.isEmpty())
            return say(player, "§cДоговори складає глава держави: заснуйте своє місто (/t new) або зверніться до мера.");
        if (!speaksFor(nation.get().id(), player.getUUID()))
            return say(player, band(nation.get()) ? "§cСоюз банд складають лише отаман та осавул." : "§cДоговори складають лише глава держави " + nation.get().name() + " та довірена особа.");
        boolean band = band(nation.get());
        if (!hasSignature(player.getUUID())) return say(player, "§cСпершу створіть свій підпис: /t menu → «Підпис».");
        // No diplomacy table, no treaty papers. A country at war still gets one: peace needs no table.
        UUID own = nation.get().id();
        String locked = band ? null : Treaties.locked(own);
        if (locked != null && Treaties.all().stream().noneMatch(other -> Treaties.atWar(own, other.id()))) return say(player, "§c" + locked);
        long now = System.currentTimeMillis();
        Deeds.forgetDrafts(data);
        long drafts = data.docs.values().stream().filter(d -> nation.get().id().equals(d.a) && d.sigA == null && !Deeds.is(d)).count();
        if (drafts >= MAX_DRAFTS)
            return say(player, (band ? "§cУ банди вже " : "§cУ держави вже ") + drafts + " непідписаних чернеток. Підпишіть їх або зачекайте: чернетки зникають за 7 днів.");
        DiploData.Doc doc = data.newDoc();
        doc.a = nation.get().id();
        doc.author = player.getUUID();
        doc.created = now;
        if (band) doc.kind = Kinds.CLAN;
        doc.text = Kinds.template(doc.kind, nation.get().name(), "");
        give(player, doc);
        if (band) return say(player, "§aВи отримали аркуш союзу банд. Візьміть його в руку й натисніть ПКМ: оберіть другу банду й підпишіть.");
        return say(player, "§aВи отримали чистий аркуш договору. Візьміть його в руку й натисніть ПКМ.");
    }

    static void give(ServerPlayer player, DiploData.Doc doc) {
        ItemStack paper = paper(doc);
        if (!player.getInventory().add(paper)) player.drop(paper, false);
        Sounds.fold(player);
    }

    static void giveCopy(ServerPlayer player, DiploData.Doc doc) {
        ItemStack stack = copies(doc, 1);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        Sounds.fold(player);
    }

    public static UUID docId(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (stack.isEmpty() || data == null) return null;
        CompoundTag tag = data.copyTag();
        if (!tag.contains(TAG)) return null;
        try {
            return UUID.fromString(tag.getString(TAG));
        } catch (IllegalArgumentException bad) {
            return null;
        }
    }

    /** Client side: the same test without touching server data. */
    static boolean docIdOnClient(ItemStack stack) {
        return docId(stack) != null;
    }

    public static boolean isCopy(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return docId(stack) != null && data.copyTag().getBoolean(COPY_TAG);
    }

    /** {@code count} copies of a paper: ordinary stacks of them, unlike the original. */
    private static ItemStack copies(DiploData.Doc doc, int count) {
        ItemStack stack = new ItemStack(Deeds.item(doc.kind), count);
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, doc.id.toString());
        tag.putBoolean(COPY_TAG, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        label(stack, doc);
        return stack;
    }

    private static String copy(ServerPlayer player, DiploData.Doc doc, int count) {
        int n = Math.max(1, Math.min(MAX_COPIES_AT_ONCE, count));
        ItemStack stack = copies(doc, n);
        player.getInventory().add(stack);
        if (!stack.isEmpty()) player.drop(stack, false); // no room: the rest lands at the feet
        return say(player, "§aЗроблено копій: " + n + ". Копію можна читати, а підписують і змінюють лише оригінал.");
    }

    /** {@code /diplo copy}: copies of the paper in the player's hand. */
    public static String copyHeld(ServerPlayer player, int count) {
        UUID id = docId(player.getMainHandItem());
        if (id == null) id = docId(player.getOffhandItem());
        DiploData data = data();
        DiploData.Doc doc = data == null || id == null ? null : data.docs.get(id);
        if (doc == null) return say(player, "§cВізьміть документ у руку.");
        return copy(player, doc, count);
    }

    static ItemStack paper(DiploData.Doc doc) {
        ItemStack stack = new ItemStack(Deeds.item(doc.kind));
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, doc.id.toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        label(stack, doc);
        return stack;
    }

    private static void label(ItemStack stack, DiploData.Doc doc) {
        boolean copy = isCopy(stack);
        if (Deeds.is(doc)) {
            Deeds.label(stack, doc, copy);
            return;
        }
        String title = (doc.kind.isEmpty() ? "Аркуш договору" : Kinds.title(doc.kind)) + (copy ? " (копія)" : "");
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(title).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)));
        List<Component> lines = new ArrayList<>();
        String parties = nameA(doc) + (doc.b == null ? "" : " і " + nameB(doc));
        lines.add(line("Сторони: " + parties, ChatFormatting.GRAY));
        boolean lapsed = lapsed(doc) != null;
        lines.add(line(lapsed ? "Утратив силу" : doc.done ? "Чинний: підписано всіма сторонами" : doc.sigA != null
                        ? joining(doc) ? "Чекає на підписи" : "Чекає на другий підпис" : "Чернетка",
                lapsed ? ChatFormatting.GRAY : doc.done ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        if (joining(doc) && !doc.approvals.isEmpty())
            lines.add(line((clan(doc) ? "За клан підписали: " : "За альянс підписали: ") + String.join(", ", doc.approvals.values()), ChatFormatting.GRAY));
        if (copy) lines.add(line("Копія: підписує й змінює лише оригінал", ChatFormatting.GRAY));
        lines.add(line("ПКМ: відкрити, ПКМ по гравцеві: показати", ChatFormatting.DARK_GRAY));
        stack.set(DataComponents.LORE, new ItemLore(lines));
        if (doc.done && !lapsed && !copy) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        else stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
    }

    /**
     * Null while a signed treaty is in force, otherwise why it no longer is. The paper itself never changes, so this is
     * asked every time it is read: a side may have been deleted or have entered an alliance, the treaty may be broken.
     */
    static String lapsed(DiploData.Doc doc) {
        TownStore store = TownyForge.store();
        if (!doc.done || store == null || doc.b == null || "FREE".equals(doc.kind) || Deeds.is(doc)) return null;
        boolean a = store.nations.containsKey(doc.a), b = store.nations.containsKey(doc.b);
        if (clan(doc)) return Treaties.alliance(doc.a) || Treaties.alliance(doc.b) ? null : "Союз утратив силу: клану більше немає.";
        if (doc.kind.startsWith("UNION_")) // one of the two nations is always gone: it became part of the other
            return Treaties.alliance(doc.a) || Treaties.alliance(doc.b) ? null : "Договір утратив силу: альянсу більше немає.";
        if (!a || !b) {
            String side = a ? nameB(doc) : nameA(doc);
            return "Договір утратив силу: " + (store.townByName(side) == null ? "держави " + side + " більше немає." : "держава " + side + " увійшла до альянсу.");
        }
        return "PEACE".equals(doc.kind) || store.treatyBetween(doc.a, doc.b, java.util.Set.of(doc.kind)) != null ? null : "Договір більше не діє.";
    }

    static Component line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(s -> s.withItalic(false).withColor(color));
    }

    /** Whether the player carries this paper: signing needs the paper in hand, not just its number. */
    static boolean holds(ServerPlayer player, UUID id) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (id.equals(docId(player.getInventory().getItem(i)))) return true;
        return false;
    }

    static boolean holdsOriginal(ServerPlayer player, UUID id) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (id.equals(docId(stack)) && !isCopy(stack)) return true;
        }
        return false;
    }

    /** Refreshes the name and lore of every copy of this paper the player carries. */
    static void relabel(ServerPlayer player, DiploData.Doc doc) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (doc.id.equals(docId(stack))) label(stack, doc);
        }
    }

    public static DocView view(ServerPlayer player, UUID id) {
        DiploData data = data();
        DiploData.Doc doc = data == null ? null : data.docs.get(id);
        if (doc == null) return null;
        if (Deeds.is(doc)) return Deeds.view(player, doc);
        UUID me = player.getUUID();
        boolean free = "FREE".equals(doc.kind), original = holdsOriginal(player, id);
        boolean editable = !doc.done && doc.sigA == null && speaksFor(doc.a, me);
        List<String> nations = new ArrayList<>(), kinds = new ArrayList<>();
        boolean signA = editable, signB = !doc.done && doc.sigA != null && doc.sigB == null && speaksFor(doc.b, me);
        String status;
        String lapsed = lapsed(doc);
        if (lapsed != null) status = lapsed;
        else if (doc.done && Treaties.ending(doc.a, doc.b, doc.kind) > 0)
            status = "Договір розірвано. Він діє до " + Breaking.when(Treaties.ending(doc.a, doc.b, doc.kind)) + ".";
        else if (doc.done) status = free ? "Підписано обома сторонами. Умови тримаються на слові." : "Договір чинний: його підписали всі сторони.";
        else if (doc.sigA != null && joining(doc)) {
            UUID alliance = allianceSide(doc), candidate = alliance.equals(doc.a) ? doc.b : doc.a;
            boolean candidateSigns = candidate.equals(doc.b) && doc.sigB == null && speaksFor(candidate, me);
            boolean memberSigns = memberToSign(doc, alliance, me) != null;
            signA = memberSigns && alliance.equals(doc.a);
            signB = candidateSigns || memberSigns && alliance.equals(doc.b);
            List<String> missing = missing(doc, alliance);
            status = missing.isEmpty() ? (clan(doc) ? "Клан підписав. Чекає на банду " : "Альянс підписав. Чекає на державу ") + nationName(candidate) + "."
                    : "Ще мають підписати за " + (clan(doc) ? "клан: " : "альянс: ") + String.join(", ", missing) + ".";
        } else if (doc.sigA != null && clan(doc)) status = "Чекає на підпис банди " + nationName(doc.b) + ". Передайте аркуш її отаманові чи осавулу.";
        else if (doc.sigA != null) status = "Чекає на " + (free ? "" : "печатку й ") + "підпис держави " + nationName(doc.b) + ". Передайте аркуш її главі чи довіреній особі.";
        else if (editable && clan(doc)) status = "Чернетка: оберіть другу банду, впишіть умови й підпишіть зліва. Печатка не потрібна.";
        else if (editable) status = free ? "Впишіть що завгодно й підпишіть зліва: гра умов не перевіряє."
                : "Чернетка: оберіть вид і другу сторону, впишіть умови, поставте печатку й підпишіть зліва.";
        else status = "Чернетка " + side(doc) + " " + nationName(doc.a) + ".";
        boolean stamp = original && mayStamp(player, doc);
        if (!original) {
            editable = signA = signB = false;
            status = lapsed != null ? "Копія. " + lapsed : doc.done ? "Копія чинного договору." : "Копія: підписати й змінити можна лише оригінал.";
        }
        if (editable) {
            for (Treaties.Nation n : Treaties.all()) if (deals(doc, n)) nations.add(n.name());
            if (!clan(doc)) for (String kind : Kinds.ALL) kinds.add(Kinds.title(kind));
        }
        String b = nameB(doc);
        return new DocView(doc.id, "document", clan(doc) ? "СОЮЗ БАНД" : "ДОГОВІР", doc.kind.isEmpty() ? "" : Kinds.title(doc.kind), kinds,
                (clan(doc) ? "між бандою " : "між державою ") + nameA(doc), clan(doc) ? "та бандою" : "та державою", b, nations, doc.text, ink(doc.sigA), ink(doc.sigB), nameA(doc), b,
                doc.nameA, doc.nameB, editable, signA, signB, stamp, holds(player, id) || Deeds.mayRead(player, doc),
                hasSignature(me), shorten(status), marks(doc), stamp ? Seals.sign(player) : new byte[0],
                List.of(), Deeds.NOBODY, "", "", "", doc.kind.toLowerCase(java.util.Locale.ROOT));
    }

    /** Who may stand on the other side. Bands are a secret: only other bands deal with them, and whoever they are at war with. */
    private static boolean deals(DiploData.Doc doc, Treaties.Nation other) {
        return !other.id().equals(doc.a) && (band(other) == clan(doc) || !clan(doc) && Treaties.atWar(doc.a, other.id()));
    }

    static byte[] ink(byte[] ink) {
        return ink == null ? new byte[0] : ink;
    }

    static List<DocView.Mark> marks(DiploData.Doc doc) {
        return doc.stamps.stream().map(stamp -> new DocView.Mark(stamp.seal(), stamp.x(), stamp.y())).toList();
    }

    static String shorten(String status) {
        return status.length() > 250 ? status.substring(0, 249) + "…" : status;
    }

    /** Whether this player's seal belongs on the paper now: for a treaty only the people who sign it press seals. */
    private static boolean mayStamp(ServerPlayer player, DiploData.Doc doc) {
        if (Deeds.is(doc)) return Deeds.mayStamp(player, doc);
        UUID me = player.getUUID();
        return !doc.done && !clan(doc) && (speaksFor(doc.a, me) || speaksFor(doc.b, me)
                || joining(doc) && Countries.of(me).filter(c -> allianceSide(doc).equals(c.nation()) && Ranks.rules(c.id(), me)).isPresent());
    }

    private static String stamp(ServerPlayer player, DiploData.Doc doc, String at) {
        if (!mayStamp(player, doc)) return say(player, "§cВаша печатка цьому паперу не потрібна.");
        String[] xy = at.split(",");
        DiploData.Stamp mark = xy.length == 2 ? Seals.mark(player, number(xy[0]), number(xy[1])) : null;
        if (mark == null) return say(player, "§cУ вас немає печатки при собі.");
        // pressing the same seal again moves it, unless this is somebody's free sheet: there it may stand many times
        if (!"LETTER".equals(doc.kind)) doc.stamps.removeIf(old -> java.util.Arrays.equals(old.seal(), mark.seal()));
        if (doc.stamps.size() >= MAX_STAMPS) return say(player, "§cНа аркуші більше немає місця для печаток.");
        doc.stamps.add(mark);
        Sounds.stamp(player);
        return say(player, "§aПечатку поставлено.");
    }

    private static String nameA(DiploData.Doc doc) {
        return doc.done && !doc.titleA.isEmpty() ? doc.titleA : nationName(doc.a);
    }

    private static String nameB(DiploData.Doc doc) {
        return doc.done && !doc.titleB.isEmpty() ? doc.titleB : nationName(doc.b);
    }

    // ---- joining an alliance ----

    private static boolean joining(DiploData.Doc doc) {
        return doc.b != null && "UNION_JOIN".equals(pact(doc));
    }

    private static UUID allianceSide(DiploData.Doc doc) {
        return Treaties.alliance(doc.a) ? doc.a : doc.b;
    }

    private static List<Countries.Country> members(UUID alliance) {
        return Countries.all().stream().filter(country -> alliance.equals(country.nation())).toList();
    }

    /** Names of the alliance's countries that have not signed yet. */
    private static List<String> missing(DiploData.Doc doc, UUID alliance) {
        return members(alliance).stream().filter(country -> !doc.approvals.containsKey(country.id()))
                .map(Countries.Country::name).toList();
    }

    /** The member country this player may still sign for (its head or deputy), or null. */
    private static Countries.Country memberToSign(DiploData.Doc doc, UUID alliance, UUID player) {
        Countries.Country country = Countries.of(player).orElse(null);
        if (country == null || !alliance.equals(country.nation()) || doc.approvals.containsKey(country.id())) return null;
        return Ranks.rules(country.id(), player) ? country : null;
    }

    /** A signature on a joining paper after the drafter's. */
    private static String cosign(ServerPlayer player, DiploData.Doc doc, byte[] ink) {
        UUID me = player.getUUID(), alliance = allianceSide(doc), candidate = alliance.equals(doc.a) ? doc.b : doc.a;
        boolean asCandidate = candidate.equals(doc.b) && doc.sigB == null && speaksFor(candidate, me);
        Countries.Country member = memberToSign(doc, alliance, me);
        if (!asCandidate && member == null)
            return say(player, clan(doc) ? "§cСоюз підписують банда, що вступає, і отамани клану, які ще не підписали."
                    : "§cЦей договір підписують держава, що вступає, і правителі держав альянсу, які ще не підписали.");
        String problem = rules(player, doc, asCandidate ? candidate : alliance);
        if (problem != null) return say(player, "§c" + problem);
        String name = People.signs(player);
        if (!asCandidate) doc.approvals.put(member.id(), member.name() + " (" + name + ")");
        if (alliance.equals(doc.a) ? asCandidate : doc.sigB == null) {
            // the right box holds the newcomer's signature, or the first one for the alliance
            doc.sigB = ink;
            doc.signerB = me;
            doc.nameB = name;
        }
        boolean candidateSigned = candidate.equals(doc.a) || doc.sigB != null;
        List<String> missing = missing(doc, alliance);
        if (!candidateSigned || !missing.isEmpty()) {
            String waiting = missing.isEmpty() ? side(doc) + " " + nationName(candidate) : (clan(doc) ? "банд клану: " : "держав альянсу: ") + String.join(", ", missing);
            return say(player, "§aВаш підпис поставлено. Ще чекаємо на підписи " + waiting + ".");
        }
        return conclude(player, doc);
    }

    /** Puts a fully signed paper in force and tells both sides. */
    private static String conclude(ServerPlayer player, DiploData.Doc doc) {
        String titleA = nationName(doc.a), titleB = nationName(doc.b);
        List<UUID> told = new ArrayList<>();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null)
            for (ServerPlayer other : server.getPlayerList().getPlayers())
                if (other != player && (speaksFor(doc.a, other.getUUID()) || speaksFor(doc.b, other.getUUID()))) told.add(other.getUUID());
        java.util.Set<UUID> archives = new java.util.LinkedHashSet<>();
        for (Countries.Country country : Countries.all())
            if (doc.a.equals(country.nation()) || doc.b.equals(country.nation())) archives.add(country.id());
        boolean free = "FREE".equals(doc.kind);
        String pact = pact(doc), problem = free ? null : Treaties.check(doc.a, doc.b, pact);
        if (problem == null && !free) problem = Treaties.conclude(doc.a, doc.b, pact, Kinds.title(doc.kind) + ": " + doc.text);
        if (problem != null) return say(player, "§c" + problem);
        doc.titleA = titleA;
        doc.titleB = titleB;
        doc.done = true;
        doc.archives.addAll(archives);
        String news = "§a" + Kinds.title(doc.kind) + " (" + titleA + " і " + titleB + ")" + (free ? " підписано." : " набув чинності.");
        for (UUID id : told) say(server.getPlayerList().getPlayer(id), news);
        return say(player, news);
    }

    /** Opens the paper on the player's screen (right click with it in hand). */
    public static void open(ServerPlayer player, UUID id) {
        DiploData data = data();
        DiploData.Doc doc = data == null ? null : data.docs.get(id);
        if (doc == null) {
            say(player, "§7Цей аркуш порожній: документа з таким номером немає.");
            return;
        }
        relabel(player, doc);
        if (!Net.reachable(player, Net.OpenDocument.TYPE)) {
            say(player, "§cЩоб читати документи, у грі потрібен мод «Дипломатія EmpireCraft» (empirecraft-diplomacy).");
            return;
        }
        Sounds.paper(player);
        PacketDistributor.sendToPlayer(player, new Net.OpenDocument(view(player, id)));
    }

    /** The same with the saved signature. */
    public static String act(ServerPlayer player, UUID id, int action, String arg, String text) {
        return act(player, id, action, arg, text, new byte[0]);
    }

    /** A change from the paper screen. Returns what the player was told ("" for a quiet save). */
    public static String act(ServerPlayer player, UUID id, int action, String arg, String text, byte[] drawn) {
        DiploData data = data();
        DiploData.Doc doc = data == null ? null : data.docs.get(id);
        if (doc == null) return say(player, "§cДокумента з таким номером немає.");
        if (action == COPY && !holds(player, id) && Deeds.mayRead(player, doc)) return copy(player, doc, number(arg)); // from the archive
        if (!holds(player, id)) return say(player, "§cЩоб змінити чи підписати документ, тримайте аркуш при собі.");
        if (action != COPY && !holdsOriginal(player, id))
            return say(player, "§cЦе копія: змінити чи підписати можна лише оригінал.");
        byte[] ink = null;
        if (action == SIGN) {
            boolean anew = drawn != null && drawn.length > 0;
            ink = anew ? drawn.clone() : signature(player.getUUID());
            if (ink == null) return say(player, "§cУ вас немає підпису: /t menu → «Підпис».");
            String problem = anew ? Ink.problem(ink) : null;
            if (problem != null) return say(player, "§c" + problem);
        }
        int signed = signatures(doc);
        String told = Deeds.is(doc) && action != COPY && action != STAMP ? Deeds.act(player, doc, action, arg, text, ink) : switch (action) {
            case SAVE -> edit(player, doc, text) ? "" : say(player, "§7Цей договір уже не можна змінити.");
            case KIND -> kind(player, doc, arg, text);
            case PARTY -> party(player, doc, arg, text);
            case SIGN -> "B".equals(arg) ? signB(player, doc, ink) : signA(player, doc, text, ink);
            case STAMP -> {
                if (!Deeds.is(doc)) edit(player, doc, text);
                else Deeds.edit(player, doc, text);
                yield stamp(player, doc, arg);
            }
            case COPY -> {
                if (holdsOriginal(player, id) && (Deeds.is(doc) ? Deeds.edit(player, doc, text) : edit(player, doc, text))) data.setDirty(); // keep what was just typed
                yield copy(player, doc, number(arg));
            }
            default -> "";
        };
        if (signatures(doc) > signed) Sounds.quill(player);
        data.setDirty();
        relabel(player, doc);
        if (action != SAVE && Net.reachable(player, Net.OpenDocument.TYPE))
            PacketDistributor.sendToPlayer(player, new Net.OpenDocument(view(player, id)));
        return told;
    }

    private static int signatures(DiploData.Doc doc) {
        return (doc.sigA == null ? 0 : 1) + (doc.sigB == null ? 0 : 1) + doc.approvals.size();
    }

    private static int number(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException bad) {
            return 1;
        }
    }

    private static boolean edit(ServerPlayer player, DiploData.Doc doc, String text) {
        if (doc.done || doc.sigA != null || !speaksFor(doc.a, player.getUUID())) return false;
        doc.text = clean(text);
        return true;
    }

    /** Printable text only, at most {@link DocView#MAX_TEXT} characters and {@link #MAX_LINES} lines. */
    static String clean(String text) {
        StringBuilder out = new StringBuilder();
        int lines = 1;
        for (char c : (text == null ? "" : text).toCharArray()) {
            if (out.length() >= DocView.MAX_TEXT) break;
            if (c == '\n') {
                if (lines++ >= MAX_LINES) continue;
                out.append(c);
            } else if (c >= ' ' && c != 127 && c != '§') {
                out.append(c);
            }
        }
        return out.toString().strip();
    }

    private static boolean untouched(DiploData.Doc doc, String text) {
        String current = clean(text);
        return current.isBlank() || current.equals(Kinds.template(doc.kind, nationName(doc.a), nationName(doc.b)));
    }

    private static String kind(ServerPlayer player, DiploData.Doc doc, String name, String text) {
        String kind = Kinds.byTitle(name);
        if (kind.isEmpty() || clan(doc) && kind.equals(Kinds.CLAN)) return "";
        if (clan(doc)) return say(player, "§cУ банди один документ: союз банд.");
        if (kind.equals(Kinds.CLAN)) return say(player, "§cСоюз банд укладають лише банди.");
        boolean fresh = untouched(doc, text);
        if (!edit(player, doc, text)) return say(player, "§7Цей договір уже не можна змінити.");
        doc.kind = kind;
        if (fresh) doc.text = Kinds.template(kind, nationName(doc.a), nationName(doc.b));
        return "";
    }

    private static String party(ServerPlayer player, DiploData.Doc doc, String name, String text) {
        Optional<Treaties.Nation> other = Treaties.byName(name);
        if (other.isEmpty() || !deals(doc, other.get())) return say(player, clan(doc) ? "§cТакої банди немає." : "§cТакої держави немає.");
        boolean fresh = untouched(doc, text);
        if (!edit(player, doc, text)) return say(player, "§7Цей договір уже не можна змінити.");
        doc.b = other.get().id();
        if (fresh) doc.text = Kinds.template(doc.kind, nationName(doc.a), other.get().name());
        return "";
    }

    private static String signA(ServerPlayer player, DiploData.Doc doc, String text, byte[] ink) {
        UUID me = player.getUUID();
        if (!doc.done && doc.sigA != null && joining(doc)) return cosign(player, doc, ink);
        if (doc.done || doc.sigA != null) return say(player, "§7Цей бік договору вже підписано.");
        if (!speaksFor(doc.a, me))
            return say(player, "§cЛівий підпис ставить " + rulers(doc) + " " + side(doc) + " " + nationName(doc.a) + ". Ви не можете підписати за неї.");
        edit(player, doc, text);
        if (doc.kind.isEmpty()) return say(player, "§cОберіть вид договору.");
        if (doc.b == null) return say(player, clan(doc) ? "§cОберіть другу банду." : "§cОберіть другу державу.");
        String problem = rules(player, doc, doc.a);
        if (problem != null) return say(player, "§c" + problem);
        doc.sigA = ink;
        doc.signerA = me;
        doc.nameA = People.signs(player);
        if (joining(doc) ? allianceSide(doc).equals(doc.a) : clan(doc)) // a clan may appear before the other band signs
            Countries.of(me).ifPresent(country -> doc.approvals.put(country.id(), country.name() + " (" + doc.nameA + ")"));
        if (joining(doc))
            return say(player, clan(doc) ? "§aВи підписали союз. Текст більше не змінюється. Підписати мають банда, що вступає, і всі отамани клану."
                    : "§aВи підписали договір. Текст більше не змінюється. Передайте аркуш решті держав: підписати мають держава, що вступає, і всі держави альянсу.");
        return say(player, "§aВи підписали договір від імені " + side(doc) + " " + nationName(doc.a) + ". Текст більше не змінюється. Передайте аркуш "
                + (clan(doc) ? "отаманові чи осавулу банди " : "главі чи довіреній особі держави ") + nationName(doc.b) + ".");
    }

    private static String signB(ServerPlayer player, DiploData.Doc doc, byte[] ink) {
        UUID me = player.getUUID();
        if (doc.done) return say(player, "§7Договір уже підписано обома сторонами.");
        if (doc.sigA == null) return say(player, "§cСпершу договір підписує той, хто його склав: " + nationName(doc.a) + ".");
        if (joining(doc)) return cosign(player, doc, ink);
        if (!speaksFor(doc.b, me))
            return say(player, "§cПравий підпис ставить " + rulers(doc) + " " + side(doc) + " " + nationName(doc.b) + ". Ви не можете підписати за неї.");
        String problem = rules(player, doc, doc.b);
        if (problem != null) return say(player, "§c" + problem);
        doc.sigB = ink;
        doc.signerB = me;
        doc.nameB = People.signs(player);
        String told = conclude(player, doc);
        if (!doc.done) {
            doc.sigB = null;
            doc.signerB = null;
            doc.nameB = "";
        }
        return told;
    }

    /** The treaty rules for one side at the moment it signs. */
    private static String rules(ServerPlayer player, DiploData.Doc doc, UUID side) {
        if ("FREE".equals(doc.kind)) return null;
        if (clan(doc)) return Treaties.alliance(doc.a) && Treaties.alliance(doc.b)
                ? "Обидві банди вже мають свої клани: одна з них спершу має вийти зі свого." : Treaties.check(doc.a, doc.b, pact(doc));
        String problem = Treaties.check(doc.a, doc.b, doc.kind);
        if (problem == null && !"PEACE".equals(doc.kind)) {
            String locked = Treaties.locked(side);
            if (locked != null) problem = "Держава " + nationName(side) + ": " + locked;
        }
        Countries.Country country = Countries.of(player.getUUID()).orElse(null);
        if (problem == null && country != null && !Stats.view(country.id()).bandit() && !Seals.stamped(doc, country.id())) // a band has no seal
            problem = !Seals.has(country.id()) ? "У державі немає печатки. Глава вирізає її: /t menu → «Налаштування держави» → «Печатка держави»."
                    : "Спершу поставте на аркуш чинну печатку держави " + country.name() + ": кнопка «Печатка».";
        return problem;
    }

    static String say(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(text));
        return text;
    }
}
