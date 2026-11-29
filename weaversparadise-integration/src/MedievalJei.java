package ua.empirecraft.weavers;

import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import net.minecraft.world.item.crafting.Ingredient;
import xox.labvorty.weaversparadise.compat.jei.DyemakingJEIRecipe;
import xox.labvorty.weaversparadise.gui.menu.DyemakingMenu;

public final class MedievalJei {
    public static List<DyemakingJEIRecipe> recipes() {
        return MedievalDyes.PALETTE.stream().map(entry -> new DyemakingJEIRecipe(
                MedievalDyes.resource("dyemaking/" + entry.id()),
                List.of(Ingredient.m_43927_(MedievalDyes.template(entry)),
                        Ingredient.m_43929_(entry.pigmentItem()),
                        entry.pattern() ? Ingredient.m_43929_(entry.accentItem()) : Ingredient.f_43901_,
                        Ingredient.m_204132_(MedievalDyes.BOTTLES)),
                MedievalDyes.bottled(entry))).toList();
    }

    public static void layout(IRecipeLayoutBuilder builder, DyemakingJEIRecipe recipe) {
        int y = DyemakingMenu.SLOT_Y;
        builder.addInputSlot(DyemakingMenu.TEMPLATE_X, y).addIngredients(recipe.getInputs().get(0));
        builder.addInputSlot(DyemakingMenu.PIGMENT_X, y).addIngredients(recipe.getInputs().get(1));
        builder.addInputSlot(DyemakingMenu.ACCENT_X, y).addIngredients(recipe.getInputs().get(2));
        builder.addInputSlot(DyemakingMenu.BOTTLE_X, y).addIngredients(recipe.getInputs().get(3));
        builder.addOutputSlot(DyemakingMenu.OUTPUT_X, y).addItemStack(recipe.getOutput());
    }
}
