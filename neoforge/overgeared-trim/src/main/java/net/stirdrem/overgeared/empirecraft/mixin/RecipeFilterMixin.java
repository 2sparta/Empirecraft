package net.stirdrem.overgeared.empirecraft.mixin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import net.stirdrem.overgeared.empirecraft.RecipePolicy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs before deserialization so datapacks cannot reference the Overgeared content Empirecraft removed. */
@Mixin(value = RecipeManager.class, remap = false)
public abstract class RecipeFilterMixin {
    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("HEAD"))
    private void empirecraft$removeDeletedRecipes(Map<ResourceLocation, JsonElement> recipes,
            ResourceManager manager, ProfilerFiller profiler, CallbackInfo callback) {
        RecipePolicy.filter(recipes);
    }
}
