package ua.empirecraft.diplomacy;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Stats;

/**
 * Papers for everyday life: decrees, summons, warrants, debts, weddings. A state form is written by the head of a
 * country or the deputy; a private one by anybody. The author picks what it is about, whom it concerns, rewrites the
 * text and signs on the left. A form of two people is in force when both have signed; every other one at once.
 *
 * <p>They bind by word: the game keeps them, shows them and tells whom they concern. One of them does more: the paper
 * about a title ({@link #APPOINTMENT}) gives the title when the head signs it.
 */
public enum Forms {
    DECREE("Указ", true, Who.NOBODY, "", "", "Про податки", "Про військо", "Про землі", "Про торгівлю", "Про свято", "Про помилування", "Про віру", "Про закони"),
    APPOINTMENT("Грамота про титул", true, Who.RESIDENT, "жалується:", "Титулований"),
    SUMMONS("Виклик", true, Who.ANYBODY, "викликається:", "Отримав", "До суду", "До глави держави", "На військовий збір", "На раду", "На поєдинок"),
    WARRANT("Розшук", true, Who.ANYBODY, "розшукується:", "", "Живим", "Живим або мертвим", "Лише знайти", "За вбивство", "За крадіжку", "За зраду", "За втечу"),
    VERDICT("Вирок суду", true, Who.ANYBODY, "підсудний:", "Засуджений", "Винен: штраф", "Винен: в'язниця", "Винен: вигнання", "Винен: страта", "Не винен"),
    ROAD_PASS("Подорожня", true, Who.ANYBODY, "подорожній:", "Подорожній", "Вільний прохід", "Для купця", "Для посла", "Для прочанина", "Для війська"),
    TRADE_LICENCE("Торговий патент", true, Who.ANYBODY, "торгує:", "Купець", "На всякий товар", "На зброю", "На їжу", "На худобу", "На тканини", "На метал"),
    ORDER("Військовий наказ", true, Who.ANYBODY, "виконує:", "Отримав", "Похід", "Оборона", "Розвідка", "Варта", "Відступ"),
    RECEIPT("Боргова розписка", false, Who.ANYBODY, "позикодавець:", "Позикодавець", "Гроші", "Товар", "Худоба", "Послуга"),
    HIRE("Угода про найм", false, Who.ANYBODY, "наймається:", "Найманий", "Воїн", "Охоронець", "Майстер", "Робітник", "Візник", "Розвідник"),
    MARRIAGE("Шлюбна грамота", false, Who.ANYBODY, "бере шлюб із:", "Подружжя"),
    OATH("Присяга", false, Who.ANYBODY, "присягає перед:", "Приймає", "На вірність державі", "На вірність панові", "Військова", "Побратимська", "Віри"),
    BILL_OF_SALE("Купча", false, Who.ANYBODY, "купує:", "Покупець", "Дім", "Земля", "Кінь", "Худоба", "Зброя", "Корабель", "Товар"),
    /** Written by the game itself when a treaty is broken, see {@link Breaking}. */
    BREAK("Розірвання договору", true, Who.NOBODY, "", "");

    enum Who { NOBODY, RESIDENT, ANYBODY }

    private static final int MAX_PEOPLE = 200, MAX_DRAFTS = 10;
    final String title, before, sideB;
    final boolean state;
    final Who who;
    final List<String> subjects;

    Forms(String title, boolean state, Who who, String before, String sideB, String... subjects) {
        this.title = title;
        this.state = state;
        this.who = who;
        this.before = before;
        this.sideB = sideB;
        this.subjects = List.of(subjects);
    }

    /** What a player can ask for in the menu; a broken treaty writes its paper itself. */
    public static List<Forms> offered(boolean rules) {
        List<Forms> out = new ArrayList<>();
        for (Forms form : values()) if (form != BREAK && form.state == rules) out.add(form);
        return out;
    }

    public String title() {
        return title;
    }

