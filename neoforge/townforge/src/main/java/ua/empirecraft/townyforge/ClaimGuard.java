package ua.empirecraft.townyforge;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import ua.empirecraft.townyforge.api.Battlefields;
import ua.empirecraft.townyforge.api.Rights;
import ua.empirecraft.townyforge.api.Rights.Right;

/**
 * Keeps claims intact: foreign ones for strangers, and their own for the residents the leader has limited, see
 * {@link Rights}. Breaking, placing, using blocks and touching livestock are the ways in.
 */
public final class ClaimGuard {
    private ClaimGuard() {
    }

    static void breakBlock(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) build(event.getPlayer(), level, event.getPos(), event);
    }

    static void placeBlock(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player && event.getLevel() instanceof ServerLevel level) build(player, level, event.getPos(), event);
    }

    private static void build(Player who, ServerLevel level, BlockPos pos, ICancellableEvent event) {
        if (!(who instanceof ServerPlayer player)) return;
        TownStore.Town owner = guarded(player, level, pos);
        if (owner == null || Rights.may(owner, player.getUUID(), Right.BUILD)) return;
        // A declared war opens the enemy's land for siege; containers stay locked.
        if (TownyForge.atWarWith(player, level, pos)) return;
        event.setCanceled(true);
        refuse(player, owner, Right.BUILD);
    }

    static void rightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        TownStore.Town owner = guarded(player, level, pos);
        if (owner == null) return;
        BlockState state = level.getBlockState(pos);
        Right right = needed(level, pos, state);
        boolean resident = owner.residents.contains(player.getUUID()), builds = Rights.may(owner, player.getUUID(), Right.BUILD);
        if (right == null ? resident || builds : Rights.may(owner, player.getUUID(), right)) {
            // the block itself may be used; what is in the hand still must not change the land
            if (!builds && changes(event.getItemStack())) {
                event.setUseItem(TriState.FALSE);
                if (right == null) refuse(player, owner, Right.BUILD);
            }
            return;
        }
        if (opens(state) && (raids(player, level, pos) || !resident && Rights.openDoors(owner))) {
            event.setUseItem(TriState.FALSE); // the door opens, nothing is built with what is in the hand
            return;
        }
        event.setCanceled(true);
        refuse(player, owner, right == null ? Right.BUILD : right);
    }

    static void rightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = player.blockPosition();
        TownStore.Town owner = guarded(player, level, pos);
        ItemStack stack = event.getItemStack();
        if (owner == null || Rights.may(owner, player.getUUID(), Right.BUILD) || harmless(stack) || TownyForge.atWarWith(player, level, pos)
                || weapon(stack) && raids(player, level, pos)) return;
        // At home only what pours water or lava is stopped: a resident without the right to build still lives here.
        if (owner.residents.contains(player.getUUID()) && stack.getCapability(Capabilities.FluidHandler.ITEM) == null) return;
        event.setCanceled(true);
        refuse(player, owner, Right.BUILD);
    }

    static void attack(AttackEntityEvent event) {
        livestock(event.getEntity(), event.getTarget(), event);
        machine(event.getEntity(), event.getTarget(), event);
    }

    static void touch(PlayerInteractEvent.EntityInteract event) {
        livestock(event.getEntity(), event.getTarget(), event);
        machine(event.getEntity(), event.getTarget(), event);
    }

    static void touchPart(PlayerInteractEvent.EntityInteractSpecific event) {
        livestock(event.getEntity(), event.getTarget(), event);
        machine(event.getEntity(), event.getTarget(), event);
    }

    /** Trains, contraptions, packages and seats of Create standing on this land. Whoever already rides one is let be. */
    private static void machine(Player who, Entity target, ICancellableEvent event) {
        if (event.isCanceled() || !(who instanceof ServerPlayer player) || !(target.level() instanceof ServerLevel level) || !Machines.entity(target)
                || player.getRootVehicle() == target.getRootVehicle()) return;
        BlockPos pos = target.blockPosition();
        if (!keepsMachine(player, level, pos, Machines.cannon(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType())))) return;
        event.setCanceled(true);
        refuse(player, TownyForge.townAt(level, pos), Right.MACHINES);
    }

    /** The land here keeps its machines from this player. A gun is not kept from those who fight here: they may have brought it. */
    static boolean keepsMachine(ServerPlayer player, ServerLevel level, BlockPos pos, boolean gun) {
        TownStore.Town owner = guarded(player, level, pos);
        return owner != null && !Rights.may(owner, player.getUUID(), Right.MACHINES)
                && !(gun && (TownyForge.atWarWith(player, level, pos) || raids(player, level, pos)));
    }

    /** Livestock belongs to the land it stands on. A player's own horse and a mount in a fight are another matter. */
    private static void livestock(Player who, Entity target, ICancellableEvent event) {
        if (!(target instanceof Animal animal) || !(who instanceof ServerPlayer player) || !(target.level() instanceof ServerLevel level)) return;
        if (animal.isVehicle() || animal instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) return;
        TownStore.Town owner = guarded(player, level, target.blockPosition());
        if (owner == null || Rights.may(owner, player.getUUID(), Right.ANIMALS) || TownyForge.atWarWith(player, level, target.blockPosition())
                || raids(player, level, target.blockPosition())) return;
        event.setCanceled(true);
        refuse(player, owner, Right.ANIMALS);
    }

    /** The country whose rules hold here, or null when nobody asks this player anything. */
    private static TownStore.Town guarded(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return player.hasPermissions(2) ? null : TownyForge.townAt(level, pos);
    }

    static void refuse(ServerPlayer player, TownStore.Town owner, Right right) {
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(owner.residents.contains(player.getUUID())
                ? "Глава держави не дав вам цього права: " + right.title.toLowerCase(java.util.Locale.ROOT) : "Ця земля належить державі " + owner.name), true);
    }

    /** The right a block asks for when it is used, or null for blocks that keep nothing and open nothing. */
    private static Right needed(ServerLevel level, BlockPos pos, BlockState state) {
        if (opens(state) || state.is(BlockTags.BUTTONS) || state.is(Blocks.LEVER)) return Right.DOORS;
        var entity = level.getBlockEntity(pos);
        if (entity == null) return null;
        var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (Machines.ours(block) && !stores(block.getPath())) return Right.MACHINES;
        return entity instanceof Container || entity instanceof MenuProvider || level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) != null
                ? Right.CHESTS : null;
    }

    /** Vaults, toolboxes and barrels of Create are chests, not machines. */
    private static boolean stores(String block) {
        return block.contains("vault") || block.contains("toolbox") || block.contains("barrel");
    }

    /** Blocks, tools that turn earth and wood, fire, bone meal and buckets. */
    private static boolean changes(ItemStack stack) {
        var item = stack.getItem();
        return item instanceof BlockItem || item instanceof HoeItem || item instanceof ShovelItem || item instanceof AxeItem || item instanceof FlintAndSteelItem
                || item instanceof BoneMealItem || !harmless(stack) && stack.getCapability(Capabilities.FluidHandler.ITEM) != null;
    }

    /** Eating, drinking, a shield, a spyglass, a horn, papers and books hurt nobody's land. */
    private static boolean harmless(ItemStack stack) {
        return switch (stack.getUseAnimation()) {
            case EAT, DRINK, BLOCK, SPYGLASS, TOOT_HORN -> true;
            default -> stack.is(Items.WRITTEN_BOOK) || stack.is(Items.WRITABLE_BOOK)
                    || stack.has(net.minecraft.core.component.DataComponents.FOOD) || paper(stack);
        };
    }

    /** The treaty papers and passports of empirecraft_diplomacy. */
    private static boolean paper(ItemStack stack) {
        var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data != null && (data.contains("EmpireDoc") || data.contains("EmpireDocCopy") || data.contains("EmpireSeal"));
    }

    /** Bows, crossbows, guns, javelins and anything thrown. */
    private static boolean weapon(ItemStack stack) {
        return switch (stack.getUseAnimation()) {
            case BOW, CROSSBOW, SPEAR -> true;
            default -> stack.getItem() instanceof ProjectileWeaponItem || stack.getItem() instanceof ProjectileItem;
        };
    }

    private static boolean opens(BlockState state) {
        return state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS) || state.is(BlockTags.FENCE_GATES);
    }

    /** The player's country fights in a raid at this spot. */
    private static boolean raids(ServerPlayer player, ServerLevel level, BlockPos pos) {
        TownStore store = TownyForge.store();
        TownStore.Town mine = store == null ? null : store.townOf(player.getUUID());
        return mine != null && Battlefields.fights(level.dimension().location().toString(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, mine.id);
    }
}
