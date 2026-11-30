package ua.empirecraft.weavers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.network.NetworkEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import xox.labvorty.weaversparadise.init.WeaversParadiseItems;
import static xox.labvorty.weaversparadise.gui.menu.DyemakingMenu.BOTTLE;
import static xox.labvorty.weaversparadise.gui.menu.DyemakingMenu.FIRST_PIGMENT;
import static xox.labvorty.weaversparadise.gui.menu.DyemakingMenu.LAST_PIGMENT;
import static xox.labvorty.weaversparadise.gui.menu.DyemakingMenu.TEMPLATE;

public final class MedievalDyes {
    public static final String MOD = "weaversparadise";
    public static final String STATION = MOD + ".medieval.station";
    public static final TagKey<Item> BOTTLES = ItemTags.create(resource("dyemaking_bottles"));
    public static final List<PaletteEntry> PALETTE = GeneratedPalette.ENTRIES;
    private static final Map<String, RegistryObject<Item>> TEMPLATES = new LinkedHashMap<>();

    public record PaletteEntry(String id, int base, int accent, String pigment, String secondPigment, boolean pattern) {
        public String templateId() { return "dye_template_" + id; }
        public String translation() { return MOD + ".dye_text." + id; }
        public Item pigmentItem() { return vanilla(pigment + "_dye"); }
        public Item accentItem() { return vanilla(secondPigment + "_dye"); }
        public Item pigmentForSlot(int slot) {
            return pattern && slot > LAST_PIGMENT - 3 ? accentItem() : pigmentItem();
        }
    }

    public static void register(DeferredRegister<Item> items) {
        for (PaletteEntry entry : PALETTE) {
            TEMPLATES.put(entry.id(), items.register(entry.templateId(), () -> new DyeTemplateItem(entry)));
        }
    }

    public static void fillCreativeTab(CreativeModeTab.Output output) {
        for (PaletteEntry entry : PALETTE) {
            output.m_246342_(template(entry));
            output.m_246342_(bottled(entry));
        }
    }

    public static boolean mayInsert(int slot, ItemStack stack, ItemStack template) {
        if (slot == BOTTLE) return isBottle(stack);
        if (slot == TEMPLATE) return findTemplate(stack) != null;
        if (slot < FIRST_PIGMENT || slot > LAST_PIGMENT) return false;

        PaletteEntry entry = findTemplate(template);
        if (entry != null) return stack.m_150930_(entry.pigmentForSlot(slot));
        return PALETTE.stream().anyMatch(dye -> stack.m_150930_(dye.pigmentItem())
                || (dye.pattern() && stack.m_150930_(dye.accentItem())));
    }

    public static void finishLegacyMessage(Supplier<NetworkEvent.Context> context) {
        context.get().setPacketHandled(true);
    }

    public static List<String> ids() {
        return PALETTE.stream().map(PaletteEntry::id).toList();
    }

    public static ItemStack template(PaletteEntry entry) {
        return new ItemStack(TEMPLATES.get(entry.id()).get());
    }

    public static PaletteEntry findTemplate(ItemStack stack) {
        if (!stack.m_41619_()) {
            for (PaletteEntry entry : PALETTE) {
                if (stack.m_150930_(TEMPLATES.get(entry.id()).get())) return entry;
            }
        }
        return null;
    }

    public static boolean isBottle(ItemStack stack) {
        return stack.m_204117_(BOTTLES);
    }

    public static Item vanilla(String path) {
        return ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath("minecraft", path));
    }

    public static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD, path);
    }

    public static Component bottledName(ItemStack stack) {
        CompoundTag tag = stack.m_41783_();
        String id = tag == null ? "" : tag.m_128461_("dyeType");
        for (PaletteEntry entry : PALETTE) {
            if (entry.id().equals(id)) return Component.m_237115_(MOD + ".medieval.bottled." + id);
        }
        return Component.m_237115_("item.weaversparadise.bottled_dye");
    }

    public static ItemStack bottled(PaletteEntry entry) {
        ItemStack result = WeaversParadiseItems.BOTTLED_DYE.get().m_7968_();
        CompoundTag tag = result.m_41784_();
        tag.m_128359_("dyeType", entry.id());
        writeColor(tag, "One", entry.base());
        writeColor(tag, "Two", entry.accent());
        return result;
    }

    private static void writeColor(CompoundTag tag, String suffix, int color) {
        tag.m_128405_("colorRed" + suffix, (color >> 16) & 255);
        tag.m_128405_("colorGreen" + suffix, (color >> 8) & 255);
        tag.m_128405_("colorBlue" + suffix, color & 255);
    }

    private static final class DyeTemplateItem extends Item {
        private final PaletteEntry entry;

        private DyeTemplateItem(PaletteEntry entry) {
            super(new Item.Properties());
            this.entry = entry;
        }

        @Override
        public void m_7373_(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
            Component base = entry.pigmentItem().m_41466_();
            if (entry.pattern()) {
                Component accent = entry.accentItem().m_41466_();
                tooltip.add(Component.m_237110_(MOD + ".medieval.pattern_pigments", base, accent));
            } else {
                tooltip.add(Component.m_237110_(MOD + ".medieval.solid_pigments", base));
            }
            tooltip.add(Component.m_237115_(MOD + ".medieval.template_slot"));
        }
    }
}
