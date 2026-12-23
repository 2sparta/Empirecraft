package xox.labvorty.weaversparadise.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import xox.labvorty.weaversparadise.init.WeaversParadiseItems;

@JeiPlugin
public class JeiCompat implements IModPlugin {
   public void registerCategories(IRecipeCategoryRegistration categoryRegistration) {
      categoryRegistration.addRecipeCategories(new IRecipeCategory[]{new ClothcraftingJEICategory(categoryRegistration.getJeiHelpers().getGuiHelper())});
      categoryRegistration.addRecipeCategories(new IRecipeCategory[]{new DyemakingJEICategory(categoryRegistration.getJeiHelpers().getGuiHelper())});
   }

   public void registerRecipes(IRecipeRegistration recipeRegistration) {
      recipeRegistration.addRecipes(ClothcraftingJEICategory.TYPE, ClothcraftingJEIRecipe.buildAll());
      recipeRegistration.addRecipes(DyemakingJEICategory.TYPE, DyemakingJEIRecipe.makeDyeRecipes());
   }

   public void registerRecipeCatalysts(IRecipeCatalystRegistration recipeCatalystRegistration) {
      recipeCatalystRegistration.addRecipeCatalyst(
         new ItemStack((ItemLike)WeaversParadiseItems.CLOTHCRAFTING_STATION.get()), new RecipeType[]{ClothcraftingJEICategory.TYPE}
      );
      recipeCatalystRegistration.addRecipeCatalyst(
         new ItemStack((ItemLike)WeaversParadiseItems.DYEMAKING_BLOCK.get()), new RecipeType[]{DyemakingJEICategory.TYPE}
      );
   }

   public ResourceLocation getPluginUid() {
      return ResourceLocation.fromNamespaceAndPath("weaversparadise", "jei_plugin");
   }
}
