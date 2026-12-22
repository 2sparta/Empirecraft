package ua.empirecraft.townyforge.api;

import java.util.List;
import java.util.UUID;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;

/**
 * What the head of a country chose about it: culture (the look of its recruits), religion and form of government
 * (words only, for roleplay). Every field is empty until chosen. The ids are stored in the world: never rename them.
 */
public final class States {
    private States() {}

    public enum Field {
        CULTURE("Культура", Lists.CULTURES), RELIGION("Віра", Lists.RELIGIONS), GOVERNMENT("Тип правління", Lists.GOVERNMENTS);

        public final String title;
        public final List<Option> options;

        Field(String title, List<Option> options) {
            this.title = title;
            this.options = options;
        }

        public Option option(String id) {
            for (Option option : options) if (option.id.equals(id)) return option;
            return null;
        }
    }

    /** Kept apart from the enum: its constants cannot use static fields of their own type. */
    private static final class Lists {
        static final List<Option> CULTURES = List.of(
                new Option("rus", "Руська", "Вишиті сорочки, свити, хутряні шапки, кольчуги й шоломи."),
                new Option("western", "Західна лицарська", "Гербові накидки, стьобані куртки, кольчужні капюшони."),
                new Option("northern", "Північна", "Довгі бороди, хутряні плащі, обмотки, темні кольчуги."),
                new Option("steppe", "Степова", "Халати навскіс, пояси-кушаки, хутряні шапки, пластинчаті обладунки."),
                new Option("eastern", "Східна", "Тюрбани, довгі шати, золота облямівка, лускаті обладунки."),
                new Option("african", "Африканська", "Яскраві ткані шати, намисто з бурштину й мушель, шкіряні щити, легкі обладунки."),
                new Option("chinese", "Китайська", "Шовкові ханьфу, сувої на поясі, пластинчаті лати й шоломи з китицями."),
                new Option("japanese", "Японська", "Кімоно й хакама, солом'яні капелюхи, лаковані обладунки зі шнурами."),
                new Option("byzantine", "Ромейська", "Туніки з візерунком, пурпурові плащі, луската броня й високі шоломи."));
        static final List<Option> RELIGIONS = List.of(
                new Option("orthodox", "Православ'я", "Християнство східного обряду."),
                new Option("catholic", "Католицтво", "Християнство західного обряду."),
                new Option("islam", "Іслам", "Віра пророка Мухаммада."),
                new Option("pagan", "Давні боги", "Віра предків: капища, волхви й жерці."),
                new Option("judaism", "Юдаїзм", "Віра Завіту: синагога, рабини й книга Тори."),
                new Option("buddhism", "Буддизм", "Шлях Будди: монастирі, ченці й спокій духу."),
                new Option("tengri", "Тенгріанство", "Віра у Вічне Синє Небо: шамани й священні гори."),
                new Option("confucian", "Конфуціанство", "Вчення про лад, шану до предків і обов'язок правителя."));
        static final List<Option> GOVERNMENTS = List.of(
                new Option("monarchy", "Монархія", "Править один володар, влада переходить спадкоємцю."),
                new Option("estates", "Станова монархія", "Володар править разом зі знаттю та її радою."),
                new Option("republic", "Республіка", "Правителя обирають громадяни."),
                new Option("oligarchy", "Олігархія", "Править кілька найзаможніших родів."),
                new Option("theocracy", "Теократія", "Править духовенство."),
                new Option("military", "Військова держава", "Править воєначальник зі своєю дружиною."),
                new Option("empire", "Імперія", "Один імператор над багатьма землями й народами."),
                new Option("khanate", "Ханство", "Править хан, його слово схвалює курултай."),
                new Option("merchant", "Торгова республіка", "Править рада купців: золото важить більше за рід."),
                new Option("cossack", "Козацька республіка", "Гетьмана й старшину обирає рада війська."));
    }

    /** One thing to choose. */
    public record Option(String id, String title, String about) {}

    public record State(String culture, String religion, String government) {
        public String get(Field field) {
            return switch (field) {
                case CULTURE -> culture;
                case RELIGION -> religion;
                case GOVERNMENT -> government;
            };
        }

        /** Everything is chosen. */
        public boolean complete() {
            for (Field field : Field.values()) if (field.option(get(field)) == null) return false;
            return true;
        }

        /** "Руська", or "не обрано". */
        public String title(Field field) {
            Option option = field.option(get(field));
            return option == null ? "не обрано" : option.title;
        }
    }

    private static final State NONE = new State("", "", "");

    public static State of(UUID country) {
        TownStore store = TownyForge.store();
        TownStore.Town town = store == null || country == null ? null : store.towns.get(country);
        return town == null ? NONE : new State(town.culture, town.religion, town.government);
    }

    /** Stores a choice; empty clears it. False when there is no such country or option. */
    public static boolean set(UUID country, Field field, String id) {
        TownStore store = TownyForge.store();
        TownStore.Town town = store == null || country == null ? null : store.towns.get(country);
        if (town == null || !id.isEmpty() && field.option(id) == null) return false;
        switch (field) {
            case CULTURE -> town.culture = id;
            case RELIGION -> town.religion = id;
            case GOVERNMENT -> town.government = id;
        }
        store.setDirty();
        return true;
    }
}