    /** Also the name of its item, its sheet and its emblem. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** What the button in the menu says about it. */
    public String about() {
        return switch (this) {
            case DECREE -> "Воля глави держави. Щойно підписано, про указ дізнаються всі жителі.";
            case APPOINTMENT -> "Дає жителеві титул без землі. Потрібні підпис і печатка глави.";
            case SUMMONS -> "Викликає людину до суду, на раду чи на збір.";
            case WARRANT -> "Афіша з портретом того, кого шукає держава.";
            case VERDICT -> "Рішення суду: винен чи ні, яка кара.";
            case ROAD_PASS -> "Просить пропускати подорожнього вашими землями.";
            case TRADE_LICENCE -> "Дозволяє купцеві торгувати у вашій державі.";
            case ORDER -> "Наказ воєначальникові: похід, оборона, варта.";
            case RECEIPT -> "Хто, кому й скільки винен. Підписують двоє.";
            case HIRE -> "Служба за плату: воїн, охоронець, майстер. Підписують двоє.";
            case MARRIAGE -> "Шлюб двох людей. Підписують двоє.";
            case OATH -> "Обітниця вірності. Підписують той, хто присягає, і той, хто приймає.";
            case BILL_OF_SALE -> "Продаж дому, коня, зброї. Підписують двоє.";
            case BREAK -> "Договору більше немає.";
        };
    }

    public static Forms of(String kind) {
        for (Forms form : values()) if (form.name().equals(kind)) return form;
        return null;
    }

    static Forms of(DiploData.Doc doc) {
        return of(doc.kind);
    }

    // ---- making one ----

    /** A blank form in the player's hands. Returns the message the player was told. */
    public static String give(ServerPlayer player, Forms form) {
        DiploData.Doc doc = draft(player, form);
        return doc == null ? "" : Papers.say(player, "§aВи отримали аркуш: " + form.title.toLowerCase(Locale.ROOT) + ". Візьміть його в руку й натисніть ПКМ.");
    }

    private static DiploData.Doc draft(ServerPlayer player, Forms form) {
        DiploData data = Papers.data();
        Countries.Country country = Countries.of(player.getUUID()).orElse(null);
        String refusal = data == null || form == BREAK ? "Такого аркуша не дають."
                : !form.state ? null
                : country == null || !Ranks.rules(country.id(), player.getUUID()) ? "Такий папір складає глава держави або довірена особа."
                : Stats.view(country.id()).bandit() ? "Банда державних паперів не пише." : null;
        if (refusal == null && data.docs.values().stream().filter(d -> form.name().equals(d.kind) && player.getUUID().equals(d.author) && d.sigA == null).count() >= MAX_DRAFTS)
            refusal = "У вас уже є " + MAX_DRAFTS + " непідписаних аркушів цього виду: допишіть їх.";
        if (refusal != null) {
            Papers.say(player, "§c" + refusal);
            return null;
        }
        DiploData.Doc doc = Deeds.start(player, form.name(), country == null ? null : country.id());
        if (!form.subjects.isEmpty()) doc.landName = form.subjects.get(0);
        doc.text = form.template(doc);
        Papers.give(player, doc);
        return doc;
    }

    /** The paper that gives a resident this title, opened at once. Null: made and opened; otherwise why not. */
    public static String appoint(ServerPlayer ruler, UUID who, String title) {
        Countries.Country country = Countries.of(ruler.getUUID()).orElse(null);
        if (Papers.data() == null || country == null) return "Ви не в державі.";
        if (!Ranks.rules(country.id(), ruler.getUUID())) return "Титули жалує глава держави.";
        String problem = Ranks.checkHonour(country.id(), who, title);
        if (problem != null) return problem;
        String name = title.trim().replaceAll("\\s+", " ");
        name = name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
        DiploData.Doc doc = null;
        for (DiploData.Doc old : Papers.data().docs.values()) // pressing the button twice opens the same draft
            if (APPOINTMENT.name().equals(old.kind) && old.sigA == null && who.equals(old.who) && name.equals(old.landName)
                    && ruler.getUUID().equals(old.author) && Papers.holdsOriginal(ruler, old.id)) doc = old;
        if (doc == null) {
            doc = draft(ruler, APPOINTMENT);
            if (doc == null) return "Аркуша не видано.";
            doc.who = who;
            doc.whoName = People.nick(who);
            doc.landName = name;
            doc.text = APPOINTMENT.template(doc);
        }
        Papers.say(ruler, country.isLeader(ruler.getUUID()) ? "§aГрамоту складено. Підпишіть її: печатка стане сама, якщо вона при вас."
                : "§aГрамоту складено. Віднесіть її главі держави: титул дає лише його підпис.");
        ruler.closeContainer();
        Papers.open(ruler, doc.id);
        return null;
    }

