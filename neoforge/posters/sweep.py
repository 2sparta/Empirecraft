import pathlib

M = [
    ('net.minecraftforge.eventbus.api.SubscribeEvent', 'net.neoforged.bus.api.SubscribeEvent'),
    ('net.minecraftforge.eventbus.api.EventPriority', 'net.neoforged.bus.api.EventPriority'),
    ('net.minecraftforge.eventbus.api.IEventBus', 'net.neoforged.bus.api.IEventBus'),
    ('net.minecraftforge.event.', 'net.neoforged.neoforge.event.'),
    ('net.minecraftforge.fml.common.Mod', 'net.neoforged.fml.common.Mod'),
    ('net.minecraftforge.fml.event.lifecycle', 'net.neoforged.fml.event.lifecycle'),
    ('net.minecraftforge.fml.ModList', 'net.neoforged.fml.ModList'),
    ('net.minecraftforge.fml.loading.FMLPaths', 'net.neoforged.fml.loading.FMLPaths'),
    ('net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext', 'net.neoforged.fml.javafmlmod.FMLJavaModLoadingContext'),
    ('net.minecraftforge.fml.', 'net.neoforged.fml.'),
    ('net.minecraftforge.registries.ForgeRegistries', 'net.minecraft.core.registries.BuiltInRegistries'),
    ('net.minecraftforge.registries.DeferredRegister', 'net.neoforged.neoforge.registries.DeferredRegister'),
    ('net.minecraftforge.registries.RegistryObject', 'net.neoforged.neoforge.registries.DeferredHolder'),
    ('net.minecraftforge.api.distmarker', 'net.neoforged.api.distmarker'),
    ('net.minecraftforge.entity.PartEntity', 'net.neoforged.neoforge.entity.PartEntity'),
    ('net.minecraftforge.network.', 'net.neoforged.neoforge.network.'),
    ('net.minecraftforge.client.event.', 'net.neoforged.neoforge.client.event.'),
    ('net.minecraftforge.client.', 'net.neoforged.neoforge.client.'),
    ('net.minecraftforge.common.MinecraftForge', 'net.neoforged.neoforge.common.NeoForge'),
    ('MinecraftForge.EVENT_BUS', 'NeoForge.EVENT_BUS'),
    ('net.minecraftforge.common.', 'net.neoforged.neoforge.common.'),
    ('net.minecraftforge.items.', 'net.neoforged.neoforge.items.'),
    ('net.minecraftforge.fluids.', 'net.neoforged.neoforge.fluids.'),
    ('net.minecraftforge.', 'net.neoforged.neoforge.'),
    ('new ResourceLocation(', 'ResourceLocation.parse('),
    ('ResourceLocation.fromNamespaceAndPath(', 'ResourceLocation.fromNamespaceAndPath('),
]

root = pathlib.Path('/tmp/rev/Empirecraft/neoforge/posters/src/main/java')
for p in root.rglob('*.java'):
    s = p.read_text()
    o = s
    for a, b in M:
        s = s.replace(a, b)
    if s != o:
        p.write_text(s)
print('done')
