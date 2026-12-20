/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.component.DataComponents
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.nbt.CompoundTag
 *  net.minecraft.network.chat.Component
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.tags.ItemTags
 *  net.minecraft.tags.TagKey
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.item.component.CustomData
 *  net.minecraft.world.level.ItemLike
 */
package ua.empirecraft.weavers;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ItemLike;
import ua.empirecraft.weavers.Palette;
import ua.empirecraft.weavers.WeaversTemplates;

public final class Dyes {
    public static final int FIRST_PIGMENT = 1;
    public static final int LAST_PIGMENT = 9;
    public static final int BOTTLE = 11;
    public static final int TEMPLATE = 12;
    public static final int STATION_SLOTS = 13;
    public static final TagKey<Item> BOTTLES = ItemTags.create((ResourceLocation)ResourceLocation.fromNamespaceAndPath((String)"weaversparadise", (String)"dyemaking_bottles"));

    private Dyes() {
    }

    public static Item bottled() {
        return (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath((String)"weaversparadise", (String)"bottled_dye"));
    }

    public static Item vanilla(String string) {
        return (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath((String)"minecraft", (String)string));
    }

    public static Item pigmentForSlot(Palette palette, int n) {
        boolean bl = palette.patterned() && n > 6;
        return Dyes.vanilla((bl ? palette.secondPigment() : palette.pigment()) + "_dye");
    }

    public static boolean mayInsert(int n, ItemStack itemStack, ItemStack itemStack2) {
        if (n == 11) {
            return Dyes.isBottle(itemStack);
        }
        if (n == 12) {
            return Dyes.findTemplate(itemStack) != null;
        }
        if (n < 1 || n > 9) {
            return false;
        }
        Palette palette = Dyes.findTemplate(itemStack2);
        if (palette != null) {
            return itemStack.is(Dyes.pigmentForSlot(palette, n));
        }
        for (Palette palette2 : Palette.ENTRIES) {
            if (!itemStack.is(Dyes.vanilla(palette2.pigment() + "_dye")) && (!palette2.patterned() || !itemStack.is(Dyes.vanilla(palette2.secondPigment() + "_dye")))) continue;
            return true;
        }
        return false;
    }

    public static Palette findTemplate(ItemStack itemStack) {
        if (itemStack.isEmpty()) {
            return null;
        }
        for (Palette palette : Palette.ENTRIES) {
            if (!itemStack.is(WeaversTemplates.itemFor(palette))) continue;
            return palette;
        }
        return null;
    }

    public static boolean isBottle(ItemStack itemStack) {
        return itemStack.is(BOTTLES);
    }

    public static ItemStack bottled(Palette palette) {
        ItemStack itemStack = new ItemStack((ItemLike)Dyes.bottled());
        CompoundTag compoundTag = new CompoundTag();
        compoundTag.putString("dyeType", palette.id());
        Dyes.writeColor(compoundTag, "One", palette.base());
        Dyes.writeColor(compoundTag, "Two", palette.accent());
        itemStack.set(DataComponents.CUSTOM_DATA, CustomData.of(compoundTag));
        itemStack.set(DataComponents.CUSTOM_NAME, Component.translatable("empirecraft_weavers.dye." + palette.id()));
        return itemStack;
    }

    private static void writeColor(CompoundTag compoundTag, String string, int n) {
        compoundTag.putInt("colorRed" + string, n >> 16 & 0xFF);
        compoundTag.putInt("colorGreen" + string, n >> 8 & 0xFF);
        compoundTag.putInt("colorBlue" + string, n & 0xFF);
    }
}

