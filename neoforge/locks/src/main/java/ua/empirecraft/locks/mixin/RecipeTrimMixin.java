package ua.empirecraft.locks.mixin;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.locks.Steel;

/** Drops every Locks recipe that does not belong to the steel line, before deserialisation. */
@Mixin(value = RecipeManager.class, remap = false)
public abstract class RecipeTrimMixin {
    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("HEAD"))
    private void empirecraft$trimLocks(Map<ResourceLocation, JsonElement> recipes,
            ResourceManager manager, ProfilerFiller profiler, CallbackInfo callback) {
        List<ResourceLocation> gone = new ArrayList<>();
        for (ResourceLocation id : recipes.keySet()) {
            if (id.getNamespace().equals("locks") && !Steel.keepRecipe(id.getPath())) {
                gone.add(id);
            }
        }
        gone.forEach(recipes::remove);
    }
}
