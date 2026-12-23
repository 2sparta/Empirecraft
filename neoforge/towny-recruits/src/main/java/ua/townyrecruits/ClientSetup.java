package ua.townyrecruits;

import com.talhanation.recruits.client.events.CommandCategoryManager;
import com.talhanation.recruits.config.RecruitsClientConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import ua.townyrecruits.client.TacticalCategory;

@EventBusSubscriber(
   modid = "townyrecruits",
   value = {Dist.CLIENT},
   bus = Bus.MOD
)
public final class ClientSetup {
   /**
    * Villager Recruits picks villager or human renderers from its client config while registering renderers, which
    * runs before the client setup below turns that option off. Register the human renderer last, so recruits are
    * people with our skins whatever the config file says.
    */
   @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
   public static void renderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers var0) {
      // Reflection: the renderer provider interface is client-only and absent from the classes this mod compiles against.
      try {
         Class<?> provider = Class.forName("net.minecraft.client.renderer.entity.EntityRendererProvider");
         Class<?> human = Class.forName("com.talhanation.recruits.client.render.RecruitHumanRenderer");
         java.lang.reflect.Constructor<?> make = null;
         for (java.lang.reflect.Constructor<?> c : human.getConstructors()) if (c.getParameterCount() == 1) make = c;
         if (make == null) throw new NoSuchMethodException("RecruitHumanRenderer(Context)");
         java.lang.reflect.Constructor<?> ctor = make;
         Object humans = java.lang.reflect.Proxy.newProxyInstance(provider.getClassLoader(), new Class<?>[] {provider}, (self, method, args) -> {
            if (method.getName().equals("create") && args != null && args.length == 1) return ctor.newInstance(args[0]);
            if (method.getName().equals("hashCode")) return System.identityHashCode(self);
            if (method.getName().equals("equals")) return self == args[0];
            if (method.getName().equals("toString")) return "townyrecruits human renderer";
            throw new UnsupportedOperationException(method.getName());
         });
         java.lang.reflect.Method register = var0.getClass().getMethod("registerEntityRenderer", net.minecraft.world.entity.EntityType.class, provider);
         for (var type : java.util.List.of(
               com.talhanation.recruits.init.ModEntityTypes.RECRUIT, com.talhanation.recruits.init.ModEntityTypes.BOWMAN,
               com.talhanation.recruits.init.ModEntityTypes.NOMAD, com.talhanation.recruits.init.ModEntityTypes.HORSEMAN,
               com.talhanation.recruits.init.ModEntityTypes.CROSSBOWMAN, com.talhanation.recruits.init.ModEntityTypes.RECRUIT_SHIELDMAN,
               com.talhanation.recruits.init.ModEntityTypes.MESSENGER, com.talhanation.recruits.init.ModEntityTypes.SCOUT,
               com.talhanation.recruits.init.ModEntityTypes.PATROL_LEADER, com.talhanation.recruits.init.ModEntityTypes.CAPTAIN,
               com.talhanation.recruits.init.ModEntityTypes.SIEGE_ENGINEER, com.talhanation.recruits.init.ModEntityTypes.VILLAGER_NOBLE)) {
            register.invoke(var0, type.get(), humans);
         }
      } catch (ReflectiveOperationException | RuntimeException var1) {
         org.slf4j.LoggerFactory.getLogger("townyrecruits").warn("Could not make recruits look human", var1);
      }
   }

   @SubscribeEvent
   public static void setup(FMLClientSetupEvent var0) {
      var0.enqueueWork(() -> {
         RecruitsClientConfig.RecruitsLookLikeVillagers.set(false);
         RecruitsClientConfig.PlayVillagerAmbientSound.set(false);
         CommandCategoryManager.register(new TacticalCategory(), 40);
      });
   }
}
