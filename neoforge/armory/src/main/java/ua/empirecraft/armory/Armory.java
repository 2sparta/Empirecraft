package ua.empirecraft.armory;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.fml.common.Mod;

@Mod(Armory.ID)
public final class Armory {
    public static final String ID="empirecraft_armory";
    public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,ID);
    public static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,ID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
    public static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(Registries.MENU,ID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS=DeferredRegister.create(Registries.RECIPE_SERIALIZER,ID);
    public static final DeferredRegister<RecipeType<?>> TYPES=DeferredRegister.create(Registries.RECIPE_TYPE,ID);
    public static final DeferredHolder<Block,Block> TABLE=BLOCKS.register("armorer_table",()->new WorkshopBlock(BlockBehaviour.Properties.of().strength(3.5f).sound(SoundType.WOOD)));
    public static final DeferredHolder<Item,Item> TABLE_ITEM=ITEMS.register("armorer_table",()->new BlockItem(TABLE.get(),new Item.Properties()));
    public static final DeferredHolder<Item,Item> WORK=ITEMS.register("unfinished_armor",()->new WorkItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<WorkshopEntity>> ENTITY=ENTITIES.register("armorer_table",()->BlockEntityType.Builder.of(WorkshopEntity::new,TABLE.get()).build(null));
    public static final DeferredHolder<MenuType<?>,MenuType<WorkshopMenu>> MENU=MENUS.register("armorer_table",()->IMenuTypeExtension.create((id,inventory,buf)->new WorkshopMenu(id,inventory,buf.readBlockPos())));
    public static final DeferredHolder<RecipeSerializer<?>,RecipeSerializer<AssemblyRecipe>> SERIALIZER=SERIALIZERS.register("assembly",AssemblyRecipe.Serializer::new);
    public static final DeferredHolder<RecipeSerializer<?>,RecipeSerializer<RestyleRecipes.Shaped>> RESTYLE_SHAPED=SERIALIZERS.register("restyle_shaped",RestyleRecipes.ShapedSerializer::new);
    public static final DeferredHolder<RecipeSerializer<?>,RecipeSerializer<RestyleRecipes.Shapeless>> RESTYLE_SHAPELESS=SERIALIZERS.register("restyle_shapeless",RestyleRecipes.ShapelessSerializer::new);
    public static final DeferredHolder<RecipeType<?>,RecipeType<AssemblyRecipe>> TYPE=TYPES.register("assembly",()->new RecipeType<>(){public String toString(){return ID+":assembly";}});
    public static final Map<String,DeferredHolder<Item,Item>> PARTS=new LinkedHashMap<>();
    public static final Map<String,DeferredHolder<Item,Item>> PATTERNS=new LinkedHashMap<>();
    public static final DeferredHolder<Item,Item> PATTERN_BLANK=ITEMS.register("pattern_blank",()->new Item(new Item.Properties()));

    public static final DeferredHolder<Item,Item> STEEL_NUGGET=ITEMS.register("steel_nugget",()->new Item(new Item.Properties()));
    public static final String[] METALS={"iron","steel","bronze","copper","black_steel","silver","gold"};
    public static final Map<String,Integer> FORMS=Map.ofEntries(Map.entry("front",2),Map.entry("back",2),Map.entry("shoulders",1),Map.entry("arms",1),Map.entry("waist",1),Map.entry("dome",3),Map.entry("nape",1),Map.entry("visor",1),Map.entry("thighs",3),Map.entry("knees",1),Map.entry("greaves",2),Map.entry("feet",2),Map.entry("ankles",1),Map.entry("mail_panel",2),Map.entry("mail_sleeves",2),Map.entry("lamellar_panel",2),Map.entry("brigandine_panel",2),Map.entry("fluted_front",3),Map.entry("fluted_back",3),Map.entry("joints",1));
    static {
        for(String form:new TreeSet<>(FORMS.keySet()))PATTERNS.put(form,ITEMS.register("pattern_"+form,()->new PatternItem(new Item.Properties().stacksTo(1))));
        for(String metal:METALS)for(String form:new TreeSet<>(FORMS.keySet())){
            String key=metal+"_"+form;PARTS.put(key,ITEMS.register(key,()->new PartItem(metal,form,new Item.Properties().stacksTo(16))));
        }
        for(String key:new String[]{"rivets","buckle","padded_lining","leather_panel"})PARTS.put(key,ITEMS.register(key,()->new Item(new Item.Properties())));
    }
    public static Item part(String metal,String form){return PARTS.get(metal+"_"+form).get();}
    public Armory(IEventBus bus){
        ArmoryNetwork.register(bus);
        ITEMS.register(bus);BLOCKS.register(bus);ENTITIES.register(bus);MENUS.register(bus);SERIALIZERS.register(bus);TYPES.register(bus);
        bus.addListener(SmithingAssembly::setup);
        bus.addListener((BuildCreativeModeTabContentsEvent e)->{if(e.getTabKey().location().equals(net.minecraft.resources.ResourceLocation.withDefaultNamespace("ingredients"))){add(e,STEEL_NUGGET.get());add(e,PATTERN_BLANK.get());for(var item:PATTERNS.values())add(e,item.get());for(var item:PARTS.values())add(e,item.get());}});
    }
    private static void add(BuildCreativeModeTabContentsEvent e,Item item){
        for(var stack:e.getParentEntries())if(stack.getItem()==item)return;
        e.accept(item);
    }
}
