package ua.empirecraft.forging;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.tags.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;

/** All workshop state travels in the paid workpiece; no client supplied progress. */
public final class Gunsmith {
    static final String NS="empirecraft_forging";
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,NS);
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,NS);
    static final DeferredHolder<Block,Block> TABLE=BLOCKS.register("gunsmith_table",()->new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.LIME_WOOL)));
    static final DeferredHolder<Item,Item> TABLE_ITEM=ITEMS.register("gunsmith_table",()->new BlockItem(TABLE.get(),new Item.Properties()));
    static final DeferredHolder<Item,Item> WORK=ITEMS.register("gun_workpiece",()->new Item(new Item.Properties().stacksTo(1)));
    static final DeferredHolder<Item,Item> LOCK=ITEMS.register("flintlock",()->new Item(new Item.Properties()));
    static final DeferredHolder<Item,Item> WHEELLOCK=ITEMS.register("wheellock",()->new Item(new Item.Properties()));
    static final DeferredHolder<Item,Item> CORE=ITEMS.register("lockwork",()->new Item(new Item.Properties()));
    static final DeferredHolder<Item,Item> PLAN=ITEMS.register("flintlock_blueprint",()->new Item(new Item.Properties().stacksTo(1)));
    static final DeferredHolder<Item,Item> WHEEL_PLAN=ITEMS.register("wheellock_blueprint",()->new Item(new Item.Properties().stacksTo(1)));
    static final String[] TOOLS={"tfc:hammers","tfc:chisels","forge:sandpaper"};
    static final String[] OUTPUT={"tfc_muskets:musket_barrel","tfc_muskets:wooden_stock","empirecraft_casting:matchlock",NS+":flintlock",NS+":flintlock_blueprint",NS+":lockwork",NS+":wheellock",NS+":wheellock_blueprint"};
    static final String[][] COSTS={
        {"minecraft:iron_ingot","minecraft:iron_ingot","minecraft:iron_ingot"},
        {"minecraft:oak_planks","minecraft:oak_planks","minecraft:string"},
        {"siegeworks:firearm_lock","minecraft:iron_nugget","minecraft:string"},
        {"tfc:metal/sheet/steel","tfc:metal/sheet/steel","tfc:metal/sheet/steel","tfc:metal/sheet/steel","create:cogwheel","create:cogwheel",NS+":lockwork","minecraft:flint","minecraft:flint"},
        {NS+":flintlock","minecraft:paper","minecraft:paper","minecraft:paper","minecraft:ink_sac",NS+":lockwork"},
        {"siegeworks:firearm_lock","tfc:metal/sheet/steel","tfc:metal/sheet/steel","create:cogwheel","create:cogwheel","create:brass_sheet","minecraft:gold_ingot"},
        {NS+":lockwork","tfc:ore/pyrite","create:cogwheel","tfc:metal/sheet/steel"},
        {NS+":wheellock","minecraft:paper","minecraft:paper","minecraft:paper","minecraft:ink_sac",NS+":lockwork"}};
    static final String[] EASY={"siegeworks:firearm_lock","tfc:metal/sheet/steel","create:cogwheel","minecraft:flint"};
    static final String[] EASY_WHEEL={"siegeworks:firearm_lock","tfc:metal/sheet/steel","create:cogwheel","tfc:ore/pyrite"};
    public Gunsmith(IEventBus bus){
        BLOCKS.register(bus);ITEMS.register(bus);
        bus.addListener((net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent e)->{if(e.getTabKey().location().toString().equals("minecraft:tools_and_utilities"))for(var i:ITEMS.getEntries())e.accept(new ItemStack(i.get()),CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);});
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,Gunsmith::use);
        NeoForge.EVENT_BUS.addListener(Gunsmith::tooltip);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW,Gunsmith::hurt);
    }
    static String id(ItemStack s){return Objects.toString(BuiltInRegistries.ITEM.getKey(s.getItem()),"");}
    static void tell(net.minecraft.world.entity.player.Player p,String text){p.displayClientMessage(Component.literal(text),true);}
    static boolean has(net.minecraft.world.entity.player.Player p,String name){for(int i=0;i<36;i++)if(id(p.getInventory().getItem(i)).equals(name))return true;return false;}
    static boolean pay(net.minecraft.world.entity.player.Player p,String[] costs){
        Map<String,Integer> required=new HashMap<>();for(String c:costs)required.merge(c,1,Integer::sum);
        for(var c:required.entrySet()){int n=0;for(int i=0;i<36;i++){var s=p.getInventory().getItem(i);if(id(s).equals(c.getKey()))n+=s.getCount();}if(n<c.getValue()){tell(p,"Потрібно: "+c.getValue()+" × "+c.getKey());return false;}}
        for(String c:costs)for(int i=0;i<36;i++){var s=p.getInventory().getItem(i);if(id(s).equals(c)){s.shrink(1);break;}}return true;
    }
    static void use(PlayerInteractEvent.RightClickBlock e){
        if(e.getLevel().getBlockState(e.getPos()).getBlock()!=TABLE.get())return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        if(e.getLevel().isClientSide||e.getHand()!=InteractionHand.MAIN_HAND)return;
        var p=e.getEntity();if(p.isSpectator())return;var held=e.getItemStack();var data=p.getPersistentData();int selected=Math.floorMod(data.getInt("ecGunRecipe"),OUTPUT.length);
        if(held.isEmpty()){
            if(p.isShiftKeyDown()){selected=(selected+1)%OUTPUT.length;data.putInt("ecGunRecipe",selected);}
            tell(p,"Стіл зброяра: "+new String[]{"ствол","ложа","ґнотовий замок","кременевий замок","дослідження кременевого замка (зразок витрачається)","точний замковий механізм","колісцевий замок","дослідження колісцевого замка (зразок витрачається)"}[selected]+". Shift+ПКМ порожньою рукою — вибір; папір — почати. Інструмент у другій руці.");return;
        }
        if(id(held).equals("minecraft:paper")){
            if(held.getCount()!=1){tell(p,"Візьми один аркуш у головну руку; матеріали — в інвентар.");return;}
            if(BuiltInRegistries.ITEM.get(ResourceLocation.parse(OUTPUT[selected]))==net.minecraft.world.item.Items.AIR){tell(p,"Цю деталь більше не виготовити: відповідний мод прибрано зі збірки.");return;}
            boolean easy=selected==3&&has(p,NS+":flintlock_blueprint")||selected==6&&has(p,NS+":wheellock_blueprint");
            if(!pay(p,easy?(selected==6?EASY_WHEEL:EASY):COSTS[selected]))return;
            var work=new ItemStack(WORK.get());
            final int chosen=selected;final boolean shortPlan=easy;final long freeAt=e.getLevel().getGameTime()+20;
            Nbt.edit(work,tag->{tag.putInt("Recipe",chosen);tag.putInt("Steps",GunsmithRules.steps(chosen,shortPlan));
                tag.putLong("Next",freeAt);});
            p.setItemInHand(InteractionHand.MAIN_HAND,work);
            tell(p,"Заготовку оплачено. Операція 1: молот; далі зубило, наждачний папір, повторити. Інтервал 1–3 с.");return;
        }
        if(held.getItem()!=WORK.get())return;
        var tag=Nbt.of(held);int recipe=tag.getInt("Recipe"),step=tag.getInt("Progress"),steps=tag.getInt("Steps");
        if(recipe<0||recipe>=OUTPUT.length||steps<1||steps>24||step<0||step>=steps)return;
        long now=e.getLevel().getGameTime(),next=tag.getLong("Next");
        var tool=p.getItemInHand(InteractionHand.OFF_HAND);String required=TOOLS[step%3];
        if(!tool.is(TagKey.create(Registries.ITEM,ResourceLocation.parse(required)))){tell(p,"Потрібний інструмент у другій руці: "+required);return;}
        if(now<next){tell(p,"Зачекай охолодження деталі (1 с).");return;}
        if(now>next+40&&step>0){step=GunsmithRules.operation(step,now,next);final int kept=step;
            Nbt.edit(held,t->{t.putInt("Progress",kept);t.putLong("Next",now+20);});
            tell(p,"Втрачено точність: повернення на одну операцію. Потрібно: "+TOOLS[step%3]);return;}
        tool.hurtAndBreak(1,p,EquipmentSlot.OFFHAND);
        step=GunsmithRules.operation(step,now,next);tag.putInt("Progress",step);tag.putLong("Next",now+20);
        final int advanced=step;final long readyAt=now+20;
        Nbt.edit(held,t->{t.putInt("Progress",advanced);t.putLong("Next",readyAt);});
        if(step==steps){var result=BuiltInRegistries.ITEM.get(ResourceLocation.parse(OUTPUT[recipe]));p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(result));tell(p,"Роботу завершено!");}
        else tell(p,"Операція "+step+"/"+steps+". Далі: "+TOOLS[step%3]);
    }
    static String signed(float value){return (value>0?"+":"")+Math.round(value*100);}
    static void tooltip(ItemTooltipEvent e){
        var s=e.getItemStack();
        if(s.getItem() instanceof ArmorItem){float[] a={GunsmithRules.modifier(GunsmithRules.profile(id(s)),0),GunsmithRules.modifier(GunsmithRules.profile(id(s)),1),GunsmithRules.modifier(GunsmithRules.profile(id(s)),2)};e.getToolTip().add(Component.literal("Спеціалізація (повний комплект): кулі "+signed(a[0])+"%; різальні/стріли "+signed(a[1])+"%; ударні "+signed(a[2])+"%."));}
        if(s.getItem()==PLAN.get()||s.getItem()==WHEEL_PLAN.get())e.getToolTip().add(Component.literal("Багаторазове креслення: 6 замість 24 операцій. Потрібні Firearm Lock, сталева пластина, шестерня та кремінь / пірит. Дослідження витрачає готовий замок."));
        if(s.getItem()==WORK.get())e.getToolTip().add(Component.literal("Прогрес: "+Nbt.getInt(s,"Progress")+"/"+Nbt.getInt(s,"Steps")+". ПКМ по столу; інструмент у другій руці."));
    }
    static void hurt(LivingDamageEvent.Pre e){
        var source=e.getSource();if(source.is(TagKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse("minecraft:bypasses_armor"))))return;
        var direct=source.getDirectEntity();String projectile=direct==null?"":Objects.toString(BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()),"");
        String damage=source.getMsgId().toLowerCase(Locale.ROOT);
        if(source.is(ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse("thirtyyearswar:bullet"))))projectile="thirtyyearswar:bullet";
        boolean bullet=GunsmithRules.bullet(projectile,damage);
        if(bullet)e.setNewDamage(e.getNewDamage()*GunsmithRules.tier(projectile));
        int kind=bullet?0:direct instanceof net.minecraft.world.entity.projectile.AbstractArrow?1:-1;
        if(kind<0&&direct==source.getEntity()&&source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker){String weapon=id(attacker.getMainHandItem());if(weapon.contains("hammer")||weapon.contains("mace")||weapon.contains("club"))kind=2;else if(weapon.contains("sword")||weapon.contains("saber")||weapon.contains("axe"))kind=1;}
        if(kind<0)return;
        float modifier=0;
        for(var slot:EquipmentSlot.values())if(slot.getType()==EquipmentSlot.Type.HUMANOID_ARMOR){var stack=e.getEntity().getItemBySlot(slot);if(stack.getItem() instanceof ArmorItem){float weight=switch(slot){case CHEST->.4f;case LEGS->.3f;case HEAD->.2f;default->.1f;};modifier+=GunsmithRules.modifier(GunsmithRules.profile(id(stack)),kind)*weight;}}
        e.setNewDamage(e.getNewDamage()*(1+modifier));
    }
}
