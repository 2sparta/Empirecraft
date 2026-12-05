package ua.empirecraft.packfixes.client;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import ua.empirecraft.packfixes.PackFixes;

@EventBusSubscriber(modid=PackFixes.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class TranslationPack {
    private TranslationPack() {}
    @SubscribeEvent public static void packs(AddPackFindersEvent event) {
        if(event.getPackType()!=PackType.CLIENT_RESOURCES)return;
        var root=ModList.get().getModFileById(PackFixes.ID).getFile().findResource("builtin","translations");
        event.addRepositorySource(consumer->consumer.accept(create(root)));
    }
    public static Pack create(java.nio.file.Path root) {
        var location=new PackLocationInfo("empirecraft_builtin_translations",
            Component.literal("Empirecraft — українська / русский"),PackSource.BUILT_IN,Optional.empty());
        Pack pack=Pack.readMetaAndCreate(location,new PathPackResources.PathResourcesSupplier(root),
            PackType.CLIENT_RESOURCES,new PackSelectionConfig(true,Pack.Position.TOP,false));
        if(pack==null)throw new IllegalStateException("Missing built-in Empirecraft translations");
        return pack;
    }
}
