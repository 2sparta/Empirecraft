package ua.empirecraft.casting;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.*;
import net.dries007.tfc.common.component.heat.HeatCapability;

/** Shaped crafting that carries the lowest forge quality of its ingredients to the result. */
public final class QualityRecipe extends ShapedRecipe {
    private static final String[] LEVELS={"poor","well","expert","perfect","master"};
    public QualityRecipe(ShapedRecipe base){
        super(base.getGroup(),base.category(),base.pattern,
            base.getResultItem(HolderLookup.Provider.create(java.util.stream.Stream.empty())),base.showNotification());
    }
    @Override public RecipeSerializer<?> getSerializer(){return Casting.QUALITY.get();}
    @Override public ItemStack assemble(CraftingInput grid,HolderLookup.Provider registries){
        var result=super.assemble(grid,registries);
        int lowest=LEVELS.length;
        float heat=0;
        for(int slot=0;slot<grid.size();slot++){
            var stack=grid.getItem(slot);
            String quality=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString("ForgingQuality");
            for(int i=0;i<LEVELS.length;i++)if(LEVELS[i].equals(quality))lowest=Math.min(lowest,i);
            heat=Math.max(heat,HeatCapability.getTemperature(stack));
        }
        if(lowest<LEVELS.length){
            final String quality=LEVELS[lowest];
            CustomData.update(DataComponents.CUSTOM_DATA,result,tag->tag.putString("ForgingQuality",quality));
        }
        HeatCapability.setTemperature(result,heat);
        return result;
    }
    public static final class Serializer implements RecipeSerializer<QualityRecipe>{
        // Only generated from live shaped recipes, never read from disk.
        public MapCodec<QualityRecipe> codec(){return ShapedRecipe.Serializer.CODEC.xmap(QualityRecipe::new,r->(ShapedRecipe)r);}
        public StreamCodec<RegistryFriendlyByteBuf,QualityRecipe> streamCodec(){return ShapedRecipe.Serializer.STREAM_CODEC.map(QualityRecipe::new,r->(ShapedRecipe)r);}
    }
}
