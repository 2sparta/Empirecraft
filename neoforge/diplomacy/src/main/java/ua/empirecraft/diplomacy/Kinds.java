package ua.empirecraft.diplomacy;

import java.util.List;

/** Treaty kinds a paper can carry («Вільний договір» binds only by word), with their titles and the starting text the drafter may rewrite. */
public final class Kinds {
    public static final List<String> ALL = List.of("NONAGGRESSION", "TRADE", "PASSAGE", "PEACE",
            "UNION_FOUND", "UNION_JOIN", "FREE");
    /** The only treaty of a bandit country: two bands become one clan. Ordinary countries never see it. */
    public static final String CLAN = "CLAN";
    public static final String BLANK = "______";

    private Kinds() {}

    public static String title(String kind) {
        return switch (kind == null ? "" : kind) {
            case "ALLIANCE" -> "Союзний договір";
            case "NONAGGRESSION" -> "Пакт про ненапад";
            case "TRADE" -> "Торгова угода";
            case "PASSAGE" -> "Договір про право проходу";
            case "PEACE" -> "Мирний договір";
            case "UNION_FOUND" -> "Договір про альянс";
            case "UNION_JOIN" -> "Договір про вступ до альянсу";
            case CLAN -> "Союз банд";
            case "FREE" -> "Вільний договір";
            case "PETITION" -> "Чолобитна";
            case "CHARTER" -> "Жалувана грамота";
            case "PASSPORT" -> "Паспорт";
            case "LETTER" -> "Грамота";
            default -> Forms.of(kind) == null ? "Договір" : Forms.of(kind).title;
        };
    }

    /** The treaty kind a paper button names: its id or its title. */
    public static String byTitle(String text) {
        if (ALL.contains(text) || CLAN.equals(text)) return text;
        if (title(CLAN).equals(text)) return CLAN;
        for (String kind : ALL) if (title(kind).equals(text)) return kind;
        return "";
    }

    public static String template(String kind, String a, String b) {
        String x = a == null || a.isBlank() ? BLANK : a, y = b == null || b.isBlank() ? BLANK : b;
        return switch (kind == null ? "" : kind) {
            case "ALLIANCE" -> "Держава " + x + " та держава " + y + " укладають союз.\n"
                    + "Сторони захищають одна одну від ворогів, не воюють між собою і разом стають до війни, "
                    + "коли на одну з них нападуть.\nДоговір діє, доки одна зі сторін не розірве його.";
            case "NONAGGRESSION" -> "Держава " + x + " та держава " + y + " зобов'язуються не нападати одна на одну.\n"
                    + "Сторони не облягають міст, не грабують сіл і не займають земель другої сторони. "
                    + "Суперечки вирішують переговорами.";
            case "TRADE" -> "Держава " + x + " та держава " + y + " відкривають свої ринки одна для одної.\n"
                    + "Купці обох сторін торгують вільно й безпечно, а сторони не чинять перешкод торгівлі.";
            case "PASSAGE" -> "Держава " + x + " та держава " + y + " дозволяють загонам і купцям другої сторони "
                    + "мирно проходити своїми землями.\nПрохід не дає права грабувати, будувати чи займати землю.";
            case "PEACE" -> "Держава " + x + " та держава " + y + " припиняють війну.\n"
                    + "Сторони відводять війська, звільняють полонених і не відновлюють бойових дій.";
            case "UNION_FOUND" -> "Держава " + x + " та держава " + y + " засновують альянс.\n"
                    + "Держави альянсу не воюють між собою й разом стають до війни. "
                    + "Нова держава вступає лише договором, який підписують усі держави альянсу.";
            case "UNION_JOIN" -> "Договір про вступ до альянсу між " + x + " та " + y + ".\n"
                    + "Держава, що вступає, приймає війни й обов'язки альянсу. Договір набирає чинності, "
                    + "коли його підпишуть вона та всі держави альянсу.";
            case CLAN -> "Банда " + x + " та банда " + y + " стають одним кланом.\n"
                    + "Банди клану не воюють між собою, стоять одна за одну й не видають чужих лігв.\n"
                    + "Нову банду беруть лише тоді, коли згодні всі отамани.";
            case "FREE" -> "";
            default -> "Оберіть вид договору й другу сторону, а тоді впишіть умови.";
        };
    }
}
