/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.registries.Registries
 *  net.minecraft.network.chat.Component
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.world.inventory.MenuType
 *  net.minecraft.world.item.CreativeModeTab
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.Item$Properties
 *  net.minecraft.world.item.Item$TooltipContext
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.item.TooltipFlag
 *  net.minecraft.world.level.ItemLike
 *  net.neoforged.bus.api.IEventBus
 *  net.neoforged.fml.common.Mod
 *  net.neoforged.neoforge.common.extensions.IMenuTypeExtension
 *  net.neoforged.neoforge.registries.DeferredHolder
 *  net.neoforged.neoforge.registries.DeferredItem
 *  net.neoforged.neoforge.registries.DeferredRegister
 *  net.neoforged.neoforge.registries.DeferredRegister$Items
 */
package ua.empirecraft.weavers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import ua.empirecraft.weavers.DyemakingMenu;
import ua.empirecraft.weavers.Palette;

@Mod(value="empirecraft_weavers")
public final class WeaversTemplates {
    public static final String MOD = "empirecraft_weavers";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems((String)"empirecraft_weavers");
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create((ResourceKey)Registries.MENU, (String)"empirecraft_weavers");
    private static final Map<String, DeferredItem<Item>> TEMPLATES = new LinkedHashMap<String, DeferredItem<Item>>();
    public static final DeferredHolder<MenuType<?>, MenuType<DyemakingMenu>> DYEMAKING = MENUS.register("dyemaking", () -> IMenuTypeExtension.create(DyemakingMenu::fromNetwork));
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create((ResourceKey)Registries.CREATIVE_MODE_TAB, (String)"empirecraft_weavers");
    private static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("templates", () -> CreativeModeTab.builder().title((Component)Component.translatable((String)"itemGroup.empirecraft_weavers.templates")).icon(() -> WeaversTemplates.template(Palette.ENTRIES.get(10))).displayItems((itemDisplayParameters, output) -> {
        for (Palette palette : Palette.ENTRIES) {
            output.accept(WeaversTemplates.template(palette));
        }
    }).build());

    public WeaversTemplates(IEventBus iEventBus) {
        for (Palette palette : Palette.ENTRIES) {
            TEMPLATES.put(palette.id(), (DeferredItem)ITEMS.register(palette.templateId(), () -> new TemplateItem(palette)));
        }
        ITEMS.register(iEventBus);
        TABS.register(iEventBus);
        MENUS.register(iEventBus);
    }

    public static Item itemFor(Palette palette) {
        return (Item)TEMPLATES.get(palette.id()).get();
    }

    public static Palette entryOf(ItemStack itemStack) {
        if (itemStack.isEmpty()) {
            return null;
        }
        for (Map.Entry<String, DeferredItem<Item>> entry : TEMPLATES.entrySet()) {
            if (!itemStack.is((Item)entry.getValue().get())) continue;
            return Palette.byId(entry.getKey());
        }
        return null;
    }

    public static ItemStack template(Palette palette) {
        return new ItemStack((ItemLike)TEMPLATES.get(palette.id()).get());
    }

    private static final class TemplateItem
    extends Item {
        private final Palette entry;

        private TemplateItem(Palette palette) {
            super(new Item.Properties());
            this.entry = palette;
        }

        public void appendHoverText(ItemStack itemStack, Item.TooltipContext tooltipContext, List<Component> list, TooltipFlag tooltipFlag) {
            if (this.entry.patterned()) {
                list.add((Component)Component.translatable((String)"empirecraft_weavers.pattern_pigments", (Object[])new Object[]{Component.translatable((String)("item.minecraft." + this.entry.pigment() + "_dye")), Component.translatable((String)("item.minecraft." + this.entry.secondPigment() + "_dye"))}));
            } else {
                list.add((Component)Component.translatable((String)"empirecraft_weavers.solid_pigments", (Object[])new Object[]{Component.translatable((String)("item.minecraft." + this.entry.pigment() + "_dye"))}));
            }
            list.add((Component)Component.translatable((String)"empirecraft_weavers.template_slot"));
        }
    }
}