    // ---- words ----

    private String template(DiploData.Doc doc) {
        String country = Countries.byId(doc.a).map(Countries.Country::name).orElse(Kinds.BLANK), me = People.called(doc.author);
        String other = doc.who == null ? Kinds.BLANK : People.called(doc.who), about = doc.landName.toLowerCase(Locale.ROOT);
        return switch (this) {
            case DECREE -> "Я, " + Ranks.describe(doc.author) + ", " + me + ", наказую всім жителям держави " + country + ":\n1. " + Kinds.BLANK
                    + "\n2. " + Kinds.BLANK + "\nХто порушить цей указ, відповість перед судом.";
            case APPOINTMENT -> "Держава " + country + " жалує титул «" + (doc.landName.isEmpty() ? Kinds.BLANK : doc.landName) + "».\nЙого носить " + other
                    + ".\nНехай усі знають цю людину за її титулом і шанують її службу.";
            case SUMMONS -> other + " має з'явитися " + about + ".\nМісце: " + Kinds.BLANK + "\nЧас: " + Kinds.BLANK
                    + "\nХто не з'явиться без поважної причини, того приведе варта.";
            case WARRANT -> "Держава " + country + " розшукує цю людину.\nПровина: " + Kinds.BLANK + "\nНагорода: " + Kinds.BLANK
                    + "\nХто бачив, нехай сповістить варту.";
            case VERDICT -> "Суд держави " + country + " розглянув справу.\nОбвинувачення: " + Kinds.BLANK + "\nДокази: " + Kinds.BLANK
                    + "\nРішення: " + about + ".\nСтрок або сума: " + Kinds.BLANK;
            case ROAD_PASS -> "Варті, митникам і всім жителям держави " + country + ": пропускайте цю людину вільно й не чиніть їй зла.\nКуди: "
                    + Kinds.BLANK + "\nДіє до: " + Kinds.BLANK;
            case TRADE_LICENCE -> "Держава " + country + " дозволяє цій людині торгувати на своїх землях.\nДозвіл: " + about + ".\nМито: " + Kinds.BLANK
                    + "\nДіє до: " + Kinds.BLANK;
            case ORDER -> "Наказую: " + about + ".\nКуди: " + Kinds.BLANK + "\nСили: " + Kinds.BLANK + "\nКоли: " + Kinds.BLANK
                    + "\nНаказ виконати без зволікань.";
            case RECEIPT -> "Я, " + me + ", беру в борг.\nВ кого: " + other + "\nСкільки: " + Kinds.BLANK + "\nПовернути до: " + Kinds.BLANK
                    + "\nЯкщо не поверну вчасно: " + Kinds.BLANK;
            case HIRE -> "Наймач: " + me + "\nНайманий: " + other + "\nСлужба: " + about + "\nПлата: " + Kinds.BLANK + "\nСтрок: " + Kinds.BLANK
                    + "\nХто порушить угоду, платить " + Kinds.BLANK;
            case MARRIAGE -> me + " і " + other + " беруть шлюб зі своєї волі.\nОбіцяють бути разом у мирі й на війні, у статках і в голоді.\nСвідки: " + Kinds.BLANK;
            case OATH -> "Я, " + me + ", присягаю: " + Kinds.BLANK + "\nСвідчу своїм ім'ям і честю.\nЯкщо зламаю присягу, нехай кожен зве мене зрадником.";
            case BILL_OF_SALE -> "Продавець: " + me + "\nПокупець: " + other + "\nЩо продано: " + about + ", " + Kinds.BLANK + "\nЦіна: " + Kinds.BLANK
                    + "\nВід сьогодні річ належить покупцеві.";
            case BREAK -> "";
        };
    }

