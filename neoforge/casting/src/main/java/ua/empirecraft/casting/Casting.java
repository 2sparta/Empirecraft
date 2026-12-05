package ua.empirecraft.casting;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Casting.ID)
public final class Casting {
    public static final String ID="empirecraft_casting";
    public static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,ID);
    public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,ID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
    public static final DeferredRegister<net.minecraft.world.item.crafting.RecipeSerializer<?>> SERIALIZERS=DeferredRegister.create(Registries.RECIPE_SERIALIZER,ID);
    public static final DeferredHolder<net.minecraft.world.item.crafting.RecipeSerializer<?>,net.minecraft.world.item.crafting.RecipeSerializer<QualityRecipe>> QUALITY=SERIALIZERS.register("quality_shaped",QualityRecipe.Serializer::new);
    public static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(Registries.MENU,ID);
    public static final DeferredHolder<Block,Block> TABLE=BLOCKS.register("casting_table",()->new CastingBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).noOcclusion().strength(4,6).requiresCorrectToolForDrops().sound(net.minecraft.world.level.block.SoundType.METAL)));
    public static final DeferredHolder<Item,Item> ITEM=ITEMS.register("casting_table",()->new BlockItem(TABLE.get(),new Item.Properties()){
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<net.minecraft.network.chat.Component> lines,TooltipFlag flags){
            super.appendHoverText(stack,context,lines,flags);for(String key:new String[]{"beside","automatic","retainer"})lines.add(net.minecraft.network.chat.Component.translatable("tooltip."+ID+"."+key).withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    });
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<CastingBlockEntity>> ENTITY=ENTITIES.register("casting_table",()->BlockEntityType.Builder.of(CastingBlockEntity::new,TABLE.get()).build(null));
    public static final DeferredHolder<MenuType<?>,MenuType<CastingMenu>> MENU=MENUS.register("casting_table",()->IMenuTypeExtension.create((id,inventory,buffer)->new CastingMenu(id,inventory,buffer.readBlockPos())));
    static { for(String material:new String[]{"gold","silver"})ITEMS.register(material+"_javelin_head",()->new Item(new Item.Properties())); }
    static { for(String part:new String[]{"arquebus_barrel_blank","arquebus_barrel","matchlock"})ITEMS.register(part,()->new Item(new Item.Properties())); }
    public Casting(IEventBus bus){
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Thermal::player);
        CrucibleMaterials.register(bus);
        BLOCKS.register(bus);ITEMS.register(bus);ENTITIES.register(bus);MENUS.register(bus);SERIALIZERS.register(bus);
        bus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e)->
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,ENTITY.get(),(be,side)->be.itemHandler(side)));
        bus.addListener((BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS)e.accept(new ItemStack(ITEM.get()),CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            if(e.getTabKey()==CreativeModeTabs.INGREDIENTS)for(var entry:ITEMS.getEntries())
                if(!entry.getId().getPath().equals("casting_table"))e.accept(new ItemStack(entry.get()),CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        });
    }
}
