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
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import xox.labvorty.weaversparadise.init.WeaversParadiseItems;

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
    }

    public static void register(DeferredRegister<Item> items) {
        for (PaletteEntry entry : PALETTE) {
            TEMPLATES.put(entry.id(), items.register(entry.templateId(), () -> new Item(new Item.Properties())));
        }
    }

    public static void fillCreativeTab(CreativeModeTab.Output output) {
        for (PaletteEntry entry : PALETTE) {
            output.m_246342_(template(entry));
            output.m_246342_(bottled(entry));
        }
    }

    public static boolean mayInsert(int slot, ItemStack stack) {
        return switch (slot) {
            case 1 -> isPigment(stack, false);
            case 2 -> isPigment(stack, true);
            case 11 -> isBottle(stack);
            case 12 -> findTemplate(stack) != null;
            default -> false;
        };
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

    public static boolean isPigment(ItemStack stack, boolean accent) {
        for (PaletteEntry entry : PALETTE) {
            if (accent ? entry.pattern() && stack.m_150930_(entry.accentItem()) : stack.m_150930_(entry.pigmentItem())) {
                return true;
            }
        }
        return false;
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
}
