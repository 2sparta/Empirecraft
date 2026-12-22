package ua.empirecraft.menuart;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Native inventory icons, registered identically on client and server. On the client EmpireCraft's menus get a parchment sheet. */
@Mod(MenuArt.ID)
public final class MenuArt {
    public static final String ID = "empirecraft_menu_art";
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final Map<String, DeferredItem<Item>> ICONS = new LinkedHashMap<>();

    static {
        for (String name : IconCatalog.NAMES) {
            ICONS.put(name, ITEMS.registerSimpleItem(name, new Item.Properties().stacksTo(1)));
        }
        // "building/town_hall", "recruit/bowman", "settlement/city", "state/culture_rus"
        for (String name : EmblemCatalog.NAMES) {
            ICONS.put(name, ITEMS.registerSimpleItem(name, new Item.Properties().stacksTo(1)));
        }
    }

    public MenuArt(IEventBus modBus) {
        ITEMS.register(modBus);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) MenuParchment.register();
    }
}
