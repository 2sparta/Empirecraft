package ua.empirecraft.casting.client;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.constants.VanillaTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
@JeiPlugin
public final class RefiningJei implements IModPlugin {
 public ResourceLocation getPluginUid(){return ResourceLocation.parse("empirecraft_casting:refining");}
 public void registerRecipes(IRecipeRegistration registration){
  for(String id:new String[]{"tfc:metal/ingot/steel","tfc:metal/ingot/pig_iron","tfc:powder/flux"})registration.addIngredientInfo(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))),VanillaTypes.ITEM_STACK,Component.translatable("empirecraft_casting.refining"));
 }
}
