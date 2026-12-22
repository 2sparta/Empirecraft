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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Treaties;

/**
 * Server side of signatures and treaty papers.
 *
 * <p>A signature is drawn once on the client and checked here ({@link Ink#problem}); a stored signature is only
 * ever replaced by another valid one, so wiping the canvas and leaving never leaves a player without one.
 *
 * <p>A paper starts blank in the hands of a nation's head or adviser (side A). They choose the kind and the
 * other nation, rewrite the text and sign on the left; from then on the text is frozen. The paper is handed
 * over in person: side B's head or adviser must hold it to sign on the right, and that signature puts the
 * treaty in force through {@link Treaties#conclude}.
 *
 * <p>Joining an alliance takes more than two signatures: the newcomer and every country of the alliance. After the
 * drafter the others sign in any order, each holding the paper; the last missing signature puts it in force.
 *
 * <p>Whoever carries a paper can make any number of copies. A copy shows the same treaty as it stands now, but
 * only the original can be changed or signed.
 */
public final class Papers {
    public static final int SAVE = 0, KIND = 1, PARTY = 2, SIGN = 3, COPY = 4;
    public static final String TAG = "EmpireDoc", COPY_TAG = "EmpireDocCopy";
    static final int MAX_COPIES_AT_ONCE = 64;
    static final int MAX_DRAFTS = 10, MAX_LINES = 14;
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
        String told = say(player, "§aПідпис збережено. Ним ви підписуватимете договори.");
        // The first signature unlocks the country menu: show it right away.
        if (first) player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "town menu");
        return told;
    }

    // ---- who speaks for a nation ----

    public static boolean head(UUID nation, UUID player) {
        return Treaties.nation(nation).map(n -> player.equals(n.head())).orElse(false);
    }

    public static boolean adviser(UUID nation, UUID player) {
        DiploData data = data();
        if (data == null || !data.advisers.getOrDefault(nation, Map.of()).containsKey(player)) return false;
        // An adviser who left the nation no longer speaks for it.
        return Treaties.of(player).map(n -> n.id().equals(nation)).orElse(false);
    }

    public static boolean speaksFor(UUID nation, UUID player) {
        return nation != null && player != null && (head(nation, player) || adviser(nation, player));
    }

    static String nationName(UUID nation) {
        return nation == null ? "" : Treaties.nation(nation).map(Treaties.Nation::name).orElse("(держави вже немає)");
    }

    // ---- advisers ----

    public static String appoint(ServerPlayer head, ServerPlayer adviser, boolean add) {
        Optional<Treaties.Nation> nation = Treaties.of(head.getUUID());
        if (nation.isEmpty() || !head.getUUID().equals(nation.get().head()))
            return say(head, "§cРадників призначає глава держави: мер її столиці.");
        DiploData data = data();
        Map<UUID, String> people = data.advisers.computeIfAbsent(nation.get().id(), k -> new java.util.LinkedHashMap<>());
        if (!add) {
            if (people.remove(adviser.getUUID()) == null) return say(head, "§7" + adviser.getGameProfile().getName() + " не був радником.");
            data.setDirty();
            say(adviser, "§eВи більше не радник держави " + nation.get().name() + ".");
            return say(head, "§a" + adviser.getGameProfile().getName() + " більше не радник.");
        }
        if (!Treaties.of(adviser.getUUID()).map(n -> n.id().equals(nation.get().id())).orElse(false))
            return say(head, "§cРадником може бути лише житель вашої держави.");
        people.put(adviser.getUUID(), adviser.getGameProfile().getName());
        data.setDirty();
        say(adviser, "§aВас призначено радником держави " + nation.get().name() + ": ви можете складати й підписувати договори.");
        return say(head, "§a" + adviser.getGameProfile().getName() + " тепер радник і може підписувати договори.");
    }

    public static String unappoint(ServerPlayer head, String name) {
        Optional<Treaties.Nation> nation = Treaties.of(head.getUUID());
        if (nation.isEmpty() || !head.getUUID().equals(nation.get().head()))
            return say(head, "§cРадників призначає глава держави: мер її столиці.");
        DiploData data = data();
        Map<UUID, String> people = data.advisers.getOrDefault(nation.get().id(), Map.of());
        UUID found = null;
        for (Map.Entry<UUID, String> entry : people.entrySet()) if (entry.getValue().equalsIgnoreCase(name)) found = entry.getKey();
        if (found == null) return say(head, "§7Радника " + name + " немає.");
        people.remove(found);
        data.setDirty();
        return say(head, "§a" + name + " більше не радник.");
    }

    public static String listAdvisers(ServerPlayer player) {
        Optional<Treaties.Nation> nation = Treaties.of(player.getUUID());
        if (nation.isEmpty()) return say(player, "§7Ваше місто не в державі.");
        DiploData data = data();
        List<String> names = new ArrayList<>(data.advisers.getOrDefault(nation.get().id(), Map.of()).values());
        return say(player, "§6Держава " + nation.get().name() + "§7: глава й радники підписують договори. Радники: "
                + (names.isEmpty() ? "немає" : String.join(", ", names)) + ".");
    }

    // ---- papers ----

    /** Gives a blank treaty paper to a nation's head or adviser. Returns the message the player was told. */
    public static String giveBlank(ServerPlayer player) {
        DiploData data = data();
        // A mayor's country gets the nation treaties are kept under on the spot (named after the country).
        Optional<Treaties.Nation> nation = Treaties.ensure(player.getUUID());
        if (data == null || nation.isEmpty())
            return say(player, "§cДоговори складає глава держави: заснуйте своє місто (/t new) або зверніться до мера.");
        if (!speaksFor(nation.get().id(), player.getUUID()))
            return say(player, "§cДоговори складають лише глава держави " + nation.get().name() + " та її радники.");
        if (!hasSignature(player.getUUID())) return say(player, "§cСпершу створіть свій підпис: /t menu → «Підпис».");
        // No diplomacy table, no treaty papers. A country at war still gets one: peace needs no table.
        UUID own = nation.get().id();
        String locked = Treaties.locked(own);
        if (locked != null && Treaties.all().stream().noneMatch(other -> Treaties.atWar(own, other.id()))) return say(player, "§c" + locked);
        long now = System.currentTimeMillis();
        data.docs.values().removeIf(d -> d.sigA == null && now - d.created > DRAFT_LIFE);
        long drafts = data.docs.values().stream().filter(d -> nation.get().id().equals(d.a) && d.sigA == null).count();
        if (drafts >= MAX_DRAFTS)
            return say(player, "§cУ держави вже " + drafts + " непідписаних чернеток. Підпишіть їх або зачекайте: чернетки зникають за 7 днів.");
        DiploData.Doc doc = data.newDoc();
        doc.a = nation.get().id();
        doc.author = player.getUUID();
        doc.created = now;
        doc.text = Kinds.template("", nation.get().name(), "");
        ItemStack paper = paper(doc);
        if (!player.getInventory().add(paper)) player.drop(paper, false);
        return say(player, "§aВи отримали чистий аркуш договору. Візьміть його в руку й натисніть ПКМ.");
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
        ItemStack stack = new ItemStack(Items.PAPER, count);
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
        if (doc == null) return say(player, "§cВізьміть аркуш договору в руку.");
        return copy(player, doc, count);
    }

    static ItemStack paper(DiploData.Doc doc) {
        ItemStack stack = new ItemStack(Items.PAPER);
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, doc.id.toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        label(stack, doc);
        return stack;
    }

    private static void label(ItemStack stack, DiploData.Doc doc) {
        boolean copy = isCopy(stack);
        String title = (doc.kind.isEmpty() ? "Аркуш договору" : Kinds.title(doc.kind)) + (copy ? " (копія)" : "");
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(title).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)));
        List<Component> lines = new ArrayList<>();
        String parties = nameA(doc) + (doc.b == null ? "" : " і " + nameB(doc));
        lines.add(line("Сторони: " + parties, ChatFormatting.GRAY));
        lines.add(line(doc.done ? "Чинний: підписано всіма сторонами" : doc.sigA != null
                        ? joining(doc) ? "Чекає на підписи" : "Чекає на другий підпис" : "Чернетка",
                doc.done ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        if (joining(doc) && !doc.approvals.isEmpty())
            lines.add(line("За альянс підписали: " + String.join(", ", doc.approvals.values()), ChatFormatting.GRAY));
        if (copy) lines.add(line("Копія: підписує й змінює лише оригінал", ChatFormatting.GRAY));
        lines.add(line("ПКМ з аркушем у руці: відкрити", ChatFormatting.DARK_GRAY));
        stack.set(DataComponents.LORE, new ItemLore(lines));
        if (doc.done && !copy) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }

    private static Component line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(s -> s.withItalic(false).withColor(color));
    }

    /** Whether the player carries this paper: signing needs the paper in hand, not just its number. */
    static boolean holds(ServerPlayer player, UUID id) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (id.equals(docId(player.getInventory().getItem(i)))) return true;
        return false;
    }

    private static boolean holdsOriginal(ServerPlayer player, UUID id) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (id.equals(docId(stack)) && !isCopy(stack)) return true;
        }
        return false;
    }

    /** Refreshes the name and lore of every copy of this paper the player carries. */
    private static void relabel(ServerPlayer player, DiploData.Doc doc) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (doc.id.equals(docId(stack))) label(stack, doc);
        }
    }

    public static DocView view(ServerPlayer player, UUID id) {
        DiploData data = data();
        DiploData.Doc doc = data == null ? null : data.docs.get(id);
        if (doc == null) return null;
        UUID me = player.getUUID();
        boolean editable = !doc.done && doc.sigA == null && speaksFor(doc.a, me);
        List<String> nations = new ArrayList<>();
        if (editable) for (Treaties.Nation n : Treaties.all()) if (!n.id().equals(doc.a)) nations.add(n.name());
        boolean signA = editable, signB = !doc.done && doc.sigA != null && doc.sigB == null && speaksFor(doc.b, me);
        String status;
        if (doc.done) status = "Договір чинний: його підписали всі сторони.";
        else if (doc.sigA != null && joining(doc)) {
            UUID alliance = allianceSide(doc), candidate = alliance.equals(doc.a) ? doc.b : doc.a;
            boolean candidateSigns = candidate.equals(doc.b) && doc.sigB == null && speaksFor(candidate, me);
            boolean memberSigns = memberToSign(doc, alliance, me) != null;
            signA = memberSigns && alliance.equals(doc.a);
            signB = candidateSigns || memberSigns && alliance.equals(doc.b);
            List<String> missing = missing(doc, alliance);
            status = missing.isEmpty() ? "Альянс підписав. Чекає на державу " + nationName(candidate) + "."
                    : "Ще мають підписати за альянс: " + String.join(", ", missing) + ".";
        } else if (doc.sigA != null) status = "Чекає на підпис держави " + nationName(doc.b) + ". Передайте аркуш її главі чи раднику.";
        else if (editable) status = "Чернетка: оберіть вид і другу сторону, впишіть умови й підпишіть зліва.";
        else status = "Чернетка держави " + nationName(doc.a) + ".";
        if (holds(player, id) && !holdsOriginal(player, id)) {
            editable = signA = signB = false;
            nations.clear();
            status = doc.done ? "Копія чинного договору." : "Копія: підписати й змінити можна лише оригінал.";
        }
        if (status.length() > 250) status = status.substring(0, 249) + "…";
        return new DocView(doc.id, doc.kind, nameA(doc), nameB(doc), nations, doc.text,
                doc.sigA == null ? new byte[0] : doc.sigA, doc.sigB == null ? new byte[0] : doc.sigB,
                doc.nameA, doc.nameB, editable, signA, signB, status);
    }

    private static String nameA(DiploData.Doc doc) {
        return doc.done && !doc.titleA.isEmpty() ? doc.titleA : nationName(doc.a);
    }

    private static String nameB(DiploData.Doc doc) {
        return doc.done && !doc.titleB.isEmpty() ? doc.titleB : nationName(doc.b);
    }

    // ---- joining an alliance ----

    private static boolean joining(DiploData.Doc doc) {
        return "UNION_JOIN".equals(doc.kind) && doc.b != null;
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

    /** The member country this player may still sign for (its mayor, or an adviser living in it), or null. */
    private static Countries.Country memberToSign(DiploData.Doc doc, UUID alliance, UUID player) {
        Countries.Country country = Countries.of(player).orElse(null);
        if (country == null || !alliance.equals(country.nation()) || doc.approvals.containsKey(country.id())) return null;
        return country.isLeader(player) || adviser(alliance, player) ? country : null;
    }

    /** A signature on a joining paper after the drafter's. */
    private static String cosign(ServerPlayer player, DiploData.Doc doc) {
        UUID me = player.getUUID(), alliance = allianceSide(doc), candidate = alliance.equals(doc.a) ? doc.b : doc.a;
        boolean asCandidate = candidate.equals(doc.b) && doc.sigB == null && speaksFor(candidate, me);
        Countries.Country member = memberToSign(doc, alliance, me);
        if (!asCandidate && member == null)
            return say(player, "§cЦей договір підписують держава, що вступає, і правителі держав альянсу, які ще не підписали.");
        byte[] ink = signature(me);
        if (ink == null) return say(player, "§cУ вас немає підпису: /t menu → «Підпис».");
        String problem = rules(doc, asCandidate ? candidate : alliance);
        if (problem != null) return say(player, "§c" + problem);
        String name = player.getGameProfile().getName();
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
            String waiting = missing.isEmpty() ? "держави " + nationName(candidate) : "держав альянсу: " + String.join(", ", missing);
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
        String problem = Treaties.check(doc.a, doc.b, doc.kind);
        if (problem == null) problem = Treaties.conclude(doc.a, doc.b, doc.kind, Kinds.title(doc.kind) + ": " + doc.text);
        if (problem != null) return say(player, "§c" + problem);
        doc.titleA = titleA;
        doc.titleB = titleB;
        doc.done = true;
        String news = "§a" + Kinds.title(doc.kind) + " (" + titleA + " і " + titleB + ") набув чинності.";
        for (UUID id : told) say(server.getPlayerList().getPlayer(id), news);
        return say(player, news);
    }

    /** Opens the paper on the player's screen (right click with it in hand). */
    public static void open(ServerPlayer player, UUID id) {
        DiploData data = data();
        DiploData.Doc doc = data == null ? null : data.docs.get(id);
        if (doc == null) {
            say(player, "§7Цей аркуш порожній: договору з таким номером немає.");
            return;
        }
        relabel(player, doc);
        if (!Net.reachable(player, Net.OpenDocument.TYPE)) {
            say(player, "§cЩоб читати договори, у грі потрібен мод «Дипломатія EmpireCraft» (empirecraft-diplomacy).");
            return;
        }
        PacketDistributor.sendToPlayer(player, new Net.OpenDocument(view(player, id)));
    }

    /** A change from the paper screen. Returns what the player was told ("" for a quiet save). */
    public static String act(ServerPlayer player, UUID id, int action, String arg, String text) {
        DiploData data = data();
        DiploData.Doc doc = data == null ? null : data.docs.get(id);
        if (doc == null) return say(player, "§cДоговору з таким номером немає.");
        if (!holds(player, id)) return say(player, "§cЩоб змінити чи підписати договір, тримайте аркуш при собі.");
        if (action != COPY && !holdsOriginal(player, id))
            return say(player, "§cЦе копія: змінити чи підписати можна лише оригінал.");
        String told = switch (action) {
            case SAVE -> edit(player, doc, text) ? "" : say(player, "§7Цей договір уже не можна змінити.");
            case KIND -> kind(player, doc, arg, text);
            case PARTY -> party(player, doc, arg, text);
            case SIGN -> "B".equals(arg) ? signB(player, doc) : signA(player, doc, text);
            case COPY -> {
                if (holdsOriginal(player, id)) edit(player, doc, text); // keep what was just typed
                yield copy(player, doc, number(arg));
            }
            default -> "";
        };
        data.setDirty();
        relabel(player, doc);
        if (action != SAVE && Net.reachable(player, Net.OpenDocument.TYPE))
            PacketDistributor.sendToPlayer(player, new Net.OpenDocument(view(player, id)));
        return told;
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

    private static String kind(ServerPlayer player, DiploData.Doc doc, String kind, String text) {
        if (!Kinds.ALL.contains(kind)) return "";
        boolean fresh = untouched(doc, text);
        if (!edit(player, doc, text)) return say(player, "§7Цей договір уже не можна змінити.");
        doc.kind = kind;
        if (fresh) doc.text = Kinds.template(kind, nationName(doc.a), nationName(doc.b));
        return "";
    }

    private static String party(ServerPlayer player, DiploData.Doc doc, String name, String text) {
        Optional<Treaties.Nation> other = Treaties.byName(name);
        if (other.isEmpty() || other.get().id().equals(doc.a)) return say(player, "§cТакої держави немає.");
        boolean fresh = untouched(doc, text);
        if (!edit(player, doc, text)) return say(player, "§7Цей договір уже не можна змінити.");
        doc.b = other.get().id();
        if (fresh) doc.text = Kinds.template(doc.kind, nationName(doc.a), other.get().name());
        return "";
    }

    private static String signA(ServerPlayer player, DiploData.Doc doc, String text) {
        UUID me = player.getUUID();
        if (!doc.done && doc.sigA != null && joining(doc)) return cosign(player, doc);
        if (doc.done || doc.sigA != null) return say(player, "§7Цей бік договору вже підписано.");
        if (!speaksFor(doc.a, me))
            return say(player, "§cЛівий підпис ставить глава або радник держави " + nationName(doc.a) + ". Ви не можете підписати за неї.");
        edit(player, doc, text);
        if (doc.kind.isEmpty()) return say(player, "§cОберіть вид договору.");
        if (doc.b == null) return say(player, "§cОберіть другу державу.");
        byte[] ink = signature(me);
        if (ink == null) return say(player, "§cУ вас немає підпису: /t menu → «Підпис».");
        String problem = rules(doc, doc.a);
        if (problem != null) return say(player, "§c" + problem);
        doc.sigA = ink;
        doc.signerA = me;
        doc.nameA = player.getGameProfile().getName();
        if (joining(doc) && allianceSide(doc).equals(doc.a))
            Countries.of(me).ifPresent(country -> doc.approvals.put(country.id(), country.name() + " (" + doc.nameA + ")"));
        if (joining(doc))
            return say(player, "§aВи підписали договір. Текст більше не змінюється. Передайте аркуш решті держав: "
                    + "підписати мають держава, що вступає, і всі держави альянсу.");
        return say(player, "§aВи підписали договір від імені держави " + nationName(doc.a)
                + ". Текст більше не змінюється. Передайте аркуш главі чи раднику держави " + nationName(doc.b) + ".");
    }

    private static String signB(ServerPlayer player, DiploData.Doc doc) {
        UUID me = player.getUUID();
        if (doc.done) return say(player, "§7Договір уже підписано обома сторонами.");
        if (doc.sigA == null) return say(player, "§cСпершу договір підписує держава, що його склала: " + nationName(doc.a) + ".");
        if (joining(doc)) return cosign(player, doc);
        if (!speaksFor(doc.b, me))
            return say(player, "§cПравий підпис ставить глава або радник держави " + nationName(doc.b) + ". Ви не можете підписати за неї.");
        byte[] ink = signature(me);
        if (ink == null) return say(player, "§cУ вас немає підпису: /t menu → «Підпис».");
        String problem = rules(doc, doc.b);
        if (problem != null) return say(player, "§c" + problem);
        doc.sigB = ink;
        doc.signerB = me;
        doc.nameB = player.getGameProfile().getName();
        String told = conclude(player, doc);
        if (!doc.done) {
            doc.sigB = null;
            doc.signerB = null;
            doc.nameB = "";
        }
        return told;
    }

    /** The treaty rules for one side at the moment it signs. */
    private static String rules(DiploData.Doc doc, UUID side) {
        String problem = Treaties.check(doc.a, doc.b, doc.kind);
        if (problem == null && !"PEACE".equals(doc.kind)) {
            String locked = Treaties.locked(side);
            if (locked != null) problem = "Держава " + nationName(side) + ": " + locked;
        }
        return problem;
    }

    static String say(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(text));
        return text;
    }
}
