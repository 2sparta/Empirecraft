package ua.empirecraft.provenance;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(Provenance.ID)
public final class Provenance {
    public static final String ID = "empirecraft_provenance";
    private static final Logger LOGGER = LoggerFactory.getLogger("MakersMarks");

    public Provenance() {
        LOGGER.info("Makers' marks active: crafting signs tools, armour and clothing; "
                + "cloth and metal batches record their place of production");
    }

    @EventBusSubscriber(modid = ID, bus = EventBusSubscriber.Bus.GAME)
    public static final class Events {
        @SubscribeEvent
        public static void crafted(PlayerEvent.ItemCraftedEvent event) {
            Mark.stamp(event.getEntity(), event.getCrafting());
        }

        @SubscribeEvent
        public static void tooltip(ItemTooltipEvent event) {
            event.getToolTip().addAll(Mark.describe(event.getItemStack()));
        }
    }
}
