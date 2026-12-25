package ua.empirecraft.registry.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.util.List;

/**
 * {@code config/empirecraft-registry.json}. Every number the rules use lives here; missing keys keep the default,
 * so an old file keeps working after an update.
 */
public final class Settings {
    public String _comment = "Налаштування реєстру будівель EmpireCraft. Зміни застосовує /emc buildings admin reload.";

    /** Скільки заявок «на розгляді» може мати один гравець одночасно. */
    public int maxOpenPerPlayer = 3;
    /** Пауза між двома заявками одного гравця, секунд. */
    public int submitCooldownSeconds = 30;
    /** Дві заявки на будівлі ближче цього (блоків) вважаються дублікатом. */
    public int duplicateRadiusBuilding = 6;
    /** Два поселення ближче цього (блоків) вважаються дублікатом. */
    public int duplicateRadiusSettlement = 64;
    public int nameMin = 3;
    public int nameMax = 32;
    /** Мінімальна довжина причини відмови. */
    public int reasonMin = 3;
    /** Ключ каналу в config/empirecraft-feudal-discord.json (channels). Порожній ID каналу там — сповіщення не йдуть. */
    public String discordChannel = "BUILDINGS";
    /** Рівень прав оператора для панелі адміністратора, якщо немає окремого права empirecraft_registry.admin. */
    public int adminPermissionLevel = 2;
    /** Поселення може реєструвати лише голова країни (мер). false — будь-який житель. */
    public boolean onlyLeaderRegistersSettlements = false;

    /** Реєструвати можуть глава, його довірена особа, власник землі або той, кому дали дозвіл. false: будь-який житель. */
    public boolean landRights = true;

    /** Країна розбійницька, якщо назва має вигляд «<слово>_Назва» або «Назва_<слово>». */
    public List<String> banditWords = List.of("Розбійники", "Rozbiynyky", "Разбойники");

    /** Changing the country's culture or religion after the first (free) choice, in the recruits' currency (gold coins). The form of government is always free. */
    public int stateChangeCost = 10;

    public int citiesPerCountry = 3;
    public int fortressesPerCity = 3;
    public int villagesPerFortress = 3;
    /** Села без фортеці, прямо під першим містом. */
    public int villagesUnderFirstCity = 6;
    public int lairsPerCountry = 1;
    /** Resource buildings (sawmill, farm, mine, quarry, pier, clay pit) per village, each type once; 0 = no cap. */
    public int maxResourceBuildingsPerVillage = 3;
    /** Settlement type → building that must be accepted there before any other building (city: town hall). */
    public java.util.Map<String, String> firstBuilding = new java.util.LinkedHashMap<>(java.util.Map.of("city", "town_hall"));

    /** Buildings of villages and fortresses need a town hall in the city they belong to (Settings.firstBuilding has the same for the city itself). */
    public boolean countrysideNeedsTownHall = true;

    // ---- Growth of countries (stage 3): what accepted buildings give to the town stats ----
    /** Village development needed for levels 2, 3, 4, 5. */
    public double[] villageLevels = {3, 6, 9, 12};
    /** Militia comes only from villages of this level and above; base militia of such a village. */
    public int militiaMinLevel = 3;
    public double villageMilitiaBase = 2;
    /** People a level-1 village gives every cycle («4 людини раз на 3 дні»), +25% per level above 1. */
    public double villageManpowerPerCycle = 4;
    public double villageManpowerCycleDays = 3;
    public double villageManpowerPerLevel = 0.25;

    /** Шпиталь лікує поранених рекрутів держави й союзників: радіус у блоках (0 = не лікує), скільки здоров'я і раз на скільки секунд. */
    public int hospitalRadius = 16;
    public double hospitalHealth = 1;
    public int hospitalSeconds = 10;

    /** Карта світу: за скільки чанків від кордону гравець помічає державу і скільки чанків її землі навколо себе бачить. */
    public int mapNoticeChunks = 1;
    public int mapSeenChunks = 3;
    /** Скільки діб лист до іншої держави чекає на відповідь. */
    public int letterDays = 7;
    /** За скільки справжніх хвилин шпигун («Таємна канцелярія») дізнається все про державу. */
    public int spyMinutes = 180;

    /** Відстані з правил сервера. За замовчуванням лише попередження для адміністратора, не заборона. */
    public boolean enforceDistances = false;
    public int cityMinDistance = 1000;
    public int fortressFromCityMin = 200;
    public int fortressFromCityMax = 600;
    public int villageFromParentMin = 100;
    public int villageFromParentMax = 300;
    public int villageMinDistance = 150;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static Settings parse(String text) {
        Settings settings = GSON.fromJson(text, Settings.class);
        if (settings == null) return new Settings();
        if (settings.villageLevels == null) settings.villageLevels = new Settings().villageLevels;
        if (settings.firstBuilding == null) settings.firstBuilding = new java.util.LinkedHashMap<>();
        return settings;
    }

    public String write() {
        return GSON.toJson(this);
    }
}
