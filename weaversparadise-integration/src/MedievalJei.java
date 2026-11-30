package ua.empirecraft.weavers;

import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import net.minecraft.world.item.crafting.Ingredient;
import xox.labvorty.weaversparadise.compat.jei.DyemakingJEIRecipe;
import static xox.labvorty.weaversparadise.gui.menu.DyemakingMenu.*;

public final class MedievalJei {
    public static List<DyemakingJEIRecipe> recipes() {
        return MedievalDyes.PALETTE.stream().map(entry -> {
            var ingredients = new ArrayList<Ingredient>();
            ingredients.add(Ingredient.m_43927_(MedievalDyes.template(entry)));
            for (int i = FIRST_PIGMENT; i <= LAST_PIGMENT; i++) {
                ingredients.add(Ingredient.m_43929_(entry.pigmentForSlot(i)));
            }
            ingredients.add(Ingredient.m_204132_(MedievalDyes.BOTTLES));
            return new DyemakingJEIRecipe(MedievalDyes.resource("dyemaking/" + entry.id()),
                    List.copyOf(ingredients), MedievalDyes.bottled(entry));
        }).toList();
    }

    public static void layout(IRecipeLayoutBuilder builder, DyemakingJEIRecipe recipe) {
        var inputs = recipe.getInputs();
        // Upstream JEI's cropped artwork is two pixels higher than the inventory screen.
        builder.addInputSlot(TEMPLATE_X, TEMPLATE_Y - 2).addIngredients(inputs.get(0));
        for (int i = FIRST_PIGMENT; i <= LAST_PIGMENT; i++) {
            builder.addInputSlot(pigmentX(i), pigmentY(i) - 2).addIngredients(inputs.get(i));
        }
        builder.addInputSlot(BOTTLE_X, BOTTLE_Y - 2).addIngredients(inputs.get(LAST_PIGMENT + 1));
        builder.addOutputSlot(OUTPUT_X, OUTPUT_Y - 2).addItemStack(recipe.getOutput());
    }
}