    private String above(DiploData.Doc doc, String country) {
        if (state) return (this == VERDICT ? "суд держави " : "від держави ") + country;
        return switch (this) {
            case RECEIPT -> "боржник: ";
            case HIRE -> "наймач: ";
            case OATH -> "присягає: ";
            case BILL_OF_SALE -> "продає: ";
            default -> "";
        } + People.called(doc.author);
    }

    private String sideA() {
        return switch (this) {
            case RECEIPT -> "Боржник";
            case HIRE -> "Наймач";
            case OATH -> "Присягає";
            case BILL_OF_SALE -> "Продавець";
            case MARRIAGE -> "Подружжя";
            default -> "Глава держави";
        };
    }

    /** Both people have to sign before the paper is in force. */
    private boolean two() {
        return !state;
    }

    // ---- people ----

    /** Whom the paper may be about: people in the game first, then the country's own residents. */
    private List<UUID> people(DiploData.Doc doc) {
        if (who == Who.NOBODY) return List.of();
        Countries.Country country = Countries.byId(doc.a).orElse(null);
        Set<UUID> out = new LinkedHashSet<>();
        if (who == Who.ANYBODY)
            for (ServerPlayer online : ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayers()) out.add(online.getUUID());
        if (country != null) for (UUID one : country.residents()) if (this != APPOINTMENT || !country.isLeader(one)) out.add(one);
        if (doc.who != null) out.add(doc.who);
        if (this != APPOINTMENT) out.remove(doc.author);
        return out.stream().limit(MAX_PEOPLE).toList();
    }

    // ---- the paper on the screen ----

    static DocView view(ServerPlayer player, DiploData.Doc doc) {
        Forms form = of(doc);
        UUID me = player.getUUID();
        boolean original = Papers.holdsOriginal(player, doc.id), rules = doc.a != null && Ranks.rules(doc.a, me);
        boolean copy = original || Papers.holds(player, doc.id) || Deeds.mayRead(player, doc);
        boolean editable = original && !doc.done && doc.sigA == null && (me.equals(doc.author) || form.state && rules);
        boolean stamp = original && Deeds.mayStamp(player, doc);
        boolean head = doc.a != null && Papers.leads(doc.a, me);
        String country = !doc.titleA.isEmpty() ? doc.titleA : doc.a == null ? "" : Countries.byId(doc.a).map(Countries.Country::name).orElse("(держави вже немає)");
        boolean signA = editable && (form != APPOINTMENT || head);
        boolean signB = original && doc.sigA != null && doc.sigB == null && !form.sideB.isEmpty() && me.equals(doc.who);
        String status = form == BREAK ? "Договору більше немає."
                : doc.done ? form == APPOINTMENT ? "Грамота чинна: " + doc.whoName + ", " + doc.landName + "." : "Підписано."
                : doc.sigA != null ? "Чекає на підпис: " + doc.whoName + ". Передайте аркуш у руки."
                : editable ? form == APPOINTMENT && !head ? "Титул дає лише підпис глави держави: віднесіть грамоту главі." : hint(form) : "Чернетка.";
        if (!original && doc.done) status = "Копія. " + status;
        String kind = form == APPOINTMENT && !doc.landName.isEmpty() ? "титул «" + doc.landName + "»" : doc.landName;
        String sideA = doc.snapshot.isEmpty() ? form.sideA() : doc.snapshot;
        return new DocView(doc.id, form.state ? "charter" : "petition", form.title.toUpperCase(Locale.ROOT), kind,
                editable && form != APPOINTMENT ? form.subjects : List.of(), form.above(doc, country), form.before, doc.whoName,
                editable ? form.people(doc).stream().map(People::nick).toList() : List.of(), doc.text, Papers.ink(doc.sigA), Papers.ink(doc.sigB),
                sideA, form.sideB, doc.nameA, doc.nameB, editable, signA, signB, stamp, copy, Papers.hasSignature(me), Papers.shorten(status),
                Papers.marks(doc), stamp ? Seals.sign(player) : new byte[0], List.of(), doc.who == null ? Deeds.NOBODY : doc.who, doc.whoName,
                form == WARRANT ? doc.skin : "", form == WARRANT ? doc.skinSignature : "", form.id());
    }

