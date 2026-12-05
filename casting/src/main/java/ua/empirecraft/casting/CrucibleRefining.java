package ua.empirecraft.casting;

/** Flux is reserved for the crucible: its lime-heating recipe must not consume it there. */
public final class CrucibleRefining {
    private CrucibleRefining() {}

    public static boolean isFlux(net.minecraft.world.item.ItemStack stack) {
        return Thermal.id(stack).equals("tfc:powder/flux");
    }
}
