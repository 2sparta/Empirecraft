package ua.empirecraft.chinese.mixin;

import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.armory.AssemblyRecipe;
import ua.empirecraft.armory.Profile;
import ua.empirecraft.chinese.ChineseRules;

/** Chinese horse armor is assembled from leather, wool and string like the rest of the range. */
@Mixin(value = AssemblyRecipe.class, remap = false)
public abstract class HorseAssembly {
    @Inject(method = "convert", at = @At("HEAD"), cancellable = true, require = 1)
    private static void chinese$horse(ResourceLocation id, Recipe<?> recipe, HolderLookup.Provider access,
                                      CallbackInfoReturnable<Recipe<?>> cir) {
        if (recipe == null || recipe instanceof AssemblyRecipe || recipe instanceof CustomRecipe
            || recipe instanceof SmithingTrimRecipe) return;
        var out = recipe.getResultItem(access);
        var outId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(out.getItem());
        if (outId == null || !outId.getPath().contains("horse_armor") || !ChineseRules.subject(out)) return;
        var profile = new Profile("iron", "lamellar", List.of("lamellar_panel", "lamellar_panel", "lamellar_panel",
            "lamellar_panel", "lamellar_panel", "lamellar_panel", "shoulders", "waist"));
        cir.setReturnValue(new AssemblyRecipe(id, out, profile, Ingredient.EMPTY,
            List.of(Ingredient.of(net.neoforged.neoforge.common.Tags.Items.LEATHERS), Ingredient.of(ItemTags.WOOL),
                Ingredient.of(Items.STRING))));
    }
}
