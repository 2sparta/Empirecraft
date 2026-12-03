package ua.empirecraft.armor;

import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.ForgeRegistries;

/** The equipped outer piece owns the complete item data of its inner pieces. No duplicate inventory. */
public final class LayerData {
    public static final String KEY="EmpirecraftArmorLayers";
    public static final List<EquipmentSlot> SLOTS=List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET);
    /** Clothes carry no armour, so their body slot comes from the Curios tag instead. */
    private static final TagKey<Item> UPPERWEAR=TagKey.create(Registries.ITEM,new ResourceLocation("curios","upperwear"));
    /** Hats go on the head padding layer; there is no separate head cell. */
    private static final TagKey<Item> HEADWEAR=TagKey.create(Registries.ITEM,new ResourceLocation("curios","head"));
    /** Trousers and legwear (stockings, boots) wear as the padding of the leg layer. */
    private static final TagKey<Item> PANTS=TagKey.create(Registries.ITEM,new ResourceLocation("curios","pants"));
    private static final TagKey<Item> LEGWEAR=TagKey.create(Registries.ITEM,new ResourceLocation("curios","legwear"));
    private LayerData() {}
    public static EquipmentSlot slot(ItemStack stack) {
        if(stack.getItem() instanceof ArmorItem armor)return armor.getEquipmentSlot();
        if(stack.is(UPPERWEAR))return EquipmentSlot.CHEST;
        if(stack.is(HEADWEAR))return EquipmentSlot.HEAD;
        if(stack.is(PANTS)||stack.is(LEGWEAR))return EquipmentSlot.LEGS;
        return null;
    }
    /** Body column 0..3 (head, chest, legs, feet) for an item, or -1 when it is not wearable armor. */
    public static int row(ItemStack stack) { EquipmentSlot slot=slot(stack);return slot==null?-1:SLOTS.indexOf(slot); }
    public static int rank(ItemStack stack) {
        if(slot(stack)==null)return -1;
        if(stack.is(UPPERWEAR)||stack.is(HEADWEAR)||stack.is(PANTS)||stack.is(LEGWEAR))return 0;
        for(int rank=0;rank<3;rank++)if(stack.is(TagKey.create(Registries.ITEM,new ResourceLocation("empirecraft_armor",List.of("padded","mail","outer").get(rank)))))return rank;
        String id=Objects.toString(ForgeRegistries.ITEMS.getKey(stack.getItem()),""),name=id.substring(id.indexOf(':')+1);
        if(name.contains("gambeson")||name.contains("padded")||name.contains("padding")||name.contains("quilted")
                ||name.contains("arming_")||name.contains("cloth")||name.contains("linen")||name.contains("cotton")
                ||name.contains("wool")||name.contains("mitten")||name.contains("_mitt")||name.contains("hide")
                ||name.contains("fur_")||name.contains("leather")||id.startsWith("minecraft:leather_"))return 0;
        if(name.contains("chain")||name.contains("hauberk")||name.contains("haubergeon")||name.contains("mail_")
                ||name.endsWith("_mail")||name.contains("coif")||name.contains("scale")||name.contains("lamellar"))return 1;
        return 2;
    }
    public static boolean layered(ItemStack stack) { return stack.hasTag()&&stack.getTag().contains(KEY,Tag.TAG_LIST)&&!stack.getTag().getList(KEY,Tag.TAG_COMPOUND).isEmpty(); }
    public static ItemStack plain(ItemStack stack) { var result=stack.copy();if(result.hasTag()){result.getTag().remove(KEY);if(result.getTag().isEmpty())result.setTag(null);}return result; }
    public static List<ItemStack> pieces(ItemStack outer) {
        var pieces=new ArrayList<ItemStack>();if(outer.isEmpty())return pieces;
        if(layered(outer))for(Tag raw:outer.getTag().getList(KEY,Tag.TAG_COMPOUND)) {
            var item=ItemStack.of((CompoundTag)raw);
            if(!item.isEmpty()&&slot(item)==slot(outer)&&pieces.size()<2)pieces.add(plain(item));
        }
        pieces.add(plain(outer));return pieces;
    }
    public static void releaseInner(Player player) {
        for(EquipmentSlot slot:SLOTS) {
            var worn=player.getItemBySlot(slot);if(!layered(worn))continue;
            var all=pieces(worn);player.setItemSlot(slot,all.remove(all.size()-1));
            for(var inner:all)if(!net.minecraft.world.item.enchantment.EnchantmentHelper.hasVanishingCurse(inner))player.drop(inner,true,false);
        }
    }
    public static List<ItemStack> everyPiece(Iterable<ItemStack> equipment) {
        var all=new ArrayList<ItemStack>();
        for(ItemStack item:equipment)all.addAll(pieces(item));
        return all;
    }
    public static ItemStack wrap(List<ItemStack> pieces) {
        if(pieces.isEmpty())return ItemStack.EMPTY;
        var outer=plain(pieces.get(pieces.size()-1));outer.setCount(1);
        var inside=new ListTag();
        for(int i=0;i<pieces.size()-1;i++)if(!pieces.get(i).isEmpty())inside.add(plain(pieces.get(i)).save(new CompoundTag()));
        if(!inside.isEmpty())outer.getOrCreateTag().put(KEY,inside);
        return outer;
    }
    public static boolean canAdd(ItemStack worn,ItemStack incoming) {
        return add(worn,incoming)!=null;
    }
    /** Worn plus incoming sorted by layer; null when the two cannot sit together. */
    public static List<ItemStack> add(ItemStack worn,ItemStack incoming) {
        if(worn.isEmpty()||slot(worn)==null||slot(worn)!=slot(incoming)||layered(incoming))return null;
        var all=pieces(worn);
        if(all.size()>=3)return null;
        int rank=rank(incoming);
        for(var piece:all)if(rank(piece)==rank)return null;
        all.add(plain(incoming));
        sort(all);
        return all;
    }
    /** Replaces the piece of the same layer; the displaced piece lands in {@code displaced[0]}. */
    public static List<ItemStack> swap(ItemStack worn,ItemStack incoming,ItemStack[] displaced) {
        if(worn.isEmpty()||slot(worn)==null||slot(worn)!=slot(incoming)||layered(incoming))return null;
        var all=pieces(worn);int rank=rank(incoming);
        for(int i=0;i<all.size();i++)if(rank(all.get(i))==rank) {
            displaced[0]=all.get(i);all.set(i,plain(incoming));
            sort(all);
            return all;
        }
        return null;
    }
    public static void sort(List<ItemStack> pieces) {
        pieces.sort((left,right)->rank(left)-rank(right));
    }
    public static UUID modifier(EquipmentSlot slot,int layer,UUID original) {
        return UUID.nameUUIDFromBytes(("empirecraft.armor.layer/"+slot.name()+"/"+layer+"/"+original).getBytes(StandardCharsets.UTF_8));
    }
}