    private static String hint(Forms form) {
        String choose = form.subjects.isEmpty() ? "" : "Оберіть стрілками, про що папір";
        String whom = form.who == Who.NOBODY ? "" : choose.isEmpty() ? "Оберіть людину" : " і про кого";
        return (choose + whom + (choose.isEmpty() && whom.isEmpty() ? "Впишіть" : ", впишіть") + " решту й підпишіть зліва.");
    }

    static void label(net.minecraft.world.item.ItemStack stack, DiploData.Doc doc, List<Component> lines) {
        Forms form = of(doc);
        if (!doc.landName.isEmpty()) lines.add(Papers.line(form == APPOINTMENT ? "Титул: " + doc.landName : doc.landName, ChatFormatting.GRAY));
        if (!doc.whoName.isEmpty()) lines.add(Papers.line(doc.whoName, ChatFormatting.GRAY));
        lines.add(Papers.line(doc.done ? "Підписано" : doc.sigA != null ? "Чекає на другий підпис" : "Чернетка", doc.done ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
    }

    // ---- changes ----

    static boolean mayEdit(ServerPlayer player, DiploData.Doc doc) {
        return player.getUUID().equals(doc.author) || of(doc).state && doc.a != null && Ranks.rules(doc.a, player.getUUID());
    }

    static String act(ServerPlayer player, DiploData.Doc doc, int action, String arg, String text, byte[] ink) {
        Forms form = of(doc);
        switch (action) {
            case Papers.SAVE -> Deeds.edit(player, doc, text);
            case Papers.KIND, Papers.PARTY -> {
                boolean fresh = doc.text.equals(form.template(doc)) || doc.text.isBlank();
                boolean typed = !Papers.clean(text).equals(doc.text) && !Papers.clean(text).isBlank();
                if (!Deeds.edit(player, doc, text)) return Papers.say(player, "§7Цей документ уже не можна змінити.");
                if (action == Papers.KIND && form.subjects.contains(arg)) doc.landName = arg;
                if (action == Papers.PARTY) form.people(doc).stream().filter(p -> People.nick(p).equals(arg)).findFirst().ifPresent(p -> {
                    doc.who = p;
                    doc.whoName = arg;
                    doc.skin = doc.skinSignature = "";
                    if (form == WARRANT) Deeds.looks(doc);
                });
                if (fresh && !typed) doc.text = form.template(doc); // nothing was written yet: the words follow the choice
            }
            case Papers.SIGN -> {
                return form.sign(player, doc, "B".equals(arg), text, ink);
            }
            default -> { }
        }
        return "";
    }

    private String sign(ServerPlayer player, DiploData.Doc doc, boolean right, String text, byte[] ink) {
        UUID me = player.getUUID();
        String name = People.signs(player);
        if ((right ? doc.sigB : doc.sigA) != null) return Papers.say(player, "§7Тут уже є підпис.");
        if (right) {
            if (doc.sigA == null) return Papers.say(player, "§cСпершу підписує той, хто склав аркуш.");
            if (sideB.isEmpty() || !me.equals(doc.who)) return Papers.say(player, "§cСправа підписує лише " + (doc.whoName.isEmpty() ? "той, кого названо" : doc.whoName) + ".");
            Deeds.put(doc, true, ink, me, name);
            if (!doc.done) finish(doc);
            return Papers.say(player, "§aВи підписали: " + title.toLowerCase(Locale.ROOT) + ".");
        }
        if (this == BREAK || !mayEdit(player, doc)) return Papers.say(player, "§cЗліва підписує той, хто склав аркуш.");
        Countries.Country country = doc.a == null ? null : Countries.byId(doc.a).orElse(null);
        if (state && (country == null || !Ranks.rules(doc.a, me))) return Papers.say(player, "§cТакий папір підписує глава держави або довірена особа.");
        if (who != Who.NOBODY && doc.who == null) return Papers.say(player, "§cОберіть стрілками, про кого цей папір.");
        Deeds.edit(player, doc, text);
        if (state) {
            boolean head = country.isLeader(me);
            if (this == APPOINTMENT) {
                if (!head) return Papers.say(player, "§cТитул дає лише підпис глави держави. Віднесіть йому грамоту.");
                String problem = Ranks.checkHonour(doc.a, doc.who, doc.landName);
                if (problem != null) return Papers.say(player, "§c" + problem);
            }
            if (!Seals.stamped(doc, doc.a)) { // the seal in the ruler's pocket presses itself
                DiploData.Stamp seal = Seals.own(player, doc.a, 125, 262);
                if (seal != null) {
                    doc.stamps.add(seal);
                    Sounds.stamp(player);
                } else if (this == APPOINTMENT)
                    return Papers.say(player, Seals.has(doc.a) ? "§cГрамоту про титул скріплює печатка держави: візьміть її з собою й підпишіть ще раз."
                            : "§cСпершу виріжте печатку держави: /t menu → «Налаштування держави» → «Печатка держави».");
            }
            doc.titleA = country.name();
            doc.snapshot = head ? "Глава держави" : Ranks.name(doc.a, Ranks.Title.DEPUTY);
            if (this == APPOINTMENT) {
                String problem = Ranks.honour(doc.a, doc.who, doc.landName);
                if (problem != null) return Papers.say(player, "§c" + problem);
            }
        }
        Deeds.put(doc, false, ink, me, name);
        if (two()) return Papers.say(player, "§aВи підписали аркуш. Передайте його: справа має підписати " + doc.whoName + ".");
        finish(doc);
        return Papers.say(player, "§aПідписано: " + title.toLowerCase(Locale.ROOT) + "."
                + (this == APPOINTMENT ? " " + doc.whoName + " тепер " + Ranks.describe(doc.who) + "." : ""));
    }

    /** In force: into the archives, and a word to those it concerns. */
    private void finish(DiploData.Doc doc) {
        doc.done = true;
        Countries.Country country = doc.a == null ? null : Countries.byId(doc.a).orElse(null);
        if (state && country != null) doc.archives.add(country.id());
        if (country == null) return;
        String news = switch (this) {
            case DECREE -> "§6Указ держави " + country.name() + ": " + doc.landName.toLowerCase(Locale.ROOT) + ". Текст у глави держави й в архіві.";
            case WARRANT -> "§cУ розшуку: " + doc.whoName + ". " + doc.landName + ".";
            default -> "";
        };
        var players = ServerLifecycleHooks.getCurrentServer().getPlayerList();
        if (!news.isEmpty()) for (UUID one : country.residents()) {
            ServerPlayer online = players.getPlayer(one);
            if (online != null) Papers.say(online, news);
        }
        ServerPlayer whom = doc.who == null ? null : players.getPlayer(doc.who);
        if (whom == null) return;
        switch (this) {
            case APPOINTMENT -> Papers.say(whom, "§aВам пожалували титул. Тепер ви " + Ranks.describe(doc.who) + ".");
            case SUMMONS -> Papers.say(whom, "§6Держава " + country.name() + " викликає вас " + doc.landName.toLowerCase(Locale.ROOT) + ". Виклик вам передадуть.");
            default -> { }
        }
    }
}
