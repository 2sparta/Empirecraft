package net.perelom.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(bus = Bus.MOD)
public class PerelomModTabs {
   public static final DeferredRegister<CreativeModeTab> REGISTRY = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "perelom");

   @SubscribeEvent
   public static void buildTabContentsVanilla(BuildCreativeModeTabContentsEvent var0) {
      if (var0.getTabKey().location().equals(ResourceLocation.withDefaultNamespace("food_and_drinks"))) {
         var0.accept((ItemLike)PerelomModItems.BANDAGE.get());
         var0.accept((ItemLike)PerelomModItems.PLASTER.get());
         var0.accept((ItemLike)PerelomModItems.CLOTH.get());
         var0.accept((ItemLike)PerelomModItems.ALCOHOL.get());
         var0.accept((ItemLike)PerelomModItems.TOURNIQUET.get());
         var0.accept((ItemLike)PerelomModItems.POPPY_TINCTURE.get());
         var0.accept((ItemLike)PerelomModItems.POULTICE.get());
         var0.accept((ItemLike)PerelomModItems.FORCEPS.get());
      }
   }
}
