package ua.empirecraft.forging;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

@Mod("empirecraft_forging")
public final class ForgingMod {
    public ForgingMod(IEventBus bus) {
        new Gunsmith(bus);
        bus.addListener(this::creative);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EquipmentQuality::apply);
        NeoForge.EVENT_BUS.addListener(this::join);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, WoundPolicy::applicable);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, WoundPolicy::join);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, this::hurt);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ToolFeedback::mining);
        NeoForge.EVENT_BUS.addListener(ToolFeedback::equipment);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ToolFeedback::leftClick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ToolFeedback::breakBlock);
        NeoForge.EVENT_BUS.addListener(ToolFeedback::logout);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ToolFeedback::tooltip);
    }
    private void creative(BuildCreativeModeTabContentsEvent event) {
        var removed = new java.util.ArrayList<ItemStack>();
        for (var stack : event.getParentEntries())
            if (EquipmentContent.removed(stack.getItem()) || EquipmentContent.potionArrow(stack)) removed.add(stack);
        for (var stack : removed) event.remove(stack, net.minecraft.world.item.CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
    }
    private static ItemStack clean(ItemStack stack) {
        return stack.isEmpty() ? stack : EquipmentContent.clean(stack);
    }
    private void tick(PlayerTickEvent.Post event) {
        if (event.getEntity().level().isClientSide) return;
        var player = event.getEntity();
        // Includes worn gear, offhand and containers currently open on the server.
        for (var slot : player.inventoryMenu.slots) slot.set(clean(slot.getItem()));
        for (var slot : player.containerMenu.slots) slot.set(clean(slot.getItem()));
    }
    private void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) return;
        if (event.getEntity() instanceof ItemEntity item) item.setItem(clean(item.getItem()));
        if (event.getEntity() instanceof LivingEntity living)
            for (var slot : EquipmentSlot.values()) living.setItemSlot(slot, clean(living.getItemBySlot(slot)));
    }
    private void hurt(LivingDamageEvent.Pre event) {
        var direct = event.getSource().getDirectEntity();
        if (direct == null || direct.level().isClientSide) return;
        var data = direct.getPersistentData();
        if (data.contains(RangedQuality.KEY, 6)) event.setNewDamage(RangedQuality.damage(event.getNewDamage(), data.getDouble(RangedQuality.KEY)));
    }
}
