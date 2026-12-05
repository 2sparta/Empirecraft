package com.otectus.immersivetanning.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivetanning.leather.Finish;
import com.otectus.immersivetanning.leather.VillageLeatherwork;
import com.otectus.immersivetanning.registry.ModLootFunctions;
import com.otectus.immersivetanning.trait.HideTraitLoader;
import com.otectus.immersivetanning.trait.TraitRef;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraft.world.level.storage.loot.providers.number.NumberProviders;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Loot function {@code immersive_tanning:set_leatherwork}: makes an item a finished piece from someone else's bench.
 * <pre>
 * { "function": "immersive_tanning:set_leatherwork",
 *   "finish": "harness",                                  // optional; a random finish without it
 *   "integrity": {"type": "minecraft:uniform", "min": 60, "max": 90},   // optional number providers;
 *   "workmanship": 75,                                                  // village quality without them
 *   "trait": "immersive_tanning:tough" }                  // optional
 * </pre>
 */
public class SetLeatherworkFunction extends LootItemConditionalFunction {
    static final Codec<Finish> FINISH_CODEC = Codec.STRING.comapFlatMap(name -> {
        Finish finish = Finish.byName(name);
        return finish == null ? DataResult.error(() -> "finish must be supple, harness or hardened") : DataResult.success(finish);
    }, Finish::getSerializedName);

    public static final MapCodec<SetLeatherworkFunction> CODEC = RecordCodecBuilder.mapCodec(inst -> commonFields(inst)
            .and(FINISH_CODEC.optionalFieldOf("finish").forGetter(f -> java.util.Optional.ofNullable(f.finish)))
            .and(NumberProviders.CODEC.optionalFieldOf("integrity").forGetter(f -> java.util.Optional.ofNullable(f.integrity)))
            .and(NumberProviders.CODEC.optionalFieldOf("workmanship").forGetter(f -> java.util.Optional.ofNullable(f.workmanship)))
            .and(ResourceLocation.CODEC.optionalFieldOf("trait").forGetter(f -> java.util.Optional.ofNullable(f.trait)))
            .apply(inst, (conditions, finish, integrity, workmanship, trait) -> new SetLeatherworkFunction(conditions,
                    finish.orElse(null), integrity.orElse(null), workmanship.orElse(null), trait.orElse(null))));

    @Nullable private final Finish finish;
    @Nullable private final NumberProvider integrity;
    @Nullable private final NumberProvider workmanship;
    @Nullable private final ResourceLocation trait;

    SetLeatherworkFunction(List<LootItemCondition> conditions, @Nullable Finish finish, @Nullable NumberProvider integrity,
                           @Nullable NumberProvider workmanship, @Nullable ResourceLocation trait) {
        super(conditions);
        this.finish = finish;
        this.integrity = integrity;
        this.workmanship = workmanship;
        this.trait = trait;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        Finish chosen = finish != null ? finish : VillageLeatherwork.finish(context.getRandom());
        int i = integrity != null ? Mth.clamp(integrity.getInt(context), 0, 100) : VillageLeatherwork.score(context.getRandom());
        int w = workmanship != null ? Mth.clamp(workmanship.getInt(context), 0, 100) : VillageLeatherwork.score(context.getRandom());
        TraitRef ref = trait == null ? null : HideTraitLoader.get(trait);
        return VillageLeatherwork.make(stack, chosen, i, w, ref, null);
    }

    public LootItemFunctionType<? extends LootItemConditionalFunction> getType() {
        return ModLootFunctions.SET_LEATHERWORK.get();
    }

}
