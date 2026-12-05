package ua.empirecraft.potato;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(PotatoMod.ID)
public final class PotatoMod {
    public static final String ID = "empirecraft_potato";

    public PotatoMod(ModContainer container) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (minecraft, parent) -> new ua.empirecraft.potato.client.PotatoScreen(parent));
        ua.empirecraft.potato.client.PotatoClient.register();
    }
}
