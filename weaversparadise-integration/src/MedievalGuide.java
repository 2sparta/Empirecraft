package ua.empirecraft.weavers;

import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MedievalDyes.MOD, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MedievalGuide {
    @SubscribeEvent
    public static void packs(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.CLIENT_RESOURCES) {
            var path = ModList.get().getModFileById(MedievalDyes.MOD).getFile().findResource("builtin", "medieval_guide");
            event.addRepositorySource(consumer -> {
                String id = "weaversparadise_medieval_guide";
                Pack.ResourcesSupplier resources = name -> new PathPackResources(name, path, true);
                Pack.Info info = Objects.requireNonNull(Pack.m_246334_(id, resources), "Missing medieval dye guide");
                consumer.accept(Pack.m_245512_(id, Component.m_237113_("Weavers’ Paradise"),
                        true, resources, info, PackType.CLIENT_RESOURCES, Pack.Position.TOP, true, PackSource.f_10528_));
            });
        }
    }
}
