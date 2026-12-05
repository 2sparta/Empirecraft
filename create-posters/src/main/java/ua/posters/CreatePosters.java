package ua.posters;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(CreatePosters.ID)
public final class CreatePosters {
   public static final String ID = "create_posters";
   private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
   private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
   public static final DeferredHolder<EntityType<?>, EntityType<PosterEntity>> POSTER = ENTITIES.register(
      "poster",
      () -> EntityType.Builder.<PosterEntity>of(PosterEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F)
            .clientTrackingRange(10)
            .updateInterval(Integer.MAX_VALUE)
            .build(ID + ":poster")
   );
   public static final DeferredHolder<Item, Item> ITEM = ITEMS.register(
      "poster", () -> new PosterItem(new Item.Properties().requiredFeatures(FeatureFlags.VANILLA)));

   public CreatePosters(IEventBus modBus) {
      ITEMS.register(modBus);
      ENTITIES.register(modBus);
      modBus.addListener(PosterNetwork::register);
   }
}
