package ua.empirecraft.tfc;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.*;

@Mod(Integration.ID)
public final class Integration {
    public static final String ID="empirecraft_tfc";
    public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,ID);
    public static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,ID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
    public static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.loot.IGlobalLootModifier>> LOOT=
        DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,ID);
    public static final DeferredHolder<Block,Block> DRIVE=BLOCKS.register("quern_drive",()->new QuernDriveBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)));
    public static final DeferredHolder<Item,Item> DRIVE_ITEM=ITEMS.register("quern_drive",()->new BlockItem(DRIVE.get(),new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<QuernDriveBlockEntity>> DRIVE_ENTITY=ENTITIES.register("quern_drive",
        ()->BlockEntityType.Builder.of(QuernDriveBlockEntity::new,DRIVE.get()).build(null));
    static {
        Chernozem.register();
        for(String item:List.of("barrel_blank","gun_barrel","gun_lock","gun_stock","lead_rod","stone_pickaxe_head",
                "murex_gland","kermes_insect"))ITEMS.register(item,()->new Item(new Item.Properties()));
        for(String tool:List.of("axe","pickaxe","hoe","shovel"))ITEMS.register("golden_"+tool+"_head_blank",()->new Item(new Item.Properties()));
        ITEMS.register("golden_sword_blade_blank",()->new Item(new Item.Properties()));
        LOOT.register("crop_seeds",()->SeedLoot.CODEC);
    }
    public Integration(net.neoforged.bus.api.IEventBus bus) {ITEMS.register(bus);BLOCKS.register(bus);ENTITIES.register(bus);LOOT.register(bus);
        bus.addListener(this::creative);
        NeoForge.EVENT_BUS.addListener(this::itemUse);NeoForge.EVENT_BUS.addListener(this::blockUse);
        NeoForge.EVENT_BUS.addListener(this::inventory);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e)->{
            if(RecipePolicy.forbidden(Objects.toString(BuiltInRegistries.BLOCK.getKey(e.getPlacedBlock().getBlock()),"")))e.setCanceled(true);
        });
        bus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e)->
            e.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,DRIVE_ENTITY.get(),
                (be,side)->be instanceof QuernDriveBlockEntity drive?drive.itemHandler(side):null));
        OneTimeTerrain.ATTACHMENTS.register(bus);
        new OneTimeTerrain();
    }
    public static String id(Item item) { return Objects.toString(BuiltInRegistries.ITEM.getKey(item),""); }
    private void creative(BuildCreativeModeTabContentsEvent e) {
        List<ItemStack> remove=new ArrayList<>();
        for(var stack:e.getParentEntries())if(RecipePolicy.forbidden(id(stack.getItem()))||RecipePolicy.ALIASES.containsKey(id(stack.getItem()))||LegacyMolds.isLegacy(stack))remove.add(stack);
        for(var stack:remove)e.remove(stack,CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        if(e.getTabKey()==net.minecraft.world.item.CreativeModeTabs.INGREDIENTS){
            for(var item:ITEMS.getEntries())if(!item.getId().getPath().equals("lead_rod"))e.accept(new ItemStack(item.get()),CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            var silver=BuiltInRegistries.ITEM.get(ResourceLocation.parse("magistuarmory:silver_ingot"));
            if(silver!=null&&silver!=net.minecraft.world.item.Items.AIR)e.accept(new ItemStack(silver),CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }
    private void itemUse(PlayerInteractEvent.RightClickItem e) {
        if(RecipePolicy.forbidden(id(e.getItemStack().getItem()))) {
            e.setCanceled(true);e.setCancellationResult(InteractionResult.FAIL);
            if(!e.getLevel().isClientSide)e.getEntity().displayClientMessage(Component.translatable("message.empirecraft_tfc.disabled"),true);
        }
    }
    private void inventory(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if(e.getEntity().level().isClientSide||e.getEntity().tickCount%20!=0)return;
        var inventory=e.getEntity().getInventory();
        for(int slot=0;slot<inventory.getContainerSize();slot++){
            ItemStack stack=inventory.getItem(slot);
            if(LegacyMolds.migrate(e.getEntity(),slot,stack))continue;
            String canonical=RecipePolicy.ALIASES.get(id(stack.getItem()));
            if(canonical==null)continue;
            var nbt=(net.minecraft.nbt.CompoundTag)stack.save(e.getEntity().level().registryAccess(),new net.minecraft.nbt.CompoundTag());nbt.putString("id",canonical);
            inventory.setItem(slot,ItemStack.parseOptional(e.getEntity().level().registryAccess(),nbt));
        }
    }
    private void blockUse(PlayerInteractEvent.RightClickBlock e) {
        String block=Objects.toString(BuiltInRegistries.BLOCK.getKey(e.getLevel().getBlockState(e.getPos()).getBlock()),"");
        if(RecipePolicy.forbidden(block)||RecipePolicy.forbidden(id(e.getItemStack().getItem()))) {
            e.setCanceled(true);e.setCancellationResult(InteractionResult.FAIL);
        }
    }
}
