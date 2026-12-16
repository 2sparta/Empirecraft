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

    /** Країна розбійницька, якщо назва має вигляд «<слово>_Назва» або «Назва_<слово>». */
    public List<String> banditWords = List.of("Розбійники", "Rozbiynyky", "Разбойники");

    public int citiesPerCountry = 3;
    public int fortressesPerCity = 3;
    public int villagesPerFortress = 3;
    /** Села без фортеці, прямо під першим містом. */
    public int villagesUnderFirstCity = 6;
    public int lairsPerCountry = 1;
    /** Resource buildings (sawmill, farm, mine, quarry, pier, clay pit) per village, each type once; 0 = no cap. */
    public int maxResourceBuildingsPerVillage = 3;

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
        return settings == null ? new Settings() : settings;
    }

    public String write() {
        return GSON.toJson(this);
    }
}
