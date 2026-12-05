package ua.empirecraft.armory;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** KubeJS may bypass RecipeManager.fromJson; transform the final authoritative recipe set. */
@EventBusSubscriber(modid=Armory.ID)
public final class AssemblyCatalog {
    public static synchronized int install(MinecraftServer server){
        var manager=server.getRecipeManager();List<RecipeHolder<?>> recipes=new ArrayList<>();int changed=0;
        for(var original:manager.getRecipes()){
            var id=original.id();
            Recipe<?> converted=AssemblyRecipe.convert(id,original.value(),server.registryAccess());
            if(original.value()!=converted)changed++;
            if(converted!=null)recipes.add(converted==original.value()?original:new RecipeHolder<>(id,converted));
        }
        if(changed>0){manager.replaceRecipes(recipes);AssemblyRecipe.invalidate(manager);System.out.println("ARMORY_CATALOG converted="+changed+" total="+recipes.size());}return changed;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void started(ServerStartedEvent event){install(event.getServer());}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void sync(OnDatapackSyncEvent event){
        if(install(event.getPlayerList().getServer())==0)return;
        var packet=new ClientboundUpdateRecipesPacket(event.getPlayerList().getServer().getRecipeManager().getRecipes());
        if(event.getPlayer()!=null)event.getPlayer().connection.send(packet);else for(var player:event.getPlayerList().getPlayers())player.connection.send(packet);
    }
}
