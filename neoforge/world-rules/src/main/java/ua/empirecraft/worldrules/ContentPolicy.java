package ua.empirecraft.worldrules;

/**
 * The pack bans enchantments and potion crafting: enchanting tables, brewing stands and
 * {@code /enchant} are closed, and Create's doors are not buildable.
 */
public final class ContentPolicy {
    public static boolean createDoor(String id) {
        return id != null && id.startsWith("create:") && (id.endsWith("_door") || id.endsWith("_trapdoor"));
    }

    public static boolean closedStation(String id) {
        return "minecraft:enchanting_table".equals(id) || "minecraft:brewing_stand".equals(id);
    }

    private ContentPolicy() {}
}
