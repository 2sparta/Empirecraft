package ua.empirecraft.armor.client;

import net.minecraft.network.chat.Component;

/** Safe UI labels even while language resources are unavailable or reloading. */
public final class ArmorLabels {
    private ArmorLabels() {}
    public static Component title(){return Component.translatableWithFallback("empirecraft.armor.title","Armor layers");}
    public static Component button(){return Component.translatableWithFallback("empirecraft.armor.button","Outfit and armor");}
    public static Component conflict(){return Component.translatableWithFallback("empirecraft.armor.conflict","Take off the clothing on this body part before adding another armor layer.");}
    public static Component rank(int rank){return Component.translatableWithFallback("empirecraft.armor.rank."+rank,switch(rank){case 0->"Padding";case 1->"Mail";case 2->"Outer";default->throw new IllegalArgumentException("Unknown armor layer");});}
    public static Component curios(){return Component.translatableWithFallback("empirecraft.armor.curios","Rings, amulets and clothing");}
}
