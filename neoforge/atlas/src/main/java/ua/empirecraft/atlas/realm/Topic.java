package ua.empirecraft.atlas.realm;

/** What can be known about a country besides its name and its head. The order is part of the saved data: only append. */
public enum Topic {
    BORDERS("Кордони"), HOLDINGS("Володіння"), CULTURE("Культура"), RELIGION("Віра"), ALLIANCE("Альянс"), GOVERNMENT("Правління");

    public static final int ALL = (1 << values().length) - 1;
    public final String title;
    public final int bit;

    Topic(String title) {
        this.title = title;
        this.bit = 1 << ordinal();
    }

    public boolean in(int mask) {
        return (mask & bit) != 0;
    }

    /** "кордони, віра"; empty for nothing. */
    public static String list(int mask) {
        StringBuilder out = new StringBuilder();
        for (Topic topic : values()) if (topic.in(mask)) out.append(out.isEmpty() ? "" : ", ").append(topic.title.toLowerCase(java.util.Locale.ROOT));
        return out.toString();
    }
}
