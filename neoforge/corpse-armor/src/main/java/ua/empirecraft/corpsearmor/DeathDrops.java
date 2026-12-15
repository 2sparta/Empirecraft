package ua.empirecraft.corpsearmor;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Corpse mod keeps the inventory in the corpse; anything still falling out of the player is a dupe/drop bug. */
@EventBusSubscriber
public final class DeathDrops {
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player) {
            java.util.Collection<ItemEntity> drops = event.getDrops();
            if (!drops.isEmpty()) {
                drops.clear();
                event.setCanceled(true);
            }
        }
    }
}
