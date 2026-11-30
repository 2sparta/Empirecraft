package ua.empirecraft.armor;

import java.util.*;
import net.minecraft.core.NonNullList;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

public final class ArmorWear {
    private static final Map<Integer,ItemStack> PREVIOUS=new HashMap<>();
    public static void clearPrevious() { PREVIOUS.clear(); }
    public static void remember(int slot,ItemStack outer) { PREVIOUS.put(slot,outer.copy()); }
    public static boolean anyPrevious() { return !PREVIOUS.isEmpty(); }
    public static void restore(NonNullList<ItemStack> armor) {
        for(var entry:PREVIOUS.entrySet())if(armor.get(entry.getKey()).isEmpty())armor.set(entry.getKey(),afterOuterBreak(entry.getValue()));
        PREVIOUS.clear();
    }
    private ArmorWear() {}
    public static ItemStack damageInner(Player player,ItemStack outer,DamageSource source,float amount) {
        if(amount<=0||!LayerData.layered(outer))return outer;
        var all=LayerData.pieces(outer);var retained=new ArrayList<ItemStack>();
        for(int i=0;i<all.size()-1;i++) {
            var inner=all.get(i);
            if(!source.is(DamageTypeTags.IS_FIRE)||!inner.getItem().isFireResistant())
                inner.hurtAndBreak(wear(amount),player,p->p.broadcastBreakEvent(LayerData.slot(inner)));
            if(!inner.isEmpty())retained.add(inner);
        }
        retained.add(LayerData.plain(outer));
        // Keep the actual outer reference: vanilla will damage or destroy it next.
        var encoded=LayerData.wrap(retained);
        if(encoded.hasTag()&&encoded.getTag().contains(LayerData.KEY))outer.getOrCreateTag().put(LayerData.KEY,encoded.getTag().get(LayerData.KEY).copy());
        else if(outer.hasTag())outer.getTag().remove(LayerData.KEY);
        return outer;
    }
    public static int wear(float amount) {
        int quarter=(int)(amount/4);
        return quarter<1?1:quarter;
    }
    public static ItemStack afterOuterBreak(ItemStack previous) {
        var all=LayerData.pieces(previous);if(!all.isEmpty())all.remove(all.size()-1);return LayerData.wrap(all);
    }
}
