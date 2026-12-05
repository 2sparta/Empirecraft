package ua.empirecraft.armory;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

final class ArmorProvenance {
    static final String KEY="provenance";

    private ArmorProvenance() {}

    static CompoundTag capture(Player player, BlockPos bench, String metal) {
        var data=new CompoundTag();
        data.putString("metal",metal);
        data.putString("maker",player.getGameProfile().getName());
        data.putUUID("makerId",player.getUUID());
        if (player instanceof ServerPlayer serverPlayer) {
            String town=town(serverPlayer,bench);
            if (!town.isBlank()) data.putString("town",town);
        }
        return data;
    }

    /** The towns addon owns settlements now; the bench asks it reflectively so armory has no hard dependency. */
    private static String town(ServerPlayer player, BlockPos bench) {
        try {
            Class<?> forge=Class.forName("ua.empirecraft.townyforge.TownyForge");
            Class<?> fealty=Class.forName("ua.empirecraft.townyforge.TownyForge");
            Object store=forge.getMethod("store").invoke(null);
            if (store==null) return "";
            Class<?> storeType=Class.forName("ua.empirecraft.townyforge.TownStore");
            Object town=storeType.getMethod("townAt",int.class,int.class).invoke(store,bench.getX(),bench.getZ());
            if (town==null) return "";
            return (String)town.getClass().getField("name").get(town);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return "";
        }
    }

    static void tooltip(ItemStack stack, List<Component> lines) {
        var armor=Parts.data(stack).getCompound(KEY).isEmpty() ? null : Parts.data(stack).getCompound(KEY);
        if (armor==null) return;
        if (armor.contains("maker",Tag.TAG_STRING)) {
            lines.add(Component.translatable("armory.origin.maker",armor.getString("maker")).withStyle(ChatFormatting.GRAY));
            var town=armor.contains("town",Tag.TAG_STRING) ? Component.literal(armor.getString("town"))
                : Component.translatable("armory.origin.wilderness");
            lines.add(Component.translatable("armory.origin.town",town).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("armory.origin.metal",
                Component.translatable("armory.origin.material."+armor.getString("metal"))).withStyle(ChatFormatting.GRAY));
        }
        if (!stack.isDamaged()) return;
        String weakest=weakestPart(Parts.data(stack).getCompound(Parts.DATA));
        var id=ResourceLocation.tryParse(weakest);
        if (id!=null && BuiltInRegistries.ITEM.get(id) instanceof PartItem part) {
            lines.add(Component.translatable("armory.origin.repair",part.getDescription()).withStyle(ChatFormatting.GOLD));
        }
    }

    private static String weakestPart(CompoundTag armor) {
        var parts=armor.getList("parts",Tag.TAG_COMPOUND);
        String id="";
        int lowest=Parts.QUALITY.size();
        for (int i=0;i<parts.size();i++) {
            var record=parts.getCompound(i);
            var key=ResourceLocation.tryParse(record.getString("id"));
            if (key==null || !(BuiltInRegistries.ITEM.get(key) instanceof PartItem)) continue;
            int quality=Parts.QUALITY.indexOf(record.getString("quality"));
            if (quality>=0 && quality<lowest) {
                id=key.toString();
                lowest=quality;
            }
        }
        return id;
    }
}
